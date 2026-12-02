package com.luc4n3x.levyra.data.lastfm

import android.content.Context
import com.luc4n3x.levyra.data.TrackJson
import com.luc4n3x.levyra.data.YoutubeMusicDecades
import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackText
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatcher
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

internal data class LastFmChartEntry(
    val rank: Int,
    val title: String,
    val artist: String,
    val durationMs: Long
)

internal sealed interface LastFmChartPage {
    data class Found(val entries: List<LastFmChartEntry>) : LastFmChartPage
    data object RateLimited : LastFmChartPage
    data class Failed(val reason: String) : LastFmChartPage
}

internal object LastFmGenreChartParser {
    private val rankCell = Regex("class=\"chartlist-index\"[^>]*>\\s*(\\d+)")
    private val trackName = Regex("data-track-name=\"([^\"]*)\"")
    private val artistName = Regex("data-artist-name=\"([^\"]*)\"")
    private val nameCellTitle = Regex("class=\"chartlist-name\"[^>]*>\\s*<a\\b[^>]*?\\btitle=\"([^\"]*)\"")
    private val artistCellTitle = Regex("class=\"chartlist-artist\"[^>]*>\\s*<a\\b[^>]*?\\btitle=\"([^\"]*)\"")

    fun parseTagPage(body: String, rankOffset: Int = 0): LastFmChartPage {
        if (isLastFmChallenge(body)) return LastFmChartPage.Failed("challenge")
        val rows = lastFmHtmlWindows(body, "<tr", CHART_ROW_SPAN, "</tr>").filter { it.contains("chartlist-row") }.toList()
        if (rows.isEmpty()) return LastFmChartPage.Failed("no chart rows")
        val entries = rows.mapIndexedNotNull { index, row ->
            val title = firstValue(row, trackName, nameCellTitle) ?: return@mapIndexedNotNull null
            val artist = firstValue(row, artistName, artistCellTitle) ?: return@mapIndexedNotNull null
            val rank = rankCell.find(row)?.groupValues?.get(1)?.toIntOrNull() ?: (rankOffset + index + 1)
            LastFmChartEntry(rank = rank, title = title, artist = artist, durationMs = 0L)
        }
        if (entries.isEmpty()) return LastFmChartPage.Failed("unreadable chart rows")
        return LastFmChartPage.Found(entries.sortedBy { it.rank })
    }

    private fun firstValue(row: String, vararg patterns: Regex): String? = patterns.firstNotNullOfOrNull { pattern ->
        pattern.find(row)?.groupValues?.get(1)
            ?.let(AlternativeTrackText::decodeHtmlEntities)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }
}

internal object DeezerGenreChart {
    private val genreIds = mapOf(
        "pop" to 132, "hip-hop" to 116, "rap" to 116, "reggaeton" to 122, "rock" to 152,
        "dance" to 113, "house" to 113, "rnb" to 165, "alternative" to 85, "indie" to 85,
        "electronic" to 106, "folk" to 466, "reggae" to 144, "jazz" to 129, "country" to 84,
        "classical" to 98, "metal" to 464, "soul" to 169, "funk" to 169, "blues" to 153,
        "latin" to 197, "afrobeats" to 2, "amapiano" to 2, "k-pop" to 16
    )

    fun genreId(tag: String): Int? = genreIds[tag]

    fun parse(body: String): LastFmChartPage {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return LastFmChartPage.Failed("malformed")
        root.optJSONObject("error")?.let { error -> return LastFmChartPage.Failed("error ${error.optInt("code")}") }
        val items = root.optJSONArray("data") ?: return LastFmChartPage.Failed("no data")
        val entries = (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val title = item.optString("title_short").ifBlank { item.optString("title") }.trim()
            val artist = item.optJSONObject("artist")?.optString("name").orEmpty().trim()
            if (title.isBlank() || artist.isBlank()) return@mapNotNull null
            val seconds = item.optLong("duration").takeIf { it in 1L..3_600L } ?: 0L
            LastFmChartEntry(rank = item.optInt("position", index + 1), title = title, artist = artist, durationMs = seconds * 1_000L)
        }
        return LastFmChartPage.Found(entries.sortedBy { it.rank })
    }
}

internal fun lastFmHtmlWindows(html: String, marker: String, span: Int, end: String? = null): Sequence<String> =
    generateSequence(html.indexOf(marker).takeIf { it >= 0 }) { from -> html.indexOf(marker, from + marker.length).takeIf { it >= 0 } }
        .map { start ->
            val window = html.substring(start, minOf(html.length, start + span))
            val stop = if (end == null) -1 else window.indexOf(end)
            if (stop < 0) window else window.substring(0, stop + end.orEmpty().length)
        }

internal fun isLastFmChallenge(html: String): Boolean =
    lastFmHtmlWindows(html, "<title", CHALLENGE_TITLE_SPAN, "</title>").firstOrNull()?.contains("Client Challenge", ignoreCase = true) == true

internal fun lastFmTagPageRequest(tag: String, page: Int, section: String = "tracks", language: String = ""): Request {
    val url = LAST_FM_SITE_URL.toHttpUrl().newBuilder()
        .apply { if (language.isNotBlank()) addPathSegment(language) }
        .addPathSegment("tag")
        .addPathSegment(tag)
        .addPathSegment(section)
        .apply { if (page > 1) addQueryParameter("page", page.toString()) }
        .build()
    return lastFmPageRequest(url)
}

internal fun lastFmArtistPageRequest(artist: String, section: String): Request =
    lastFmPageRequest(LAST_FM_SITE_URL.toHttpUrl().newBuilder().addPathSegment("music").addPathSegment(artist).addPathSegment(section).build())

private fun lastFmPageRequest(url: okhttp3.HttpUrl): Request = Request.Builder().url(url)
    .header("User-Agent", CHART_PAGE_USER_AGENT)
    .header("Accept", "text/html")
    .header("Accept-Language", "en-US,en;q=0.9")
    .get()
    .build()

internal fun deezerGenreChartRequest(genreId: Int, limit: Int): Request =
    Request.Builder().url("$DEEZER_CHART_URL$genreId/tracks?limit=$limit").get().build()

internal suspend fun fetchLastFmHtml(httpClient: OkHttpClient, request: Request, prefixBytes: Long = 0L): String? = try {
    runInterruptible {
        httpClient.newCall(request).execute().use { response ->
            when {
                !response.isSuccessful -> null
                prefixBytes > 0L -> response.body.source().let { source ->
                    source.request(prefixBytes)
                    source.buffer.readUtf8(minOf(source.buffer.size, prefixBytes))
                }
                else -> response.body.string().takeIf { it.length <= MAX_CHART_RESPONSE_CHARS }
            }
        }
    }
} catch (error: CancellationException) {
    throw error
} catch (error: Throwable) {
    Timber.w(error, "Last.fm page failed: %s", request.url.encodedPath)
    null
}

internal suspend fun fetchChartPage(
    httpClient: OkHttpClient,
    request: Request,
    parse: (String) -> LastFmChartPage
): LastFmChartPage = try {
    runInterruptible {
        httpClient.newCall(request).execute().use { response ->
            when {
                response.code == 429 -> LastFmChartPage.RateLimited
                !response.isSuccessful -> LastFmChartPage.Failed("http ${response.code}")
                else -> response.body.string().takeIf { it.length <= MAX_CHART_RESPONSE_CHARS }?.let(parse)
                    ?: LastFmChartPage.Failed("oversized")
            }
        }
    }
} catch (error: CancellationException) {
    throw error
} catch (error: Throwable) {
    LastFmChartPage.Failed(error.javaClass.simpleName)
}

private const val LAST_FM_SITE_URL = "https://www.last.fm"
private const val DEEZER_CHART_URL = "https://api.deezer.com/chart/"
private const val CHART_PAGE_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
private const val MAX_CHART_RESPONSE_CHARS = 2 * 1024 * 1024
private const val CHART_ROW_SPAN = 16_000
private const val CHALLENGE_TITLE_SPAN = 200

internal object LastFmGenreTags {
    private val zoneTags = mapOf(
        "rap-drill" to listOf("hip-hop", "rap"),
        "elettronica" to listOf("electronic", "house"),
        "pop-global" to listOf("pop"),
        "rnb-soul" to listOf("rnb", "soul"),
        "rock-alt" to listOf("rock", "alternative"),
        "latino" to listOf("latin", "reggaeton"),
        "lofi-chill" to listOf("lo-fi", "chillout"),
        "anime-jpop" to listOf("j-pop", "anime"),
        "afrobeats" to listOf("afrobeats", "amapiano"),
        "chart-kpop" to listOf("k-pop"),
        "chart-metal" to listOf("metal"),
        "chart-indie" to listOf("indie"),
        "chart-jazz" to listOf("jazz")
    )

    private data class Rule(val keywords: List<String>, val tag: String)

    private val exclusiveRules = listOf(
        Rule(listOf("k-pop", "kpop", "к-поп"), "k-pop"),
        Rule(listOf("j-pop", "jpop"), "j-pop"),
        Rule(listOf("anime", "аниме"), "anime")
    )

    private val rules = listOf(
        Rule(listOf("hip-hop", "hip hop", "hiphop", "хип-хоп", "рэп", "rap"), "hip-hop"),
        Rule(listOf("r&b", "rnb", "r'n'b", "ритм-н-блюз"), "rnb"),
        Rule(listOf("soul", "соул"), "soul"),
        Rule(listOf("metal", "метал"), "metal"),
        Rule(listOf("punk", "панк"), "punk"),
        Rule(listOf("rock", "рок"), "rock"),
        Rule(listOf("indie", "инди"), "indie"),
        Rule(listOf("alternativ", "альтернатив"), "alternative"),
        Rule(listOf("electron", "elettronic", "elektron", "электрон"), "electronic"),
        Rule(listOf("dance", "танцев", "tanz"), "dance"),
        Rule(listOf("jazz", "джаз"), "jazz"),
        Rule(listOf("blues", "блюз"), "blues"),
        Rule(listOf("classical", "classica", "clasica", "musique classique", "klassik", "klasyczna", "klasicka", "klassisk musik", "klassieke muziek", "классическая", "классика"), "classical"),
        Rule(listOf("country", "кантри"), "country"),
        Rule(listOf("reggaeton", "реггетон"), "reggaeton"),
        Rule(listOf("reggae", "регги"), "reggae"),
        Rule(listOf("latin", "латин"), "latin"),
        Rule(listOf("folk", "фолк"), "folk"),
        Rule(listOf("disco", "диско"), "disco"),
        Rule(listOf("funk", "фанк"), "funk"),
        Rule(listOf("gospel", "госпел"), "gospel"),
        Rule(listOf("afro", "афро"), "afrobeats"),
        Rule(listOf("lo-fi", "lofi"), "lo-fi"),
        Rule(listOf("pop", "поп"), "pop")
    )

    fun forZone(zoneId: String): List<String> = zoneTags[zoneId].orEmpty()

    fun forCategory(category: ExploreCategory): List<String> =
        decadeOf(category)?.let { decade -> listOfNotNull(decadeTags[decade]) } ?: forCategoryTitle(category.title)

    fun decadeOf(category: ExploreCategory): Int? =
        category.takeIf { it.sectionIndex < 0 }?.let { YoutubeMusicDecades.decadeOf(it.title) }?.takeIf { it in decadeTags }

    private val decadeTags = mapOf(
        1950 to "50s", 1960 to "60s", 1970 to "70s", 1980 to "80s",
        1990 to "90s", 2000 to "00s", 2010 to "2010s", 2020 to "2020s"
    )

    fun forCategoryTitle(title: String): List<String> {
        val text = normalize(title)
        if (text.isBlank()) return emptyList()
        exclusiveRules.firstOrNull { rule -> rule.keywords.any { keyword -> startsWord(text, keyword) } }
            ?.let { rule -> return listOf(rule.tag) }
        val tags = rules
            .filter { rule -> rule.keywords.any { keyword -> startsWord(text, keyword) } }
            .map { it.tag }
            .distinct()
        val withoutShadowed = if ("reggaeton" in tags) tags - "reggae" else tags
        return withoutShadowed.take(MAX_TAGS)
    }

    private fun startsWord(text: String, keyword: String): Boolean {
        var start = text.indexOf(keyword)
        while (start >= 0) {
            val before = text.getOrNull(start - 1)
            if (before == null || !before.isLetter()) return true
            start = text.indexOf(keyword, start + 1)
        }
        return false
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")

    private val DIACRITICS = Regex("\\p{Mn}+")
    private const val MAX_TAGS = 2
}

internal fun interleaveLastFmCharts(charts: List<List<LastFmChartEntry>>, limit: Int): List<LastFmChartEntry> {
    if (limit <= 0) return emptyList()
    val seen = HashSet<String>()
    val result = ArrayList<LastFmChartEntry>(limit)
    val deepest = charts.maxOfOrNull { it.size } ?: 0
    for (depth in 0 until deepest) {
        for (chart in charts) {
            val entry = chart.getOrNull(depth) ?: continue
            if (seen.add(lastFmEntryKey(entry))) result += entry
            if (result.size >= limit) return result
        }
    }
    return result
}

internal fun lastFmEntryKey(entry: LastFmChartEntry): String =
    "${entry.artist.trim().lowercase(Locale.ROOT)}|${entry.title.trim().lowercase(Locale.ROOT)}"

internal fun acceptLastFmMatch(entry: LastFmChartEntry, candidate: Track?): Track? {
    if (candidate == null || candidate.id.isBlank() || candidate.title.isBlank()) return null
    if (entry.durationMs > 0L && candidate.durationMs > 0L &&
        abs(entry.durationMs - candidate.durationMs) > MAX_DURATION_DRIFT_MS
    ) return null
    val reference = Track(
        id = "lastfm:${lastFmEntryKey(entry)}",
        title = entry.title,
        artist = entry.artist,
        album = "",
        durationMs = entry.durationMs,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "Last.fm",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )
    return candidate.takeIf { SpotifyYouTubeMatcher.scoreMatch(reference, it) >= MIN_MATCH_SCORE }
}

private const val MAX_DURATION_DRIFT_MS = 30_000L
private const val LAST_FM_MEMORY_ENTRIES = 24

internal fun <V> lastFmMemoryCache(maxEntries: Int = LAST_FM_MEMORY_ENTRIES): MutableMap<String, V> =
    java.util.Collections.synchronizedMap(object : LinkedHashMap<String, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, V>?): Boolean = size > maxEntries
    })
private const val MIN_MATCH_SCORE = 0.82

class LastFmGenreChartRepository(context: Context) {
    private val appContext = context.applicationContext
    private val httpClient: OkHttpClient by lazy { LevyraHttpClientFactory.feeds(appContext) }
    private val cacheDir: File by lazy { File(appContext.cacheDir, CACHE_DIRECTORY) }
    private val memory: MutableMap<String, CachedChart> = lastFmMemoryCache()

    private data class CachedChart(val savedAtMs: Long, val tracks: List<Track>)

    suspend fun cached(tags: List<String>, languageCode: String): List<Track> = withContext(Dispatchers.IO) {
        readCache(cacheKey(normalizedTags(tags), languageCode))?.tracks.orEmpty()
    }

    suspend fun genreChart(
        tags: List<String>,
        languageCode: String,
        match: suspend (title: String, artist: String) -> Track?,
        onProgress: (List<Track>) -> Unit = {}
    ): List<Track> = withContext(Dispatchers.IO) {
        val cleanTags = normalizedTags(tags)
        if (cleanTags.isEmpty()) return@withContext emptyList()
        val key = cacheKey(cleanTags, languageCode)
        val stored = readCache(key)
        if (stored != null && System.currentTimeMillis() - stored.savedAtMs in 0 until CACHE_TTL_MS) {
            return@withContext stored.tracks
        }
        val pages = if (cleanTags.size * TAG_PAGE_SIZE >= CANDIDATE_POOL) 1 else 2
        val charts = coroutineScope {
            cleanTags.map { tag -> async { fetchTopTracks(tag, pages) } }.awaitAll()
        }
        val candidates = interleaveLastFmCharts(charts, CANDIDATE_POOL)
        if (candidates.isEmpty()) return@withContext stored?.tracks.orEmpty()
        val matched = matchInRankOrder(candidates, match, onProgress)
        if (matched.size >= MIN_CACHEABLE_TRACKS) {
            writeCache(key, CachedChart(System.currentTimeMillis(), matched))
            matched
        } else {
            stored?.tracks?.takeIf { it.size > matched.size } ?: matched
        }
    }

    private suspend fun matchInRankOrder(
        candidates: List<LastFmChartEntry>,
        match: suspend (title: String, artist: String) -> Track?,
        onProgress: (List<Track>) -> Unit
    ): List<Track> {
        val matched = LinkedHashMap<String, Track>()
        for (chunk in candidates.chunked(MATCH_CONCURRENCY)) {
            val results = coroutineScope {
                chunk.map { entry ->
                    async {
                        val candidate = try {
                            match(entry.title, entry.artist)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Throwable) {
                            Timber.d(error, "Last.fm chart match failed")
                            null
                        }
                        acceptLastFmMatch(entry, candidate)
                    }
                }.awaitAll()
            }
            results.filterNotNull().forEach { track -> matched.putIfAbsent(track.id, track) }
            onProgress(matched.values.take(CHART_SIZE))
            if (matched.size >= CHART_SIZE) break
        }
        return matched.values.take(CHART_SIZE)
    }

    private suspend fun fetchTopTracks(tag: String, pages: Int): List<LastFmChartEntry> {
        val entries = ArrayList<LastFmChartEntry>()
        for (page in 1..pages) {
            val offset = (page - 1) * TAG_PAGE_SIZE
            val result = fetchChartPage(httpClient, lastFmTagPageRequest(tag, page)) { body ->
                LastFmGenreChartParser.parseTagPage(body, offset)
            }
            if (result !is LastFmChartPage.Found || result.entries.isEmpty()) {
                Timber.w("Last.fm tag page %d unavailable for %s: %s", page, tag, result)
                break
            }
            entries += result.entries
        }
        if (entries.isNotEmpty()) return entries
        val genreId = DeezerGenreChart.genreId(tag) ?: return emptyList()
        return when (val fallback = fetchChartPage(httpClient, deezerGenreChartRequest(genreId, TAG_PAGE_SIZE), DeezerGenreChart::parse)) {
            is LastFmChartPage.Found -> fallback.entries
            else -> {
                Timber.w("Deezer genre chart fallback unavailable for %s: %s", tag, fallback)
                emptyList()
            }
        }
    }

    private fun normalizedTags(tags: List<String>): List<String> =
        tags.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct()

    private fun cacheKey(tags: List<String>, languageCode: String): String =
        tags.joinToString("+") + "@" + languageCode.trim().lowercase(Locale.ROOT)

    private fun cacheFile(key: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray(Charsets.UTF_8))
        return File(cacheDir, digest.joinToString("") { "%02x".format(it) } + ".json")
    }

    private fun readCache(key: String): CachedChart? {
        memory[key]?.let { return it }
        val file = cacheFile(key)
        if (!file.isFile) return null
        return runCatching {
            val json = JSONObject(file.readText())
            val items = json.optJSONArray("tracks") ?: JSONArray()
            val tracks = (0 until items.length()).mapNotNull { index ->
                items.optJSONObject(index)?.let(TrackJson::fromJson)
            }
            CachedChart(json.optLong("savedAtMs"), tracks).takeIf { it.tracks.isNotEmpty() }
        }.getOrNull()?.also { memory[key] = it }
    }

    private fun writeCache(key: String, chart: CachedChart) {
        memory[key] = chart
        runCatching {
            cacheDir.mkdirs()
            val payload = JSONObject()
                .put("savedAtMs", chart.savedAtMs)
                .put("tracks", JSONArray().apply { chart.tracks.forEach { put(TrackJson.toJson(it)) } })
            val target = cacheFile(key)
            val temporary = File(cacheDir, target.name + ".tmp")
            temporary.writeText(payload.toString())
            if (!temporary.renameTo(target)) {
                target.delete()
                temporary.renameTo(target)
            }
        }.onFailure { error -> Timber.w(error, "Last.fm chart cache write failed") }
    }

    private companion object {
        const val CACHE_DIRECTORY = "lastfm-genre-charts"
        const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        const val CHART_SIZE = 50
        const val TAG_PAGE_SIZE = 50
        const val CANDIDATE_POOL = 75
        const val MATCH_CONCURRENCY = 5
        const val MIN_CACHEABLE_TRACKS = 12
    }
}
