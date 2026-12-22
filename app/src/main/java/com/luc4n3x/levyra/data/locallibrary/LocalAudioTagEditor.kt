package com.luc4n3x.levyra.data.locallibrary

import android.app.RecoverableSecurityException
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

internal class LocalAudioTagEditor(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val artworkProcessor = LocalArtworkProcessor(appContext)
    private val recovery = LocalTagRecovery(File(appContext.noBackupFilesDir, "local-tag-editor"))

    suspend fun write(row: LocalMediaEntity, edits: LocalTagEdits): LocalTagWriteResult {
        val result = withContext(Dispatchers.IO) { writeInternal(row, edits) }
        if (result is LocalTagWriteResult.Success) awaitRescan(row)
        return result
    }

    suspend fun readEmbeddedLyrics(row: LocalMediaEntity): String = withContext(Dispatchers.IO) {
        LocalDeepTagReader.readEmbeddedLyrics(appContext, row)
    }

    suspend fun recoverInterruptedWrites() {
        withContext(Dispatchers.IO) { restoreInterruptedWrites() }
    }

    private fun restoreInterruptedWrites(): Map<String, Exception> = recovery.recover(
        open = { uri -> resolver.openInputStream(Uri.parse(uri)) ?: throw FileNotFoundException("media_unavailable") },
        write = { uri, source, unchanged -> replaceContent(Uri.parse(uri), source, unchanged) },
        volumeMounted = ::volumeMounted
    ).onEach { (_, error) -> Timber.w(error, "Interrupted local tag write not restored yet") }

    private fun volumeMounted(uri: String): Boolean {
        val volume = Uri.parse(uri).pathSegments.firstOrNull()?.lowercase(Locale.ROOT) ?: return false
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            runCatching { MediaStore.getExternalVolumeNames(appContext) }.getOrDefault(emptySet())
                .any { it.lowercase(Locale.ROOT) == volume }
    }

    private fun writeInternal(row: LocalMediaEntity, edits: LocalTagEdits): LocalTagWriteResult {
        val format = LocalEmbeddedTagWriter.formatOf(row.mimeType, row.displayName)
        if (format == LocalEditableTagFormat.Unsupported) return LocalTagWriteResult.UnsupportedFormat
        val sizeLimit = localTagEditLimitBytes(Runtime.getRuntime().maxMemory())
        if (row.sizeBytes > sizeLimit) return LocalTagWriteResult.FileTooLarge

        val uri = runCatching { Uri.parse(row.contentUri) }.getOrNull()
            ?: return LocalTagWriteResult.FileUnavailable
        recoveryRefusal(uri, row.contentUri)?.let { return it }
        if (appContext.noBackupFilesDir.usableSpace < localTagWorkspaceBytes(row.sizeBytes)) {
            return LocalTagWriteResult.InsufficientSpace
        }

        val artwork = when (val edit = edits.artwork) {
            LocalArtworkEdit.Keep -> LocalArtworkWrite.Keep
            LocalArtworkEdit.Remove -> LocalArtworkWrite.Remove
            is LocalArtworkEdit.Replace -> artworkProcessor.prepare(edit.sourceUri)
                ?: return LocalTagWriteResult.InvalidArtwork
        }
        val session = try {
            createSession(uri, format)
        } catch (error: IOException) {
            Timber.w(error, "Local tag workspace unavailable")
            return LocalTagWriteResult.InsufficientSpace
        }
        return try {
            writeSession(row, edits, artwork, session, sizeLimit)
        } finally {
            if (!session.restoreFailed) session.files.discard()
        }
    }

    private fun recoveryRefusal(uri: Uri, contentUri: String): LocalTagWriteResult? {
        restoreInterruptedWrites()[contentUri]?.let { error ->
            val denied = error as? SecurityException ?: error.cause as? SecurityException
            return denied?.let { permissionResult(uri, it) ?: LocalTagWriteResult.WriteDenied }
                ?: LocalTagWriteResult.Failed
        }
        if (recovery.hasUnreadableSessions) {
            Timber.w("Local tag save refused while a recovery marker is unreadable")
            return LocalTagWriteResult.Failed
        }
        return try {
            recovery.supersede(contentUri)
            null
        } catch (error: IOException) {
            Timber.w(error, "Outgrown local tag backup could not be removed")
            LocalTagWriteResult.Failed
        }
    }

    @Throws(IOException::class)
    private fun createSession(uri: Uri, format: LocalEditableTagFormat): EditSession {
        val extension = when (format) {
            LocalEditableTagFormat.M4a -> ".m4a"
            LocalEditableTagFormat.Mp3 -> ".mp3"
            LocalEditableTagFormat.Flac -> ".flac"
            LocalEditableTagFormat.Unsupported -> ".audio"
        }
        return EditSession(uri = uri, format = format, files = recovery.begin(extension))
    }

    private fun writeSession(
        row: LocalMediaEntity,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite,
        session: EditSession,
        sizeLimit: Long
    ): LocalTagWriteResult {
        val sourceFailure = when (copySource(session.uri, session.input, sizeLimit)) {
            CopySourceResult.Ok -> null
            CopySourceResult.TooLarge -> LocalTagWriteResult.FileTooLarge
            CopySourceResult.Unavailable -> LocalTagWriteResult.FileUnavailable
            CopySourceResult.NoSpace -> LocalTagWriteResult.InsufficientSpace
        }
        if (sourceFailure != null) return sourceFailure

        val loaded = row.loadedTagEdits()
        val writerResult = try {
            LocalEmbeddedTagWriter.write(
                input = session.input,
                output = session.output,
                format = session.format,
                edits = edits,
                artwork = artwork,
                loaded = loaded
            )
        } catch (error: IOException) {
            Timber.w(error, "Local tag working copy could not be written")
            return if (session.output.usableSpace < session.input.length()) {
                LocalTagWriteResult.InsufficientSpace
            } else {
                LocalTagWriteResult.Failed
            }
        }
        writerFailure(writerResult, session.output)?.let { return it }
        if (!LocalEmbeddedTagWriter.verify(session.output, edits, artwork, session.input, loaded)) {
            Timber.w("Local tag working copy failed validation for %s", row.identityKey)
            return LocalTagWriteResult.Failed
        }

        val deepTags = LocalDeepTagReader.read(session.output)
        replaceMedia(row, session)?.let { return it }
        return successResult(row, edits, deepTags, session.output)
    }

    private fun writerFailure(
        result: LocalEmbeddedTagWriteResult,
        output: File
    ): LocalTagWriteResult? {
        if (result.success && output.length() > 0L) return null
        return when (result.reason) {
            "input_too_large" -> LocalTagWriteResult.FileTooLarge
            "unsupported_format", "unsupported_id3_version", "unsupported_id3_flags" ->
                LocalTagWriteResult.UnsupportedFormat
            "unsupported_artwork" -> LocalTagWriteResult.InvalidArtwork
            else -> LocalTagWriteResult.Failed
        }
    }

    private fun replaceMedia(row: LocalMediaEntity, session: EditSession): LocalTagWriteResult? {
        val probe = try {
            resolver.openFileDescriptor(session.uri, "rw")
        } catch (denied: SecurityException) {
            return permissionResult(session.uri, denied) ?: LocalTagWriteResult.WriteDenied
        } catch (missing: FileNotFoundException) {
            Timber.w(missing, "Local media not writable")
            return if (localFileMissing(row)) LocalTagWriteResult.FileUnavailable else LocalTagWriteResult.WriteDenied
        } ?: return LocalTagWriteResult.FileUnavailable
        runCatching { probe.close() }

        try {
            session.files.markReplacing(row.contentUri)
        } catch (error: IOException) {
            Timber.w(error, "Local tag recovery copy unavailable")
            return LocalTagWriteResult.InsufficientSpace
        }
        val outcome = replaceWithRollback(session.output, session.input) { source ->
            if (source === session.output) {
                replaceContent(session.uri, source) { current -> sameContent(current, session.input) }
            } else {
                replaceContent(session.uri, source)
            }
        }
        return when (outcome) {
            LocalReplaceOutcome.Replaced -> null
            LocalReplaceOutcome.Untouched, LocalReplaceOutcome.RolledBack -> LocalTagWriteResult.Failed
            LocalReplaceOutcome.RollbackFailed -> {
                session.restoreFailed = true
                Timber.e("Local tag restore failed for %s, original kept for recovery", row.identityKey)
                LocalTagWriteResult.Failed
            }
        }
    }

    private fun localFileMissing(row: LocalMediaEntity): Boolean {
        val path = row.filePath.trim()
        return path.isNotEmpty() && !File(path).exists()
    }

    private suspend fun awaitRescan(row: LocalMediaEntity) {
        if (row.filePath.isBlank()) return
        val mimeTypes = row.mimeType.takeIf { it.isNotBlank() }?.let { arrayOf(it) }
        val completed = withTimeoutOrNull(RESCAN_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                runCatching {
                    MediaScannerConnection.scanFile(appContext, arrayOf(row.filePath), mimeTypes) { _, _ ->
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                }.onFailure { error ->
                    Timber.w(error, "Local media rescan could not start")
                    if (continuation.isActive) continuation.resume(Unit)
                }
            }
        }
        if (completed == null) Timber.w("Local media rescan timed out for %s", row.identityKey)
    }

    private fun successResult(
        row: LocalMediaEntity,
        edits: LocalTagEdits,
        deepTags: LocalDeepTags,
        output: File
    ): LocalTagWriteResult.Success {
        val edited = row.withTagEdits(edits, deepTags)
        val writtenSize = output.length()
        val now = System.currentTimeMillis()
        return LocalTagWriteResult.Success(
            edited.copy(
                sizeBytes = writtenSize,
                contentFingerprint = localContentFingerprint(writtenSize, edited.durationMs, edited.title),
                dateModifiedMs = now,
                lastSeenAt = now
            )
        )
    }

    private fun copySource(uri: Uri, target: File, sizeLimit: Long): CopySourceResult {
        val stream = try {
            resolver.openInputStream(uri)
        } catch (error: FileNotFoundException) {
            Timber.d(error, "Local tag source missing")
            return CopySourceResult.Unavailable
        } catch (error: SecurityException) {
            Timber.d(error, "Local tag source not readable")
            return CopySourceResult.Unavailable
        } ?: return CopySourceResult.Unavailable
        return try {
            val copied = stream.use { input ->
                FileOutputStream(target).use { output ->
                    copyBounded(input, output, sizeLimit).also { output.fd.sync() }
                }
            }
            when {
                !copied -> CopySourceResult.TooLarge
                target.isFile && target.length() > 0L -> CopySourceResult.Ok
                else -> CopySourceResult.Unavailable
            }
        } catch (error: IOException) {
            Timber.d(error, "Local tag source copy failed")
            if (target.usableSpace < COPY_BUFFER) CopySourceResult.NoSpace else CopySourceResult.Unavailable
        }
    }

    @Throws(IOException::class)
    private fun copyBounded(input: java.io.InputStream, output: java.io.OutputStream, sizeLimit: Long): Boolean {
        val buffer = ByteArray(COPY_BUFFER)
        var total = 0L
        var read = input.read(buffer)
        while (read >= 0) {
            total += read
            if (total > sizeLimit) return false
            output.write(buffer, 0, read)
            read = input.read(buffer)
        }
        return true
    }

    @Throws(IOException::class)
    private fun replaceContent(uri: Uri, source: File, unchanged: ((java.io.InputStream) -> Boolean)? = null) {
        val descriptor = untouchedOnFailure {
            resolver.openFileDescriptor(uri, "rw") ?: throw FileNotFoundException("media_unavailable")
        }
        descriptor.use {
            if (unchanged != null && !untouchedOnFailure { unchanged(FileInputStream(it.fileDescriptor)) }) {
                throw LocalMediaUntouchedException()
            }
            replaceContent(it.fileDescriptor, source)
        }
    }

    @Throws(IOException::class)
    private fun replaceContent(fileDescriptor: java.io.FileDescriptor, source: File) {
        FileOutputStream(fileDescriptor).use { output ->
            val channel = output.channel
            channel.truncate(0L)
            FileInputStream(source).use { input ->
                var position = 0L
                val size = source.length()
                while (position < size) {
                    val copied = input.channel.transferTo(position, size - position, channel)
                    if (copied <= 0L) throw IOException("media_copy_stalled")
                    position += copied
                }
            }
            channel.truncate(source.length())
            channel.force(true)
            output.fd.sync()
        }
    }

    private fun permissionResult(uri: Uri, error: SecurityException): LocalTagWriteResult.PermissionRequired? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && error is RecoverableSecurityException) {
            return LocalTagWriteResult.PermissionRequired(error.userAction.actionIntent.intentSender)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return runCatching {
                MediaStore.createWriteRequest(resolver, listOf(uri)).intentSender
            }.getOrNull()?.let(LocalTagWriteResult::PermissionRequired)
        }
        return null
    }

    private class EditSession(
        val uri: Uri,
        val format: LocalEditableTagFormat,
        val files: LocalTagRecovery.Session
    ) {
        val input: File get() = files.source
        val output: File get() = files.edited
        var restoreFailed = false
    }

    private enum class CopySourceResult { Ok, TooLarge, Unavailable, NoSpace }

    private companion object {
        const val COPY_BUFFER = 128 * 1024
        const val RESCAN_TIMEOUT_MS = 5_000L
    }
}

internal enum class LocalReplaceOutcome { Replaced, Untouched, RolledBack, RollbackFailed }

internal class LocalMediaUntouchedException(cause: Exception? = null) : IOException("media_untouched", cause)

internal fun <T> untouchedOnFailure(step: () -> T): T =
    try {
        step()
    } catch (error: IOException) {
        throw LocalMediaUntouchedException(error)
    } catch (denied: SecurityException) {
        throw LocalMediaUntouchedException(denied)
    }

internal fun replaceWithRollback(edited: File, original: File, write: (File) -> Unit): LocalReplaceOutcome {
    try {
        write(edited)
        return LocalReplaceOutcome.Replaced
    } catch (untouched: LocalMediaUntouchedException) {
        Timber.w(untouched, "Local tag save skipped before writing to the media")
        return LocalReplaceOutcome.Untouched
    } catch (error: IOException) {
        Timber.w(error, "Local tag write failed, restoring original")
    } catch (error: RuntimeException) {
        Timber.w(error, "Local tag write interrupted, restoring original")
    }
    return try {
        write(original)
        LocalReplaceOutcome.RolledBack
    } catch (error: IOException) {
        Timber.e(error, "Local tag restore failed")
        LocalReplaceOutcome.RollbackFailed
    } catch (error: RuntimeException) {
        Timber.e(error, "Local tag restore interrupted")
        LocalReplaceOutcome.RollbackFailed
    }
}

internal fun sameContent(current: java.io.InputStream, expected: File): Boolean =
    expected.inputStream().use { wanted ->
        val buffer = ByteArray(SAME_CONTENT_BUFFER)
        val expectedChunk = ByteArray(SAME_CONTENT_BUFFER)
        var read = current.read(buffer)
        while (read >= 0) {
            var filled = 0
            while (filled < read) {
                val count = wanted.read(expectedChunk, filled, read - filled)
                if (count < 0) return@use false
                filled += count
            }
            for (index in 0 until read) {
                if (buffer[index] != expectedChunk[index]) return@use false
            }
            read = current.read(buffer)
        }
        wanted.read() < 0
    }

internal fun localTagEditLimitBytes(maxMemoryBytes: Long): Long =
    minOf(LocalEmbeddedTagWriter.MAX_INPUT_BYTES, maxMemoryBytes / IN_MEMORY_EDIT_COPIES)

internal fun localTagWorkspaceBytes(sizeBytes: Long): Long = sizeBytes * 2L + WORKSPACE_MARGIN_BYTES

private const val IN_MEMORY_EDIT_COPIES = 4L
private const val SAME_CONTENT_BUFFER = 64 * 1024
private const val WORKSPACE_MARGIN_BYTES = 8L * 1024L * 1024L
