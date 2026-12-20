package com.luc4n3x.levyra.data.hqaudio

import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

fun interface IsrcEnricher {
    suspend fun isrcFor(query: AlternativeTrackQuery): String

    fun cachedIsrcFor(query: AlternativeTrackQuery): String = ""
}

class MusicBrainzIsrcResolver(
    private val exchange: ProviderHttpExchange,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L }
) : IsrcEnricher {

    private val gate = Mutex()

    private var lastRequestAt: Long? = null
    private val cache = object : LinkedHashMap<String, Pair<String, Long>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<String, Long>>) =
            size > MAX_CACHE_ENTRIES
    }

    override suspend fun isrcFor(query: AlternativeTrackQuery): String {
        val title = normalizeText(query.title)
        val artist = normalizeText(query.artist)
        if (title.isBlank() || artist.isBlank() || query.durationMs <= 0L) return ""
        val key = cacheKey(title, artist, query.durationMs)
        readCache(key)?.let { return it }
        return withTimeoutOrNull(TOTAL_BUDGET_MS) {
            gate.withLock {
                readCache(key)?.let { return@withLock it }
                val isrc = resolve(query, title, artist)
                if (isrc.isNotEmpty()) synchronized(cache) { cache[key] = isrc to clock() }
                isrc
            }
        }.orEmpty()
    }

    override fun cachedIsrcFor(query: AlternativeTrackQuery): String =
        readCache(cacheKey(normalizeText(query.title), normalizeText(query.artist), query.durationMs)).orEmpty()

    private fun cacheKey(title: String, artist: String, durationMs: Long): String = "$title|$artist|$durationMs"

    private fun readCache(key: String): String? = synchronized(cache) {
        val (isrc, storedAt) = cache[key] ?: return@synchronized null
        if (clock() - storedAt in 0..CACHE_TTL_MS) isrc else {
            cache.remove(key)
            null
        }
    }

    private suspend fun resolve(query: AlternativeTrackQuery, title: String, artist: String): String {
        val low = (query.durationMs - DURATION_TOLERANCE_MS).coerceAtLeast(0L)
        val high = query.durationMs + DURATION_TOLERANCE_MS
        val lucene = "recording:\"${lucene(query.title)}\" AND artist:\"${lucene(query.artist)}\" AND dur:[$low TO $high]"
        val page = getJson("$BASE/recording?query=${encode(lucene)}&fmt=json&limit=$SEARCH_LIMIT") ?: return ""
        val recordings = page.optJSONArray("recordings") ?: return ""
        val lastScore = recordings.optJSONObject(recordings.length() - 1)?.optInt("score") ?: 0
        if (page.optInt("count") > recordings.length() && lastScore >= MIN_SCORE) return ""
        val matchingIds = buildSet {
            for (index in 0 until recordings.length()) {
                val recording = recordings.optJSONObject(index) ?: continue
                if (recording.optInt("score") < MIN_SCORE) continue
                val length = recording.optLong("length", -1L)
                if (length !in low..high) continue
                if (normalizeText(recording.optString("title")) != title || !hasArtist(recording, artist)) continue
                val id = recording.optString("id")
                if (MBID.matches(id)) add(id)
            }
        }
        val mbid = matchingIds.singleOrNull() ?: return ""
        val isrcs = getJson("$BASE/recording/$mbid?inc=isrcs&fmt=json")?.optJSONArray("isrcs") ?: return ""
        return (0 until isrcs.length())
            .map { isrcs.optString(it).uppercase(Locale.ROOT) }
            .filter(ISRC::matches)
            .distinct()
            .singleOrNull().orEmpty()
    }

    private suspend fun getJson(url: String): JSONObject? {
        repeat(MAX_ATTEMPTS) { attempt ->
            val response = try {
                pace()
                exchange.execute(ProviderHttpRequest(url, HEADERS, MAX_BODY_BYTES))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                null
            }
            if (response != null && response.isSuccessful) {
                return runCatching { JSONObject(response.bodyText) }.getOrNull()
            }
            val transient = response == null || response.code == 429 || response.code in 500..599
            if (!transient || attempt == MAX_ATTEMPTS - 1) return null
            delay(BACKOFF_MS)
        }
        return null
    }

    private suspend fun pace() {
        lastRequestAt?.let { previous ->
            val elapsed = clock() - previous
            val wait = MIN_SPACING_MS - elapsed.coerceAtLeast(0L)
            if (wait > 0) delay(wait)
        }
        lastRequestAt = clock()
    }

    companion object {
        val shared: IsrcEnricher by lazy {
            MusicBrainzIsrcResolver(OkHttpProviderExchange(HighQualityProviderHttpClient::client))
        }

        private const val BASE = "https://musicbrainz.org/ws/2"
        private const val SEARCH_LIMIT = 5
        private const val MIN_SCORE = 90
        private const val DURATION_TOLERANCE_MS = 3_000L
        private const val MAX_BODY_BYTES = 64 * 1024
        private const val MAX_ATTEMPTS = 2
        private const val BACKOFF_MS = 700L
        private const val MIN_SPACING_MS = 1_100L
        private const val TOTAL_BUDGET_MS = 4_000L
        private const val CACHE_TTL_MS = 24 * 60 * 60 * 1000L
        private const val MAX_CACHE_ENTRIES = 400
        private val MBID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
        private val ISRC = Regex("[A-Z]{2}[A-Z0-9]{3}[0-9]{7}")
        private val HEADERS = mapOf(
            "User-Agent" to "Levyra/1.0 (https://github.com/LUC4N3X/Levyra-deepsound)",
            "Accept" to "application/json"
        )

        private fun hasArtist(recording: JSONObject, artist: String): Boolean {
            val credits = recording.optJSONArray("artist-credit") ?: return false
            val names = (0 until credits.length()).mapNotNull { credits.optJSONObject(it) }
            return names.any { normalizeText(it.optString("name")) == artist } ||
                normalizeText(names.joinToString("") { it.optString("name") + it.optString("joinphrase") }) == artist
        }

        private fun normalizeText(value: String): String = buildString {
            var previousSpace = false
            for (char in value.lowercase(Locale.ROOT)) {
                if (char.isLetterOrDigit()) {
                    append(char)
                    previousSpace = false
                } else if (!previousSpace && isNotEmpty()) {
                    append(' ')
                    previousSpace = true
                }
            }
        }.trim()

        private fun lucene(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

        private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    }
}
