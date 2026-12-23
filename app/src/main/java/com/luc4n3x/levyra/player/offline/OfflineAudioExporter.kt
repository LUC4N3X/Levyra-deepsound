@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.luc4n3x.levyra.player.offline

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.media3.datasource.cache.CacheSpan
import com.luc4n3x.levyra.data.DownloadFolderAccess
import com.luc4n3x.levyra.data.LevyraVaultOperationMutex
import com.luc4n3x.levyra.data.LyricsMatcher
import com.luc4n3x.levyra.data.LyricsRepository
import com.luc4n3x.levyra.data.PlaybackResolver
import com.luc4n3x.levyra.data.hqaudio.FlacStreamInfo
import com.luc4n3x.levyra.data.PlaybackSourceIdentity
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.SponsorBlockRepository
import com.luc4n3x.levyra.data.encodeOfflineSponsorSegments
import com.luc4n3x.levyra.player.GooglevideoMediaNetwork
import com.luc4n3x.levyra.data.collections.PersonalCollectionNetworkPolicy
import com.luc4n3x.levyra.data.collections.PersonalCollectionRepository
import com.luc4n3x.levyra.data.collections.personalCollectionIdOf
import com.luc4n3x.levyra.data.collections.stableHash
import com.luc4n3x.levyra.data.YoutubeStreamCapability
import com.luc4n3x.levyra.data.local.DownloadEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.apple.AppleMetadataEnricher
import com.luc4n3x.levyra.domain.LevyraDownloadDestination
import com.luc4n3x.levyra.domain.LevyraDownloadFolderMode
import com.luc4n3x.levyra.domain.LevyraDownloadPreset
import com.luc4n3x.levyra.domain.LevyraDownloadSettings
import com.luc4n3x.levyra.domain.DownloadOwnership
import com.luc4n3x.levyra.domain.DownloadQualityChoice
import com.luc4n3x.levyra.domain.DownloadQualitySource
import com.luc4n3x.levyra.domain.DownloadQualityUnavailableException
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.LevyraMediaCache
import com.luc4n3x.levyra.player.LevyraPlaybackCacheKey
import com.luc4n3x.levyra.player.offline.tagging.LevyraM4aTagWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.HttpUrl
import okhttp3.Request
import com.luc4n3x.levyra.data.hqaudio.HighQualityProviderHttpClient
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanDownloader
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanStreamRegistry
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoDownloader
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamRegistry
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalDashManifest
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalNetwork
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.CoroutineContext
import timber.log.Timber

internal const val DEFAULT_PARALLEL_RANGE_CHUNK_BYTES = 2L * 1024L * 1024L
internal const val MIN_PARALLEL_AUDIO_BYTES = 2L * 1024L * 1024L
internal const val FAST_METADATA_EMBED_MAX_BYTES = 32L * 1024L * 1024L
internal const val FAST_METADATA_EMBED_MAX_DURATION_MS = 20L * 60L * 1000L
private const val EMBEDDED_LYRICS_FETCH_TIMEOUT_MS = 8_000L
private const val RANGE_ALIGNMENT_BYTES = 256L * 1024L
internal const val DEFAULT_STREAM_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Mobile Safari/537.36"

internal data class AudioDownloadRange(
    val start: Long,
    val endInclusive: Long
) {
    val length: Long
        get() = endInclusive - start + 1L
}

internal fun planParallelAudioRanges(
    contentLength: Long,
    chunkSize: Long = DEFAULT_PARALLEL_RANGE_CHUNK_BYTES,
    minLength: Long = MIN_PARALLEL_AUDIO_BYTES
): List<AudioDownloadRange> {
    if (contentLength < minLength || chunkSize <= 0L) return emptyList()
    val ranges = mutableListOf<AudioDownloadRange>()
    var start = 0L
    while (start < contentLength) {
        val end = minOf(start + chunkSize - 1L, contentLength - 1L)
        ranges += AudioDownloadRange(start = start, endInclusive = end)
        start = end + 1L
    }
    return ranges
}

internal fun offlineSourceDiagnostics(url: String): String {
    val query = url.substringAfter('?', "")
    fun parameter(name: String): String? = query.split('&')
        .firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')
        ?.takeIf { it.isNotEmpty() }
    val itag = parameter("itag") ?: "-"
    val mime = parameter("mime")?.replace("%2F", "/") ?: "-"
    val clen = parameter("clen") ?: "-"
    val ratebypass = parameter("ratebypass") ?: "-"
    val proofOfOrigin = if (parameter("pot").isNullOrBlank()) "no" else "yes"
    return "itag=$itag mime=$mime clen=$clen ratebypass=$ratebypass pot=$proofOfOrigin"
}

internal fun rangedDownloadMinLength(url: String): Long {
    return if (YoutubeStreamCapability.servesCompleteStream(url)) MIN_PARALLEL_AUDIO_BYTES else 1L
}

internal fun parallelAudioChunkSize(contentLength: Long): Long {
    if (contentLength <= 0L) return DEFAULT_PARALLEL_RANGE_CHUNK_BYTES
    val oneMb = 1024L * 1024L
    val concurrency = parallelAudioConcurrency(contentLength).coerceAtLeast(1)
    val targetRanges = (concurrency * 2).coerceIn(16, 64)
    val rawSize = (contentLength + targetRanges - 1L) / targetRanges
    val alignedSize = ((rawSize + RANGE_ALIGNMENT_BYTES - 1L) / RANGE_ALIGNMENT_BYTES) * RANGE_ALIGNMENT_BYTES
    return alignedSize.coerceIn(oneMb, 8L * oneMb)
}

internal fun parallelAudioConcurrency(contentLength: Long): Int {
    val oneMb = 1024L * 1024L
    return when {
        contentLength >= 512L * oneMb -> 24
        contentLength >= 192L * oneMb -> 22
        contentLength >= 96L * oneMb -> 20
        contentLength >= 24L * oneMb -> 16
        else -> 12
    }
}

internal fun mergeAudioRanges(ranges: List<AudioDownloadRange>): List<AudioDownloadRange> {
    if (ranges.isEmpty()) return emptyList()
    val sorted = ranges
        .filter { it.length > 0L }
        .sortedBy { it.start }
    if (sorted.isEmpty()) return emptyList()
    val merged = mutableListOf<AudioDownloadRange>()
    var current = sorted.first()
    for (next in sorted.drop(1)) {
        if (next.start <= current.endInclusive + 1L) {
            current = AudioDownloadRange(current.start, maxOf(current.endInclusive, next.endInclusive))
        } else {
            merged += current
            current = next
        }
    }
    merged += current
    return merged
}

internal fun splitAudioRange(range: AudioDownloadRange, chunkSize: Long): List<AudioDownloadRange> {
    if (range.length <= 0L || chunkSize <= 0L) return emptyList()
    val chunks = mutableListOf<AudioDownloadRange>()
    var start = range.start
    while (start <= range.endInclusive) {
        val end = minOf(start + chunkSize - 1L, range.endInclusive)
        chunks += AudioDownloadRange(start, end)
        start = end + 1L
    }
    return chunks
}

internal fun missingAudioRanges(
    contentLength: Long,
    coveredRanges: List<AudioDownloadRange>,
    chunkSize: Long
): List<AudioDownloadRange> {
    if (contentLength <= 0L || chunkSize <= 0L) return emptyList()
    val bounded = coveredRanges.mapNotNull { range ->
        val start = range.start.coerceIn(0L, contentLength)
        val end = range.endInclusive.coerceIn(-1L, contentLength - 1L)
        if (start > end) null else AudioDownloadRange(start, end)
    }
    val merged = mergeAudioRanges(bounded)
    val missing = mutableListOf<AudioDownloadRange>()
    var cursor = 0L
    for (range in merged) {
        if (range.start > cursor) missing += AudioDownloadRange(cursor, range.start - 1L)
        cursor = maxOf(cursor, range.endInclusive + 1L)
        if (cursor >= contentLength) break
    }
    if (cursor < contentLength) missing += AudioDownloadRange(cursor, contentLength - 1L)
    return missing.flatMap { splitAudioRange(it, chunkSize) }
}

internal fun isUsableAudioRangeResponse(
    code: Int,
    bodyLength: Long,
    contentRange: String,
    range: AudioDownloadRange,
    rangeParamApplied: Boolean
): Boolean {
    if (code == 206) {
        if (bodyLength > 0L && bodyLength != range.length) return false
        if (contentRange.isBlank()) return true
        val bounds = contentRange.substringAfter("bytes", contentRange)
            .substringBefore('/')
            .trim()
            .split('-', limit = 2)
        val start = bounds.getOrNull(0)?.trim()?.toLongOrNull()
        val end = bounds.getOrNull(1)?.trim()?.toLongOrNull()
        return start == range.start && end == range.endInclusive
    }
    if (!rangeParamApplied || code !in 200..299) return false
    if (bodyLength != range.length) return false
    if (contentRange.isBlank()) return true
    return contentRange.contains("${range.start}-${range.endInclusive}") &&
        contentRange.substringAfterLast('/').toLongOrNull() != null
}

internal fun audioContentLengthFromUrl(url: String): Long {
    return url.toHttpUrlOrNull()
        ?.queryParameter("clen")
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
        ?: Regex("(?:[?&]|%26)clen(?:=|%3D)(\\d+)", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        ?: -1L
}

internal fun audioContentTypeFromUrl(url: String): String {
    return url.toHttpUrlOrNull()
        ?.queryParameter("mime")
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase(Locale.US)
        .orEmpty()
}

internal fun audioItagFromUrl(url: String): String {
    return url.toHttpUrlOrNull()
        ?.queryParameter("itag")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: Regex("(?:[?&])itag=(\\d+)").find(url)?.groupValues?.getOrNull(1)
        ?: ""
}

internal data class OfflineStreamIdentity(
    val videoId: String,
    val itag: String,
    val contentLength: Long,
    val mimeType: String
)

internal fun offlineStreamIdentity(url: String, videoId: String): OfflineStreamIdentity {
    return OfflineStreamIdentity(
        videoId = videoId.trim(),
        itag = audioItagFromUrl(url),
        contentLength = audioContentLengthFromUrl(url),
        mimeType = audioContentTypeFromUrl(url)
    )
}

internal fun serializeOfflineStreamIdentity(identity: OfflineStreamIdentity): String {
    return listOf(identity.videoId, identity.itag, identity.contentLength.toString(), identity.mimeType)
        .joinToString("\n")
}

internal fun parseOfflineStreamIdentity(raw: String): OfflineStreamIdentity? {
    val parts = raw.split("\n")
    if (parts.size < 4) return null
    val contentLength = parts[2].toLongOrNull() ?: return null
    return OfflineStreamIdentity(videoId = parts[0], itag = parts[1], contentLength = contentLength, mimeType = parts[3])
}

internal fun openStagedRangeOutput(file: File): FileChannel =
    FileChannel.open(file.toPath(), StandardOpenOption.WRITE)

internal fun keepsResumableDownloadOnCancel(resumable: Boolean, fileName: String): Boolean =
    resumable && isOfflineResumeArtifact(fileName)

internal class ParallelRangeJournal private constructor(
    val file: File,
    private val log: File,
    private val identity: OfflineStreamIdentity
) {
    fun completedRanges(contentLength: Long): List<AudioDownloadRange> {
        if (!log.isFile) return emptyList()
        return mergeAudioRanges(
            log.readLines(Charsets.UTF_8).drop(IDENTITY_LINES).mapNotNull { line ->
                val start = line.substringBefore('-').toLongOrNull()
                val end = line.substringAfter('-', "").toLongOrNull()
                if (start == null || end == null || start < 0L || end < start || end >= contentLength) null
                else AudioDownloadRange(start, end)
            }
        )
    }

    fun coversWholeFile(contentLength: Long): Boolean =
        completedRanges(contentLength) == listOf(AudioDownloadRange(0L, contentLength - 1L))

    @Synchronized
    fun record(range: AudioDownloadRange) {
        if (!log.isFile) log.writeText(serializeOfflineStreamIdentity(identity) + "\n", Charsets.UTF_8)
        log.appendText("${range.start}-${range.endInclusive}\n", Charsets.UTF_8)
    }

    fun discard() {
        runCatching { file.delete() }
        runCatching { log.delete() }
    }

    companion object {
        private const val IDENTITY_LINES = 4

        fun open(file: File, identity: OfflineStreamIdentity, contentLength: Long): ParallelRangeJournal {
            val log = File(file.parentFile, "${file.name}.id")
            val stored = log.takeIf { it.isFile }
                ?.let { runCatching { parseOfflineStreamIdentity(it.readText(Charsets.UTF_8)) }.getOrNull() }
            val journal = ParallelRangeJournal(file, log, identity)
            if (stored != identity || !file.isFile || file.length() != contentLength) journal.discard()
            return journal
        }
    }
}

internal fun resumableBytesForStreamIdentity(
    existingBytes: Long,
    storedIdentity: OfflineStreamIdentity?,
    currentIdentity: OfflineStreamIdentity
): Long {
    if (existingBytes <= 0L) return 0L
    if (storedIdentity == null) return 0L
    return if (storedIdentity == currentIdentity) existingBytes else 0L
}

internal const val PERSONAL_COLLECTION_STREAM_ONLY = "personal_collection_stream_only"
internal const val PERSONAL_COLLECTION_NOT_AUDIO = "personal_collection_not_audio"
internal const val PERSONAL_COLLECTION_TOO_LARGE = "personal_collection_too_large"

internal fun isPersonalCollectionStreamingOnly(url: String): Boolean {
    val path = url.substringBefore('#').substringBefore('?').lowercase(Locale.US)
    return path.endsWith(".m3u8") || path.endsWith(".mpd")
}

private val personalCollectionContainers = mapOf(
    "mp3" to AudioContainer("mp3", "audio/mpeg", false),
    "m4a" to AudioContainer("m4a", "audio/mp4", false),
    "aac" to AudioContainer("aac", "audio/aac", false),
    "flac" to AudioContainer("flac", "audio/flac", false),
    "ogg" to AudioContainer("ogg", "audio/ogg", false),
    "opus" to AudioContainer("opus", "audio/ogg", false),
    "wav" to AudioContainer("wav", "audio/wav", false),
    "webm" to AudioContainer("webm", "audio/webm", false)
)

private val personalCollectionMimeExtensions = mapOf(
    "audio/mpeg" to "mp3",
    "audio/mp3" to "mp3",
    "audio/mp4" to "m4a",
    "audio/x-m4a" to "m4a",
    "audio/m4a" to "m4a",
    "audio/aac" to "aac",
    "audio/aacp" to "aac",
    "audio/flac" to "flac",
    "audio/x-flac" to "flac",
    "audio/ogg" to "ogg",
    "application/ogg" to "ogg",
    "audio/opus" to "opus",
    "audio/wav" to "wav",
    "audio/x-wav" to "wav",
    "audio/wave" to "wav",
    "audio/webm" to "webm"
)

private val personalCollectionPathExtensions = mapOf(
    "mp3" to "mp3", "m4a" to "m4a", "m4b" to "m4a", "mp4" to "m4a", "aac" to "aac", "flac" to "flac",
    "ogg" to "ogg", "oga" to "ogg", "opus" to "opus", "wav" to "wav", "webm" to "webm", "weba" to "webm"
)

private fun personalCollectionContainer(contentType: String, path: String): AudioContainer? {
    val fromPath = personalCollectionPathExtensions[path.substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.US)]
    val extension = personalCollectionMimeExtensions[contentType]
        ?: fromPath?.takeIf { contentType.isBlank() || contentType == "application/octet-stream" || contentType == "binary/octet-stream" }
        ?: return null
    if (extension == "ogg" && fromPath == "opus") return personalCollectionContainers["opus"]
    return personalCollectionContainers[extension]
}

internal fun personalCollectionDownloadExtension(contentType: String, path: String): String? =
    personalCollectionContainer(contentType.substringBefore(';').trim().lowercase(Locale.US), path)?.extension

internal fun isMp4AudioExportUrl(url: String): Boolean {
    val clean = url.trim().lowercase(Locale.US)
    val path = clean.substringBefore('?').substringBefore('#')
    val mime = audioContentTypeFromUrl(clean)
    return mime == "audio/mp4" ||
        clean.contains("mime=audio%2fmp4") ||
        clean.contains("mime=audio/mp4") ||
        path.endsWith(".m4a")
}

internal fun isMp4AudioSource(contentType: String, url: String): Boolean {
    val normalizedType = contentType.substringBefore(';').trim().lowercase(Locale.US)
    if (normalizedType.startsWith("video/")) return false
    if (normalizedType.isNotBlank()) {
        return normalizedType == "audio/mp4" ||
            normalizedType == "audio/m4a" ||
            normalizedType == "audio/x-m4a"
    }
    return isMp4AudioExportUrl(url)
}

internal fun isMuxedMp4Source(contentType: String, url: String): Boolean {
    val normalizedType = contentType.substringBefore(';').trim().lowercase(Locale.US)
    if (normalizedType.isNotBlank()) return normalizedType == "video/mp4"
    return audioContentTypeFromUrl(url) == "video/mp4"
}

internal fun isSupportedOfflineSource(contentType: String, url: String): Boolean {
    return isMp4AudioSource(contentType, url) || isMuxedMp4Source(contentType, url)
}

private const val TIDAL_VERIFICATION_FAILURE = "TIDAL FLAC download failed verification"
private const val JUMO_VERIFICATION_FAILURE = "Jumo FLAC download failed verification"
private const val CYAN_VERIFICATION_FAILURE = "Cyan FLAC download failed verification"

internal fun isUnsupportedOfflineAudioSource(error: Throwable): Boolean {
    var current: Throwable? = error
    while (current != null) {
        val message = current.message.orEmpty()
        if (
            message.contains("Offline export requires an M4A audio source", ignoreCase = true) ||
            message.contains("Offline export received a non-audio MP4 source", ignoreCase = true) ||
            message.contains(TIDAL_VERIFICATION_FAILURE, ignoreCase = true) ||
            message.contains(JUMO_VERIFICATION_FAILURE, ignoreCase = true) ||
            message.contains(CYAN_VERIFICATION_FAILURE, ignoreCase = true)
        ) {
            return true
        }
        current = current.cause
    }
    return false
}

internal fun isRejectedOfflinePlaybackSource(error: Throwable): Boolean {
    val rejectedStatus = Regex(
        """\b(?:HTTP|Response code)\s*:?\s*(403|404|410|416|429)\b""",
        RegexOption.IGNORE_CASE
    )
    var current: Throwable? = error
    while (current != null) {
        val message = current.message.orEmpty()
        val value = message.lowercase(Locale.US)
        if (
            rejectedStatus.containsMatchIn(message) ||
            value.contains("sign in to confirm") ||
            value.contains("confirm you're not a bot") ||
            value.contains("confirm you’re not a bot") ||
            value.contains("confirm you are not a bot") ||
            value.contains("accedi per confermare") ||
            value.contains("potoken") ||
            value.contains("po token") ||
            value.contains("n-transform") ||
            value.contains("signature")
        ) {
            return true
        }
        current = current.cause
    }
    return false
}

internal fun offlineRangeConcurrency(url: String, requested: Int): Int {
    val safeRequested = requested.coerceAtLeast(1)
    return if (url.contains("googlevideo.com", ignoreCase = true)) {
        minOf(safeRequested, 4)
    } else {
        safeRequested
    }
}

internal fun hasProofOfOriginToken(url: String): Boolean =
    url.toHttpUrlOrNull()?.queryParameter("pot")?.isNotBlank() == true

internal fun shouldUseParallelOfflineRanges(source: String): Boolean =
    !source.contains("Android Reel", ignoreCase = true)

internal fun audioContentLengthFromRangeHeader(contentRange: String): Long {
    return contentRange.substringAfterLast('/', "")
        .trim()
        .toLongOrNull()
        ?.takeIf { it > 0L }
        ?: -1L
}

internal fun stripAudioRangeParameters(url: String): String {
    val fragmentIndex = url.indexOf('#')
    val fragment = if (fragmentIndex >= 0) url.substring(fragmentIndex) else ""
    val source = if (fragmentIndex >= 0) url.substring(0, fragmentIndex) else url
    val queryIndex = source.indexOf('?')
    if (queryIndex < 0) return url
    val base = source.substring(0, queryIndex)
    val query = source.substring(queryIndex + 1)
    val retained = query
        .split('&')
        .filterNot { parameter -> parameter.substringBefore('=').equals("range", ignoreCase = true) }
    val normalized = if (retained.isEmpty()) base else "$base?${retained.joinToString("&")}"
    return normalized + fragment
}

internal fun shouldEmbedFastMetadata(fileLength: Long, durationMs: Long = 0L): Boolean {
    val durationIsFast = durationMs <= 0L || durationMs <= FAST_METADATA_EMBED_MAX_DURATION_MS
    return durationIsFast && fileLength in 1L..FAST_METADATA_EMBED_MAX_BYTES
}

internal fun offlineDownloadTaskFileKey(taskKey: String): String {
    return taskKey.trim()
        .ifBlank { "unknown" }
        .replace(Regex("[^A-Za-z0-9_.-]+"), "_")
        .take(120)
}

internal class DownloadRateLimiter(
    maxRateKbps: Int,
    private val nanoTime: () -> Long = System::nanoTime,
    private val sleepNanos: suspend (Long) -> Unit = { nanos ->
        if (nanos > 0L) delay((nanos + 999_999L) / 1_000_000L)
    }
) {
    private val maxBytesPerSecond = maxRateKbps.toLong().coerceAtLeast(0L) * 125L
    private val mutex = Mutex()
    private var nextCompletionAtNanos = nanoTime()

    suspend fun consume(bytes: Int) {
        if (maxBytesPerSecond <= 0L || bytes <= 0) return
        val waitNanos = mutex.withLock {
            val now = nanoTime()
            val startAt = maxOf(now, nextCompletionAtNanos)
            val transferNanos = (
                bytes.toLong() * 1_000_000_000L + maxBytesPerSecond - 1L
            ) / maxBytesPerSecond
            val completionAt = startAt + transferNanos
            nextCompletionAtNanos = completionAt
            (completionAt - now).coerceAtLeast(0L)
        }
        sleepNanos(waitNanos)
    }
}

class OfflineAudioExporter(
    private val context: Context,
    private val resolver: PlaybackResolver,
    private val client: OkHttpClient = LevyraHttpClientFactory.download(),
    private val progress: suspend (Int) -> Unit = {},
    private val taskKey: String = "",
    private val settings: LevyraDownloadSettings = LevyraDownloadSettings(),
    private val downloadQualityKey: String = settings.storedQualityKey(),
    private val ownership: DownloadOwnership = DownloadOwnership.MANUAL,
    private val qualityChoice: DownloadQualityChoice? = null
) {
    private val rateLimiter = DownloadRateLimiter(settings.effectiveRateKbps)
    private val appleMetadataEnricher = AppleMetadataEnricher(context)
    private val lyricsRepository = LyricsRepository(context)
    private val audioStore = OfflineAudioStore(context.filesDir)
    val embeddedMetadataWriterReady: Boolean
        get() = LevyraM4aTagWriter.isAvailable

    suspend fun export(track: Track): OfflineExportResult = withContext(Dispatchers.IO) {
        reportProgress(1)
        val forceQualityResolution = settings.resolverAudioQuality != null
        val reuseLossless = resolver.prefersLosslessAudio() &&
            !settings.resolverAudioQuality.equals("Low", ignoreCase = true) && track.hasFreshVerifiedLosslessSource()
        val reuseResolved = if (qualityChoice != null) {
            reusesChosenQuality(track, qualityChoice)
        } else {
            reuseLossless || (
                track.streamUrl.isNotBlank() &&
                    !forceQualityResolution &&
                    !resolver.prefersLosslessAudio() &&
                    isMp4AudioExportUrl(track.streamUrl)
                )
        }
        var playable = if (reuseResolved) {
            track
        } else {
            reportProgress(4)
            resolveOfflineSource(track)
        }
        if (playable.streamUrl.isBlank()) throw IOException("Stream audio non disponibile")
        reportProgress(10)
        val workspace = audioStore.stagingWorkspace()
        Timber.i("Offline export started: %s", track.title)
        cleanupWorkspace(workspace)
        var metadataTrack = mergeOfflineMetadataTrack(track, playable)
        if (settings.embedMetadata && needsAppleMetadataEnrichment(metadataTrack)) {
            val enriched = try {
                appleMetadataEnricher.enrich(metadataTrack, timeoutMs = 3_500L)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Timber.d(error, "Apple metadata enrichment skipped for %s", metadataTrack.title)
                null
            }
            if (enriched != null) {
                metadataTrack = enriched
            }
        }
        val metadataSeed = metadataTrack
        val prepareMetadata = !playable.hasVerifiedLosslessSource() && settings.embedMetadata && (metadataSeed.durationMs <= 0L || metadataSeed.durationMs <= FAST_METADATA_EMBED_MAX_DURATION_MS)
        val artworkDeferred = if (prepareMetadata && settings.embedArtwork) async(Dispatchers.IO) { downloadArtwork(metadataSeed) } else null
        val lyricsDeferred = if (prepareMetadata) async(Dispatchers.IO) { loadLyricsForMetadata(metadataSeed) } else null
        try {
            val downloaded = runCatching {
                downloadAudio(playable, workspace)
            }.getOrElse { firstError ->
                if (firstError is CancellationException || isOfflineStorageExhausted(firstError)) throw firstError
                val canRefresh = track.id.isNotBlank() || track.videoUrl.isNotBlank()
                if (!canRefresh) throw firstError
                if (isUnsupportedOfflineAudioSource(firstError) || isRejectedOfflinePlaybackSource(firstError)) {
                    resolver.reportPlaybackFailure(
                        track = playable,
                        isVideoMode = false,
                        reason = firstError.message.orEmpty().ifBlank { "offline export source rejected" },
                        isOfflineExport = true,
                        audioQuality = downloadResolverAudioQuality(qualityChoice?.source, settings)
                    )
                    releaseOfflineCacheSeed(playable)
                }
                reportProgress(7)
                playable = resolveOfflineSource(track)
                metadataTrack = mergeOfflineMetadataTrack(metadataSeed, playable)
                reportProgress(10)
                downloadAudio(playable, workspace)
            }
            if (!downloaded.container.supportsEmbeddedMetadata) {
                if (downloaded.container.extension != "flac" || !playable.hasVerifiedLosslessSource()) {
                    throw IOException("Offline export requires an M4A audio source")
                }
            }
            var embeddedFile: PreparedAudioFile? = null
            var keepsResumableFile = false
            val audioFile = if (downloaded.requiresAudioExtraction) {
                extractAudioTrack(downloaded.file, downloaded.container, workspace)
            } else {
                downloaded.file
            }
            try {
                val canEmbedMetadata = settings.embedMetadata &&
                    downloaded.container.supportsEmbeddedMetadata &&
                    shouldEmbedFastMetadata(audioFile.length(), metadataTrack.durationMs)
                reportProgress(84)
                val artwork = if (canEmbedMetadata) artworkDeferred?.await() else null
                val lyrics = if (canEmbedMetadata) lyricsDeferred?.await().orEmpty() else ""
                reportProgress(88)
                embeddedFile = maybeEmbedMetadata(audioFile, metadataTrack, artwork, lyrics, downloaded.container, workspace)
                reportProgress(90)
                if (settings.verifyFile || embeddedFile.container.extension == "flac") {
                    verifyAudioFile(embeddedFile.file, embeddedFile.container)
                }
                reportProgress(92)
                val sponsorSegments = offlineSponsorSegments(playable)
                val fileName = buildFileName(metadataTrack, embeddedFile.container.extension)
                val stored = storeFinishedAudio(embeddedFile.file, track, metadataTrack, embeddedFile.container)
                withContext(NonCancellable) {
                    persistDownload(track, metadataTrack, fileName, stored.uri, embeddedFile.container,
                        embeddedFile.fileMetadataEmbedded, sponsorSegments)
                }
                releaseOfflineCacheSeed(playable)
                Timber.i("Offline export completed: %s", fileName)
                reportProgress(100)
                OfflineExportResult(
                    uri = stored.uri,
                    fileName = fileName,
                    fileMetadataEmbedded = embeddedFile.fileMetadataEmbedded,
                    mimeType = embeddedFile.container.mimeType,
                    destinationLabel = stored.destinationLabel,
                    deliveredQuality = playable.deliveredDownloadQuality()
                )
            } catch (error: CancellationException) {
                keepsResumableFile = keepsResumableDownloadOnCancel(settings.resumable, downloaded.file.name)
                throw error
            } finally {
                if (!keepsResumableFile) {
                    runCatching { downloaded.file.delete() }
                    runCatching { resumeIdentitySidecar(downloaded.file).delete() }
                }
                if (audioFile != downloaded.file) runCatching { audioFile.delete() }
                embeddedFile?.file
                    ?.takeIf { it != downloaded.file && it != audioFile }
                    ?.let { runCatching { it.delete() } }
            }
        } finally {
            artworkDeferred?.cancel()
            lyricsDeferred?.cancel()
        }
    }

    suspend fun exportPersonalCollectionTrack(track: Track): OfflineExportResult = withContext(Dispatchers.IO) {
        reportProgress(1)
        val playable = PersonalCollectionRepository.get(context).resolveForDownload(track)
        val sourceUrl = playable.streamUrl
        if (isPersonalCollectionStreamingOnly(sourceUrl)) throw IOException(PERSONAL_COLLECTION_STREAM_ONLY)
        reportProgress(8)
        val workspace = audioStore.stagingWorkspace()
        cleanupWorkspace(workspace)
        val partial = resumablePartialFile(workspace, AudioContainer("audio", "application/octet-stream", false))
        val identityFile = resumeIdentitySidecar(partial)
        val downloaded = downloadPersonalCollectionAudio(playable, sourceUrl, partial, identityFile, workspace)
        try {
            if (settings.verifyFile) verifyAudioFile(downloaded.file, downloaded.container)
            reportProgress(90)
            val fileName = buildFileName(playable, downloaded.container.extension)
            val stored = storeFinishedAudio(downloaded.file, track, playable, downloaded.container)
            withContext(NonCancellable) {
                persistDownload(track, playable, fileName, stored.uri, downloaded.container, embeddedMetadata = false)
            }
            reportProgress(100)
            OfflineExportResult(
                uri = stored.uri,
                fileName = fileName,
                fileMetadataEmbedded = false,
                mimeType = downloaded.container.mimeType,
                destinationLabel = stored.destinationLabel
            )
        } finally {
            runCatching { downloaded.file.delete() }
            runCatching { identityFile.delete() }
        }
    }

    private suspend fun downloadPersonalCollectionAudio(
        track: Track,
        sourceUrl: String,
        partial: File,
        identityFile: File,
        workspace: File
    ): DownloadedAudio {
        val identityKey = "${track.id}|${stableHash(sourceUrl, 32)}"
        val resumeFrom = personalCollectionResumeOffset(partial, identityFile, identityKey)
        val request = personalCollectionDownloadRequest(track, sourceUrl, resumeFrom)
        return executeCancellable(request) { response ->
            consumePersonalCollectionResponse(response, partial, identityFile, workspace, identityKey, resumeFrom)
        }
    }

    private fun personalCollectionResumeOffset(partial: File, identityFile: File, identityKey: String): Long {
        val storedBytes = partial.takeIf { settings.resumable && it.isFile }?.length() ?: 0L
        val storedIdentity = readResumeIdentity(identityFile)
        val reusable = storedBytes > 0L && storedIdentity?.videoId == identityKey && storedIdentity.contentLength > storedBytes
        if (reusable) return storedBytes
        discardPartial(partial, identityFile)
        return 0L
    }

    private fun personalCollectionDownloadRequest(track: Track, sourceUrl: String, resumeFrom: Long): Request =
        Request.Builder()
            .url(sourceUrl)
            .header("Accept", "audio/*,*/*;q=0.8")
            .header("Accept-Encoding", "identity")
            .header(PersonalCollectionNetworkPolicy.COLLECTION_HEADER, personalCollectionIdOf(track.id).orEmpty())
            .apply { if (resumeFrom > 0L) header("Range", "bytes=$resumeFrom-") }
            .build()

    private suspend fun consumePersonalCollectionResponse(
        response: Response,
        partial: File,
        identityFile: File,
        workspace: File,
        identityKey: String,
        resumeFrom: Long
    ): DownloadedAudio {
        if (!response.isSuccessful) throw IOException("Download audio fallito: HTTP ${response.code}")
        val contentType = response.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase(Locale.US)
        val container = personalCollectionContainer(contentType, response.request.url.encodedPath)
            ?: throw IOException(PERSONAL_COLLECTION_NOT_AUDIO)
        val body = response.body
        val contentRange = response.header("Content-Range").orEmpty()
        val append = resumeFrom > 0L && response.code == 206 &&
            contentRange.substringAfter("bytes", "").trim().startsWith("$resumeFrom-")
        if (!append) discardPartial(partial, identityFile)
        val baseBytes = if (append) resumeFrom else 0L
        val totalLength = contentRange.substringAfterLast('/').toLongOrNull()
            ?: body.contentLength().takeIf { it > 0L }?.plus(baseBytes)
            ?: -1L
        preparePersonalCollectionDownload(workspace, identityFile, identityKey, container, totalLength, baseBytes)
        copyPersonalCollectionAudio(body.byteStream(), partial, append, baseBytes, totalLength)
        validatePersonalCollectionAudio(partial, identityFile)
        reportProgress(84)
        return DownloadedAudio(partial, container, requiresAudioExtraction = false)
    }

    private fun preparePersonalCollectionDownload(
        workspace: File,
        identityFile: File,
        identityKey: String,
        container: AudioContainer,
        totalLength: Long,
        baseBytes: Long
    ) {
        if (totalLength > MAX_AUDIO_BYTES) throw IOException(PERSONAL_COLLECTION_TOO_LARGE)
        ensureStorageAvailable(workspace, totalLength, baseBytes, requiresAudioExtraction = false)
        if (totalLength > 0L) {
            writeResumeIdentity(identityFile, OfflineStreamIdentity(identityKey, "", totalLength, container.mimeType))
        }
    }

    private suspend fun copyPersonalCollectionAudio(
        input: java.io.InputStream,
        partial: File,
        append: Boolean,
        baseBytes: Long,
        totalLength: Long
    ) = input.use { source ->
        FileOutputStream(partial, append).use { output ->
            val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
            var total = baseBytes
            var lastProgress = downloadProgress(total, totalLength)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = source.read(buffer)
                if (read < 0) break
                rateLimiter.consume(read)
                total += read.toLong()
                if (total > MAX_AUDIO_BYTES) throw IOException(PERSONAL_COLLECTION_TOO_LARGE)
                output.write(buffer, 0, read)
                val nextProgress = downloadProgress(total, totalLength)
                if (nextProgress > lastProgress) {
                    lastProgress = nextProgress
                    reportProgress(nextProgress)
                }
            }
            output.flush()
            if (totalLength > 0L && total != totalLength) {
                throw IOException("Download non valido: $total/$totalLength byte")
            }
        }
    }

    private fun validatePersonalCollectionAudio(partial: File, identityFile: File) {
        if (partial.length() >= MIN_VALID_AUDIO_BYTES) return
        discardPartial(partial, identityFile)
        throw IOException(PERSONAL_COLLECTION_NOT_AUDIO)
    }

    private fun reusesChosenQuality(track: Track, choice: DownloadQualityChoice): Boolean =
        track.streamUrl.isNotBlank() && choice.isSatisfiedBy(track) &&
            (choice.source != DownloadQualitySource.Lossless || track.hasFreshVerifiedLosslessSource())

    private suspend fun resolveOfflineSource(track: Track): Track {
        val choice = qualityChoice ?: return resolver.resolveForOffline(track.copy(streamUrl = ""), settings.resolverAudioQuality)
        val resolved = resolver.resolveForOffline(
            track.copy(streamUrl = ""),
            downloadResolverAudioQuality(choice.source, settings),
            choice.source
        )
        if (!choice.isSatisfiedBy(resolved)) throw DownloadQualityUnavailableException()
        return resolved
    }

    private suspend fun downloadAudio(track: Track, workspace: File): DownloadedAudio {
        var lastError: IOException? = null
        val rangeAttempts = listOf(false, true, false)
        for ((index, useRange) in rangeAttempts.withIndex()) {
            try {
                return downloadAudioAttempt(track, workspace, useRange)
            } catch (error: IOException) {
                lastError = error
                if (isOfflineStorageExhausted(error) || isUnsupportedOfflineAudioSource(error) || isRejectedOfflinePlaybackSource(error)) throw error
                if (index < rangeAttempts.lastIndex) delay(350L * (index + 1))
            }
        }
        throw lastError ?: IOException("Download audio non riuscito")
    }

    private suspend fun downloadAudioAttempt(track: Track, workspace: File, useRange: Boolean): DownloadedAudio {
        reportProgress(12)
        if (track.hasVerifiedTidalDashSource()) return downloadTidalDash(track, workspace)
        if (track.hasVerifiedJumoSource()) return downloadJumo(track, workspace)
        if (track.hasVerifiedCyanSource()) return downloadCyan(track, workspace)
        val sourceUrl = stripAudioRangeParameters(track.streamUrl)
        val probe = probeAudio(sourceUrl)
        val expectedLength = probe.contentLength
        val contentType = probe.contentType
        val lossless = allowsVerifiedFlacDownload(track, contentType)
        if ((track.hasVerifiedLosslessSource() && !lossless) ||
            (!lossless && !isSupportedOfflineSource(contentType, sourceUrl))) {
            throw IOException("Offline export requires an M4A audio source")
        }
        val requiresAudioExtraction = !lossless && !isMp4AudioSource(contentType, sourceUrl)
        val container = detectContainer(contentType, sourceUrl, lossless)
        Timber.i(
            "Offline download source: provider=%s useRange=%s %s",
            track.source,
            useRange,
            offlineSourceDiagnostics(sourceUrl)
        )
        val partial = resumablePartialFile(workspace, container)
        val identityFile = resumeIdentitySidecar(partial)
        val currentIdentity = offlineStreamIdentity(sourceUrl, PlaybackSourceIdentity.sourceVideoId(track))
        val restartsFromZero = lossless || track.hasVerifiedHighBitrateSource()
        if (restartsFromZero) discardPartial(partial, identityFile)
        val storedBytes = partial.takeIf { !restartsFromZero && settings.resumable && it.exists() }?.length()?.coerceAtLeast(0L) ?: 0L
        val existingBytes = if (storedBytes > 0L) {
            val resumeBytes = resumableBytesForStreamIdentity(storedBytes, readResumeIdentity(identityFile), currentIdentity)
            if (resumeBytes == 0L) discardPartial(partial, identityFile)
            resumeBytes
        } else {
            0L
        }
        val parallelEligible = !lossless && !useRange && existingBytes == 0L &&
            shouldUseParallelOfflineRanges(track.source)
        val journal = openParallelJournal(partial, currentIdentity, expectedLength, parallelEligible && !restartsFromZero)
        val completedRanges = journal?.completedRanges(expectedLength).orEmpty()
        ensureStorageAvailable(
            workspace,
            expectedLength,
            existingBytes + completedRanges.sumOf { it.length },
            requiresAudioExtraction,
            embedsMetadata = settings.embedMetadata && container.supportsEmbeddedMetadata
        )
        if (expectedLength > 0L && existingBytes == expectedLength) {
            reportProgress(82)
            return DownloadedAudio(partial, container, requiresAudioExtraction)
        }
        val parallelChunkSize = parallelAudioChunkSizeForSettings(expectedLength)
        if (!lossless && !useRange && existingBytes == 0L && expectedLength > 0L && completedRanges.isEmpty()) {
            val cachedSeed = prepareCachedPlaybackSeed(
                track = track,
                workspace = workspace,
                container = container,
                expectedLength = expectedLength,
                chunkSize = parallelChunkSize
            )
            if (cachedSeed != null) {
                if (cachedSeed.missingRanges.isEmpty()) {
                    reportProgress(82)
                    return DownloadedAudio(cachedSeed.file, container, requiresAudioExtraction)
                }
                try {
                    return downloadAudioRanges(
                        track = track.copy(streamUrl = sourceUrl),
                        workspace = workspace,
                        targetLength = expectedLength,
                        contentType = contentType,
                        ranges = cachedSeed.missingRanges,
                        existingFile = cachedSeed.file,
                        initialDownloadedBytes = cachedSeed.cachedBytes
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (error: IOException) {
                    if (isOfflineStorageExhausted(error)) throw error
                    Timber.w(error, "Cached parallel download failed, restarting from network")
                }
            }
        }
        if (parallelEligible) {
            downloadParallelAudio(
                track = track.copy(streamUrl = sourceUrl),
                workspace = workspace,
                expectedLength = expectedLength,
                contentType = contentType,
                chunkSize = parallelChunkSize,
                journal = journal,
                completedRanges = completedRanges
            )?.let { return it }
        }
        val rangeStart = existingBytes.takeIf { settings.resumable && it > 0L && expectedLength > it } ?: 0L
        val downloadUrl = when {
            rangeStart > 0L -> withGoogleVideoRange(sourceUrl, AudioDownloadRange(rangeStart, (expectedLength - 1L).coerceAtLeast(rangeStart)))
            useRange -> withGoogleVideoRange(sourceUrl, expectedLength)
            else -> sourceUrl
        }
        val rangeParamApplied = downloadUrl != sourceUrl
        val request = Request.Builder()
            .url(downloadUrl)
            .header("User-Agent", DEFAULT_STREAM_USER_AGENT)
            .header("Accept", "audio/*,*/*;q=0.8")
            .header("Accept-Encoding", "identity")
            .header("Connection", "keep-alive")
            .apply {
                when {
                    rangeStart > 0L && !rangeParamApplied -> header("Range", "bytes=$rangeStart-")
                    useRange && !rangeParamApplied -> header("Range", "bytes=0-")
                }
            }
            .build()
        return executeCancellable(request) { response ->
            if (!response.isSuccessful) throw IOException("Download audio fallito: HTTP ${response.code}")
            val responseType = response.header("Content-Type").orEmpty()
            if ((lossless && !allowsVerifiedFlacDownload(track, responseType)) ||
                (!lossless && !isSupportedOfflineSource(responseType, response.request.url.toString()))) {
                throw IOException("Offline export received a non-audio MP4 source")
            }
            val body = response.body
            val declaredLength = body.contentLength()
            val contentRange = response.header("Content-Range").orEmpty()
            if (rangeStart > 0L) {
                val resumeRange = AudioDownloadRange(rangeStart, expectedLength - 1L)
                if (!isUsableAudioRangeResponse(response.code, declaredLength, contentRange, resumeRange, rangeParamApplied)) {
                    throw IOException("Ripresa audio non supportata: HTTP ${response.code}")
                }
            }
            val append = rangeStart > 0L
            val baseBytes = if (append) rangeStart else 0L
            if (!append) discardPartial(partial, identityFile)
            writeResumeIdentity(identityFile, currentIdentity)
            val contentRangeTotal = contentRange.substringAfterLast('/').toLongOrNull() ?: -1L
            val targetLength = when {
                contentRangeTotal > 0L -> contentRangeTotal
                expectedLength > 0L -> expectedLength
                declaredLength > 0L -> baseBytes + declaredLength
                else -> -1L
            }
            if (targetLength > MAX_AUDIO_BYTES) throw IOException("File audio troppo grande")
            try {
                body.byteStream().use { input ->
                    FileOutputStream(partial, append).use { output ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        var total = baseBytes
                        var lastProgress = downloadProgress(total, targetLength)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            rateLimiter.consume(read)
                            total += read.toLong()
                            if (total > MAX_AUDIO_BYTES) throw IOException("File audio troppo grande")
                            output.write(buffer, 0, read)
                            val nextProgress = downloadProgress(total, targetLength)
                            if (nextProgress > lastProgress) {
                                lastProgress = nextProgress
                                reportProgress(nextProgress)
                            }
                        }
                        output.flush()
                        if (targetLength > 0L && total != targetLength) throw IOException("Download non valido: $total/$targetLength byte")
                    }
                }
                if (partial.length() <= 0L) throw IOException("File audio vuoto")
                reportProgress(82)
                DownloadedAudio(partial, container, requiresAudioExtraction)
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                if (!settings.resumable) discardPartial(partial, identityFile)
                throw error
            }
        }
    }

    private fun openParallelJournal(
        partial: File,
        identity: OfflineStreamIdentity,
        expectedLength: Long,
        eligible: Boolean
    ): ParallelRangeJournal? {
        if (!eligible || !settings.resumable || expectedLength <= 0L) return null
        return ParallelRangeJournal.open(parallelPartialFile(partial), identity, expectedLength)
    }

    private suspend fun downloadParallelAudio(
        track: Track,
        workspace: File,
        expectedLength: Long,
        contentType: String,
        chunkSize: Long,
        journal: ParallelRangeJournal?,
        completedRanges: List<AudioDownloadRange>
    ): DownloadedAudio? {
        val plannedRanges = planParallelAudioRanges(
            contentLength = expectedLength,
            chunkSize = chunkSize,
            minLength = rangedDownloadMinLength(track.streamUrl)
        )
        if (plannedRanges.isEmpty()) return null
        return try {
            downloadAudioRanges(
                track = track,
                workspace = workspace,
                targetLength = expectedLength,
                contentType = contentType,
                ranges = if (completedRanges.isEmpty()) {
                    plannedRanges
                } else {
                    missingAudioRanges(expectedLength, completedRanges, chunkSize)
                },
                existingFile = journal?.file,
                initialDownloadedBytes = completedRanges.sumOf { it.length },
                journal = journal
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            if (isOfflineStorageExhausted(error)) throw error
            Timber.w(error, "Parallel offline download failed, falling back to serial")
            null
        }
    }

    private suspend fun extractAudioTrack(
        source: File,
        container: AudioContainer,
        workspace: File
    ): File {
        reportProgress(83)
        Timber.i(
            "Offline audio extraction: api=%d container=%s mime=%s source=%d bytes",
            Build.VERSION.SDK_INT,
            container.extension,
            container.mimeType,
            source.length()
        )
        val output = File(workspace, "audio-${System.nanoTime()}.${container.extension}")
        OfflineAudioTrackExtractor.extractAudioTrack(context, source, output)
        Timber.i("Offline audio track extracted: %d bytes", output.length())
        return output
    }

    private fun ensureStorageAvailable(
        workspace: File,
        expectedLength: Long,
        existingBytes: Long,
        requiresAudioExtraction: Boolean,
        embedsMetadata: Boolean = false
    ) {
        val remainingDownloadBytes = if (expectedLength > 0L) {
            (expectedLength - existingBytes).coerceAtLeast(0L)
        } else {
            UNKNOWN_LENGTH_STORAGE_ALLOWANCE_BYTES
        }
        val stagedCopyBytes = (expectedLength.takeIf { it > 0L } ?: UNKNOWN_LENGTH_STORAGE_ALLOWANCE_BYTES)
            .coerceAtMost(MAX_AUDIO_BYTES)
        val extractionBytes = if (requiresAudioExtraction) stagedCopyBytes * 2L else 0L
        val taggingBytes = if (embedsMetadata && expectedLength <= FAST_METADATA_EMBED_MAX_BYTES) stagedCopyBytes else 0L
        val publicCopyBytes = if (settings.destination == LevyraDownloadDestination.Public) stagedCopyBytes else 0L
        val requiredBytes = remainingDownloadBytes
            .coerceAtMost(MAX_AUDIO_BYTES)
            .plus(extractionBytes)
            .plus(taggingBytes)
            .plus(publicCopyBytes)
            .plus(MIN_FREE_STORAGE_RESERVE_BYTES)
        if (workspace.usableSpace < requiredBytes) throw OfflineStorageFullException()
    }

    private fun resumablePartialFile(workspace: File, container: AudioContainer): File {
        val safeKey = offlineDownloadTaskFileKey(taskKey.ifBlank { "${System.nanoTime()}" })
        return File(workspace, "resume-$safeKey.${container.extension}.part")
    }

    private fun parallelPartialFile(partial: File): File =
        File(partial.parentFile, partial.name.removeSuffix(".part") + ".parallel.part")

    private fun resumeIdentitySidecar(partial: File): File {
        return File(partial.parentFile, "${partial.name}.id")
    }

    private fun readResumeIdentity(identityFile: File): OfflineStreamIdentity? {
        if (!identityFile.isFile) return null
        return runCatching { parseOfflineStreamIdentity(identityFile.readText(Charsets.UTF_8)) }.getOrNull()
    }

    private fun writeResumeIdentity(identityFile: File, identity: OfflineStreamIdentity) {
        runCatching { identityFile.writeText(serializeOfflineStreamIdentity(identity), Charsets.UTF_8) }
    }

    private fun discardPartial(partial: File, identityFile: File) {
        runCatching { partial.delete() }
        runCatching { identityFile.delete() }
    }

    private fun offlineSeedCacheKeys(track: Track): List<String> = listOf(
        LevyraPlaybackCacheKey.offlineStream(track),
        LevyraPlaybackCacheKey.stream(track)
    )

    private fun releaseOfflineCacheSeed(track: Track) {
        runCatching { LevyraMediaCache.get(context).removeResource(LevyraPlaybackCacheKey.offlineStream(track)) }
            .onFailure { Timber.d(it, "Offline cache seed release skipped") }
    }

    private suspend fun prepareCachedPlaybackSeed(
        track: Track,
        workspace: File,
        container: AudioContainer,
        expectedLength: Long,
        chunkSize: Long
    ): CachedAudioSeed? {
        if (track.id.isBlank() || expectedLength <= 0L) return null
        val cache = LevyraMediaCache.get(context)
        val spans = offlineSeedCacheKeys(track)
            .flatMap { key -> cache.getCachedSpans(key) }
            .filter { it.isCached && it.length > 0L && it.position < expectedLength && it.position + it.length > 0L }
            .sortedBy { it.position }
        if (spans.isEmpty()) return null
        val temp = File(workspace, "raw-cache-${System.nanoTime()}.${container.extension}")
        val copiedRanges = mutableListOf<AudioDownloadRange>()
        return try {
            RandomAccessFile(temp, "rw").use { target ->
                target.setLength(expectedLength)
                for (span in spans) {
                    currentCoroutineContext().ensureActive()
                    val start = span.position.coerceAtLeast(0L)
                    val endExclusive = minOf(span.position + span.length, expectedLength)
                    if (start >= endExclusive) continue
                    if (copyCachedSpanRange(span, target, start, endExclusive, currentCoroutineContext())) {
                        copiedRanges += AudioDownloadRange(start, endExclusive - 1L)
                    }
                }
            }
            val merged = mergeAudioRanges(copiedRanges)
            val cachedBytes = merged.sumOf { it.length }.coerceAtMost(expectedLength)
            if (cachedBytes < MIN_PARTIAL_CACHE_REUSE_BYTES) {
                runCatching { temp.delete() }
                null
            } else {
                CachedAudioSeed(
                    file = temp,
                    cachedBytes = cachedBytes,
                    missingRanges = missingAudioRanges(expectedLength, merged, chunkSize)
                )
            }
        } catch (error: CancellationException) {
            runCatching { temp.delete() }
            throw error
        } catch (error: Throwable) {
            runCatching { temp.delete() }
            Timber.w(error, "Playback cache seed failed")
            null
        }
    }

    private fun copyCachedSpanRange(
        span: CacheSpan,
        target: RandomAccessFile,
        start: Long,
        endExclusive: Long,
        coroutineContext: CoroutineContext
    ): Boolean {
        val sourceFile = span.file ?: return false
        val sourceOffset = start - span.position
        val length = endExclusive - start
        if (sourceOffset < 0L || length <= 0L || sourceOffset + length > sourceFile.length()) return false
        FileInputStream(sourceFile).channel.use { source ->
            target.seek(start)
            var copied = 0L
            while (copied < length) {
                coroutineContext.ensureActive()
                val transferred = source.transferTo(
                    sourceOffset + copied,
                    minOf(FILE_CHANNEL_CHUNK_BYTES, length - copied),
                    target.channel
                )
                if (transferred <= 0L) return false
                copied += transferred
            }
        }
        return true
    }

    private suspend fun downloadAudioRanges(
        track: Track,
        workspace: File,
        targetLength: Long,
        contentType: String,
        ranges: List<AudioDownloadRange>,
        existingFile: File? = null,
        initialDownloadedBytes: Long = 0L,
        journal: ParallelRangeJournal? = null
    ): DownloadedAudio = coroutineScope {
        val container = detectContainer(contentType, track.streamUrl)
        val temp = existingFile ?: File(workspace, "raw-${System.nanoTime()}.${container.extension}")
        val downloadedBytes = AtomicLong(initialDownloadedBytes.coerceIn(0L, targetLength))
        val lastProgress = AtomicInteger(downloadProgress(downloadedBytes.get(), targetLength))
        val concurrency = offlineRangeConcurrency(
            track.streamUrl,
            minOf(
                parallelAudioConcurrency(targetLength),
                settings.maxParallelFragments,
                ranges.size.coerceAtLeast(1)
            ).coerceAtLeast(1)
        )
        val limiter = Semaphore(concurrency)
        try {
            if (journal != null && initialDownloadedBytes > 0L && temp.length() != targetLength) {
                throw IOException("Parallel resume file changed")
            }
            if (existingFile == null) {
                RandomAccessFile(temp, "rw").use { file -> file.setLength(targetLength) }
            } else if (temp.length() != targetLength) {
                RandomAccessFile(temp, "rw").use { file -> file.setLength(targetLength) }
            }
            downloadRangeBatches(
                url = track.streamUrl,
                ranges = ranges,
                outputFile = temp,
                downloadedBytes = downloadedBytes,
                lastProgress = lastProgress,
                targetLength = targetLength,
                limiter = limiter,
                journal = journal
            )
            if (downloadedBytes.get() != targetLength || temp.length() != targetLength) {
                throw IOException("Download parallelo incompleto: ${downloadedBytes.get()}/$targetLength byte")
            }
            if (journal != null && !journal.coversWholeFile(targetLength)) {
                throw IOException("Parallel resume journal lost ranges")
            }
            reportProgress(82)
            DownloadedAudio(temp, container, !isMp4AudioSource(contentType, track.streamUrl))
        } catch (error: CancellationException) {
            if (journal == null) runCatching { temp.delete() }
            throw error
        } catch (error: IOException) {
            runCatching { temp.delete() }
            journal?.discard()
            throw error
        }
    }

    private suspend fun downloadRangeBatches(
        url: String,
        ranges: List<AudioDownloadRange>,
        outputFile: File,
        downloadedBytes: AtomicLong,
        lastProgress: AtomicInteger,
        targetLength: Long,
        limiter: Semaphore,
        journal: ParallelRangeJournal?
    ) {
        var pending = ranges
        var lastFailures = emptyList<RangeDownloadFailure>()
        repeat(PARALLEL_BATCH_RETRY_COUNT) { batch ->
            val failures = downloadRangeBatch(
                url = url,
                ranges = pending,
                outputFile = outputFile,
                downloadedBytes = downloadedBytes,
                lastProgress = lastProgress,
                targetLength = targetLength,
                limiter = limiter,
                journal = journal
            )
            if (failures.isEmpty()) return
            firstRejectedRangeFailure(failures)?.let { throw it }
            lastFailures = failures
            if (batch < PARALLEL_BATCH_RETRY_COUNT - 1) {
                pending = failures.flatMap { failure ->
                    val retryChunk = maxOf(MIN_RETRY_RANGE_BYTES, (failure.range.length + 1L) / 2L)
                    splitAudioRange(failure.range, retryChunk)
                }
                delay(PARALLEL_BATCH_RETRY_DELAY_MS * (batch + 1L))
            }
        }
        val first = lastFailures.firstOrNull()
        throw IOException(
            "Download parallelo non completato: ${lastFailures.size} segmenti falliti",
            first?.error
        )
    }

    private suspend fun downloadRangeBatch(
        url: String,
        ranges: List<AudioDownloadRange>,
        outputFile: File,
        downloadedBytes: AtomicLong,
        lastProgress: AtomicInteger,
        targetLength: Long,
        limiter: Semaphore,
        journal: ParallelRangeJournal?
    ): List<RangeDownloadFailure> = supervisorScope {
        ranges.map { range ->
            async(Dispatchers.IO) {
                try {
                    limiter.withPermit {
                        downloadAudioRange(url, range, outputFile, downloadedBytes, lastProgress, targetLength, journal)
                    }
                    null
                } catch (error: CancellationException) {
                    throw error
                } catch (error: IOException) {
                    RangeDownloadFailure(range, error)
                }
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun downloadAudioRange(
        url: String,
        range: AudioDownloadRange,
        outputFile: File,
        downloadedBytes: AtomicLong,
        lastProgress: AtomicInteger,
        targetLength: Long,
        journal: ParallelRangeJournal?
    ) {
        retryRangeDownload(RANGE_RETRY_COUNT, RANGE_RETRY_DELAY_MS, { millis -> delay(millis) }) {
            downloadAudioRangeAttempt(url, range, outputFile, downloadedBytes, lastProgress, targetLength, journal)
        }
    }

    private suspend fun downloadAudioRangeAttempt(
        url: String,
        range: AudioDownloadRange,
        outputFile: File,
        downloadedBytes: AtomicLong,
        lastProgress: AtomicInteger,
        targetLength: Long,
        journal: ParallelRangeJournal?
    ) {
        val rangeUrl = withGoogleVideoRange(url, range)
        val rangeParamApplied = rangeUrl != url
        val request = Request.Builder()
            .url(rangeUrl)
            .header("User-Agent", DEFAULT_STREAM_USER_AGENT)
            .header("Accept", "audio/*,*/*;q=0.8")
            .header("Accept-Encoding", "identity")
            .header("Connection", "keep-alive")
            .apply { if (!rangeParamApplied) header("Range", "bytes=${range.start}-${range.endInclusive}") }
            .build()
        executeCancellable(request) { response ->
            val body = response.body
            val contentLength = body.contentLength()
            val contentRange = response.header("Content-Range").orEmpty()
            if (!isUsableAudioRangeResponse(response.code, contentLength, contentRange, range, rangeParamApplied)) {
                throw IOException("Range audio non supportato: HTTP ${response.code}")
            }
            val responseType = response.header("Content-Type").orEmpty()
            if (!isSupportedOfflineSource(responseType, response.request.url.toString())) {
                throw IOException("Offline export received a non-audio MP4 source")
            }
            var written = 0L
            body.byteStream().use { input ->
                openStagedRangeOutput(outputFile).use { output ->
                    output.position(range.start)
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (written < range.length) {
                        currentCoroutineContext().ensureActive()
                        val maxRead = minOf(buffer.size.toLong(), range.length - written).toInt()
                        val read = input.read(buffer, 0, maxRead)
                        if (read < 0) break
                        rateLimiter.consume(read)
                        val chunk = ByteBuffer.wrap(buffer, 0, read)
                        while (chunk.hasRemaining()) output.write(chunk)
                        written += read.toLong()
                    }
                    if (journal != null && written == range.length) output.force(true)
                }
            }
            if (written != range.length) {
                throw IOException("Range troncato: ${range.start}-${range.endInclusive} ($written/${range.length} byte)")
            }
            journal?.record(range)
            val total = downloadedBytes.addAndGet(range.length)
            updateParallelProgress(lastProgress, downloadProgress(total, targetLength))
        }
    }

    private suspend fun updateParallelProgress(lastProgress: AtomicInteger, nextProgress: Int) {
        while (true) {
            val current = lastProgress.get()
            if (nextProgress <= current) return
            if (lastProgress.compareAndSet(current, nextProgress)) {
                reportProgress(nextProgress)
                return
            }
        }
    }

    private suspend fun probeAudio(url: String): AudioProbe {
        val sourceUrl = stripAudioRangeParameters(url)
        val hinted = AudioProbe(
            contentLength = audioContentLengthFromUrl(sourceUrl),
            contentType = audioContentTypeFromUrl(sourceUrl)
        )
        if (hinted.contentLength > 0L && hinted.contentType.isNotBlank()) return hinted
        val ranged = probeAudioRange(sourceUrl, hinted)
        if (ranged.contentLength > 0L && ranged.contentType.isNotBlank()) return ranged
        return probeAudioHead(sourceUrl, ranged)
    }

    private suspend fun probeAudioRange(url: String, fallback: AudioProbe): AudioProbe {
        val range = AudioDownloadRange(0L, 0L)
        val rangeUrl = withGoogleVideoRange(url, range)
        val rangeParamApplied = rangeUrl != url
        val request = Request.Builder()
            .url(rangeUrl)
            .get()
            .header("User-Agent", DEFAULT_STREAM_USER_AGENT)
            .header("Accept", "audio/*,*/*;q=0.8")
            .header("Accept-Encoding", "identity")
            .apply { if (!rangeParamApplied) header("Range", "bytes=0-0") }
            .build()
        return try {
            executeCancellable(request, PROBE_CALL_TIMEOUT_MS) { response ->
                if (!response.isSuccessful) return@executeCancellable fallback
                val contentRangeLength = audioContentLengthFromRangeHeader(response.header("Content-Range").orEmpty())
                val bodyLength = response.body.contentLength()
                AudioProbe(
                    contentLength = when {
                        contentRangeLength > 0L -> contentRangeLength
                        response.code == 200 && bodyLength > 1L -> bodyLength
                        else -> fallback.contentLength
                    },
                    contentType = response.header("Content-Type").orEmpty()
                        .substringBefore(';')
                        .trim()
                        .lowercase(Locale.US)
                        .ifBlank { fallback.contentType }
                )
            }
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            fallback
        }
    }

    private suspend fun probeAudioHead(url: String, fallback: AudioProbe): AudioProbe {
        val request = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", DEFAULT_STREAM_USER_AGENT)
            .header("Accept-Encoding", "identity")
            .build()
        return try {
            executeCancellable(request, PROBE_CALL_TIMEOUT_MS) { response ->
                if (!response.isSuccessful) return@executeCancellable fallback
                AudioProbe(
                    contentLength = response.header("Content-Length")
                        ?.toLongOrNull()
                        ?.takeIf { it > 0L }
                        ?: fallback.contentLength,
                    contentType = response.header("Content-Type").orEmpty()
                        .substringBefore(';')
                        .trim()
                        .lowercase(Locale.US)
                        .ifBlank { fallback.contentType }
                )
            }
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            fallback
        }
    }

    private fun withGoogleVideoRange(url: String, contentLength: Long): String {
        if (contentLength <= 0L) return stripAudioRangeParameters(url)
        return withGoogleVideoRange(url, AudioDownloadRange(0L, contentLength - 1L))
    }

    private fun withGoogleVideoRange(url: String, range: AudioDownloadRange): String {
        val sourceUrl = stripAudioRangeParameters(url)
        if (!isGoogleVideoUrl(sourceUrl)) return sourceUrl
        val separator = if (sourceUrl.contains('?')) '&' else '?'
        return "$sourceUrl${separator}range=${range.start}-${range.endInclusive}"
    }

    private fun isGoogleVideoUrl(url: String): Boolean {
        val host = url.substringAfter("://").substringBefore('/').substringBefore(':').lowercase(Locale.US)
        return host.endsWith("googlevideo.com")
    }

    private fun maybeEmbedMetadata(
        input: File,
        track: Track,
        artwork: ByteArray?,
        lyrics: String,
        container: AudioContainer,
        workspace: File
    ): PreparedAudioFile {
        val fileName = buildFileName(track, container.extension)
        if (!settings.embedMetadata) {
            return PreparedAudioFile(input, fileName, container, fileMetadataEmbedded = false)
        }
        if (container.extension == "flac") {
            return PreparedAudioFile(input, fileName, container, fileMetadataEmbedded = false)
        }
        if (!container.supportsEmbeddedMetadata) {
            throw IOException("Offline metadata embedding requires an M4A audio source")
        }
        if (!shouldEmbedFastMetadata(input.length(), track.durationMs)) {
            return PreparedAudioFile(input, fileName, container, fileMetadataEmbedded = false)
        }
        val output = File(workspace, "tagged-${System.nanoTime()}.${container.extension}")
        val tagResult = try {
            LevyraM4aTagWriter.write(
                input = input,
                output = output,
                metadata = track.toRichM4aMetadata(
                    artwork = artwork,
                    lyrics = lyrics
                )
            )
        } catch (error: IOException) {
            Timber.w(error, "Offline metadata embedding failed")
            null
        } catch (error: RuntimeException) {
            Timber.w(error, "Offline metadata embedding failed")
            null
        }
        if (!offlineTagFailureKeepsAudio(tagResult?.reason)) {
            output.delete()
            throw IOException("Unable to embed M4A metadata: ${tagResult?.reason}")
        }
        return if (tagResult?.success == true && output.exists() && output.length() > 0L) {
            PreparedAudioFile(output, fileName, container, fileMetadataEmbedded = true)
        } else {
            output.delete()
            verifyAudioFile(input, container)
            Timber.w("Offline export keeps the file without embedded metadata: %s", tagResult?.reason)
            PreparedAudioFile(input, fileName, container, fileMetadataEmbedded = false)
        }
    }

    private suspend fun loadLyricsForMetadata(track: Track): String {
        if (track.title.isBlank()) return ""
        val durationBucket = (track.durationMs.coerceAtLeast(0L) / 1000L) / 5L
        val cachedPayload = try {
            LevyraDatabase.get(context).lyricsCacheDao().findBestPositiveForOffline(
                titleKey = LyricsMatcher.normalize(track.title),
                artistKey = LyricsMatcher.normalize(track.artist),
                durationBucket = durationBucket,
                minimumDurationBucket = (durationBucket - 1L).coerceAtLeast(0L),
                maximumDurationBucket = durationBucket + 1L
            )?.payload
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Cached lyrics lookup failed")
            null
        }
        return cachedOrFetchedLyricsText(cachedPayload) { fetchLyricsPayload(track) }
    }

    private suspend fun fetchLyricsPayload(track: Track): String? {
        var latest: LyricsRepository.LyricsResult? = null
        try {
            withTimeoutOrNull(EMBEDDED_LYRICS_FETCH_TIMEOUT_MS) {
                lyricsRepository.observe(
                    title = track.title,
                    artist = track.artist,
                    durationSec = track.durationMs.coerceAtLeast(0L) / 1_000L,
                    album = track.album,
                    videoId = PlaybackSourceIdentity.sourceVideoId(track),
                    forceRefresh = true
                ).collect { latest = it }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Lyrics lookup for offline metadata failed")
        }
        return latest?.let(lyricsRepository::serializeResult)
    }

    private fun needsAppleMetadataEnrichment(track: Track): Boolean {
        return track.metadataProvider != "Apple Music" ||
            track.composer.isBlank() ||
            track.isrc.isBlank() ||
            track.copyright.isBlank() ||
            track.trackNumber <= 0
    }

    private suspend fun offlineSponsorSegments(track: Track): String {
        val url = track.streamUrl.toHttpUrlOrNull() ?: return ""
        if (!url.isHttps || !GooglevideoMediaNetwork.isGooglevideoHost(url.host) ||
            !LevyraPreferences(context).sponsorBlock()
        ) return ""
        val videoId = PlaybackSourceIdentity.sourceVideoId(track)
        if (videoId.isBlank()) return ""
        return try {
            encodeOfflineSponsorSegments(offlineSponsorBlock.segments(videoId))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.d(error, "Offline SponsorBlock lookup failed")
            ""
        }
    }

    private suspend fun persistDownload(
        original: Track, resolved: Track, fileName: String, uri: Uri, container: AudioContainer,
        embeddedMetadata: Boolean, sponsorSegmentsJson: String = ""
    ) {
        try {
            registerUnderVaultLock(
                DownloadEntity(
                    trackId = original.id.ifBlank { resolved.id },
                    title = original.title.ifBlank { resolved.title },
                    artist = original.artist.ifBlank { resolved.artist },
                    album = original.album.ifBlank { resolved.album.ifBlank { "Levyra" } },
                    durationMs = original.durationMs.takeIf { it > 0L } ?: resolved.durationMs.coerceAtLeast(0L),
                    fileName = fileName,
                    uri = uri.toString(),
                    mimeType = container.mimeType,
                    embeddedMetadata = embeddedMetadata,
                    downloadPreset = settings.storedPresetKey,
                    downloadQuality = downloadQualityKey,
                    savedAt = System.currentTimeMillis(),
                    ownership = ownership.name,
                    sponsorSegmentsJson = sponsorSegmentsJson,
                    artworkUrl = listOf(resolved.largeThumbnailUrl, resolved.thumbnailUrl, original.largeThumbnailUrl, original.thumbnailUrl)
                        .firstOrNull { it.startsWith("https://", ignoreCase = true) }
                        .orEmpty()
                )
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Downloaded track persistence failed")
            throw IOException("offline_download_registration_failed", error)
        }
    }

    private suspend fun registerUnderVaultLock(download: DownloadEntity) {
        LevyraVaultOperationMutex.withLock {
            LevyraDatabase.get(context).downloadedTracksDao().registerDownload(download)
        }
    }

    private suspend fun storeFinishedAudio(staged: File, original: Track, resolved: Track, container: AudioContainer): SavedAudioDestination =
        when (settings.destination) {
            LevyraDownloadDestination.Private -> SavedAudioDestination(commitToOfflineStore(staged, original, resolved, container), "")
            LevyraDownloadDestination.Public -> saveToMusicCollection(staged, resolved, container)
        }

    private suspend fun saveToMusicCollection(input: File, track: Track, container: AudioContainer): SavedAudioDestination {
        val customTree = settings.destinationTreeUri
        if (customTree.isNotBlank() && DownloadFolderAccess.canWrite(context, customTree)) {
            try {
                return saveToDocumentTree(input, track, container, customTree)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Custom download folder unavailable, falling back to default")
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveScoped(input, track, container) else saveLegacy(input, track, container)
    }

    private suspend fun saveToDocumentTree(
        input: File,
        track: Track,
        container: AudioContainer,
        rawTreeUri: String
    ): SavedAudioDestination {
        val treeUri = DownloadFolderAccess.parseTreeUri(rawTreeUri)
            ?: throw IOException("Cartella download personalizzata non valida")
        var directoryUri = DownloadFolderAccess.documentUri(treeUri)
            ?: throw IOException("Cartella download personalizzata non disponibile")
        relativeFolderSegments(track).forEach { segment ->
            directoryUri = findOrCreateTreeDirectory(treeUri, directoryUri, segment)
        }
        val displayName = uniqueTreeDocumentName(
            treeUri = treeUri,
            parentUri = directoryUri,
            requestedName = buildFileName(track, container.extension)
        )
        val fileUri = DocumentsContract.createDocument(
            context.contentResolver,
            directoryUri,
            container.mimeType,
            displayName
        ) ?: throw IOException("Impossibile creare il file nella cartella selezionata")
        try {
            copyIntoContentUri(fileUri, input)
            currentCoroutineContext().ensureActive()
        } catch (error: Throwable) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, fileUri) }
            throw error
        }
        val rootLabel = DownloadFolderAccess.displayName(context, rawTreeUri)
            ?: Uri.decode(treeUri.lastPathSegment.orEmpty()).substringAfterLast(':').ifBlank { "Levyra" }
        val destinationLabel = listOf(rootLabel, relativeFolderSuffix(track))
            .filter(String::isNotBlank)
            .joinToString("/")
        return SavedAudioDestination(fileUri, destinationLabel)
    }

    private fun findOrCreateTreeDirectory(treeUri: Uri, parentUri: Uri, name: String): Uri {
        val existing = findTreeChild(treeUri, parentUri, name, DocumentsContract.Document.MIME_TYPE_DIR)
        if (existing != null) return existing
        return DocumentsContract.createDocument(
            context.contentResolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            name
        ) ?: throw IOException("Impossibile creare la sottocartella $name")
    }

    private fun findTreeChild(treeUri: Uri, parentUri: Uri, name: String, mimeType: String? = null): Uri? {
        val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(1).orEmpty()
                val childMimeType = cursor.getString(2).orEmpty()
                if (displayName == name && (mimeType == null || childMimeType == mimeType)) {
                    return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                }
            }
            null
        }
    }

    private fun uniqueTreeDocumentName(treeUri: Uri, parentUri: Uri, requestedName: String): String {
        val existingNames = treeChildNames(treeUri, parentUri)
        if (requestedName !in existingNames) return requestedName
        val base = requestedName.substringBeforeLast('.', requestedName)
        val extension = requestedName.substringAfterLast('.', "")
        var index = 2
        while (true) {
            val candidate = if (extension.isBlank()) "$base ($index)" else "$base ($index).$extension"
            if (candidate !in existingNames) return candidate
            index++
        }
    }

    private fun treeChildNames(treeUri: Uri, parentUri: Uri): Set<String> {
        val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: return emptySet()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        return context.contentResolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            buildSet {
                while (cursor.moveToNext()) {
                    cursor.getString(0)?.takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }.orEmpty()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun saveScoped(input: File, track: Track, container: AudioContainer): SavedAudioDestination {
        return SavedAudioDestination(
            uri = saveScopedAudio(input, track, container),
            destinationLabel = musicDestinationLabel(track)
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun saveScopedAudio(input: File, track: Track, container: AudioContainer): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, buildFileName(track, container.extension))
            put(MediaStore.MediaColumns.MIME_TYPE, container.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, musicDestinationLabel(track))
            put(MediaStore.MediaColumns.SIZE, input.length())
            put(MediaStore.Audio.Media.TITLE, track.title)
            put(MediaStore.Audio.Media.ARTIST, track.artist)
            put(MediaStore.Audio.Media.ALBUM, track.album.ifBlank { "Levyra" })
            put(MediaStore.Audio.Media.DURATION, track.durationMs.coerceAtLeast(0L))
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore non ha creato il file")
        try {
            copyIntoContentUri(uri, input)
            currentCoroutineContext().ensureActive()
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private suspend fun copyIntoContentUri(uri: Uri, input: File) {
        val coroutineContext = currentCoroutineContext()
        val channelCopySucceeded = try {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "w") ?: return copyIntoContentUriWithStreams(uri, input, coroutineContext)
            ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { output ->
                FileInputStream(input).use { sourceStream ->
                    val source = sourceStream.channel
                    val target = output.channel
                    var position = 0L
                    val length = source.size()
                    while (position < length) {
                        coroutineContext.ensureActive()
                        val transferred = source.transferTo(position, minOf(FILE_CHANNEL_CHUNK_BYTES, length - position), target)
                        if (transferred <= 0L) throw IOException("Copia del file interrotta")
                        position += transferred
                    }
                    if (position != length) throw IOException("Copia del file incompleta")
                }
            }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Fast content copy failed")
            false
        }
        if (!channelCopySucceeded) copyIntoContentUriWithStreams(uri, input, coroutineContext)
    }

    private fun copyIntoContentUriWithStreams(uri: Uri, input: File, coroutineContext: CoroutineContext) {
        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
            input.inputStream().use { source ->
                val buffer = ByteArray(COPY_BUFFER_BYTES)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = source.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        } ?: throw IOException("Impossibile scrivere il file esportato")
    }

    private suspend fun saveLegacy(input: File, track: Track, container: AudioContainer): SavedAudioDestination {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), legacyRelativeSubdirectory(track)).apply { mkdirs() }
        if (!dir.exists()) throw IOException("Cartella musicale Levyra non disponibile")
        val target = uniqueFile(dir, buildFileName(track, container.extension))
        val coroutineContext = currentCoroutineContext()
        try {
            input.inputStream().use { source ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = source.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            coroutineContext.ensureActive()
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DATA, target.absolutePath)
                put(MediaStore.MediaColumns.DISPLAY_NAME, target.name)
                put(MediaStore.MediaColumns.MIME_TYPE, container.mimeType)
                put(MediaStore.MediaColumns.SIZE, target.length())
                put(MediaStore.Audio.Media.TITLE, track.title)
                put(MediaStore.Audio.Media.ARTIST, track.artist)
                put(MediaStore.Audio.Media.ALBUM, track.album.ifBlank { "Levyra" })
                put(MediaStore.Audio.Media.DURATION, track.durationMs.coerceAtLeast(0L))
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }
            val uri = runCatching {
                context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: Uri.fromFile(target)
            }.getOrElse {
                Uri.fromFile(target)
            }
            return SavedAudioDestination(uri, musicDestinationLabel(track))
        } catch (error: Throwable) {
            runCatching { target.delete() }
            throw error
        }
    }

    private suspend fun commitToOfflineStore(staged: File, original: Track, resolved: Track, container: AudioContainer): Uri {
        currentCoroutineContext().ensureActive()
        val stableId = offlineAudioStableId(
            trackId = original.id.ifBlank { resolved.id }.ifBlank { taskKey },
            preset = settings.storedPresetKey,
            quality = downloadQualityKey
        )
        return Uri.fromFile(audioStore.commit(staged, stableId, container.extension))
    }

    private suspend fun downloadArtwork(track: Track): ByteArray? {
        val url = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }.trim()
        if (url.isBlank() || !url.startsWith("http", ignoreCase = true)) return null
        val request = Request.Builder().url(url).header("User-Agent", DEFAULT_STREAM_USER_AGENT).build()
        return try {
            executeCancellable(request, ARTWORK_CALL_TIMEOUT_MS) { response ->
                if (!response.isSuccessful) return@executeCancellable null
                val body = response.body
                val length = body.contentLength()
                if (length > MAX_ARTWORK_BYTES) return@executeCancellable null
                val bytes = body.bytes()
                if (bytes.size > MAX_ARTWORK_BYTES) null else bytes
            }
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            null
        }
    }

    private suspend fun downloadTidalDash(track: Track, workspace: File): DownloadedAudio {
        val manifestPath = Uri.parse(track.streamUrl).path ?: throw IOException("TIDAL manifest unavailable")
        val manifest = withContext(Dispatchers.IO) { TidalDashManifest.parse(File(manifestPath).readBytes()) }
        val container = AudioContainer("flac", "audio/flac", false)
        val partial = resumablePartialFile(workspace, container)
        discardPartial(partial, resumeIdentitySidecar(partial))
        ensureStorageAvailable(workspace, manifest.bandwidth.toLong() * manifest.durationMs / 8_000L, 0L, requiresAudioExtraction = false)
        val segments = manifest.segmentUrls()
        try {
            withContext(Dispatchers.IO) {
                partial.outputStream().buffered().use { output ->
                    val header = TidalDashFlac.header(fetchDashPart(manifest.initialization))
                    output.write(header)
                    var written = header.size.toLong()
                    segments.forEachIndexed { index, url ->
                        val part = fetchDashPart(url)
                        if (written + part.size > MAX_AUDIO_BYTES) throw IOException("TIDAL download exceeds the size limit")
                        written += TidalDashFlac.writeFrames(part, output)
                        reportProgress(12 + 70 * (index + 1) / segments.size)
                    }
                }
            }
        } catch (error: Throwable) {
            discardPartial(partial, resumeIdentitySidecar(partial))
            throw error
        }
        val header = ByteArray(FLAC_STREAMINFO_HEADER_BYTES)
        withContext(Dispatchers.IO) { DataInputStream(partial.inputStream()).use { it.readFully(header) } }
        val info = FlacStreamInfo.parse(header)
        val expectedSeconds = (manifest.durationMs / 1_000L).toInt()
        if (info == null || !info.durationMatches(expectedSeconds)) {
            discardPartial(partial, resumeIdentitySidecar(partial))
            throw IOException(TIDAL_VERIFICATION_FAILURE)
        }
        return DownloadedAudio(partial, container, requiresAudioExtraction = false)
    }

    private suspend fun downloadJumo(track: Track, workspace: File): DownloadedAudio {
        val spec = JumoStreamRegistry.getFromUri(track.streamUrl)
            ?: throw IOException("Jumo stream unavailable")
        val container = AudioContainer(spec.container, spec.mimeType, false)
        val partial = resumablePartialFile(workspace, container)
        discardPartial(partial, resumeIdentitySidecar(partial))
        ensureStorageAvailable(workspace, spec.contentLength, 0L, requiresAudioExtraction = false)
        try {
            withContext(Dispatchers.IO) {
                JumoDownloader(HighQualityProviderHttpClient.downloadClient()).download(spec, partial, consumed = { rateLimiter.consume(it) }) { pct ->
                    reportProgress(pct)
                }
            }
        } catch (error: Throwable) {
            discardPartial(partial, resumeIdentitySidecar(partial))
            throw error
        }
        if (spec.isLossless) {
            val header = ByteArray(FLAC_STREAMINFO_HEADER_BYTES)
            withContext(Dispatchers.IO) { DataInputStream(partial.inputStream()).use { it.readFully(header) } }
            val info = FlacStreamInfo.parse(header)
            if (info == null || (spec.durationSeconds > 0 && !info.durationMatches(spec.durationSeconds))) {
                discardPartial(partial, resumeIdentitySidecar(partial))
                throw IOException(JUMO_VERIFICATION_FAILURE)
            }
        }
        return DownloadedAudio(partial, container, requiresAudioExtraction = false)
    }

    private suspend fun downloadCyan(track: Track, workspace: File): DownloadedAudio {
        val spec = CyanStreamRegistry.getFromUri(track.streamUrl)
            ?: throw IOException("Cyan stream unavailable")
        val container = AudioContainer(spec.container, spec.mimeType, false)
        val partial = resumablePartialFile(workspace, container)
        discardPartial(partial, resumeIdentitySidecar(partial))
        ensureStorageAvailable(workspace, spec.contentLength, 0L, requiresAudioExtraction = false)
        try {
            withContext(Dispatchers.IO) {
                CyanDownloader(HighQualityProviderHttpClient.downloadClient()).download(spec, partial, consumed = { rateLimiter.consume(it) }) { pct ->
                    reportProgress(pct)
                }
            }
        } catch (error: Throwable) {
            discardPartial(partial, resumeIdentitySidecar(partial))
            throw error
        }
        if (spec.isLossless) {
            val header = ByteArray(FLAC_STREAMINFO_HEADER_BYTES)
            withContext(Dispatchers.IO) { DataInputStream(partial.inputStream()).use { it.readFully(header) } }
            val info = FlacStreamInfo.parse(header)
            if (info == null || (spec.durationSeconds > 0 && !info.durationMatches(spec.durationSeconds))) {
                discardPartial(partial, resumeIdentitySidecar(partial))
                throw IOException(CYAN_VERIFICATION_FAILURE)
            }
        }
        return DownloadedAudio(partial, container, requiresAudioExtraction = false)
    }

    private suspend fun fetchDashPart(url: HttpUrl): ByteArray {
        val response = TidalNetwork.execute(Request.Builder().url(url).build(), TidalNetwork.MAX_RESPONSE_BYTES)
        if (!response.isSuccessful) throw IOException("TIDAL segment HTTP ${response.code}")
        if (response.body.size >= TidalNetwork.MAX_RESPONSE_BYTES) throw IOException("TIDAL segment too large")
        rateLimiter.consume(response.body.size)
        return response.body
    }

    private suspend fun <T> executeCancellable(
        request: Request,
        timeoutMs: Long = 0L,
        block: suspend (Response) -> T
    ): T = coroutineScope {
        val call = client.newCall(request)
        if (timeoutMs > 0L) call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS)
        val cancellationWatcher = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                call.cancel()
            }
        }
        try {
            val response = call.awaitResponse()
            try {
                block(response)
            } finally {
                response.close()
            }
        } finally {
            cancellationWatcher.cancelAndJoin()
        }
    }

    private suspend fun Call.awaitResponse(): Response {
        val deferred = CompletableDeferred<Response>()
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    deferred.completeExceptionally(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (!deferred.complete(response)) response.close()
                }
            }
        )
        return try {
            deferred.await()
        } catch (error: CancellationException) {
            deferred.cancel(error)
            cancel()
            throw error
        }
    }

    private fun parallelAudioChunkSizeForSettings(contentLength: Long): Long {
        return parallelAudioChunkSize(contentLength)
    }

    private fun verifyAudioFile(file: File, container: AudioContainer) {
        if (!file.isFile || file.length() < MIN_VALID_AUDIO_BYTES) throw IOException("File audio non valido")
        val header = ByteArray(if (container.extension == "flac") 42 else 16)
        val read = file.inputStream().use { it.read(header) }
        if (read < 4) throw IOException("Intestazione audio incompleta")
        val valid = when (container.extension) {
            "m4a" -> header.copyOf(read).toString(Charsets.ISO_8859_1).contains("ftyp")
            "webm" -> header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() && header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte()
            "mp3" -> header.copyOf(read).toString(Charsets.ISO_8859_1).startsWith("ID3") || (header[0].toInt() and 0xFF) == 0xFF
            "flac" -> FlacStreamInfo.parse(header.copyOf(read)) != null
            "ogg", "opus" -> header.copyOf(read).toString(Charsets.ISO_8859_1).startsWith("OggS")
            "wav" -> header.copyOf(read).toString(Charsets.ISO_8859_1).startsWith("RIFF")
            else -> true
        }
        if (!valid) throw IOException("Contenitore audio danneggiato o non riconosciuto")
    }

    private fun musicDestinationLabel(track: Track): String {
        val suffix = relativeFolderSuffix(track)
        return listOf(Environment.DIRECTORY_MUSIC, "Levyra", suffix).filter { it.isNotBlank() }.joinToString("/")
    }

    private fun legacyRelativeSubdirectory(track: Track): String {
        val suffix = relativeFolderSuffix(track)
        return listOf("Levyra", suffix).filter { it.isNotBlank() }.joinToString(File.separator)
    }

    private fun relativeFolderSegments(track: Track): List<String> =
        relativeFolderSuffix(track).split('/').filter(String::isNotBlank)

    private fun relativeFolderSuffix(track: Track): String {
        val artist = sanitize(track.artist).ifBlank { "Unknown Artist" }
        val album = sanitize(track.album).ifBlank { "Singles" }
        return when (settings.folderMode) {
            LevyraDownloadFolderMode.Flat -> ""
            LevyraDownloadFolderMode.Artist -> artist
            LevyraDownloadFolderMode.ArtistAlbum -> "$artist/$album"
        }
    }

    private fun detectContainer(contentType: String, url: String, verifiedFlac: Boolean = false): AudioContainer {
        if (verifiedFlac) return AudioContainer("flac", "audio/flac", false)
        if (!isSupportedOfflineSource(contentType, url)) {
            throw IOException("Offline export requires an M4A audio source")
        }
        return AudioContainer("m4a", "audio/mp4", true)
    }

    private suspend fun reportProgress(value: Int) {
        progress(value.coerceIn(0, 100))
    }

    private fun downloadProgress(downloadedBytes: Long, declaredLength: Long): Int {
        return if (declaredLength > 0L) {
            val ratio = downloadedBytes.toDouble() / declaredLength.toDouble()
            (12 + ratio * 70).toInt().coerceIn(12, 82)
        } else {
            val step = (downloadedBytes / (512L * 1024L)).toInt()
            (12 + step).coerceIn(12, 78)
        }
    }

    private fun buildFileName(track: Track, extension: String): String {
        val artist = sanitize(track.artist).ifBlank { "Unknown Artist" }
        val title = sanitize(track.title).ifBlank { track.id.ifBlank { "Levyra Track" } }
        return "$artist - $title.$extension"
    }

    private fun sanitize(value: String): String {
        return value.trim()
            .replace(Regex("[\\/:*?\"<>|\\p{Cntrl}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .take(120)
            .trim('.', ' ')
    }

    private fun uniqueFile(dir: File, name: String): File {
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var candidate = File(dir, name)
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, if (ext.isBlank()) "$base ($index)" else "$base ($index).$ext")
            index++
        }
        return candidate
    }

    private fun cleanupWorkspace(workspace: File) {
        val now = System.currentTimeMillis()
        workspace.listFiles()?.forEach { file ->
            if (now - file.lastModified() > offlineStagingRetentionMs(file.name)) runCatching { file.delete() }
        }
    }

    companion object {
        private val offlineSponsorBlock by lazy { SponsorBlockRepository(timeoutMs = 2_500L) }
        fun discardPartialDownload(context: Context, taskKey: String) {
            val appContext = context.applicationContext
            val prefix = "resume-${offlineDownloadTaskFileKey(taskKey)}."
            listOf(
                OfflineAudioStore(appContext.filesDir).stagingDirectory,
                File(appContext.cacheDir, LEGACY_OFFLINE_CACHE_WORKSPACE)
            ).forEach { workspace ->
                workspace.listFiles()?.forEach { file ->
                    if (file.name.startsWith(prefix) && (file.name.endsWith(".part") || file.name.endsWith(".part.id"))) {
                        runCatching { file.delete() }
                    }
                }
            }
        }

        private const val MAX_AUDIO_BYTES = 2L * 1024L * 1024L * 1024L
        private const val FLAC_STREAMINFO_HEADER_BYTES = 42
        private const val MIN_PARTIAL_CACHE_REUSE_BYTES = 512L * 1024L
        private const val MIN_RETRY_RANGE_BYTES = 512L * 1024L
        private const val MIN_FREE_STORAGE_RESERVE_BYTES = 128L * 1024L * 1024L
        private const val UNKNOWN_LENGTH_STORAGE_ALLOWANCE_BYTES = 256L * 1024L * 1024L
        private const val MAX_ARTWORK_BYTES = 4 * 1024 * 1024
        private const val ARTWORK_CALL_TIMEOUT_MS = 8_000L
        private const val PROBE_CALL_TIMEOUT_MS = 4_000L
        private const val MIN_VALID_AUDIO_BYTES = 4L * 1024L
        private const val DOWNLOAD_BUFFER_BYTES = 1024 * 1024
        private const val COPY_BUFFER_BYTES = 1024 * 1024
        private const val FILE_CHANNEL_CHUNK_BYTES = 32L * 1024L * 1024L
        private const val RANGE_RETRY_COUNT = 3
        private const val RANGE_RETRY_DELAY_MS = 120L
        private const val PARALLEL_BATCH_RETRY_COUNT = 2
        private const val PARALLEL_BATCH_RETRY_DELAY_MS = 180L

    }
}

data class OfflineExportResult(
    val uri: Uri,
    val fileName: String,
    val fileMetadataEmbedded: Boolean,
    val mimeType: String,
    val destinationLabel: String = "",
    val deliveredQuality: DownloadQualityOption? = null
)

private data class SavedAudioDestination(
    val uri: Uri,
    val destinationLabel: String
)

private data class DownloadedAudio(
    val file: File,
    val container: AudioContainer,
    val requiresAudioExtraction: Boolean = false
)

private data class CachedAudioSeed(
    val file: File,
    val cachedBytes: Long,
    val missingRanges: List<AudioDownloadRange>
)

internal data class RangeDownloadFailure(
    val range: AudioDownloadRange,
    val error: IOException
)

internal fun firstRejectedRangeFailure(failures: List<RangeDownloadFailure>): IOException? {
    return failures.firstOrNull { isUnsupportedOfflineAudioSource(it.error) || isRejectedOfflinePlaybackSource(it.error) }?.error
}

internal suspend fun retryRangeDownload(
    retryCount: Int,
    retryDelayMs: Long,
    sleep: suspend (Long) -> Unit,
    attempt: suspend () -> Unit
) {
    var lastError: IOException? = null
    repeat(retryCount) { attemptIndex ->
        try {
            attempt()
            return
        } catch (error: IOException) {
            lastError = error
            if (isUnsupportedOfflineAudioSource(error) || isRejectedOfflinePlaybackSource(error)) throw error
            if (attemptIndex < retryCount - 1) sleep(retryDelayMs * (attemptIndex + 1L))
        }
    }
    throw lastError ?: IOException("Range audio non riuscito")
}

private data class PreparedAudioFile(
    val file: File,
    val fileName: String,
    val container: AudioContainer,
    val fileMetadataEmbedded: Boolean
)

private data class AudioProbe(
    val contentLength: Long = -1L,
    val contentType: String = ""
)

private data class AudioContainer(
    val extension: String,
    val mimeType: String,
    val supportsEmbeddedMetadata: Boolean
)

internal fun offlineTagFailureKeepsAudio(reason: String?): Boolean = reason !in UNUSABLE_M4A_TAG_REASONS

private val UNUSABLE_M4A_TAG_REASONS = setOf("input_missing", "input_empty", "invalid_mp4", "moov_missing", "moov_rebuild_failed", "offset_patch_failed")
