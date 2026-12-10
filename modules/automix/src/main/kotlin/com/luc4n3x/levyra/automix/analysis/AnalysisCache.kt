package com.luc4n3x.levyra.automix.analysis

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

object AnalysisCodec {
    private const val MAGIC = 0x4C414D58

    fun encode(analysis: TrackAnalysis): ByteArray {
        val bytes = ByteArrayOutputStream(8 * 1024)
        DataOutputStream(bytes).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(analysis.version)
            out.writeUTF(analysis.trackKey)
            out.writeDouble(analysis.durationSeconds)
            out.writeDouble(analysis.bpm)
            writeKey(out, analysis.key)
            writeOptional(out, analysis.introEndSeconds)
            writeOptional(out, analysis.outroStartSeconds)
            out.writeFloat(analysis.vocalness)
            out.writeLong(analysis.analyzedAtMillis)
            writeWindow(out, analysis.head)
            writeWindow(out, analysis.tail)
        }
        return bytes.toByteArray()
    }

    fun decode(bytes: ByteArray): TrackAnalysis? = runCatching {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            if (input.readInt() != MAGIC) return null
            val version = input.readInt()
            if (version != TrackAnalysis.CURRENT_VERSION) return null
            TrackAnalysis(
                trackKey = input.readUTF(),
                durationSeconds = input.readDouble(),
                bpm = input.readDouble(),
                key = readKey(input),
                introEndSeconds = readOptional(input),
                outroStartSeconds = readOptional(input),
                vocalness = input.readFloat(),
                analyzedAtMillis = input.readLong(),
                head = readWindow(input),
                tail = readWindow(input),
                version = version
            )
        }
    }.getOrNull()

    private fun writeKey(out: DataOutputStream, key: MusicalKey?) {
        out.writeBoolean(key != null)
        if (key == null) return
        out.writeByte(key.pitchClass)
        out.writeBoolean(key.minor)
        out.writeFloat(key.confidence)
    }

    private fun readKey(input: DataInputStream): MusicalKey? {
        if (!input.readBoolean()) return null
        return MusicalKey(input.readByte().toInt().coerceIn(0, 11), input.readBoolean(), input.readFloat())
    }

    private fun writeOptional(out: DataOutputStream, value: Double?) {
        out.writeBoolean(value != null)
        if (value != null) out.writeDouble(value)
    }

    private fun readOptional(input: DataInputStream): Double? = if (input.readBoolean()) input.readDouble() else null

    private fun writeWindow(out: DataOutputStream, window: WindowAnalysis?) {
        out.writeBoolean(window != null)
        if (window == null) return
        out.writeDouble(window.startSeconds)
        out.writeDouble(window.endSeconds)
        out.writeDouble(window.contentStartSeconds)
        out.writeDouble(window.contentEndSeconds)
        val grid = window.grid
        out.writeBoolean(grid != null)
        if (grid != null) {
            writeDoubles(out, grid.beats)
            writeDoubles(out, grid.downbeats)
            out.writeDouble(grid.bpm)
            out.writeFloat(grid.confidence)
            out.writeByte(grid.beatsPerBar)
            out.writeByte(grid.source.ordinal)
        }
        out.writeFloat(window.curveRate)
        writeUnitCurve(out, window.energy)
        writeUnitCurve(out, window.bass)
        writeUnitCurve(out, window.vocal)
        out.writeFloat(window.waveformRate)
        out.writeInt(window.waveform.size)
        out.write(window.waveform)
        writeKey(out, window.key)
        out.writeShort(window.sections.size)
        window.sections.forEach { section ->
            out.writeDouble(section.startSeconds)
            out.writeDouble(section.endSeconds)
            out.writeByte(section.kind.ordinal)
        }
    }

    private fun readWindow(input: DataInputStream): WindowAnalysis? {
        if (!input.readBoolean()) return null
        val start = input.readDouble()
        val end = input.readDouble()
        val contentStart = input.readDouble()
        val contentEnd = input.readDouble()
        val grid = if (input.readBoolean()) {
            BeatGrid(
                beats = readDoubles(input),
                downbeats = readDoubles(input),
                bpm = input.readDouble(),
                confidence = input.readFloat(),
                beatsPerBar = input.readByte().toInt().coerceIn(2, 7),
                source = GridSource.entries.getOrElse(input.readByte().toInt()) { GridSource.DSP }
            )
        } else {
            null
        }
        val curveRate = input.readFloat()
        val energy = readUnitCurve(input)
        val bass = readUnitCurve(input)
        val vocal = readUnitCurve(input)
        val waveformRate = input.readFloat()
        val waveform = ByteArray(checkedSize(input.readInt()))
        input.readFully(waveform)
        val key = readKey(input)
        val sections = List(input.readShort().toInt().coerceIn(0, 4096)) {
            Section(input.readDouble(), input.readDouble(), SectionKind.entries.getOrElse(input.readByte().toInt()) { SectionKind.VOCAL })
        }
        return WindowAnalysis(start, end, grid, curveRate, energy, bass, vocal, waveformRate, waveform, key, sections, contentStart, contentEnd)
    }

    private fun writeDoubles(out: DataOutputStream, values: DoubleArray) {
        out.writeInt(values.size)
        values.forEach(out::writeDouble)
    }

    private fun readDoubles(input: DataInputStream): DoubleArray = DoubleArray(checkedSize(input.readInt())) { input.readDouble() }

    private fun writeUnitCurve(out: DataOutputStream, values: FloatArray) {
        out.writeInt(values.size)
        values.forEach { out.writeByte((it.coerceIn(0f, 1f) * 255f).toInt()) }
    }

    private fun readUnitCurve(input: DataInputStream): FloatArray =
        FloatArray(checkedSize(input.readInt())) { (input.readByte().toInt() and 0xFF) / 255f }

    private fun checkedSize(size: Int): Int {
        if (size !in 0..MAX_ARRAY) throw IOException("Corrupt AutoMix analysis")
        return size
    }

    private const val MAX_ARRAY = 200_000
}

class AnalysisCache(private val directory: File, private val maxEntries: Int = 1500) {
    private val lock = Any()

    fun get(trackKey: String): TrackAnalysis? = synchronized(lock) {
        val file = fileFor(trackKey)
        if (!file.isFile) return null
        val analysis = runCatching { AnalysisCodec.decode(file.readBytes()) }.getOrNull()
        if (analysis == null || analysis.trackKey != trackKey) {
            file.delete()
            return null
        }
        file.setLastModified(System.currentTimeMillis())
        analysis
    }

    fun put(analysis: TrackAnalysis): Unit = synchronized(lock) {
        if (!directory.isDirectory && !directory.mkdirs()) return
        val target = fileFor(analysis.trackKey)
        val temporary = File(directory, target.name + ".tmp")
        runCatching {
            temporary.writeBytes(AnalysisCodec.encode(analysis))
            if (!temporary.renameTo(target)) {
                target.delete()
                if (!temporary.renameTo(target)) temporary.delete()
            }
        }.onFailure { temporary.delete() }
        trim()
    }

    fun clear() = synchronized(lock) {
        directory.listFiles()?.forEach { it.delete() }
    }

    fun sizeBytes(): Long = synchronized(lock) { directory.listFiles()?.sumOf { it.length() } ?: 0L }

    fun count(): Int = synchronized(lock) { directory.listFiles { file -> file.name.endsWith(EXTENSION) }?.size ?: 0 }

    private fun trim() {
        val files = directory.listFiles { file -> file.name.endsWith(EXTENSION) } ?: return
        if (files.size <= maxEntries) return
        files.map { it to it.lastModified() }.sortedBy { it.second }.map { it.first }.take(files.size - maxEntries).forEach { it.delete() }
    }

    private fun fileFor(trackKey: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(trackKey.toByteArray(Charsets.UTF_8))
        return File(directory, digest.joinToString("") { "%02x".format(it) } + EXTENSION)
    }

    companion object {
        private const val EXTENSION = ".lam"
    }
}
