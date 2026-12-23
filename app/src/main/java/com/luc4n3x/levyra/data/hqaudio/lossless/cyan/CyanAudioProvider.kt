package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackCandidate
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
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONObject

internal class CyanAudioProvider(
    private val client: CyanClient,
    private val clock: () -> Long = System::currentTimeMillis,
    private val circuitBreaker: ProviderCircuitBreaker = ProviderCircuitBreaker(CIRCUIT, clock, failureThreshold = 3)
) : HighQualityAudioProvider {

    constructor(httpClientProvider: () -> OkHttpClient, clock: () -> Long = System::currentTimeMillis) : this(
        client = CyanClient(httpClientProvider, clock),
        clock = clock
    )

    constructor(httpClient: OkHttpClient, clock: () -> Long = System::currentTimeMillis) : this(
        client = CyanClient(httpClient, clock),
        clock = clock
    )

    override val id: String = CYAN_PROVIDER_ID
    override val displayName: String = "Cyan"
    override val lossless: Boolean = true
    override val supportsLookup: Boolean = false

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome = withContext(Dispatchers.IO) {
        if (page > 1) return@withContext ProviderSearchOutcome.Found(emptyList())

        val permit = circuitBreaker.acquire()
        if (permit == ProviderCircuitBreaker.Permit.REJECTED) {
            return@withContext ProviderSearchOutcome.Failed(ProviderFailure.CIRCUIT_OPEN)
        }

        var settled = false
        try {
            val started = clock()
            val response = try {
                client.search(query, REGION)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                return@withContext ProviderSearchOutcome.Failed(
                    recordRequestFailure(e, permit, timeoutReason = "TIMEOUT", networkReason = "NETWORK_ERROR")
                )
            }

            settled = true
            searchStatusFailure(response.status, permit)?.let {
                return@withContext ProviderSearchOutcome.Failed(it)
            }
            circuitBreaker.onSuccess(permit, clock() - started)

            val candidates = parseSearchResults(response.body)
                ?: return@withContext ProviderSearchOutcome.Failed(ProviderFailure.MALFORMED_RESPONSE)
            ProviderSearchOutcome.Found(candidates)
        } finally {
            if (!settled) circuitBreaker.release(permit)
        }
    }

    override suspend fun lookup(providerTrackId: String): ProviderLookupOutcome = ProviderLookupOutcome.Missing

    override suspend fun resolveStream(candidate: AlternativeTrackCandidate): ProviderStreamOutcome = withContext(Dispatchers.IO) {
        val asin = candidate.providerTrackId.takeIf { candidate.providerId == id && it.isNotBlank() }
            ?: return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.NO_MEDIA))

        val permit = circuitBreaker.acquire()
        if (permit == ProviderCircuitBreaker.Permit.REJECTED) {
            return@withContext ProviderStreamOutcome.Failed(ProviderFailure.CIRCUIT_OPEN)
        }

        var settled = false
        try {
            val started = clock()
            val resource = try {
                client.requestResource(asin, REGION)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                return@withContext ProviderStreamOutcome.Failed(
                    recordRequestFailure(e, permit, timeoutReason = "RESOURCE_TIMEOUT", networkReason = "RESOURCE_ERROR")
                )
            }

            val initSegment = try {
                client.fetchRange(resource.cdnUrl, resource.initRange)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                return@withContext ProviderStreamOutcome.Failed(
                    recordRequestFailure(e, permit, timeoutReason = "INIT_TIMEOUT", networkReason = "INIT_DOWNLOAD_ERROR")
                )
            }

            val initInfo = try {
                CyanContainer.parseInit(initSegment)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                circuitBreaker.onFailure(permit, "INIT_PARSE_ERROR")
                return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.UNSUPPORTED_CONTAINER))
            }

            val table = try {
                buildSegmentTable(resource)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                settled = true
                return@withContext ProviderStreamOutcome.Failed(
                    recordRequestFailure(e, permit, timeoutReason = "SEGMENT_TABLE_TIMEOUT", networkReason = "SEGMENT_TABLE_ERROR")
                )
            }
            if (table.isEmpty()) {
                settled = true
                circuitBreaker.onFailure(permit, "EMPTY_SEGMENT_TABLE")
                return@withContext ProviderStreamOutcome.Unavailable(listOf(StreamRejection.NO_MEDIA))
            }

            val spec = streamSpec(candidate, asin, resource, initInfo.copy(table = table))
            val streamUri = CyanStreamRegistry.register(spec)

            settled = true
            circuitBreaker.onSuccess(permit, clock() - started)
            ProviderStreamOutcome.Resolved(resolvedStream(candidate, spec, streamUri))
        } finally {
            if (!settled) circuitBreaker.release(permit)
        }
    }

    private suspend fun buildSegmentTable(resource: CyanResource): List<CyanContainer.TableEntry> = coroutineScope {
        resource.mediaRanges.map { range ->
            async {
                val head = client.fetchRange(resource.cdnUrl, headRangeOf(range))
                val info = CyanContainer.parseSegmentInfo(head)
                val byteLength = info.frameSizes.sumOf { it.toLong() }
                CyanContainer.TableEntry(byteLength, info.sampleCount.toLong())
            }
        }.awaitAll()
    }

    private fun headRangeOf(range: String): String {
        val dash = range.indexOf('-')
        val start = range.substring(0, dash).toLong()
        val end = range.substring(dash + 1).toLong()
        return "$start-${minOf(start + HEAD_FETCH_BYTES - 1L, end)}"
    }

    private fun streamSpec(
        candidate: AlternativeTrackCandidate,
        asin: String,
        resource: CyanResource,
        initInfo: CyanContainer.InitInfo
    ): CyanStreamSpec {
        val manifestId = "cyan:$asin:flac:${clock()}"
        return CyanStreamSpec(
            manifestId = manifestId,
            trackId = asin,
            contentKey = resource.trackKey,
            cdnUrl = resource.cdnUrl,
            initRange = resource.initRange,
            mediaRanges = resource.mediaRanges,
            initInfo = initInfo,
            durationSeconds = candidate.durationSeconds,
            bitDepth = initInfo.bitDepth,
            sampleRateHz = initInfo.sampleRateHz,
            contentLength = initInfo.totalAudioBytes,
            expiresAtMs = clock() + STREAM_TTL_MS
        )
    }

    private fun parseSearchResults(body: String): List<AlternativeTrackCandidate>? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val songs = root.optJSONArray("songs") ?: return null
        val candidates = ArrayList<AlternativeTrackCandidate>(songs.length())
        for (i in 0 until songs.length()) {
            val item = songs.optJSONObject(i) ?: continue
            val asin = item.optString("asin").trim().takeIf { it.isNotEmpty() && it != "null" } ?: continue
            val title = item.optString("title").trim().takeIf { it.isNotEmpty() && it != "null" } ?: continue
            val artist = item.optString("artist").trim().takeIf { it.isNotEmpty() && it != "null" } ?: continue
            val duration = item.optInt("duration", 0)
            if (duration <= 0) continue
            val (primaryArtist, featuredArtists) = splitArtist(artist)
            candidates.add(
                AlternativeTrackCandidate(
                    providerId = CYAN_PROVIDER_ID,
                    providerTrackId = asin,
                    title = title,
                    primaryArtists = listOf(primaryArtist),
                    featuredArtists = featuredArtists,
                    album = "",
                    durationSeconds = duration,
                    explicit = null,
                    isrc = "",
                    mediaToken = "",
                    releaseYear = 0
                )
            )
        }
        return candidates
    }

    private fun splitArtist(artist: String): Pair<String, List<String>> {
        val parts = FEATURING_CREDIT.split(artist, limit = 2)
        val primary = parts.first().trim()
        val featured = parts.drop(1).map { it.trim() }.filter { it.isNotEmpty() }
        return primary to featured
    }

    private fun resolvedStream(
        candidate: AlternativeTrackCandidate,
        spec: CyanStreamSpec,
        streamUri: String
    ): ResolvedHighQualityStream {
        val initInfo = spec.initInfo
        val tier = if (initInfo.bitDepth > 16 || initInfo.sampleRateHz > 48_000) {
            AudioQualityTier.LOSSLESS_HI_RES
        } else {
            AudioQualityTier.LOSSLESS
        }
        val estimatedKbps = if (candidate.durationSeconds > 0) {
            (initInfo.totalAudioBytes * 8L / (candidate.durationSeconds * 1000L)).toInt().coerceIn(128, 9216)
        } else {
            1411
        }
        return ResolvedHighQualityStream(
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
    }

    private fun searchStatusFailure(code: Int, permit: ProviderCircuitBreaker.Permit): ProviderFailure? = when {
        code == 429 -> recordRateLimited(permit)
        code == 403 -> recordForbidden(permit)
        code !in 200..299 -> { circuitBreaker.onFailure(permit, "HTTP_$code"); ProviderFailure.HTTP_ERROR }
        else -> null
    }

    private fun recordRequestFailure(
        error: Throwable,
        permit: ProviderCircuitBreaker.Permit,
        timeoutReason: String,
        networkReason: String
    ): ProviderFailure {
        val timeout = error is SocketTimeoutException || error is InterruptedIOException
        circuitBreaker.onFailure(permit, if (timeout) timeoutReason else networkReason)
        return if (timeout) ProviderFailure.TIMEOUT else ProviderFailure.NETWORK
    }

    private fun recordRateLimited(permit: ProviderCircuitBreaker.Permit): ProviderFailure {
        circuitBreaker.onRateLimitedAdaptive(15_000L)
        circuitBreaker.release(permit)
        return ProviderFailure.RATE_LIMITED
    }

    private fun recordForbidden(permit: ProviderCircuitBreaker.Permit): ProviderFailure {
        circuitBreaker.onFailure(permit, "HTTP_403")
        return ProviderFailure.FORBIDDEN
    }

    override fun reportLookupTimeout() {
        val permit = circuitBreaker.acquire()
        if (permit != ProviderCircuitBreaker.Permit.REJECTED) {
            circuitBreaker.onFailure(permit, "LOOKUP_TIMEOUT")
        }
    }

    override fun health(): List<ProviderBackendHealth> = listOf(circuitBreaker.snapshot(id))

    companion object {
        const val CYAN_PROVIDER_ID = "cyan"
        const val CIRCUIT = "cyan-qobuz"
        const val STREAM_TTL_MS = 10L * 60L * 1_000L
        private const val REGION = "GB"
        private const val HEAD_FETCH_BYTES = 64L * 1024L
        private val FEATURING_CREDIT = Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+", RegexOption.IGNORE_CASE)
    }
}