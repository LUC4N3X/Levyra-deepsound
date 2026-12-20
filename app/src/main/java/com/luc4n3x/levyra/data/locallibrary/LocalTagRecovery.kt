package com.luc4n3x.levyra.data.locallibrary

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import timber.log.Timber

internal class LocalTagRecovery(private val directory: File) {
    class Session(private val directory: File, extension: String) {
        val source = File(directory, "$SOURCE_NAME$extension")
        val edited = File(directory, "$EDITED_NAME$extension")

        @Throws(IOException::class)
        fun markReplacing(uri: String) {
            val pending = File(directory, "$TARGET_NAME.tmp")
            FileOutputStream(pending).use { output ->
                output.write(uri.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            if (!pending.renameTo(File(directory, TARGET_NAME))) throw IOException("recovery_marker_failed")
        }

        fun discard() {
            directory.deleteRecursively()
        }
    }

    @Throws(IOException::class)
    fun begin(extension: String): Session {
        val session = File(directory, UUID.randomUUID().toString())
        if (!session.mkdirs()) throw IOException("recovery_directory_failed")
        return Session(session, extension)
    }

    fun recover(
        open: (String) -> InputStream,
        write: (String, File) -> Unit
    ): Map<String, Exception> {
        val failures = HashMap<String, Exception>()
        directory.listFiles().orEmpty().forEach { session ->
            val target = File(session, TARGET_NAME)
            if (!target.isFile) {
                session.deleteRecursively()
                return@forEach
            }
            val uri = target.readText()
            try {
                val files = session.listFiles().orEmpty()
                val source = files.first { it.name.startsWith(SOURCE_NAME) }
                val edited = files.first { it.name.startsWith(EDITED_NAME) }
                when (open(uri).use { replacementState(it, source, edited) }) {
                    ReplacementState.Complete -> session.deleteRecursively()
                    ReplacementState.Interrupted -> {
                        write(uri, source)
                        session.deleteRecursively()
                    }
                    ReplacementState.Unknown -> Timber.w("Local tag backup kept: the media file changed since")
                }
            } catch (error: IOException) {
                failures[uri] = error
            } catch (error: RuntimeException) {
                failures[uri] = error
            }
        }
        return failures
    }

    private enum class ReplacementState { Complete, Interrupted, Unknown }

    private fun replacementState(current: InputStream, source: File, edited: File): ReplacementState =
        source.inputStream().use { sourceInput ->
            edited.inputStream().use { editedInput ->
                val buffer = ByteArray(COMPARE_BUFFER)
                var size = 0L
                var sourceMatches = true
                var editedMatches = true
                var read = current.read(buffer)
                while (read >= 0 && (sourceMatches || editedMatches)) {
                    size += read
                    sourceMatches = sourceMatches && sourceInput.startsWith(buffer, read)
                    editedMatches = editedMatches && editedInput.startsWith(buffer, read)
                    read = current.read(buffer)
                }
                when {
                    sourceMatches && size == source.length() || editedMatches && size == edited.length() ->
                        ReplacementState.Complete
                    sourceMatches || editedMatches -> ReplacementState.Interrupted
                    else -> ReplacementState.Unknown
                }
            }
        }

    private fun InputStream.startsWith(expected: ByteArray, count: Int): Boolean {
        val actual = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val read = read(actual, filled, count - filled)
            if (read < 0) return false
            filled += read
        }
        return actual.indices.all { actual[it] == expected[it] }
    }

    private companion object {
        const val SOURCE_NAME = "source"
        const val EDITED_NAME = "edited"
        const val TARGET_NAME = "target"
        const val COMPARE_BUFFER = 64 * 1024
    }
}
