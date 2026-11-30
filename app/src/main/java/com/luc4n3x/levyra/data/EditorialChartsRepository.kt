package com.luc4n3x.levyra.data

import android.content.Context
import android.util.AtomicFile
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.data.spotify.SpotifyMetadataIndex
import com.luc4n3x.levyra.nexus.text.ReusableRegex
import com.luc4n3x.levyra.nexus.text.matches
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.brotli.BrotliInterceptor
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Reads Levyra's public, pre-normalized editorial ranking catalog.
 *
 * The source credential never enters the app, and neither do source page URLs or URIs. ISRC is retained as a public recording identity. Cover
 * artwork is the one published source-hosted asset: on-device lookups cannot match every charting
 * track, so the catalog carries the album cover and [publishedArtworkUrl] re-checks its host here
 * rather than trusting the publication guard alone.
 *
 * A single process-wide instance owns the remote refresh, memory snapshot and AtomicFile cache so
 * Home and Android Auto cannot race.
 */
internal class EditorialChartsRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshGuard = Any()
    private val storedSnapshotGuard = Any()
    private val cacheFile = AtomicFile(File(appContext.filesDir, CACHE_RELATIVE_PATH))
    private val validatorFile = File(appContext.filesDir, "$CACHE_RELATIVE_PATH.etag")
    private val httpClient = LevyraHttpClientFactory.media(appContext).newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .addInterceptor(BrotliInterceptor)
        .cache(Cache(File(appContext.cacheDir, HTTP_CACHE_DIRECTORY), HTTP_CACHE_BYTES))
        .build()

    @Volatile
    private var memorySnapshot: CatalogSnapshot? = null

    @Volatile
    private var refreshDeferred: Deferred<CatalogSnapshot?>? = null

    @Volatile
    private var lastRefreshFailureAt: Long = 0L

    @Volatile
    private var artworkIndex: Pair<CatalogSnapshot, Map<String, Track>>? = null

    @Volatile
    private var unusableStoredStamp: Long = 0L

    fun warm() {
        refreshAsync()
    }

    suspend fun topTracks(country: String, limit: Int): List<Track> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val snapshot = usableSnapshot(now) ?: refreshAsync().await() ?: return@withContext emptyList()
        if (snapshot.needsRefresh(now)) warm()
        snapshot.tracks(country, limit)
    }

    suspend fun cachedNewReleaseTracks(country: String, limit: Int, nativeOnly: Boolean = false): List<Track> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val snapshot = usableSnapshot(now)
        if (snapshot == null) {
            warm()
            return@withContext emptyList()
        }
        if (snapshot.needsRefresh(now)) warm()
        snapshot.newReleases(country, limit, nativeOnly)
    }

    suspend fun cachedExploreCollection(params: String, limit: Int): EditorialExploreCollection? =
        withContext(Dispatchers.IO) {
            if (params.isBlank()) return@withContext null
            val now = System.currentTimeMillis()
            val snapshot = usableSnapshot(now)
            if (snapshot == null) {
                warm()
                return@withContext null
            }
            if (snapshot.needsRefresh(now)) warm()
            snapshot.explore(params, limit)
        }

    suspend fun exploreCollection(params: String, limit: Int): EditorialExploreCollection? =
        withContext(Dispatchers.IO) {
            if (params.isBlank()) return@withContext null
            val now = System.currentTimeMillis()
            val snapshot = usableSnapshot(now) ?: refreshAsync().await() ?: return@withContext null
            if (snapshot.needsRefresh(now)) warm()
            snapshot.explore(params, limit)
        }

    suspend fun newReleaseTracks(country: String, limit: Int): List<Track> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val snapshot = usableSnapshot(now) ?: refreshAsync().await() ?: return@withContext emptyList()
        if (snapshot.needsRefresh(now)) warm()
        snapshot.newReleases(country, limit)
    }

    suspend fun newReleasesByMarket(limit: Int): Map<String, List<Track>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val snapshot = usableSnapshot(now) ?: return@withContext emptyMap()
        if (snapshot.needsRefresh(now)) warm()
        val safeLimit = limit.coerceIn(1, 100)
        snapshot.releaseByMarket
            .mapValues { (_, tracks) -> tracks.take(safeLimit) }
            .filterValues { it.isNotEmpty() }
    }

    suspend fun cachedArtworkIndex(): Map<String, Track> = withContext(Dispatchers.IO) {
        val snapshot = usableSnapshot(System.currentTimeMillis()) ?: return@withContext emptyMap()
        artworkIndex?.takeIf { it.first === snapshot }?.let { return@withContext it.second }
        val index = HashMap<String, Track>()
        (snapshot.byMarket.values.asSequence() + snapshot.releaseByMarket.values.asSequence())
            .flatten()
            .filter { it.thumbnailUrl.isNotBlank() }
            .forEach { track -> index.putIfAbsent(chartArtworkIdentity(track), track) }
        artworkIndex = snapshot to index
        index
    }

    suspend fun cachedSpotifyMetadata(track: Track): Track? = withContext(Dispatchers.IO) {
        metadataSnapshot()?.spotifyMetadata?.match(track)
    }

    suspend fun searchSpotifyMetadata(query: String, limit: Int): List<Track> = withContext(Dispatchers.IO) {
        metadataSnapshot()?.spotifyMetadata?.search(query, limit).orEmpty()
    }

    private fun metadataSnapshot(): CatalogSnapshot? {
        val now = System.currentTimeMillis()
        val snapshot = usableSnapshot(now)
        if (snapshot == null || snapshot.needsRefresh(now)) warm()
        return snapshot
    }

    suspend fun cachedAllMarkets(limit: Int): Map<String, List<Track>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val snapshot = usableSnapshot(now) ?: refreshAsync().await() ?: return@withContext emptyMap()
        if (snapshot.needsRefresh(now)) warm()
        val safeLimit = limit.coerceIn(1, 100)
        snapshot.byMarket
            .mapValues { (_, tracks) -> tracks.take(safeLimit) }
            .filterValues { it.isNotEmpty() }
    }

    private fun refreshAsync(): Deferred<CatalogSnapshot?> = synchronized(refreshGuard) {
        refreshDeferred?.takeIf { it.isActive }?.let { return@synchronized it }
        val now = System.currentTimeMillis()
        if (now - lastRefreshFailureAt in 0 until REFRESH_RETRY_TTL_MS) {
            return@synchronized CompletableDeferred(usableMemorySnapshot(now))
        }
        scope.async {
            val stored = usableSnapshot(System.currentTimeMillis())
            val fetched = fetchRemoteSnapshot(skipUnchanged = stored != null)
            if (fetched === RemoteCatalog.Unchanged) {
                lastRefreshFailureAt = System.currentTimeMillis()
                stored
            } else if (fetched is RemoteCatalog.Fresh) {
                val remote = fetched.snapshot
                val remoteJson = fetched.json
                val merged = if (
                    remote.exploreByParams.isEmpty() &&
                    stored?.exploreByParams?.isNotEmpty() == true
                ) {
                    readStoredJson()?.let { storedJson ->
                        mergeExploreCollectionsFromFallback(primaryJson = remoteJson, fallbackJson = storedJson)
                    }?.let { mergedJson ->
                        EditorialCatalogParser.parse(
                            body = mergedJson,
                            loadedAt = System.currentTimeMillis()
                        )?.let { it to mergedJson }
                    }
                } else {
                    null
                }
                val selected = merged?.first ?: if (remote.exploreByParams.isEmpty() && stored?.exploreByParams?.isNotEmpty() == true) {
                    remote.copy(exploreByParams = stored.exploreByParams)
                } else {
                    remote
                }
                if (persist(merged?.second ?: remoteJson)) storeValidator(fetched.validator)
                replaceMemorySnapshot(selected)
                lastRefreshFailureAt = 0L
                selected
            } else {
                lastRefreshFailureAt = System.currentTimeMillis()
                stored
            }
        }.also { created ->
            refreshDeferred = created
            created.invokeOnCompletion {
                synchronized(refreshGuard) {
                    if (refreshDeferred === created) refreshDeferred = null
                }
            }
        }
    }

    private fun usableSnapshot(now: Long): CatalogSnapshot? {
        usableMemorySnapshot(now)?.let { return it }
        synchronized(storedSnapshotGuard) {
            usableMemorySnapshot(now)?.let { return it }
            val storedStamp = cacheFile.baseFile.lastModified()
            if (storedStamp == 0L || storedStamp == unusableStoredStamp) return null
            val stored = readStoredSnapshot(now)
            if (stored == null) {
                unusableStoredStamp = storedStamp
                return null
            }
            replaceMemorySnapshot(stored)
            return stored
        }
    }

    private fun usableMemorySnapshot(now: Long): CatalogSnapshot? {
        val cached = memorySnapshot ?: return null
        if (cached.isUsable(now)) return cached
        replaceMemorySnapshot(null)
        return null
    }

    private fun replaceMemorySnapshot(snapshot: CatalogSnapshot?) {
        memorySnapshot = snapshot
        if (artworkIndex?.first !== snapshot) artworkIndex = null
    }

    private suspend fun fetchRemoteSnapshot(skipUnchanged: Boolean): RemoteCatalog? =
        suspendCancellableCoroutine { continuation ->
            val request = Request.Builder()
                .url(CATALOG_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "Levyra/${BuildConfig.VERSION_NAME} Android")
                .cacheControl(CacheControl.Builder().maxAge(0, TimeUnit.SECONDS).build())
                .build()
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    val snapshot = runCatching {
                        response.use { current ->
                            if (!current.isSuccessful) return@use null
                            val validator = current.header("ETag")
                            if (
                                skipUnchanged &&
                                current.networkResponse?.code == HTTP_NOT_MODIFIED &&
                                validator != null &&
                                validator == storedValidator()
                            ) {
                                return@use RemoteCatalog.Unchanged
                            }
                            val body = current.body
                            val bytes = body.byteStream().readBounded(MAX_CATALOG_BYTES) ?: return@use null
                            if (bytes.isEmpty()) return@use null
                            val json = bytes.toString(StandardCharsets.UTF_8)
                            EditorialCatalogParser.parse(
                                body = json,
                                loadedAt = System.currentTimeMillis(),
                            )?.let { RemoteCatalog.Fresh(it, json, validator) }
                        }
                    }.getOrNull()
                    if (continuation.isActive) continuation.resume(snapshot)
                }
            })
        }

    private fun readStoredJson(): String? = runCatching {
        cacheFile.openRead().use { it.readBounded(MAX_CATALOG_BYTES) }
    }.getOrNull()?.toString(StandardCharsets.UTF_8)

    private fun readStoredSnapshot(now: Long): CatalogSnapshot? {
        val json = readStoredJson() ?: return null
        val snapshot = EditorialCatalogParser.parse(
            body = json,
            loadedAt = now,
        ) ?: return null
        return snapshot.takeIf { it.isUsable(now) }
    }

    private fun persist(body: String): Boolean {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size !in 1..MAX_CATALOG_BYTES) return false
        val stream = runCatching { cacheFile.startWrite() }.getOrNull() ?: return false
        return try {
            stream.write(bytes)
            stream.fd.sync()
            cacheFile.finishWrite(stream)
            true
        } catch (error: Throwable) {
            cacheFile.failWrite(stream)
            Timber.w(error, "Unable to persist editorial chart catalog")
            false
        }
    }

    private fun storedValidator(): String? = runCatching { validatorFile.readText() }.getOrNull()

    private fun storeValidator(validator: String?) {
        runCatching {
            if (validator.isNullOrBlank()) validatorFile.delete() else validatorFile.writeText(validator)
        }
    }

    private fun InputStream.readBounded(maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private sealed interface RemoteCatalog {
        class Fresh(val snapshot: CatalogSnapshot, val json: String, val validator: String?) : RemoteCatalog
        data object Unchanged : RemoteCatalog
    }

    companion object {
        @Volatile
        private var instance: EditorialChartsRepository? = null

        fun get(context: Context): EditorialChartsRepository {
            return instance ?: synchronized(this) {
                instance ?: EditorialChartsRepository(context.applicationContext).also { instance = it }
            }
        }

        private const val CACHE_RELATIVE_PATH = "editorial/charts-v2.json"
        private const val HTTP_CACHE_DIRECTORY = "levyra_editorial_http"
        private const val HTTP_CACHE_BYTES = 4L * 1024L * 1024L
        private const val REFRESH_RETRY_TTL_MS = 5L * 60L * 1000L
        private const val MAX_CATALOG_BYTES = 4 * 1024 * 1024
        private const val HTTP_NOT_MODIFIED = 304
        private const val CATALOG_URL =
            "https://raw.githubusercontent.com/LUC4N3X/Levyra-deepsound/editorial-data/catalog/editorial.json"
    }
}

internal data class EditorialExploreCollection(
    val params: String,
    val kind: String,
    val title: String,
    val artworkUrl: String,
    val tracks: List<Track>,
)

internal data class CatalogSnapshot(
    val byMarket: Map<String, List<Track>>,
    val releaseByMarket: Map<String, List<Track>>,
    val exploreByParams: Map<String, EditorialExploreCollection>,
    val generatedAtMs: Long,
    val loadedAt: Long,
    val metadataTracks: List<Track> = emptyList(),
) {
    val spotifyMetadata: SpotifyMetadataIndex by lazy { SpotifyMetadataIndex(metadataTracks) }
    fun isUsable(now: Long): Boolean {
        val age = now - generatedAtMs
        return age in -MAX_FUTURE_SKEW_MS..MAX_CATALOG_AGE_MS
    }

    fun needsRefresh(now: Long): Boolean = now - generatedAtMs > REFRESH_AFTER_MS

    fun tracks(country: String, limit: Int): List<Track> {
        val market = country.trim().uppercase(Locale.ROOT).takeIf { it.length == 2 } ?: DEFAULT_MARKET
        return byMarket[market].orEmpty().take(limit.coerceIn(1, MAX_TRACKS_PER_MARKET))
    }

    fun newReleases(country: String, limit: Int, nativeOnly: Boolean = false): List<Track> {
        val market = country.trim().uppercase(Locale.ROOT).takeIf { it.length == 2 } ?: DEFAULT_MARKET
        val localized = releaseByMarket[market].orEmpty()
        val fallback = if (nativeOnly) emptyList() else releaseByMarket["US"].orEmpty()
        return localized.ifEmpty { fallback }.take(limit.coerceIn(1, MAX_TRACKS_PER_MARKET))
    }

    fun explore(params: String, limit: Int): EditorialExploreCollection? {
        val collection = exploreByParams[params] ?: return null
        return collection.copy(tracks = collection.tracks.take(limit.coerceIn(1, MAX_TRACKS_PER_MARKET)))
    }

    private companion object {
        const val DEFAULT_MARKET = "IT"
        const val MAX_TRACKS_PER_MARKET = 100
        const val REFRESH_AFTER_MS = 30L * 60L * 1000L
        const val MAX_CATALOG_AGE_MS = 48L * 60L * 60L * 1000L
        const val MAX_FUTURE_SKEW_MS = 10L * 60L * 1000L
    }
}

internal object EditorialCatalogParser {
    private val PUBLISHED_YOUTUBE_BROWSE_PARAMS = ReusableRegex("[A-Za-z0-9_./=+\\-]+")
    private val METADATA_COLLECTION_KINDS = setOf("chart", "release", "editorial", "mood", "genre")

    fun parse(body: String, loadedAt: Long): CatalogSnapshot? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        if (root.optInt("schemaVersion", -1) != SUPPORTED_SCHEMA_VERSION) return null
        val generatedAtMs = parseInstant(root.optString("generatedAt")) ?: return null
        val collections = root.optJSONArray("collections") ?: return null
        val byMarket = LinkedHashMap<String, List<Track>>()
        val releaseByMarket = LinkedHashMap<String, List<Track>>()
        val exploreByParams = LinkedHashMap<String, EditorialExploreCollection>()
        val metadataTracks = ArrayList<Track>()
        for (index in 0 until collections.length()) {
            val collection = collections.optJSONObject(index) ?: continue
            val kind = collection.optString("kind").trim().lowercase(Locale.ROOT)
            val tracks = parseTracks(collection.optJSONArray("tracks"), kind)
            if (tracks.isEmpty()) continue
            if (kind in METADATA_COLLECTION_KINDS) {
                metadataTracks.addAll(tracks)
            }
            when (kind) {
                "chart", "release" -> {
                    val market = collection.optString("market")
                        .trim()
                        .uppercase(Locale.ROOT)
                        .takeIf { it.length == 2 }
                        ?: continue
                    if (kind == "release") releaseByMarket[market] = tracks else byMarket[market] = tracks
                }
                "mood", "genre" -> {
                    val params = publishedYoutubeBrowseParams(collection.optString("youtubeParams"))
                    if (params.isBlank()) continue
                    exploreByParams.putIfAbsent(
                        params,
                        EditorialExploreCollection(
                            params = params,
                            kind = kind,
                            title = collection.optString("title").trim(),
                            artworkUrl = publishedArtworkUrl(collection.optString("artworkUrl")),
                            tracks = tracks,
                        )
                    )
                }
            }
        }
        if (byMarket.isEmpty()) return null
        return CatalogSnapshot(
            byMarket = byMarket,
            releaseByMarket = releaseByMarket,
            exploreByParams = exploreByParams,
            generatedAtMs = generatedAtMs,
            loadedAt = loadedAt,
            metadataTracks = metadataTracks.distinctBy { it.id }.take(10_000),
        )
    }

    private fun parseTracks(items: JSONArray?, kind: String): List<Track> {
        if (items == null) return emptyList()
        val tracks = ArrayList<Track>(minOf(items.length(), MAX_TRACKS_PER_MARKET))
        val releaseCollection = kind.equals("release", ignoreCase = true)
        val discoveryCollection = kind == "mood" || kind == "genre"
        val digest = MessageDigest.getInstance("SHA-256")
        for (index in 0 until items.length()) {
            if (tracks.size >= MAX_TRACKS_PER_MARKET) break
            val item = items.optJSONObject(index) ?: continue
            val title = item.optString("title").trim()
            val artist = parseArtists(item.optJSONArray("artists"))
            if (title.isBlank() || artist.isBlank()) continue
            val album = item.optJSONObject("album")
            val releaseDate = album?.optString("releaseDate").orEmpty().trim()
            val albumType = album?.optString("type").orEmpty().trim().lowercase(Locale.ROOT)
            val albumTotalTracks = album?.optInt("totalTracks", 0)?.coerceAtLeast(0) ?: 0
            val identity = chartIdentity(digest, "$title|$artist")
            val catalogTrackId = publishedCatalogTrackId(item.optString("id"))
                .ifBlank { "chart-${identity.id}" }
            val palette = PALETTES[identity.seed % PALETTES.size]
            val artwork = publishedArtworkUrl(item.optString("artworkUrl"))
            val youtubeMusic = item.optJSONObject("youtubeMusic")
            val genericYoutubeConfidence = youtubeMusic?.optInt("confidence", 0)?.coerceIn(0, 100) ?: 0
            val youtubeAudioConfidence = youtubeMusic
                ?.optInt("audioConfidence", genericYoutubeConfidence)
                ?.coerceIn(0, 100)
                ?: 0
            val youtubeVideoConfidence = youtubeMusic
                ?.optInt("videoConfidence", genericYoutubeConfidence)
                ?.coerceIn(0, 100)
                ?: 0
            val youtubeAudioVideoId = publishedYoutubeVideoId(youtubeMusic?.optString("audioVideoId"))
                .takeIf { youtubeAudioConfidence >= MIN_AUDIO_MAPPING_CONFIDENCE }
                .orEmpty()
            val youtubeOfficialVideoId = publishedYoutubeVideoId(youtubeMusic?.optString("videoId"))
                .takeIf {
                    youtubeAudioVideoId.isNotBlank() &&
                        youtubeVideoConfidence >= MIN_OFFICIAL_VIDEO_CONFIDENCE
                }
                .orEmpty()
            val youtubePlaybackId = youtubeAudioVideoId
            val albumBrowseId = publishedYoutubeBrowseId(youtubeMusic?.optString("albumBrowseId"))
            val artistBrowseId = publishedYoutubeBrowseId(youtubeMusic?.optString("artistBrowseId"))
            val youtubeConfidence = maxOf(
                genericYoutubeConfidence,
                youtubeAudioConfidence,
                youtubeVideoConfidence,
            )
            tracks += Track(
                id = catalogTrackId,
                title = title,
                artist = artist,
                album = album?.optString("name").orEmpty().trim().ifBlank {
                    when {
                        releaseCollection -> title
                        discoveryCollection -> ""
                        else -> EDITORIAL_ALBUM
                    }
                },
                durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L),
                streamUrl = "",
                videoUrl = youtubePlaybackId
                    .takeIf(String::isNotBlank)
                    ?.let { "https://www.youtube.com/watch?v=$it" }
                    .orEmpty(),
                thumbnailUrl = artwork,
                largeThumbnailUrl = artwork,
                source = when {
                    releaseCollection -> EDITORIAL_RELEASE_SOURCE
                    discoveryCollection -> EDITORIAL_DISCOVERY_SOURCE
                    else -> EDITORIAL_SOURCE
                },
                moodTags = when {
                    releaseCollection -> setOf("new-release", "editorial")
                    discoveryCollection -> setOf(kind, "editorial")
                    else -> setOf("hit", "chart")
                },
                energy = 70,
                vocal = 55,
                replayScore = if (releaseCollection) 90 else 95,
                cacheScore = 88,
                accentStart = palette.first,
                accentEnd = palette.second,
                releaseDate = releaseDate,
                albumType = albumType,
                trackTotal = albumTotalTracks,
                trackNumber = item.optInt("trackNumber", 0).coerceAtLeast(0),
                discNumber = item.optInt("discNumber", 0).coerceAtLeast(0),
                year = releaseDate.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty(),
                explicit = item.optBoolean("explicit", false),
                isrc = item.optString("isrc").uppercase(Locale.ROOT).filter(Char::isLetterOrDigit),
                albumBrowseId = albumBrowseId,
                artistBrowseIds = listOfNotNull(artistBrowseId.takeIf(String::isNotBlank)),
                counterpartVideoId = youtubeOfficialVideoId,
                // videoType describes the identity in videoUrl. The official OMV is a
                // counterpart, while the primary playback identity remains the ATV.
                videoType = youtubeAudioVideoId.takeIf(String::isNotBlank)
                    ?.let { "MUSIC_VIDEO_TYPE_ATV" }
                    .orEmpty(),
                audioVideoId = youtubeAudioVideoId,
                metadataProvider = when {
                    releaseCollection && youtubePlaybackId.isNotBlank() -> "$EDITORIAL_RELEASE_SOURCE + YouTube Music"
                    releaseCollection -> EDITORIAL_RELEASE_SOURCE
                    discoveryCollection && youtubePlaybackId.isNotBlank() -> "$EDITORIAL_DISCOVERY_SOURCE + YouTube Music"
                    discoveryCollection -> EDITORIAL_DISCOVERY_SOURCE
                    youtubePlaybackId.isNotBlank() -> "$EDITORIAL_SOURCE + YouTube Music"
                    else -> EDITORIAL_SOURCE
                },
                metadataConfidence = if (youtubePlaybackId.isBlank()) 94 else youtubeConfidence,
            )
        }
        return tracks.distinctBy { it.id }
    }

    /**
     * Accepts a published cover URL only when it is HTTPS on the source's image CDN.
     *
     * The catalog is fetched from a remote branch, so the publication guard is not the only thing
     * standing between it and the image loader: an unexpected or tampered payload must not be able to
     * point Coil at an arbitrary host, embed credentials, or pin a custom port. A rejected value
     * degrades to on-device artwork lookup rather than failing the row.
     */
    private fun publishedCatalogTrackId(value: String?): String {
        val normalized = value.orEmpty().trim()
        return normalized.takeIf {
            it.length in 1..128 && it.matches(PublishedTokenPattern)
        }.orEmpty()
    }

    private fun publishedYoutubeVideoId(value: String?): String {
        val normalized = value.orEmpty().trim()
        return normalized.takeIf { it.matches(PublishedVideoIdPattern) }.orEmpty()
    }

    private fun publishedYoutubeBrowseId(value: String?): String {
        val normalized = value.orEmpty().trim()
        return normalized.takeIf { it.length <= 128 && it.matches(PublishedTokenPattern) }.orEmpty()
    }

    private fun publishedYoutubeBrowseParams(value: String?): String {
        val normalized = value.orEmpty().trim()
        return normalized.takeIf {
            it.length <= 1024 && PUBLISHED_YOUTUBE_BROWSE_PARAMS.matches(it)
        }.orEmpty()
    }

    internal fun publishedArtworkUrl(value: String?): String {
        val normalized = value.orEmpty().trim()
        if (normalized.isEmpty() || normalized.length > MAX_ARTWORK_URL_LENGTH) return ""
        if (!normalized.startsWith("https://", ignoreCase = true)) return ""
        val url = normalized.toHttpUrlOrNull() ?: return ""
        if (url.scheme != "https") return ""
        if (url.port != HTTPS_DEFAULT_PORT) return ""
        if (url.encodedUsername.isNotEmpty() || url.encodedPassword.isNotEmpty()) return ""
        if (normalized.contains('@')) return ""
        val host = url.host.lowercase(Locale.ROOT)
        val allowed = host == "i.scdn.co" ||
            host.endsWith(".scdn.co") ||
            host == "image-cdn-ak.spotifycdn.com"
        return if (allowed) normalized else ""
    }

    private fun parseArtists(items: JSONArray?): String {
        if (items == null) return ""
        return buildList {
            for (index in 0 until items.length()) {
                val name = items.optJSONObject(index)?.optString("name").orEmpty().trim()
                if (name.isNotBlank()) add(name)
            }
        }.distinct().joinToString(", ")
    }

    private fun parseInstant(value: String): Long? {
        return try {
            Instant.parse(value.trim()).toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun chartIdentity(digest: MessageDigest, value: String): ChartIdentity {
        val hash = digest.digest(value.toByteArray(StandardCharsets.UTF_8))
        var seed = 0
        val id = CharArray(CHART_IDENTITY_BYTES * 2)
        for (index in 0 until CHART_IDENTITY_BYTES) {
            val byte = hash[index].toInt() and 0xFF
            if (index < 4) seed = (seed shl 8) or byte
            id[index * 2] = HEX_DIGITS[byte ushr 4]
            id[index * 2 + 1] = HEX_DIGITS[byte and 0x0F]
        }
        return ChartIdentity(seed = seed and Int.MAX_VALUE, id = String(id))
    }

    private data class ChartIdentity(val seed: Int, val id: String)

    private const val SUPPORTED_SCHEMA_VERSION = 1
    private const val CHART_IDENTITY_BYTES = 8
    private const val HEX_DIGITS = "0123456789abcdef"
    private const val MAX_TRACKS_PER_MARKET = 100
    private const val EDITORIAL_SOURCE = "Levyra Editorial"
    private const val EDITORIAL_RELEASE_SOURCE = "Levyra Editorial Releases"
    private const val EDITORIAL_DISCOVERY_SOURCE = "Levyra Editorial Discovery"
    private const val EDITORIAL_ALBUM = "Levyra Top 50"
    private const val MAX_ARTWORK_URL_LENGTH = 512
    private const val HTTPS_DEFAULT_PORT = 443
    private const val MIN_AUDIO_MAPPING_CONFIDENCE = 82
    private const val MIN_OFFICIAL_VIDEO_CONFIDENCE = 90

    private val PALETTES = listOf(
        0xFF00E5FF.toInt() to 0xFF7B42FF.toInt(),
        0xFF1B5CFF.toInt() to 0xFFFF4FD8.toInt(),
        0xFFFF7A18.toInt() to 0xFF8E57FF.toInt(),
        0xFF00D4A6.toInt() to 0xFFFF3B5C.toInt(),
        0xFFFFB000.toInt() to 0xFF00E5FF.toInt(),
    )
}


internal fun mergeExploreCollectionsFromFallback(
    primaryJson: String,
    fallbackJson: String
): String? = runCatching {
    val primary = JSONObject(primaryJson)
    val fallback = JSONObject(fallbackJson)
    val primaryCollections = primary.optJSONArray("collections") ?: return@runCatching null
    val fallbackCollections = fallback.optJSONArray("collections") ?: return@runCatching null

    var primaryHasExplore = false
    for (index in 0 until primaryCollections.length()) {
        val kind = primaryCollections.optJSONObject(index)
            ?.optString("kind")
            .orEmpty()
            .trim()
            .lowercase(Locale.ROOT)
        if (kind == "mood" || kind == "genre") {
            primaryHasExplore = true
            break
        }
    }
    if (primaryHasExplore) return@runCatching primary.toString()

    for (index in 0 until fallbackCollections.length()) {
        val collection = fallbackCollections.optJSONObject(index) ?: continue
        val kind = collection.optString("kind").trim().lowercase(Locale.ROOT)
        if (kind == "mood" || kind == "genre") {
            primaryCollections.put(JSONObject(collection.toString()))
        }
    }
    primary.toString()
}.getOrNull()

private val PublishedTokenPattern = ReusableRegex("[A-Za-z0-9_-]+")
private val PublishedVideoIdPattern = ReusableRegex("[A-Za-z0-9_-]{11}")
