package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoCrypto
import java.io.ByteArrayOutputStream
import java.io.IOException

internal object CyanContainer {
    private val DFLA_MARKER = "dfLa".toByteArray(Charsets.US_ASCII)
    private val FLAC_MARKER = "fLaC".toByteArray(Charsets.US_ASCII)
    private const val DFLA_MIN_BOX_SIZE = 50
    private const val SYNC_PROBE_SAMPLES = 4

    data class TableEntry(val byteLength: Long, val sampleCount: Long)

    data class InitInfo(
        val header: ByteArray,
        val table: List<TableEntry>,
        val sampleRateHz: Int,
        val bitDepth: Int,
        val totalSamples: Long,
        val channels: Int
    ) {
        val totalAudioBytes: Long = table.sumOf { it.byteLength } + header.size.toLong()
    }

    data class SegmentInfo(
        val sampleCount: Int,
        val frameSizes: IntArray,
        val dataStart: Int,
        val mdatEnd: Int,
        val encrypted: Boolean,
        val ivs: ByteArray?
    )

    fun parseInit(init: ByteArray): InitInfo {
        var searchFrom = 0
        while (searchFrom + 4 <= init.size) {
            val markerIndex = indexOf(init, searchFrom, DFLA_MARKER)
            if (markerIndex < 0) break
            val boxStart = markerIndex - 4
            if (boxStart < 0) {
                searchFrom = markerIndex + 1
                continue
            }
            val boxSize = readUInt32BigEndian(init, boxStart)
            val payloadStart = boxStart + 8
            if (boxSize >= DFLA_MIN_BOX_SIZE && boxStart + boxSize <= init.size &&
                payloadStart + 42 <= init.size &&
                init[payloadStart + 4] == 0x80.toByte() &&
                init[payloadStart + 5] == 0x00.toByte() &&
                init[payloadStart + 6] == 0x00.toByte() &&
                init[payloadStart + 7] == 0x22.toByte()
            ) {
                val header = ByteArray(42)
                System.arraycopy(FLAC_MARKER, 0, header, 0, 4)
                System.arraycopy(init, payloadStart + 4, header, 4, 38)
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
                    header = header,
                    table = emptyList(),
                    sampleRateHz = if (sampleRate > 0) sampleRate else 44100,
                    bitDepth = if (bitsPerSample > 0) bitsPerSample else 16,
                    totalSamples = totalSamples,
                    channels = channels
                )
            }
            searchFrom = markerIndex + 1
        }
        throw IOException("Cyan init segment carries no dfLa box")
    }

    fun parseSegmentInfo(segment: ByteArray): SegmentInfo {
        val moof = findTopLevelBox(segment, "moof") ?: throw IOException("Cyan segment has no moof box")
        val traf = findChildBox(segment, moof.start + 8, moof.end, "traf")
            ?: throw IOException("Cyan moof has no traf box")
        val trun = findChildBox(segment, traf.start + 8, traf.end, "trun")
            ?: throw IOException("Cyan traf has no trun box")
        val mdat = findTopLevelBox(segment, "mdat")
        val dataStart = mdat?.start?.plus(8) ?: moof.end
        val mdatEnd = mdat?.end ?: segment.size
        if (dataStart + 2 > segment.size) throw IOException("Cyan segment mdat truncated")

        val trunPayloadStart = trun.start + 8
        val trunPayloadEnd = minOf(trun.end, segment.size)
        if (trunPayloadEnd - trunPayloadStart < 8) throw IOException("Cyan trun truncated")
        val flags = readUInt32BigEndian(segment, trunPayloadStart).toInt()
        val sampleCount = readUInt32BigEndian(segment, trunPayloadStart + 4).toInt()
        if (sampleCount <= 0 || sampleCount > MAX_SAMPLE_COUNT) throw IOException("Cyan trun sample count invalid")
        if (flags and 0x200 == 0) throw IOException("Cyan trun carries no sample sizes")

        var base = trunPayloadStart + 8 +
            (if (flags and 0x1 != 0) 4 else 0) +
            (if (flags and 0x4 != 0) 4 else 0)
        val frameSizes = IntArray(sampleCount)
        var totalSize = 0L
        for (i in 0 until sampleCount) {
            if (base + 4 > trunPayloadEnd) throw IOException("Cyan trun entries truncated")
            if (flags and 0x100 != 0) base += 4
            val size = readUInt32BigEndian(segment, base).toInt()
            if (size <= 0) throw IOException("Cyan sample size invalid")
            frameSizes[i] = size
            totalSize += size
            base += 4
            if (flags and 0x400 != 0) base += 4
            if (flags and 0x800 != 0) base += 4
        }
        if (mdat != null && totalSize > (mdatEnd - dataStart).toLong()) {
            throw IOException("Cyan samples overrun mdat")
        }

        var ivs: ByteArray? = null
        val senc = findChildBox(segment, traf.start + 8, traf.end, "senc")
        if (senc != null) {
            val sencStart = senc.start + 8
            val sencEnd = minOf(senc.end, segment.size)
            if (sencEnd - sencStart >= 8) {
                val sencCount = readUInt32BigEndian(segment, sencStart + 4).toInt()
                if (sencCount == sampleCount && sencEnd - sencStart >= 8 + sampleCount * 8) {
                    ivs = segment.copyOfRange(sencStart + 8, sencStart + 8 + sampleCount * 8)
                }
            }
        }

        var syncHits = 0
        val probeCount = minOf(SYNC_PROBE_SAMPLES, sampleCount)
        var probeOffset = dataStart
        for (i in 0 until probeCount) {
            if (probeOffset + 1 >= segment.size) break
            if (segment[probeOffset] == 0xFF.toByte() && (segment[probeOffset + 1].toInt() and 0xFE) == 0xF8) syncHits++
            probeOffset += frameSizes[i]
        }
        val encrypted = syncHits < probeCount

        return SegmentInfo(sampleCount, frameSizes, dataStart, mdatEnd, encrypted, ivs)
    }

    fun decryptSegment(segment: ByteArray, contentKey: ByteArray, info: SegmentInfo): ByteArray {
        val out = ByteArrayOutputStream(info.mdatEnd - info.dataStart)
        var position = info.dataStart
        for (i in 0 until info.sampleCount) {
            val frameSize = info.frameSizes[i]
            if (position + frameSize > segment.size) throw IOException("Cyan frame overruns segment")
            if (info.encrypted) {
                val ivs = info.ivs ?: throw IOException("Cyan encrypted segment has no ivs")
                val iv = ivs.copyOfRange(i * 8, i * 8 + 8)
                val frame = segment.copyOfRange(position, position + frameSize)
                out.write(JumoCrypto.decryptFrame(contentKey, iv, frame))
            } else {
                out.write(segment, position, frameSize)
            }
            position += frameSize
        }
        if (position < info.mdatEnd) out.write(segment, position, info.mdatEnd - position)
        return out.toByteArray()
    }

    private const val MAX_SAMPLE_COUNT = 100_000

    private data class Box(val start: Int, val end: Int)

    private fun findTopLevelBox(data: ByteArray, type: String): Box? = findBoxes(data, 0, data.size, type)

    private fun findChildBox(data: ByteArray, start: Int, end: Int, type: String): Box? =
        findBoxes(data, start, end, type)

    private fun findBoxes(data: ByteArray, start: Int, end: Int, type: String): Box? {
        var position = start
        while (position + 8 <= end) {
            val size = readUInt32BigEndian(data, position)
            if (size < 8 || position + size > end) return null
            if (matchesType(data, position + 4, type)) return Box(position, position + size.toInt())
            position += size.toInt()
        }
        return null
    }

    private fun matchesType(data: ByteArray, offset: Int, type: String): Boolean {
        for (i in type.indices) {
            if (data[offset + i] != type[i].code.toByte()) return false
        }
        return true
    }

    private fun indexOf(data: ByteArray, from: Int, pattern: ByteArray): Int {
        val limit = data.size - pattern.size
        for (i in from..limit) {
            var match = true
            for (j in pattern.indices) {
                if (data[i + j] != pattern[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
        }
        return -1
    }

    private fun readUInt32BigEndian(data: ByteArray, offset: Int): Long {
        return ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)
    }
}