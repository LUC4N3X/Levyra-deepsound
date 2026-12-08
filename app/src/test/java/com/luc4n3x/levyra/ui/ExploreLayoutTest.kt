package com.luc4n3x.levyra.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.luc4n3x.levyra.data.news.MusicNewsStory
import com.luc4n3x.levyra.domain.ExploreCatalog
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.domain.ExploreZone
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.exploreEditorialCopy
import com.luc4n3x.levyra.ui.i18n.exploreEditorialLocalizationCodes
import com.luc4n3x.levyra.ui.i18n.searchBrowseCopy
import com.luc4n3x.levyra.ui.i18n.searchBrowseLocalizationCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreLayoutTest {
    @Test
    fun monoCityInkReadsOnEveryHue() {
        assertEquals(Color(0xFF0B0F12), monoCityInk(Color(0xFFFF8A00)))
        assertEquals(Color.White, monoCityInk(Color(0xFF2B1A66)))
        MonoTop100Hues.forEach { hue ->
            val ink = monoCityInk(hue).luminance() + 0.05f
            val background = lerp(hue, Color.White, 0.1f).luminance() + 0.05f
            assertTrue(maxOf(ink, background) / minOf(ink, background) >= 3f)
        }
    }

    @Test
    fun emotionalJourneyReplacesDuplicatedMoodsAndStaysAvailableWithoutCatalog() {
        listOf(emptyList(), zones(4)).forEach { catalog ->
            listOf(false, true).forEach { skinOwnsMoods ->
                val rows = buildExploreRows(catalog, false, false, moodsInSearch = skinOwnsMoods, journeyInPlaceOfMoods = true)

                assertEquals(1, rows.count { it == ExploreRow.MoodJourney })
                assertTrue(rows.none { it is ExploreRow.MoodRail })
                assertTrue(ExploreAnchor.Moods in exploreAvailableAnchors(rows))
                assertTrue(rows.none { it == ExploreRow.MixTools })
            }
        }
    }

    @Test
    fun editorialExploreCarriesTheJourneyOnlyWhenRequested() {
        val withJourney = buildExploreRows(zones(4), false, true, editorial = true, editorialJourney = true)
        val withoutJourney = buildExploreRows(zones(4), false, true, editorial = true)

        assertEquals(1, withJourney.count { it == ExploreRow.MoodJourney })
        assertTrue(withoutJourney.none { it == ExploreRow.MoodJourney })
    }

    @Test
    fun editorialRowsPlaceCityChartsAfterTop100() {
        val rows = buildExploreRows(zones(4), false, true, editorial = true, hasNews = true, editorialJourney = true, hasCityCharts = true)

        assertEquals(rows.indexOf(ExploreRow.DailyTop100) + 1, rows.indexOf(ExploreRow.CityCharts))
    }

    @Test
    fun newsLastEditorialGroupsMusicBeforeNews() {
        val rows = buildExploreRows(
            zones(4), false, true,
            editorial = true, hasNews = true, editorialJourney = true, hasCityCharts = true, newsLast = true
        )

        val firstNews = rows.indexOf(ExploreRow.NewsHero)
        assertEquals(rows.indexOf(ExploreRow.NewsList), firstNews + 1)
        assertEquals(rows.size - 2, firstNews)
        assertTrue(rows.indexOf(ExploreRow.MoodJourney) in 0 until firstNews)
        assertTrue(rows.indexOf(ExploreRow.CityCharts) in 0 until firstNews)
    }

    @Test
    fun editorialRowsWithoutCityChartsLeaveNoEmptyRow() {
        val rows = buildExploreRows(zones(4), false, true, editorial = true, hasNews = true)

        assertTrue(ExploreRow.CityCharts !in rows)
    }

    @Test
    fun spotifyDiscoveryReplacesMoodGridWithSamplesAndRemovesItsShortcut() {
        val rows = buildExploreRows(zones(4), false, true, spotifyStyle = true)

        assertTrue(rows.contains(ExploreRow.Samples))
        assertTrue(rows.none { it is ExploreRow.MoodRail })
        assertFalse(ExploreAnchor.Moods in exploreAvailableAnchors(rows))
        assertTrue(ExploreAnchor.Fresh in exploreAvailableAnchors(rows))
    }

    @Test
    fun appleSearchOwnsMoodsWithoutSpotifySamples() {
        val rows = buildExploreRows(zones(4), false, true, moodsInSearch = true)

        assertFalse(rows.contains(ExploreRow.Samples))
        assertTrue(rows.none { it is ExploreRow.MoodRail })
        assertFalse(ExploreAnchor.Moods in exploreAvailableAnchors(rows))
        assertTrue(rows.contains(ExploreRow.FreshSpotlight))
        assertTrue(rows.none { it == ExploreRow.MixTools })
    }

    @Test
    fun levyraMixIsNoLongerPartOfExplore() {
        val rows = buildExploreRows(zones(4), false, true)

        assertTrue(rows.contains(ExploreRow.FreshSpotlight))
        assertTrue(rows.none { it == ExploreRow.MixTools })
    }

    @Test
    fun forYouFollowsFreshCurrentsBeforeMoodJourneyInEveryFeedState() {
        listOf(false, true).forEach { loading ->
            listOf(false, true).forEach { hasTracks ->
                val rows = buildExploreRows(zones(4), loading, hasTracks,
                    hasFreshScopes = true, hasFreshMoment = true, journeyInPlaceOfMoods = true)
                val lastFresh = if (hasTracks) ExploreRow.FreshMoment else if (loading) ExploreRow.FreshLoading else ExploreRow.FreshEmpty

                assertEquals(rows.indexOf(lastFresh) + 1, rows.indexOf(ExploreRow.MoodJourney))
                assertTrue(rows.none { it == ExploreRow.MixTools })
            }
        }
    }

    @Test
    fun emptyDiscoveryStillShowsTheEmptyState() {
        val rows = buildExploreRows(emptyList(), false, false)

        assertTrue(rows.contains(ExploreRow.FreshEmpty))
        assertTrue(rows.none { it == ExploreRow.MixTools })
    }

    @Test
    fun shortcutAnchorsResolveToTheirHeaders() {
        val rows = buildExploreRows(
            zones = zones(3),
            isFreshLoading = false,
            hasFreshTracks = true
        )

        val anchored = ExploreShortcut.entries.filter { it.anchor != null }
        assertEquals(anchored.mapNotNull { it.anchor }.toSet(), exploreAvailableAnchors(rows))
        anchored.forEach { shortcut ->
            val anchor = requireNotNull(shortcut.anchor)
            val index = exploreAnchorIndex(rows, anchor)
            assertTrue("Missing header for ${shortcut.name}", index >= 0)
            assertEquals(ExploreRow.Header(anchor), rows[index])
        }
    }

    @Test
    fun samplesLiveOnlyBehindTheirShortcut() {
        val rows = buildExploreRows(zones = zones(4), isFreshLoading = false, hasFreshTracks = true)

        assertNull(ExploreShortcut.Samples.anchor)
        assertTrue(rows.none { row -> row.key.contains("samples") })
    }

    @Test
    fun newReleasesShortcutTargetsAnExistingCatalogZone() {
        assertEquals(ExploreCatalog.NEW_RELEASES_ZONE_ID, ExploreShortcut.NewReleases.zoneId)
        assertNull(ExploreShortcut.Samples.zoneId)
        assertNull(ExploreShortcut.Moods.zoneId)
    }

    @Test
    fun cachedTracksStayVisibleWhileTheNextZoneLoads() {
        val rows = buildExploreRows(
            zones = zones(2),
            isFreshLoading = true,
            hasFreshTracks = true
        )

        assertTrue(rows.contains(ExploreRow.FreshSpotlight))
        assertFalse(rows.contains(ExploreRow.FreshLoading))
    }

    @Test
    fun emptyZoneFallsBackToTheEmptyStateInsteadOfTheSpinner() {
        val loading = buildExploreRows(zones(2), isFreshLoading = true, hasFreshTracks = false)
        val settled = buildExploreRows(zones(2), isFreshLoading = false, hasFreshTracks = false)

        assertTrue(loading.contains(ExploreRow.FreshLoading))
        assertFalse(loading.contains(ExploreRow.FreshEmpty))
        assertTrue(settled.contains(ExploreRow.FreshEmpty))
        assertFalse(settled.contains(ExploreRow.FreshLoading))
    }

    @Test
    fun availableAnchorsMatchOnlyRenderedSections() {
        val rows = buildExploreRows(
            zones = emptyList(),
            isFreshLoading = false,
            hasFreshTracks = true
        )

        assertEquals(setOf(ExploreAnchor.Fresh), exploreAvailableAnchors(rows))
    }

    @Test
    fun moodRailKeepsTheCompleteCatalogInSourceOrder() {
        val rows = buildExploreRows(zones(5), isFreshLoading = false, hasFreshTracks = true)
        val rail = rows.filterIsInstance<ExploreRow.MoodRail>().single()

        assertEquals(listOf("zone-0", "zone-1", "zone-2", "zone-3", "zone-4"), rail.zones.map { it.id })
        assertEquals("explore-mood-rail", rail.key)
    }

    @Test
    fun duplicatedZonesNeverProduceDuplicatedLazyKeys() {
        val duplicated = zones(3) + zones(3)

        val rows = buildExploreRows(duplicated, isFreshLoading = false, hasFreshTracks = true)
        val keys = rows.map { it.key }

        assertEquals(keys.size, keys.toSet().size)
        assertEquals(3, rows.filterIsInstance<ExploreRow.MoodRail>().single().zones.size)
    }

    @Test
    fun missingMoodCatalogStillRendersTheRestOfTheScreen() {
        val rows = buildExploreRows(emptyList(), isFreshLoading = false, hasFreshTracks = true)

        assertEquals(-1, exploreAnchorIndex(rows, ExploreAnchor.Moods))
        assertTrue(rows.contains(ExploreRow.Shortcuts))
        assertNotNull(rows.firstOrNull { it is ExploreRow.Header && it.anchor == ExploreAnchor.Fresh })
    }

    @Test
    fun samplesKeepSourceOrderAndDropArtworklessEntries() {
        val videos = listOf(
            track("a"),
            track("b", thumbnailUrl = "", largeThumbnailUrl = ""),
            track("c", thumbnailUrl = ""),
            track("a")
        )

        assertEquals(listOf("a", "c"), exploreSampleTracks(videos).map { it.id })
    }

    @Test
    fun samplesRejectOrdinaryMusicVideos() {
        val ordinary = track("ordinary").copy(
            source = "YouTube Music",
            videoUrl = "https://www.youtube.com/watch?v=abcdefghijk",
            videoType = ""
        )

        assertTrue(exploreSampleTracks(listOf(ordinary)).isEmpty())
    }

    @Test
    fun samplesDefaultToPreviewBoundAndKeepTheImmersiveFeedBounded() {
        val videos = List(ExploreImmersiveSampleLimit + 4) { index -> track("id-$index") }

        assertEquals(ExploreSampleLimit, exploreSampleTracks(videos).size)
        assertEquals(
            ExploreImmersiveSampleLimit,
            exploreSampleTracks(videos, limit = ExploreImmersiveSampleLimit).size
        )
        assertEquals(3, exploreSampleTracks(videos, limit = 3).size)
        assertTrue(exploreSampleTracks(videos, limit = 0).isEmpty())
        assertTrue(exploreSampleTracks(videos, limit = -1).isEmpty())
    }

    @Test
    fun providerSectionsUseStructuralOrderAndStableParamsIdentity() {
        val categories = listOf(
            ExploreCategory("Focus", "mood-focus", "Moods & moments", 0),
            ExploreCategory("Focus duplicate", "mood-focus", "Moods & moments", 0),
            ExploreCategory("Pop", "genre-pop", "Genres", 1),
            ExploreCategory("", "malformed", "Genres", 1),
            ExploreCategory("Rock", "", "Genres", 1)
        )

        val sections = buildExploreCategorySections(categories)

        assertEquals(2, sections.size)
        assertEquals(ExploreCategoryPresentation.Atmospheric, sections[0].presentation)
        assertEquals(ExploreCategoryPresentation.Structured, sections[1].presentation)
        assertEquals(listOf("mood-focus", "genre-pop"), sections.flatMap { it.categories }.map { it.params })
    }

    @Test
    fun ungroupedProviderCategoriesRemainUsableWithoutTitleGuessing() {
        val sections = buildExploreCategorySections(
            listOf(ExploreCategory("未知", "opaque-params", section = "", sectionIndex = -1))
        )

        assertEquals(ExploreCategoryPresentation.Mixed, sections.single().presentation)
        assertEquals("opaque-params", sections.single().categories.single().params)
    }

    @Test
    fun fallbackGenresExcludeNonGenreEditorialShortcuts() {
        val template = zones(1).single()
        val fallbackIds = exploreFallbackGenres(
            listOf(
                template.copy(id = ExploreCatalog.NEW_RELEASES_ZONE_ID),
                template.copy(id = ExploreCatalog.LOCAL_WAVE_ZONE_ID),
                template.copy(id = "rap-drill")
            )
        ).map { it.id }

        assertFalse(ExploreCatalog.NEW_RELEASES_ZONE_ID in fallbackIds)
        assertFalse(ExploreCatalog.LOCAL_WAVE_ZONE_ID in fallbackIds)
        assertTrue("rap-drill" in fallbackIds)
    }

    @Test
    fun scopeRailAppearsOnlyWhenBothFeedsExist() {
        val local = List(3) { index -> track("local-$index") }
        val world = List(3) { index -> track("world-$index") }

        assertEquals(listOf(ExploreFreshScope.Local), exploreFreshScopes(local, emptyList()))
        assertEquals(listOf(ExploreFreshScope.World), exploreFreshScopes(emptyList(), world))
        assertEquals(
            listOf(ExploreFreshScope.Local, ExploreFreshScope.World),
            exploreFreshScopes(local, world)
        )
        assertTrue(exploreFreshScopes(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun worldScopeFallsBackToTheLocalFeedWhenNothingInternationalLoaded() {
        val local = List(6) { index -> track("local-$index") }

        val feed = exploreFreshFeed(ExploreFreshScope.World, local, emptyList())

        assertEquals(ExploreFreshScope.Local, feed.scope)
        assertEquals(listOf("local-0", "local-1", "local-2", "local-3", "local-4"), feed.spotlight.map { it.id })
        assertEquals(listOf("local-5"), feed.moment.map { it.id })
    }

    @Test
    fun spotlightAndMomentNeverRepeatTheSameTrack() {
        val source = List(30) { index -> track("id-$index") } + track("id-0")

        val feed = exploreFreshFeed(ExploreFreshScope.Local, source, emptyList())
        val ids = feed.spotlight.map { it.id } + feed.moment.map { it.id }

        assertEquals(ExploreSpotlightLimit, feed.spotlight.size)
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(ExploreMomentRowsPerPage * ExploreMomentPageLimit, feed.moment.size)
    }

    @Test
    fun momentPagesStayBoundedAndKeepFeedOrder() {
        val tracks = List(10) { index -> track("id-$index") }

        val pages = exploreMomentPages(tracks)

        assertEquals(3, pages.size)
        assertEquals(listOf("id-0", "id-1", "id-2", "id-3"), pages.first().map { it.id })
        assertEquals(listOf("id-8", "id-9"), pages.last().map { it.id })
        assertTrue(exploreMomentPages(List(40) { index -> track("x-$index") }).size <= ExploreMomentPageLimit)
    }

    @Test
    fun freshRowsFollowTheEditorialOrderAndDropEmptySections() {
        val rows = buildExploreRows(
            zones = zones(2),
            isFreshLoading = false,
            hasFreshTracks = true,
            hasFreshScopes = true,
            hasFreshMoment = true
        )

        val headerIndex = exploreAnchorIndex(rows, ExploreAnchor.Fresh)
        assertEquals(ExploreRow.FreshScopes, rows[headerIndex + 1])
        assertEquals(ExploreRow.FreshSpotlight, rows[headerIndex + 2])
        assertEquals(ExploreRow.FreshMoment, rows[headerIndex + 3])

        val minimal = buildExploreRows(zones(2), false, true, false)
        assertFalse(minimal.contains(ExploreRow.FreshScopes))
        assertFalse(minimal.contains(ExploreRow.FreshMoment))
        assertTrue(minimal.contains(ExploreRow.FreshSpotlight))
    }

    @Test
    fun aTrackFromANewAlbumStaysTheTrack() {
        val card = exploreReleaseCard(
            track("x").copy(
                title = "Le foglie di te",
                artist = "Jovanotti, Samurai Jay",
                album = "AMATORE",
                albumArtist = "Samurai Jay & Vito Salamandra",
                albumType = "",
                trackTotal = 12
            )
        )

        assertEquals("Le foglie di te", card.title)
        assertEquals("Jovanotti, Samurai Jay", card.subtitle)
        assertEquals(ExploreReleaseKind.Release, card.kind)
        assertFalse(card.opensAlbum)
    }

    @Test
    fun aOneTrackReleaseReadsAsASingle() {
        val card = exploreReleaseCard(
            track("x").copy(title = "La Falda", artist = "Judeline", album = "La Falda", trackTotal = 1)
        )

        assertEquals(ExploreReleaseKind.Single, card.kind)
        assertEquals("La Falda", card.title)
        assertFalse(card.opensAlbum)
    }

    @Test
    fun onlyADeclaredAlbumTypeTurnsTheCardIntoAnAlbum() {
        val base = track("x").copy(
            title = "Le foglie di te",
            artist = "Jovanotti, Samurai Jay",
            album = "AMATORE",
            albumArtist = "Samurai Jay & Vito Salamandra",
            trackTotal = 12
        )

        listOf("album", "compilation", "EP").forEach { declared ->
            val card = exploreReleaseCard(base.copy(albumType = declared))
            assertEquals(ExploreReleaseKind.Album, card.kind)
            assertEquals("AMATORE", card.title)
            assertEquals("Samurai Jay & Vito Salamandra", card.subtitle)
            assertTrue("$declared should open the album", card.opensAlbum)
        }
        assertFalse(exploreReleaseCard(base.copy(albumType = "")).opensAlbum)
        assertFalse(exploreReleaseCard(base.copy(albumType = "single")).opensAlbum)
    }

    @Test
    fun aSingleNamesTheTrackEvenWhenTheReleaseIsNamedDifferently() {
        val card = exploreReleaseCard(
            track("x").copy(
                title = "Le foglie di te",
                artist = "Jovanotti, Samurai Jay",
                album = "AMATORE",
                albumType = "single"
            )
        )

        assertEquals("Le foglie di te", card.title)
        assertEquals("Jovanotti, Samurai Jay", card.subtitle)
        assertFalse(card.opensAlbum)
    }

    @Test
    fun spotlightArtworkPrefersTheCoverOverAVideoStill() {
        val videoHero = track("hero").copy(
            thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music/cover/600x600bb.jpg",
            largeThumbnailUrl = "https://i.ytimg.com/vi/abcdefghijk/maxresdefault.jpg"
        )

        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music/cover/600x600bb.jpg",
            exploreCoverArtworkTrack(videoHero).largeThumbnailUrl
        )
    }

    @Test
    fun spotlightArtworkIsLeftAloneWhenNoCoverIsAvailable() {
        val coverHero = track("cover").copy(
            thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music/a/300x300bb.jpg",
            largeThumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music/a/1400x1400bb.jpg"
        )
        val videoOnly = track("video").copy(
            thumbnailUrl = "https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg",
            largeThumbnailUrl = "https://i.ytimg.com/vi/abcdefghijk/maxresdefault.jpg"
        )

        assertEquals(coverHero, exploreCoverArtworkTrack(coverHero))
        assertEquals(videoOnly, exploreCoverArtworkTrack(videoOnly))
    }

    @Test
    fun oneAlbumNeverFillsTheSpotlightWithItsOwnTracks() {
        val album = List(4) { index ->
            track("album-$index").copy(title = "Track $index", artist = "Jova", album = "Il Disco")
        }
        val single = track("single").copy(title = "Solo", artist = "Other", album = "Solo")

        val feed = exploreFreshFeed(ExploreFreshScope.Local, album + single, emptyList())

        assertEquals(listOf("album-0", "single"), feed.spotlight.map { it.id })
        assertEquals(listOf("album-1", "album-2", "album-3"), feed.moment.map { it.id })
    }

    @Test
    fun tracksWithoutAnAlbumStayIndividualReleases() {
        val loose = List(3) { index -> track("loose-$index").copy(album = "  ") }

        val feed = exploreFreshFeed(ExploreFreshScope.Local, loose, emptyList())

        assertEquals(listOf("loose-0", "loose-1", "loose-2"), feed.spotlight.map { it.id })
        assertTrue(feed.moment.isEmpty())
    }

    @Test
    fun aTrackCardNamesTheTrackAndNeverOpensAnAlbum() {
        val single = exploreReleaseCard(
            track("s").copy(title = "Vertigini", artist = "Fabri Fibra", album = "Vertigini", albumType = "single")
        )
        val unknown = exploreReleaseCard(
            track("u").copy(
                title = "Le foglie di te",
                artist = "Jovanotti",
                album = "AMATORE",
                albumType = "",
                trackTotal = 0
            )
        )

        assertEquals("Vertigini", single.title)
        assertEquals("Fabri Fibra", single.subtitle)
        assertFalse(single.opensAlbum)

        assertEquals("Le foglie di te", unknown.title)
        assertEquals("Jovanotti", unknown.subtitle)
        assertFalse(unknown.opensAlbum)
    }

    @Test
    fun anAlbumWithoutANameFallsBackToTheTrack() {
        val card = exploreReleaseCard(
            track("x").copy(title = "Senza disco", artist = "Tizio", album = "   ", albumType = "album")
        )

        assertEquals("Senza disco", card.title)
        assertFalse(card.opensAlbum)
    }

    @Test
    fun levyraSearchBrowseCoversOnlySkinsWithoutTheirOwnBrowse() {
        assertTrue(levyraSearchOwnsBrowse(spotify = false, apple = false, ownExplore = false))
        assertFalse(levyraSearchOwnsBrowse(spotify = true, apple = false, ownExplore = false))
        assertFalse(levyraSearchOwnsBrowse(spotify = false, apple = true, ownExplore = false))
        assertFalse(levyraSearchOwnsBrowse(spotify = false, apple = false, ownExplore = true))
    }

    @Test
    fun editorialExploreIsAMagazineOfNewsReleasesAndCharts() {
        val rows = buildExploreRows(zones(4), false, true, editorial = true, hasNews = true)

        assertEquals(
            listOf(
                ExploreRow.NewsHero,
                ExploreRow.Header(ExploreAnchor.Fresh),
                ExploreRow.FreshSpotlight,
                ExploreRow.DailyTop100,
                ExploreRow.NewsList
            ),
            rows
        )
    }

    @Test
    fun editorialExploreWithoutNewsStillShowsReleasesAndCharts() {
        val rows = buildExploreRows(emptyList(), false, false, editorial = true, hasNews = false)

        assertEquals(listOf(ExploreRow.Header(ExploreAnchor.Fresh), ExploreRow.FreshEmpty, ExploreRow.DailyTop100), rows)
    }

    @Test
    fun editorialExploreDropsTheDeskWhenTheFrontPageUsesEveryStory() {
        val rows = buildExploreRows(zones(4), false, true, editorial = true, hasNews = true, hasNewsDesk = false)

        assertEquals(ExploreRow.NewsHero, rows.first())
        assertTrue(ExploreRow.NewsList !in rows)
    }

    @Test
    fun editorialExploreHasNoListeningToolsAndKeysStayUnique() {
        val rows = buildExploreRows(zones(4), true, true, hasFreshScopes = true, hasFreshMoment = true, editorial = true, hasNews = true)
        val keys = rows.map { it.key }

        assertTrue(rows.none { it == ExploreRow.MoodJourney || it == ExploreRow.MixTools || it == ExploreRow.FreshMoment || it == ExploreRow.Shortcuts })
        assertEquals(rows.indexOf(ExploreRow.FreshScopes) + 1, rows.indexOf(ExploreRow.FreshSpotlight))
        assertEquals(rows.indexOf(ExploreRow.FreshSpotlight) + 1, rows.indexOf(ExploreRow.DailyTop100))
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(setOf(ExploreAnchor.Fresh), exploreAvailableAnchors(rows))
    }

    @Test
    fun legacyExploreNeverShowsEditorialRows() {
        val rows = buildExploreRows(zones(4), false, true, journeyInPlaceOfMoods = true, hasNews = true)

        assertEquals(ExploreRow.Shortcuts, rows.first())
        assertTrue(rows.none { it == ExploreRow.NewsHero || it == ExploreRow.NewsList || it == ExploreRow.DailyTop100 })
        assertTrue(ExploreRow.MoodJourney in rows && ExploreRow.MixTools !in rows)
    }

    @Test
    fun newsFrontLeadsWithTheFirstIllustratedStory() {
        val stories = listOf(story("a", image = ""), story("b"), story("c"), story("d"))
        val front = exploreNewsFront(stories)

        assertNotNull(front)
        assertEquals("b", front!!.lead.url)
        assertEquals(listOf("a", "c"), front.secondary.map { it.url })
        assertEquals("a", exploreNewsFront(listOf(story("a", image = "")))!!.lead.url)
        assertNull(exploreNewsFront(emptyList()))
    }

    @Test
    fun newsDeskSkipsTheFrontPageUnlessASourceIsPicked() {
        val stories = listOf(story("a", "NME"), story("b", " Pitchfork "), story("c", "NME"), story("d", ""), story("e", "NME"))

        assertEquals(listOf("NME", "Pitchfork"), exploreNewsSources(stories))
        assertEquals(listOf("d", "e"), exploreNewsDesk(stories, null).map { it.url })
        assertEquals(listOf("a", "c", "e"), exploreNewsDesk(stories, "NME").map { it.url })
        assertEquals(ExploreNewsDeskLimit, exploreNewsDesk(List(20) { story("s-$it") }, null).size)
    }

    @Test
    fun newsEditionKeepsEveryStoryTheFrontAndDeskShowed() {
        val stories = listOf(story("a", "NME", image = "")) + List(20) { story("s-$it", if (it % 2 == 0) "NME" else "Pitchfork") }
        val all = exploreNewsEdition(stories, null)!!
        val shown = listOf(all.lead) + all.secondary

        assertEquals(11, ExploreNewsEditionLimit)
        assertEquals("s-0", all.lead.url)
        assertEquals(ExploreNewsEditionLimit, shown.size)
        assertEquals(ExploreNewsEditionLimit, shown.distinctBy { it.url }.size)
        assertEquals(ExploreNewsEditionLimit, exploreNewsEdition(stories.take(11), null)!!.secondary.size + 1)
        assertEquals(9, exploreNewsEdition(stories.take(10), null)!!.secondary.size)

        val nme = exploreNewsEdition(stories, "NME")!!
        assertTrue((listOf(nme.lead) + nme.secondary).all { it.source.trim() == "NME" })
        assertEquals(ExploreNewsEditionLimit - 1, nme.secondary.size)
        assertNull(exploreNewsEdition(stories, "Missing"))
        assertNull(exploreNewsEdition(emptyList(), null))
    }

    @Test
    fun releaseShelfKeepsOneCardPerRelease() {
        val single = track("s").copy(album = "")
        val albumA = track("a1").copy(album = "Record", artist = "Mina")
        val albumB = track("a2").copy(album = "record", artist = "MINA")
        val feed = ExploreFreshFeed(ExploreFreshScope.Local, listOf(albumA, single), listOf(albumB, track("x")))

        assertEquals(listOf("a1", "s", "x"), exploreReleaseShelf(feed).map { it.id })
        assertEquals(listOf("a1"), exploreReleaseShelf(feed, limit = 1).map { it.id })
    }

    @Test
    fun radioSeedsTakeOneTrackPerArtistAcrossMostPlayedAndRecent() {
        val mostPlayed = listOf(
            track("a").copy(artist = "Mina"),
            track("b").copy(artist = " mina "),
            track("c").copy(artist = "")
        )
        val recent = listOf(track("d").copy(artist = "Lucio Dalla"), track("e").copy(artist = "MINA"))

        assertEquals(listOf("a", "d"), exploreRadioSeeds(mostPlayed, recent).map { it.id })
        assertEquals(ExploreRadioSeedLimit, exploreRadioSeeds(List(10) { track("s-$it") }, emptyList()).size)
        assertTrue(exploreRadioSeeds(mostPlayed, recent, limit = 0).isEmpty())
    }

    @Test
    fun newsAgeRoundsDownAndClampsFutureDates() {
        val now = 1_793_786_400_000L

        assertEquals(ExploreNewsAgeUnit.Minutes to 0, exploreNewsAge(now, now))
        assertEquals(ExploreNewsAgeUnit.Minutes to 0, exploreNewsAge(now, now + 3_600_000L))
        assertEquals(ExploreNewsAgeUnit.Minutes to 59, exploreNewsAge(now, now - 59 * 60_000L - 59_000L))
        assertEquals(ExploreNewsAgeUnit.Hours to 1, exploreNewsAge(now, now - 60 * 60_000L))
        assertEquals(ExploreNewsAgeUnit.Hours to 23, exploreNewsAge(now, now - 24 * 3_600_000L + 1L))
        assertEquals(ExploreNewsAgeUnit.Days to 3, exploreNewsAge(now, now - 3 * 86_400_000L))
        assertNull(exploreNewsAge(now, 0L))
    }

    @Test
    fun everySelectableLanguageShipsSearchBrowseAndEditorialCopy() {
        val selectable = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()

        assertEquals(selectable, searchBrowseLocalizationCodes())
        assertEquals(selectable, exploreEditorialLocalizationCodes())
        selectable.forEach { code ->
            val browse = searchBrowseCopy(code)
            val editorial = exploreEditorialCopy(code)
            assertTrue(code, listOf(browse.browseTitle, browse.newReleasesDetail, browse.moodsAndGenres).all(String::isNotBlank))
            assertTrue(code, listOf(editorial.newsTitle, editorial.newsMore, editorial.releasesTitle, editorial.justNow, editorial.readStory).all(String::isNotBlank))
            assertTrue(code, listOf(editorial.minutesAgo, editorial.hoursAgo, editorial.daysAgo).all { "{count}" in it })
        }
    }

    private fun story(url: String, source: String = "Source", image: String = "https://levyra.test/$url.jpg"): MusicNewsStory =
        MusicNewsStory(url = url, title = "Story $url", source = source, imageUrl = image, publishedAtMs = 0L)

    private fun zones(count: Int): List<ExploreZone> = List(count) { index ->
        ExploreZone(
            id = "zone-$index",
            label = "Zone $index",
            emoji = "🎧",
            query = "query $index",
            accentStart = 0xFF00E5FF.toInt(),
            accentEnd = 0xFF2979FF.toInt()
        )
    }

    private fun track(
        id: String,
        thumbnailUrl: String = "https://levyra.test/$id.jpg",
        largeThumbnailUrl: String = "https://levyra.test/$id-large.jpg"
    ): Track = Track(
        id = id,
        title = "Title $id",
        artist = "Artist $id",
        album = "Album $id",
        durationMs = 190_000L,
        streamUrl = "",
        videoUrl = "https://www.youtube.com/shorts/$id",
        thumbnailUrl = thumbnailUrl,
        largeThumbnailUrl = largeThumbnailUrl,
        source = "YouTube Shorts",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 70,
        cacheScore = 70,
        accentStart = 0xFF00E5FF.toInt(),
        accentEnd = 0xFF2979FF.toInt(),
        videoType = "SHORTS"
    )
}
