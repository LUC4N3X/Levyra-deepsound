package com.luc4n3x.levyra.data.editorial

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialPicksTest {
    private fun row(title: String, artist: String, album: String, duration: String, image: String = "https://m.media-amazon.com/images/I/51abc-L._SX472_SY472_BL0_QL100_.jpg") =
        """{"interface":"Web.TemplatesInterface.v1_0.Touch.WidgetsInterface.VisualRowItemElement","primaryText":"$title","secondaryText1":"$artist","secondaryText2":"$album","secondaryText3":"$duration","image":"$image"}"""

    private fun page(vararg rows: String) =
        """{"methods":[{"interface":"StorageInterface.v1_0.ClearGroupMethod","group":"x"},{"interface":"TemplateListInterface.v1_0.CreateAndBindTemplateMethod","template":{"interface":"Web.TemplatesInterface.v1_0.Touch.DetailTemplateInterface.DetailTemplate","headerImageAltText":"Pick","widgets":[{"interface":"Web.TemplatesInterface.v1_0.Touch.WidgetsInterface.VisualTableWidgetElement","items":[${rows.joinToString(",")}]}]}},{"interface":"TemplateListInterface.v1_0.CreateAndBindTemplateMethod","template":{"interface":"Web.TemplatesInterface.v1_0.Touch.DetailTemplateInterface.DetailTemplate","widgets":[{"items":[${row("Other", "Prefetched", "Page", "01:00")}]}]}}]}"""

    @Test
    fun editorialCoversAreMarkedForCleanup() {
        val cover = "https://m.media-amazon.com/images/I/cover._UX1000_.jpg"
        val marked = EditorialPickCovers.coverUrl(cover, "https://lead.jpg")
        assertEquals(cover to "https://lead.jpg", EditorialPickCovers.sourceOf(marked))
        assertEquals("https://lead.jpg", EditorialPickCovers.coverUrl("", "https://lead.jpg"))
        assertNull(EditorialPickCovers.sourceOf(cover))
    }

    @Test
    fun parsesOnlyThePlaylistTemplateRows() {
        val tracks = EditorialPlaylistParser.parse(page(row("Song A", "Artist A", "Album A", "04:05"), row("Song B", "Artist B", "Album B", "1:02:03")))
        assertEquals(listOf("Song A", "Song B"), tracks.map { it.title })
        assertEquals("Artist A", tracks[0].artist)
        assertEquals("Album A", tracks[0].album)
        assertEquals(245_000L, tracks[0].durationMs)
        assertEquals(3_723_000L, tracks[1].durationMs)
        assertEquals("https://m.media-amazon.com/images/I/51abc-L._SX600_SY600_BL0_QL100_.jpg", tracks[0].artworkUrl)
    }

    @Test
    fun dropsStoreExclusiveRecordingsAndDuplicates() {
        val tracks = EditorialPlaylistParser.parse(
            page(
                row("Cover Song (Amazon Music Original)", "Artist", "Single", "03:00"),
                row("Real Song", "Artist", "Amazon Original Sessions", "03:00"),
                row("Kept", "Artist", "Album", "03:00"),
                row("kept", "artist", "Other album", "03:10")
            )
        )
        assertEquals(listOf("Kept"), tracks.map { it.title })
    }

    @Test
    fun coverUsesTheLargeHeaderImage() {
        val body = page(row("A", "B", "C", "01:00")).replace("\"headerImageAltText\":\"Pick\"", "\"headerImage\":\"https://m.media-amazon.com/images/I/413i3ko5OLL.jpg\"")
        assertEquals("https://m.media-amazon.com/images/I/413i3ko5OLL._UX1000_.jpg", EditorialPlaylistParser.parsePage(body).coverUrl)
        assertEquals("https://m.media-amazon.com/images/I/x._UX1000_.jpg", EditorialPlaylistParser.cover("https://m.media-amazon.com/images/I/x._SX500_SY500_.jpg"))
        assertEquals("", EditorialPlaylistParser.cover("http://insecure/x.jpg"))
    }

    @Test
    fun badgeCleanupRepaintsOnlyTheCornerFromItsSurroundings() {
        val size = 100
        val background = 0xFF336699.toInt()
        val pixels = IntArray(size * size) { background }
        for (y in 4..11) for (x in 81..93) pixels[y * size + x] = 0xFFFFFFFF.toInt()
        pixels[50 * size + 50] = 0xFF000000.toInt()
        EditorialCoverCleanup.removeBadge(pixels, size, size)
        for (y in 4..11) for (x in 81..93) assertEquals(background, pixels[y * size + x])
        assertEquals(0xFF000000.toInt(), pixels[50 * size + 50])
        EditorialCoverCleanup.removeBadge(IntArray(4), 2, 2)
    }

    @Test
    fun stripsStoreContentMarkersIntoTheExplicitFlag() {
        val tracks = EditorialPlaylistParser.parse(
            page(
                row("honeybee", "Artist", "you seem pretty sad [Explicit]", "03:43"),
                row("Song (Clean)", "Other", "Album", "02:00"),
                row("Explicit Content", "Third", "Album", "02:00")
            )
        )
        assertEquals(listOf("honeybee", "Song", "Explicit Content"), tracks.map { it.title })
        assertEquals("you seem pretty sad", tracks[0].album)
        assertEquals(listOf(true, false, false), tracks.map { it.explicit })
    }

    @Test
    fun returnsEmptyForErrorPagesAndGarbage() {
        assertTrue(EditorialPlaylistParser.parse("""{"methods":[{"interface":"TemplateListInterface.v1_0.CreateAndBindTemplateMethod","template":{"interface":"Web.TemplatesInterface.v1_0.Touch.MessageTemplateInterface.MessageTemplate","message":"x"}}]}""").isEmpty())
        assertTrue(EditorialPlaylistParser.parse("not json").isEmpty())
        assertTrue(EditorialPlaylistParser.parse("").isEmpty())
        assertTrue(EditorialPlaylistParser.parse(page(row("A", "B", "C", "01:00")).substringBefore("]}]}}")).isEmpty())
    }

    @Test
    fun durationAndArtworkAreDefensive() {
        assertEquals(0L, EditorialPlaylistParser.durationMs(""))
        assertEquals(0L, EditorialPlaylistParser.durationMs("4:x5"))
        assertEquals("", EditorialPlaylistParser.artwork("http://example.com/a.jpg", 600))
        assertEquals("https://m.media-amazon.com/images/I/plain.jpg", EditorialPlaylistParser.artwork("https://m.media-amazon.com/images/I/plain.jpg", 600))
    }

    @Test
    fun everyLevyraLanguageGetsEveryPick() {
        LevyraLanguageCatalog.selectableLanguages.forEach { language ->
            val sources = EditorialPickCatalog.sources(language.code)
            assertEquals(language.code, EditorialPick.entries, sources.map { it.pick })
            sources.forEach { assertTrue(language.code, EditorialPickCatalog.isAsin(it.asin)) }
        }
    }

    @Test
    fun languagesWithoutTerritoryFallBackToEnglish() {
        assertEquals(EditorialTerritory.IT, EditorialPickCatalog.territory("it"))
        assertEquals(EditorialTerritory.ES, EditorialPickCatalog.territory("ca"))
        assertEquals(EditorialTerritory.BR, EditorialPickCatalog.territory("pt-BR"))
        assertEquals(EditorialTerritory.IN, EditorialPickCatalog.territory("ta"))
        assertEquals(EditorialTerritory.GB, EditorialPickCatalog.territory("ru"))
        assertEquals(EditorialTerritory.GB, EditorialPickCatalog.territory("ko"))
        assertEquals(EditorialTerritory.GB, EditorialPickCatalog.territory("en"))
        val brazil = EditorialPickCatalog.sources("pt-BR").associateBy { it.pick }
        assertEquals(EditorialTerritory.BR, brazil.getValue(EditorialPick.Viral).territory)
        assertEquals(EditorialTerritory.GB, brazil.getValue(EditorialPick.Rising).territory)
        assertEquals(EditorialTerritory.BR, brazil.getValue(EditorialPick.Urban).territory)
        val german = EditorialPickCatalog.sources("de").associateBy { it.pick }
        assertEquals(EditorialTerritory.DE, german.getValue(EditorialPick.Viral).territory)
        assertEquals(EditorialTerritory.GB, german.getValue(EditorialPick.Urban).territory)
    }

    @Test
    fun happyUsesTheLocalPlaylistElseTheUnitedStatesOne() {
        fun happy(code: String) = EditorialPickCatalog.sources(code).single { it.pick == EditorialPick.Happy }
        assertEquals(EditorialPick.Happy, EditorialPickCatalog.sources("it").first().pick)
        assertEquals("B0861C388S", happy("fr").asin)
        assertEquals(EditorialTerritory.GB, happy("en").territory)
        listOf("it", "de", "ja", "pt-BR", "hi", "ru").forEach { code ->
            assertEquals(code, EditorialTerritory.US, happy(code).territory)
            assertEquals(code, "B0861VPZ6D", happy(code).asin)
        }
        assertEquals(EditorialTerritory.GB, EditorialPickCatalog.sources("ru").single { it.pick == EditorialPick.Viral }.territory)
        assertEquals(happy("it"), EditorialPickSource.parse(happy("it").playlistId))
    }

    @Test
    fun playlistIdRoundTripsAndRejectsForeignIds() {
        val source = EditorialPickCatalog.sources("de").first()
        assertEquals(source, EditorialPickSource.parse(source.playlistId))
        assertNull(EditorialPickSource.parse("PL4fGSI1pDJn5BPviUFX4a3IMnAgyknC68"))
        assertNull(EditorialPickSource.parse("editorial:viral:XX:B08DK7Z72X"))
        assertNull(EditorialPickSource.parse("editorial:viral:IT:../../etc"))
        assertNull(EditorialPickSource.parse("editorial:viral:IT"))
    }

    @Test
    fun cacheCodecRoundTripsAndRejectsUnsafeArtwork() {
        val playlist = EditorialPickPlaylist(1_000L, listOf(EditorialPlaylistTrack("Song", "Artist", "Album", 200_000L, "https://img/a.jpg", explicit = true)))
        assertEquals(playlist, EditorialPickCodec.decode(EditorialPickCodec.encode(playlist)))
        val unsafe = EditorialPickCodec.encode(playlist.copy(tracks = listOf(playlist.tracks[0].copy(artworkUrl = "file:///data/x"))))
        assertEquals("", EditorialPickCodec.decode(unsafe)?.tracks?.single()?.artworkUrl)
        assertNull(EditorialPickCodec.decode("{\"schema\":99}"))
    }

    @Test
    fun sessionNeedsEveryField() {
        val raw = """{"csrf":{"token":"t","ts":"1","rnd":"2"},"deviceId":"d","sessionId":"s","version":"1.0"}"""
        assertNotNull(EditorialPickCodec.session(raw, 5L))
        assertNull(EditorialPickCodec.session(raw.replace("\"deviceId\":\"d\",", ""), 5L))
    }

    @Test
    fun showHomeBodyCarriesTerritoryAndDeeplink() {
        val session = EditorialSession("t", "1", "2", "d", "s", "1.0", 0L)
        val body = JSONObject(EditorialPickCodec.showHomeBody(EditorialTerritory.JP, session, "/playlists/B08FX3MBH7", "Asia/Tokyo", 9L))
        assertEquals("/playlists/B08FX3MBH7", JSONObject(body.getString("deeplink")).getString("deeplink"))
        val headers = JSONObject(body.getString("headers"))
        assertEquals("music.amazon.co.jp", headers.getString("x-amzn-music-domain"))
        assertEquals("ja_JP", headers.getString("x-amzn-device-language"))
        assertEquals("JPY", headers.getString("x-amzn-currency-of-preference"))
        assertEquals("1", JSONObject(headers.getString("x-amzn-csrf")).getString("timestamp"))
    }

    @Test
    fun recognisesYoutubeChartVideoPlaylists() {
        assertTrue(isYoutubeChartVideoPlaylist("VLPL4fGSI1pDJn4BS_9asdKGOdwGJr-5JJVu"))
        assertTrue(isYoutubeChartVideoPlaylist("PL4fGSI1pDJn5BPviUFX4a3IMnAgyknC68"))
        assertTrue(!isYoutubeChartVideoPlaylist("OLAK5uy_lOjIgcbrxv7bPplDRWt5bu9jLuye6bA8A"))
    }

    @Test
    fun leadArtistsAreDistinctAndCapped() {
        val tracks = listOf("A", "B", "A", "", "C", "D").map { EditorialPlaylistTrack("t$it", it, "", 0L, "") }
        assertEquals("A, B, C", EditorialPickPlaylist(0L, tracks).leadArtists)
    }

    @Test
    fun tracksEnterTheCatalogMatchingPath() {
        val track = EditorialPlaylistTrack("Song", "Artist", "Album", 1_000L, "https://img/a.jpg").toTrack()
        assertTrue(track.id.startsWith("editorial-"))
        assertEquals("", track.streamUrl)
        assertEquals("", track.videoUrl)
        assertEquals(track.id, EditorialPlaylistTrack("song", "ARTIST", "x", 0L, "").toTrack().id)
    }

    @Test
    fun responseBodiesAboveTheLimitAreRejectedWithOrWithoutContentLength() {
        assertEquals("abcd", "abcd".toResponseBody().bytesWithin(4)?.decodeToString())
        assertNull("abcde".toResponseBody().bytesWithin(4))
        assertEquals("abcd", Buffer().writeUtf8("abcd").asResponseBody(contentLength = -1L).bytesWithin(4)?.decodeToString())
        assertNull(Buffer().writeUtf8("abcde").asResponseBody(contentLength = -1L).bytesWithin(4))
    }

    @Test
    fun contentCountryWinsOverTheLanguage() {
        fun territory(code: String, country: String, pick: EditorialPick) =
            EditorialPickCatalog.sources(code, country).single { it.pick == pick }.territory
        assertEquals(EditorialTerritory.IT, territory("en", "it", EditorialPick.Viral))
        assertEquals(EditorialTerritory.GB, territory("hi", "gb", EditorialPick.Viral))
        assertEquals(EditorialTerritory.US, territory("en", "us", EditorialPick.Happy))
        assertEquals(EditorialTerritory.GB, territory("hi", "us", EditorialPick.Fresh))
        assertEquals(EditorialTerritory.ES, territory("es", "mx", EditorialPick.Viral))
        assertEquals(EditorialPickCatalog.sources("hi"), EditorialPickCatalog.sources("hi", ""))
    }
}
