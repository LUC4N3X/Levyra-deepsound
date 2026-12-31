package com.luc4n3x.levyra.data.editorial

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import java.util.Locale
import kotlin.math.roundToInt
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal enum class EditorialPick(val key: String) {
    Happy("happy"),
    Viral("viral"),
    Fresh("fresh"),
    Rising("rising"),
    Urban("urban")
}

internal enum class EditorialTerritory(val domain: String, val region: String, val locale: String, val currency: String) {
    IT("music.amazon.it", "eu", "it_IT", "EUR"),
    GB("music.amazon.co.uk", "eu", "en_GB", "GBP"),
    DE("music.amazon.de", "eu", "de_DE", "EUR"),
    FR("music.amazon.fr", "eu", "fr_FR", "EUR"),
    ES("music.amazon.es", "eu", "es_ES", "EUR"),
    JP("music.amazon.co.jp", "fe", "ja_JP", "JPY"),
    BR("music.amazon.com.br", "na", "pt_BR", "BRL"),
    IN("music.amazon.in", "eu", "en_IN", "INR"),
    US("music.amazon.com", "na", "en_US", "USD")
}

internal data class EditorialPickSource(val pick: EditorialPick, val territory: EditorialTerritory, val asin: String) {
    val playlistId: String get() = "$ID_PREFIX${pick.key}:${territory.name}:$asin"
    val cacheKey: String get() = "${pick.key}-${territory.name}-$asin"

    companion object {
        private const val ID_PREFIX = "editorial:"

        fun parse(playlistId: String): EditorialPickSource? {
            if (!playlistId.startsWith(ID_PREFIX)) return null
            val parts = playlistId.removePrefix(ID_PREFIX).split(':')
            if (parts.size != 3) return null
            val pick = EditorialPick.entries.firstOrNull { it.key == parts[0] } ?: return null
            val territory = EditorialTerritory.entries.firstOrNull { it.name == parts[1] } ?: return null
            val asin = parts[2].takeIf(EditorialPickCatalog::isAsin) ?: return null
            return EditorialPickSource(pick, territory, asin)
        }
    }
}

internal object EditorialPickCatalog {
    private val asins: Map<EditorialPick, Map<EditorialTerritory, String>> = mapOf(
        EditorialPick.Happy to mapOf(
            EditorialTerritory.GB to "B01H7CFRNI",
            EditorialTerritory.FR to "B0861C388S",
            EditorialTerritory.US to "B0861VPZ6D"
        ),
        EditorialPick.Viral to mapOf(
            EditorialTerritory.IT to "B08DK7Z72X",
            EditorialTerritory.GB to "B08FX7CVHR",
            EditorialTerritory.DE to "B08FWZK1KC",
            EditorialTerritory.FR to "B08FWVKXJD",
            EditorialTerritory.ES to "B087GYTS6Y",
            EditorialTerritory.JP to "B08FX3MBH7",
            EditorialTerritory.BR to "B0964971N1",
            EditorialTerritory.IN to "B0BT72JHNL"
        ),
        EditorialPick.Fresh to mapOf(
            EditorialTerritory.IT to "B07CN9Q6HF",
            EditorialTerritory.GB to "B01LYFJHPB",
            EditorialTerritory.DE to "B01M1O5ASN",
            EditorialTerritory.FR to "B073P7V84N",
            EditorialTerritory.ES to "B073PVNHQQ",
            EditorialTerritory.JP to "B096M1RPNR",
            EditorialTerritory.BR to "B07XB7S9K6",
            EditorialTerritory.IN to "B08GY8HSSP"
        ),
        EditorialPick.Rising to mapOf(
            EditorialTerritory.IT to "B08T9JFDLM",
            EditorialTerritory.GB to "B079M1B8WY",
            EditorialTerritory.DE to "B077MKG2HP",
            EditorialTerritory.FR to "B08J7FJDQC",
            EditorialTerritory.ES to "B08XLHYQXH",
            EditorialTerritory.JP to "B07QV594KH",
            EditorialTerritory.IN to "B0CFVGZPHP"
        ),
        EditorialPick.Urban to mapOf(
            EditorialTerritory.IT to "B07RG14PWR",
            EditorialTerritory.GB to "B07XCY56FY",
            EditorialTerritory.FR to "B07MQ6FCXW",
            EditorialTerritory.JP to "B07Y3SQSFP",
            EditorialTerritory.BR to "B07TKPW585"
        )
    )

    private val asinPattern = Regex("^B0[0-9A-Z]{8}$")

    fun isAsin(value: String): Boolean = asinPattern.matches(value)

    fun territory(languageCode: String): EditorialTerritory = localTerritory(languageCode) ?: EditorialTerritory.GB

    private fun localTerritory(languageCode: String): EditorialTerritory? = when (LevyraLanguageCatalog.normalize(languageCode)) {
        "en" -> EditorialTerritory.GB
        "it" -> EditorialTerritory.IT
        "de" -> EditorialTerritory.DE
        "fr" -> EditorialTerritory.FR
        "es", "ca" -> EditorialTerritory.ES
        "ja" -> EditorialTerritory.JP
        "pt", LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE -> EditorialTerritory.BR
        "hi", "bn", "ta", "te", "mr", "gu" -> EditorialTerritory.IN
        else -> null
    }

    fun sources(languageCode: String, country: String = ""): List<EditorialPickSource> {
        val local = EditorialTerritory.entries.firstOrNull { it.name.equals(country, ignoreCase = true) } ?: localTerritory(languageCode)
        return EditorialPick.entries.map { pick ->
            val byTerritory = asins.getValue(pick)
            val home = listOfNotNull(local, EditorialTerritory.US, EditorialTerritory.GB).first(byTerritory::containsKey)
            EditorialPickSource(pick, home, byTerritory.getValue(home))
        }
    }
}

internal data class EditorialPlaylistTrack(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String,
    val explicit: Boolean = false
)

internal data class EditorialPlaylistPage(val coverUrl: String, val tracks: List<EditorialPlaylistTrack>)

internal data class EditorialPickPlaylist(val savedAtMs: Long, val tracks: List<EditorialPlaylistTrack>, val coverUrl: String = "") {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
        tracks.isNotEmpty() && nowMs - savedAtMs in 0 until EDITORIAL_PICK_TTL_MS

    val leadArtists: String
        get() = tracks.map { it.artist }.filter(String::isNotBlank).distinct().take(LEAD_ARTISTS).joinToString(", ")

    private companion object {
        const val LEAD_ARTISTS = 3
    }
}

internal object EditorialPlaylistParser {
    private const val DETAIL_TEMPLATE = "DetailTemplateInterface.DetailTemplate"
    private const val ROW_ITEM = "VisualRowItemElement"
    private const val ARTWORK_SIZE = 600
    private const val COVER_SIZE = 1000
    private val coverImage = Regex("(\\._[^/]*_)?\\.(jpg|jpeg|png|webp)$", RegexOption.IGNORE_CASE)
    private val exclusiveMarkers = listOf("amazon music original", "amazon original")
    private val artworkSize = Regex("\\._[^/]*_\\.(jpg|jpeg|png|webp)$", RegexOption.IGNORE_CASE)
    private val contentMarker = Regex("\\s*[\\[(](explicit|clean)[\\])]\\s*$", RegexOption.IGNORE_CASE)

    fun parse(body: String): List<EditorialPlaylistTrack> = parsePage(body).tracks

    fun parsePage(body: String): EditorialPlaylistPage {
        val template = runCatching { firstDetailTemplate(body) }.getOrNull() ?: return EditorialPlaylistPage("", emptyList())
        val coverUrl = cover(template.optString("headerImage"))
        val widgets = template.optJSONArray("widgets") ?: return EditorialPlaylistPage(coverUrl, emptyList())
        val tracks = ArrayList<EditorialPlaylistTrack>()
        for (w in 0 until widgets.length()) {
            val items = widgets.optJSONObject(w)?.optJSONArray("items") ?: continue
            for (i in 0 until items.length()) {
                val row = items.optJSONObject(i) ?: continue
                if (!row.optString("interface").endsWith(ROW_ITEM)) continue
                track(row)?.let(tracks::add)
            }
        }
        return EditorialPlaylistPage(coverUrl, tracks.distinctBy { "${it.title.lowercase(Locale.ROOT)}|${it.artist.lowercase(Locale.ROOT)}" })
    }

    fun cover(url: String): String {
        val clean = url.trim()
        if (!clean.startsWith("https://")) return ""
        val match = coverImage.find(clean) ?: return clean
        return clean.substring(0, match.range.first) + "._UX${COVER_SIZE}_." + match.groupValues[2]
    }

    private fun track(row: JSONObject): EditorialPlaylistTrack? {
        val rawTitle = row.optString("primaryText").trim()
        val rawAlbum = row.optString("secondaryText2").trim()
        val exclusive = listOf(rawTitle, rawAlbum).any { text -> exclusiveMarkers.any { text.lowercase(Locale.ROOT).contains(it) } }
        if (exclusive) return null
        val title = withoutContentMarker(rawTitle)
        if (title.isBlank()) return null
        return EditorialPlaylistTrack(
            title = title,
            artist = row.optString("secondaryText1").trim(),
            album = withoutContentMarker(rawAlbum),
            durationMs = durationMs(row.optString("secondaryText3")),
            artworkUrl = artwork(row.optString("image"), ARTWORK_SIZE),
            explicit = listOf(rawTitle, rawAlbum).any { contentMarker.find(it)?.groupValues?.get(1).equals("explicit", ignoreCase = true) }
        )
    }

    fun withoutContentMarker(value: String): String = value.replace(contentMarker, "").trim()

    fun durationMs(value: String): Long {
        val parts = value.trim().split(':')
        if (parts.size !in 2..3 || parts.any { part -> part.isEmpty() || !part.all(Char::isDigit) }) return 0L
        return parts.fold(0L) { total, part -> total * 60 + part.toLong() } * 1000L
    }

    fun artwork(url: String, size: Int): String {
        val clean = url.trim()
        if (!clean.startsWith("https://")) return ""
        val extension = artworkSize.find(clean)?.groupValues?.get(1) ?: return clean
        return clean.replace(artworkSize, "._SX${size}_SY${size}_BL0_QL100_.$extension")
    }

    private fun firstDetailTemplate(body: String): JSONObject? {
        val tokener = JSONTokener(body)
        if (tokener.nextClean() != '{') return null
        while (true) {
            val separator = tokener.nextClean()
            if (separator == '}' || separator.code == 0) return null
            if (separator == ',') continue
            tokener.back()
            val key = tokener.nextValue() as? String ?: return null
            if (tokener.nextClean() != ':') return null
            if (key != "methods") {
                tokener.nextValue()
                continue
            }
            if (tokener.nextClean() != '[') return null
            while (true) {
                val next = tokener.nextClean()
                if (next == ']' || next.code == 0) return null
                if (next == ',') continue
                tokener.back()
                findTemplate(tokener.nextValue())?.let { return it }
            }
        }
    }

    private fun findTemplate(value: Any?): JSONObject? = when (value) {
        is JSONObject -> if (value.optString("interface").endsWith(DETAIL_TEMPLATE)) value
        else value.keys().asSequence().firstNotNullOfOrNull { findTemplate(value.opt(it)) }
        is JSONArray -> (0 until value.length()).firstNotNullOfOrNull { findTemplate(value.opt(it)) }
        else -> null
    }
}

internal data class EditorialSession(
    val csrfToken: String,
    val csrfTimestamp: String,
    val csrfNonce: String,
    val deviceId: String,
    val sessionId: String,
    val appVersion: String,
    val createdAtMs: Long
)

internal object EditorialPickCodec {
    private const val SCHEMA = 3

    fun encode(playlist: EditorialPickPlaylist): String = JSONObject()
        .put("schema", SCHEMA)
        .put("savedAtMs", playlist.savedAtMs)
        .put("coverUrl", playlist.coverUrl)
        .put("tracks", JSONArray().apply {
            playlist.tracks.forEach { track ->
                put(JSONObject()
                    .put("title", track.title)
                    .put("artist", track.artist)
                    .put("album", track.album)
                    .put("durationMs", track.durationMs)
                    .put("artworkUrl", track.artworkUrl)
                    .put("explicit", track.explicit))
            }
        })
        .toString()

    fun decode(raw: String): EditorialPickPlaylist? = runCatching {
        val root = JSONObject(raw)
        if (root.optInt("schema") != SCHEMA) return null
        val items = root.optJSONArray("tracks") ?: return null
        val tracks = (0 until minOf(items.length(), EDITORIAL_PICK_MAX_TRACKS)).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            EditorialPlaylistTrack(
                title = item.optString("title").trim(),
                artist = item.optString("artist").trim(),
                album = item.optString("album").trim(),
                durationMs = item.optLong("durationMs").coerceAtLeast(0L),
                artworkUrl = item.optString("artworkUrl").trim().takeIf { it.startsWith("https://") }.orEmpty(),
                explicit = item.optBoolean("explicit")
            ).takeIf { it.title.isNotBlank() }
        }
        val coverUrl = root.optString("coverUrl").trim().takeIf { it.startsWith("https://") }.orEmpty()
        EditorialPickPlaylist(root.optLong("savedAtMs"), tracks, coverUrl).takeIf { it.tracks.isNotEmpty() }
    }.getOrNull()

    fun session(raw: String, nowMs: Long): EditorialSession? = runCatching {
        val root = JSONObject(raw)
        val csrf = root.optJSONObject("csrf") ?: return null
        EditorialSession(
            csrfToken = csrf.optString("token"),
            csrfTimestamp = csrf.optString("ts"),
            csrfNonce = csrf.optString("rnd"),
            deviceId = root.optString("deviceId"),
            sessionId = root.optString("sessionId"),
            appVersion = root.optString("version"),
            createdAtMs = nowMs
        ).takeIf { it.csrfToken.isNotBlank() && it.deviceId.isNotBlank() && it.sessionId.isNotBlank() && it.appVersion.isNotBlank() }
    }.getOrNull()

    fun showHomeBody(territory: EditorialTerritory, session: EditorialSession, deeplink: String, timeZone: String, nowMs: Long): String {
        val headers = JSONObject()
            .put("x-amzn-authentication", JSONObject().put("interface", "ClientAuthenticationInterface.v1_0.ClientTokenElement").put("accessToken", "").toString())
            .put("x-amzn-device-model", "WEBPLAYER")
            .put("x-amzn-device-width", "1920")
            .put("x-amzn-device-family", "WebPlayer")
            .put("x-amzn-device-id", session.deviceId)
            .put("x-amzn-user-agent", EDITORIAL_USER_AGENT)
            .put("x-amzn-session-id", session.sessionId)
            .put("x-amzn-device-height", "1080")
            .put("x-amzn-request-id", UUID.randomUUID().toString())
            .put("x-amzn-device-language", territory.locale)
            .put("x-amzn-currency-of-preference", territory.currency)
            .put("x-amzn-os-version", "1.0")
            .put("x-amzn-application-version", session.appVersion)
            .put("x-amzn-device-time-zone", timeZone)
            .put("x-amzn-timestamp", nowMs.toString())
            .put("x-amzn-csrf", JSONObject()
                .put("interface", "CSRFInterface.v1_0.CSRFHeaderElement")
                .put("token", session.csrfToken)
                .put("timestamp", session.csrfTimestamp)
                .put("rndNonce", session.csrfNonce)
                .toString())
            .put("x-amzn-music-domain", territory.domain)
            .put("x-amzn-referer", "")
            .put("x-amzn-affiliate-tags", "")
            .put("x-amzn-ref-marker", "")
            .put("x-amzn-page-url", "https://${territory.domain}$deeplink")
            .put("x-amzn-weblab-id-overrides", "")
            .put("x-amzn-video-player-token", "")
            .put("x-amzn-feature-flags", "")
            .put("x-amzn-has-profile-id", "")
            .put("x-amzn-age-band", "")
        return JSONObject()
            .put("deeplink", JSONObject().put("interface", "DeeplinkInterface.v1_0.DeeplinkClientInformation").put("deeplink", deeplink).toString())
            .put("headers", headers.toString())
            .toString()
    }
}

internal class EditorialPicksClient(private val client: OkHttpClient) {
    private val sessions = ConcurrentHashMap<EditorialTerritory, EditorialSession>()

    fun fetch(source: EditorialPickSource): EditorialPlaylistPage {
        val first = showPlaylist(source, session(source.territory, renew = false))
        val page = if (first.tracks.isNotEmpty()) first else showPlaylist(source, session(source.territory, renew = true))
        return page.copy(tracks = page.tracks.take(EDITORIAL_PICK_MAX_TRACKS))
    }

    private fun showPlaylist(source: EditorialPickSource, session: EditorialSession?): EditorialPlaylistPage {
        if (session == null) return EMPTY_PAGE
        val territory = source.territory
        val body = EditorialPickCodec.showHomeBody(territory, session, "/playlists/${source.asin}", TimeZone.getDefault().id, System.currentTimeMillis())
        val request = Request.Builder()
            .url("https://${territory.region}.web.skill.music.a2z.com/api/showHome")
            .post(body.toRequestBody(TEXT_PLAIN))
            .header("User-Agent", EDITORIAL_USER_AGENT)
            .header("Origin", "https://${territory.domain}")
            .header("Referer", "https://${territory.domain}/")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return EMPTY_PAGE
            val bytes = response.body.bytesWithin(MAX_RESPONSE_BYTES) ?: return EMPTY_PAGE
            EditorialPlaylistParser.parsePage(bytes.toString(Charsets.UTF_8))
        }
    }

    private fun session(territory: EditorialTerritory, renew: Boolean): EditorialSession? {
        val now = System.currentTimeMillis()
        if (!renew) sessions[territory]?.takeIf { now - it.createdAtMs in 0 until SESSION_TTL_MS }?.let { return it }
        val request = Request.Builder()
            .url("https://${territory.domain}/config.json?clientApplication=hornet")
            .post(ByteArray(0).toRequestBody(null))
            .header("User-Agent", EDITORIAL_USER_AGENT)
            .header("Origin", "https://${territory.domain}")
            .header("Referer", "https://${territory.domain}/")
            .build()
        val session = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else EditorialPickCodec.session(response.body.string(), now)
        }
        if (session == null) sessions.remove(territory) else sessions[territory] = session
        return session
    }

    private companion object {
        const val SESSION_TTL_MS = 30L * 60L * 1000L
        const val MAX_RESPONSE_BYTES = 16L * 1024L * 1024L
        val TEXT_PLAIN = "text/plain;charset=UTF-8".toMediaType()
        val EMPTY_PAGE = EditorialPlaylistPage("", emptyList())
    }
}

internal object EditorialCoverCleanup {
    private const val LEFT = 0.79f
    private const val RIGHT = 0.955f
    private const val TOP = 0.02f
    private const val BOTTOM = 0.135f
    private const val GRAIN_LIMIT = 18f
    private const val GRAIN_RADIUS = 4

    fun removeBadge(pixels: IntArray, width: Int, height: Int) {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return
        val x0 = (width * LEFT).toInt()
        val x1 = minOf(width - 3, (width * RIGHT).toInt())
        val y0 = maxOf(2, (height * TOP).toInt())
        val y1 = minOf(height - 3, (height * BOTTOM).toInt())
        val w = x1 - x0
        val h = y1 - y0
        val sourceLeft = x0 - w - 1
        if (w < 4 || h < 4 || sourceLeft < 0) return
        fun channel(pixel: Int, index: Int) = (pixel shr 16 - index * 8) and 0xFF
        fun at(x: Int, y: Int) = pixels[y * width + x]
        fun edge(ax: Int, ay: Int, bx: Int, by: Int, index: Int) = (channel(at(ax, ay), index) + channel(at(bx, by), index)) / 2f
        val top = Array(3) { c -> FloatArray(w + 1) { i -> edge(x0 + i, y0 - 1, x0 + i, y0 - 2, c) } }
        val bottom = Array(3) { c -> FloatArray(w + 1) { i -> edge(x0 + i, y1 + 1, x0 + i, y1 + 2, c) } }
        val left = Array(3) { c -> FloatArray(h + 1) { j -> edge(x0 - 1, y0 + j, x0 - 2, y0 + j, c) } }
        val right = Array(3) { c -> FloatArray(h + 1) { j -> edge(x1 + 1, y0 + j, x1 + 2, y0 + j, c) } }
        val stride = w + 2
        val sums = Array(3) { LongArray(stride * (h + 2)) }
        for (j in 0..h) for (i in 0..w) {
            val pixel = at(sourceLeft + i, y0 + j)
            for (c in 0..2) {
                val s = sums[c]
                s[(j + 1) * stride + i + 1] = channel(pixel, c) + s[j * stride + i + 1] + s[(j + 1) * stride + i] - s[j * stride + i]
            }
        }
        val output = IntArray((w + 1) * (h + 1))
        for (j in 0..h) {
            val v = j.toFloat() / h
            for (i in 0..w) {
                val u = i.toFloat() / w
                val source = at(sourceLeft + i, y0 + j)
                val ia = maxOf(0, i - GRAIN_RADIUS)
                val ib = minOf(w, i + GRAIN_RADIUS)
                val ja = maxOf(0, j - GRAIN_RADIUS)
                val jb = minOf(h, j + GRAIN_RADIUS)
                val area = (ib - ia + 1) * (jb - ja + 1)
                var color = 0xFF shl 24
                for (c in 0..2) {
                    val s = sums[c]
                    val boxed = (s[(jb + 1) * stride + ib + 1] - s[ja * stride + ib + 1] - s[(jb + 1) * stride + ia] + s[ja * stride + ia]).toFloat() / area
                    val grain = (channel(source, c) - boxed).coerceIn(-GRAIN_LIMIT, GRAIN_LIMIT)
                    val patch = (1 - v) * top[c][i] + v * bottom[c][i] + (1 - u) * left[c][j] + u * right[c][j] -
                        ((1 - u) * (1 - v) * top[c][0] + u * (1 - v) * top[c][w] + (1 - u) * v * bottom[c][0] + u * v * bottom[c][w])
                    color = color or ((patch + grain).roundToInt().coerceIn(0, 255) shl 16 - c * 8)
                }
                output[j * (w + 1) + i] = color
            }
        }
        for (j in 0..h) System.arraycopy(output, j * (w + 1), pixels, (y0 + j) * width + x0, w + 1)
    }
}

internal fun isYoutubeChartVideoPlaylist(playlistId: String): Boolean =
    playlistId.removePrefix("VL").startsWith("PL4fGSI1pDJn")

internal const val EDITORIAL_PICK_TTL_MS = 12L * 60L * 60L * 1000L
internal const val EDITORIAL_PICK_MAX_TRACKS = 100
private const val EDITORIAL_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

internal fun okhttp3.ResponseBody.bytesWithin(limit: Long): ByteArray? {
    if (contentLength() > limit) return null
    val source = source()
    if (source.request(limit + 1)) return null
    return source.buffer.readByteArray()
}
