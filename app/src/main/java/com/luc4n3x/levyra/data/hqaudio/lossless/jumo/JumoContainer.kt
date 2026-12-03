package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import java.io.ByteArrayOutputStream
import java.io.IOException

internal object JumoContainer {
    private val INIT_USER_TYPE = hexToBytes("c7c75df0fdd951e98fc22971e4acf8d2")
    private val SEGMENT_USER_TYPE = hexToBytes("3b42129256f35f75923663b69a1f52b2")
    private val FLAC_MARKER = "fLaC".toByteArray(Charsets.US_ASCII)

    data class TableEntry(val byteLength: Long, val sampleCount: Long)

    data class InitInfo(
        val kind: String,
        val header: ByteArray,
        val table: List<TableEntry>,
        val sampleRateHz: Int,
        val bitDepth: Int,
        val totalSamples: Long,
        val channels: Int
    ) {
        val totalAudioBytes: Long = table.sumOf { it.byteLength } + if (kind == "flac") header.size.toLong() else 0L
    }

    data class FrameInfo(val size: Long, val flags: Int, val iv: ByteArray)

    data class SegmentLayout(
        val dataStart: Int,
        val mdatEnd: Int,
        val frames: List<FrameInfo>
    )

    fun parseInit(init: ByteArray): InitInfo {
        val uuidBox = findUuidBox(init, INIT_USER_TYPE)
            ?: throw IOException("Jumo init segment has no init uuid box")
        val payloadStart = uuidBox.start + 24
        val payloadEnd = uuidBox.end
        if (payloadEnd - payloadStart < 28) {
            throw IOException("Jumo init uuid payload too short")
        }

        val keyLength = readUInt16BigEndian(init, payloadStart + 26)
        val regionLength = minOf(payloadEnd - payloadStart, 28 + keyLength)
        val table = parseTable(init, payloadStart, payloadEnd, keyLength)

        val flacIndex = indexOfPattern(init, payloadStart, payloadStart + regionLength, FLAC_MARKER)
        if (flacIndex >= 0 && flacIndex + 42 <= payloadStart + regionLength) {
            val header = init.copyOfRange(flacIndex, flacIndex + 42)
            header[4] = (header[4].toInt() or 0x80).toByte()

            val b18 = header[18].toInt() and 0xFF
            val b19 = header[19].toInt() and 0xFF
            val b20 = header[20].toInt() and 0xFF
            val b21 = header[21].toInt() and 0xFF
            val sampleRate = (b18 shl 12) or (b19 shl 4) or (b20 ushr 4)
            val channels = ((b20 ushr 1) and 0x07) + 1
            val bitsPerSample = (((b20 and 0x01) shl 4) or (b21 ushr 4)) + 1
            val b22 = header[22].toLong() and 0xFF
            val b23 = header[23].toLong() and 0xFF
            val b24 = header[24].toLong() and 0xFF
            val b25 = header[25].toLong() and 0xFF
            val totalSamples = ((b21.toLong() and 0x0F) shl 32) or (b22 shl 24) or (b23 shl 16) or (b24 shl 8) or b25

            return InitInfo(
                kind = "flac",
                header = header,
                table = table,
                sampleRateHz = if (sampleRate > 0) sampleRate else 44100,
                bitDepth = if (bitsPerSample > 0) bitsPerSample else 16,
                totalSamples = totalSamples,
                channels = channels
            )
        }

        return InitInfo(
            kind = "mp4",
            header = init,
            table = table,
            sampleRateHz = 44100,
            bitDepth = 16,
            totalSamples = 0L,
            channels = 2
        )
    }

    fun parseSegment(segment: ByteArray): SegmentLayout {
        val uuidBox = findUuidBox(segment, SEGMENT_USER_TYPE)
            ?: throw IOException("Jumo media segment has no segment uuid box")
        val mdatEnd = findBoxEnd(segment, "mdat".toByteArray(Charsets.US_ASCII)) ?: segment.size
        val payloadStart = uuidBox.start + 24
        if (payloadStart + 12 > segment.size) {
            throw IOException("Jumo segment uuid header truncated")
        }

        val dataOffset = readUInt32BigEndian(segment, payloadStart + 4)
        if (dataOffset > (mdatEnd - uuidBox.start).toLong()) {
            throw IOException("Jumo segment data offset out of range")
        }
        val entrySize = segment[payloadStart + 8].toInt() and 0xFF
        val frameCount = ((segment[payloadStart + 9].toInt() and 0xFF) shl 16) or
            ((segment[payloadStart + 10].toInt() and 0xFF) shl 8) or
            (segment[payloadStart + 11].toInt() and 0xFF)
        val stride = 8 + entrySize

        val frames = ArrayList<FrameInfo>(frameCount)
        var entry = payloadStart + 12
        for (i in 0 until frameCount) {
            if (entry + stride > segment.size) {
                throw IOException("Jumo segment uuid entries truncated")
            }
            val size = readUInt32BigEndian(segment, entry)
            val flags = readUInt16BigEndian(segment, entry + 6)
            val ivLength = minOf(entrySize, 16)
            val iv = segment.copyOfRange(entry + 8, entry + 8 + ivLength)
            frames.add(FrameInfo(size, flags, iv))
            entry += stride
        }

        return SegmentLayout(uuidBox.start + dataOffset.toInt(), mdatEnd, frames)
    }

    fun decryptSegment(
        segment: ByteArray,
        contentKey: ByteArray,
        layout: SegmentLayout
    ): ByteArray {
        val out = ByteArrayOutputStream(layout.mdatEnd - layout.dataStart)
        var position = layout.dataStart
        for (frame in layout.frames) {
            val frameSize = frame.size.toInt()
            if (frameSize < 0 || position + frameSize > segment.size) {
                throw IOException("Jumo frame overruns segment")
            }
            if (frame.flags == 0) {
                out.write(segment, position, frameSize)
            } else {
                val frameSlice = segment.copyOfRange(position, position + frameSize)
                val decrypted = JumoCrypto.decryptFrame(contentKey, frame.iv, frameSlice)
                out.write(decrypted)
            }
            position += frameSize
        }
        if (position < layout.mdatEnd) {
            out.write(segment, position, layout.mdatEnd - position)
        }
        return out.toByteArray()
    }

    fun assembleStream(
        initInfo: InitInfo,
        mediaSegments: List<ByteArray>,
        contentKey: ByteArray,
        formatId: String
    ): ByteArray {
        val out = ByteArrayOutputStream()
        if (formatId != "5") {
            out.write(initInfo.header)
        }
        for ((index, segment) in mediaSegments.withIndex()) {
            val layout = parseSegment(segment)
            val mdatBytes = (layout.mdatEnd - layout.dataStart).toLong()
            if (index < initInfo.table.size && mdatBytes != initInfo.table[index].byteLength) {
                throw IOException("Jumo segment $index length mismatch: $mdatBytes vs ${initInfo.table[index].byteLength}")
            }
            val decrypted = decryptSegment(segment, contentKey, layout)
            out.write(decrypted)
        }
        return out.toByteArray()
    }

    private fun parseTable(
        data: ByteArray,
        payloadStart: Int,
        payloadEnd: Int,
        keyLength: Int
    ): List<TableEntry> {
        val table = ArrayList<TableEntry>()
        var position = payloadStart + 28 + keyLength
        if (position + 1 > payloadEnd) return table

        val skip = data[position].toInt() and 0xFF
        position += 1 + skip
        if (position + 2 > payloadEnd) return table

        val count = readUInt16BigEndian(data, position)
        position += 2
        for (i in 0 until count) {
            if (position + 8 > payloadEnd) break
            val byteLength = readUInt32BigEndian(data, position)
            val sampleCount = readUInt32BigEndian(data, position + 4)
            table.add(TableEntry(byteLength, sampleCount))
            position += 8
        }
        return table
    }

    private data class Box(val type: String, val start: Int, val end: Int)

    private fun findBoxes(data: ByteArray): List<Box> {
        val boxes = ArrayList<Box>()
        var position = 0
        while (position + 8 <= data.size) {
            var size = readUInt32BigEndian(data, position)
            if (size == 1L) {
                size = (data.size - position).toLong()
            }
            if (size < 8L || position + size > data.size) break
            val type = String(data, position + 4, 4, Charsets.US_ASCII)
            boxes.add(Box(type, position, position + size.toInt()))
            position += size.toInt()
        }
        return boxes
    }

    private fun findUuidBox(data: ByteArray, userType: ByteArray): Box? {
        for (box in findBoxes(data)) {
            if (box.type == "uuid" && box.start + 24 <= box.end) {
                if (matchesSubarray(data, box.start + 8, userType)) {
                    return box
                }
            }
        }
        return null
    }

    private fun findBoxEnd(data: ByteArray, typeBytes: ByteArray): Int? {
        val typeStr = String(typeBytes, Charsets.US_ASCII)
        return findBoxes(data).firstOrNull { it.type == typeStr }?.end
    }

    private fun matchesSubarray(data: ByteArray, offset: Int, pattern: ByteArray): Boolean {
        if (offset + pattern.size > data.size) return false
        for (i in pattern.indices) {
            if (data[offset + i] != pattern[i]) return false
        }
        return true
    }

    private fun indexOfPattern(data: ByteArray, start: Int, end: Int, pattern: ByteArray): Int {
        val limit = minOf(end, data.size) - pattern.size
        for (i in start..limit) {
            if (matchesSubarray(data, i, pattern)) return i
        }
        return -1
    }

    private fun readUInt32BigEndian(data: ByteArray, offset: Int): Long {
        return ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)
    }

    private fun readUInt16BigEndian(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 8) or
            (data[offset + 1].toInt() and 0xFF)
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val len = clean.length
        val result = ByteArray(len / 2)
        for (i in 0 until len step 2) {
            result[i / 2] = ((Character.digit(clean[i], 16) shl 4) + Character.digit(clean[i + 1], 16)).toByte()
        }
        return result
    }
}
