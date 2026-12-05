package com.luc4n3x.levyra.automix.model

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

class BeatModelDescriptor(
    val id: String,
    val version: Int,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
) {
    val fileName: String get() = "$id-v$version.ort"
}

class ModelIntegrityException(message: String) : IOException(message)

class BeatModelStore(private val directory: File, val descriptor: BeatModelDescriptor) {
    private val lock = Any()

    val modelFile: File get() = File(directory, descriptor.fileName)

    fun installedFile(): File? = synchronized(lock) {
        modelFile.takeIf { it.isFile && it.length() == descriptor.sizeBytes }
    }

    fun verifyInstalled(): Boolean = synchronized(lock) {
        val file = modelFile
        if (!file.isFile || file.length() != descriptor.sizeBytes) return false
        val matches = file.inputStream().use { sha256Hex(it) } == descriptor.sha256
        if (!matches) file.delete()
        matches
    }

    private val partialFile: File get() = File(directory, descriptor.fileName + ".part")

    fun partialBytes(): Long = synchronized(lock) {
        val partial = partialFile
        if (!partial.isFile) return 0L
        if (partial.length() > descriptor.sizeBytes) {
            partial.delete()
            return 0L
        }
        partial.length()
    }

    fun discardPartial() {
        synchronized(lock) { partialFile.delete() }
    }

    fun install(
        input: InputStream,
        resumeFrom: Long = 0L,
        onProgress: (Long) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): File {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create ${directory.path}")
        val temporary = partialFile
        val digest = MessageDigest.getInstance("SHA-256")
        val start = resumeFrom.coerceAtLeast(0L)
        if (start > 0L) {
            if (temporary.length() < start) throw IOException("Partial model shorter than $start bytes")
            RandomAccessFile(temporary, "rw").use { it.setLength(start) }
            temporary.inputStream().use { existing -> digestInto(digest, existing) }
        } else {
            temporary.delete()
        }
        try {
            var total = start
            FileOutputStream(temporary, start > 0L).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    if (isCancelled()) throw IOException("Model download cancelled")
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > descriptor.sizeBytes) throw ModelIntegrityException("Model larger than expected")
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    onProgress(total)
                }
            }
            if (total < descriptor.sizeBytes) throw IOException("Model download incomplete: $total of ${descriptor.sizeBytes} bytes")
            val hash = digest.digest().toHex()
            if (hash != descriptor.sha256) throw ModelIntegrityException("Model checksum mismatch")
            synchronized(lock) {
                removeOtherVersions()
                if (!temporary.renameTo(modelFile)) {
                    modelFile.delete()
                    if (!temporary.renameTo(modelFile)) throw IOException("Cannot install model")
                }
            }
            return modelFile
        } catch (integrity: ModelIntegrityException) {
            temporary.delete()
            throw integrity
        }
    }

    fun delete(): Boolean = synchronized(lock) {
        directory.listFiles { file -> file.name.startsWith(descriptor.id + "-") }?.forEach { it.delete() }
        !modelFile.exists()
    }

    fun sizeOnDisk(): Long = synchronized(lock) { installedFile()?.length() ?: 0L }

    private fun removeOtherVersions() {
        directory.listFiles { file -> file.name.startsWith(descriptor.id + "-") && file.name != descriptor.fileName && file.name != partialFile.name }
            ?.forEach { it.delete() }
    }

    companion object {
        fun sha256Hex(input: InputStream): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digestInto(digest, input)
            return digest.digest().toHex()
        }

        private fun digestInto(digest: MessageDigest, input: InputStream) {
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }

        private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    }
}
