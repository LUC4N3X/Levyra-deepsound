package com.luc4n3x.levyra.automix.model

import java.io.File
import java.io.IOException
import java.io.InputStream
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

    fun install(input: InputStream, onProgress: (Long) -> Unit = {}, isCancelled: () -> Boolean = { false }): File {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create ${directory.path}")
        val temporary = File(directory, descriptor.fileName + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            temporary.outputStream().use { output ->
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
            if (total != descriptor.sizeBytes) throw ModelIntegrityException("Model size $total != ${descriptor.sizeBytes}")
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
        } finally {
            temporary.delete()
        }
    }

    fun delete(): Boolean = synchronized(lock) {
        directory.listFiles { file -> file.name.startsWith(descriptor.id + "-") }?.forEach { it.delete() }
        !modelFile.exists()
    }

    fun sizeOnDisk(): Long = synchronized(lock) { installedFile()?.length() ?: 0L }

    private fun removeOtherVersions() {
        directory.listFiles { file -> file.name.startsWith(descriptor.id + "-") && file.name != descriptor.fileName && !file.name.endsWith(".part") }
            ?.forEach { it.delete() }
    }

    companion object {
        fun sha256Hex(input: InputStream): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
            return digest.digest().toHex()
        }

        private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    }
}
