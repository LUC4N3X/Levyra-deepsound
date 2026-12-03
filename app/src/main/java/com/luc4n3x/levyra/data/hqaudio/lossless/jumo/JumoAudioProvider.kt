package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackCandidate
import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackText
import com.luc4n3x.levyra.data.hqaudio.AudioQualityTier
import com.luc4n3x.levyra.data.hqaudio.HighQualityAudioProvider
import com.luc4n3x.levyra.data.hqaudio.ProviderBackendHealth
import com.luc4n3x.levyra.data.hqaudio.ProviderCircuitBreaker
import com.luc4n3x.levyra.data.hqaudio.ProviderFailure
import com.luc4n3x.levyra.data.hqaudio.ProviderLookupOutcome
import com.luc4n3x.levyra.data.hqaudio.ProviderSearchOutcome
import com.luc4n3x.levyra.data.hqaudio.ProviderStreamOutcome
import com.luc4n3x.levyra.data.hqaudio.ResolvedHighQualityStream
import com.luc4n3x.levyra.data.hqaudio.StreamRejection
import java.io.InterruptedIOException
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.json.JSONObject

internal class JumoAudioProvider(
    private val client: JumoClient,
    private val clock: () -> Long = System::currentTimeMillis,
    private val circuitBreaker: ProviderCircuitBreaker = ProviderCircuitBreaker(CIRCUIT, clock, failureThreshold = 3)
) : HighQualityAudioProvider {

    constructor(httpClientProvider: () -> OkHttpClient, clock: () -> Long = System::currentTimeMillis) : this(
        client = JumoClient(httpClientProvider, clock),
        clock = clock
    )

    constructor(httpClient: OkHttpClient, clock: () -> Long = System::currentTimeMillis) : this(
        client = JumoClient(httpClient, clock),
        clock = clock
    )

    override val id: String = JUMO_PROVIDER_ID
    override val displayName: String = "Jumo"
    override val lossless: Boolean = true
    override val supportsLookup: Boolean = false

    private val regionMutex = Mutex()
    private var cachedRegion: String? = null
    private var regionFetchedAt: Long = 0L

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome = withContext(Dispatchers.IO) {
        if (page > 1) return@withContext ProviderSearchOutcome.Found(emptyList())

        val permit = circuitBreaker.acquire()
        if (permit == ProviderCircuitBreaker.Permit.REJECTED) {
            return@withContext ProviderSearchOutcome.Failed(ProviderFailure.CIRCUIT_OPEN)
        }

        var settled = false
        try {
            val region = getEffectiveRegion()
            val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
            val searchUrl = "${JumoClient.ORIGIN}${JumoClient.SEARCH_PATH}?query=$encodedQuery&offset=0&limit=10&region=$region&view=ui"

            val started = clock()
            val response = try {
                client.apiGet(searchUrl)
            } catch (e: InterruptedIOException) {
                settled = true
                circuitBreaker.onFailure(permit, "TIMEOUT")
                return@withContext ProviderSearchOutcome.Failed(ProviderFailure.TIMEOUT)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                circuitBreaker.onFailure(permit, "NETWORK_ERROR")
                return@withContext ProviderSearchOutcome.Failed(ProviderFailure.NETWORK)
            }

            if (response.status == 429) {
                settled = true
                circuitBreaker.onRateLimitedAdaptive(15_000L)
                circuitBreaker.release(permit)
                return@withContext ProviderSearchOutcome.Failed(ProviderFailure.RATE_LIMITED)
            }
            if (response.status == 403) {
                settled = true
                circuitBreaker.onFailure(permit, "HTTP_403")
                return@withContext ProviderSearchOutcome.Failed(ProviderFailure.FORBIDDEN)
            }
            if (response.status != 200) {
                settled = true
                circuitBreaker.onFailure(permit, "HTTP_${response.status}")
                return@withContext ProviderSearchOutcome.Failed(ProviderFailure.HTTP_ERROR)
            }

            settled = true
            circuitBreaker.onSuccess(permit, clock() - started)

            val candidates = parseSearchResults(response.body)
                ?: return@withContext ProviderSearchOutcome.Failed(ProviderFailure.MALFORMED_RESPONSE)

            ProviderSearchOutcome.Found(candidates)
        } finally {
            if (!settled) circuitBreaker.release(permit)
        }
    }

    override suspend fun lookup(providerTrackId: String): ProviderLookupOutcome =
        ProviderLookupOutcome.Missing

    override suspend fun prewarm() {
        withContext(Dispatchers.IO) {
            getEffectiveRegion()
        }
    }

    override suspend fun resolveStream(candidate: AlternativeTrackCandidate): ProviderStreamOutcome = withContext(Dispatchers.IO) {
        if (candidate.providerId != id) {
            return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.NO_MEDIA))
        }

        val parts = candidate.providerTrackId.split(':')
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.NO_MEDIA))
        }
        val albumId = parts[0]
        val trackId = parts[1]

        val permit = circuitBreaker.acquire()
        if (permit == ProviderCircuitBreaker.Permit.REJECTED) {
            return@withContext ProviderStreamOutcome.Failed(ProviderFailure.CIRCUIT_OPEN)
        }

        var settled = false
        try {
            val started = clock()
            val region = getEffectiveRegion()
            val formatsToTry = listOf("6", "27", "7", "5")

            var chosenManifest: Manifest? = null
            var chosenFormat = "6"

            for (format in formatsToTry) {
                val albumUrl = "${JumoClient.ORIGIN}${JumoClient.ALBUM_PATH}?album_id=${URLEncoder.encode(albumId, "UTF-8")}&region=$region&track_offset=0&track_limit=50&get_track_urls=true&format_id=$format"
                val albumResp = try {
                    client.apiGet(albumUrl)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    continue
                }
                if (albumResp.status == 429) {
                    settled = true
                    circuitBreaker.onRateLimitedAdaptive(15_000L)
                    circuitBreaker.release(permit)
                    return@withContext ProviderStreamOutcome.Failed(ProviderFailure.RATE_LIMITED)
                }
                if (albumResp.status == 403) {
                    settled = true
                    circuitBreaker.onFailure(permit, "HTTP_403")
                    return@withContext ProviderStreamOutcome.Failed(ProviderFailure.FORBIDDEN)
                }
                if (albumResp.status != 200) continue
                val fetchUrl = parseAlbumTrackFetchUrl(albumResp.body, trackId, format) ?: continue

                val descriptorResp = try {
                    client.apiGet(fetchUrl)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    continue
                }
                if (descriptorResp.status == 429) {
                    settled = true
                    circuitBreaker.onRateLimitedAdaptive(15_000L)
                    circuitBreaker.release(permit)
                    return@withContext ProviderStreamOutcome.Failed(ProviderFailure.RATE_LIMITED)
                }
                if (descriptorResp.status != 200) continue

                val manifest = parseManifest(descriptorResp.body)
                if (manifest != null && !manifest.preview) {
                    chosenManifest = manifest
                    chosenFormat = format
                    break
                }
            }

            if (chosenManifest == null) {
                settled = true
                circuitBreaker.onFailure(permit, "STREAM_NOT_FOUND")
                return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.NO_MEDIA))
            }

            val manifest = chosenManifest

            val initSegment = try {
                val initUrl = manifest.urlTemplate.replace("\$SEGMENT\$", "0")
                client.downloadBytes(initUrl)
            } catch (e: InterruptedIOException) {
                settled = true
                circuitBreaker.onFailure(permit, "INIT_TIMEOUT")
                return@withContext ProviderStreamOutcome.Failed(ProviderFailure.TIMEOUT)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                circuitBreaker.onFailure(permit, "INIT_DOWNLOAD_ERROR")
                return@withContext ProviderStreamOutcome.Failed(ProviderFailure.NETWORK)
            }

            val initInfo = try {
                JumoContainer.parseInit(initSegment)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                circuitBreaker.onFailure(permit, "INIT_PARSE_ERROR")
                return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.UNSUPPORTED_CONTAINER))
            }

            if (initInfo.table.isEmpty()) {
                settled = true
                circuitBreaker.onFailure(permit, "EMPTY_SEGMENT_TABLE")
                return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.NO_MEDIA))
            }

            val effectiveFormat = manifest.effectiveFormat.ifBlank { chosenFormat }
            val contentKey = JumoContainer.hexToBytes(manifest.contentKey)
            val manifestId = "jumo:$albumId:$trackId:$effectiveFormat:${clock()}"

            val spec = JumoStreamSpec(
                manifestId = manifestId,
                trackId = trackId,
                albumId = albumId,
                formatId = chosenFormat,
                effectiveFormat = effectiveFormat,
                contentKey = contentKey,
                urlTemplate = manifest.urlTemplate,
                segmentCount = manifest.segmentCount,
                initInfo = initInfo,
                durationSeconds = candidate.durationSeconds,
                bitDepth = initInfo.bitDepth,
                sampleRateHz = initInfo.sampleRateHz,
                contentLength = initInfo.totalAudioBytes,
                expiresAtMs = clock() + STREAM_TTL_MS
            )

            val streamUri = JumoStreamRegistry.register(spec)
            settled = true
            circuitBreaker.onSuccess(permit, clock() - started)

            val tier = when {
                effectiveFormat == "5" -> AudioQualityTier.KBPS_320
                initInfo.bitDepth > 16 || initInfo.sampleRateHz > 48000 -> AudioQualityTier.LOSSLESS_HI_RES
                else -> AudioQualityTier.LOSSLESS
            }

            val estimatedKbps = if (candidate.durationSeconds > 0) {
                ((initInfo.totalAudioBytes * 8L) / (candidate.durationSeconds * 1000L)).toInt().coerceIn(128, 9216)
            } else {
                if (effectiveFormat == "5") 320 else 1411
            }

            val stream = ResolvedHighQualityStream(
                providerId = id,
                providerTrackId = candidate.providerTrackId,
                url = streamUri,
                tier = tier,
                mimeType = spec.mimeType,
                container = spec.container,
                codec = spec.codec,
                contentLength = initInfo.totalAudioBytes,
                estimatedKbps = estimatedKbps,
                expiresAtMs = spec.expiresAtMs,
                bitDepth = initInfo.bitDepth,
                sampleRateHz = initInfo.sampleRateHz
            )

            ProviderStreamOutcome.Resolved(stream)
        } finally {
            if (!settled) circuitBreaker.release(permit)
        }
    }

    override fun reportLookupTimeout() {
        val permit = circuitBreaker.acquire()
        if (permit != ProviderCircuitBreaker.Permit.REJECTED) {
            circuitBreaker.onFailure(permit, "LOOKUP_TIMEOUT")
        }
    }

    override fun health(): List<ProviderBackendHealth> = listOf(circuitBreaker.snapshot(id))

    private suspend fun getEffectiveRegion(): String {
        val now = clock()
        if (now - regionFetchedAt < REGION_TTL_MS && cachedRegion != null) {
            return cachedRegion!!
        }
        return regionMutex.withLock {
            if (now - regionFetchedAt < REGION_TTL_MS && cachedRegion != null) {
                return@withLock cachedRegion!!
            }
            val region = fetchRegion()
            cachedRegion = region
            regionFetchedAt = now
            region
        }
    }

    private suspend fun fetchRegion(): String {
        return try {
            val response = withTimeoutOrNull(REGION_TIMEOUT_MS) {
                client.apiGet("${JumoClient.ORIGIN}${JumoClient.REGIONS_PATH}", maxRetries = 1)
            }
            if (response != null && response.status == 200) {
                val json = JSONObject(response.body)
                val def = json.optString("default").trim().uppercase(Locale.ROOT)
                if (def.isNotBlank()) def else "US"
            } else {
                "US"
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            "US"
        }
    }

    private data class SearchCandidate(
        val candidate: AlternativeTrackCandidate,
        val title: String,
        val version: String
    )

    private fun parseSearchResults(body: String): List<AlternativeTrackCandidate>? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val tracksObj = root.optJSONObject("tracks") ?: return null
        val items = tracksObj.optJSONArray("items") ?: return null

        val rows = ArrayList<SearchCandidate>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val row = parseTrackItem(item)
            if (row != null) {
                rows.add(row)
            }
        }
        return reconcileSingleVersions(rows)
    }

    private fun reconcileSingleVersions(rows: List<SearchCandidate>): List<AlternativeTrackCandidate> {
        val unversioned = rows.filter {
            it.version.isBlank() && AlternativeTrackText.title(it.title).versionSignature.isEmpty()
        }.groupBy { normalizedIsrc(it.candidate.isrc) }
        return rows.map { row ->
            val isrc = normalizedIsrc(row.candidate.isrc)
            val baseTitle = AlternativeTrackText.title(row.title)
            val corroborated = row.version == "Single Version" && isrc.isNotEmpty() &&
                baseTitle.versionSignature.isEmpty() && unversioned[isrc].orEmpty().any { peer ->
                    val a = row.candidate
                    val b = peer.candidate
                    val peerTitle = AlternativeTrackText.title(peer.title)
                    val aExplicit = a.explicit ?: baseTitle.explicitHint
                    val bExplicit = b.explicit ?: peerTitle.explicitHint
                    a.providerTrackId != b.providerTrackId && baseTitle.core == peerTitle.core &&
                        a.primaryArtists.flatMap(AlternativeTrackText::artistNames).toSet() ==
                        b.primaryArtists.flatMap(AlternativeTrackText::artistNames).toSet() &&
                        a.featuredArtists.flatMap(AlternativeTrackText::artistNames).toSet() + baseTitle.featuredArtists ==
                        b.featuredArtists.flatMap(AlternativeTrackText::artistNames).toSet() + peerTitle.featuredArtists &&
                        (aExplicit == null || bExplicit == null || aExplicit == bExplicit) &&
                        abs(a.durationSeconds - b.durationSeconds) <= 1
                }
            if (corroborated) row.candidate.copy(title = row.title) else row.candidate
        }
    }

    private fun normalizedIsrc(value: String): String =
        value.uppercase(Locale.ROOT).filter { it in 'A'..'Z' || it in '0'..'9' }

    private fun parseTrackItem(json: JSONObject): SearchCandidate? {
        val trackId = json.optString("id").takeIf { it.isNotBlank() && it != "null" } ?: return null
        val albumObj = json.optJSONObject("album")
        val albumId = albumObj?.optString("id")?.takeIf { it.isNotBlank() && it != "null" } ?: return null

        val title = json.optString("title").trim().takeIf { it.isNotEmpty() } ?: return null
        val performerObj = json.optJSONObject("performer")
        val performerName = performerObj?.optString("name")?.trim().orEmpty()
        val albumArtistName = albumObj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
        val artistsArr = json.optJSONArray("artists")

        val rawArtist = performerName.ifBlank { albumArtistName }.ifBlank {
            artistsArr?.optJSONObject(0)?.optString("name")?.trim().orEmpty()
        }
        if (rawArtist.isBlank()) return null

        val artistParts = FEATURING_CREDIT.split(rawArtist, limit = 2)
        val primaryArtist = if (
            artistParts.size == 1 &&
            albumArtistName.isNotBlank() &&
            !albumArtistName.equals("Various Artists", ignoreCase = true)
        ) {
            albumArtistName
        } else {
            artistParts.first().trim()
        }
        val featuredArtists = artistParts.drop(1).map { it.trim() }.filter { it.isNotEmpty() }

        val durationSec = json.optDouble("duration", 0.0)
        val duration = if (durationSec > 0.0) durationSec.toInt() else json.optInt("duration", 0)
        if (duration <= 0) return null

        val version = json.optString("version").trim().takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        val displayTitle = if (version.isNotEmpty() && !title.contains(version, ignoreCase = true)) {
            "$title ($version)"
        } else {
            title
        }

        val albumTitle = albumObj.optString("title").trim().takeIf { it != "null" }.orEmpty()
        val isrc = json.optString("isrc").trim().takeIf { it != "null" }.orEmpty().uppercase(Locale.ROOT)
        val parentalWarning = if (json.has("parental_warning")) json.optBoolean("parental_warning") else false
        val hires = json.optBoolean("hires", false)
        val year = albumObj.optString("release_date_original").take(4).toIntOrNull()
            ?: albumObj.optInt("year", 0).takeIf { it > 0 } ?: 0

        val candidate = AlternativeTrackCandidate(
            providerId = JUMO_PROVIDER_ID,
            providerTrackId = "$albumId:$trackId",
            title = displayTitle,
            primaryArtists = listOf(primaryArtist),
            featuredArtists = featuredArtists,
            album = albumTitle,
            durationSeconds = duration,
            explicit = parentalWarning,
            isrc = isrc,
            mediaToken = if (hires) "hires" else "",
            releaseYear = year
        )
        return SearchCandidate(candidate, title, version)
    }

    private fun parseAlbumTrackFetchUrl(body: String, wantedTrackId: String, format: String): String? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val tracksObj = root.optJSONObject("tracks") ?: return null
        val items = tracksObj.optJSONArray("items") ?: return null

        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id == wantedTrackId) {
                val fetchUrls = item.optJSONObject("fetchUrls")
                val url = fetchUrls?.optString(format)?.trim()
                if (!url.isNullOrBlank()) {
                    return url
                }
            }
        }
        return null
    }

    internal data class Manifest(
        val effectiveFormat: String,
        val contentKey: String,
        val urlTemplate: String,
        val segmentCount: Int,
        val preview: Boolean
    )

    private fun parseManifest(body: String): Manifest? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val qb = root.optJSONObject("qb") ?: return null

        val preview = qb.optBoolean("preview", false)
        val effectiveFormat = qb.optString("effective_format").ifBlank { qb.optString("format_id") }
        val contentKey = qb.optString("content_key")
        val urlTemplate = qb.optString("url_template")
        val nSegments = qb.optInt("n_segments", 0)

        if (contentKey.isBlank() || urlTemplate.isBlank() || nSegments <= 0) return null

        return Manifest(
            effectiveFormat = effectiveFormat,
            contentKey = contentKey,
            urlTemplate = urlTemplate,
            segmentCount = nSegments,
            preview = preview
        )
    }

    companion object {
        const val JUMO_PROVIDER_ID = "jumo"
        const val CIRCUIT = "jumo-qobuz"
        const val STREAM_TTL_MS = 5L * 60L * 60L * 1_000L
        private const val REGION_TTL_MS = 10L * 60L * 1_000L
        private const val REGION_TIMEOUT_MS = 1_500L
        private val FEATURING_CREDIT = Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+", RegexOption.IGNORE_CASE)
    }
}
