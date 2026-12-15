package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.desktop.core.catalog.CatalogMapper
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorHttp
import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.PreferredCodec
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.model.videoId
import java.nio.file.Files
import java.nio.file.Path
import com.luc4n3x.levyra.desktop.core.localmusic.resolveLocalFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo

internal enum class StreamProbeVerdict { Confirmed, Rejected, Inconclusive }

internal fun streamProbeFailureVerdict(error: Throwable): StreamProbeVerdict = when (error) {
    is java.net.UnknownServiceException, is javax.net.ssl.SSLPeerUnverifiedException -> StreamProbeVerdict.Rejected
    is javax.net.ssl.SSLHandshakeException ->
        if (error.cause is java.security.cert.CertificateException) StreamProbeVerdict.Rejected else StreamProbeVerdict.Inconclusive
    is java.io.IOException -> StreamProbeVerdict.Inconclusive
    else -> StreamProbeVerdict.Rejected
}

internal enum class CandidateResolutionFailure {
    RESOLVE_FAILED,
    STREAM_EXPIRED,
    STREAM_PROBE_FAILED
}

internal data class CandidateResolution(
    val candidate: AudioCandidate? = null,
    val failure: CandidateResolutionFailure? = null
)

internal fun selectVerifiedCandidate(
    rankedCandidates: List<AudioCandidate>,
    isRejected: (String) -> Boolean,
    isFresh: (String) -> Boolean,
    verify: (String) -> Boolean
): CandidateResolution {
    val eligible = rankedCandidates.filterNot { isRejected(it.url) }
    if (eligible.isEmpty()) return CandidateResolution(failure = CandidateResolutionFailure.RESOLVE_FAILED)
    val fresh = eligible.filter { isFresh(it.url) }
    if (fresh.isEmpty()) return CandidateResolution(failure = CandidateResolutionFailure.STREAM_EXPIRED)
    val selected = fresh.firstOrNull { verify(it.url) }
        ?: return CandidateResolution(failure = CandidateResolutionFailure.STREAM_PROBE_FAILED)
    return CandidateResolution(candidate = selected)
}

class YoutubeStreamResolver(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val onSyntheticDisclosure: (track: Track, videoId: String, uploaderName: String) -> Unit = { _, _, _ -> }
) : StreamResolver {

    private val cache = ConcurrentHashMap<String, ResolvedAudio>()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val rejectedUrls = ConcurrentHashMap<String, Long>()
    private val visionOs = VisionOsStreamSource()
    private val streamProbeClient: OkHttpClient = ExtractorHttp.client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .dns(YoutubeStreamNetworkPolicy.validatingDns())
        .connectTimeout(450, TimeUnit.MILLISECONDS)
        .readTimeout(800, TimeUnit.MILLISECONDS)
        .writeTimeout(350, TimeUnit.MILLISECONDS)
        .callTimeout(950, TimeUnit.MILLISECONDS)
        .build()

    override suspend fun resolve(
        track: Track,
        quality: AudioQuality,
        codec: PreferredCodec
    ): ResolvedAudio {
        resolveOffline(track)?.let { return it }
        val key = cacheKey(track, quality, codec)
        cache[key]?.takeIf { it.isFresh(nowMillis() + FRESHNESS_MARGIN_MS) }?.let { return it }
        val mutex = locks.computeIfAbsent(key) { Mutex() }
        return mutex.withLock {
            cache[key]?.takeIf { it.isFresh(nowMillis() + FRESHNESS_MARGIN_MS) }?.let { return@withLock it }
            val resolved = withContext(dispatcher) { fetch(track, quality, codec) }
            cache[key] = resolved
            cache.entries.removeIf { !it.value.isFresh(nowMillis()) }
            resolved
        }
    }

    override fun invalidate(track: Track) {
        val prefix = "${track.videoId}|"
        val now = nowMillis()
        cache.entries.forEach { (key, value) ->
            if (key.startsWith(prefix)) {
                if (value.url.startsWith("http://", true) || value.url.startsWith("https://", true)) {
                    rejectedUrls[value.url] = now + REJECTED_URL_TTL_MS
                }
                cache.remove(key, value)
            }
        }
        locks.keys.removeIf { it.startsWith(prefix) }
        rejectedUrls.entries.removeIf { it.value <= now }
    }

    private fun resolveOffline(track: Track): ResolvedAudio? {
        if (track.offlinePath.isBlank()) return null
        val file = resolveLocalFile(track.offlinePath)
            ?: throw StreamResolutionException("File offline non disponibile")
        return ResolvedAudio(
            url = file.toUri().toASCIIString(),
            label = track.offlineMediaLabel.ifBlank { "Offline" },
            expiresAtMillis = 0L,
            durationMs = track.durationMs,
            artworkUrl = track.artworkUrl,
            title = track.title,
            artist = track.artist
        )
    }

    private fun fetch(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
        try {
            visionOs.resolve(track, quality, codec) { !isRejected(it) && verifyDirectAudioUrlFast(it) }?.let { return it }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
        }
        val info = try {
            StreamInfo.getInfo(ServiceList.YouTube, track.videoUrl)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw StreamResolutionException("RESOLVE_FAILED: Impossibile leggere il brano da YouTube", error)
        }
        if (info.isSyntheticContentDisclosed) onSyntheticDisclosure(track, info.id, info.uploaderName.orEmpty())
        val rankedCandidates = info.audioStreams.orEmpty()
            .mapNotNull(::toCandidate)
            .filter(AudioStreamSelector::isPlayable)
            .sortedByDescending { candidate -> AudioStreamSelector.score(candidate, quality, codec) }
        val resolution = selectVerifiedCandidate(
            rankedCandidates = rankedCandidates,
            isRejected = ::isRejected,
            isFresh = ::isFreshPlaybackUrl,
            verify = ::verifyDirectAudioUrlFast
        )
        val selected = resolution.candidate ?: when (resolution.failure) {
            CandidateResolutionFailure.RESOLVE_FAILED -> throw StreamResolutionException(
                "RESOLVE_FAILED: Nessuno stream audio disponibile per ${track.title}"
            )

            CandidateResolutionFailure.STREAM_EXPIRED -> throw StreamResolutionException(
                "STREAM_EXPIRED: Gli stream disponibili sono scaduti"
            )

            CandidateResolutionFailure.STREAM_PROBE_FAILED, null -> throw StreamResolutionException(
                "STREAM_PROBE_FAILED: Nessuno stream audio verificato disponibile per ${track.title}"
            )
        }
        val artwork = info.thumbnails
            .orEmpty()
            .maxByOrNull { it.width.coerceAtLeast(0) * it.height.coerceAtLeast(0) }
            ?.url
            .orEmpty()
        return ResolvedAudio(
            url = selected.url,
            label = selected.label,
            expiresAtMillis = expiryOf(selected.url),
            durationMs = info.duration.coerceAtLeast(0L) * 1000L,
            artworkUrl = artwork.ifBlank { track.artworkUrl },
            title = info.name.orEmpty().ifBlank { track.title },
            artist = CatalogMapper.cleanArtist(info.uploaderName.orEmpty()).ifBlank { track.artist }
        )
    }

    private fun verifyDirectAudioUrlFast(url: String): Boolean {
        val initial = probeDirectAudioUrlFast(
            url = url,
            client = streamProbeClient,
            isFresh = ::isFreshPlaybackUrl
        )
        if (initial != StreamProbeVerdict.Confirmed) return initial == StreamProbeVerdict.Inconclusive
        val parsed = url.toHttpUrlOrNull() ?: return false
        val length = parsed.queryParameter("clen")?.toLongOrNull() ?: return true
        if (length <= 1_048_576L) return true
        return probeDirectAudioUrlFast(url, streamProbeClient, ::isFreshPlaybackUrl, startOffset = 1_048_576L) !=
            StreamProbeVerdict.Rejected
    }

    private fun isFreshPlaybackUrl(url: String): Boolean {
        val expiresAt = expiryOf(url)
        return expiresAt <= 0L || nowMillis() + FRESHNESS_MARGIN_MS < expiresAt
    }

    private fun isRejected(url: String): Boolean {
        val until = rejectedUrls[url] ?: return false
        val now = nowMillis()
        if (until > now) return true
        rejectedUrls.remove(url, until)
        return false
    }

    private fun toCandidate(stream: AudioStream): AudioCandidate? {
        if (!stream.isUrl) return null
        val url = stream.content.orEmpty()
        if (url.isBlank()) return null
        val format = stream.format
        return AudioCandidate(
            url = url,
            mimeType = format?.mimeType.orEmpty(),
            suffix = format?.suffix.orEmpty(),
            itag = stream.itag,
            averageBitrate = stream.averageBitrate
        )
    }

    private companion object {
        const val FRESHNESS_MARGIN_MS = 120_000L
        const val REJECTED_URL_TTL_MS = 90_000L
        fun cacheKey(track: Track, quality: AudioQuality, codec: PreferredCodec): String =
            "${track.videoId}|${quality.name}|${codec.name}"

        fun expiryOf(url: String): Long {
            val raw = url.substringAfter("expire=", "").takeWhile { it.isDigit() }
            val seconds = raw.toLongOrNull() ?: return 0L
            return seconds * 1000L
        }
    }
}

internal fun probeDirectAudioUrlFast(
    url: String,
    client: OkHttpClient,
    isFresh: (String) -> Boolean,
    isAllowed: (HttpUrl) -> Boolean = YoutubeStreamNetworkPolicy::isAllowedUrl,
    startOffset: Long = 0L
): StreamProbeVerdict {
    var target = url.toHttpUrlOrNull() ?: return StreamProbeVerdict.Rejected
    repeat(MAX_PROBE_REDIRECTS + 1) { redirectCount ->
        if (!isFresh(target.toString()) || !isAllowed(target)) return StreamProbeVerdict.Rejected
        val request = Request.Builder()
            .url(target)
            .get()
            .header("Range", "bytes=$startOffset-${startOffset + 8191L}")
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
            .header("User-Agent", YoutubeStreamIdentity.forUrl(target.toString())?.userAgent ?: ExtractorHttp.YOUTUBE_STREAM_USER_AGENT)
            .apply { YoutubeStreamIdentity.forUrl(target.toString())?.referrer?.let { header("Referer", it) } }
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            return streamProbeFailureVerdict(error)
        }
        response.use {
            if (it.code in PROBE_REJECT_CODES) return StreamProbeVerdict.Rejected
            if (it.code in 300..399) {
                val redirected = it.header("Location")?.let(target::resolve) ?: return StreamProbeVerdict.Rejected
                if (redirectCount >= MAX_PROBE_REDIRECTS || !isAllowed(redirected)) return StreamProbeVerdict.Rejected
                target = redirected
                return@repeat
            }
            if (it.code !in 200..299) return StreamProbeVerdict.Rejected
            val contentType = it.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase()
            if (
                contentType.startsWith("text/") ||
                contentType == "application/json" ||
                contentType == "application/xml"
            ) return StreamProbeVerdict.Rejected
            val sample = try {
                it.peekBody(32L).bytes()
            } catch (_: java.io.IOException) {
                return StreamProbeVerdict.Inconclusive
            }
            return if (sample.isNotEmpty()) StreamProbeVerdict.Confirmed else StreamProbeVerdict.Rejected
        }
    }
    return StreamProbeVerdict.Rejected
}

private const val MAX_PROBE_REDIRECTS = 3
private val PROBE_REJECT_CODES = setOf(403, 404, 410, 416, 429)
