package com.luc4n3x.levyra.data.lastfm

import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.feature.discovery.track
import com.luc4n3x.levyra.ui.i18n.genreChartCopy
import com.luc4n3x.levyra.ui.i18n.genreChartGenreNameCodes
import com.luc4n3x.levyra.ui.i18n.genreChartGenreNames
import com.luc4n3x.levyra.ui.i18n.genreChartLocalizationCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LastFmGenreChartsTest {

    @Test
    fun decadeCategoriesUseLastFmDecadeTags() {
        fun decade(title: String) = LastFmGenreTags.forCategory(ExploreCategory(title = title, params = "p", sectionIndex = -1))
        assertEquals(listOf("50s"), decade("1950s"))
        assertEquals(listOf("80s"), decade("1980-е"))
        assertEquals(listOf("00s"), decade("2000s"))
        assertEquals(listOf("2010s"), decade("Anni 2010"))
        assertEquals(listOf("hip-hop"), LastFmGenreTags.forCategory(ExploreCategory(title = "Hip-hop", params = "p", sectionIndex = 1)))
        assertNull(LastFmGenreTags.decadeOf(ExploreCategory(title = "1980s", params = "p", sectionIndex = 2)))
        assertNull(LastFmGenreTags.decadeOf(ExploreCategory(title = "1940s", params = "p", sectionIndex = -1)))
    }

    @Test
    fun parsesRecordedTagPagesIntoFiftyRankedTracks() {
        val rock = LastFmGenreChartParser.parseTagPage(fixture("tag-rock-tracks.html")) as LastFmChartPage.Found
        val hipHop = LastFmGenreChartParser.parseTagPage(fixture("tag-hip-hop-tracks.html")) as LastFmChartPage.Found

        assertEquals(50, rock.entries.size)
        assertEquals((1..50).toList(), rock.entries.map { it.rank })
        assertEquals(LastFmChartEntry(1, "Everlong", "Foo Fighters", 0L), rock.entries.first())
        assertEquals("Lover, You Should've Come Over", rock.entries[2].title)
        assertEquals(50, hipHop.entries.size)
        assertTrue(hipHop.entries.all { it.title.isNotBlank() && it.artist.isNotBlank() && !it.title.contains("&#") })
    }

    @Test
    fun fallsBackToVisibleCellsWhenPlayButtonDataDisappears() {
        val stripped = fixture("tag-rock-tracks.html")
            .replace(Regex("data-track-name=\"[^\"]*\""), "")
            .replace(Regex("data-artist-name=\"[^\"]*\""), "")

        val page = LastFmGenreChartParser.parseTagPage(stripped) as LastFmChartPage.Found

        assertEquals(50, page.entries.size)
        assertEquals("Everlong" to "Foo Fighters", page.entries.first().title to page.entries.first().artist)
    }

    @Test
    fun usesPageOffsetWhenRankCellIsMissing() {
        val unranked = fixture("tag-rock-tracks.html").replace(Regex("class=\"chartlist-index\">\\s*\\d+"), "class=\"chartlist-index\">")

        val page = LastFmGenreChartParser.parseTagPage(unranked, rankOffset = 50) as LastFmChartPage.Found

        assertEquals(51, page.entries.first().rank)
        assertEquals(100, page.entries.last().rank)
    }

    @Test
    fun reportsChallengeAndRedesignedPagesAsFailures() {
        assertEquals(LastFmChartPage.Failed("challenge"), LastFmGenreChartParser.parseTagPage(fixture("challenge.html")))
        assertEquals(LastFmChartPage.Failed("no chart rows"), LastFmGenreChartParser.parseTagPage("<html><body><div>new layout</div></body></html>"))
        assertEquals(LastFmChartPage.Failed("no chart rows"), LastFmGenreChartParser.parseTagPage(""))
    }

    @Test
    fun parsesDeezerGenreChartFallback() {
        val body = """{"data":[
            {"position":2,"title":"Song B (Remastered)","title_short":"Song B","duration":200,"artist":{"name":"Band"}},
            {"position":1,"title":"Song A","title_short":"","duration":0,"artist":{"name":"Singer"}},
            {"position":3,"title":"","artist":{"name":"Nobody"}}
        ],"total":3}"""

        val page = DeezerGenreChart.parse(body) as LastFmChartPage.Found

        assertEquals(listOf("Song A", "Song B"), page.entries.map { it.title })
        assertEquals(listOf(0L, 200_000L), page.entries.map { it.durationMs })
        assertTrue(DeezerGenreChart.parse("""{"error":{"type":"DataException","code":800}}""") is LastFmChartPage.Failed)
        assertTrue(DeezerGenreChart.parse("<html>") is LastFmChartPage.Failed)
        assertEquals(152, DeezerGenreChart.genreId("rock"))
        assertNull(DeezerGenreChart.genreId("lo-fi"))
    }

    @Test
    fun tagPageRequestCarriesBrowserHeadersAndPage() {
        val first = lastFmTagPageRequest("hip-hop", 1)
        val second = lastFmTagPageRequest("lo-fi", 2)

        assertEquals("https://www.last.fm/tag/hip-hop/tracks", first.url.toString())
        assertEquals("https://www.last.fm/tag/lo-fi/tracks?page=2", second.url.toString())
        assertEquals("text/html", first.header("Accept"))
        assertNotNull(first.header("Accept-Language"))
        assertTrue(first.header("User-Agent").orEmpty().startsWith("Mozilla/5.0"))
    }

    @Test
    fun mapsZonesAndLocalizedCategoryTitlesToTags() {
        assertEquals(listOf("rock", "alternative"), LastFmGenreTags.forZone("rock-alt"))
        assertTrue(LastFmGenreTags.forZone("nuove-uscite").isEmpty())
        assertEquals(listOf("rnb", "soul"), LastFmGenreTags.forCategoryTitle("R&B e soul"))
        assertEquals(listOf("electronic", "dance"), LastFmGenreTags.forCategoryTitle("Dance ed elettronica"))
        assertEquals(listOf("k-pop"), LastFmGenreTags.forCategoryTitle("K-Pop"))
        assertEquals(listOf("hip-hop"), LastFmGenreTags.forCategoryTitle("Хип-хоп"))
        assertEquals(listOf("classical"), LastFmGenreTags.forCategoryTitle("Классическая музыка"))
        assertEquals(listOf("rock"), LastFmGenreTags.forCategoryTitle("Classic Rock"))
        assertEquals(listOf("rock"), LastFmGenreTags.forCategoryTitle("Rock classique"))
        assertEquals(listOf("rock"), LastFmGenreTags.forCategoryTitle("Rock clásico"))
        assertEquals(listOf("rock"), LastFmGenreTags.forCategoryTitle("Классический рок"))
        assertEquals(listOf("classical"), LastFmGenreTags.forCategoryTitle("Classical"))
        assertEquals(listOf("classical"), LastFmGenreTags.forCategoryTitle("Musica classica"))
        assertEquals(listOf("classical"), LastFmGenreTags.forCategoryTitle("Musique classique"))
        assertEquals(listOf("classical"), LastFmGenreTags.forCategoryTitle("Klassik"))
        assertEquals(listOf("reggaeton"), LastFmGenreTags.forCategoryTitle("Reggaeton"))
        assertTrue(LastFmGenreTags.forCategoryTitle("Allenamento").isEmpty())
        assertTrue(LastFmGenreTags.forCategoryTitle("Trap").isEmpty())
    }

    @Test
    fun interleavesTagChartsWithoutDuplicates() {
        val rock = listOf(entry(1, "A", "X"), entry(2, "B", "Y"))
        val alternative = listOf(entry(1, "a", "x"), entry(2, "C", "Z"))

        val merged = interleaveLastFmCharts(listOf(rock, alternative), limit = 10)

        assertEquals(listOf("A", "B", "C"), merged.map { it.title })
        assertEquals(2, interleaveLastFmCharts(listOf(rock, alternative), limit = 2).size)
    }

    @Test
    fun acceptsOnlyConfidentPlayableMatches() {
        val reference = entry(1, "Thinkin Bout You", "Frank Ocean", durationMs = 200_000L)

        assertNotNull(acceptLastFmMatch(reference, track("Thinkin Bout You", "Frank Ocean", id = "vid1", durationMs = 201_000L)))
        assertNull(acceptLastFmMatch(reference, track("Thinkin Bout You", "Some Cover Band", id = "vid2", durationMs = 200_000L)))
        assertNull(acceptLastFmMatch(reference, track("Thinkin Bout You", "Frank Ocean", id = "vid3", durationMs = 320_000L)))
        assertNull(acceptLastFmMatch(reference, track("Thinkin Bout You (Live)", "Frank Ocean", id = "vid4", durationMs = 200_000L)))
        assertNull(acceptLastFmMatch(reference, track("Thinkin Bout You", "Frank Ocean", id = "", durationMs = 200_000L)))
        assertNull(acceptLastFmMatch(reference, null))
    }

    @Test
    fun everySelectableLanguageShipsGenreChartCopy() {
        val selectable = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()
        assertTrue((selectable - genreChartLocalizationCodes()).toString(), genreChartLocalizationCodes().containsAll(selectable))
        selectable.forEach { code ->
            val copy = genreChartCopy(code)
            assertTrue(code, listOf(copy.title, copy.subtitle, copy.credit, copy.loading, copy.showAll, copy.showLess).all(String::isNotBlank))
            assertTrue(code, copy.credit.contains("Last.fm"))
            assertTrue(code, copy.shelfTitle.isNotBlank() && copy.shelfSubtitle.isNotBlank())
            val names = genreChartGenreNames(code)
            assertTrue(code, listOf(names.kpop, names.metal, names.indie, names.jazz).all(String::isNotBlank))
        }
        assertTrue(genreChartGenreNameCodes().containsAll(selectable))
    }

    @Test
    fun shelfOnlyGenresMapToSingleLastFmTags() {
        assertEquals(listOf("k-pop"), LastFmGenreTags.forZone("chart-kpop"))
        assertEquals(listOf("metal"), LastFmGenreTags.forZone("chart-metal"))
        assertEquals(listOf("indie"), LastFmGenreTags.forZone("chart-indie"))
        assertEquals(listOf("jazz"), LastFmGenreTags.forZone("chart-jazz"))
    }

    private fun entry(rank: Int, title: String, artist: String, durationMs: Long = 0L) =
        LastFmChartEntry(rank = rank, title = title, artist = artist, durationMs = durationMs)

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("lastfm/$name")) { name }.readText()
}
