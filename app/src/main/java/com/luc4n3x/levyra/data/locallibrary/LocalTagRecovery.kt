package com.luc4n3x.levyra.data.locallibrary

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.UUID
import timber.log.Timber

internal class LocalTagRecovery(
    private val directory: File,
    private val syncDirectory: (File) -> Unit = ::fsyncDirectory
) {
    class Session(
        private val directory: File,
        extension: String,
        private val syncDirectory: (File) -> Unit
    ) {
        val source = File(directory, "$SOURCE_NAME$extension")
        val edited = File(directory, "$EDITED_NAME$extension")

        @Throws(IOException::class)
        fun markReplacing(uri: String) {
            RandomAccessFile(edited, "rw").use { it.fd.sync() }
            val pending = File(directory, "$TARGET_NAME.tmp")
            FileOutputStream(pending).use { output ->
                output.write(uri.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            if (!pending.renameTo(File(directory, TARGET_NAME))) throw IOException("recovery_marker_failed")
            syncDirectory(directory)
        }

        fun discard() {
            removeSession(directory)
        }
    }

    @Throws(IOException::class)
    fun begin(extension: String): Session {
        val session = File(directory, UUID.randomUUID().toString())
        if (!session.mkdirs()) throw IOException("recovery_directory_failed")
        syncDirectory(directory)
        directory.parentFile?.let(syncDirectory)
        return Session(session, extension, syncDirectory)
    }

    private val outgrown = HashMap<String, MutableList<File>>()

    @Volatile
    var hasUnreadableSessions = false
        private set

    @Synchronized
    fun recover(
        open: (String) -> InputStream,
        write: (String, File, (InputStream) -> Boolean) -> Unit,
        volumeMounted: (String) -> Boolean
    ): Map<String, Exception> {
        val failures = HashMap<String, Exception>()
        val media = MediaAccess(open, write, volumeMounted)
        outgrown.clear()
        val entries = directory.listFiles()
        var unreadable = entries == null && directory.isDirectory
        entries.orEmpty().forEach { session ->
            if (!recoverSession(session, media, failures)) unreadable = true
        }
        hasUnreadableSessions = unreadable
        return failures
    }

    private class MediaAccess(
        val open: (String) -> InputStream,
        val write: (String, File, (InputStream) -> Boolean) -> Unit,
        val volumeMounted: (String) -> Boolean
    )

    private fun recoverSession(session: File, media: MediaAccess, failures: MutableMap<String, Exception>): Boolean {
        val files = session.listFiles()
        if (files == null && !session.isFile) return false
        val source = files.orEmpty().firstOrNull { it.name.startsWith(SOURCE_NAME) }
        val edited = files.orEmpty().firstOrNull { it.name.startsWith(EDITED_NAME) }
        val target = files.orEmpty().firstOrNull { it.name == TARGET_NAME }
        if (target == null || source == null || edited == null) return removeSession(session)
        val uri = try {
            target.readText()
        } catch (error: IOException) {
            Timber.w(error, "Local tag recovery marker unreadable")
            return false
        }
        try {
            restore(session, uri, source, edited, media)
        } catch (error: IOException) {
            failures[uri] = error
        } catch (error: RuntimeException) {
            failures[uri] = error
        }
        return true
    }

    @Throws(IOException::class)
    private fun restore(session: File, uri: String, source: File, edited: File, media: MediaAccess) {
        val abandoned = System.currentTimeMillis() - File(session, TARGET_NAME).lastModified() > RETENTION_MS
        val state = mediaState(source, edited, { media.open(uri) }) { abandoned && media.volumeMounted(uri) }
        when (state) {
            ReplacementState.Complete, ReplacementState.Gone -> requireRemoved(session)
            ReplacementState.Interrupted -> {
                media.write(uri, source) { current ->
                    replacementState(current, source, edited) == ReplacementState.Interrupted
                }
                requireRemoved(session)
            }
            ReplacementState.Unknown -> if (abandoned) {
                requireRemoved(session)
            } else {
                Timber.w("Local tag backup kept: the media file changed since")
                outgrown.getOrPut(uri) { mutableListOf() } += session
            }
        }
    }

    @Synchronized
    @Throws(IOException::class)
    fun supersede(uri: String) {
        outgrown.remove(uri).orEmpty().forEach { session ->
            if (!removeSession(session)) throw IOException("recovery_supersede_failed")
        }
    }

    private enum class ReplacementState { Complete, Interrupted, Unknown, Gone }

    private fun mediaState(
        source: File,
        edited: File,
        open: () -> InputStream,
        droppable: () -> Boolean
    ): ReplacementState {
        val current = try {
            open()
        } catch (error: FileNotFoundException) {
            if (!droppable()) throw error
            return ReplacementState.Gone
        }
        return current.use { replacementState(it, source, edited) }
    }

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
        fun removeSession(session: File): Boolean {
            val target = File(session, TARGET_NAME)
            if (target.exists() && !target.delete()) return false
            return session.deleteRecursively()
        }

        @Throws(IOException::class)
        fun requireRemoved(session: File) {
            if (!removeSession(session)) throw IOException("recovery_cleanup_failed")
        }

        @Throws(IOException::class)
        fun fsyncDirectory(directory: File) {
            try {
                val descriptor = Os.open(directory.path, OsConstants.O_RDONLY, 0)
                try {
                    Os.fsync(descriptor)
                } finally {
                    Os.close(descriptor)
                }
            } catch (error: ErrnoException) {
                if (error.errno != OsConstants.EINVAL) throw IOException(error)
            }
        }

        const val SOURCE_NAME = "source"
        const val EDITED_NAME = "edited"
        const val TARGET_NAME = "target"
        const val COMPARE_BUFFER = 64 * 1024
        const val RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }
}
