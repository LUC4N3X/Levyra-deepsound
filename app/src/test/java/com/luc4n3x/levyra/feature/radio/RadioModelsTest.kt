package com.luc4n3x.levyra.feature.radio

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.ui.i18n.LevyraLiveRadioCatalog
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RadioModelsTest {
    @Test
    fun everyLevyraLanguageHasAnExactRadioPreference() {
        val codes = LevyraLanguageCatalog.languages.map { it.code }

        assertEquals(codes, codes.map { RadioLanguagePreferences.forLevyraLanguage(it).levyraCode })
        assertEquals("IT", RadioLanguagePreferences.forLevyraLanguage("it").primaryCountry)
        assertEquals("DE", RadioLanguagePreferences.forLevyraLanguage("de").primaryCountry)
        assertEquals("FR", RadioLanguagePreferences.forLevyraLanguage("fr").primaryCountry)
        assertEquals("ES", RadioLanguagePreferences.forLevyraLanguage("es").primaryCountry)
        assertEquals("GB", RadioLanguagePreferences.forLevyraLanguage("en").primaryCountry)
        assertEquals("Arabic", RadioLanguagePreferences.forLevyraLanguage("ar").radioLanguages.single())
    }

    @Test
    fun everyLevyraLanguageHasCompleteLiveRadioCopy() {
        LevyraLanguageCatalog.languages.forEach { language ->
            val strings = LevyraLiveRadioCatalog.forCode(language.code)
            assertTrue(strings.subtitle.isNotBlank())
            assertTrue(strings.exploreSubtitle.isNotBlank())
            assertTrue(strings.searchHint.isNotBlank())
            assertTrue(RadioCategory.entries.map(strings::category).all(String::isNotBlank))
        }
    }

    @Test
    fun streamPolicyAllowsPublicHttpAndRejectsLocalTargets() {
        assertTrue(RadioUrlPolicy.isAllowed("https://stream.example.org/live.mp3"))
        assertTrue(RadioUrlPolicy.isAllowed("http://93.184.216.34:8000/radio"))
        assertFalse(RadioUrlPolicy.isAllowed("file:///data/local/tmp/audio"))
        assertFalse(RadioUrlPolicy.isAllowed("http://localhost:8000/live"))
        assertFalse(RadioUrlPolicy.isAllowed("http://127.0.0.1/live"))
        assertFalse(RadioUrlPolicy.isAllowed("http://192.168.1.20/live"))
        assertFalse(RadioUrlPolicy.isAllowed("https://user:pass@example.org/live"))
    }

    @Test
    fun publicDnsAllowsPublicAddressAndRejectsPrivateOrLoopback() {
        val publicIp = InetAddress.getByName("93.184.216.34")
        val loopback = InetAddress.getByName("127.0.0.1")
        val privateIp = InetAddress.getByName("192.168.1.1")
        val ipv6Loopback = InetAddress.getByName("::1")

        val allowedDns = RadioUrlPolicy.publicDns { listOf(publicIp) }
        assertEquals(listOf(publicIp), allowedDns.lookup("stream.example.org"))

        val loopbackDns = RadioUrlPolicy.publicDns { listOf(loopback) }
        try {
            loopbackDns.lookup("localhost")
            fail("Expected UnknownHostException for loopback")
        } catch (_: UnknownHostException) {
        }

        val privateDns = RadioUrlPolicy.publicDns { listOf(privateIp) }
        try {
            privateDns.lookup("internal.lan")
            fail("Expected UnknownHostException for private IP")
        } catch (_: UnknownHostException) {
        }

        val ipv6LoopbackDns = RadioUrlPolicy.publicDns { listOf(ipv6Loopback) }
        try {
            ipv6LoopbackDns.lookup("local6")
            fail("Expected UnknownHostException for IPv6 loopback")
        } catch (_: UnknownHostException) {
        }

        val emptyDns = RadioUrlPolicy.publicDns { emptyList() }
        try {
            emptyDns.lookup("empty.example.org")
            fail("Expected UnknownHostException for empty address list")
        } catch (_: UnknownHostException) {
        }
    }

    @Test
    fun safeFaviconUrlRejectsUnsafeTargetsAndAcceptsPublicHttp() {
        val base = station(uuid = "test-station")
        assertEquals("", base.copy(faviconUrl = "http://127.0.0.1/icon.png").safeFaviconUrl)
        assertEquals("", base.copy(faviconUrl = "http://192.168.1.1/icon.png").safeFaviconUrl)
        assertEquals("", base.copy(faviconUrl = "http://10.0.0.1/icon.png").safeFaviconUrl)
        assertEquals("", base.copy(faviconUrl = "http://localhost/icon.png").safeFaviconUrl)
        assertEquals("", base.copy(faviconUrl = "http://[::1]/icon.png").safeFaviconUrl)
        assertEquals("", base.copy(faviconUrl = "file:///data/local/tmp/icon.png").safeFaviconUrl)
        assertEquals("https://radio.example/icon.png", base.copy(faviconUrl = "https://radio.example/icon.png").safeFaviconUrl)
    }

    @Test
    fun rankingDropsBrokenUnsafeAndDuplicateStations() {
        val strong = station(uuid = "station-a", votes = 900, clicks = 20_000)
        val duplicate = station(uuid = "station-b", name = "  TEST--RADIO ", votes = 20, clicks = 10)
        val broken = station(uuid = "station-c", name = "Broken", ok = false)
        val private = station(uuid = "station-d", name = "Private", url = "http://10.0.0.4/live")

        val result = filterAndRankRadioStations(listOf(duplicate, broken, private, strong))

        assertEquals(listOf(strong), result)
    }

    @Test
    fun searchMatchesPunctuationAndKeepsStaleButPlayableStations() {
        val target = station(
            uuid = "181-fm-salsa",
            name = "181.FM Salsa",
            url = "http://relay.181.fm:8098/",
            ok = false
        )
        val unrelated = station(
            uuid = "181-classic",
            name = "181.FM Classic Hits",
            url = "https://radio.example/classic"
        )

        val result = filterAndRankRadioSearchResults(listOf(unrelated, target), "181 salsa")

        assertEquals(listOf(target), result)
        assertTrue(radioStationMatchesSearch(target, "181 salsa"))
        assertTrue(radioStationMatchesSearch(target, "181.fm salsa"))
        assertFalse(radioStationMatchesSearch(unrelated, "181 salsa"))
    }

    @Test
    fun recoveryStreamsPreferFreshUrlThenSameBroadcasterSiblingsOnly() {
        val broken = station(uuid = "tamil-sun-a", name = "Tamil Sun FM", url = "http://192.99.4.210:3596/", ok = false)
            .copy(countryCode = "IN", homepageUrl = "https://tamilsunradio.com/")
        val fresh = broken.copy(resolvedStreamUrl = "https://fresh.tamilsun.example/live")
        val sibling = station(uuid = "tamil-sun-b", name = "Tamil Sun FM", url = "https://usa2.fastcast4u.com/proxy/tamilsun?mp=/;")
            .copy(countryCode = "IN")
        val brokenSibling = station(uuid = "tamil-sun-c", name = "tamil sun fm", url = "https://dead.example/sun", ok = false)
            .copy(countryCode = "IN")
        val sameNameElsewhere = station(uuid = "sun-us", name = "Tamil Sun FM", url = "https://other.example/sun")
            .copy(countryCode = "US", homepageUrl = "https://other.example/")
        val differentStation = station(uuid = "suryan", name = "Suryan FM", url = "https://suryan.example/live")
            .copy(countryCode = "IN")
        val duplicateOfOwn = station(uuid = "tamil-sun-d", name = "Tamil Sun FM", url = broken.streamUrl).copy(countryCode = "IN")

        assertEquals(
            listOf(
                "https://fresh.tamilsun.example/live",
                "https://usa2.fastcast4u.com/proxy/tamilsun?mp=/;",
                "https://dead.example/sun"
            ),
            liveRadioRecoveryStreamUrls(
                broken,
                fresh,
                listOf(brokenSibling, sameNameElsewhere, differentStation, duplicateOfOwn, sibling, broken)
            )
        )
        assertEquals(emptyList<String>(), liveRadioRecoveryStreamUrls(broken, null, listOf(differentStation, sameNameElsewhere)))
    }

    @Test
    fun healthySiblingsWithoutServerInsertedAdsComeFirst() {
        val station = station(uuid = "telugu-a", name = "Telugu FM", url = "https://dead.example/telugu").copy(countryCode = "IN")
        val adInserting = station(uuid = "telugu-b", name = "Telugu FM", url = "https://stream-289.surfernetwork.com/abc", votes = 5_000)
            .copy(countryCode = "IN")
        val clean = station(uuid = "telugu-c", name = "Telugu FM", url = "https://icecast.example/telugu", votes = 10)
            .copy(countryCode = "IN")

        assertEquals(
            listOf("https://icecast.example/telugu", "https://stream-289.surfernetwork.com/abc"),
            liveRadioSiblingStreamUrls(station, listOf(adInserting, clean))
        )
        assertTrue(isAdInsertingRadioStream("https://stream-151.zeno.fm/7kbt507d3qzuv"))
        assertFalse(isAdInsertingRadioStream("https://notzeno.fm/live"))
    }

    @Test
    fun retryUsesAlternateOnceThenStopsAfterBoundedBackoff() {
        val station = station(uuid = "station-a").copy(
            streamUrl = "https://radio.example/original",
            resolvedStreamUrl = "https://radio.example/resolved"
        )

        assertEquals("https://radio.example/original", liveRadioRetryPlan(station, station.preferredStreamUrl, 1)?.streamUrl)
        assertEquals(3_000L, liveRadioRetryPlan(station, station.streamUrl, 2)?.delayMs)
        assertEquals(null, liveRadioRetryPlan(station, station.streamUrl, 4))
    }

    @Test
    fun resolvablePlaylistIsUsedAsAlternateButUnsupportedPlaylistsAreNot() {
        val station = station(uuid = "181-salsa").copy(
            streamUrl = "http://www.181.fm/stream/pls/181-salsa.pls",
            resolvedStreamUrl = "http://listen.181fm.com/181-salsa_128k.mp3"
        )
        val asx = station.copy(streamUrl = "http://www.181.fm/stream/asx/181-salsa.asx")

        assertEquals("http://listen.181fm.com/181-salsa_128k.mp3", station.preferredStreamUrl)
        assertEquals("http://www.181.fm/stream/pls/181-salsa.pls", station.alternateStreamUrl)
        assertEquals(station.alternateStreamUrl, liveRadioRetryPlan(station, station.preferredStreamUrl, 1)?.streamUrl)
        assertEquals("", asx.alternateStreamUrl)
        assertEquals(asx.preferredStreamUrl, liveRadioRetryPlan(asx, asx.preferredStreamUrl, 1)?.streamUrl)
        assertTrue(isRadioPlaylistUrl("https://radio.example/live.M3U?x=1"))
        assertFalse(isRadioPlaylistUrl("https://radio.example/live.m3u8"))
    }

    @Test
    fun searchRanksExactNameAboveMorePopularPartialMatches() {
        val exact = station(
            uuid = "181-salsa",
            name = "181.FM - Salsa",
            url = "http://listen.181fm.com/181-salsa_128k.mp3",
            votes = 800
        )
        val popular = station(
            uuid = "salsa-181",
            name = "Salsa Hits",
            url = "https://radio.example/salsa",
            votes = 90_000
        ).copy(tags = listOf("181", "fm"))

        val result = filterAndRankRadioSearchResults(listOf(popular, exact), "181.fm salsa")

        assertEquals(listOf(exact, popular), result)
        assertEquals(listOf("salsa", "181"), radioSearchRequestTokens("181.fm salsa"))
    }

    @Test
    fun searchIgnoresDiacriticsInNamesAndQueries() {
        val precomposed = station(uuid = "a", name = "Salsa Clásica Éxitos", url = "https://radio.example/a")
        val decomposed = station(uuid = "b", name = "Radio Clásica", url = "https://radio.example/b")

        assertTrue(radioStationMatchesSearch(precomposed, "salsa clasica exitos"))
        assertTrue(radioStationMatchesSearch(decomposed, "clásica"))
        assertEquals("181 fm awesome 80s", normalizeRadioName("181.FM - Awesome 80’s"))
        assertEquals("rocknroll", normalizeRadioName("Rock'n'Roll"))
        assertEquals("", station(uuid = "c").copy(codec = "UNKNOWN", bitrateKbps = 0).qualityLabel)
    }

    @Test
    fun playerTrackNeverCarriesUnverifiedRemoteArtwork() {
        val station = station(uuid = "a").copy(faviconUrl = "https://station.example/logo.png")

        assertEquals("", station.toTrack().thumbnailUrl)
        assertEquals("", station.toTrack().largeThumbnailUrl)
        assertEquals("file:///cache/a.img", station.toTrack(artwork = "file:///cache/a.img").thumbnailUrl)
    }

    @Test
    fun searchDropsSameStreamPublishedUnderDifferentNames() {
        val first = station(uuid = "a", name = "181.FM Salsa", url = "http://relay.181.fm:8098/", votes = 900)
        val second = station(uuid = "b", name = "181.FM - Salsa", url = "https://relay.181.fm:8098", votes = 10)

        assertEquals(listOf(first), filterAndRankRadioSearchResults(listOf(second, first), "181 salsa"))
    }

    @Test
    fun icyAdvertisementNeedsExplicitBroadcasterMarker() {
        val adswizz = liveRadioStreamMetadata("Shopify", "StreamTitle='Shopify';adw_ad='true';durationMilliseconds='30000';")
        val preroll = liveRadioStreamMetadata("", "StreamTitle='';insertionType='preroll';")
        val song = liveRadioStreamMetadata("Advert - Commercial Break", "StreamTitle='Advert - Commercial Break';StreamUrl='';")

        assertTrue(adswizz.advertisement)
        assertEquals("", adswizz.title)
        assertTrue(preroll.advertisement)
        assertFalse(song.advertisement)
        assertEquals("Advert - Commercial Break", song.title)
    }

    @Test
    fun icyTitleDropsUrlUuidAndHashSegmentsOnly() {
        assertEquals("Artist - Song", sanitizeLiveRadioTitle("Artist - Song - https://station.example/now"))
        assertEquals("Artist - Song", sanitizeLiveRadioTitle("Artist - Song || 0123456789abcdef0123"))
        assertEquals("AC/DC - T.N.T.", sanitizeLiveRadioTitle("  AC/DC - T.N.T.  "))
        assertEquals(
            "AITCH - RMB (RING MY BELL)",
            sanitizeLiveRadioTitle("AITCH~RMB (RING MY BELL)~~0~~131~2026-09-24T20:42:27~2026-09-24T20:42:27~Radio 105")
        )
        assertEquals("Up~Down Mix", sanitizeLiveRadioTitle("Up~Down Mix"))
        assertEquals("AC~DC~Live", sanitizeLiveRadioTitle("AC~DC~Live"))
        assertEquals("Sarah Brightman - Time To Say Goodbye", sanitizeLiveRadioTitle("Sarah Brightman - Time To Say Goodbye"))
    }

    @Test
    fun blankIcyBlockKeepsSongButEndsAdvertisement() {
        val song = LiveRadioStreamMetadata("Artist - Song")
        val ad = LiveRadioStreamMetadata(advertisement = true)
        val blank = LiveRadioStreamMetadata()

        assertEquals(song, nextLiveRadioStreamMetadata(song, blank))
        assertEquals(blank, nextLiveRadioStreamMetadata(ad, blank))
        assertEquals(ad, nextLiveRadioStreamMetadata(song, ad))
    }

    @Test
    fun nowPlayingHidesStationIdentAndLocalizesAdvertisement() {
        assertEquals("", liveRadioNowPlaying(LiveRadioStreamMetadata("181.FM Salsa"), "181.FM - Salsa", "Ad"))
        assertEquals("Ad", liveRadioNowPlaying(LiveRadioStreamMetadata(advertisement = true), "181.FM - Salsa", "Ad"))
        assertEquals("Artist - Song", liveRadioNowPlaying(LiveRadioStreamMetadata("Artist - Song"), "181.FM - Salsa", "Ad"))
        assertEquals("Pubblicità", LevyraLiveRadioCatalog.advertisement("it"))
    }

    @Test
    fun sessionMetadataSplitsSongFromArtistAndFallsBackToStation() {
        assertEquals("Song" to "Artist", liveRadioSongTitleAndArtist("Artist - Song", "KX Radio"))
        assertEquals("Song - Live" to "Artist", liveRadioSongTitleAndArtist("Artist - Song - Live", "KX Radio"))
        assertEquals("Ad" to "KX Radio", liveRadioSongTitleAndArtist("Ad", "KX Radio"))
        assertEquals("Morning Show" to "KX Radio", liveRadioSongTitleAndArtist("Morning Show", "KX Radio"))
        assertEquals("AC-DC" to "KX Radio", liveRadioSongTitleAndArtist("AC-DC", "KX Radio"))
        assertEquals("Money Talks" to "AC/DC", liveRadioSongTitleAndArtist("AC/DC - Money Talks on 94.1 The Loon", "94.1 The Loon"))
        assertEquals("Money Talks" to "AC/DC", liveRadioSongTitleAndArtist("AC/DC - Money Talks on The Loon", "KQRS 94.1 The Loon"))
        assertEquals("Turn On The Light" to "Artist", liveRadioSongTitleAndArtist("Artist - Turn On The Light", "KX Radio"))
        assertEquals("Hold On" to "Artist", liveRadioSongTitleAndArtist("Artist - Hold On on KX Radio", "KX Radio"))
        assertEquals("Live on Air" to "Artist", liveRadioSongTitleAndArtist("Artist - Live on Air", "KX Radio"))
        assertEquals("Life on Mars" to "Artist", liveRadioSongTitleAndArtist("Artist - Life on Mars", "Mars FM"))
    }

    @Test
    fun songLookupFallsBackToTheTitleWithoutAnUnknownStationSuffix() {
        assertEquals(
            listOf(
                LiveRadioSongLookupCandidate(query = "Money Talks on KQRS" to "AC/DC"),
                LiveRadioSongLookupCandidate(query = "AC/DC" to "Money Talks on KQRS"),
                LiveRadioSongLookupCandidate(
                    query = "Money Talks" to "AC/DC",
                    display = "Money Talks on KQRS" to "AC/DC"
                )
            ),
            liveRadioSongLookupCandidates("Money Talks on KQRS" to "AC/DC")
        )
        assertEquals(
            listOf(
                LiveRadioSongLookupCandidate(query = "Song" to "Artist"),
                LiveRadioSongLookupCandidate(query = "Artist" to "Song")
            ),
            liveRadioSongLookupCandidates("Song" to "Artist")
        )
    }

    @Test
    fun songArtworkFallbackKeepsRealSongTitleContainingOn() = runBlocking {
        val queried = mutableListOf<Pair<String, String>>()
        val resolved = resolveLiveRadioSongArtwork("Life on Mars" to "Artist") { query ->
            queried += query
            if (query == "Life" to "Artist") "https://cdn.example.org/cover.jpg" else null
        }

        assertEquals(
            listOf("Life on Mars" to "Artist", "Artist" to "Life on Mars", "Life" to "Artist"),
            queried
        )
        assertEquals(("Life on Mars" to "Artist") to "https://cdn.example.org/cover.jpg", resolved)
    }

    @Test
    fun songArtworkSwappedCandidateFlipsDisplayTitleAndArtist() = runBlocking {
        val resolved = resolveLiveRadioSongArtwork("Artist" to "Life on Mars") { query ->
            if (query == "Life on Mars" to "Artist") "https://cdn.example.org/cover.jpg" else null
        }

        assertEquals(("Life on Mars" to "Artist") to "https://cdn.example.org/cover.jpg", resolved)
    }

    @Test
    fun sessionSubtitleKeepsTheStationNextToTheArtist() {
        assertEquals("Yes · 94.1 The Loon", liveRadioSessionSubtitle("Yes", "94.1 The Loon"))
        assertEquals("KX Radio", liveRadioSessionSubtitle("KX Radio", "KX Radio"))
        assertEquals("Yes", liveRadioSessionSubtitle("Yes", ""))
    }

    @Test
    fun adjacentStationWrapsAroundTheFavoriteList() {
        val stations = listOf(station("a"), station("b"), station("c"))

        assertEquals("b", adjacentLiveRadioStation(stations, "live-radio:a", forward = true)?.uuid)
        assertEquals("a", adjacentLiveRadioStation(stations, "live-radio:c", forward = true)?.uuid)
        assertEquals("c", adjacentLiveRadioStation(stations, "live-radio:a", forward = false)?.uuid)
        assertEquals("b", adjacentLiveRadioStation(stations, "live-radio:c", forward = false)?.uuid)
    }

    @Test
    fun adjacentStationNeedsTheCurrentStationAndAnotherOne() {
        assertEquals(null, adjacentLiveRadioStation(listOf(station("a"), station("b")), "live-radio:x", forward = true))
        assertEquals(null, adjacentLiveRadioStation(listOf(station("a")), "live-radio:a", forward = true))
        assertEquals(null, adjacentLiveRadioStation(emptyList(), "live-radio:a", forward = false))
    }

    @Test
    fun skipIsAvailableOnlyForAFavoriteWithAnotherFavorite() {
        val favorites = listOf(station("a"), station("b"))

        assertTrue(liveRadioSkipAvailable(favorites, "live-radio:a"))
        assertFalse(liveRadioSkipAvailable(favorites, "live-radio:x"))
        assertFalse(liveRadioSkipAvailable(listOf(station("a")), "live-radio:a"))
        assertFalse(liveRadioSkipAvailable(favorites, null))
    }

    private fun station(
        uuid: String,
        name: String = "Test Radio",
        url: String = "https://stream.example.org/live",
        votes: Int = 100,
        clicks: Int = 1_000,
        ok: Boolean = true
    ) = RadioStation(
        uuid = uuid,
        name = name,
        streamUrl = url,
        resolvedStreamUrl = url,
        faviconUrl = "",
        homepageUrl = "",
        country = "Italy",
        countryCode = "IT",
        language = "Italian",
        tags = listOf("music"),
        codec = "MP3",
        bitrateKbps = 128,
        votes = votes,
        clickCount = clicks,
        lastCheckOk = ok
    )

    @Test
    fun internetRequiredStringIsProperlyLocalized() {
        val nonEnglishCodes = listOf("uk", "ru", "tr", "ja", "ko", "hi", "th", "he")
        nonEnglishCodes.forEach { code ->
            val message = LevyraLiveRadioCatalog.forCode(code).internetRequired
            assertFalse("Language $code contains unlocalized 'Internet': $message", message.contains("Internet"))
        }
    }

    @Test
    fun serverPoolFallbackExpiresFasterThanDiscoveredServers() = kotlinx.coroutines.runBlocking {
        var currentTime = 1_000L
        var lookupCount = 0
        val pool = RadioBrowserServerPool(
            lookup = {
                lookupCount++
                emptyArray()
            },
            now = { currentTime }
        )

        pool.servers()
        assertEquals(1, lookupCount)

        currentTime += 4 * 60 * 1000L
        pool.servers()
        assertEquals(1, lookupCount)

        currentTime += 2 * 60 * 1000L
        pool.servers()
        assertEquals(2, lookupCount)
    }
}
