package com.luc4n3x.levyra.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.security.GoogleApiKeyHeaders
import com.luc4n3x.levyra.data.collections.PersonalCollectionRepository
import com.luc4n3x.levyra.data.collections.await
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.locallibrary.PreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.data.locallibrary.localMediaIdentityKey
import com.luc4n3x.levyra.data.locallibrary.withLocalMediaStream
import com.luc4n3x.levyra.data.locallibrary.withoutPreferredLocalStream
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.network.LevyraNetworkConfiguration
import com.luc4n3x.levyra.data.network.YoutubeClientIdentityInterceptor
import com.luc4n3x.levyra.data.network.YoutubeRegionProfile
import com.luc4n3x.levyra.data.network.YoutubeStreamClientIdentity
import com.luc4n3x.levyra.data.network.YoutubeStreamClientIdentityRegistry
import com.luc4n3x.levyra.data.hqaudio.HighQualityAudioProvider
import com.luc4n3x.levyra.data.hqaudio.RetiredAudioProviders
import com.luc4n3x.levyra.data.hqaudio.HighQualityAudioResolver
import com.luc4n3x.levyra.data.hqaudio.HighQualityMappingStore
import com.luc4n3x.levyra.data.hqaudio.HighQualityBackgroundLookup
import com.luc4n3x.levyra.data.hqaudio.HighQualityPlaybackCoordinator
import com.luc4n3x.levyra.data.hqaudio.HighQualityProviderHttpClient
import com.luc4n3x.levyra.data.hqaudio.OkHttpProviderExchange
import com.luc4n3x.levyra.data.hqaudio.ProviderHttpExchange
import com.luc4n3x.levyra.data.hqaudio.SharedPreferencesMappingStorage
import com.luc4n3x.levyra.data.hqaudio.jiosaavn.JioSaavnAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.ArcodAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.KuwoAudioProvider
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalAudioProvider
import com.luc4n3x.levyra.domain.DownloadQualitySource
import com.luc4n3x.levyra.domain.DownloadQualityUnavailableException
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.LevyraAudioQuality
import com.luc4n3x.levyra.domain.PlaybackDeliveryMethod
import com.luc4n3x.levyra.domain.PlaybackStreamDescriptor
import com.luc4n3x.levyra.domain.PlaybackStreamKind
import com.luc4n3x.levyra.domain.PlaybackStreamProvenance
import com.luc4n3x.levyra.domain.ResolvedPlaybackManifest
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.hasReusableVideoPlaybackPayload
import com.luc4n3x.levyra.domain.hasVideoPlaybackPayload
import com.luc4n3x.levyra.extraction.audio.StreamQuality
import com.luc4n3x.levyra.player.PlaybackCacheHintStore
import com.luc4n3x.levyra.player.PlaybackStartTimeline
import com.luc4n3x.levyra.player.offline.isAllowedOfflineExportSource
import com.luc4n3x.levyra.player.offline.isAllowedOfflineYoutubeSource
import com.luc4n3x.levyra.player.offline.isAttestedOfflineAudio
import com.luc4n3x.levyra.player.isTransientNetworkFailure
import com.luc4n3x.levyra.player.playbackCacheReadSpec
import com.luc4n3x.levyra.player.sabr.SabrStreamSpec
import com.luc4n3x.levyra.runtime.RuntimeHooks
import com.luc4n3x.levyra.runtime.RuntimeSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.VideoStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor
import timber.log.Timber
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

internal const val EDITORIAL_ARTWORK_LOCK_TAG = "editorial-artwork-lock"

private fun PlaybackFailureKind.httpStatusCode(): Int = when (this) {
    PlaybackFailureKind.Forbidden -> 403
    PlaybackFailureKind.NotFound -> 404
    PlaybackFailureKind.Gone -> 410
    PlaybackFailureKind.RangeNotSatisfiable -> 416
    PlaybackFailureKind.RateLimited -> 429
    PlaybackFailureKind.ServerError -> 500
    else -> 0
}

internal fun isMp4OfflineAudioCandidate(mimeOrFormat: String, url: String): Boolean {
    val format = mimeOrFormat.lowercase()
    val cleanUrl = url.lowercase()
    val path = cleanUrl.substringBefore('?').substringBefore('#')
    return format.contains("mpeg_4") ||
        format.contains("mpeg-4") ||
        format.contains("m4a") ||
        format.contains("mp4") ||
        cleanUrl.contains("mime=audio%2fmp4") ||
        cleanUrl.contains("mime=audio/mp4") ||
        path.endsWith(".m4a") ||
        path.endsWith(".mp4")
}

private const val AUDIO_TRACK_SCORE_BAND = 100_000_000
private const val AUDIO_LANGUAGE_SCORE_BAND = 10_000_000
private const val AUDIO_FORMAT_SCORE_LIMIT = AUDIO_LANGUAGE_SCORE_BAND / 2 - 1

internal fun youtubeAudioTrackTier(format: JSONObject): Int {
    val audioTrack = format.optJSONObject("audioTrack") ?: return 1
    return when {
        audioTrack.optBoolean("isAutoDubbed", false) -> 0
        audioTrack.optBoolean("audioIsDefault", false) -> 2
        else -> 1
    }
}

internal fun youtubeAudioTrackTier(
    format: JSONObject,
    resolvedUrl: String = "",
    preferredLanguage: String? = null
): Int = AudioLanguageIntelligence.parseFromFormat(format, resolvedUrl, preferredLanguage).tier

internal fun extractorAudioTrackTier(type: AudioTrackType?, autoGenerated: Boolean): Int = when {
    autoGenerated -> 0
    type == AudioTrackType.ORIGINAL -> 5
    type == null -> 4
    type == AudioTrackType.SECONDARY -> 3
    type == AudioTrackType.DUBBED -> 2
    type == AudioTrackType.DESCRIPTIVE -> 1
    else -> 1
}

internal fun extractorAudioTrackTier(
    stream: AudioStream,
    preferredLanguage: String? = null
): Int = AudioLanguageIntelligence.parseFromExtractor(stream, preferredLanguage).tier

internal fun strictAudioSelectionScore(
    trackTier: Int,
    formatScore: Int,
    languagePreferenceRank: Int = 0
): Int =
    trackTier * AUDIO_TRACK_SCORE_BAND +
        languagePreferenceRank.coerceIn(0, 2) * AUDIO_LANGUAGE_SCORE_BAND +
        formatScore.coerceIn(-AUDIO_FORMAT_SCORE_LIMIT, AUDIO_FORMAT_SCORE_LIMIT)

internal fun playbackStreamDiagnostics(url: String): String {
    if (url.isBlank()) return "empty"
    val query = url.substringAfter('?', "")
    fun parameter(name: String): String = query.split('&')
        .firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')
        ?.takeIf { it.isNotEmpty() }
        ?: "-"
    val proofOfOrigin = if (parameter("pot") == "-") "no" else "yes"
    return "itag=${parameter("itag")} mime=${parameter("mime")} client=${parameter("c")} " +
        "ratebypass=${parameter("ratebypass")} pot=$proofOfOrigin expire=${parameter("expire")}"
}

internal fun isMuxedMp4ExportUrl(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains("mime=video%2fmp4") || lower.contains("mime=video/mp4")
}

internal fun supportsOfflineExport(manifest: ResolvedPlaybackManifest): Boolean {
    if (manifest.selectedVideoUrl.isNotBlank()) return false
    if (!YoutubeStreamCapability.servesCompleteStream(manifest.selectedAudioUrl)) return false
    return manifest.supportsMp4AudioExport() || isMuxedMp4ExportUrl(manifest.selectedAudioUrl)
}

internal fun rebaseResolvedTrack(original: Track, resolved: Track): Track {
    val artworkSafe = LevyraPersonalOrbit.preferAlbumArtwork(original, resolved)
    return artworkSafe.copy(
        streamUrl = resolved.streamUrl,
        videoStreamUrl = resolved.videoStreamUrl,
        videoSubtitleTracks = resolved.videoSubtitleTracks,
        videoUrl = resolved.videoUrl.ifBlank { original.videoUrl },
        durationMs = resolved.durationMs.takeIf { it > 0L } ?: original.durationMs,
        source = resolved.source,
        youtubeLoudnessDb = resolved.youtubeLoudnessDb ?: original.youtubeLoudnessDb,
        youtubePerceptualLoudnessDb = resolved.youtubePerceptualLoudnessDb ?: original.youtubePerceptualLoudnessDb,
        youtubeLikeCount = resolved.youtubeLikeCount.takeIf { it >= 0L } ?: original.youtubeLikeCount,
        youtubeViewCount = resolved.youtubeViewCount.takeIf { it >= 0L } ?: original.youtubeViewCount,
        playbackManifest = resolved.playbackManifest
    )
}

internal fun cachedPlaybackFor(requested: Track, cached: Track): Track? = when {
    !AudioVersionChoices.allowsStream(requested.copy(playbackManifest = cached.playbackManifest)) -> null
    cached.id == requested.id -> cached
    else -> rebaseResolvedTrack(requested, cached)
}

internal fun savedSourceTrack(track: Track, sourceVideoId: String, sourceVideoUrl: String, isVideoMode: Boolean): Track {
    val playsChosenVersion = !isVideoMode && sourceVideoId == AudioVersionChoices.chosenVideoId(track)
    return track.copy(
        id = sourceVideoId,
        videoUrl = sourceVideoUrl.takeIf { it.isNotBlank() && !playsChosenVersion } ?: "https://www.youtube.com/watch?v=$sourceVideoId",
        audioVideoId = if (isVideoMode) track.audioVideoId else sourceVideoId,
        streamUrl = "",
        videoStreamUrl = "",
        playbackManifest = null
    )
}

internal fun preserveEditorialArtwork(presented: Track, resolved: Track): Track {
    val artworkLocked = presented.source.equals("Levyra Editorial", ignoreCase = true) ||
        EDITORIAL_ARTWORK_LOCK_TAG in presented.moodTags
    if (!artworkLocked) return resolved
    val artwork = presented.largeThumbnailUrl.trim().ifBlank { presented.thumbnailUrl.trim() }
    if (artwork.isBlank()) return resolved
    return resolved.copy(
        thumbnailUrl = artwork,
        largeThumbnailUrl = artwork,
        moodTags = resolved.moodTags + EDITORIAL_ARTWORK_LOCK_TAG
    )
}

internal suspend fun <T> withinPlaybackResolveBudget(timeoutMs: Long, block: suspend () -> T): T {
    val outcome = withTimeoutOrNull(timeoutMs) { Result.success(block()) }
        ?: throw PlaybackBlockedException("YouTube lento: sto aspettando lo stream più del previsto, riprova tra qualche secondo")
    return outcome.getOrThrow()
}

internal enum class StreamProbeVerdict(val playable: Boolean) {
    Confirmed(true),
    Inconclusive(true),
    Unavailable(false),
    Rejected(false),
    Forbidden(false)
}

internal fun classifyStreamProbeResponse(code: Int, contentType: String, sampleBytes: Int): StreamProbeVerdict {
    if (code == 429 || code in 500..599) return StreamProbeVerdict.Unavailable
    if (code == 403) return StreamProbeVerdict.Forbidden
    if (code !in 200..299) return StreamProbeVerdict.Rejected
    val type = contentType.lowercase()
    if (type.contains("text/html") || type.contains("application/json")) return StreamProbeVerdict.Rejected
    return if (sampleBytes > 0) StreamProbeVerdict.Confirmed else StreamProbeVerdict.Rejected
}

private const val STREAM_PROBE_BYTES = 8_192L
internal const val MAX_STREAM_SELECTION_PROBES = 3

internal suspend fun <T : Any> firstPlayableSelection(
    select: () -> T?,
    probe: suspend (T) -> StreamProbeVerdict,
    block: (T) -> Unit
): T? {
    repeat(MAX_STREAM_SELECTION_PROBES) {
        val selection = select() ?: return null
        val verdict = probe(selection)
        if (verdict.playable) return selection
        if (verdict == StreamProbeVerdict.Unavailable) return null
        block(selection)
    }
    return null
}

internal suspend fun <T> firstPlayableAudio(
    candidates: List<T>,
    stopAtFirstFailure: Boolean,
    urlOf: (T) -> String?,
    probe: suspend (String) -> StreamProbeVerdict
): Pair<T, String>? {
    for (candidate in candidates) {
        val url = urlOf(candidate) ?: continue
        val verdict = probe(url)
        if (verdict.playable) return candidate to url
        if (stopAtFirstFailure || verdict == StreamProbeVerdict.Forbidden) return null
    }
    return null
}

internal suspend fun videoStreamVerdict(
    muxed: Boolean,
    separateAudioConfirmed: Boolean,
    probe: suspend () -> StreamProbeVerdict
): StreamProbeVerdict = if (separateAudioConfirmed && !muxed) StreamProbeVerdict.Confirmed else probe()

internal fun streamProbeRange(url: String): String {
    val length = url.toHttpUrlOrNull()?.queryParameter("clen")?.toLongOrNull()
    return if (length != null && length > STREAM_PROBE_BYTES) {
        "bytes=${length - STREAM_PROBE_BYTES}-${length - 1}"
    } else {
        "bytes=0-${STREAM_PROBE_BYTES - 1}"
    }
}

internal fun streamProbeFailureVerdict(error: Throwable): StreamProbeVerdict = when (error) {
    is java.net.UnknownServiceException, is javax.net.ssl.SSLPeerUnverifiedException -> StreamProbeVerdict.Rejected
    is javax.net.ssl.SSLHandshakeException ->
        if (error.cause is java.security.cert.CertificateException) StreamProbeVerdict.Rejected else StreamProbeVerdict.Inconclusive
    is java.io.IOException -> StreamProbeVerdict.Inconclusive
    else -> StreamProbeVerdict.Rejected
}

internal class RecentStreamProbes(
    private val ttlMs: Long = 60_000L,
    private val maxEntries: Int = 64,
    private val clock: () -> Long = SystemClock::elapsedRealtime
) {
    private class Entry(val verdict: StreamProbeVerdict, val scope: String, val at: Long)

    private val verdicts = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean = size > maxEntries
    }

    @Synchronized
    fun remember(url: String, verdict: StreamProbeVerdict, scope: String) {
        if (verdict.playable) verdicts[url] = Entry(verdict, scope, clock()) else verdicts.remove(url)
    }

    @Synchronized
    fun recall(url: String, scope: String): StreamProbeVerdict? {
        val entry = verdicts[url] ?: return null
        if (entry.scope == scope && clock() - entry.at in 0..ttlMs) return entry.verdict
        verdicts.remove(url)
        return null
    }

    @Synchronized
    fun forget(url: String) {
        verdicts.remove(url)
    }
}

internal fun parseRetryAfterMs(value: String?, nowWallMs: Long = System.currentTimeMillis()): Long? {
    val text = value?.trim().orEmpty()
    if (text.isEmpty()) return null
    text.toLongOrNull()?.let { seconds -> return if (seconds >= 0L) seconds.coerceAtMost(86_400L) * 1_000L else null }
    return runCatching {
        java.time.ZonedDateTime.parse(text, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - nowWallMs
    }.getOrNull()?.coerceAtLeast(0L)
}

internal class YoutubeRateLimitCooldown(
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val minBackoffMs: Long = 5_000L,
    private val maxBackoffMs: Long = 300_000L
) {
    private var untilMs = 0L
    private var nextBackoffMs = minBackoffMs
    private var scope = ""

    @Synchronized
    fun remainingMs(currentScope: String): Long {
        if (scope != currentScope) return 0L
        return (untilMs - clock()).coerceIn(0L, maxBackoffMs)
    }

    @Synchronized
    fun onRateLimited(retryAfter: String?, currentScope: String) {
        if (scope != currentScope) {
            scope = currentScope
            untilMs = 0L
            nextBackoffMs = minBackoffMs
        }
        val waitMs = maxOf(nextBackoffMs, parseRetryAfterMs(retryAfter) ?: 0L).coerceAtMost(maxBackoffMs)
        untilMs = maxOf(untilMs, clock() + waitMs)
        nextBackoffMs = (nextBackoffMs * 2L).coerceAtMost(maxBackoffMs)
    }

    @Synchronized
    fun onSuccess(requestScope: String) {
        if (scope != requestScope) return
        untilMs = 0L
        nextBackoffMs = minBackoffMs
    }
}

internal fun needsCatalogYoutubeIdentity(track: Track): Boolean =
    !track.isPersonalCollectionTrack() && !track.source.equals("Offline", ignoreCase = true) && track.streamUrl.isBlank() &&
        PlaybackSourceIdentity.catalogVideoId(track).isBlank()

private const val YOUTUBE_NONCE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
private const val MAX_YOUTUBE_JSON_RESPONSE_BYTES = 8L * 1024L * 1024L
private val youtubeNonceRandom = SecureRandom()

private fun normalizedYoutubeCountryCode(countryCode: String): String {
    val normalized = countryCode.trim().uppercase()
    return normalized.takeIf { it.length == 2 && it.all { char -> char in 'A'..'Z' } } ?: "US"
}

internal fun visionOsUserAgent(countryCode: String): String {
    val country = normalizedYoutubeCountryCode(countryCode)
    return "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; $country)"
}

internal fun androidReelUserAgent(
    countryCode: String,
    clientVersion: String = PlaybackCompatibilityPolicy.DEFAULT_ANDROID_REEL_CLIENT_VERSION
): String {
    val country = normalizedYoutubeCountryCode(countryCode)
    return "com.google.android.youtube/$clientVersion (Linux; U; Android 15; $country) gzip"
}

internal fun applyVisionOsClientIdentity(client: JSONObject): JSONObject {
    return client
        .put("deviceMake", "Apple")
        .put("deviceModel", "RealityDevice17,1")
        .put("osName", "visionOS")
        .put("osVersion", "26.6.0.23O770")
        .put("platform", "MOBILE")
        .put("clientScreen", "WATCH")
}

internal fun buildAndroidReelContext(
    hl: String,
    gl: String,
    visitorData: String,
    clientVersion: String = PlaybackCompatibilityPolicy.DEFAULT_ANDROID_REEL_CLIENT_VERSION
): JSONObject {
    val client = JSONObject()
        .put("clientName", "ANDROID")
        .put("clientVersion", clientVersion)
        .put("clientScreen", "WATCH")
        .put("platform", "MOBILE")
        .put("osName", "Android")
        .put("osVersion", "16")
        .put("androidSdkVersion", 36)
        .put("hl", hl.trim().ifBlank { "en" })
        .put("gl", normalizedYoutubeCountryCode(gl))
        .put("utcOffsetMinutes", 0)
    visitorData.trim().takeIf { it.isNotBlank() }?.let { client.put("visitorData", it) }
    return JSONObject()
        .put("client", client)
        .put(
            "request",
            JSONObject()
                .put("internalExperimentFlags", JSONArray())
                .put("useSsl", true)
        )
        .put("user", JSONObject().put("lockedSafetyMode", false))
}

internal fun buildAndroidReelRequestBody(
    videoId: String,
    cpn: String,
    hl: String,
    gl: String,
    visitorData: String,
    clientVersion: String = PlaybackCompatibilityPolicy.DEFAULT_ANDROID_REEL_CLIENT_VERSION
): JSONObject {
    return JSONObject()
        .put("context", buildAndroidReelContext(hl, gl, visitorData, clientVersion))
        .put(
            "playerRequest",
            JSONObject()
                .put("videoId", videoId)
                .put("cpn", cpn)
                .put("contentCheckOk", true)
                .put("racyCheckOk", true)
        )
        .put("disablePlayerResponse", false)
}

internal fun androidReelFormats(response: JSONObject): JSONArray {
    return response
        .optJSONObject("playerResponse")
        ?.optJSONObject("streamingData")
        ?.optJSONArray("formats")
        ?: JSONArray()
}

internal fun generateYoutubeNonce(length: Int): String {
    require(length > 0)
    return buildString(length) {
        synchronized(youtubeNonceRandom) {
            repeat(length) {
                append(YOUTUBE_NONCE_ALPHABET[youtubeNonceRandom.nextInt(YOUTUBE_NONCE_ALPHABET.length)])
            }
        }
    }
}

internal fun readBoundedYoutubeJsonBody(
    body: ResponseBody,
    maxBytes: Long = MAX_YOUTUBE_JSON_RESPONSE_BYTES
): String {
    require(maxBytes in 1..Int.MAX_VALUE.toLong())
    val declaredLength = body.contentLength()
    if (declaredLength > maxBytes) {
        throw IOException("YouTube JSON response exceeds $maxBytes byte limit")
    }
    val output = ByteArrayOutputStream(
        declaredLength.takeIf { it in 1..maxBytes }?.toInt() ?: 8192
    )
    body.byteStream().use { input ->
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("YouTube JSON response exceeds $maxBytes byte limit")
            }
            output.write(buffer, 0, read)
        }
    }
    return output.toByteArray().toString(StandardCharsets.UTF_8)
}

class PlaybackResolver private constructor(private val context: Context) {
    companion object {
        private const val YOUTUBE_VIDEO_ID_PATTERN = "[A-Za-z0-9_-]{11}"
        private const val LEVYRA_EXTRACTOR_PROVIDER = "LevyraExtractor"
        private const val LEVYRA_EXTRACTOR_HLS_PROVIDER = "LevyraExtractor HLS"
        private const val AUDIO_HEALTH_MODE = "audio-v2"
        private const val VIDEO_HEALTH_MODE = "video"
        private const val MAX_STREAM_CACHE_ENTRIES = 128
        private const val MAX_FAILED_PLAYBACK_URLS = 256
        private const val MAX_STRATEGY_ORIGINS = 256
        private const val MAX_SABR_CANDIDATES = 2
        private const val AUDIO_MANIFEST_MAX_STREAMS = 10
        private const val VIDEO_MANIFEST_MAX_STREAMS = 16
        private const val VIDEO_LADDER_UPGRADE_BUDGET_MS = 6_000L
        private const val CONFIRMED_STREAM_CLIENT_TTL_MS = 10L * 60L * 1000L
        private const val HLS_SIGNATURE_BYTES = 2_048L
        private const val MAX_HLS_MANIFEST_BYTES = 1_048_576L
        private const val ALTERNATIVE_STREAM_QUARANTINE_MS = 30L * 60L * 1000L
        private const val CATALOG_IDENTITY_BUDGET_MS = 3_500L
        private const val RESCUE_NORMAL_BUDGET_MS = 19_000L
        private const val CHOSEN_VERSION_DOWNLOAD_BUDGET_MS = 36_000L
        private const val CATALOG_MATCH_SEARCH_BUDGET_MS = 3_000L
        private val youtubeVideoIdRegex = Regex(YOUTUBE_VIDEO_ID_PATTERN)
        private val whitespaceRunRegex = Regex("\\s+")
        private val controlCharacterRegex = Regex("[\u0000-\u001F]")
        private val expireParameterRegex = Regex("(?:[?&])expires?=(\\d+)", RegexOption.IGNORE_CASE)
        private val mimeCodecsRegex = Regex("codecs=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        private val resolutionHeightRegex = Regex("(\\d+)p")
        private val youtubeVideoUrlRegex = Regex("(?:v=|/shorts/|/embed/|/live/|youtu\\.be/)($YOUTUBE_VIDEO_ID_PATTERN)")
        private val youtubeSearchResultVideoIdRegex = Regex("""\\?[\"]videoId\\?[\"]\s*:\s*\\?[\"]($YOUTUBE_VIDEO_ID_PATTERN)\\?[\"]""")

        @Volatile
        private var instance: PlaybackResolver? = null

        fun getInstance(context: Context): PlaybackResolver {
            return instance ?: synchronized(this) {
                instance ?: PlaybackResolver(context.applicationContext).also { instance = it }
            }
        }
    }

    private val apiKey = BuildConfig.YOUTUBE_INNERTUBE_API_KEY
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val prefs = context.getSharedPreferences("levyra_stream_cache", Context.MODE_PRIVATE)
    private val clientHealthPrefs = context.getSharedPreferences("levyra_innertube_client_health", Context.MODE_PRIVATE)
    private val userPreferences = LevyraPreferences(context)
    private val streamCache = ConcurrentHashMap<String, CachedStream>()
    private val streamCacheMutationLock = Any()
    private val resolverGeneration = AtomicLong(System.currentTimeMillis().coerceAtLeast(1L))
    private val resolveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val singleFlight = PlaybackSingleFlight<String, Track>(resolveScope)
    private val recentStreamProbes = RecentStreamProbes()
    private val confirmedStreamClients = ConfirmedStreamClients(ttlMs = CONFIRMED_STREAM_CLIENT_TTL_MS)
    private val youtubeRateLimit = YoutubeRateLimitCooldown()
    private val clientHealth = ConcurrentHashMap<String, ClientHealth>()
    private val failedPlaybackUrls = ConcurrentHashMap<String, Long>()
    private val failedPlaybackUrlsMutationLock = Any()
    private val youtubeEngagementCache = ConcurrentHashMap<String, CachedYoutubeEngagement>()
    private val videoSelector = LevyraVideoStreamSelector(context)
    private val youtubeHttpClient: OkHttpClient
        get() = LevyraHttpClientFactory.youtubePlayer(context)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val playbackSecurity = YoutubePlaybackSecurity.getInstance(context)
    private val personalCollections by lazy { PersonalCollectionRepository.get(context) }
    private val preferredLocalAudio by lazy { PreferredLocalAudio.get(context) }
    private val playbackPolicyStore = PlaybackCompatibilityPolicyStore(
        context,
        youtubeHttpClient,
        BuildConfig.VERSION_CODE
    )
    private val resilienceEngine = PlaybackResilienceEngine(context)
    private val strategyHealth = PlaybackStrategyHealthStore(context)
    private val resolutionLog = PlaybackResolutionLog()
    private val strategyOriginByUrl = ConcurrentHashMap<String, PlaybackStrategyOrigin>()
    private val sourceMatchStore = PlaybackSourceMatchStore(LevyraDatabase.get(context).playbackSourceMatchDao())
    private val localMediaDao = LevyraDatabase.get(context).localMediaDao()
    private val sourceMatchMutationMutex = Mutex()
    private val sourceMatchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val highQualityPlayback = HighQualityPlaybackCoordinator(
        HighQualityAudioResolver(
            providers = highQualityProviders(
                OkHttpProviderExchange(HighQualityProviderHttpClient::client)
            ),
            mappingStore = HighQualityMappingStore(SharedPreferencesMappingStorage(context)),
            scope = resolveScope
        )
    ).apply {
        mode = userPreferences.highQualityAudioMode()
        qobuzEnabled = userPreferences.qobuzEnabled()
    }

    private val highQualityDownloadDelegate = lazy {
        HighQualityPlaybackCoordinator(HighQualityAudioResolver(
            providers = highQualityProviders(
                OkHttpProviderExchange(HighQualityProviderHttpClient::downloadClient),
                TidalAudioProvider.LOUDL_DOWNLOAD_BUDGET_MS
            ).filter {
                it.lossless && it.id != RetiredAudioProviders.QOBUZ_ID
            },
            mappingStore = HighQualityMappingStore(SharedPreferencesMappingStorage(context)),
            scope = resolveScope,
            lookupBudgetMs = HighQualityPlaybackCoordinator.DOWNLOAD_LOOKUP_BUDGET_MS,
            losslessLaneBudgetMs = HighQualityPlaybackCoordinator.DOWNLOAD_LANE_BUDGET_MS,
            arcodMinimumTimeoutBudgetMs = HighQualityProviderHttpClient.DOWNLOAD_READ_TIMEOUT_MS
        )).apply { mode = highQualityPlayback.mode }
    }
    private val highQualityDownloads by highQualityDownloadDelegate

    private fun highQualityProviders(
        exchange: ProviderHttpExchange,
        loudlBudgetMs: Long = TidalAudioProvider.LOUDL_PLAYBACK_BUDGET_MS
    ): List<HighQualityAudioProvider> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            add(TidalAudioProvider(java.io.File(context.cacheDir, "tidal-manifests"), loudlBudgetMs = loudlBudgetMs))
            add(KuwoAudioProvider(exchange))
            add(ArcodAudioProvider(exchange))
        }
        add(JioSaavnAudioProvider(exchange))
    }
    private val fallbackTtlMs = 90L * 60L * 1000L
    private val maxTtlMs = 5L * 60L * 60L * 1000L
    private val youtubeEngagementTtlMs = 12L * 60L * 60L * 1000L
    private val youtubeEngagementNegativeTtlMs = 30L * 60L * 1000L
    private val youtubeEngagementCacheMaxEntries = 192
    private val playbackResolveTimeoutMs = 30_000L
    private val offlineResolveTimeoutMs = 60_000L
    private val hedgeBudgetMs = LevyraResolverLatency.INNER_TUBE_HEDGE_BUDGET_MS
    private val streamProbeClientLock = Any()

    @Volatile
    private var streamProbeClientGeneration = -1L

    @Volatile
    private var streamProbeClient: OkHttpClient? = null
    private val searchFallbackClient: OkHttpClient = youtubeHttpClient.newBuilder()
        .connectTimeout(800, TimeUnit.MILLISECONDS)
        .readTimeout(2_000, TimeUnit.MILLISECONDS)
        .writeTimeout(500, TimeUnit.MILLISECONDS)
        .callTimeout(2_400, TimeUnit.MILLISECONDS)
        .build()

    @Volatile
    private var selectedAudioQuality = userPreferences.audioQuality()

    @Volatile
    private var selectedPreferredAudioLanguage = AudioLanguageIntelligence.normalizeLanguage(userPreferences.preferredAudioLanguage())

    private val audioLanguageRevision = AtomicLong(0L)

    @Volatile
    private var lastNetworkWarmAt = 0L

    private val profiles = listOf(
        ClientProfile("VISIONOS", "1.04", "Apple Vision Pro", visionOsUserAgent("US"), false, 0L, 0, false),
        ClientProfile("ANDROID_VR", "1.65.10", "Android VR", "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip", true, 0L, 1, true),
        ClientProfile("ANDROID_MUSIC", "8.10.52", "Android Music", "Mozilla/5.0 (Linux; Android 15; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) com.google.android.apps.youtube.music/8.10.52", true, 0L, 2, false),
        ClientProfile("ANDROID", "19.44.38", "Android", "com.google.android.youtube/19.44.38 (Linux; U; Android 15)", true, 0L, 3, false),
        ClientProfile("IOS", "20.10.4", "iOS", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3 like Mac OS X; it_IT)", false, 0L, 4, false),
        ClientProfile("WEB_REMIX", "1.20260804.16.00", "YouTube Music Web", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36", false, 0L, 5, true),
        ClientProfile(YoutubeWebClientIdentity.CLIENT_NAME, YoutubeWebClientIdentity.CLIENT_VERSION, "YouTube Web", YoutubeWebClientIdentity.USER_AGENT, false, 0L, 6, true),
        ClientProfile("WEB_EMBEDDED_PLAYER", "1.20260423.01.00", "Embedded Player", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36", false, 0L, 7, false)
    )

    init {
        restoreCache()
        restoreClientHealth()
        applyExtractorClientPolicy()
        refreshPlaybackPolicyInBackground(force = true, reason = "startup")
    }

    private fun applyExtractorClientPolicy() {
        val policy = playbackPolicyStore.current()
        PlaybackClientCapabilities.publish(policy)
        val androidVrEnabled = policy.isClientCapabilityEnabled("ANDROID_VR", PlaybackClientCapability.PLAYER)
        YoutubeStreamExtractor.setAndroidVrPlayerClientEnabled(androidVrEnabled)
        Timber.i("Playback compatibility clients androidVrEnabled=%s", androidVrEnabled)
    }

    fun setAudioQuality(value: String) {
        selectedAudioQuality = normalizeAudioQuality(value)
    }

    fun setPreferredAudioLanguage(value: String) {
        val normalized = AudioLanguageIntelligence.normalizeLanguage(value)
        synchronized(streamCacheMutationLock) {
            if (normalized == selectedPreferredAudioLanguage) return
            selectedPreferredAudioLanguage = normalized
            audioLanguageRevision.incrementAndGet()
            resolverGeneration.incrementAndGet()
        }
    }

    fun invalidateVideoQualitySelection() {
        synchronized(streamCacheMutationLock) {
            resolverGeneration.incrementAndGet()
            streamCache.keys.removeAll { it.contains("_video_") }
        }
    }

    private fun preferredAudioLanguageSnapshot(): Pair<String, Long> =
        synchronized(streamCacheMutationLock) {
            selectedPreferredAudioLanguage to audioLanguageRevision.get()
        }

    private fun isDisabledPremiumSource(track: Track): Boolean =
        track.playbackManifest?.alternativeSource?.providerId in
            setOf(RetiredAudioProviders.QOBUZ_ID)

    private fun canReuseProvidedPlayback(track: Track): Boolean {
        if (isDisabledPremiumSource(track)) return false
        val (preferredLanguage, revision) = preferredAudioLanguageSnapshot()
        return AudioLanguageIntelligence.canReuseProvidedPlayback(
            manifest = track.playbackManifest,
            streamUrl = track.streamUrl,
            preferredLanguage = preferredLanguage,
            languageRevision = revision
        )
    }

    fun prefersLosslessAudio(): Boolean = highQualityPlayback.mode.lossless

    fun setQobuzEnabled(enabled: Boolean) {
        highQualityPlayback.qobuzEnabled = enabled
    }

    fun setHighQualityAudioMode(mode: HighQualityAudioMode) {
        highQualityPlayback.mode = mode
        if (highQualityDownloadDelegate.isInitialized()) highQualityDownloads.mode = mode
    }

    private fun refreshPlaybackPolicyInBackground(force: Boolean, reason: String) {
        if (!force && !playbackPolicyStore.needsRefresh()) return
        resolveScope.launch {
            val changed = runCatchingPreservingCancellation {
                playbackPolicyStore.refresh(force = force, reason = reason)
            }.onFailure { error ->
                Timber.w(error, "Playback compatibility policy refresh failed reason=%s", reason)
            }.getOrDefault(false)
            applyExtractorClientPolicy()
            if (changed) clearResolvedStreamCaches()
        }
    }

    private suspend fun clearResolvedStreamCaches() {
        sourceMatchMutationMutex.withLock {
            synchronized(streamCacheMutationLock) {
                resolverGeneration.incrementAndGet()
                streamCache.clear()
                prefs.edit().clear().apply()
                strategyOriginByUrl.clear()
                YoutubeStreamClientIdentityRegistry.clear()
            }
            sourceMatchStore.clearOnline()
        }
    }

    private fun normalizeAudioQuality(value: String): String = LevyraAudioQuality.normalize(value)

    fun warmNetwork() {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        if (!hasInternetCapableNetwork()) return
        val now = System.currentTimeMillis()
        if (now - lastNetworkWarmAt < 15_000L) return
        lastNetworkWarmAt = now
        listOf(
            "https://www.youtube.com/generate_204",
            "https://music.youtube.com/generate_204",
            "https://youtubei.googleapis.com/generate_204"
        ).forEach { url ->
            val request = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", effectiveProfiles().firstOrNull()?.userAgent ?: profiles.first().userAgent)
                .build()
            youtubeHttpClient.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Timber.d(e, "youtube warmup failed")
                }

                override fun onResponse(call: Call, response: okhttp3.Response) {
                    response.close()
                }
            })
        }
    }

    fun warmPlaybackSecurity() {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        if (!hasInternetCapableNetwork()) return
        playbackSecurity.warmUp()
    }

    suspend fun enrichYoutubeEngagement(track: Track): Track {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return track
        if (track.source.equals("Offline", ignoreCase = true)) return track
        if (track.youtubeLikeCount >= 0L && track.youtubeViewCount >= 0L) return track
        val videoId = PlaybackSourceIdentity.sourceVideoId(track)
        if (videoId.isBlank()) return track
        val now = System.currentTimeMillis()
        youtubeEngagementCache[videoId]?.let { cached ->
            if (now < cached.expiresAtMs) {
                return track.withYoutubeEngagement(cached.likeCount, cached.viewCount)
            }
            youtubeEngagementCache.remove(videoId, cached)
        }
        val videoUrl = track.videoUrl.ifBlank { "https://www.youtube.com/watch?v=$videoId" }
        return withContext(Dispatchers.IO) {
            runCatchingPreservingCancellation {
                NewPipeRuntime.ensure()
                StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            }.fold(
                onSuccess = { info ->
                    cacheYoutubeEngagement(videoId, info.likeCount, info.viewCount)
                    recordSyntheticDisclosure(track, info)
                    track.withYoutubeEngagement(info.likeCount, info.viewCount)
                },
                onFailure = { error ->
                    Timber.d(error, "youtube engagement unavailable for %s", videoId)
                    cacheYoutubeEngagement(videoId, -1L, -1L)
                    track
                }
            )
        }
    }

    private fun recordSyntheticDisclosure(track: Track, info: StreamInfo) {
        if (!info.isSyntheticContentDisclosed) return
        PlaybackContentFilterRepository.get(context).recordPlatformDisclosure(track, info.id)
    }

    fun cached(requestedTrack: Track, isVideoMode: Boolean = false): Track? {
        val track = requestedTrack.withoutPreferredLocalStream()
        if (track.isPersonalCollectionTrack()) return null
        val normal = cached(track, isVideoMode, selectedAudioQuality)
        highQualityPlayback.cachedUpgrade(
            track = track,
            normalCached = normal,
            isVideoMode = isVideoMode,
            audioQuality = selectedAudioQuality,
            provenance = ::basePlaybackProvenance
        )?.let { return it }
        if (normal != null && awaitsHighQualityUpgrade(track, isVideoMode, normal)) return null
        return normal
    }

    fun supportsVideoDescriptor(descriptor: PlaybackStreamDescriptor): Boolean =
        videoSelector.supportsDescriptor(descriptor)

    fun videoAutoTargetHeight(): Int = videoSelector.autoTargetHeight()

    fun awaitsHighQualityUpgrade(track: Track, isVideoMode: Boolean = false, normalCached: Track? = null): Boolean =
        highQualityPlayback.awaitsUpgrade(track, normalCached, isVideoMode, selectedAudioQuality) &&
            hasInternetCapableNetwork()

    private fun isMuxedAudioFallback(track: Track, isVideoMode: Boolean, audioQuality: String): Boolean =
        !isVideoMode && track.playbackManifest?.isMuxed == true &&
            !normalizeAudioQuality(audioQuality).equals("Low", true) &&
            hasInternetCapableNetwork()

    private fun playsAsProvided(track: Track, isVideoMode: Boolean, audioQuality: String): Boolean =
        track.streamUrl.isNotBlank() &&
            canReuseProvidedPlayback(track) &&
            !isMuxedAudioFallback(track, isVideoMode, audioQuality) &&
            !hasBlockedUrl(track) &&
            hasPayloadFor(track, isVideoMode) &&
            (!isVideoMode || track.hasReusableVideoPlaybackPayload()) &&
            streamStillFresh(track.streamUrl)

    private fun hasBlockedUrl(track: Track): Boolean =
        isPlaybackUrlBlocked(track.streamUrl) || (track.videoStreamUrl.isNotBlank() && isPlaybackUrlBlocked(track.videoStreamUrl))

    private fun hasPayloadFor(track: Track, isVideoMode: Boolean): Boolean =
        if (isVideoMode) track.hasVideoPlaybackPayload() else isPlayableAudioUrl(track.streamUrl)

    private fun cached(track: Track, isVideoMode: Boolean, audioQuality: String): Track? {
        if (playsAsProvided(track, isVideoMode, audioQuality)) {
            RuntimeHooks.cache(RuntimeSignal.CACHE_HIT)
            return track
        }
        val key = cacheKey(track, isVideoMode, audioQuality)
        val hit = streamCache[key] ?: run {
            RuntimeHooks.cache(RuntimeSignal.CACHE_MISS)
            return null
        }
        if (isDisabledPremiumSource(hit.track) || isMuxedAudioFallback(hit.track, isVideoMode, audioQuality)) {
            remove(key)
            return null
        }
        if (!isFresh(hit.expiresAt) || hasBlockedUrl(hit.track) || !hasPayloadFor(hit.track, isVideoMode)) {
            remove(key)
            RuntimeHooks.cache(RuntimeSignal.CACHE_EVICTION)
            return null
        }
        val playable = cachedPlaybackFor(track, hit.track)
        RuntimeHooks.cache(if (playable == null) RuntimeSignal.CACHE_MISS else RuntimeSignal.CACHE_HIT)
        return playable
    }

    fun invalidate(track: Track, isVideoMode: Boolean = false, offlineExport: Boolean = false) {
        if (offlineExport) return
        synchronized(streamCacheMutationLock) {
            if (canReuseProvidedPlayback(track)) {
                remove(cacheKey(track, isVideoMode))
            }
        }
    }

    fun reportPlaybackFailure(
        track: Track,
        isVideoMode: Boolean,
        reason: String,
        isOfflineExport: Boolean = false,
        audioQuality: String? = null,
        failedUrl: String? = null
    ) {
        if (isLocalPlaybackTrack(track)) {
            resilienceEngine.recordPlayerFailure(track.id, isVideoMode, reason)
            return
        }
        playbackCacheReadSpec(track.streamUrl)?.let { spec ->
            PlaybackCacheHintStore.forgetCacheKey(spec.cacheKey)
            return
        }
        if (highQualityPlayback.handlesFailure(track)) {
            val now = System.currentTimeMillis()
            quarantinePlaybackUrl(track.streamUrl, now + ALTERNATIVE_STREAM_QUARANTINE_MS, now)
            highQualityPlayback.reportFailure(track, reason)
            if (highQualityDownloadDelegate.isInitialized()) highQualityDownloads.reportFailure(track, reason)
            return
        }
        if (!hasValidatedInternet() && isNetworkFailureReason(reason)) {
            clearTransientClientPenalties()
            resilienceEngine.recordPlayerFailure(track.id, isVideoMode, reason)
            return
        }
        Timber.w(
            "playback failure source=%s mode=%s reason=%s stream=%s",
            track.source,
            playbackFailureMode(isVideoMode, isOfflineExport),
            reason.take(120),
            playbackStreamDiagnostics(track.streamUrl)
        )
        invalidate(track, isVideoMode, isOfflineExport)
        resilienceEngine.recordPlayerFailure(track.id, isVideoMode, reason)
        val failureKind = classifyPlaybackFailureReason(reason)
        recordRuntimeStrategyFailure(track, isVideoMode, isOfflineExport, failureKind)

        val now = System.currentTimeMillis()
        val lower = reason.lowercase()
        val recovery = resilienceEngine.recoveryPlan(reason)
        val provenance = track.playbackManifest?.provenance
        val attributedUrl = attributedPlaybackUrl(track, isVideoMode, failedUrl)
        recentStreamProbes.forget(track.streamUrl)
        attributedUrl?.let(recentStreamProbes::forget)
        provenance?.clientName?.let(confirmedStreamClients::forget)
        quarantinePlaybackFailureTargets(track, failureKind, attributedUrl, recovery.quarantineMs, now)
        applyPlaybackRecoveryActions(track, isVideoMode, isOfflineExport, reason, lower, recovery)

        val failureGeneration = resolverGeneration.get()
        val canPromoteAlternate = !isOfflineExport &&
            attributedUrl != null &&
            isCandidateLevelPlaybackFailure(failureKind)
        maybePromoteAlternateCandidate(
            track = track,
            isVideoMode = isVideoMode,
            audioQuality = audioQuality,
            expectedGeneration = failureGeneration,
            eligible = canPromoteAlternate
        )
        recordPersistentSourceFailureForGeneration(
            track = track,
            isVideoMode = isVideoMode,
            isOfflineExport = isOfflineExport,
            audioQuality = audioQuality,
            quarantineMs = sourceMatchQuarantineMs(lower, recovery.quarantineMs),
            expectedGeneration = failureGeneration
        )
    }

    private fun playbackFailureMode(isVideoMode: Boolean, isOfflineExport: Boolean): String = when {
        isVideoMode -> "video"
        isOfflineExport -> "offline"
        else -> "audio"
    }

    private fun recordRuntimeStrategyFailure(
        track: Track,
        isVideoMode: Boolean,
        isOfflineExport: Boolean,
        failureKind: PlaybackFailureKind
    ) {
        if (isOfflineExport) return
        strategyOriginFor(track, isVideoMode)?.let { origin ->
            strategyHealth.recordRuntimeFailure(
                mode = origin.mode,
                strategy = origin.strategy,
                kind = strategyHealthFailureKind(origin.mode, origin.strategy, failureKind)
            )
        }
    }

    private fun strategyHealthFailureKind(mode: String, strategy: String, kind: PlaybackFailureKind): PlaybackFailureKind =
        if (mode == AUDIO_HEALTH_MODE && strategy == PlaybackAudioStrategy.DIRECT.name) PlaybackFailureKind.Unknown else kind

    private fun attributedPlaybackUrl(track: Track, isVideoMode: Boolean, failedUrl: String?): String? {
        failedUrl?.takeIf { it.isNotBlank() }?.let { return it }
        val resolvedUrl = if (isVideoMode) {
            track.videoStreamUrl.ifBlank { track.streamUrl }
        } else {
            track.streamUrl
        }
        return resolvedUrl.takeIf { it.isNotBlank() }
    }

    private fun quarantinePlaybackFailureTargets(
        track: Track,
        failureKind: PlaybackFailureKind,
        attributedUrl: String?,
        quarantineMs: Long,
        now: Long
    ) {
        val targets = if (isCandidateLevelPlaybackFailure(failureKind)) {
            listOfNotNull(attributedUrl)
        } else {
            listOf(track.streamUrl, track.videoStreamUrl)
        }
        targets
            .filter { it.isNotBlank() }
            .forEach { quarantinePlaybackUrl(it, now + quarantineMs, now) }
    }

    private fun applyPlaybackRecoveryActions(
        track: Track,
        isVideoMode: Boolean,
        isOfflineExport: Boolean,
        reason: String,
        lowerReason: String,
        recovery: PlaybackRecoveryPlan
    ) {
        val provenance = track.playbackManifest?.provenance
        if (recovery.rotateClient) {
            val profile = provenance?.clientName
                ?.takeIf { it.isNotBlank() }
                ?.let { expected -> effectiveProfiles().firstOrNull { it.clientName == expected } }
                ?: profileFromSource(track.source)
            profile?.let { recordClientFailure(it, null, PlaybackBlockedException(reason)) }
        }
        if (recovery.refreshDecoder) {
            YoutubeLocalDecoder.notifyStreamRejected(track.source, provenance?.playerConfigIdentity)
        }
        if (recovery.refreshClientPolicy) {
            resolveScope.launch {
                val policyChanged = runCatchingPreservingCancellation {
                    playbackPolicyStore.refreshAfterRejection()
                }.onFailure { error ->
                    Timber.w(error, "Playback compatibility policy rejection refresh failed")
                }.getOrDefault(false)
                if (policyChanged) clearResolvedStreamCaches()
            }
        }
        if (recovery.refreshSecurity) {
            resolveScope.launch {
                runCatchingPreservingCancellation {
                    playbackSecurity.rotateIfNeeded(
                        PlaybackBlockedException(reason),
                        provenance?.securitySessionGeneration
                    )
                }.onFailure { error ->
                    Timber.w(error, "YouTube playback security refresh failed")
                }
            }
        }
        if (recovery.rotateCodec && !isOfflineExport) {
            videoSelector.reportPlaybackFailure(track.videoStreamUrl.ifBlank { track.streamUrl }, lowerReason)
        }
    }

    private fun maybePromoteAlternateCandidate(
        track: Track,
        isVideoMode: Boolean,
        audioQuality: String?,
        expectedGeneration: Long,
        eligible: Boolean
    ) {
        if (!eligible || !canReuseProvidedPlayback(track)) return
        promoteAlternateCandidate(track, isVideoMode, audioQuality, expectedGeneration)
    }

    private fun sourceMatchQuarantineMs(lowerReason: String, recoveryQuarantineMs: Long): Long = when {
        lowerReason.contains("403") ||
            lowerReason.contains("410") ||
            lowerReason.contains("expired") ||
            lowerReason.contains("scadut") ||
            lowerReason.contains("signature") -> 0L
        lowerReason.contains("decoder") || lowerReason.contains("codec") -> recoveryQuarantineMs
        else -> minOf(recoveryQuarantineMs, 20_000L)
    }

    private fun recordPersistentSourceFailureForGeneration(
        track: Track,
        isVideoMode: Boolean,
        isOfflineExport: Boolean,
        audioQuality: String?,
        quarantineMs: Long,
        expectedGeneration: Long
    ) {
        if (!canReuseProvidedPlayback(track)) return
        val (preferredLanguage, languageRevision) = preferredAudioLanguageSnapshot()
        sourceMatchScope.launch {
            if (expectedGeneration != resolverGeneration.get() ||
                languageRevision != audioLanguageRevision.get()
            ) return@launch
            runCatchingPreservingCancellation {
                sourceMatchStore.recordFailure(
                    track = track,
                    videoMode = isVideoMode,
                    audioQuality = audioQuality?.let(::normalizeAudioQuality) ?: selectedAudioQuality,
                    quarantineMs = quarantineMs,
                    preferMp4Audio = isOfflineExport,
                    preferredAudioLanguage = preferredLanguage
                )
            }.onFailure { error ->
                Timber.w(error, "persistent source match failure update failed")
            }
        }
    }

    private fun promoteAlternateCandidate(
        track: Track,
        isVideoMode: Boolean,
        audioQuality: String?,
        expectedGeneration: Long
    ) {
        val manifest = track.playbackManifest ?: return
        val burned = manifest.streams.count { isPlaybackUrlBlocked(it.url) }
        if (burned >= MAX_PROMOTED_PLAYBACK_CANDIDATES) return
        val promoted = promoteAlternatePlaybackCandidate(
            manifest = manifest,
            isVideoMode = isVideoMode,
            isBlocked = ::isPlaybackUrlBlocked
        ) ?: return
        val promotedTrack = track.applyManifest(promoted, track.videoUrl, track.source)
        if (isVideoMode && !promotedTrack.hasVideoPlaybackPayload()) return
        store(
            requestedTrack = track,
            resolvedTrack = promotedTrack,
            isVideoMode = isVideoMode,
            audioQuality = audioQuality?.let(::normalizeAudioQuality) ?: selectedAudioQuality,
            expectedGeneration = expectedGeneration
        )
        Timber.i(
            "playback candidate promoted mode=%s burned=%d",
            if (isVideoMode) "video" else "audio",
            burned
        )
    }

    private fun streamingCapabilityAllows(clientName: String): Boolean =
        playbackPolicyStore.current()
            .isClientCapabilityEnabled(clientName, PlaybackClientCapability.STREAMING)

    private fun rememberClientIdentity(
        manifest: ResolvedPlaybackManifest
    ) {
        val provenance = manifest.provenance ?: return
        if (provenance.clientHeaderName.isBlank() || provenance.userAgent.isBlank()) return
        val urls = buildList {
            add(manifest.selectedAudioUrl)
            add(manifest.selectedVideoUrl)
            manifest.streams
                .filter { it.deliveryMethod != PlaybackDeliveryMethod.SABR }
                .forEach { add(it.url) }
        }.filter { it.isNotBlank() }
        if (urls.isEmpty()) return
        YoutubeStreamClientIdentityRegistry.register(
            urls,
            YoutubeStreamClientIdentity(
                clientName = provenance.clientName,
                clientHeaderName = provenance.clientHeaderName,
                clientVersion = provenance.clientVersion,
                userAgent = provenance.userAgent,
                requiresPoToken = provenance.requiresPoToken,
                videoId = manifest.sourceVideoId,
                origin = provenance.origin,
                referer = provenance.referer,
                expiresAtMs = provenance.expiresAtMs
            )
        )
    }

    private fun rememberStrategyOrigin(
        track: Track,
        mode: String,
        strategy: String,
        resolutionId: String,
        expectedGeneration: Long
    ) {
        synchronized(streamCacheMutationLock) {
            if (resolverGeneration.get() != expectedGeneration) return
            if (strategyOriginByUrl.size >= MAX_STRATEGY_ORIGINS) strategyOriginByUrl.clear()
            val origin = PlaybackStrategyOrigin(mode, strategy, resolutionId)
            listOf(track.streamUrl, track.videoStreamUrl)
                .filter { it.isNotBlank() }
                .forEach { strategyOriginByUrl[strategyOriginKey(mode, it)] = origin }
        }
    }

    private fun strategyOriginFor(track: Track, isVideoMode: Boolean): PlaybackStrategyOrigin? {
        val expectedMode = if (isVideoMode) VIDEO_HEALTH_MODE else AUDIO_HEALTH_MODE
        return listOf(track.videoStreamUrl, track.streamUrl)
            .asSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { strategyOriginByUrl[strategyOriginKey(expectedMode, it)] }
            .firstOrNull()
    }

    private fun strategyOriginKey(mode: String, url: String): String = "$mode\u0000$url"

    fun activeStrategyFor(track: Track, isVideoMode: Boolean): String {
        track.playbackManifest?.alternativeSource?.let {
            return "ALTERNATIVE_${it.providerId.uppercase()}_${it.bitrateKbps}"
        }
        return strategyOriginFor(track, isVideoMode)?.strategy.orEmpty()
    }

    internal fun activeResolutionFor(track: Track, isVideoMode: Boolean): String =
        strategyOriginFor(track, isVideoMode)?.resolutionId.orEmpty()

    internal fun recentResolutions(): List<PlaybackResolution> {
        val events = resilienceEngine.recentEvents()
        return resolutionLog.recent().map { it.copy(clients = clientAttempts(events, it.id)) }
    }

    fun playbackDiagnostics(): String {
        val health = clientHealth.mapValues { (_, value) ->
            JSONObject()
                .put("successes", value.successes)
                .put("failures", value.failures)
                .put("consecutiveFailures", value.consecutiveFailures)
                .put("averageLatencyMs", value.averageLatencyMs.takeUnless { it == Long.MAX_VALUE } ?: -1L)
                .put("blockedUntilMs", value.blockedUntilMs)
                .put("score", value.score)
        }
        val diagnostics = JSONObject(resilienceEngine.diagnostics(health))
        val strategyHealthJson = JSONObject()
        strategyHealth.snapshot().forEach { (key, value) -> strategyHealthJson.put(key, value) }
        diagnostics.put("strategyHealth", strategyHealthJson)
        diagnostics.put("resolutions", JSONArray(resolutionLog.recent().map { it.toJson() }))
        diagnostics.put("highQualityAudioMode", highQualityPlayback.mode.name)
        val highQualityProviders = JSONArray()
        highQualityPlayback.providerHealth().forEach { health ->
            highQualityProviders.put(
                JSONObject()
                    .put("provider", health.providerId)
                    .put("backend", health.backend)
                    .put("state", health.state)
                    .put("cooldownRemainingMs", health.cooldownRemainingMs)
                    .put("consecutiveFailures", health.consecutiveFailures)
                    .put("lastSuccessAtMs", health.lastSuccessAtMs)
                    .put("lastFailureAtMs", health.lastFailureAtMs)
                    .put("lastFailure", health.lastFailure)
                    .put("lastLatencyMs", health.lastLatencyMs)
            )
        }
        diagnostics.put("highQualityProviders", highQualityProviders)
        return diagnostics.toString(2)
    }

    private fun isLocalPlaybackTrack(track: Track): Boolean =
        track.source.equals("Offline", ignoreCase = true) ||
            track.isPersonalCollectionTrack() ||
            isLocalPlaybackUri(track.streamUrl)

    internal suspend fun withLocalLibraryStream(track: Track): Track {
        if (isLocalPlaybackUri(track.streamUrl)) return track
        val identityKey = localMediaIdentityKey(track) ?: return track
        val media = withContext(Dispatchers.IO) {
            runCatchingPreservingCancellation { localMediaDao.byIdentityKey(identityKey) }.getOrNull()
        }
        return track.withLocalMediaStream(media)
    }

    private fun hasValidatedInternet(): Boolean {
        val manager = connectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun hasInternetCapableNetwork(): Boolean {
        val manager = connectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isNetworkFailureReason(reason: String): Boolean {
        val value = reason.lowercase()
        return value.contains("network") ||
            value.contains("socket") ||
            value.contains("dns") ||
            value.contains("connection") ||
            value.contains("host") ||
            value.contains("rete")
    }

    private fun clearTransientClientPenalties() {
        val now = System.currentTimeMillis()
        clientHealth.replaceAll { name, health ->
            if (health.consecutiveFailures == 0 && health.blockedUntilMs == 0L) {
                health
            } else {
                health.copy(
                    consecutiveFailures = 0,
                    blockedUntilMs = 0L,
                    updatedAtMs = now
                ).also { persistClientHealth(name, it) }
            }
        }
    }

    private fun isPlaybackUrlBlocked(url: String): Boolean {
        if (url.isBlank()) return true
        val until = failedPlaybackUrls[url] ?: return false
        if (until > System.currentTimeMillis()) return true
        failedPlaybackUrls.remove(url, until)
        return false
    }

    private fun quarantinePlaybackUrl(url: String, untilMs: Long, nowMs: Long) {
        synchronized(failedPlaybackUrlsMutationLock) {
            expiringCacheKeysToRemove(
                entries = failedPlaybackUrls,
                nowMs = nowMs,
                maxEntries = MAX_FAILED_PLAYBACK_URLS,
                incomingKey = url
            ).forEach(failedPlaybackUrls::remove)
            failedPlaybackUrls[url] = untilMs
        }
    }

    private suspend fun resolveCatalogTrackIfUnmatched(track: Track): Track {
        if (!needsCatalogYoutubeIdentity(track)) {
            return track
        }
        val cacheMatch = com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatchCache.get(context).get(track.id)
        if (cacheMatch != null && cacheMatch.videoId.isNotBlank()) {
            return track.copy(
                videoUrl = cacheMatch.videoUrl.ifBlank { "https://www.youtube.com/watch?v=${cacheMatch.videoId}" },
                counterpartVideoId = cacheMatch.videoId,
                audioVideoId = cacheMatch.audioVideoId.ifBlank { cacheMatch.videoId },
                videoType = cacheMatch.videoType.ifBlank { track.videoType },
                source = if (track.id.startsWith("spotify:")) "spotify_youtube" else "catalog_youtube",
                youtubeViewCount = maxOf(track.youtubeViewCount, cacheMatch.youtubeViewCount)
            )
        }
        val match = findCatalogYoutubeMatch(track)
        if (match != null) {
            val matchedYt = match.candidate
            if (match.confidence >= com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatcher.DEFAULT_CONFIDENCE_THRESHOLD) {
                com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatchCache.get(context).put(track.id, matchedYt)
            }
            val videoId = matchedYt.audioVideoId.ifBlank { matchedYt.id }
            return track.copy(
                videoUrl = matchedYt.videoUrl.ifBlank { "https://www.youtube.com/watch?v=$videoId" },
                counterpartVideoId = matchedYt.counterpartVideoId.ifBlank { videoId },
                audioVideoId = videoId,
                videoType = matchedYt.videoType.ifBlank { track.videoType },
                source = if (track.id.startsWith("spotify:")) "spotify_youtube" else "catalog_youtube",
                youtubeViewCount = maxOf(track.youtubeViewCount, matchedYt.youtubeViewCount)
            )
        }
        if (AudioVersionChoices.chosenVideoId(track) != null) return track
        throw PlaybackBlockedException("Stream non disponibile")
    }

    private suspend fun findCatalogYoutubeMatch(track: Track) = withContext(Dispatchers.IO) {
        val collected = LinkedHashMap<String, Track>()
        val repository = YoutubeMusicRepository(context)
        val languageCode = userPreferences.languageCode()
        withTimeoutOrNull(CATALOG_MATCH_SEARCH_BUDGET_MS) {
            for (query in playbackAlternativeSearchQueries(track)) {
                runCatchingPreservingCancellation {
                    repository.searchForPlayback(query, 8, languageCode) { results ->
                        results.filter { it.id.isNotBlank() && !sameVideoIdentity(track, it) }
                            .takeIf { com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatcher.findPlayableMatch(track, it) != null }
                            .orEmpty()
                    }
                }
                    .getOrDefault(emptyList())
                    .forEach { collected.putIfAbsent(it.id, it.copy(streamUrl = "", videoStreamUrl = "")) }
                if (com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatcher.findBestMatch(track, collected.values.toList()) != null) break
            }
        }
        com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatcher.findPlayableMatch(track, collected.values.toList())
    }

    private suspend fun resolveCatalogIdentityWithinBudget(track: Track): Track =
        if (needsCatalogYoutubeIdentity(track)) {
            withinPlaybackResolveBudget(CATALOG_IDENTITY_BUDGET_MS) { resolveCatalogTrackIfUnmatched(track) }
        } else track

    suspend fun resolve(requestedTrack: Track, isVideoMode: Boolean = false, allowLocalAudio: Boolean = true): Track =
        withOriginalVersionFallback(requestedTrack, RESCUE_NORMAL_BUDGET_MS) {
            resolveRequested(requestedTrack, isVideoMode, allowLocalAudio)
        }

    private suspend fun withOriginalVersionFallback(track: Track, budgetMs: Long, resolve: suspend () -> Track): Track {
        val chosen = AudioVersionChoices.chosenVideoId(track) ?: return AudioVersionChoices.resolvingOfficial(track, resolve)
        return try {
            withinPlaybackResolveBudget(budgetMs, resolve)
        } catch (error: Throwable) {
            val versionFailed = error !is CancellationException && error !is DownloadQualityUnavailableException &&
                !isTransientNetworkFailure(error) && hasInternetCapableNetwork()
            if (!versionFailed) throw error
            Timber.w(error, "Chosen audio version unavailable; using the original one")
            AudioVersionChoices.withoutChosen(chosen, resolve)
        }
    }

    private suspend fun resolveRequested(requestedTrack: Track, isVideoMode: Boolean, allowLocalAudio: Boolean): Track {
        val track = requestedTrack.withoutPreferredLocalStream()
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            if (isLocalPlaybackTrack(track) && !track.isPersonalCollectionTrack()) {
                val localTrack = withLocalLibraryStream(track)
                if (isLocalPlaybackUri(localTrack.streamUrl)) return localTrack.copy(videoStreamUrl = "")
            }
            if (allowLocalAudio && !isVideoMode) {
                preferredLocalAudio.playableMatch(track, isVideoMode = false)?.let { return it }
            }
            throw PlaybackBlockedException("Local Mode: track is not available on this device")
        }
        if (track.isPersonalCollectionTrack()) return personalCollections.resolveForPlayback(track)
        if (allowLocalAudio) preferredLocalAudio.playableMatch(track, isVideoMode)?.let { return it }
        if (!hasInternetCapableNetwork()) {
            cached(track, isVideoMode)?.let { return preserveEditorialArtwork(track, it) }
        }
        val resolved = resolveWithLanguageRevisionRetry(
            originalTrack = track,
            acceptAcrossLanguageChange = { it.playbackManifest?.alternativeSource != null }
        ) { requestTrack, _ ->
            val alternativeQuery = highQualityPlayback
                .queryFor(requestTrack, isVideoMode, selectedAudioQuality)
                ?.takeIf { hasInternetCapableNetwork() }
            if (alternativeQuery == null) {
                val identityTrack = resolveCatalogIdentityWithinBudget(requestTrack)
                PlaybackStartTimeline.shared.mark("resolver.identity")
                resolveNormalWithRescue(identityTrack, isVideoMode)
            } else {
                highQualityPlayback.resolve(requestTrack, alternativeQuery, ::basePlaybackProvenance) {
                    resolveForPlayback(resolveCatalogIdentityWithinBudget(requestTrack), isVideoMode)
                }
            }
        }
        return preserveEditorialArtwork(track, resolved)
    }

    private suspend fun resolveNormalWithRescue(track: Track, isVideoMode: Boolean): Track {
        if (!highQualityPlayback.canRescueUnavailableNormal(track, isVideoMode, selectedAudioQuality)) {
            return resolveForPlayback(track, isVideoMode)
        }
        return try {
            withinPlaybackResolveBudget(RESCUE_NORMAL_BUDGET_MS) { resolveForPlayback(track, isVideoMode) }
        } catch (error: Throwable) {
            if (error is CancellationException && error !is TimeoutCancellationException) throw error
            rescueUnavailableNormal(track, isVideoMode, error) ?: throw error
        }
    }

    private suspend fun rescueUnavailableNormal(track: Track, isVideoMode: Boolean, failure: Throwable): Track? {
        if (!hasInternetCapableNetwork()) return null
        val rescued = runCatchingPreservingCancellation {
            highQualityPlayback.rescueUnavailableNormal(track, isVideoMode, selectedAudioQuality, ::basePlaybackProvenance)
        }.onFailure { error ->
            Timber.d(error, "Alternative rescue source unavailable")
        }.getOrNull() ?: return null
        Timber.w(failure, "YouTube playback unavailable; using %s", rescued.source)
        return rescued
    }

    private suspend fun resolveForPlayback(track: Track, isVideoMode: Boolean): Track = resolveInternal(
        track = track,
        isVideoMode = isVideoMode,
        timeoutMs = playbackResolveTimeoutMs,
        preferMp4Audio = false,
        requestKind = "playback",
        audioQuality = selectedAudioQuality,
        reuseProvidedStream = true
    )

    fun downloadQualitySources(): List<DownloadQualitySource> = buildList {
        if (supportsLosslessDownloads()) add(DownloadQualitySource.Lossless)
        if (highQualityPlayback.mode.enabled) add(DownloadQualitySource.HighBitrate)
        add(DownloadQualitySource.Standard)
    }

    private fun supportsLosslessDownloads(): Boolean =
        highQualityPlayback.mode.lossless && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1

    private suspend fun resolveAlternativeDownloadSource(track: Track, qualitySource: DownloadQualitySource?): Track? =
        when (qualitySource) {
            DownloadQualitySource.Lossless -> (
                if (supportsLosslessDownloads()) {
                    highQualityDownloads.resolveLosslessDownload(track, LevyraAudioQuality.HIGH, ::basePlaybackProvenance)
                } else null
            ) ?: throw DownloadQualityUnavailableException()
            DownloadQualitySource.HighBitrate -> highQualityPlayback
                .resolveLossyDownload(track, LevyraAudioQuality.HIGH, ::basePlaybackProvenance)
                ?: throw DownloadQualityUnavailableException()
            DownloadQualitySource.Standard, null -> null
        }

    private suspend fun resolveAutomaticDownloadSource(track: Track, quality: String): Track? {
        if (supportsLosslessDownloads()) {
            highQualityDownloads.resolveLosslessDownload(track, quality, ::basePlaybackProvenance)?.let { return it }
        }
        if (quality == LevyraAudioQuality.LOW || !highQualityPlayback.mode.enabled) return null
        return runCatchingPreservingCancellation {
            highQualityPlayback.resolveLossyDownload(track, LevyraAudioQuality.HIGH, ::basePlaybackProvenance)
        }.onFailure { error ->
            Timber.d(error, "Offline high bitrate source unavailable")
        }.getOrNull()
    }

    suspend fun resolveForOffline(
        track: Track,
        audioQualityOverride: String? = null,
        qualitySource: DownloadQualitySource? = null
    ): Track = withOriginalVersionFallback(track, CHOSEN_VERSION_DOWNLOAD_BUDGET_MS) {
        val requested = if (AudioVersionChoices.allowsStream(track)) track else track.copy(streamUrl = "", videoStreamUrl = "")
        resolveRequestedForOffline(requested, audioQualityOverride, qualitySource)
    }

    private suspend fun resolveRequestedForOffline(
        track: Track,
        audioQualityOverride: String?,
        qualitySource: DownloadQualitySource?
    ): Track {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            throw PlaybackBlockedException("Local Mode: remote downloads are disabled")
        }
        if (track.isPersonalCollectionTrack()) return personalCollections.resolveForDownload(track)
        val targetTrack = resolveCatalogIdentityWithinBudget(track)
        val quality = normalizeAudioQuality(audioQualityOverride ?: selectedAudioQuality)
        val resolved = resolveWithLanguageRevisionRetry(targetTrack,
            acceptAcrossLanguageChange = { it.playbackManifest?.alternativeSource != null }
        ) { requestTrack, preferredLanguage ->
            resolveAlternativeDownloadSource(requestTrack, qualitySource)?.let { return@resolveWithLanguageRevisionRetry it }
            if (qualitySource == null) {
                resolveAutomaticDownloadSource(requestTrack, quality)?.let { return@resolveWithLanguageRevisionRetry it }
            }
            val reel = if (preferredLanguage.isBlank()) {
                runCatchingPreservingCancellation {
                    tracedAttempt(ANDROID_REEL_LABEL, "offline") {
                        resolveVideoWithAndroidReel(requestTrack.copy(streamUrl = "", videoStreamUrl = ""))
                    }
                }.onFailure { error ->
                    Timber.d(error, "Offline Android Reel primary unavailable")
                }.getOrNull()
            } else {
                null
            }
            val reelManifest = reel?.playbackManifest
            if (reel != null && reelManifest != null && supportsOfflineExport(reelManifest)) {
                reel
            } else {
                resolveInternal(
                    track = requestTrack,
                    isVideoMode = false,
                    timeoutMs = offlineResolveTimeoutMs,
                    preferMp4Audio = true,
                    requestKind = "offline",
                    audioQuality = quality,
                    reuseProvidedStream = audioQualityOverride == null && qualitySource == null
                )
            }
        }
        return preserveEditorialArtwork(track, resolved)
    }

    private suspend fun resolveWithLanguageRevisionRetry(
        originalTrack: Track,
        acceptAcrossLanguageChange: (Track) -> Boolean = { false },
        attempt: suspend (Track, String) -> Track
    ): Track {
        var requestTrack = originalTrack
        while (true) {
            val (preferredLanguage, languageRevision) = preferredAudioLanguageSnapshot()
            val resolved = try {
                attempt(requestTrack, preferredLanguage)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                if (languageRevision == audioLanguageRevision.get()) throw error
                requestTrack = originalTrack.copy(streamUrl = "", videoStreamUrl = "", playbackManifest = null)
                continue
            }
            if (languageRevision == audioLanguageRevision.get() || acceptAcrossLanguageChange(resolved)) {
                return resolved
            }
            requestTrack = originalTrack.copy(streamUrl = "", videoStreamUrl = "", playbackManifest = null)
        }
    }

    private suspend fun resolveInternal(
        track: Track,
        isVideoMode: Boolean,
        timeoutMs: Long,
        preferMp4Audio: Boolean,
        requestKind: String,
        audioQuality: String,
        reuseProvidedStream: Boolean
    ): Track = coroutineScope {
        if (requestKind == "playback") {
            refreshPlaybackPolicyInBackground(force = false, reason = "resolve")
        }
        val expectedGeneration = resolverGeneration.get()
        if (isLocalPlaybackTrack(track)) {
            val localTrack = withLocalLibraryStream(track)
            if (!isLocalPlaybackUri(localTrack.streamUrl)) {
                throw PlaybackBlockedException("File offline non disponibile per ${track.title}")
            }
            return@coroutineScope localTrack.copy(videoStreamUrl = "")
        }
        track.streamUrl.takeIf {
            reuseProvidedStream &&
            canReuseProvidedPlayback(track) &&
            it.isNotBlank() &&
                !isPlaybackUrlBlocked(it) &&
                (track.videoStreamUrl.isBlank() || !isPlaybackUrlBlocked(track.videoStreamUrl)) &&
                streamStillFresh(it) &&
                (if (isVideoMode) track.hasReusableVideoPlaybackPayload() else isPlayableAudioUrl(it)) &&
                (!preferMp4Audio || canReuseForOfflineExport(track, it))
        }?.let { return@coroutineScope track }
        if (!preferMp4Audio) {
            val cacheLookupTrack = if (reuseProvidedStream) track else track.copy(streamUrl = "", videoStreamUrl = "")
            cached(cacheLookupTrack, isVideoMode, audioQuality)?.let {
                PlaybackStartTimeline.shared.mark("resolver.cache.hit")
                return@coroutineScope it
            }
            PlaybackStartTimeline.shared.mark("resolver.cache.miss")
        }

        if (!hasInternetCapableNetwork()) {
            clearTransientClientPenalties()
            val offlineTrack = track.copy(streamUrl = "", videoStreamUrl = "")
            val restored = withContext(Dispatchers.IO) {
                restorePersistentSource(
                    track = offlineTrack,
                    isVideoMode = isVideoMode,
                    preferMp4Audio = preferMp4Audio,
                    audioQuality = audioQuality,
                    errors = mutableListOf(),
                    allowNetworkRefresh = false,
                    expectedGeneration = expectedGeneration
                )?.also {
                    store(offlineTrack, it, isVideoMode, audioQuality, preferMp4Audio, expectedGeneration)
                }
            }
            restored?.let { return@coroutineScope it }
            throw PlaybackBlockedException("Connessione Internet non disponibile", transientNetwork = true)
        }

        val key = "${cacheKey(track, isVideoMode, audioQuality)}_${requestKind}_$expectedGeneration"
        Timber.d("resolver start kind=%s mode=%s id=%s quality=%s", requestKind, if (isVideoMode) "video" else "audio", track.id, audioQuality)
        return@coroutineScope singleFlight.run(key) {
            try {
                withTimeout(timeoutMs) {
                    resolveUncached(
                        track.copy(streamUrl = "", videoStreamUrl = ""),
                        isVideoMode,
                        preferMp4Audio,
                        audioQuality,
                        expectedGeneration
                    )
                }
            } catch (error: TimeoutCancellationException) {
                val label = if (requestKind == "offline") "Download" else "YouTube"
                throw PlaybackBlockedException("$label lento: sto aspettando lo stream più del previsto, riprova tra qualche secondo")
            }
        }
    }

    suspend fun prefetch(requestedTrack: Track, isVideoMode: Boolean = false): Track? {
        RuntimeHooks.cache(RuntimeSignal.CACHE_PREFETCH)
        val track = preferredLocalAudio.streamedIdentity(requestedTrack.withoutPreferredLocalStream())
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return localModeLibraryStream(track)
        if (track.isPersonalCollectionTrack()) {
            return runCatchingPreservingCancellation { personalCollections.resolveForPlayback(track) }.getOrNull()
        }
        preferredLocalAudio.playableMatch(track, isVideoMode)?.let { return it }
        if (isLocalPlaybackTrack(track)) return withLocalLibraryStream(track).takeIf { isLocalPlaybackUri(it.streamUrl) }
        if (track.streamUrl.isNotBlank()) return prefetchProvidedStream(track, isVideoMode)
        cached(track, isVideoMode)?.let { return it }
        if (!hasInternetCapableNetwork()) return null
        return runCatchingPreservingCancellation { resolveInBackground(track, isVideoMode) }.getOrNull()
    }

    private suspend fun localModeLibraryStream(track: Track): Track? {
        if (!isLocalPlaybackTrack(track) || track.isPersonalCollectionTrack()) return null
        return withLocalLibraryStream(track).takeIf { isLocalPlaybackUri(it.streamUrl) }
    }

    private suspend fun prefetchProvidedStream(track: Track, isVideoMode: Boolean): Track? {
        if (!isVideoMode && !isPlayableAudioUrl(track.streamUrl)) return null
        if (isVideoMode && !track.hasReusableVideoPlaybackPayload()) return null
        if (track.playbackManifest?.alternativeSource != null) {
            val expiresAt = track.playbackManifest.expiresAtMs
            if (expiresAt > 0L && System.currentTimeMillis() + 90_000L >= expiresAt) return null
            return track
        }
        if (!canReuseProvidedPlayback(track)) {
            if (!hasInternetCapableNetwork()) return null
            val unresolved = track.copy(streamUrl = "", videoStreamUrl = "", playbackManifest = null)
            return runCatchingPreservingCancellation { resolveInBackground(unresolved, isVideoMode) }.getOrNull()
        }
        if (streamStillFresh(track.streamUrl)) {
            store(track, track, isVideoMode, expectedGeneration = resolverGeneration.get())
            return track
        }
        return null
    }

    private suspend fun resolveInBackground(track: Track, isVideoMode: Boolean): Track =
        withContext(HighQualityBackgroundLookup()) { resolve(track, isVideoMode) }

    private suspend fun resolveUncached(
        track: Track,
        isVideoMode: Boolean = false,
        preferMp4Audio: Boolean = false,
        audioQuality: String = selectedAudioQuality,
        expectedGeneration: Long
    ): Track = withContext(Dispatchers.IO) {
        val errors = Collections.synchronizedList(mutableListOf<String>())

        if (!preferMp4Audio && !isVideoMode) {
            val resolved = resolveAudioByCompatibilityPolicy(track, audioQuality, errors, expectedGeneration)
            if (resolved != null) return@withContext resolved

            val reason = errors.firstOrNull { it.startsWith("LevyraExtractor:") }
                ?: errors.firstOrNull {
                    it.contains("age", true) ||
                        it.contains("anonymous", true) ||
                        it.contains("login", true) ||
                        it.contains("accedi", true)
                }
                ?: errors.firstOrNull()
                ?: "Stream non disponibile"
            Timber.w(
                "audio resolve failed offlineExport=false policyRevision=%d errors=%s",
                playbackPolicyStore.current().revision,
                errors.joinToString(" | ").take(900)
            )
            throw PlaybackBlockedException(reason)
        }

        if (preferMp4Audio) {
            restorePersistentSource(
                track,
                isVideoMode,
                preferMp4Audio,
                audioQuality,
                errors,
                expectedGeneration = expectedGeneration
            )?.let { restored ->
                store(track, restored, isVideoMode, audioQuality, preferMp4Audio, expectedGeneration)
                return@withContext restored
            }
        }

        if (isVideoMode) {
            val resolved = resolveVideoByCompatibilityPolicy(track, audioQuality, errors, expectedGeneration)
            if (resolved != null) return@withContext resolved

            val reason = errors.firstOrNull { it.contains("age", true) || it.contains("login", true) }
                ?: errors.firstOrNull()
                ?: "Video non disponibile"
            throw PlaybackBlockedException(reason)
        }

        val resolved = resolveAudioFast(track, errors, preferMp4Audio, audioQuality)
        if (resolved != null) {
            store(track, resolved, isVideoMode, audioQuality, preferMp4Audio, expectedGeneration)
            persistResolvedSource(
                track,
                resolved,
                isVideoMode,
                audioQuality,
                90,
                preferMp4Audio,
                expectedGeneration
            )
            return@withContext resolved
        }

        val alternate = resolveAudioWithSearchFallback(track, errors, preferMp4Audio, audioQuality)
        if (alternate != null) {
            store(track, alternate, isVideoMode, audioQuality, preferMp4Audio, expectedGeneration)
            persistResolvedSource(
                track,
                alternate,
                isVideoMode,
                audioQuality,
                84,
                preferMp4Audio,
                expectedGeneration
            )
            return@withContext alternate
        }

        val reason = errors.firstOrNull { it.startsWith("LevyraExtractor:") }
            ?: errors.firstOrNull { it.contains("age", true) || it.contains("anonymous", true) || it.contains("login", true) || it.contains("accedi", true) }
            ?: errors.firstOrNull()
            ?: "Stream non disponibile"
        Timber.w(
            "audio resolve failed offlineExport=%s errors=%s",
            preferMp4Audio,
            errors.joinToString(" | ").take(900)
        )
        throw PlaybackBlockedException(reason)
    }

    private suspend fun resolveAudioByCompatibilityPolicy(
        track: Track,
        audioQuality: String,
        errors: MutableList<String>,
        expectedGeneration: Long
    ): Track? {
        val hasYoutubeIdentity = PlaybackSourceIdentity.sourceVideoId(track).isNotBlank()
        val plan = planAudioStrategies(audioQuality, hasYoutubeIdentity)
        val resolutionId = resolutionLog.begin(RESOLUTION_MODE_AUDIO, plan)
        for ((attemptIndex, strategy) in plan.order.withIndex()) {
            currentCoroutineContext().ensureActive()
            RuntimeHooks.hot(RuntimeSignal.HOT_RESOLVER_ATTEMPT)
            if (attemptIndex > 0) RuntimeHooks.hot(RuntimeSignal.HOT_FALLBACK)
            val startedAt = System.currentTimeMillis()
            val errorsBefore = errors.size
            PlaybackStartTimeline.shared.mark("strategy.${strategy.name}.start")
            val resolved = resolutionLog.attempt(resolutionId, strategy.name) {
                attemptAudioStrategy(strategy, track, audioQuality, errors, expectedGeneration)
            }
            val elapsedMs = System.currentTimeMillis() - startedAt
            PlaybackStartTimeline.shared.mark("strategy.${strategy.name}.${if (resolved != null) "ok" else "fail"}")
            if (resolved != null) {
                strategyHealth.recordSuccess(AUDIO_HEALTH_MODE, strategy.name, elapsedMs)
                resolutionLog.record(
                    resolutionId,
                    strategy.name,
                    PlaybackStrategyAttempt(ATTEMPT_SUCCESS, elapsedMs, resolved.resolvedClient())
                )
                RuntimeHooks.resolver(
                    mode = RuntimeSignal.MODE_AUDIO,
                    strategy = strategy.ordinal,
                    client = -1,
                    attempt = attemptIndex + 1,
                    latencyMs = elapsedMs,
                    outcome = RuntimeSignal.OUTCOME_SUCCESS,
                    failure = -1,
                    manifest = resolved.playbackManifest
                )
                rememberStrategyOrigin(resolved, AUDIO_HEALTH_MODE, strategy.name, resolutionId, expectedGeneration)
                store(track, resolved, false, audioQuality, false, expectedGeneration)
                val confidence = when (strategy) {
                    PlaybackAudioStrategy.REEL_MUXED,
                    PlaybackAudioStrategy.REEL_AUDIO -> 96
                    PlaybackAudioStrategy.DIRECT -> 90
                    PlaybackAudioStrategy.SEARCH -> 84
                    PlaybackAudioStrategy.PERSISTED -> null
                }
                confidence?.let {
                    persistResolvedSource(
                        track,
                        resolved,
                        false,
                        audioQuality,
                        it,
                        false,
                        expectedGeneration
                    )
                }
                return resolved
            }
            val failureReason = lastErrorSince(errors, errorsBefore)
            val failureKind = playbackStrategyFailureKind(strategy.name, failureReason)
            resolutionLog.record(
                resolutionId,
                strategy.name,
                PlaybackStrategyAttempt(failureKind?.name ?: NO_SAVED_SOURCE, elapsedMs)
            )
            if (failureKind == null) continue
            strategyHealth.recordFailure(
                AUDIO_HEALTH_MODE,
                strategy.name,
                elapsedMs,
                strategyHealthFailureKind(AUDIO_HEALTH_MODE, strategy.name, failureKind)
            )
            RuntimeHooks.resolver(
                mode = RuntimeSignal.MODE_AUDIO,
                strategy = strategy.ordinal,
                client = -1,
                attempt = attemptIndex + 1,
                latencyMs = elapsedMs,
                outcome = if (failureKind == PlaybackFailureKind.Timeout) RuntimeSignal.OUTCOME_TIMEOUT else RuntimeSignal.OUTCOME_FAILURE,
                failure = failureKind.ordinal
            )
        }
        return null
    }

    private suspend fun resolveAudioCandidateByPolicy(
        candidate: Track,
        candidateNumber: Int,
        audioQuality: String,
        errors: MutableList<String>,
        expectedGeneration: Long
    ): Track? {
        if (PlaybackSourceIdentity.sourceVideoId(candidate).isBlank()) return null
        val strategies = planAudioStrategies(audioQuality, hasYoutubeIdentity = true).order
            .filterNot { it == PlaybackAudioStrategy.SEARCH }
        return resolutionLog.resolveSearchResult(candidateNumber, strategies, errors, { it.resolvedClient() }) { strategy ->
            attemptAudioStrategy(strategy, candidate, audioQuality, errors, expectedGeneration)
        }
    }

    private suspend fun attemptAudioStrategy(
        strategy: PlaybackAudioStrategy,
        track: Track,
        audioQuality: String,
        errors: MutableList<String>,
        expectedGeneration: Long
    ): Track? = when (strategy) {
        PlaybackAudioStrategy.REEL_MUXED -> runCatchingPreservingCancellation {
            tracedAttempt(ANDROID_REEL_LABEL, "audio") { resolveVideoWithAndroidReel(track) }
        }.onFailure { error ->
            errors += "Android Reel muxed: ${error.playbackDiagnostic()}"
        }.getOrNull()

        PlaybackAudioStrategy.REEL_AUDIO -> runCatchingPreservingCancellation {
            tracedAttempt(ANDROID_REEL_LABEL, "audio") { resolveAudioWithAndroidReel(track, audioQuality) }
        }.onFailure { error ->
            errors += "Android Reel audio: ${error.playbackDiagnostic()}"
        }.getOrNull()

        PlaybackAudioStrategy.PERSISTED -> restorePersistentSource(
            track = track,
            isVideoMode = false,
            preferMp4Audio = false,
            audioQuality = audioQuality,
            errors = errors,
            expectedGeneration = expectedGeneration
        )

        PlaybackAudioStrategy.DIRECT -> resolveAudioFast(
            track = track,
            errors = errors,
            preferMp4Audio = false,
            audioQuality = audioQuality
        )

        PlaybackAudioStrategy.SEARCH -> {
            var candidateNumber = 0
            resolveAudioWithSearchFallback(
                track = track,
                errors = errors,
                preferMp4Audio = false,
                audioQuality = audioQuality
            ) { candidate, candidateErrors ->
                candidateNumber++
                resolveAudioCandidateByPolicy(candidate, candidateNumber, audioQuality, candidateErrors, expectedGeneration)
            }
        }
    }

    private fun planAudioStrategies(
        audioQuality: String,
        hasYoutubeIdentity: Boolean
    ): PlaybackStrategyPlan<PlaybackAudioStrategy> {
        val now = System.currentTimeMillis()
        val configured = playbackPolicyStore.current().audioStrategies
        val byQuality = orderAudioStrategiesForQuality(configured, normalizeAudioQuality(audioQuality))
        val byHealth = strategyHealth.order(AUDIO_HEALTH_MODE, byQuality, now, retryStaleDemotions = true)
        val byLanguage = if (selectedPreferredAudioLanguage.isBlank()) {
            byHealth
        } else {
            byHealth.sortedBy { it == PlaybackAudioStrategy.REEL_MUXED }
        }
        val (applicable, skipped) = byLanguage.partition { hasYoutubeIdentity || !it.requiresYoutubeIdentity() }
        val reasons = demotedStrategies(configured, byQuality).associateWith { "audio_quality" } +
            strategyHealth.demotions(AUDIO_HEALTH_MODE, byQuality, byHealth, now) +
            demotedStrategies(byHealth, byLanguage).associateWith { "audio_language" }
        val demoted = demotedStrategies(configured, byLanguage)
        return PlaybackStrategyPlan(
            configured = configured,
            order = applicable,
            demotions = reasons.filterKeys { it in demoted } + skipped.associateWith { "no_video_id" }
        )
    }

    private fun Track.resolvedClient(): String =
        playbackManifest?.let { it.provenance?.clientName.orEmpty().ifBlank { it.provider } }.orEmpty()

    private suspend fun tracedAttempt(profile: String, mode: String, resolve: suspend () -> Track): Track =
        resilienceEngine.traced(profile, mode, Track::source, includeMessage = false, resolve)

    private suspend fun resolveVideoByCompatibilityPolicy(
        track: Track,
        audioQuality: String,
        errors: MutableList<String>,
        expectedGeneration: Long
    ): Track? {
        val now = System.currentTimeMillis()
        val configured = playbackPolicyStore.current().videoStrategies
        val order = strategyHealth.order(VIDEO_HEALTH_MODE, configured, now)
        val demotions = strategyHealth.demotions(VIDEO_HEALTH_MODE, configured, order, now)
        val resolutionId = resolutionLog.begin(RESOLUTION_MODE_VIDEO, PlaybackStrategyPlan(configured, order, demotions))
        suspend fun accept(attempt: VideoStrategyAttempt, remember: Boolean = true): Track {
            val (attemptIndex, strategy, resolved, elapsedMs) = attempt
            strategyHealth.recordSuccess(VIDEO_HEALTH_MODE, strategy.name, elapsedMs)
            resolutionLog.record(
                resolutionId,
                strategy.name,
                PlaybackStrategyAttempt(ATTEMPT_SUCCESS, elapsedMs, resolved.resolvedClient())
            )
            RuntimeHooks.resolver(
                mode = RuntimeSignal.MODE_VIDEO,
                strategy = strategy.ordinal,
                client = -1,
                attempt = attemptIndex + 1,
                latencyMs = elapsedMs,
                outcome = RuntimeSignal.OUTCOME_SUCCESS,
                failure = -1,
                manifest = resolved.playbackManifest
            )
            rememberStrategyOrigin(resolved, VIDEO_HEALTH_MODE, strategy.name, resolutionId, expectedGeneration)
            if (!remember) return resolved
            store(track, resolved, true, audioQuality, expectedGeneration = expectedGeneration)
            persistVideoSource(track, resolved, strategy, audioQuality, expectedGeneration)
            return resolved
        }
        suspend fun attempt(strategy: PlaybackVideoStrategy, attemptErrors: MutableList<String>): Track? =
            withContext(PlaybackAttribution(resolutionId, strategy.name)) {
                attemptVideoStrategy(strategy, track, audioQuality, attemptErrors, expectedGeneration)
            }
        var muxedOnlyFallback: VideoStrategyAttempt? = null
        var upgradeTimedOut = false
        for ((attemptIndex, strategy) in order.withIndex()) {
            currentCoroutineContext().ensureActive()
            RuntimeHooks.hot(RuntimeSignal.HOT_RESOLVER_ATTEMPT)
            if (attemptIndex > 0) RuntimeHooks.hot(RuntimeSignal.HOT_FALLBACK)
            val startedAt = System.currentTimeMillis()
            val errorsBefore = errors.size
            val attempted = resolutionLog.attempt(resolutionId, strategy.name) {
                if (muxedOnlyFallback == null) {
                    Result.success(attempt(strategy, errors))
                } else {
                    attemptWithinUpgradeBudget(errors) { attempt(strategy, it) }
                }
            }
            val elapsedMs = System.currentTimeMillis() - startedAt
            if (attempted == null) {
                upgradeTimedOut = true
                recordVideoFailure(resolutionId, attemptIndex, strategy, elapsedMs, PlaybackFailureKind.Timeout)
                continue
            }
            val resolved = attempted.getOrNull()
            if (resolved != null) {
                val result = VideoStrategyAttempt(attemptIndex, strategy, resolved, elapsedMs)
                if (resolved.hasReusableVideoPlaybackPayload()) return accept(result)
                resolutionLog.record(
                    resolutionId,
                    strategy.name,
                    PlaybackStrategyAttempt("muxed_only", elapsedMs, resolved.resolvedClient())
                )
                if (muxedOnlyFallback == null) muxedOnlyFallback = result
                continue
            }
            val failureReason = lastErrorSince(errors, errorsBefore)
            val failureKind = playbackStrategyFailureKind(strategy.name, failureReason)
            recordVideoFailure(resolutionId, attemptIndex, strategy, elapsedMs, failureKind)
        }
        return muxedOnlyFallback?.let { accept(it, remember = !upgradeTimedOut) }
    }

    private suspend fun persistVideoSource(
        track: Track,
        resolved: Track,
        strategy: PlaybackVideoStrategy,
        audioQuality: String,
        expectedGeneration: Long
    ) {
        val confidence = when (strategy) {
            PlaybackVideoStrategy.PERSISTED -> return
            PlaybackVideoStrategy.STANDARD -> 92
            PlaybackVideoStrategy.REEL -> 78
        }
        persistResolvedSource(
            original = track,
            resolved = resolved,
            isVideoMode = true,
            audioQuality = audioQuality,
            confidence = confidence,
            preferMp4Audio = false,
            expectedGeneration = expectedGeneration
        )
    }

    private suspend fun attemptWithinUpgradeBudget(
        errors: MutableList<String>,
        attempt: suspend (MutableList<String>) -> Track?
    ): Result<Track?>? {
        val upgradeErrors = Collections.synchronizedList(mutableListOf<String>())
        val upgrade = resolveScope.async { attempt(upgradeErrors) }
        val finished = try {
            withTimeoutOrNull(VIDEO_LADDER_UPGRADE_BUDGET_MS) { upgrade.join() } != null
        } finally {
            if (!upgrade.isCompleted) upgrade.cancel()
        }
        if (!finished) return null
        errors += synchronized(upgradeErrors) { upgradeErrors.toList() }
        return runCatchingPreservingCancellation { upgrade.await() }
    }

    private fun recordVideoFailure(
        resolutionId: String,
        attemptIndex: Int,
        strategy: PlaybackVideoStrategy,
        elapsedMs: Long,
        failureKind: PlaybackFailureKind?
    ) {
        resolutionLog.record(
            resolutionId,
            strategy.name,
            PlaybackStrategyAttempt(failureKind?.name ?: NO_SAVED_SOURCE, elapsedMs)
        )
        if (failureKind == null) return
        strategyHealth.recordFailure(VIDEO_HEALTH_MODE, strategy.name, elapsedMs, failureKind)
        RuntimeHooks.resolver(
            mode = RuntimeSignal.MODE_VIDEO,
            strategy = strategy.ordinal,
            client = -1,
            attempt = attemptIndex + 1,
            latencyMs = elapsedMs,
            outcome = if (failureKind == PlaybackFailureKind.Timeout) RuntimeSignal.OUTCOME_TIMEOUT else RuntimeSignal.OUTCOME_FAILURE,
            failure = failureKind.ordinal
        )
    }

    private suspend fun attemptVideoStrategy(
        strategy: PlaybackVideoStrategy,
        track: Track,
        audioQuality: String,
        errors: MutableList<String>,
        expectedGeneration: Long
    ): Track? = when (strategy) {
        PlaybackVideoStrategy.PERSISTED -> restorePersistentSource(
            track = track,
            isVideoMode = true,
            preferMp4Audio = false,
            audioQuality = audioQuality,
            errors = errors,
            expectedGeneration = expectedGeneration
        )

        PlaybackVideoStrategy.STANDARD -> resolveStandardVideo(track, audioQuality, errors)
        PlaybackVideoStrategy.REEL -> runCatchingPreservingCancellation {
            tracedAttempt(ANDROID_REEL_LABEL, "video") { resolveVideoWithAndroidReel(track) }
        }.onFailure { error ->
            errors += "Android Reel: ${error.playbackDiagnostic()}"
        }.getOrNull()
    }

    private data class VideoStrategyAttempt(
        val attemptIndex: Int,
        val strategy: PlaybackVideoStrategy,
        val resolved: Track,
        val elapsedMs: Long
    )

    private suspend fun resolveStandardVideo(
        track: Track,
        audioQuality: String,
        errors: MutableList<String>
    ): Track? = coroutineScope {
        val winner = CompletableDeferred<Track?>()
        val muxedOnlyFallback = AtomicReference<Track?>(null)
        fun offer(candidate: Track) {
            if (candidate.hasReusableVideoPlaybackPayload()) {
                winner.complete(candidate)
            } else {
                muxedOnlyFallback.compareAndSet(null, candidate)
            }
        }
        val extractorJob = launch {
            delay(LevyraResolverLatency.extractorHedgeDelayMs(isVideoMode = true, preferMp4Audio = false))
            if (winner.isCompleted) return@launch
            val result = runCatchingPreservingCancellation {
                tracedAttempt(LEVYRA_EXTRACTOR_PROVIDER, "video") { resolveVideoWithLevyraExtractor(track, audioQuality) }
            }
            result.onSuccess { offer(it) }
                .onFailure { error ->
                    errors += "LevyraExtractor video: ${error.playbackDiagnostic()}"
                }
        }
        val innerTubeJob = launch {
            delay(LevyraResolverLatency.innerTubeFallbackDelayMs(isVideoMode = true, preferMp4Audio = false))
            if (winner.isCompleted) return@launch
            val stream = runCatchingPreservingCancellation {
                hedgedInnerTube(track, errors, true, audioQuality)
            }.getOrNull()
            if (stream != null) offer(track.withDirectStream(stream))
        }
        launch {
            extractorJob.join()
            innerTubeJob.join()
            winner.complete(muxedOnlyFallback.get())
        }
        val result = winner.await()
        coroutineContext.cancelChildren()
        result
    }

    private suspend fun resolveAudioWithAndroidReel(
        track: Track,
        audioQuality: String
    ): Track {
        val resolutionStartedAtMs = System.currentTimeMillis()
        if (!streamingCapabilityAllows(ANDROID_REEL_CLIENT_NAME)) {
            throw YoutubePlayerRequestException(
                null,
                "Client $ANDROID_REEL_CLIENT_NAME non abilitato alla capability streaming"
            )
        }
        val sourceVideoId = PlaybackSourceIdentity.sourceVideoId(track)
            .takeIf(youtubeVideoIdRegex::matches)
            ?: throw YoutubePlayerRequestException(null, "Identità video YouTube assente o non valida")
        val locale = YoutubeRegionProfile.effectiveLocale(userPreferences.languageCode())
        val reelClientVersion = playbackPolicyStore.current().androidReelClientVersion
        val userAgent = androidReelUserAgent(locale.gl, reelClientVersion)
        val reelStreamIdentity = YoutubeStreamClientIdentity(
            clientName = ANDROID_REEL_CLIENT_NAME,
            clientHeaderName = "3",
            clientVersion = reelClientVersion,
            userAgent = userAgent,
            requiresPoToken = false,
            videoId = sourceVideoId
        )
        val securitySession = playbackSecurity.cachedSession()
        val cachedVisitorData = securitySession.visitorData
        val visitorData = runCatchingPreservingCancellation {
            fetchAndroidReelVisitorData(locale.hl, locale.gl, userAgent, reelClientVersion)
        }.getOrNull().orEmpty().ifBlank { cachedVisitorData }
        currentCoroutineContext().ensureActive()

        val cpn = generateYoutubeNonce(16)
        val tParameter = generateYoutubeNonce(12)
        val body = buildAndroidReelRequestBody(
            videoId = sourceVideoId,
            cpn = cpn,
            hl = locale.hl,
            gl = locale.gl,
            visitorData = visitorData,
            clientVersion = reelClientVersion
        ).toString()
        val endpoint = "https://youtubei.googleapis.com/youtubei/v1/reel/reel_item_watch" +
            "?prettyPrint=false&t=$tParameter&id=$sourceVideoId&\$fields=playerResponse"
        val request = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .header("X-Goog-Api-Format-Version", "2")
            .build()
        val root = executeYoutubeJson(request, "Android Reel audio")
        currentCoroutineContext().ensureActive()
        val playerResponse = root.optJSONObject("playerResponse")
            ?: throw YoutubePlayerRequestException(null, "Android Reel non ha restituito playerResponse")
        val playability = playerResponse.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty()
        if (status.isNotBlank() && status != "OK") {
            val reason = YoutubeClientFailureAttribution.playabilityReason(playability)
            throw YoutubePlayerRequestException(
                null,
                reason.ifBlank { status },
                YoutubeClientFailureAttribution.playabilityScope(playability)
            )
        }

        val streamingData = playerResponse.optJSONObject("streamingData")
            ?: throw YoutubePlayerRequestException(null, "Android Reel non ha restituito streamingData")
        val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
        val selectedAudio = firstPlayableAndroidReelAudio(
            candidates = androidReelAudioCandidates(
                adaptiveFormats = adaptiveFormats,
                sourceVideoId = sourceVideoId,
                cpn = cpn,
                audioQuality = audioQuality
            ),
            identity = reelStreamIdentity
        )
        if (selectedAudio != null) {
            val (format, url, _) = selectedAudio
            val details = playerResponse.optJSONObject("videoDetails")
            val duration = details?.optString("lengthSeconds")?.toLongOrNull()?.times(1000L)
                ?.takeIf { it > 0L }
                ?: track.durationMs
            val thumbnail = details
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
                ?.bestThumbnail()
                .orEmpty()
                .ifBlank { track.largeThumbnailUrl.ifBlank { track.thumbnailUrl } }
            val manifest = buildManifest(
                sourceVideoId = sourceVideoId,
                provider = "YouTube Android Reel Audio",
                durationMs = duration,
                selectedAudioUrl = url,
                selectedVideoUrl = "",
                streams = listOf(innerTubeAudioDescriptor(format, url, true)),
                provenance = androidReelProvenance(
                    userAgent = userAgent,
                    clientVersion = reelClientVersion,
                    securityGeneration = securitySession.generation,
                    resolutionStartedAtMs = resolutionStartedAtMs
                )
            )
            val reelStream = DirectStream(
                url = url,
                videoUrl = "",
                durationMs = duration,
                thumbnailUrl = thumbnail,
                source = "YouTube Android Reel Audio",
                manifest = manifest
            )
            rememberClientIdentity(reelStream.manifest)
            return track.withDirectStream(reelStream)
        }

        throw YoutubePlayerRequestException(null, "Android Reel non ha restituito uno stream solo audio riproducibile")
    }

    private suspend fun resolveVideoWithAndroidReel(track: Track): Track {
        val resolutionStartedAtMs = System.currentTimeMillis()
        if (!streamingCapabilityAllows(ANDROID_REEL_CLIENT_NAME)) {
            throw YoutubePlayerRequestException(
                null,
                "Client $ANDROID_REEL_CLIENT_NAME non abilitato alla capability streaming"
            )
        }
        val sourceVideoId = PlaybackSourceIdentity.sourceVideoId(track)
            .takeIf(youtubeVideoIdRegex::matches)
            ?: throw YoutubePlayerRequestException(null, "Identità video YouTube assente o non valida")
        val locale = YoutubeRegionProfile.effectiveLocale(userPreferences.languageCode())
        val reelClientVersion = playbackPolicyStore.current().androidReelClientVersion
        val userAgent = androidReelUserAgent(locale.gl, reelClientVersion)
        val reelStreamIdentity = YoutubeStreamClientIdentity(
            clientName = ANDROID_REEL_CLIENT_NAME,
            clientHeaderName = "3",
            clientVersion = reelClientVersion,
            userAgent = userAgent,
            requiresPoToken = false,
            videoId = sourceVideoId
        )
        val securitySession = playbackSecurity.cachedSession()
        val cachedVisitorData = securitySession.visitorData
        val visitorData = runCatchingPreservingCancellation {
            fetchAndroidReelVisitorData(locale.hl, locale.gl, userAgent, reelClientVersion)
        }.getOrNull().orEmpty().ifBlank { cachedVisitorData }
        currentCoroutineContext().ensureActive()

        val cpn = generateYoutubeNonce(16)
        val tParameter = generateYoutubeNonce(12)
        val body = buildAndroidReelRequestBody(
            videoId = sourceVideoId,
            cpn = cpn,
            hl = locale.hl,
            gl = locale.gl,
            visitorData = visitorData,
            clientVersion = reelClientVersion
        ).toString()
        val endpoint = "https://youtubei.googleapis.com/youtubei/v1/reel/reel_item_watch" +
            "?prettyPrint=false&t=$tParameter&id=$sourceVideoId&\$fields=playerResponse"
        val request = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .header("X-Goog-Api-Format-Version", "2")
            .build()
        val root = executeYoutubeJson(request, "Android Reel")
        currentCoroutineContext().ensureActive()
        val playerResponse = root.optJSONObject("playerResponse")
            ?: throw YoutubePlayerRequestException(null, "Android Reel non ha restituito playerResponse")
        val playability = playerResponse.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty()
        if (status.isNotBlank() && status != "OK") {
            val reason = YoutubeClientFailureAttribution.playabilityReason(playability)
            throw YoutubePlayerRequestException(
                null,
                reason.ifBlank { status },
                YoutubeClientFailureAttribution.playabilityScope(playability)
            )
        }

        val streamingData = playerResponse.optJSONObject("streamingData")
            ?: throw YoutubePlayerRequestException(null, "Android Reel non ha restituito streamingData")
        val formats = streamingData.optJSONArray("formats") ?: JSONArray()
        val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
        if (formats.length() == 0 && adaptiveFormats.length() == 0) {
            throw YoutubePlayerRequestException(null, "Android Reel non ha restituito formati video")
        }

        val muxedCandidates = androidReelVideoCandidates(
            formats = formats,
            sourceVideoId = sourceVideoId,
            cpn = cpn,
            muxed = true,
            fallbackLabel = "android-reel"
        )
        val videoOnlyCandidates = androidReelVideoCandidates(
            formats = adaptiveFormats,
            sourceVideoId = sourceVideoId,
            cpn = cpn,
            muxed = false,
            fallbackLabel = "adaptive"
        )
        val bestAudio = firstPlayableAndroidReelAudio(
            candidates = androidReelAudioCandidates(
                adaptiveFormats = adaptiveFormats,
                sourceVideoId = sourceVideoId,
                cpn = cpn,
                audioQuality = selectedAudioQuality
            ),
            identity = reelStreamIdentity
        )
        val bestAudioFormat = bestAudio?.first
        val bestAudioUrl = bestAudio?.second.orEmpty()

        val selection = selectPlayableVideo(
            muxedCandidates = muxedCandidates,
            videoOnlyCandidates = videoOnlyCandidates,
            hasSeparateAudio = bestAudioUrl.isNotBlank(),
            separateAudioConfirmed = false,
            identity = reelStreamIdentity
        ) ?: throw YoutubePlayerRequestException(null, "Android Reel non ha restituito uno stream video compatibile")

        val details = playerResponse.optJSONObject("videoDetails")
        val duration = details?.optString("lengthSeconds")?.toLongOrNull()?.times(1000L)
            ?.takeIf { it > 0L }
            ?: track.durationMs
        val thumbnail = details
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.bestThumbnail()
            .orEmpty()
            .ifBlank { track.largeThumbnailUrl.ifBlank { track.thumbnailUrl } }
        val selectedAudioUrl = if (selection.candidate.muxed) selection.candidate.url else bestAudioUrl
        val selectedVideoUrl = if (selection.candidate.muxed) "" else selection.candidate.url
        val manifest = buildManifest(
            sourceVideoId = sourceVideoId,
            provider = "YouTube Android Reel",
            durationMs = duration,
            selectedAudioUrl = selectedAudioUrl,
            selectedVideoUrl = selectedVideoUrl,
            streams = videoLadderDescriptors(
                muxedCandidates = muxedCandidates,
                videoOnlyCandidates = videoOnlyCandidates,
                bestAudioFormat = bestAudioFormat,
                bestAudioUrl = bestAudioUrl,
                selectedVideoCandidate = selection.candidate,
                sabrAudioStreams = emptyList(),
                sabrVideoStreams = emptyList()
            ),
            provenance = androidReelProvenance(
                userAgent = userAgent,
                clientVersion = reelClientVersion,
                securityGeneration = securitySession.generation,
                resolutionStartedAtMs = resolutionStartedAtMs
            )
        )
        val reelStream = DirectStream(
            url = selectedAudioUrl,
            videoUrl = selectedVideoUrl,
            durationMs = duration,
            thumbnailUrl = thumbnail,
            source = "YouTube Android Reel · ${selection.reason}",
            manifest = manifest,
            videoSubtitleTracks = videoSubtitleTracks(playerResponse)
        )
        rememberClientIdentity(reelStream.manifest)
        return track.withDirectStream(reelStream)
    }

    private fun androidReelAudioCandidates(
        adaptiveFormats: JSONArray,
        sourceVideoId: String,
        cpn: String,
        audioQuality: String
    ): List<Triple<JSONObject, String, Int>> = buildList<Triple<JSONObject, String, Int>> {
        for (i in 0 until adaptiveFormats.length()) {
            val format = adaptiveFormats.optJSONObject(i) ?: continue
            val mime = format.optString("mimeType")
            if (!mime.startsWith("audio/", true)) continue
            val url = format.resolveFormatUrl(
                videoId = sourceVideoId,
                streamingPoToken = null,
                transformThrottling = true
            ).takeIf { it.isNotBlank() }
                ?.withQueryParameterReplacing("cpn", cpn)
                .orEmpty()
            if (url.isBlank() || isPlaybackUrlBlocked(url) || !streamStillFresh(url)) continue
            val meta = AudioLanguageIntelligence.parseFromFormat(format, url, selectedPreferredAudioLanguage)
            add(
                Triple(
                    format,
                    url,
                    strictAudioSelectionScore(
                        meta.tier,
                        scoreAudioFormat(
                            mime = mime,
                            itag = format.optInt("itag", 0),
                            bitrate = format.optInt("bitrate", 0),
                            formatAudioQuality = format.optString("audioQuality"),
                            preferMp4Audio = false,
                            requestedAudioQuality = audioQuality
                        ),
                        meta.tieBreakerBonus
                    )
                )
            )
        }
    }.sortedByDescending { it.third }

    private suspend fun firstPlayableAndroidReelAudio(
        candidates: List<Triple<JSONObject, String, Int>>,
        identity: YoutubeStreamClientIdentity
    ): Triple<JSONObject, String, Int>? {
        for (candidate in candidates) {
            if (verifyDirectAudioUrlFast(candidate.second, identity = identity).playable) return candidate
        }
        return null
    }

    private fun androidReelVideoCandidates(
        formats: JSONArray,
        sourceVideoId: String,
        cpn: String,
        muxed: Boolean,
        fallbackLabel: String
    ): List<LevyraVideoCandidate> = buildList<LevyraVideoCandidate> {
        for (i in 0 until formats.length()) {
            val format = formats.optJSONObject(i) ?: continue
            val mime = format.optString("mimeType")
            if (!mime.startsWith("video/", true)) continue
            val url = format.resolveFormatUrl(
                videoId = sourceVideoId,
                streamingPoToken = null,
                transformThrottling = true
            ).takeIf { it.isNotBlank() }
                ?.withQueryParameterReplacing("cpn", cpn)
                .orEmpty()
            if (url.isBlank() || isPlaybackUrlBlocked(url) || !streamStillFresh(url)) continue
            add(
                LevyraVideoCandidate(
                    url = url,
                    mimeType = mime.substringBefore(';'),
                    codec = codecFromMimeType(mime),
                    width = format.optInt("width", 0),
                    height = format.optInt("height", 0),
                    fps = format.optInt("fps", 0),
                    bitrate = format.optInt("bitrate", 0),
                    itag = format.optInt("itag", 0),
                    muxed = muxed,
                    label = format.optString("qualityLabel").ifBlank { fallbackLabel }
                )
            )
        }
    }

    private fun fetchAndroidReelVisitorData(
        hl: String,
        gl: String,
        userAgent: String,
        clientVersion: String
    ): String {
        val body = JSONObject()
            .put("context", buildAndroidReelContext(hl, gl, "", clientVersion))
            .toString()
        val request = Request.Builder()
            .url("https://youtubei.googleapis.com/youtubei/v1/visitor_id?prettyPrint=false")
            .post(body.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .header("X-Goog-Api-Format-Version", "2")
            .build()
        return executeYoutubeJson(request, "Android visitor")
            .optJSONObject("responseContext")
            ?.optString("visitorData")
            ?.takeIf { it.isNotBlank() }
            ?: throw YoutubePlayerRequestException(null, "Android visitorData assente")
    }

    private fun executeYoutubeJson(request: Request, label: String): JSONObject {
        return youtubeHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw YoutubePlayerRequestException(
                    response.code,
                    "$label HTTP ${response.code}",
                    retryAfter = response.header("Retry-After")
                )
            }
            val responseText = readBoundedYoutubeJsonBody(response.body)
            runCatching { JSONObject(responseText) }
                .getOrElse { error ->
                    throw YoutubePlayerRequestException(
                        null,
                        "$label risposta JSON non valida: ${error.message.orEmpty()}"
                    )
                }
        }
    }

    private suspend fun resolveAudioFast(
        track: Track,
        errors: MutableList<String>,
        preferMp4Audio: Boolean,
        audioQuality: String
    ): Track? {
        if (preferMp4Audio) return resolveAudioResilient(track, errors, audioQuality)
        return coroutineScope {
            val winner = CompletableDeferred<Track?>()
            val extractorJob = launch {
                delay(LevyraResolverLatency.extractorHedgeDelayMs(isVideoMode = false, preferMp4Audio = false))
                if (winner.isCompleted) return@launch
                val resolved = runCatchingPreservingCancellation {
                    tracedAttempt(LEVYRA_EXTRACTOR_PROVIDER, "audio") { resolveWithLevyraExtractor(track, false, audioQuality) }
                }
                resolved.onSuccess { winner.complete(it) }
                    .onFailure { error ->
                        errors += "LevyraExtractor: ${error.playbackDiagnostic()}"
                    }
            }
            val innerTubeJob = launch {
                delay(LevyraResolverLatency.innerTubeFallbackDelayMs(isVideoMode = false, preferMp4Audio = false))
                if (winner.isCompleted) return@launch
                val stream = runCatchingPreservingCancellation { hedgedInnerTube(track, errors, false, audioQuality) }.getOrNull()
                if (stream != null) winner.complete(track.withDirectStream(stream))
            }
            launch {
                extractorJob.join()
                innerTubeJob.join()
                winner.complete(null)
            }
            val result = winner.await()
            coroutineContext.cancelChildren()
            result
        }
    }

    private suspend fun resolveAudioResilient(
        track: Track,
        errors: MutableList<String>,
        audioQuality: String
    ): Track? = coroutineScope {
        val winner = CompletableDeferred<Track?>()
        val extractorJob = launch {
            delay(LevyraResolverLatency.extractorHedgeDelayMs(isVideoMode = false, preferMp4Audio = true))
            if (winner.isCompleted) return@launch
            val resolved = runCatchingPreservingCancellation {
                tracedAttempt(LEVYRA_EXTRACTOR_PROVIDER, "offline") { resolveWithLevyraExtractor(track, true, audioQuality) }
            }
            resolved.onSuccess {
                if (isAttestedOfflineAudio(it.streamUrl)) {
                    winner.complete(it)
                } else {
                    errors += "LevyraExtractor: stream senza prova di origine, non esportabile"
                }
            }
                .onFailure { error ->
                    errors += "LevyraExtractor: ${error.playbackDiagnostic()}"
                }
        }
        val innerTubeJob = launch {
            delay(LevyraResolverLatency.innerTubeFallbackDelayMs(isVideoMode = false, preferMp4Audio = true))
            if (winner.isCompleted) return@launch
            val stream = runCatchingPreservingCancellation { raceInnerTube(track, errors, false, true, audioQuality) }.getOrNull()
            if (stream != null) winner.complete(track.withDirectStream(stream))
        }
        launch {
            workers@ run {
                extractorJob.join()
                innerTubeJob.join()
            }
            winner.complete(null)
        }
        val result = winner.await()
        coroutineContext.cancelChildren()
        result
    }

    private suspend fun resolveAudioWithSearchFallback(
        track: Track,
        errors: MutableList<String>,
        preferMp4Audio: Boolean,
        audioQuality: String,
        resolveCandidate: suspend (Track, MutableList<String>) -> Track? = { candidate, candidateErrors ->
            resolveAudioFast(candidate, candidateErrors, preferMp4Audio, audioQuality)
        }
    ): Track? {
        if (AudioVersionChoices.chosenVideoId(track) != null) return null
        val candidates = findAlternativeAudioCandidates(track)
        if (candidates.isEmpty()) return null
        val resolutionId = currentCoroutineContext()[PlaybackAttribution]?.resolutionId.orEmpty()
        for (candidate in candidates) {
            val localErrors = Collections.synchronizedList(mutableListOf<String>())
            val resolved = runCatchingPreservingCancellation { resolveCandidate(candidate, localErrors) }.getOrNull()
            if (resolved != null && !isResolvedPlaybackFallbackDurationCompatible(track, resolved)) {
                resolutionLog.rejectLastSuccess(resolutionId, "duration_mismatch")
                errors += "Fallback ${candidate.id}: resolved duration ${resolved.durationMs}ms does not match ${track.durationMs}ms"
                continue
            }
            if (resolved != null && isUsableSearchResult(resolved, preferMp4Audio)) {
                return rebaseEditorialFallbackSource(track, resolved).copy(
                    artist = canonicalPlaybackFallbackArtist(track, candidate, resolved),
                    streamUrl = resolved.streamUrl,
                    videoUrl = resolved.videoUrl.ifBlank { candidate.videoUrl },
                    thumbnailUrl = track.thumbnailUrl.ifBlank { resolved.thumbnailUrl },
                    largeThumbnailUrl = track.largeThumbnailUrl.ifBlank { resolved.largeThumbnailUrl },
                    durationMs = resolved.durationMs.takeIf { it > 0L } ?: track.durationMs,
                    videoStreamUrl = "",
                    source = "${resolved.source} · fallback ${candidate.id}",
                    youtubeLoudnessDb = resolved.youtubeLoudnessDb,
                    youtubePerceptualLoudnessDb = resolved.youtubePerceptualLoudnessDb,
                    youtubeLikeCount = resolved.youtubeLikeCount,
                    youtubeViewCount = resolved.youtubeViewCount,
                    playbackManifest = resolved.playbackManifest
                )
            }
            if (resolved != null) resolutionLog.rejectLastSuccess(resolutionId, "not_playable")
            localErrors.firstOrNull()?.takeIf { it.isNotBlank() }?.let { errors += "Fallback ${candidate.id}: $it" }
        }
        return null
    }

    private suspend fun isUsableSearchResult(resolved: Track, preferMp4Audio: Boolean): Boolean {
        val playable = resolved.streamUrl.isNotBlank() &&
            streamStillFresh(resolved.streamUrl) &&
            isPlayableAudioUrl(resolved.streamUrl)
        if (!playable || !preferMp4Audio) return playable
        return resolved.playbackManifest?.let(::supportsOfflineExport) == true ||
            (isMp4AudioUrl(resolved.streamUrl) && YoutubeStreamCapability.servesCompleteStream(resolved.streamUrl))
    }

    private suspend fun restorePersistentSource(
        track: Track,
        isVideoMode: Boolean,
        preferMp4Audio: Boolean,
        audioQuality: String,
        errors: MutableList<String>,
        allowNetworkRefresh: Boolean = true,
        expectedGeneration: Long
    ): Track? {
        val preferredAudioLanguage = synchronized(streamCacheMutationLock) {
            if (resolverGeneration.get() == expectedGeneration) selectedPreferredAudioLanguage else null
        } ?: return null
        val stored = runCatchingPreservingCancellation {
            sourceMatchStore.load(
                track,
                isVideoMode,
                audioQuality,
                preferMp4Audio,
                preferredAudioLanguage
            )
        }.onFailure { error ->
                Timber.w(error, "persistent source match load failed")
                errors += "Persistent source load: ${error.playbackDiagnostic()}"
            }
            .getOrNull() ?: return null
        val now = System.currentTimeMillis()
        if (stored.entity.blockedUntil > now) return null
        val manifest = stored.manifest
        if (!AudioVersionChoices.allowsStream(track.copy(playbackManifest = manifest))) return null
        if (
            !preferMp4Audio && allowNetworkRefresh && manifest?.isMuxed == true &&
            isMuxedAudioFallback(track.copy(playbackManifest = manifest), isVideoMode, audioQuality)
        ) return null
        if (preferredAudioLanguage.isNotBlank() && manifest?.let(AudioLanguageIntelligence::isLanguageBlindFallback) == true) {
            return null
        }
        val restored = track.withFreshSavedSource(stored, isVideoMode, preferMp4Audio, now)
        if (restored != null) {
            if (resolverGeneration.get() != expectedGeneration) return null
            recordSourceMatchSuccess(
                track,
                isVideoMode,
                audioQuality,
                preferMp4Audio,
                preferredAudioLanguage
            )
            return restored
        }
        if (!allowNetworkRefresh) return null
        return refreshPersistentSourceMatch(
            track = track,
            stored = stored,
            isVideoMode = isVideoMode,
            preferMp4Audio = preferMp4Audio,
            audioQuality = audioQuality,
            preferredAudioLanguage = preferredAudioLanguage,
            errors = errors,
            expectedGeneration = expectedGeneration
        )
    }

    private fun Track.withFreshSavedSource(
        stored: StoredPlaybackSourceMatch,
        isVideoMode: Boolean,
        preferMp4Audio: Boolean,
        nowMs: Long
    ): Track? {
        val manifest = stored.manifest ?: return null
        if (!manifest.isFresh(nowMs) || !manifestUrlsUsable(manifest, isVideoMode, preferMp4Audio)) return null
        return applyManifest(
            manifest = manifest,
            sourceVideoUrl = stored.entity.sourceVideoUrl,
            source = stored.entity.provider.ifBlank { "Persistent source match" }
        ).takeIf { !isVideoMode || it.hasVideoPlaybackPayload() }
    }

    private suspend fun refreshPersistentSourceMatch(
        track: Track,
        stored: StoredPlaybackSourceMatch,
        isVideoMode: Boolean,
        preferMp4Audio: Boolean,
        audioQuality: String,
        preferredAudioLanguage: String,
        errors: MutableList<String>,
        expectedGeneration: Long
    ): Track? {
        val sourceVideoId = stored.entity.sourceVideoId
            .takeIf(youtubeVideoIdRegex::matches)
            ?: return null
        val playsChosenVersion = sourceVideoId == AudioVersionChoices.chosenVideoId(track)
        val sourceTrack = savedSourceTrack(track, sourceVideoId, stored.entity.sourceVideoUrl, isVideoMode)
        val errorsBefore = errors.size
        val refreshed = try {
            refreshExactPersistentSource(sourceTrack, isVideoMode, preferMp4Audio, audioQuality, errors)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            errors += "Persistent source $sourceVideoId: ${error.playbackDiagnostic()}"
            null
        }
        if (refreshed == null) {
            if (errors.size == errorsBefore) errors += "Persistent source $sourceVideoId: no usable stream"
            recordSourceMatchFailure(
                track,
                isVideoMode,
                audioQuality,
                90_000L,
                preferMp4Audio,
                preferredAudioLanguage
            )
            return null
        }
        val rebased = rebaseResolvedTrack(track, if (playsChosenVersion) refreshed.copy(videoUrl = track.videoUrl) else refreshed)
        persistResolvedSource(
            track,
            rebased,
            isVideoMode,
            audioQuality,
            stored.entity.confidence.coerceAtLeast(88),
            preferMp4Audio,
            expectedGeneration
        )
        return rebased
    }

    private suspend fun refreshExactPersistentSource(
        sourceTrack: Track,
        isVideoMode: Boolean,
        preferMp4Audio: Boolean,
        audioQuality: String,
        errors: MutableList<String>
    ): Track? {
        if (!preferMp4Audio) {
            val refreshed = if (isVideoMode) {
                resolveStandardVideo(sourceTrack, audioQuality, errors)
            } else {
                resolveAudioFast(sourceTrack, errors, preferMp4Audio = false, audioQuality)
            }
            return refreshed?.takeIf { manifestUrlsUsable(it.playbackManifest, isVideoMode) }
        }
        val extractor = runCatchingPreservingCancellation {
            tracedAttempt(LEVYRA_EXTRACTOR_PROVIDER, "offline") {
                resolveWithLevyraExtractor(sourceTrack, preferMp4Audio = true, audioQuality)
            }
        }.onFailure { error ->
            errors += "Persistent LevyraExtractor: ${error.playbackDiagnostic()}"
        }.getOrNull()
        if (extractor != null && manifestUrlsUsable(extractor.playbackManifest, isVideoMode, preferMp4Audio = true)) return extractor
        val direct = runCatchingPreservingCancellation {
            raceInnerTube(sourceTrack, errors, isVideoMode, preferMp4Audio = true, audioQuality)
        }.onFailure { error ->
            errors += "Persistent InnerTube: ${error.playbackDiagnostic()}"
        }.getOrNull() ?: return null
        val resolved = sourceTrack.withDirectStream(direct)
        return resolved.takeIf { manifestUrlsUsable(it.playbackManifest, isVideoMode, preferMp4Audio = true) }
    }

    private fun manifestUrlsUsable(
        manifest: ResolvedPlaybackManifest?,
        isVideoMode: Boolean,
        preferMp4Audio: Boolean = false
    ): Boolean {
        if (manifest == null || manifest.selectedAudioUrl.isBlank()) return false
        if (isPlaybackUrlBlocked(manifest.selectedAudioUrl) || !streamStillFresh(manifest.selectedAudioUrl)) return false
        if (!isVideoMode && !isPlayableAudioUrl(manifest.selectedAudioUrl)) return false
        if (preferMp4Audio &&
            !(supportsOfflineExport(manifest) &&
                isAllowedOfflineYoutubeSource("", manifest.provider, manifest.selectedAudioUrl))
        ) return false
        val videoUrl = manifest.selectedVideoUrl
        if (videoUrl.isNotBlank() && (isPlaybackUrlBlocked(videoUrl) || !streamStillFresh(videoUrl))) return false
        return true
    }

    private fun Track.applyManifest(
        manifest: ResolvedPlaybackManifest,
        sourceVideoUrl: String,
        source: String
    ): Track {
        rememberClientIdentity(manifest)
        return copy(
            streamUrl = manifest.selectedAudioUrl,
            videoStreamUrl = manifest.selectedVideoUrl,
            videoUrl = sourceVideoUrl.ifBlank { videoUrl },
            durationMs = manifest.durationMs.takeIf { it > 0L } ?: durationMs,
            source = source,
            youtubeLoudnessDb = manifest.loudnessDb ?: youtubeLoudnessDb,
            youtubePerceptualLoudnessDb = manifest.perceptualLoudnessDb ?: youtubePerceptualLoudnessDb,
            playbackManifest = manifest
        )
    }

    private suspend fun recordSourceMatchSuccess(
        track: Track,
        isVideoMode: Boolean,
        audioQuality: String,
        preferMp4Audio: Boolean = false,
        preferredAudioLanguage: String = selectedPreferredAudioLanguage
    ) {
        try {
            sourceMatchStore.recordSuccess(
                track,
                isVideoMode,
                audioQuality,
                preferMp4Audio,
                preferredAudioLanguage
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "persistent source match success update failed")
        }
    }

    private suspend fun recordSourceMatchFailure(
        track: Track,
        isVideoMode: Boolean,
        audioQuality: String,
        quarantineMs: Long,
        preferMp4Audio: Boolean = false,
        preferredAudioLanguage: String = selectedPreferredAudioLanguage
    ) {
        try {
            sourceMatchStore.recordFailure(
                track,
                isVideoMode,
                audioQuality,
                quarantineMs,
                preferMp4Audio,
                preferredAudioLanguage
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "persistent source match failure update failed")
        }
    }

    private suspend fun persistResolvedSource(
        original: Track,
        resolved: Track,
        isVideoMode: Boolean,
        audioQuality: String,
        confidence: Int,
        preferMp4Audio: Boolean = false,
        expectedGeneration: Long
    ) {
        val manifest = resolved.playbackManifest ?: return
        if (preferMp4Audio && !supportsOfflineExport(manifest)) return
        sourceMatchMutationMutex.withLock {
            val preferredAudioLanguage = synchronized(streamCacheMutationLock) {
                if (resolverGeneration.get() != expectedGeneration) return
                selectedPreferredAudioLanguage
            }
            if (preferredAudioLanguage.isNotBlank() && AudioLanguageIntelligence.isLanguageBlindFallback(manifest)) return
            if (!AudioVersionChoices.allowsStream(original.copy(playbackManifest = manifest))) return
            try {
                sourceMatchStore.save(
                    original,
                    resolved,
                    isVideoMode,
                    audioQuality,
                    confidence,
                    preferMp4Audio,
                    preferredAudioLanguage
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Timber.w(error, "persistent source match save failed")
            }
        }
    }

    private suspend fun findAlternativeAudioCandidates(track: Track): List<Track> = withContext(Dispatchers.IO) {
        val output = LinkedHashMap<String, Track>()
        val queries = playbackAlternativeSearchQueries(track)
        val repository = YoutubeMusicRepository(context)
        for (query in queries) {
            val candidates = runCatchingPreservingCancellation {
                repository.searchForPlayback(query, 8, userPreferences.languageCode()) { searchResults ->
                    trustedPlaybackFallbackCandidates(track, searchResults).filterNot { sameVideoIdentity(track, it) }
                }
            }.getOrDefault(emptyList())
            candidates.asSequence()
                .filter { it.id.isNotBlank() }
                .sortedByDescending { scoreAlternativeCandidate(track, it) }
                .forEach { candidate ->
                    output.putIfAbsent(candidate.id, candidate.copy(streamUrl = "", videoStreamUrl = ""))
                }
            if (output.size >= 4) break
        }
        output.values
            .sortedByDescending { scoreAlternativeCandidate(track, it) }
            .take(6)
    }

    private fun alternativeSearchQueries(track: Track): List<String> {
        val title = track.title.cleanSearchToken()
        val artist = track.artist.cleanSearchToken()
        val base = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ").ifBlank { title.ifBlank { track.id } }
        return listOf(
            "$base official audio",
            "$base official video",
            "$base visual video",
            "$base topic",
            base
        ).map { it.trim() }.filter { it.length >= 2 }.distinct()
    }

    private suspend fun searchYouTubeWebCandidates(track: Track, query: String): List<Track> {
        val encoded = query.urlEncode()
        val request = Request.Builder()
            .url("https://www.youtube.com/results?search_query=$encoded")
            .get()
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "it-IT,it;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("User-Agent", profiles.first { it.clientName == "WEB_REMIX" }.userAgent)
            .build()
        val result = runCatchingPreservingCancellation {
            searchFallbackClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val html = response.body.string()
                youtubeSearchResultVideoIdRegex
                    .findAll(html)
                    .mapNotNull { match -> match.groupValues.getOrNull(1) }
                    .distinct()
                    .take(8)
                    .map { id ->
                        track.copy(
                            id = id,
                            streamUrl = "",
                            videoStreamUrl = "",
                            videoUrl = "https://www.youtube.com/watch?v=$id",
                            source = "YouTube Web Fallback"
                        )
                    }
                    .toList()
            }
        }.getOrDefault(emptyList())
        currentCoroutineContext().ensureActive()
        return result
    }

    private fun sameVideoIdentity(left: Track, right: Track): Boolean {
        val leftId = left.id.trim()
        val rightId = right.id.trim()
        if (leftId.isNotBlank() && rightId.isNotBlank() && leftId == rightId) return true
        val leftVideoId = extractVideoId(left.videoUrl)
        val rightVideoId = extractVideoId(right.videoUrl)
        return leftVideoId.isNotBlank() && leftVideoId == rightVideoId
    }

    private fun extractVideoId(url: String): String {
        if (url.isBlank()) return ""
        youtubeVideoUrlRegex.find(url)?.groupValues?.getOrNull(1)?.let { return it }
        return url.takeIf(youtubeVideoIdRegex::matches).orEmpty()
    }

    private fun scoreAlternativeCandidate(original: Track, candidate: Track): Int {
        val originalTitle = original.title.lowercase()
        val originalArtist = original.artist.lowercase()
        val title = candidate.title.lowercase()
        val artist = candidate.artist.lowercase()
        val source = candidate.source.lowercase()
        var score = 0
        if (title == originalTitle) score += 400
        if (title.contains(originalTitle) || originalTitle.contains(title)) score += 180
        if (artist.contains(originalArtist) || originalArtist.contains(artist)) score += 160
        if (source.contains("youtube music")) score += 80
        if (title.contains("official")) score += 70
        if (title.contains("audio")) score += 60
        if (title.contains("video")) score += 35
        if (title.contains("lyrics") || title.contains("testo") || title.contains("karaoke") || title.contains("cover")) score -= 140
        val originalDuration = original.durationMs.takeIf { it > 0L }
        val candidateDuration = candidate.durationMs.takeIf { it > 0L }
        if (originalDuration != null && candidateDuration != null) {
            val delta = kotlin.math.abs(originalDuration - candidateDuration)
            score += when {
                delta <= 4_000L -> 180
                delta <= 12_000L -> 100
                delta <= 30_000L -> 30
                delta > 90_000L -> -200
                else -> -40
            }
        }
        return score
    }

    private fun String.cleanSearchToken(): String {
        return replace(whitespaceRunRegex, " ")
            .replace(controlCharacterRegex, "")
            .trim()
    }

    private suspend fun hedgedInnerTube(
        track: Track,
        errors: MutableList<String>,
        isVideoMode: Boolean,
        audioQuality: String
    ): DirectStream? {
        val normalProfiles = orderedProfiles()
        val recoveryProfile = if (isVideoMode || normalizeAudioQuality(audioQuality).equals("Low", true)) {
            null
        } else {
            effectiveProfiles().filter { candidate ->
                normalProfiles.none { it.clientName == candidate.clientName } &&
                    clientHealth[candidate.clientName]?.canRecoverAtLowQuality == true
            }.maxByOrNull { clientHealth[it.clientName]?.score ?: 50.0 }
        }
        val ladder = normalProfiles.map { profile ->
            listOf(
                suspend {
                    resolveWithInnerTube(track, profile, isVideoMode, false, audioQuality)
                        .takeIf { stream ->
                            val sabrAudio = !isVideoMode && stream.manifest.streams.any {
                                it.selected && it.kind == PlaybackStreamKind.AUDIO &&
                                    it.deliveryMethod == PlaybackDeliveryMethod.SABR
                            }
                            if (sabrAudio) {
                                errors += "${profile.label}: audio SABR escluso"
                                recordClientFailure(profile, null, IllegalStateException("Audio SABR non riproducibile"))
                            }
                            !sabrAudio && acceptClientStream(profile, stream, isVideoMode, "${profile.label} probe", errors)
                        }
                }
            )
        }
        val recovery: (suspend () -> DirectStream?)? = recoveryProfile?.let { profile ->
            suspend {
                var reserved = false
                clientHealth.computeIfPresent(profile.clientName) { _, health ->
                    if (health.canRecoverAtLowQuality) {
                        reserved = true
                        health.copy(canRecoverAtLowQuality = false).also { persistClientHealth(profile.clientName, it) }
                    } else health
                }
                if (!reserved) null else {
                    resolveWithInnerTube(track, profile, false, false, "Low")
                        .takeIf { stream ->
                            acceptClientStream(
                                profile,
                                stream,
                                false,
                                "${profile.label} recovery",
                                errors,
                                allowLowQualityRecovery = false
                            )
                        }
                }
            }
        }
        return hedgedAudioWithRecovery(
            innerTubeTiers(ladder, isVideoMode),
            hedgeBudgetMs,
            recovery,
            innerTubeHedgeQuality(audioQuality, isVideoMode),
            isLastResort = { isVideoMode && SabrStreamSpec.isSabrUri(it.url) }
        ) { error ->
            error.message?.takeIf { it.isNotBlank() }?.let { errors += it }
        }
    }

    private fun innerTubeHedgeQuality(audioQuality: String, isVideoMode: Boolean): StreamQuality<DirectStream>? {
        if (isVideoMode) {
            return videoHedgeQuality { stream ->
                stream.manifest.isMuxed && stream.manifest.streams.none { it.kind == PlaybackStreamKind.VIDEO }
            }
        }
        fun selectedAudio(stream: DirectStream) =
            stream.manifest.streams.firstOrNull { it.selected && it.kind == PlaybackStreamKind.AUDIO }
        return audioHedgeQuality(
            normalizeAudioQuality(audioQuality),
            isVideoMode = false,
            audioItagOf = { selectedAudio(it)?.itag },
            isDirectDelivery = { selectedAudio(it)?.deliveryMethod == PlaybackDeliveryMethod.PROGRESSIVE }
        )
    }

    private fun Track.withDirectStream(stream: DirectStream): Track {
        val artworkSafe = LevyraPersonalOrbit.preferAlbumArtwork(
            primary = this,
            donor = copy(thumbnailUrl = stream.thumbnailUrl, largeThumbnailUrl = stream.thumbnailUrl)
        )
        return artworkSafe.copy(
            streamUrl = stream.url,
            videoStreamUrl = stream.videoUrl,
            durationMs = stream.durationMs.takeIf { it > 0L } ?: durationMs,
            source = stream.source,
            youtubeLoudnessDb = stream.loudnessDb ?: youtubeLoudnessDb,
            youtubePerceptualLoudnessDb = stream.perceptualLoudnessDb ?: youtubePerceptualLoudnessDb,
            playbackManifest = stream.manifest,
            videoSubtitleTracks = stream.videoSubtitleTracks
        )
    }

    private fun canReuseForOfflineExport(track: Track, streamUrl: String): Boolean =
        isAllowedOfflineExportSource(track) && (
            track.playbackManifest?.let(::supportsOfflineExport) == true ||
                (isMp4AudioUrl(streamUrl) && YoutubeStreamCapability.servesCompleteStream(streamUrl))
            )

    private suspend fun raceInnerTube(
        track: Track,
        errors: MutableList<String>,
        isVideoMode: Boolean = false,
        preferMp4Audio: Boolean = false,
        audioQuality: String = selectedAudioQuality
    ): DirectStream? = coroutineScope {
        val winner = CompletableDeferred<DirectStream?>()
        val workers = orderedProfiles().mapIndexed { index, profile ->
            launch {
                val dynamicDelay = profile.delayMs + index * 20L
                if (dynamicDelay > 0L) delay(dynamicDelay)
                val attempt = runCatchingPreservingCancellation { resolveWithInnerTube(track, profile, isVideoMode, preferMp4Audio, audioQuality) }
                attempt.onSuccess { stream ->
                    if (!acceptClientStream(profile, stream, isVideoMode, "${profile.label} probe", errors)) return@onSuccess
                    if (!isVideoMode && preferMp4Audio) {
                        val exportable = isAttestedOfflineAudio(stream.url) &&
                            YoutubeStreamCapability.servesCompleteStream(stream.url)
                        Timber.i(
                            "offline candidate client=%s mp4=%s complete=%s",
                            profile.label,
                            isMp4AudioUrl(stream.url),
                            YoutubeStreamCapability.servesCompleteStream(stream.url)
                        )
                        if (exportable) winner.complete(stream)
                    } else {
                        winner.complete(stream)
                    }
                }.onFailure { error ->
                    error.message?.takeIf { it.isNotBlank() }?.let { errors += "${profile.label}: $it" }
                }
            }
        }
        launch {
            workers.joinAll()
            winner.complete(null)
        }
        val result = winner.await()
        coroutineContext.cancelChildren()
        result
    }

    private fun effectiveProfiles(): List<ClientProfile> {
        val overrides = playbackPolicyStore.current().clientOverrides
        val effective = profiles.mapNotNull { base ->
            val override = overrides[base.clientName]
            if (override?.isCapabilityEnabled(PlaybackClientCapability.PLAYER) == false) return@mapNotNull null
            val version = override?.clientVersion ?: base.clientVersion
            base.copy(
                clientVersion = version,
                userAgent = if (version == base.clientVersion) {
                    base.userAgent
                } else {
                    base.userAgent.replace(base.clientVersion, version)
                },
                tier = override?.priority ?: base.tier,
                requiresPoToken = override?.requiresPoToken ?: base.requiresPoToken
            )
        }
        return effective
    }

    private fun profileFromSource(source: String): ClientProfile? {
        val normalized = source.lowercase()
        return effectiveProfiles().firstOrNull { profile ->
            normalized.contains(profile.label.lowercase()) || normalized.contains(profile.clientName.lowercase())
        } ?: profiles.firstOrNull { profile ->
            normalized.contains(profile.label.lowercase()) || normalized.contains(profile.clientName.lowercase())
        }
    }

    private fun orderedProfiles(): List<ClientProfile> {
        val now = System.currentTimeMillis()
        val configured = effectiveProfiles()
        val available = configured.filter { profile ->
            (clientHealth[profile.clientName]?.blockedUntilMs ?: 0L) <= now
        }
        val candidates = if (available.isNotEmpty()) available else configured
        val sorted = candidates.sortedWith(
            compareByDescending<ClientProfile> { it.requiresPoToken }
                .thenByDescending { profile -> clientHealth[profile.clientName]?.score ?: 50.0 }
                .thenBy { profile -> clientHealth[profile.clientName]?.averageLatencyMs ?: Long.MAX_VALUE }
                .thenBy { it.tier }
        )
        val vr = sorted.firstOrNull { it.clientName in PROGRESSIVE_STREAM_CLIENTS } ?: return sorted
        val best = sorted.firstOrNull() ?: return sorted
        val vrHealth = clientHealth[vr.clientName]
        val bestScore = clientHealth[best.clientName]?.score ?: 50.0
        val vrScore = vrHealth?.score ?: 50.0
        val keepVrPrimary = vrHealth?.consecutiveFailures.orZero() == 0 && vrScore >= bestScore - 12.0
        return if (keepVrPrimary) listOf(vr) + sorted.filterNot { it === vr } else sorted
    }

    private suspend fun acceptClientStream(
        profile: ClientProfile,
        stream: DirectStream,
        isVideoMode: Boolean,
        label: String,
        errors: MutableList<String>,
        allowLowQualityRecovery: Boolean = true
    ): Boolean {
        val accepted = acceptResolvedStream(stream, isVideoMode, label, errors)
        if (accepted) {
            recordClientConfirmedSuccess(profile)
        } else {
            recordClientFailure(
                profile,
                null,
                IllegalStateException("Stream non valido o URL scaduto"),
                allowLowQualityRecovery
            )
        }
        return accepted
    }

    private fun recordClientSuccess(profile: ClientProfile, latencyMs: Long) {
        clientHealth.compute(profile.clientName) { name, current ->
            clientHealthAfterResolvedStream(current, System.currentTimeMillis(), latencyMs)
                .also { persistClientHealth(name, it) }
        }
    }

    private fun recordClientConfirmedSuccess(profile: ClientProfile) {
        clientHealth.computeIfPresent(profile.clientName) { name, health ->
            clientHealthAfterAcceptedStream(health).also { if (it != health) persistClientHealth(name, it) }
        }
    }

    private fun recordClientFailure(
        profile: ClientProfile,
        latencyMs: Long?,
        error: Throwable,
        allowLowQualityRecovery: Boolean = true
    ) {
        if (!hasValidatedInternet()) {
            clearTransientClientPenalties()
            return
        }
        val scope = YoutubeClientFailureAttribution.scope(error)
        if (scope == YoutubeClientFailureScope.NOT_ATTRIBUTABLE) return
        clientHealth.compute(profile.clientName) { name, current ->
            clientHealthAfterFailure(
                current,
                System.currentTimeMillis(),
                latencyMs,
                scope,
                error.message.orEmpty(),
                allowLowQualityRecovery
            ).also { persistClientHealth(name, it) }
        }
    }

    private fun elapsedMs(startedAt: Long): Long = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)

    private fun restoreClientHealth() {
        val now = System.currentTimeMillis()
        clientHealthPrefs.all.forEach { (name, rawValue) ->
            val raw = rawValue as? String ?: return@forEach
            val json = runCatching { JSONObject(raw) }.getOrNull() ?: return@forEach
            val restored = ClientHealth(
                successes = json.optInt("successes", 0),
                failures = json.optInt("failures", 0),
                consecutiveFailures = json.optInt("consecutiveFailures", 0),
                averageLatencyMs = json.optLong("averageLatencyMs", Long.MAX_VALUE),
                blockedUntilMs = json.optLong("blockedUntilMs", 0L),
                canRecoverAtLowQuality = json.optBoolean("canRecoverAtLowQuality", false),
                updatedAtMs = json.optLong("updatedAtMs", 0L)
            )
            val normalized = if (restored.blockedUntilMs in 1L..now) {
                restored.copy(consecutiveFailures = 0, blockedUntilMs = 0L, updatedAtMs = now)
            } else {
                restored
            }
            clientHealth[name] = normalized
            if (normalized != restored) persistClientHealth(name, normalized)
        }
    }

    private fun persistClientHealth(name: String, health: ClientHealth) {
        val json = JSONObject()
            .put("successes", health.successes)
            .put("failures", health.failures)
            .put("consecutiveFailures", health.consecutiveFailures)
            .put("averageLatencyMs", health.averageLatencyMs)
            .put("blockedUntilMs", health.blockedUntilMs)
            .put("canRecoverAtLowQuality", health.canRecoverAtLowQuality)
            .put("updatedAtMs", health.updatedAtMs)
        clientHealthPrefs.edit().putString(name, json.toString()).apply()
    }

    private fun restoreCache() {
        runCatching {
            val now = System.currentTimeMillis()
            val editor = prefs.edit()
            var modified = false
            prefs.all.forEach { (key, value) ->
                val json = parsePersistedCacheEntry(value)
                if (json == null) {
                    editor.remove(key)
                    modified = true
                    return@forEach
                }
                val streamUrl = json.optString("streamUrl")
                val expiresAt = json.optLong("expiresAt", json.optLong("at", 0L) + fallbackTtlMs)
                val manifest = PlaybackManifestCodec.decode(json.optString("manifestJson"))
                val track = json.optJSONObject("track")?.let(TrackJson::fromJson)?.copy(
                    streamUrl = streamUrl,
                    playbackManifest = manifest
                )
                val audioCache = key.contains("_audio_", ignoreCase = true)
                if (track != null && streamUrl.isNotBlank() && now < expiresAt && streamStillFresh(streamUrl) && (!audioCache || isPlayableAudioUrl(streamUrl))) {
                    manifest?.let(::rememberClientIdentity)
                    streamCache[key] = CachedStream(track, expiresAt)
                } else {
                    editor.remove(key)
                    modified = true
                }
            }
            expiringCacheKeysToRemove(
                entries = streamCache.mapValues { it.value.expiresAt },
                nowMs = now,
                maxEntries = MAX_STREAM_CACHE_ENTRIES
            ).forEach { key ->
                streamCache.remove(key)
                editor.remove(key)
                modified = true
            }
            if (modified) editor.apply()
        }
    }

    private fun isStorable(requestedTrack: Track, resolvedTrack: Track, isVideoMode: Boolean): Boolean =
        resolvedTrack.playbackManifest?.alternativeSource == null &&
            resolvedTrack.streamUrl.isNotBlank() &&
            streamStillFresh(resolvedTrack.streamUrl) &&
            (isVideoMode || isPlayableAudioUrl(resolvedTrack.streamUrl)) &&
            AudioVersionChoices.allowsStream(requestedTrack.copy(playbackManifest = resolvedTrack.playbackManifest))

    private fun persistedStream(track: Track, expiresAt: Long): String = JSONObject()
        .put("expiresAt", expiresAt)
        .put("streamUrl", track.streamUrl)
        .put("manifestJson", track.playbackManifest?.let(PlaybackManifestCodec::encode).orEmpty())
        .put("track", TrackJson.toJson(track.copy(streamUrl = "", playbackManifest = null)))
        .toString()

    private fun store(
        requestedTrack: Track,
        resolvedTrack: Track,
        isVideoMode: Boolean = false,
        audioQuality: String = selectedAudioQuality,
        preferMp4Audio: Boolean = false,
        expectedGeneration: Long
    ) {
        if (preferMp4Audio) return
        if (!isStorable(requestedTrack, resolvedTrack, isVideoMode)) return
        val key = cacheKey(requestedTrack, isVideoMode, audioQuality)
        val expiresAt = resolvedTrack.playbackManifest?.expiresAtMs
            ?.takeIf { it > System.currentTimeMillis() }
            ?.let { minOf(it, expiresAtFor(resolvedTrack.streamUrl)) }
            ?: expiresAtFor(resolvedTrack.streamUrl)
        val persistedValue = if (isVideoMode || resolvedTrack.videoStreamUrl.isNotBlank()) null else persistedStream(resolvedTrack, expiresAt)
        synchronized(streamCacheMutationLock) {
            if (resolverGeneration.get() != expectedGeneration) return
            if (
                selectedPreferredAudioLanguage.isNotBlank() &&
                resolvedTrack.playbackManifest?.let(AudioLanguageIntelligence::isLanguageBlindFallback) == true
            ) return
            val editor = prefs.edit()
            var preferencesChanged = false
            expiringCacheKeysToRemove(
                entries = streamCache.mapValues { it.value.expiresAt },
                nowMs = System.currentTimeMillis(),
                maxEntries = MAX_STREAM_CACHE_ENTRIES,
                incomingKey = key
            ).forEach { expiredKey ->
                streamCache.remove(expiredKey)
                editor.remove(expiredKey)
                preferencesChanged = true
            }
            streamCache[key] = CachedStream(resolvedTrack, expiresAt)
            if (persistedValue != null) {
                editor.putString(key, persistedValue)
                preferencesChanged = true
            }
            if (preferencesChanged) editor.apply()
        }
    }

    private fun remove(key: String) {
        synchronized(streamCacheMutationLock) {
            streamCache.remove(key)
            prefs.edit().remove(key).apply()
        }
    }

    private fun isFresh(expiresAt: Long): Boolean = System.currentTimeMillis() < expiresAt

    private fun streamStillFresh(url: String): Boolean {
        val expire = expireSeconds(url) ?: return true
        return System.currentTimeMillis() + 90_000L < expire * 1000L
    }

    private fun isDirectAudioUrl(url: String): Boolean {
        if (isLegacyWebmAudioUrl(url) || isHlsManifestUrl(url)) return false
        return true
    }

    private fun isPlayableAudioUrl(url: String): Boolean {
        if (url.isBlank() || isLegacyWebmAudioUrl(url)) return false
        return isDirectAudioUrl(url) || isHlsManifestUrl(url)
    }

    private fun isLegacyWebmAudioUrl(url: String): Boolean {
        val clean = url.lowercase()
        return clean.contains("mime=audio%2fwebm") && clean.contains("expire=0")
    }

    private fun isHlsManifestUrl(url: String): Boolean {
        val clean = url.substringBefore('#').lowercase()
        val path = clean.substringBefore('?')
        return path.endsWith(".m3u8") ||
            path.contains("/hls_playlist") ||
            path.contains("/manifest/hls") ||
            clean.contains("mime=application%2fx-mpegurl") ||
            clean.contains("mime=application/vnd.apple.mpegurl") ||
            clean.contains("type=application%2fx-mpegurl")
    }

    private fun isMp4AudioUrl(url: String): Boolean {
        val clean = url.lowercase()
        val path = clean.substringBefore('?')
        return clean.contains("mime=audio%2fmp4") || clean.contains("mime=audio/mp4") || path.endsWith(".m4a") || path.endsWith(".mp4")
    }

    private suspend fun acceptResolvedStream(stream: DirectStream, isVideoMode: Boolean, label: String, errors: MutableList<String>): Boolean {
        if (stream.url.isBlank()) return false
        if (isPlaybackUrlBlocked(stream.url) || stream.videoUrl.isNotBlank() && isPlaybackUrlBlocked(stream.videoUrl)) {
            errors += "$label: stream temporaneamente escluso dopo un errore di riproduzione"
            return false
        }
        if (!streamStillFresh(stream.url)) {
            errors += "$label: URL scaduto"
            return false
        }
        if (isVideoMode) return true
        if (isHlsManifestUrl(stream.url)) {
            if (!isVerifiedHlsManifest(stream.url)) {
                errors += "$label: manifest HLS non valido"
                return false
            }
            return true
        }
        if (!isDirectAudioUrl(stream.url)) {
            errors += "$label: stream audio non supportato"
            return false
        }
        if (!verifyDirectAudioUrlFast(stream.url).playable) {
            errors += "$label: stream diretto non confermato"
            return false
        }
        return true
    }

    private suspend fun selectPlayableVideo(
        muxedCandidates: List<LevyraVideoCandidate>,
        videoOnlyCandidates: List<LevyraVideoCandidate>,
        hasSeparateAudio: Boolean,
        separateAudioConfirmed: Boolean,
        identity: YoutubeStreamClientIdentity?
    ): LevyraVideoSelection? = firstPlayableSelection(
        select = {
            videoSelector.select(
                muxedCandidates = muxedCandidates,
                videoOnlyCandidates = videoOnlyCandidates,
                hasSeparateAudio = hasSeparateAudio,
                blocked = ::isPlaybackUrlBlocked
            )
        },
        probe = { selection ->
            videoStreamVerdict(selection.candidate.muxed, separateAudioConfirmed) {
                verifyDirectAudioUrlFast(selection.candidate.url, identity = identity, trustAttestedGoogleVideo = false)
            }
        },
        block = { quarantineRejectedStream(it.candidate.url) }
    )

    private suspend fun probeClientAudio(
        url: String,
        identity: YoutubeStreamClientIdentity,
        visitorData: String,
        videoId: String
    ): StreamProbeVerdict {
        val scope = streamClientScope(visitorData)
        if (confirmedStreamClients.isTrusted(identity.clientName, scope)) {
            recentStreamProbes.remember(url, StreamProbeVerdict.Confirmed, streamProbeScope())
            return StreamProbeVerdict.Confirmed
        }
        val verdict = verifyDirectAudioUrlFast(url, identity = identity, trustAttestedGoogleVideo = false)
        if (verdict == StreamProbeVerdict.Forbidden) confirmedStreamClients.forget(identity.clientName)
        if (
            verdict == StreamProbeVerdict.Confirmed &&
            confirmedStreamClients.confirm(identity.clientName, scope, videoId) &&
            identity.clientName == DIRECT_VISITOR_CLIENT
        ) playbackSecurity.confirmDirectVisitor(visitorData)
        return verdict
    }

    private fun quarantineRejectedStream(url: String) {
        val now = System.currentTimeMillis()
        quarantinePlaybackUrl(url, now + ALTERNATIVE_STREAM_QUARANTINE_MS, now)
    }

    private suspend fun verifyDirectAudioUrlFast(
        url: String,
        identity: YoutubeStreamClientIdentity? = YoutubeStreamClientIdentityRegistry.find(url),
        trustAttestedGoogleVideo: Boolean = true
    ): StreamProbeVerdict {
        if (url.isBlank() || !streamStillFresh(url) || !isDirectAudioUrl(url)) return StreamProbeVerdict.Rejected
        if (SabrStreamSpec.isSabrUri(url)) {
            return if (SabrStreamSpec.parse(url) != null) StreamProbeVerdict.Confirmed else StreamProbeVerdict.Rejected
        }
        if (
            trustAttestedGoogleVideo &&
            YoutubeStreamCapability.isTrustedGoogleVideoMedia(url) &&
            url.containsQueryParameter("pot")
        ) return StreamProbeVerdict.Confirmed
        val probeScope = streamProbeScope()
        recentStreamProbes.recall(url, probeScope)?.let {
            PlaybackStartTimeline.shared.mark("probe.cached.${it.name}")
            return it
        }
        PlaybackStartTimeline.shared.mark("probe.start")
        val requestBuilder = Request.Builder()
            .url(url)
            .get()
            .header("Range", streamProbeRange(url))
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
        val headers = identity?.mediaRequestHeaders().orEmpty()
        if (headers.isEmpty()) {
            requestBuilder.header("User-Agent", effectiveProfiles().firstOrNull()?.userAgent ?: profiles.first().userAgent)
        } else {
            headers.forEach { (name, value) -> requestBuilder.header(name, value) }
        }
        val request = requestBuilder.build()
        val verdict = try {
            currentStreamProbeClient().newCall(request).await().use { response ->
                val contentType = response.header("Content-Type").orEmpty()
                val headerVerdict = classifyStreamProbeResponse(response.code, contentType, sampleBytes = 1)
                if (headerVerdict.playable) {
                    classifyStreamProbeResponse(response.code, contentType, response.peekBody(32L).bytes().size)
                } else {
                    headerVerdict
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            streamProbeFailureVerdict(error)
        }
        currentCoroutineContext().ensureActive()
        PlaybackStartTimeline.shared.mark("probe.${verdict.name}")
        recentStreamProbes.remember(url, verdict, probeScope)
        return verdict
    }

    private fun streamProbeScope(): String = "${resolverGeneration.get()}:${activeNetworkKey()}"

    private fun streamClientScope(visitorData: String): String = "${streamProbeScope()}:${visitorIdentity(visitorData)}"

    private fun activeNetworkKey(): String {
        val network = runCatching { connectivityManager?.activeNetwork?.networkHandle }.getOrNull() ?: 0L
        return "${LevyraNetworkConfiguration.generation}:$network"
    }

    private fun currentStreamProbeClient(): OkHttpClient {
        val generation = LevyraNetworkConfiguration.generation
        streamProbeClient?.takeIf { streamProbeClientGeneration == generation }?.let { return it }
        return synchronized(streamProbeClientLock) {
            streamProbeClient?.takeIf { streamProbeClientGeneration == generation } ?: LevyraHttpClientFactory
                .streaming(context)
                .newBuilder()
                .connectTimeout(450, TimeUnit.MILLISECONDS)
                .readTimeout(800, TimeUnit.MILLISECONDS)
                .writeTimeout(350, TimeUnit.MILLISECONDS)
                .callTimeout(950, TimeUnit.MILLISECONDS)
                .build()
                .also {
                    streamProbeClient = it
                    streamProbeClientGeneration = generation
                }
        }
    }

    private fun expiresAtFor(url: String): Long {
        val now = System.currentTimeMillis()
        val fromUrl = expireSeconds(url)?.times(1000L)?.minus(4L * 60L * 1000L)
        val fallback = now + fallbackTtlMs
        val capped = now + maxTtlMs
        return when {
            fromUrl == null -> fallback
            fromUrl <= now -> now
            else -> minOf(fromUrl, capped)
        }
    }

    private fun expireSeconds(url: String): Long? {
        return expireParameterRegex.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
    }

    private fun cacheKey(
        track: Track,
        isVideoMode: Boolean = false,
        audioQuality: String = selectedAudioQuality
    ): String {
        val base = PlaybackSourceIdentity.canonicalKey(track)
        val quality = normalizeAudioQuality(audioQuality).lowercase()
        val lang = selectedPreferredAudioLanguage.ifBlank { "default" }
        return if (isVideoMode) {
            val videoQuality = userPreferences.videoQualityTarget().storageValue
            "${base}_video_${quality}_lang_${lang}_quality_$videoQuality"
        } else {
            "${base}_audio_${quality}_lang_$lang"
        }
    }

    private suspend fun resolveWithInnerTube(
        track: Track,
        profile: ClientProfile,
        isVideoMode: Boolean = false,
        preferMp4Audio: Boolean = false,
        audioQuality: String = selectedAudioQuality
    ): DirectStream {
        if (!streamingCapabilityAllows(profile.clientName)) {
            throw YoutubePlayerRequestException(
                null,
                "Client ${profile.clientName} non abilitato alla capability streaming"
            )
        }
        val startedAt = System.nanoTime()
        val mode = if (isVideoMode) "video" else if (preferMp4Audio) "offline" else "audio"
        val diagnosticMode = if (isVideoMode) RuntimeSignal.MODE_VIDEO else RuntimeSignal.MODE_AUDIO
        var diagnosticAttempt = 1
        val rateLimitScope = activeNetworkKey()
        youtubeRateLimit.remainingMs(rateLimitScope).takeIf { it > 0L }?.let { remainingMs ->
            throw YoutubePlayerRequestException(429, "HTTP 429 cooldown ${remainingMs}ms", retryAfter = null)
        }
        RuntimeHooks.hot(RuntimeSignal.HOT_RESOLVER_ATTEMPT)
        val identityRetries = IdentityRetries()
        suspend fun resolveWithAcceptedIdentity() = identityRetries.run(::identityReplaced) {
            resolveWithInnerTubeOnce(track, profile, isVideoMode, preferMp4Audio, audioQuality)
        }
        return resilienceEngine.traced(profile.label, mode, DirectStream::source) {
            try {
                val firstAttempt = runCatchingPreservingCancellation { resolveWithAcceptedIdentity() }
                val stream = firstAttempt.getOrElse { firstError ->
                    if (!playbackSecurity.rotateIfNeeded(firstError)) throw firstError
                    diagnosticAttempt = 2
                    RuntimeHooks.hot(RuntimeSignal.HOT_FALLBACK)
                    resolveWithAcceptedIdentity()
                }
                rememberClientIdentity(stream.manifest)
                playbackSecurity.resetFailureState()
                youtubeRateLimit.onSuccess(rateLimitScope)
                val latency = elapsedMs(startedAt)
                recordClientSuccess(profile, latency)
                RuntimeHooks.resolver(
                    mode = diagnosticMode,
                    strategy = -1,
                    client = profiles.indexOf(profile),
                    attempt = diagnosticAttempt,
                    latencyMs = latency,
                    outcome = RuntimeSignal.OUTCOME_SUCCESS,
                    failure = -1,
                    manifest = stream.manifest
                )
                stream
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                currentCoroutineContext().ensureActive()
                noteRateLimit(error, rateLimitScope)
                val latency = elapsedMs(startedAt)
                val failureKind = classifyPlaybackFailureReason(error.message.orEmpty())
                RuntimeHooks.resolver(
                    mode = diagnosticMode,
                    strategy = -1,
                    client = profiles.indexOf(profile),
                    attempt = diagnosticAttempt,
                    latencyMs = latency,
                    outcome = if (failureKind == PlaybackFailureKind.Timeout) RuntimeSignal.OUTCOME_TIMEOUT else RuntimeSignal.OUTCOME_FAILURE,
                    failure = failureKind.ordinal
                )
                if (hasValidatedInternet()) {
                    recordClientFailure(profile, latency, error)
                } else {
                    clearTransientClientPenalties()
                    Timber.d(error, "resolver skipped client penalty while offline")
                }
                throw error
            }
        }
    }

    private fun noteRateLimit(error: Throwable, scope: String) {
        if (error is YoutubePlayerRequestException && error.httpCode == 429 && scope == activeNetworkKey()) {
            youtubeRateLimit.onRateLimited(error.retryAfter, scope)
        }
    }

    private suspend fun identityReplaced(error: YoutubePlayerRequestException): Boolean =
        error.tokenReplaced || error.refusedVisitor?.let { playbackSecurity.awaitVisitorReplacement(it) } == true

    private fun rejectBotCheck(profile: ClientProfile, playability: JSONObject?, visitorData: String) {
        if (!profile.usesDirectVisitor || !YoutubeClientFailureAttribution.isBotCheck(playability)) return
        val replaceable = playbackSecurity.replaceBlockedVisitor(visitorData)
        throw YoutubePlayerRequestException(
            null,
            "Sign in to confirm you're not a bot",
            YoutubeClientFailureScope.NOT_ATTRIBUTABLE.takeIf { replaceable },
            refusedVisitor = visitorData
        )
    }

    private suspend fun resolveWithInnerTubeOnce(
        track: Track,
        profile: ClientProfile,
        isVideoMode: Boolean,
        preferMp4Audio: Boolean,
        audioQuality: String
    ): DirectStream = withContext(Dispatchers.IO) {
        val resolutionStartedAtMs = System.currentTimeMillis()
        val sourceVideoId = PlaybackSourceIdentity.sourceVideoId(track)
            .takeIf(youtubeVideoIdRegex::matches)
            ?: throw YoutubePlayerRequestException(null, "Identità video YouTube assente o non valida")
        val sourceVideoUrl = "https://www.youtube.com/watch?v=$sourceVideoId"
        val session = when {
            profile.requiresPoToken -> playbackSecurity.currentSession()
            profile.usesDirectVisitor -> playbackSecurity.directSession()
            else -> playbackSecurity.cachedSession()
        }
        val poTokens = if (profile.requiresPoToken) playbackSecurity.poTokensForPlayback(sourceVideoId, session) else null
        val signatureTimestamp = if (profile.clientName.startsWith("WEB")) {
            runCatchingPreservingCancellation {
                YoutubeJavaScriptPlayerManager.getSignatureTimestamp(sourceVideoId)
            }.getOrNull()
        } else {
            null
        }
        val endpointHost = if (profile.clientName == "ANDROID_VR") {
            "https://youtubei.googleapis.com"
        } else {
            "https://www.youtube.com"
        }
        val endpoint = "$endpointHost/youtubei/v1/player?key=$apiKey&prettyPrint=false"
        val body = buildPlayerBody(
            videoId = sourceVideoId,
            profile = profile,
            visitorData = session.visitorData,
            playerPoToken = poTokens?.playerToken,
            signatureTimestamp = signatureTimestamp
        ).toString()
        val requestBuilder = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Origin", if (profile.clientName == "WEB_REMIX") "https://music.youtube.com" else "https://www.youtube.com")
            .header("Referer", if (profile.clientName == "WEB_EMBEDDED_PLAYER") "https://www.youtube.com/embed/$sourceVideoId" else sourceVideoUrl)
            .header("User-Agent", playerUserAgent(profile))
            .header("X-Youtube-Client-Name", profile.clientHeaderName)
            .header("X-Youtube-Client-Version", profile.clientVersion)
        session.visitorData.takeIf { it.isNotBlank() }?.let {
            requestBuilder.header("X-Goog-Visitor-Id", it)
        }
        if (profile.clientName == "ANDROID_VR") {
            requestBuilder.header("X-Goog-Api-Format-Version", "2")
        }
        val request = YoutubeClientIdentityInterceptor.normalize(
            GoogleApiKeyHeaders.applyTo(requestBuilder, context).build()
        )
        val clientIdentity = streamClientIdentity(profile, request, sourceVideoId)
        fun currentProvenance(): PlaybackStreamProvenance = innerTubeProvenance(
            profile = profile,
            request = request,
            sourceVideoId = sourceVideoId,
            session = session,
            poTokens = poTokens,
            resolutionStartedAtMs = resolutionStartedAtMs
        )

        PlaybackStartTimeline.shared.mark("innertube.${profile.clientName}.request")
        youtubeHttpClient.newCall(request).await().use responseUse@{ response ->
            val responseText = response.body.string()
            PlaybackStartTimeline.shared.mark("innertube.${profile.clientName}.body")
            if (!response.isSuccessful) {
                throw YoutubePlayerRequestException(response.code, "HTTP ${response.code}", retryAfter = response.header("Retry-After"))
            }
            val root = JSONObject(responseText)
            root.optJSONObject("responseContext")
                ?.optString("visitorData")
                ?.takeIf { it.isNotBlank() }
                ?.let { playbackSecurity.observeVisitorData(it, session.visitorData) }
            rejectBotCheck(profile, root.optJSONObject("playabilityStatus"), session.visitorData)
            val playability = root.optJSONObject("playabilityStatus")
            val status = playability?.optString("status").orEmpty()
            if (status.isNotBlank() && status != "OK") {
                val reason = YoutubeClientFailureAttribution.playabilityReason(playability)
                val subreason = playability?.optJSONObject("errorScreen")?.toString().orEmpty()
                throw YoutubePlayerRequestException(
                    null,
                    reason.ifBlank { subreason.ifBlank { status } },
                    YoutubeClientFailureAttribution.playabilityScope(playability)
                )
            }
            val streamingData = root.optJSONObject("streamingData")
                ?: throw YoutubePlayerRequestException(null, "Nessun blocco streamingData",
                    noPlayableStream = status == "OK")
            val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
            val muxedFormats = streamingData.optJSONArray("formats") ?: JSONArray()
            val audioConfig = root.optJSONObject("playerConfig")?.optJSONObject("audioConfig")
            val loudnessDb = audioConfig?.finiteFloat("loudnessDb")
            val perceptualLoudnessDb = audioConfig?.finiteFloat("perceptualLoudnessDb")
            val sabrDelivery = if (preferMp4Audio) {
                null
            } else {
                sabrDeliveryContext(root, streamingData, profile)
            }
            val sabrCandidates = if (sabrDelivery == null) emptyList() else sabrFormatCandidates(adaptiveFormats)

            val audioCandidates = buildList {
                for (i in 0 until adaptiveFormats.length()) {
                    val format = adaptiveFormats.optJSONObject(i) ?: continue
                    val mime = format.optString("mimeType")
                    if (!mime.startsWith("audio/", true)) continue
                    if (preferMp4Audio && !isMp4OfflineAudioCandidate(mime, format.optString("url"))) continue
                    val itag = format.optInt("itag", 0)
                    val bitrate = format.optInt("bitrate", 0)
                    val formatAudioQuality = format.optString("audioQuality")
                    val meta = AudioLanguageIntelligence.parseFromFormat(format, preferredLanguage = selectedPreferredAudioLanguage)
                    add(
                        Triple(
                            format,
                            strictAudioSelectionScore(
                                meta.tier,
                                scoreAudioFormat(mime, itag, bitrate, formatAudioQuality, preferMp4Audio, audioQuality),
                                meta.tieBreakerBonus
                            ),
                            formatLabel(mime, itag, bitrate, formatAudioQuality)
                        )
                    )
                }
            }.sortedByDescending { it.second }

            var visitorBlocked = false
            var tokenReplaced = false
            var audioConfirmed = false
            val bestAudio = firstPlayableAudio(
                candidates = audioCandidates,
                stopAtFirstFailure = isVideoMode,
                urlOf = { (format) ->
                    format.resolveFormatUrl(
                        videoId = sourceVideoId,
                        streamingPoToken = poTokens?.streamingToken,
                        transformThrottling = profile.clientName.startsWith("WEB")
                    ).takeIf { !isPlaybackUrlBlocked(it) && streamStillFresh(it) }
                },
                probe = { url ->
                    if (preferMp4Audio) {
                        StreamProbeVerdict.Confirmed
                    } else {
                        probeClientAudio(url, clientIdentity, session.visitorData, sourceVideoId).also { verdict ->
                            audioConfirmed = verdict == StreamProbeVerdict.Confirmed
                            if (verdict == StreamProbeVerdict.Forbidden && profile.usesDirectVisitor) {
                                visitorBlocked = playbackSecurity.replaceBlockedVisitor(session.visitorData)
                            }
                            if (verdict == StreamProbeVerdict.Forbidden && poTokens != null) {
                                tokenReplaced = playbackSecurity.replaceRefusedToken(poTokens)
                            }
                        }
                    }
                }
            )
            val bestAudioUrl = bestAudio?.second.orEmpty()
            val bestAudioLabel = bestAudio?.first?.third.orEmpty()
            val bestAudioFormat = bestAudio?.first?.first

            if (isVideoMode) {
                val videoOnlyCandidates = buildList {
                    for (i in 0 until adaptiveFormats.length()) {
                        val format = adaptiveFormats.optJSONObject(i) ?: continue
                        val mime = format.optString("mimeType")
                        val url = format.resolveFormatUrl(sourceVideoId, poTokens?.streamingToken, profile.clientName.startsWith("WEB"))
                        if (!mime.startsWith("video/", true) || url.isBlank()) continue
                        add(
                            LevyraVideoCandidate(
                                url = url,
                                mimeType = mime.substringBefore(';'),
                                codec = codecFromMimeType(mime),
                                width = format.optInt("width", 0),
                                height = format.optInt("height", 0),
                                fps = format.optInt("fps", 0),
                                bitrate = format.optInt("bitrate", 0),
                                itag = format.optInt("itag", 0),
                                muxed = false,
                                label = "adaptive"
                            )
                        )
                    }
                }
                val muxedCandidates = buildList {
                    for (i in 0 until muxedFormats.length()) {
                        val format = muxedFormats.optJSONObject(i) ?: continue
                        val mime = format.optString("mimeType")
                        val url = format.resolveFormatUrl(sourceVideoId, poTokens?.streamingToken, profile.clientName.startsWith("WEB"))
                        if (!mime.startsWith("video/", true) || url.isBlank()) continue
                        add(
                            LevyraVideoCandidate(
                                url = url,
                                mimeType = mime.substringBefore(';'),
                                codec = codecFromMimeType(mime),
                                width = format.optInt("width", 0),
                                height = format.optInt("height", 0),
                                fps = format.optInt("fps", 0),
                                bitrate = format.optInt("bitrate", 0),
                                itag = format.optInt("itag", 0),
                                muxed = true,
                                label = "muxed"
                            )
                        )
                    }
                }
                val selection = selectPlayableVideo(
                    muxedCandidates = muxedCandidates,
                    videoOnlyCandidates = videoOnlyCandidates,
                    hasSeparateAudio = bestAudioUrl.isNotBlank(),
                    separateAudioConfirmed = audioConfirmed,
                    identity = clientIdentity
                )
                val hls = if (selection == null) {
                    streamingData.optString("hlsManifestUrl")
                        .takeIf { it.isNotBlank() }
                        ?.let { it.finalizeStreamingUrl(sourceVideoId, poTokens?.streamingToken, profile.clientName.startsWith("WEB")) }
                        ?.let { hlsVideoPlayback(it) }
                } else {
                    null
                }
                val details = root.optJSONObject("videoDetails")
                val duration = details?.optString("lengthSeconds")?.toLongOrNull()?.times(1000L) ?: 0L
                val thumbnail = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.bestThumbnail().orEmpty()
                val videoSubtitleTracks = videoSubtitleTracks(root)
                val sabrVideoStreams = sabrVideoDescriptors(sabrDelivery, sabrCandidates, duration, audioQuality)
                val sabrAudioStreams = sabrAudioDescriptors(sabrDelivery, sabrCandidates, duration, audioQuality)
                return@responseUse when {
                    selection?.candidate?.muxed == true -> {
                        val manifest = buildManifest(
                            sourceVideoId = sourceVideoId,
                            provider = "YouTube ${profile.label}",
                            durationMs = duration,
                            selectedAudioUrl = selection.candidate.url,
                            selectedVideoUrl = "",
                            streams = videoLadderDescriptors(
                                muxedCandidates = muxedCandidates,
                                videoOnlyCandidates = videoOnlyCandidates,
                                bestAudioFormat = bestAudioFormat,
                                bestAudioUrl = bestAudioUrl,
                                selectedVideoCandidate = selection.candidate,
                                sabrAudioStreams = emptyList(),
                                sabrVideoStreams = emptyList()
                            ),
                            loudness = PlaybackLoudness(loudnessDb, perceptualLoudnessDb),
                            provenance = currentProvenance()
                        )
                        DirectStream(
                            url = selection.candidate.url,
                            videoUrl = "",
                            durationMs = duration,
                            thumbnailUrl = thumbnail,
                            source = "YouTube ${profile.label} · ${selection.reason}",
                            manifest = manifest,
                            loudnessDb = loudnessDb,
                            perceptualLoudnessDb = perceptualLoudnessDb,
                            videoSubtitleTracks = videoSubtitleTracks
                        )
                    }
                    selection != null && bestAudioUrl.isNotBlank() -> {
                        val manifest = buildManifest(
                            sourceVideoId = sourceVideoId,
                            provider = "YouTube ${profile.label}",
                            durationMs = duration,
                            selectedAudioUrl = bestAudioUrl,
                            selectedVideoUrl = selection.candidate.url,
                            streams = videoLadderDescriptors(
                                muxedCandidates = muxedCandidates,
                                videoOnlyCandidates = videoOnlyCandidates,
                                bestAudioFormat = bestAudioFormat,
                                bestAudioUrl = bestAudioUrl,
                                selectedVideoCandidate = selection.candidate,
                                sabrAudioStreams = sabrAudioStreams,
                                sabrVideoStreams = sabrVideoStreams
                            ),
                            loudness = PlaybackLoudness(loudnessDb, perceptualLoudnessDb),
                            provenance = currentProvenance()
                        )
                        DirectStream(
                            url = bestAudioUrl,
                            videoUrl = selection.candidate.url,
                            durationMs = duration,
                            thumbnailUrl = thumbnail,
                            source = "YouTube ${profile.label} · ${selection.reason}",
                            manifest = manifest,
                            loudnessDb = loudnessDb,
                            perceptualLoudnessDb = perceptualLoudnessDb,
                            videoSubtitleTracks = videoSubtitleTracks
                        )
                    }
                    hls != null -> {
                        val manifest = buildManifest(
                            sourceVideoId = sourceVideoId,
                            provider = "YouTube HLS ${profile.label}",
                            durationMs = duration,
                            selectedAudioUrl = hls.url,
                            selectedVideoUrl = hls.videoUrl,
                            streams = hls.streams,
                            loudness = PlaybackLoudness(loudnessDb, perceptualLoudnessDb),
                            provenance = currentProvenance()
                        )
                        DirectStream(
                            url = hls.url,
                            videoUrl = hls.videoUrl,
                            durationMs = duration,
                            thumbnailUrl = thumbnail,
                            source = "YouTube HLS ${profile.label}",
                            manifest = manifest,
                            loudnessDb = loudnessDb,
                            perceptualLoudnessDb = perceptualLoudnessDb,
                            videoSubtitleTracks = videoSubtitleTracks
                        )
                    }
                    sabrVideoStreams.isNotEmpty() && sabrAudioStreams.isNotEmpty() -> {
                        val sabrAudio = sabrAudioStreams.first()
                        val sabrVideo = sabrVideoStreams.first()
                        val manifest = buildManifest(
                            sourceVideoId = sourceVideoId,
                            provider = "YouTube SABR ${profile.label}",
                            durationMs = duration,
                            selectedAudioUrl = sabrAudio.url,
                            selectedVideoUrl = sabrVideo.url,
                            streams = sabrAudioStreams + sabrVideoStreams,
                            loudness = PlaybackLoudness(loudnessDb, perceptualLoudnessDb),
                            provenance = currentProvenance()
                        )
                        DirectStream(
                            url = sabrAudio.url,
                            videoUrl = sabrVideo.url,
                            durationMs = duration,
                            thumbnailUrl = thumbnail,
                            source = "YouTube SABR ${profile.label}",
                            manifest = manifest,
                            loudnessDb = loudnessDb,
                            perceptualLoudnessDb = perceptualLoudnessDb,
                            videoSubtitleTracks = videoSubtitleTracks
                        )
                    }
                    else -> {
                        Timber.w(
                            "InnerTube video unresolved client=%s shape=%s",
                            profile.clientName,
                            YoutubeStreamingDataShape.of(streamingData)
                        )
                        throw YoutubePlayerRequestException(
                            null,
                            "Nessuno stream video compatibile disponibile",
                            YoutubeClientFailureScope.NOT_ATTRIBUTABLE.takeIf { visitorBlocked },
                            refusedVisitor = session.visitorData.takeIf { visitorBlocked },
                            tokenReplaced = tokenReplaced
                        )
                    }
                }
            }

            val details = root.optJSONObject("videoDetails")
            val duration = details?.optString("lengthSeconds")?.toLongOrNull()?.times(1000L) ?: 0L
            val sabrAudioStreams = sabrAudioDescriptors(sabrDelivery, sabrCandidates, duration, audioQuality)
            if (bestAudioUrl.isBlank() && (sabrAudioStreams.isEmpty() || visitorBlocked || tokenReplaced)) {
                Timber.w(
                    "InnerTube audio unresolved client=%s shape=%s sabrContext=%s",
                    profile.clientName,
                    YoutubeStreamingDataShape.of(streamingData),
                    sabrDelivery != null
                )
                throw YoutubePlayerRequestException(null, "URL streaming assente",
                    YoutubeClientFailureScope.NOT_ATTRIBUTABLE.takeIf { visitorBlocked },
                    noPlayableStream = status == "OK" && audioCandidates.isEmpty() && sabrCandidates.isEmpty()
                        && streamingData.optString("hlsManifestUrl").isBlank()
                        && streamingData.optString("dashManifestUrl").isBlank(),
                    refusedVisitor = session.visitorData.takeIf { visitorBlocked },
                    tokenReplaced = tokenReplaced)
            }
            val thumbnail = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.bestThumbnail().orEmpty()
            val directAudioStreams = if (bestAudioUrl.isBlank()) {
                emptyList()
            } else {
                listOf(innerTubeAudioDescriptor(bestAudioFormat, bestAudioUrl, true))
            }
            val selectedAudioUrl = bestAudioUrl.ifBlank { sabrAudioStreams.first().url }
            val sabrSelected = selectedAudioUrl != bestAudioUrl
            val manifest = buildManifest(
                sourceVideoId = sourceVideoId,
                provider = if (sabrSelected) "YouTube SABR ${profile.label}" else "YouTube ${profile.label}",
                durationMs = duration,
                selectedAudioUrl = selectedAudioUrl,
                selectedVideoUrl = "",
                streams = directAudioStreams + sabrAudioStreams,
                loudness = PlaybackLoudness(loudnessDb, perceptualLoudnessDb),
                provenance = currentProvenance()
            )
            DirectStream(
                url = selectedAudioUrl,
                videoUrl = "",
                durationMs = duration,
                thumbnailUrl = thumbnail,
                source = if (sabrSelected) {
                    "YouTube SABR ${profile.label}"
                } else {
                    "YouTube ${profile.label}${bestAudioLabel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}"
                },
                manifest = manifest,
                loudnessDb = loudnessDb,
                perceptualLoudnessDb = perceptualLoudnessDb
            )
        }
    }

    private fun prefersHighestAudioBitrate(audioQuality: String): Boolean =
        !normalizeAudioQuality(audioQuality).equals("Low", ignoreCase = true)

    private fun sabrDeliveryContext(
        root: JSONObject,
        streamingData: JSONObject,
        profile: ClientProfile
    ): SabrDeliveryContext? {
        val endpoint = streamingData.optString("serverAbrStreamingUrl").takeIf { it.isNotBlank() } ?: return null
        val rawConfig = root.optJSONObject("playerConfig")
            ?.optJSONObject("mediaCommonConfig")
            ?.optJSONObject("mediaUstreamerRequestConfig")
            ?.optString("videoPlaybackUstreamerConfig")
            .orEmpty()
        val config = decodeSabrUstreamerConfig(rawConfig) ?: return null
        val clientName = profile.clientHeaderName.toIntOrNull() ?: return null
        return SabrDeliveryContext(
            endpointUrl = endpoint,
            ustreamerConfig = config,
            clientName = clientName,
            clientVersion = profile.clientVersion,
            userAgent = playerUserAgent(profile),
            expiresAtMs = expiresAtFor(endpoint)
        )
    }

    private fun sabrFormatCandidates(adaptiveFormats: JSONArray): List<SabrFormatCandidate> = buildList {
        for (index in 0 until adaptiveFormats.length()) {
            val format = adaptiveFormats.optJSONObject(index) ?: continue
            val mime = format.optString("mimeType")
            if (mime.isBlank()) continue
            val isAudio = mime.startsWith("audio/", ignoreCase = true)
            val meta = if (isAudio) {
                AudioLanguageIntelligence.parseFromFormat(format, preferredLanguage = selectedPreferredAudioLanguage)
            } else null
            add(
                SabrFormatCandidate(
                    itag = format.optInt("itag", 0),
                    lastModified = format.optString("lastModified").toLongOrNull() ?: 0L,
                    mimeType = mime,
                    contentLength = meta?.contentLength?.takeIf { it > 0L } ?: (format.optString("contentLength").toLongOrNull() ?: 0L),
                    bitrate = format.optInt("bitrate", 0),
                    averageBitrate = format.optInt("averageBitrate", 0),
                    sampleRate = format.optString("audioSampleRate").toIntOrNull() ?: 0,
                    width = format.optInt("width", 0),
                    height = format.optInt("height", 0),
                    fps = format.optInt("fps", 0),
                    qualityLabel = format.optString("qualityLabel"),
                    xtags = meta?.xtags ?: format.optString("xtags"),
                    audioTrackType = when {
                        meta?.isExplicitOriginal == true -> AudioTrackType.ORIGINAL
                        meta?.isDescriptive == true -> AudioTrackType.DESCRIPTIVE
                        meta?.kind == AudioTrackKind.SECONDARY -> AudioTrackType.SECONDARY
                        meta?.kind == AudioTrackKind.HUMAN_DUB -> AudioTrackType.DUBBED
                        else -> null
                    },
                    audioLocale = meta?.language,
                    isAutoGeneratedAudio = meta?.isAutoDubbed ?: false,
                    isOriginalAudio = meta?.isExplicitOriginal ?: false,
                    audioTier = meta?.tier ?: 0,
                    tieBreakerBonus = meta?.tieBreakerBonus ?: 0
                )
            )
        }
    }

    private fun sabrAudioDescriptors(
        delivery: SabrDeliveryContext?,
        candidates: List<SabrFormatCandidate>,
        durationMs: Long,
        audioQuality: String
    ): List<PlaybackStreamDescriptor> {
        if (delivery == null) return emptyList()
        return orderSabrAudioCandidates(
            candidates,
            preferHighestBitrate = prefersHighestAudioBitrate(audioQuality)
        )
            .asSequence()
            .mapNotNull { candidate ->
                buildSabrStreamDescriptor(
                    endpointUrl = delivery.endpointUrl,
                    ustreamerConfig = delivery.ustreamerConfig,
                    candidate = candidate,
                    companionAudio = null,
                    durationMs = durationMs,
                    clientName = delivery.clientName,
                    clientVersion = delivery.clientVersion,
                    userAgent = delivery.userAgent,
                    expiresAtMs = delivery.expiresAtMs
                )
            }
            .filterNot { isPlaybackUrlBlocked(it.url) }
            .take(MAX_SABR_CANDIDATES)
            .toList()
    }

    private fun sabrVideoDescriptors(
        delivery: SabrDeliveryContext?,
        candidates: List<SabrFormatCandidate>,
        durationMs: Long,
        audioQuality: String
    ): List<PlaybackStreamDescriptor> {
        if (delivery == null) return emptyList()
        val companionAudio = orderSabrAudioCandidates(
            candidates,
            preferHighestBitrate = prefersHighestAudioBitrate(audioQuality)
        ).firstOrNull() ?: return emptyList()
        return orderSabrVideoCandidates(candidates, videoSelector.targetHeight())
            .asSequence()
            .mapNotNull { candidate ->
                buildSabrStreamDescriptor(
                    endpointUrl = delivery.endpointUrl,
                    ustreamerConfig = delivery.ustreamerConfig,
                    candidate = candidate,
                    companionAudio = companionAudio,
                    durationMs = durationMs,
                    clientName = delivery.clientName,
                    clientVersion = delivery.clientVersion,
                    userAgent = delivery.userAgent,
                    expiresAtMs = delivery.expiresAtMs
                )
            }
            .filterNot { isPlaybackUrlBlocked(it.url) }
            .take(MAX_SABR_CANDIDATES)
            .toList()
    }

    private fun selectAudioStream(
        streams: List<AudioStream>,
        preferMp4Audio: Boolean,
        audioQuality: String = selectedAudioQuality
    ): AudioStream? {
        val direct = streams.filter {
            it.isUrl &&
                it.content.isNotBlank() &&
                !isPlaybackUrlBlocked(it.content) &&
                isDirectAudioUrl(it.content)
        }
        val playable = direct.filter { streamStillFresh(it.content) }.ifEmpty { direct }
        val compatible = if (preferMp4Audio) playable.filter(::isMp4AudioStream) else playable
        return compatible.maxByOrNull { scoreExtractorAudio(it, preferMp4Audio, audioQuality) }
    }

    private fun scoreExtractorAudio(stream: AudioStream, preferMp4Audio: Boolean, audioQuality: String): Int {
        val formatName = stream.getFormat()?.name.orEmpty()
        val content = stream.content
        val mime = "$formatName $content"
        val meta = AudioLanguageIntelligence.parseFromExtractor(stream, selectedPreferredAudioLanguage)
        return strictAudioSelectionScore(
            meta.tier,
            scoreAudioFormat(mime, stream.formatId, stream.averageBitrate, "", preferMp4Audio, audioQuality),
            meta.tieBreakerBonus
        )
    }

    private fun isMp4AudioStream(stream: AudioStream): Boolean {
        val formatName = stream.getFormat()?.name.orEmpty()
        return isMp4OfflineAudioCandidate(formatName, stream.content)
    }

    private suspend fun isVerifiedHlsManifest(url: String): Boolean =
        readHlsManifest(url, HLS_SIGNATURE_BYTES) != null

    private suspend fun hlsVideoPlayback(url: String): HlsVideoPlayback? {
        if (isPlaybackUrlBlocked(url)) return null
        val master = readHlsManifest(url, MAX_HLS_MANIFEST_BYTES) ?: return null
        val unsplit = HlsVideoPlayback(url, "", listOf(hlsDescriptor(url)))
        val split = parseHlsVideoManifest(master, selectedPreferredAudioLanguage) ?: return unsplit
        val selected = split.takeUnless { isPlaybackUrlBlocked(it.audioUrl) }?.let {
            videoSelector.select(emptyList(), it.videoCandidates, hasSeparateAudio = true, blocked = ::isPlaybackUrlBlocked)
        }?.candidate ?: return unsplit.takeUnless { split.hasBlockedStream(::isPlaybackUrlBlocked) }
        val audio = PlaybackStreamDescriptor(
            url = split.audioUrl,
            kind = PlaybackStreamKind.AUDIO,
            deliveryMethod = PlaybackDeliveryMethod.HLS,
            container = "m3u8",
            mimeType = "application/x-mpegURL",
            expiresAtMs = expiresAtFor(split.audioUrl),
            selected = true
        )
        return HlsVideoPlayback(
            url = split.audioUrl,
            videoUrl = selected.url,
            streams = listOf(audio) + split.videoCandidates
                .filterNot { isPlaybackUrlBlocked(it.url) }
                .map { videoDescriptor(it, it.url == selected.url) }
        )
    }

    private suspend fun readHlsManifest(url: String, maxBytes: Long): String? {
        if (url.isBlank() || !isHlsManifestUrl(url)) return null
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/vnd.apple.mpegurl,application/x-mpegURL,*/*")
            .header("User-Agent", profiles.first().userAgent)
            .header("Range", "bytes=0-${maxBytes - 1}")
            .build()
        val manifest = runCatchingPreservingCancellation {
            youtubeHttpClient.newCall(request).await().use { response ->
                if (!response.isSuccessful) return@use null
                response.peekBody(maxBytes).string()
                    .trimStart('\uFEFF', ' ', '\n', '\r', '\t')
                    .takeIf { it.startsWith("#EXTM3U") }
            }
        }.getOrNull()
        currentCoroutineContext().ensureActive()
        return manifest
    }

    private suspend fun resolveWithLevyraExtractor(
        track: Track,
        preferMp4Audio: Boolean = false,
        audioQuality: String = selectedAudioQuality
    ): Track {
        NewPipeRuntime.ensure()
        val sourceVideoId = PlaybackSourceIdentity.sourceVideoId(track)
            .takeIf(youtubeVideoIdRegex::matches)
            ?: throw IllegalStateException("Identità video YouTube assente o non valida")
        val sourceVideoUrl = "https://www.youtube.com/watch?v=$sourceVideoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, sourceVideoUrl)
        currentCoroutineContext().ensureActive()
        recordSyntheticDisclosure(track, info)
        val completeAudioStreams = info.audioStreams.filter {
            it.isUrl &&
                it.content.isNotBlank() &&
                YoutubeStreamCapability.servesCompleteStream(it.content) &&
                !isPlaybackUrlBlocked(it.content) &&
                streamStillFresh(it.content)
        }
        val audio = selectAudioStream(completeAudioStreams, preferMp4Audio, audioQuality)
        val muxedAudioSource = if (audio == null) {
            info.videoStreams.firstOrNull {
                it.isUrl &&
                    it.content.isNotBlank() &&
                    YoutubeStreamCapability.servesCompleteStream(it.content) &&
                    !isPlaybackUrlBlocked(it.content) &&
                    streamStillFresh(it.content) &&
                    (!preferMp4Audio || isMuxedMp4ExportUrl(it.content))
            }
        } else {
            null
        }
        val hlsUrl = if (audio == null && muxedAudioSource == null && !preferMp4Audio) {
            info.hlsUrl.takeIf { isVerifiedHlsManifest(it) }
        } else {
            null
        }
        val url = audio?.content ?: muxedAudioSource?.content ?: hlsUrl
            ?: throw IllegalStateException("LevyraExtractor non ha restituito stream audio diretti o HLS per ${track.title}")
        val bestThumb = info.thumbnails.maxByOrNull { image ->
            image.width.coerceAtLeast(0) * image.height.coerceAtLeast(0)
        }?.url.orEmpty()
        val label = audio?.let { streamLabel(it) }.orEmpty()
        val metadataTrack = track.withYoutubeSongMetadata(info.songMetadata)
        val artworkSafe = LevyraPersonalOrbit.preferAlbumArtwork(
            primary = metadataTrack,
            donor = metadataTrack.copy(thumbnailUrl = bestThumb, largeThumbnailUrl = bestThumb)
        )
        val durationMs = if (info.duration > 0L) info.duration * 1000L else metadataTrack.durationMs
        val provider = if (audio != null || muxedAudioSource != null) {
            LEVYRA_EXTRACTOR_PROVIDER
        } else {
            LEVYRA_EXTRACTOR_HLS_PROVIDER
        }
        val descriptors = when {
            audio != null -> completeAudioStreams
                .asSequence()
                .filter { it.content.isNotBlank() && streamStillFresh(it.content) }
                .map { audioDescriptor(it, it.content == url) }
                .toList()

            muxedAudioSource != null -> listOf(videoDescriptor(extractorVideoCandidate(muxedAudioSource), true))
            else -> listOf(hlsDescriptor(url))
        }
        val manifest = buildManifest(
            sourceVideoId = sourceVideoId,
            provider = provider,
            durationMs = durationMs,
            selectedAudioUrl = url,
            selectedVideoUrl = "",
            streams = descriptors
        )
        return artworkSafe.copy(
            streamUrl = url,
            videoStreamUrl = "",
            durationMs = durationMs,
            source = when {
                audio != null -> "LevyraExtractor${label.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}"
                muxedAudioSource != null -> LEVYRA_EXTRACTOR_PROVIDER
                else -> LEVYRA_EXTRACTOR_HLS_PROVIDER
            },
            playbackManifest = manifest
        ).withYoutubeEngagement(info.likeCount, info.viewCount).also {
            cacheYoutubeEngagement(sourceVideoId, info.likeCount, info.viewCount)
        }
    }

    private suspend fun resolveVideoWithLevyraExtractor(
        track: Track,
        audioQuality: String = selectedAudioQuality
    ): Track {
        NewPipeRuntime.ensure()
        val sourceVideoId = PlaybackSourceIdentity.sourceVideoId(track)
            .takeIf(youtubeVideoIdRegex::matches)
            ?: throw IllegalStateException("Identità video YouTube assente o non valida")
        val sourceVideoUrl = "https://www.youtube.com/watch?v=$sourceVideoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, sourceVideoUrl)
        currentCoroutineContext().ensureActive()
        recordSyntheticDisclosure(track, info)
        val bestThumb = info.thumbnails.maxByOrNull { image ->
            image.width.coerceAtLeast(0) * image.height.coerceAtLeast(0)
        }?.url.orEmpty()
        val metadataTrack = track.withYoutubeSongMetadata(info.songMetadata)
        val artworkSafe = LevyraPersonalOrbit.preferAlbumArtwork(
            primary = metadataTrack,
            donor = metadataTrack.copy(thumbnailUrl = bestThumb, largeThumbnailUrl = bestThumb)
        ).withYoutubeEngagement(info.likeCount, info.viewCount)
        cacheYoutubeEngagement(sourceVideoId, info.likeCount, info.viewCount)
        val durationMs = if (info.duration > 0L) info.duration * 1000L else metadataTrack.durationMs
        val completeAudioStreams = info.audioStreams.filter {
            it.isUrl && YoutubeStreamCapability.servesCompleteStream(it.content)
        }
        val bestAudio = firstPlayableSelection(
            select = { selectAudioStream(completeAudioStreams, preferMp4Audio = false, audioQuality = audioQuality) },
            probe = { verifyDirectAudioUrlFast(it.content, trustAttestedGoogleVideo = false) },
            block = { quarantineRejectedStream(it.content) }
        )?.content.orEmpty()
        val muxedCandidates = info.videoStreams
            .filter { it.isUrl && it.content.isNotBlank() && streamStillFresh(it.content) }
            .map(::extractorVideoCandidate)
        val videoOnlyCandidates = info.videoOnlyStreams
            .filter { it.isUrl && it.content.isNotBlank() && streamStillFresh(it.content) }
            .map(::extractorVideoCandidate)
        val selection = selectPlayableVideo(
            muxedCandidates = muxedCandidates,
            videoOnlyCandidates = videoOnlyCandidates,
            hasSeparateAudio = bestAudio.isNotBlank(),
            separateAudioConfirmed = false,
            identity = null
        )
        if (selection != null) {
            val selectedAudioUrl = if (selection.candidate.muxed) selection.candidate.url else bestAudio
            val selectedVideoUrl = if (selection.candidate.muxed) "" else selection.candidate.url
            val descriptors = buildList {
                completeAudioStreams
                    .asSequence()
                    .filter {
                        it.content.isNotBlank() &&
                            !isPlaybackUrlBlocked(it.content) &&
                            streamStillFresh(it.content)
                    }
                    .mapTo(this) { audioDescriptor(it, it.content == selectedAudioUrl) }
                playableVideoCandidates(muxedCandidates, videoOnlyCandidates, bestAudio)
                    .filterNot { isPlaybackUrlBlocked(it.url) }
                    .mapTo(this) { videoDescriptor(it, it.url == selection.candidate.url) }
            }
            val manifest = buildManifest(
                sourceVideoId = sourceVideoId,
                provider = LEVYRA_EXTRACTOR_PROVIDER,
                durationMs = durationMs,
                selectedAudioUrl = selectedAudioUrl,
                selectedVideoUrl = selectedVideoUrl,
                streams = descriptors
            )
            return artworkSafe.copy(
                streamUrl = selectedAudioUrl,
                videoStreamUrl = selectedVideoUrl,
                durationMs = durationMs,
                source = "LevyraExtractor · ${selection.reason}",
                playbackManifest = manifest,
                videoSubtitleTracks = extractorVideoSubtitleTracks(info)
            )
        }
        val hls = info.hlsUrl.takeIf { it.isNotBlank() }?.let { hlsVideoPlayback(it) }
        if (hls != null) {
            val manifest = buildManifest(
                sourceVideoId = sourceVideoId,
                provider = LEVYRA_EXTRACTOR_HLS_PROVIDER,
                durationMs = durationMs,
                selectedAudioUrl = hls.url,
                selectedVideoUrl = hls.videoUrl,
                streams = hls.streams
            )
            return artworkSafe.copy(
                streamUrl = hls.url,
                videoStreamUrl = hls.videoUrl,
                durationMs = durationMs,
                source = LEVYRA_EXTRACTOR_HLS_PROVIDER,
                playbackManifest = manifest,
                videoSubtitleTracks = extractorVideoSubtitleTracks(info)
            )
        }
        throw IllegalStateException("Nessuno stream video compatibile per ${track.title}")
    }

    private fun Track.withYoutubeEngagement(likeCount: Long, viewCount: Long): Track = copy(
        youtubeLikeCount = likeCount.takeIf { it >= 0L } ?: youtubeLikeCount,
        youtubeViewCount = viewCount.takeIf { it >= 0L } ?: youtubeViewCount
    )

    private fun cacheYoutubeEngagement(videoId: String, likeCount: Long, viewCount: Long) {
        if (videoId.isBlank()) return
        val now = System.currentTimeMillis()
        if (youtubeEngagementCache.size >= youtubeEngagementCacheMaxEntries) {
            youtubeEngagementCache.entries.removeIf { now >= it.value.expiresAtMs }
            if (youtubeEngagementCache.size >= youtubeEngagementCacheMaxEntries) {
                youtubeEngagementCache.entries
                    .minByOrNull { it.value.expiresAtMs }
                    ?.let { youtubeEngagementCache.remove(it.key, it.value) }
            }
        }
        val ttlMs = if (likeCount >= 0L || viewCount >= 0L) {
            youtubeEngagementTtlMs
        } else {
            youtubeEngagementNegativeTtlMs
        }
        youtubeEngagementCache[videoId] = CachedYoutubeEngagement(
            likeCount = likeCount,
            viewCount = viewCount,
            expiresAtMs = now + ttlMs
        )
    }

    private fun extractorVideoCandidate(stream: VideoStream): LevyraVideoCandidate {
        val format = stream.getFormat()
        val resolution = stream.getResolution()
        return LevyraVideoCandidate(
            url = stream.content,
            mimeType = format?.mimeType.orEmpty(),
            codec = stream.codec.orEmpty(),
            width = stream.width,
            height = stream.height.takeIf { it > 0 } ?: heightOf(resolution),
            fps = stream.fps,
            bitrate = stream.bitrate,
            itag = stream.itag,
            muxed = !stream.isVideoOnly(),
            label = resolution.orEmpty()
        )
    }

    private fun codecFromMimeType(mimeType: String): String {
        return mimeCodecsRegex
            .find(mimeType)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()
    }

    private fun streamClientIdentity(
        profile: ClientProfile,
        request: Request,
        sourceVideoId: String
    ): YoutubeStreamClientIdentity = YoutubeStreamClientIdentity(
        clientName = profile.clientName,
        clientHeaderName = request.header("X-Youtube-Client-Name").orEmpty().ifBlank { profile.clientHeaderName },
        clientVersion = request.header("X-Youtube-Client-Version").orEmpty().ifBlank { profile.clientVersion },
        userAgent = request.header("User-Agent").orEmpty().ifBlank { playerUserAgent(profile) },
        requiresPoToken = profile.requiresPoToken,
        videoId = sourceVideoId,
        origin = request.header("Origin").orEmpty(),
        referer = request.header("Referer").orEmpty()
    )

    private fun androidReelProvenance(
        userAgent: String,
        clientVersion: String,
        securityGeneration: Long,
        resolutionStartedAtMs: Long
    ): PlaybackStreamProvenance {
        val decoder = YoutubeLocalDecoder.provenanceSnapshot()
            ?.takeIf { it.decodedAtMs >= resolutionStartedAtMs }
        return basePlaybackProvenance().copy(
            clientName = ANDROID_REEL_CLIENT_NAME,
            clientHeaderName = "3",
            clientVersion = clientVersion,
            userAgent = userAgent,
            playerHash = decoder?.playerHash.orEmpty(),
            playerConfigIdentity = decoder?.configIdentity.orEmpty(),
            playerConfigEpoch = decoder?.configEpoch ?: -1L,
            playerConfigOrigin = decoder?.configOrigin?.name.orEmpty(),
            securitySessionGeneration = securityGeneration
        )
    }

    private fun innerTubeProvenance(
        profile: ClientProfile,
        request: Request,
        sourceVideoId: String,
        session: YoutubeGuestSession,
        poTokens: YoutubePoTokens?,
        resolutionStartedAtMs: Long
    ): PlaybackStreamProvenance {
        val identity = streamClientIdentity(profile, request, sourceVideoId)
        val decoder = YoutubeLocalDecoder.provenanceSnapshot()
            ?.takeIf { it.decodedAtMs >= resolutionStartedAtMs }
        return basePlaybackProvenance().copy(
            clientName = identity.clientName,
            clientHeaderName = identity.clientHeaderName,
            clientVersion = identity.clientVersion,
            userAgent = identity.userAgent,
            origin = identity.origin,
            referer = identity.referer,
            requiresPoToken = identity.requiresPoToken,
            playerHash = decoder?.playerHash.orEmpty(),
            playerConfigIdentity = decoder?.configIdentity.orEmpty(),
            playerConfigEpoch = decoder?.configEpoch ?: -1L,
            playerConfigOrigin = decoder?.configOrigin?.name.orEmpty(),
            securitySessionGeneration = poTokens?.sessionGeneration ?: session.generation,
            poTokenGeneration = poTokens?.runtimeGeneration ?: -1L,
            expiresAtMs = poTokens?.expiresAtMs ?: 0L
        )
    }

    private fun basePlaybackProvenance(): PlaybackStreamProvenance {
        val settings = LevyraNetworkConfiguration.current()
        val route = when {
            settings.usesProxy && settings.bypassProxyForStreams -> "streaming-direct"
            settings.usesProxy -> "streaming-proxy"
            else -> "streaming-direct"
        }
        val (generation, preferredLanguage) = synchronized(streamCacheMutationLock) {
            resolverGeneration.get() to selectedPreferredAudioLanguage
        }
        return PlaybackStreamProvenance(
            resolverGeneration = generation,
            preferredAudioLanguage = preferredLanguage,
            networkGeneration = LevyraNetworkConfiguration.generation,
            networkRoute = route
        )
    }

    private fun buildManifest(
        sourceVideoId: String,
        provider: String,
        durationMs: Long,
        selectedAudioUrl: String,
        selectedVideoUrl: String,
        streams: List<PlaybackStreamDescriptor>,
        loudness: PlaybackLoudness = PlaybackLoudness(),
        provenance: PlaybackStreamProvenance = basePlaybackProvenance()
    ): ResolvedPlaybackManifest {
        val resolvedAtMs = System.currentTimeMillis()
        val selectedUrls = setOf(selectedAudioUrl, selectedVideoUrl).filter { it.isNotBlank() }.toSet()
        val normalizedStreams = streams
            .filter { it.url.isNotBlank() }
            .map { descriptor -> descriptor.copy(selected = descriptor.url in selectedUrls) }
            .distinctBy { descriptor -> listOf(descriptor.kind.name, descriptor.itag.toString(), descriptor.url).joinToString("|") }
        val selectedExpiry = normalizedStreams
            .filter { it.selected }
            .mapNotNull { it.expiresAtMs.takeIf { expiry -> expiry > 0L } }
            .minOrNull()
            ?: expiresAtFor(selectedAudioUrl)
        val provenanceExpiry = listOf(selectedExpiry, provenance.expiresAtMs)
            .filter { it > 0L }
            .minOrNull()
            ?: selectedExpiry
        val videoManifest = selectedVideoUrl.isNotBlank() ||
            normalizedStreams.any { it.selected && (it.kind == PlaybackStreamKind.MUXED || it.kind == PlaybackStreamKind.VIDEO) }
        return ResolvedPlaybackManifest(
            sourceVideoId = sourceVideoId,
            provider = provider,
            resolvedAtMs = resolvedAtMs,
            expiresAtMs = provenanceExpiry,
            durationMs = durationMs,
            selectedAudioUrl = selectedAudioUrl,
            selectedVideoUrl = selectedVideoUrl,
            streams = normalizedStreams,
            loudnessDb = loudness.loudnessDb,
            perceptualLoudnessDb = loudness.perceptualLoudnessDb,
            provenance = provenance.copy(
                resolvedAtMs = resolvedAtMs,
                expiresAtMs = provenanceExpiry
            )
        ).compact(
            maxStreams = if (videoManifest) VIDEO_MANIFEST_MAX_STREAMS else AUDIO_MANIFEST_MAX_STREAMS,
            preferVideoRungs = videoManifest
        )
    }

    private fun audioDescriptor(stream: AudioStream, selected: Boolean = false): PlaybackStreamDescriptor {
        val format = stream.getFormat()
        return PlaybackStreamDescriptor(
            url = stream.content,
            kind = PlaybackStreamKind.AUDIO,
            deliveryMethod = if (isHlsManifestUrl(stream.content)) PlaybackDeliveryMethod.HLS else PlaybackDeliveryMethod.PROGRESSIVE,
            container = format?.suffix.orEmpty(),
            mimeType = format?.mimeType.orEmpty(),
            codec = stream.codec.orEmpty(),
            bitrate = stream.bitrate.coerceAtLeast(0),
            averageBitrate = stream.averageBitrate.coerceAtLeast(0),
            itag = stream.itag,
            qualityLabel = stream.quality.orEmpty(),
            expiresAtMs = expiresAtFor(stream.content),
            selected = selected
        )
    }

    private fun videoDescriptor(candidate: LevyraVideoCandidate, selected: Boolean = false): PlaybackStreamDescriptor {
        return PlaybackStreamDescriptor(
            url = candidate.url,
            kind = if (candidate.muxed) PlaybackStreamKind.MUXED else PlaybackStreamKind.VIDEO,
            deliveryMethod = if (isHlsManifestUrl(candidate.url)) PlaybackDeliveryMethod.HLS else PlaybackDeliveryMethod.PROGRESSIVE,
            container = candidate.mimeType.substringAfter('/', "").substringBefore(';'),
            mimeType = candidate.mimeType.substringBefore(';'),
            codec = candidate.codec,
            bitrate = candidate.bitrate.coerceAtLeast(0),
            width = candidate.width.coerceAtLeast(0),
            height = candidate.height.coerceAtLeast(0),
            fps = candidate.fps.coerceAtLeast(0),
            itag = candidate.itag,
            qualityLabel = candidate.label,
            expiresAtMs = expiresAtFor(candidate.url),
            selected = selected
        )
    }

    private fun playableVideoCandidates(
        muxedCandidates: List<LevyraVideoCandidate>,
        videoOnlyCandidates: List<LevyraVideoCandidate>,
        audioUrl: String
    ): List<LevyraVideoCandidate> =
        if (audioUrl.isBlank()) muxedCandidates else muxedCandidates + videoOnlyCandidates

    private fun videoLadderDescriptors(
        muxedCandidates: List<LevyraVideoCandidate>,
        videoOnlyCandidates: List<LevyraVideoCandidate>,
        bestAudioFormat: JSONObject?,
        bestAudioUrl: String,
        selectedVideoCandidate: LevyraVideoCandidate,
        sabrAudioStreams: List<PlaybackStreamDescriptor>,
        sabrVideoStreams: List<PlaybackStreamDescriptor>
    ): List<PlaybackStreamDescriptor> = buildList {
        if (bestAudioUrl.isNotBlank()) {
            add(innerTubeAudioDescriptor(bestAudioFormat, bestAudioUrl, !selectedVideoCandidate.muxed))
        }
        playableVideoCandidates(muxedCandidates, videoOnlyCandidates, bestAudioUrl)
            .filterNot { isPlaybackUrlBlocked(it.url) }
            .mapTo(this) { videoDescriptor(it, it.url == selectedVideoCandidate.url) }
        addAll(sabrAudioStreams)
        addAll(sabrVideoStreams)
    }

    private fun hlsDescriptor(url: String, selected: Boolean = true): PlaybackStreamDescriptor {
        return PlaybackStreamDescriptor(
            url = url,
            kind = PlaybackStreamKind.HLS,
            deliveryMethod = PlaybackDeliveryMethod.HLS,
            container = "m3u8",
            mimeType = "application/x-mpegURL",
            expiresAtMs = expiresAtFor(url),
            selected = selected
        )
    }

    private fun innerTubeAudioDescriptor(format: JSONObject?, url: String, selected: Boolean = true): PlaybackStreamDescriptor {
        val mime = format?.optString("mimeType").orEmpty()
        return PlaybackStreamDescriptor(
            url = url,
            kind = PlaybackStreamKind.AUDIO,
            deliveryMethod = PlaybackDeliveryMethod.PROGRESSIVE,
            container = mime.substringBefore(';').substringAfter('/', ""),
            mimeType = mime.substringBefore(';'),
            codec = codecFromMimeType(mime),
            bitrate = format?.optInt("bitrate", 0) ?: 0,
            averageBitrate = format?.optInt("averageBitrate", 0) ?: 0,
            sampleRate = format?.optString("audioSampleRate")?.toIntOrNull() ?: 0,
            itag = format?.optInt("itag", -1) ?: -1,
            qualityLabel = format?.optString("audioQuality").orEmpty(),
            expiresAtMs = expiresAtFor(url),
            selected = selected
        )
    }

    private fun streamLabel(stream: AudioStream): String {
        val format = stream.getFormat()?.name.orEmpty().ifBlank { "audio" }
        val bitrate = stream.averageBitrate.takeIf { it > 0 }?.let { "${it / 1000}kbps" }.orEmpty()
        val itag = stream.formatId.takeIf { it > 0 }?.let { "itag $it" }.orEmpty()
        return listOf(format, bitrate, itag).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private fun heightOf(resolution: String?): Int {
        if (resolution.isNullOrBlank()) return 0
        return resolutionHeightRegex.find(resolution)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun playerUserAgent(profile: ClientProfile): String {
        if (profile.clientName != "VISIONOS") return profile.userAgent
        val locale = YoutubeRegionProfile.effectiveLocale(userPreferences.languageCode())
        return visionOsUserAgent(locale.gl)
    }

    private fun buildPlayerBody(
        videoId: String,
        profile: ClientProfile,
        visitorData: String,
        playerPoToken: String?,
        signatureTimestamp: Int?
    ): JSONObject {
        val locale = YoutubeRegionProfile.effectiveLocale(userPreferences.languageCode())
        val client = JSONObject()
            .put("clientName", profile.clientName)
            .put("clientVersion", profile.clientVersion)
            .put("hl", locale.hl)
            .put("gl", locale.gl)
            .put("utcOffsetMinutes", 0)
            .put("timeZone", "UTC")
        visitorData.takeIf { it.isNotBlank() }?.let { client.put("visitorData", it) }
        if (profile.android) {
            val vr = profile.clientName == "ANDROID_VR"
            client.put("androidSdkVersion", if (vr) 32 else 35)
                .put("osName", "Android")
                .put("osVersion", if (vr) "12L" else "15")
                .put("platform", "MOBILE")
            if (vr) {
                client.put("deviceMake", "Oculus")
                    .put("deviceModel", "Quest 3")
            }
        }
        if (profile.clientName == "VISIONOS") {
            applyVisionOsClientIdentity(client)
        }
        if (profile.clientName == "IOS") {
            client.put("deviceMake", "Apple")
                .put("deviceModel", "iPhone16,2")
                .put("osName", "iPhone")
                .put("osVersion", "18.3")
                .put("platform", "MOBILE")
        }
        if (profile.clientName == "WEB_EMBEDDED_PLAYER") {
            client.put("clientScreen", "EMBED")
                .put("thirdParty", JSONObject().put("embedUrl", "https://www.youtube.com/embed/$videoId"))
        }
        val contentPlaybackContext = JSONObject().put("html5Preference", "HTML5_PREF_WANTS")
        signatureTimestamp?.let { contentPlaybackContext.put("signatureTimestamp", it) }
        return JSONObject()
            .put("context", JSONObject().put("client", client))
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
            .put("playbackContext", JSONObject().put("contentPlaybackContext", contentPlaybackContext))
            .put("watchEndpointMusicSupportedConfigs", JSONObject().put("watchEndpointMusicConfig", JSONObject().put("musicVideoType", "MUSIC_VIDEO_TYPE_ATV")))
            .apply {
                playerPoToken?.takeIf { it.isNotBlank() }?.let {
                    put("serviceIntegrityDimensions", JSONObject().put("poToken", it))
                }
            }
    }

    private fun scoreAudioFormat(
        mime: String,
        itag: Int,
        bitrate: Int,
        formatAudioQuality: String,
        preferMp4Audio: Boolean,
        requestedAudioQuality: String
    ): Int {
        val clean = mime.lowercase()
        val isMp4 = clean.contains("mp4") || clean.contains("m4a") || clean.contains("mpeg")
        val isOpus = clean.contains("opus") || clean.contains("webm")
        val formatBias = when {
            preferMp4Audio && isMp4 -> 3_000_000
            preferMp4Audio && isOpus -> -300_000
            isOpus -> 620_000
            isMp4 -> 420_000
            else -> 0
        }
        val itagBias = audioItagPreference(itag, requestedAudioQuality)
        val qualityBias = when {
            formatAudioQuality.contains("HIGH", true) -> 620_000
            formatAudioQuality.contains("MEDIUM", true) -> 420_000
            formatAudioQuality.contains("LOW", true) -> 120_000
            else -> 0
        }
        val bitrateBias = when (requestedAudioQuality.lowercase()) {
            "low" -> -bitrate
            "high" -> bitrate
            else -> bitrate / 2
        }
        return formatBias + itagBias + qualityBias + bitrateBias
    }

    private fun formatLabel(mime: String, itag: Int, bitrate: Int, audioQuality: String): String {
        val codec = when {
            mime.contains("opus", true) -> "Opus"
            mime.contains("webm", true) -> "WebM"
            mime.contains("mp4", true) || mime.contains("m4a", true) -> "M4A"
            else -> "Audio"
        }
        val br = bitrate.takeIf { it > 0 }?.let { "${it / 1000}kbps" }.orEmpty()
        val tag = itag.takeIf { it > 0 }?.let { "itag $it" }.orEmpty()
        val quality = audioQuality.removePrefix("AUDIO_QUALITY_").lowercase().replaceFirstChar { it.uppercase() }
        return listOf(codec, br, tag, quality).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private fun JSONObject.resolveFormatUrl(
        videoId: String,
        streamingPoToken: String?,
        transformThrottling: Boolean
    ): String {
        val direct = optString("url")
        val cipher = optString("signatureCipher").ifBlank { optString("cipher") }
        val initial = if (direct.isNotBlank()) {
            direct
        } else {
            val values = cipher.formValues()
            val base = values["url"].orEmpty()
            if (base.isBlank()) return ""
            val signatureParameter = values["sp"].takeUnless { it.isNullOrBlank() } ?: "signature"
            val signature = values["sig"] ?: values["signature"] ?: values["s"]?.let { obfuscated ->
                decodeSignature(videoId, obfuscated)
            }
            if (signature.isNullOrBlank()) return ""
            base.withQueryParameter(signatureParameter, signature)
        }
        return initial.finalizeStreamingUrl(videoId, streamingPoToken, transformThrottling)
    }

    private fun String.finalizeStreamingUrl(
        videoId: String,
        streamingPoToken: String?,
        transformThrottling: Boolean
    ): String {
        val transformed = if (transformThrottling && containsQueryParameter("n")) {
            decodeThrottlingParameter(videoId, this) ?: return ""
        } else {
            this
        }
        return streamingPoToken
            ?.takeIf { it.isNotBlank() }
            ?.let { transformed.withQueryParameterReplacing("pot", it) }
            ?: transformed
    }

    private fun decodeSignature(videoId: String, value: String): String {
        return runCatching { YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, value) }
            .recoverCatching {
                YoutubeJavaScriptPlayerManager.clearAllCaches()
                YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, value)
            }
            .getOrElse { "" }
    }

    private fun decodeThrottlingParameter(videoId: String, url: String): String? {
        val deobfuscated = runCatching {
            YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, url)
        }
            .recoverCatching {
                YoutubeJavaScriptPlayerManager.clearThrottlingParametersCache()
                YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, url)
            }
            .onFailure { error ->
                Timber.w(error, "Throttling parameter deobfuscation failed for %s", videoId)
            }
            .getOrNull()
            ?: return null
        if (throttlingParameterOf(deobfuscated) == throttlingParameterOf(url)) {
            Timber.w("Throttling parameter unchanged for %s, treating stream as throttled", videoId)
            return null
        }
        return deobfuscated
    }

    private fun throttlingParameterOf(url: String): String =
        url.substringAfter("&n=", "").ifBlank { url.substringAfter("?n=", "") }.substringBefore('&')

    private fun JSONObject.finiteFloat(key: String): Float? {
        if (!has(key) || isNull(key)) return null
        val value = optDouble(key, Double.NaN)
        return value.takeIf { it.isFinite() }?.toFloat()
    }

    private fun String.formValues(): Map<String, String> {
        val output = LinkedHashMap<String, String>()
        split('&').forEach { part ->
            val key = part.substringBefore('=', "")
            if (key.isBlank()) return@forEach
            val value = part.substringAfter('=', "")
            output[key.urlDecode()] = value.urlDecode()
        }
        return output
    }

    private fun String.withQueryParameter(key: String, value: String): String {
        val separator = if (contains('?')) "&" else "?"
        return "$this$separator${key.urlEncode()}=${value.urlEncode()}"
    }

    private fun String.withQueryParameterReplacing(key: String, value: String): String {
        val pattern = Regex("([?&])${Regex.escape(key)}=[^&]*")
        val encoded = value.urlEncode()
        return if (pattern.containsMatchIn(this)) {
            replace(pattern) { match -> "${match.groupValues[1]}${key.urlEncode()}=$encoded" }
        } else {
            withQueryParameter(key, value)
        }
    }

    private fun String.containsQueryParameter(key: String): Boolean {
        return Regex("(?:[?&])${Regex.escape(key)}=").containsMatchIn(this)
    }

    private fun String.urlDecode(): String {
        return runCatching { URLDecoder.decode(this, StandardCharsets.UTF_8.name()) }.getOrElse { this }
    }

    private fun String.urlEncode(): String {
        return URLEncoder.encode(this, StandardCharsets.UTF_8.name())
    }

    private fun JSONArray.bestThumbnail(): String {
        var best = ""
        var score = -1
        for (i in 0 until length()) {
            val item = optJSONObject(i) ?: continue
            val url = item.optString("url")
            val current = item.optInt("width", 0) * item.optInt("height", 0)
            if (url.isNotBlank() && current >= score) {
                best = url
                score = current
            }
        }
        return best
    }
}

private fun Int?.orZero(): Int = this ?: 0

private fun Throwable.playbackDiagnostic(): String {
    val messages = generateSequence(this) { it.cause }
        .mapNotNull { cause -> cause.message?.trim()?.takeIf { it.isNotBlank() } }
        .distinct()
        .toList()
    return messages.joinToString(" → ").ifBlank { this::class.java.simpleName.ifBlank { "errore sconosciuto" } }
}

class PlaybackBlockedException(
    message: String,
    val transientNetwork: Boolean = false
) : IllegalStateException(message)

private const val ANDROID_REEL_CLIENT_NAME = "ANDROID"
private const val ANDROID_REEL_LABEL = "Android Reel"

private const val DIRECT_VISITOR_CLIENT = "VISIONOS"

private val PROGRESSIVE_STREAM_CLIENTS = setOf("VISIONOS", "ANDROID_VR")

internal data class ClientProfile(
    val clientName: String,
    val clientVersion: String,
    val label: String,
    val userAgent: String,
    val android: Boolean,
    val delayMs: Long,
    val tier: Int,
    val requiresPoToken: Boolean
) {
    val usesDirectVisitor: Boolean
        get() = clientName == DIRECT_VISITOR_CLIENT && !requiresPoToken

    val clientHeaderName: String
        get() = when (clientName) {
            "ANDROID" -> "3"
            "ANDROID_MUSIC" -> "21"
            "ANDROID_VR" -> "28"
            "VISIONOS" -> "101"
            "IOS" -> "5"
            "WEB_REMIX" -> "67"
            "WEB" -> "1"
            "WEB_EMBEDDED_PLAYER" -> "56"
            else -> "1"
        }
}

private data class PlaybackLoudness(
    val loudnessDb: Float? = null,
    val perceptualLoudnessDb: Float? = null
)

private fun videoSubtitleTracks(root: JSONObject): List<com.luc4n3x.levyra.domain.VideoSubtitleTrack> {
    val captions = root.optJSONObject("captions")
        ?.optJSONObject("playerCaptionsTracklistRenderer")
        ?.optJSONArray("captionTracks")
        ?: return emptyList()
    return buildList {
        for (index in 0 until captions.length()) {
            val caption = captions.optJSONObject(index) ?: continue
            val baseUrl = caption.optString("baseUrl")
            val languageCode = caption.optString("languageCode")
            val label = caption.optJSONObject("name")?.optJSONArray("runs")
                ?.optJSONObject(0)?.optString("text").orEmpty().ifBlank { languageCode }
            val vttUrl = trustedVideoCaptionUrl(baseUrl) ?: continue
            if (label.isBlank()) continue
            add(com.luc4n3x.levyra.domain.VideoSubtitleTrack("$languageCode:$index", label, languageCode, vttUrl))
        }
    }
}

private fun trustedVideoCaptionUrl(value: String): String? {
    val uri = runCatching { android.net.Uri.parse(value) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (uri.scheme?.lowercase() != "https" || !uri.encodedUserInfo.isNullOrBlank()) return null
    if (uri.port !in listOf(-1, 443)) return null
    if (host != "youtube.com" && !host.endsWith(".youtube.com")) return null
    if (uri.path != "/api/timedtext") return null
    val builder = uri.buildUpon().clearQuery()
    uri.queryParameterNames
        .filterNot { it.equals("fmt", ignoreCase = true) }
        .forEach { name -> uri.getQueryParameters(name).forEach { builder.appendQueryParameter(name, it) } }
    return builder.appendQueryParameter("fmt", "vtt").build().toString()
}

private fun extractorVideoSubtitleTracks(info: StreamInfo): List<com.luc4n3x.levyra.domain.VideoSubtitleTrack> =
    info.subtitles.orEmpty().mapIndexedNotNull { index, subtitle ->
        if (!subtitle.isUrl) return@mapIndexedNotNull null
        val vttUrl = trustedVideoCaptionUrl(subtitle.content.orEmpty()) ?: return@mapIndexedNotNull null
        val languageCode = subtitle.languageTag.orEmpty().ifBlank { subtitle.locale?.language.orEmpty() }
        val label = subtitle.displayLanguageName.orEmpty().ifBlank { languageCode }
        if (label.isBlank()) return@mapIndexedNotNull null
        com.luc4n3x.levyra.domain.VideoSubtitleTrack("$languageCode:$index", label, languageCode, vttUrl)
    }

private class HlsVideoPlayback(
    val url: String,
    val videoUrl: String,
    val streams: List<PlaybackStreamDescriptor>
)

private data class DirectStream(
    val url: String,
    val videoUrl: String = "",
    val durationMs: Long,
    val thumbnailUrl: String,
    val source: String,
    val manifest: ResolvedPlaybackManifest,
    val loudnessDb: Float? = null,
    val perceptualLoudnessDb: Float? = null,
    val videoSubtitleTracks: List<com.luc4n3x.levyra.domain.VideoSubtitleTrack> = emptyList()
)

private class SabrDeliveryContext(
    val endpointUrl: String,
    val ustreamerConfig: ByteArray,
    val clientName: Int,
    val clientVersion: String,
    val userAgent: String,
    val expiresAtMs: Long
)

private data class PlaybackStrategyOrigin(
    val mode: String,
    val strategy: String,
    val resolutionId: String
)

private data class CachedStream(
    val track: Track,
    val expiresAt: Long
)

private data class CachedYoutubeEngagement(
    val likeCount: Long,
    val viewCount: Long,
    val expiresAtMs: Long
)
