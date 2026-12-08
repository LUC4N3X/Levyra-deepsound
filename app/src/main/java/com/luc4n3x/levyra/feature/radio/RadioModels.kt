package com.luc4n3x.levyra.feature.radio

import com.luc4n3x.levyra.data.security.SafeImageUrlPolicy
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.domain.Track
import java.net.InetAddress
import java.net.URI
import java.text.Normalizer
import java.net.UnknownHostException
import java.util.Locale
import okhttp3.Dns

internal const val LIVE_RADIO_SOURCE = "Live Radio"

data class RadioStation(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val resolvedStreamUrl: String,
    val faviconUrl: String,
    val homepageUrl: String,
    val country: String,
    val countryCode: String,
    val language: String,
    val tags: List<String>,
    val codec: String,
    val bitrateKbps: Int,
    val votes: Int,
    val clickCount: Int,
    val lastCheckOk: Boolean,
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = 0L
) {
    val isCustom: Boolean get() = uuid.startsWith("custom:")

    val preferredStreamUrl: String
        get() = resolvedStreamUrl.takeIf(RadioUrlPolicy::isAllowed)
            ?: streamUrl.takeIf(RadioUrlPolicy::isAllowed)
            .orEmpty()

    val alternateStreamUrl: String
        get() = streamUrl.takeIf {
            it != preferredStreamUrl && RadioUrlPolicy.isAllowed(it) &&
                (!isRadioPlaylistUrl(it) || isResolvableRadioPlaylistUrl(it))
        }.orEmpty()

    val safeFaviconUrl: String
        get() = faviconUrl.takeIf(RadioUrlPolicy::isAllowed).orEmpty()

    val qualityLabel: String
        get() = listOfNotNull(
            codec.trim().takeIf { it.isNotBlank() && !it.equals("UNKNOWN", ignoreCase = true) },
            bitrateKbps.takeIf { it > 0 }?.let { "$it kbps" }
        ).joinToString(" / ")

    fun toTrack(stream: String = preferredStreamUrl, artwork: String = ""): Track = Track(
        id = "live-radio:$uuid",
        title = name,
        artist = country.ifBlank { language }.ifBlank { LIVE_RADIO_SOURCE },
        album = qualityLabel,
        durationMs = 0L,
        streamUrl = stream,
        videoUrl = "",
        thumbnailUrl = artwork,
        largeThumbnailUrl = artwork,
        source = LIVE_RADIO_SOURCE,
        moodTags = tags.take(12).map { it.lowercase(Locale.ROOT) }.toSet(),
        energy = 50,
        vocal = 50,
        replayScore = votes.coerceIn(0, 100),
        cacheScore = clickCount.coerceIn(0, 100),
        accentStart = 0xFF00D7C7.toInt(),
        accentEnd = 0xFF087EA4.toInt()
    )
}

internal data class RadioDirectoryEntry(
    val name: String,
    val code: String = "",
    val stationCount: Int
)

internal data class RadioFilter(
    val category: RadioCategory = RadioCategory.Popular,
    val countryCode: String? = null,
    val language: String? = null,
    val offset: Int = 0,
    val limit: Int = 32
)

internal data class RadioLanguagePreference(
    val levyraCode: String,
    val radioLanguages: List<String>,
    val preferredCountries: List<String>
) {
    val primaryCountry: String get() = preferredCountries.first()
}

internal data class LiveRadioRetryPlan(val delayMs: Long, val streamUrl: String)

internal fun liveRadioRetryPlan(
    station: RadioStation,
    failedStreamUrl: String,
    attempt: Int
): LiveRadioRetryPlan? {
    val delayMs = LIVE_RADIO_RETRY_DELAYS_MS.getOrNull(attempt - 1) ?: return null
    val streamUrl = when {
        attempt == 1 && station.alternateStreamUrl.isNotBlank() &&
            failedStreamUrl != station.alternateStreamUrl -> station.alternateStreamUrl
        else -> station.preferredStreamUrl
    }
    return streamUrl.takeIf(String::isNotBlank)?.let { LiveRadioRetryPlan(delayMs, it) }
}

internal val LIVE_RADIO_RETRY_DELAYS_MS = longArrayOf(1_500L, 3_000L, 6_000L)

internal const val LIVE_RADIO_MAX_SIBLING_STREAMS = 3

internal fun liveRadioSiblingStreamUrls(station: RadioStation, candidates: List<RadioStation>): List<String> {
    val name = normalizeRadioName(station.name)
    val homepageHost = radioHomepageHost(station.homepageUrl)
    val ownStreams = setOf(station.preferredStreamUrl, station.alternateStreamUrl, station.streamUrl)
    return candidates.asSequence()
        .filter { it.uuid != station.uuid && normalizeRadioName(it.name) == name }
        .filter { candidate ->
            val sameCountry = station.countryCode.isNotBlank() && candidate.countryCode == station.countryCode
            val sameHomepage = homepageHost.isNotBlank() && radioHomepageHost(candidate.homepageUrl) == homepageHost
            sameCountry || sameHomepage
        }
        .filter { it.preferredStreamUrl.isNotBlank() && it.preferredStreamUrl !in ownStreams }
        .sortedWith(
            compareByDescending<RadioStation> { it.lastCheckOk }
                .thenBy { isAdInsertingRadioStream(it.preferredStreamUrl) }
                .thenByDescending(::radioStationScore)
        )
        .map { it.preferredStreamUrl }
        .distinct()
        .take(LIVE_RADIO_MAX_SIBLING_STREAMS)
        .toList()
}

internal fun liveRadioRecoveryStreamUrls(
    station: RadioStation,
    fresh: RadioStation?,
    namedCandidates: List<RadioStation>
): List<String> {
    val ownStreams = setOf(station.preferredStreamUrl, station.alternateStreamUrl, station.streamUrl)
    val refreshed = fresh?.takeIf { it.uuid == station.uuid }
        ?.let { listOf(it.preferredStreamUrl, it.alternateStreamUrl) }
        .orEmpty()
        .filter { it.isNotBlank() && it !in ownStreams }
    return (refreshed + liveRadioSiblingStreamUrls(station, namedCandidates))
        .distinct()
        .take(LIVE_RADIO_MAX_SIBLING_STREAMS + 2)
}

private val adInsertingRadioStreamDomains = setOf("zeno.fm", "surfernetwork.com", "streamtheworld.com", "adswizz.com")

internal fun isAdInsertingRadioStream(value: String): Boolean {
    val host = runCatching { URI(value.trim()).host }.getOrNull().orEmpty().lowercase(Locale.ROOT)
    return adInsertingRadioStreamDomains.any { host == it || host.endsWith(".$it") }
}

private fun radioHomepageHost(value: String): String =
    runCatching { URI(value.trim()).host }.getOrNull().orEmpty().lowercase(Locale.ROOT).removePrefix("www.")

internal object RadioLanguagePreferences {
    private val values = listOf(
        preference("en", "English", "GB", "US", "CA", "AU", "IE", "NZ"),
        preference("it", "Italian", "IT", "CH", "SM"),
        preference("es", "Spanish", "ES", "MX", "AR", "CO", "CL", "PE"),
        preference("fr", "French", "FR", "BE", "CA", "CH", "SN"),
        preference("de", "German", "DE", "AT", "CH"),
        preference("pt", "Portuguese", "PT", "BR", "AO"),
        preference("nl", "Dutch", "NL", "BE", "SR"),
        preference("pl", "Polish", "PL"),
        preference("ro", "Romanian", "RO", "MD"),
        preference("el", "Greek", "GR", "CY"),
        preference("sv", "Swedish", "SE", "FI"),
        preference("da", "Danish", "DK", "GL"),
        preference("cs", "Czech", "CZ"),
        preference("sk", "Slovak", "SK"),
        preference("hr", "Croatian", "HR"),
        preference("sr", "Serbian", "RS", "BA", "ME"),
        preference("sq", "Albanian", "AL", "XK", "MK"),
        preference("bg", "Bulgarian", "BG"),
        preference("hu", "Hungarian", "HU"),
        preference("fi", "Finnish", "FI"),
        preference("et", "Estonian", "EE"),
        preference("nb", "Norwegian", "NO"),
        preference("ca", "Catalan", "ES", "AD"),
        preference("uk", "Ukrainian", "UA"),
        preference("ru", "Russian", "RU", "BY", "KZ"),
        preference("kk", "Kazakh", "KZ"),
        preference("tr", "Turkish", "TR", "CY"),
        preference("ar", "Arabic", "SA", "EG", "AE", "MA", "DZ", "JO", "LB"),
        preference("fa", "Persian", "IR"),
        preference("zh", "Chinese", "CN", "TW", "HK", "SG"),
        preference("zh-Hant", "Chinese", "TW", "HK", "MO"),
        preference("ja", "Japanese", "JP"),
        preference("ko", "Korean", "KR"),
        preference("hi", "Hindi", "IN"),
        preference("bn", "Bengali", "BD", "IN"),
        preference("ur", "Urdu", "PK", "IN"),
        preference("ta", "Tamil", "IN", "LK", "SG", "MY"),
        preference("te", "Telugu", "IN"),
        preference("mr", "Marathi", "IN"),
        preference("gu", "Gujarati", "IN"),
        preference("id", "Indonesian", "ID"),
        preference("ms", "Malay", "MY", "BN", "SG"),
        preference("vi", "Vietnamese", "VN"),
        preference("th", "Thai", "TH"),
        preference("fil", "Filipino", "PH"),
        preference("he", "Hebrew", "IL")
    ).associateBy { it.levyraCode }

    init {
        check(values.keys == LevyraLanguageCatalog.languages.map { it.code }.toSet())
    }

    fun forLevyraLanguage(code: String): RadioLanguagePreference {
        val preference = values.getValue(LevyraLanguageCatalog.translationCode(code))
        return if (LevyraLanguageCatalog.normalize(code) == LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE) {
            preference.copy(preferredCountries = listOf("BR", "PT", "AO"))
        } else {
            preference
        }
    }

    private fun preference(code: String, language: String, vararg countries: String) =
        RadioLanguagePreference(code, listOf(language), countries.toList())
}

internal object RadioUrlPolicy {
    private val privateIpv4Ranges = listOf(
        Regex("^10\\."),
        Regex("^127\\."),
        Regex("^169\\.254\\."),
        Regex("^192\\.168\\."),
        Regex("^172\\.(1[6-9]|2[0-9]|3[01])\\.")
    )

    val publicDns: Dns = publicDns { host ->
        InetAddress.getAllByName(host).toList()
    }

    internal fun publicDns(dnsLookup: (String) -> List<InetAddress>): Dns = Dns { hostname ->
        val addresses = try {
            dnsLookup(hostname)
        } catch (e: Exception) {
            if (e is UnknownHostException) throw e
            throw UnknownHostException("Failed to resolve radio host: $hostname").apply { initCause(e) }
        }
        if (addresses.isEmpty() || addresses.any { !SafeImageUrlPolicy.isPublicAddress(it) }) {
            throw UnknownHostException("Blocked non-public radio host: $hostname")
        }
        addresses
    }

    fun isAllowed(value: String): Boolean {
        val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https")) return false
        if (!uri.userInfo.isNullOrBlank() || uri.host.isNullOrBlank()) return false
        if (uri.port != -1 && uri.port !in 1..65535) return false
        val host = uri.host.lowercase(Locale.ROOT).removePrefix("[").removeSuffix("]")
        if (host.all(Char::isDigit)) return false
        if (host == "localhost" || host.endsWith(".localhost") || host == "0.0.0.0" || host == "::1") return false
        if (privateIpv4Ranges.any { it.containsMatchIn(host) }) return false
        if (host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost")) return false
        if (!SafeImageUrlPolicy.isPublicLiteralHost(host)) return false
        return true
    }
}

internal fun Track.isLiveRadio(): Boolean = source == LIVE_RADIO_SOURCE && id.startsWith("live-radio:")

private val radioNameSeparatorPattern = Regex("[^\\p{L}\\p{N}]+")

private val radioCombiningMarkPattern = Regex("\\p{Mn}+")
private val radioApostrophePattern = Regex("['’ʼ`´]")

internal fun normalizeRadioName(value: String): String =
    Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(radioCombiningMarkPattern, "")
        .replace(radioApostrophePattern, "")
        .replace(radioNameSeparatorPattern, " ")
        .trim()

internal fun radioSearchTokens(value: String): List<String> =
    normalizeRadioName(value)
        .split(' ')
        .map(String::trim)
        .filter { it.length >= 2 }
        .distinct()
        .take(8)

private val genericRadioSearchTokens = setOf("fm", "am", "radio", "the")

internal fun radioSearchRequestTokens(value: String): List<String> =
    radioSearchTokens(value)
        .filterNot(genericRadioSearchTokens::contains)
        .sortedByDescending(String::length)

internal fun radioStationMatchesSearch(station: RadioStation, query: String): Boolean {
    val allTokens = radioSearchTokens(query)
    val tokens = allTokens.filterNot(genericRadioSearchTokens::contains).ifEmpty { allTokens }
    if (tokens.isEmpty()) return false
    val searchable = normalizeRadioName(
        listOf(
            station.name,
            station.country,
            station.countryCode,
            station.language,
            station.tags.joinToString(" ")
        ).joinToString(" ")
    )
    return tokens.all { token -> searchable.contains(token) }
}


internal fun radioStationScore(station: RadioStation): Long {
    val codecScore = when (station.codec.uppercase(Locale.ROOT)) {
        "AAC", "AAC+", "MP3", "OGG", "OPUS", "FLAC" -> 4_000L
        else -> 0L
    }
    val bitrateScore = when (station.bitrateKbps) {
        in 48..320 -> 3_000L
        in 24..512 -> 1_000L
        else -> 0L
    }
    val httpsScore = if (station.preferredStreamUrl.startsWith("https://", true)) 2_000L else 0L
    return station.votes.toLong().coerceAtMost(200_000L) * 12L +
        station.clickCount.toLong().coerceAtMost(1_000_000L) + codecScore + bitrateScore + httpsScore
}

internal fun filterAndRankRadioStations(stations: List<RadioStation>): List<RadioStation> =
    distinctRadioStations(
        stations.asSequence()
            .filter { it.lastCheckOk }
            .filter { it.uuid.isNotBlank() && it.name.trim().length in 2..160 }
            .filter { it.preferredStreamUrl.isNotBlank() }
            .sortedByDescending(::radioStationScore)
            .toList()
    )

internal fun filterAndRankRadioSearchResults(
    stations: List<RadioStation>,
    query: String,
    requireLocalMatch: Boolean = true
): List<RadioStation> {
    val normalizedQuery = normalizeRadioName(query)
    val tokens = radioSearchTokens(query)
    return distinctRadioStations(
        stations.asSequence()
            .filter { it.uuid.isNotBlank() && it.name.isNotBlank() }
            .filter { it.preferredStreamUrl.isNotBlank() }
            .filter { !requireLocalMatch || radioStationMatchesSearch(it, query) }
            .map { it to radioSearchScore(it, normalizedQuery, tokens) }
            .sortedByDescending { it.second }
            .map { it.first }
            .toList()
    )
}

private fun radioSearchScore(station: RadioStation, normalizedQuery: String, tokens: List<String>): Long {
    val name = normalizeRadioName(station.name)
    val health = if (station.lastCheckOk) 1_000_000L else 0L
    val relevance = when {
        name == normalizedQuery -> 30_000_000L
        name.startsWith(normalizedQuery) -> 20_000_000L
        tokens.all(name::contains) -> 10_000_000L
        else -> 0L
    }
    return health + relevance + radioStationScore(station)
}

private fun distinctRadioStations(ranked: List<RadioStation>): List<RadioStation> {
    val seenUuids = hashSetOf<String>()
    val seenStreams = hashSetOf<String>()
    return ranked.filter { station ->
        val streamUri = runCatching { URI(station.preferredStreamUrl) }.getOrNull()
        val stream = streamUri?.let {
            "${it.host.orEmpty().lowercase(Locale.ROOT)}:${it.port}${it.path.orEmpty().trimEnd('/', ';')}?${it.query.orEmpty()}"
        } ?: station.preferredStreamUrl
        seenUuids.add(station.uuid.lowercase(Locale.ROOT)) && seenStreams.add(stream)
    }
}

private val radioPlaylistExtensions = listOf(".pls", ".m3u", ".asx", ".xspf", ".ram", ".wax")

internal fun isRadioPlaylistUrl(value: String): Boolean {
    val path = runCatching { URI(value.trim()).path }.getOrNull().orEmpty().lowercase(Locale.ROOT)
    return radioPlaylistExtensions.any(path::endsWith)
}

internal data class LiveRadioStreamMetadata(
    val title: String = "",
    val advertisement: Boolean = false
)

private val liveRadioAdvertisementMarker = Regex(
    """(?:^|[;\s])(?:adw_ad\s*=\s*'true'|insertionType\s*=\s*'(?:preroll|midroll|postroll)')""",
    RegexOption.IGNORE_CASE
)

internal fun liveRadioStreamMetadata(title: String?, rawMetadata: String): LiveRadioStreamMetadata {
    val advertisement = liveRadioAdvertisementMarker.containsMatchIn(rawMetadata)
    return LiveRadioStreamMetadata(
        title = if (advertisement) "" else sanitizeLiveRadioTitle(title.orEmpty()),
        advertisement = advertisement
    )
}

private const val LIVE_RADIO_RECORD_MIN_FIELDS = 5
private val liveRadioTitleSeparator = Regex("""\s+(?:-|–|—|\|{1,2})\s+""")
private val liveRadioDiscardableSegment = Regex(
    """(?i)^(?:https?://\S+|www\.\S+|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}|[0-9a-f]{16,})$"""
)

internal fun sanitizeLiveRadioTitle(value: String): String {
    val record = value.trim().split('~')
    if (record.size >= LIVE_RADIO_RECORD_MIN_FIELDS) {
        return record.take(2).map(String::trim).filter(String::isNotEmpty).joinToString(" - ").take(240)
    }
    val segments = value.trim().split(liveRadioTitleSeparator)
    val kept = segments.map(String::trim).filterNot { it.isEmpty() || liveRadioDiscardableSegment.matches(it) }
    val title = if (kept.size == segments.size) value.trim() else kept.joinToString(" - ")
    return title.take(240)
}

internal fun nextLiveRadioStreamMetadata(
    current: LiveRadioStreamMetadata,
    received: LiveRadioStreamMetadata
): LiveRadioStreamMetadata = when {
    received.advertisement || received.title.isNotBlank() -> received
    current.advertisement -> LiveRadioStreamMetadata()
    else -> current
}

internal fun liveRadioNowPlaying(
    metadata: LiveRadioStreamMetadata,
    stationName: String,
    advertisementLabel: String
): String = when {
    metadata.advertisement -> advertisementLabel
    normalizeRadioName(metadata.title) == normalizeRadioName(stationName) -> ""
    else -> metadata.title
}

internal data class LiveRadioSongLookupCandidate(
    val query: Pair<String, String>,
    val display: Pair<String, String> = query
)

internal fun liveRadioSongTitleAndArtist(nowPlaying: String, stationName: String): Pair<String, String> {
    val parts = nowPlaying.split(liveRadioTitleSeparator, limit = 2).map(String::trim)
    if (parts.size != 2 || parts.any(String::isEmpty)) return nowPlaying to stationName
    return withoutLiveRadioStationSuffix(parts[1], stationName) to parts[0]
}

internal fun liveRadioSongLookupCandidates(song: Pair<String, String>): List<LiveRadioSongLookupCandidate> {
    val withoutTrailingOn = liveRadioStationSuffix.matchEntire(song.first)
        ?.groupValues
        ?.get(1)
        ?.trim()
        ?.takeIf(String::isNotEmpty)
    return listOfNotNull(
        LiveRadioSongLookupCandidate(query = song),
        LiveRadioSongLookupCandidate(query = song.second to song.first),
        withoutTrailingOn?.let { LiveRadioSongLookupCandidate(query = it to song.second, display = song) }
    ).distinctBy(LiveRadioSongLookupCandidate::query)
}

internal suspend fun resolveLiveRadioSongArtwork(
    song: Pair<String, String>,
    lookup: suspend (Pair<String, String>) -> String?
): Pair<Pair<String, String>, String>? {
    for (candidate in liveRadioSongLookupCandidates(song)) {
        val artwork = lookup(candidate.query)?.takeIf(String::isNotBlank) ?: continue
        return candidate.display to artwork
    }
    return null
}

internal fun liveRadioSessionSubtitle(artist: String, stationName: String): String = when {
    stationName.isBlank() || normalizeRadioName(artist) == normalizeRadioName(stationName) -> artist
    artist.isBlank() -> stationName
    else -> "$artist · $stationName"
}

private val liveRadioStationSuffix = Regex("""^(.+)\s+on\s+(.+)$""", RegexOption.IGNORE_CASE)

private fun withoutLiveRadioStationSuffix(title: String, stationName: String): String {
    val match = liveRadioStationSuffix.matchEntire(title) ?: return title
    val suffixTokens = normalizeRadioName(match.groupValues[2]).split(' ').filter(String::isNotEmpty).toSet()
    val stationTokens = normalizeRadioName(stationName).split(' ').filter(String::isNotEmpty).toSet()
    if (suffixTokens.isEmpty() || stationTokens.isEmpty()) return title
    val namesStation = suffixTokens == stationTokens ||
        (suffixTokens.size >= 2 && (stationTokens.containsAll(suffixTokens) || suffixTokens.containsAll(stationTokens)))
    return if (namesStation) match.groupValues[1].trim() else title
}

internal fun liveRadioSongLookupTrack(title: String, artist: String): Track = Track(
    id = "live-radio-song:$artist|$title",
    title = title,
    artist = artist,
    album = "",
    durationMs = 0L,
    streamUrl = "",
    videoUrl = "",
    thumbnailUrl = "",
    largeThumbnailUrl = "",
    source = LIVE_RADIO_SOURCE,
    moodTags = emptySet(),
    energy = 50,
    vocal = 50,
    replayScore = 0,
    cacheScore = 0,
    accentStart = 0,
    accentEnd = 0
)

internal fun adjacentLiveRadioStation(
    stations: List<RadioStation>,
    currentTrackId: String,
    forward: Boolean
): RadioStation? {
    val index = stations.indexOfFirst { it.uuid == currentTrackId.removePrefix("live-radio:") }
    if (index < 0 || stations.size < 2) return null
    return stations[(index + if (forward) 1 else -1).mod(stations.size)]
}

internal fun liveRadioSkipAvailable(favorites: List<RadioStation>, currentTrackId: String?): Boolean =
    currentTrackId != null && adjacentLiveRadioStation(favorites, currentTrackId, forward = true) != null
