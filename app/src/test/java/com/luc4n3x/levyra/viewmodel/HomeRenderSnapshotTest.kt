package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.contentTrackKeys
import com.luc4n3x.levyra.data.LevyraStartupCatalog
import com.luc4n3x.levyra.domain.ArtistExclusions
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.ExcludedArtist
import com.luc4n3x.levyra.domain.FollowedArtist
import com.luc4n3x.levyra.domain.HomeSection
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.HOME_PERSONAL_ORBIT_MAX_TRACKS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRenderSnapshotTest {
    @Test
    fun keepsBaseChartsAndDerivedChunksFromTheSameState() {
        val charts = listOf(track("aaaaaaaaaaa"), track("bbbbbbbbbbb"), track("ccccccccccc"), track("ddddddddddd"), track("eeeeeeeeeee"))
        val state = LevyraUiState(charts = charts)

        val snapshot = buildHomeRenderSnapshot(state)

        assertSame(state, snapshot.state)
        assertEquals(snapshot.state.charts, snapshot.derived.chartChunks.flatten())
    }

    @Test
    fun rootDefersStructuralChangesWhileAwayFromTop() {
        assertEquals(true, shouldFreezeHomeStructure(scrollInProgress = false, atTop = false))
        assertEquals(true, shouldFreezeHomeStructure(scrollInProgress = true, atTop = true))
        assertEquals(false, shouldFreezeHomeStructure(scrollInProgress = false, atTop = true))
    }

    @Test
    fun freezesStructuralHomeContentWhileScrolling() {
        val initialTrack = track("aaaaaaaaaaa")
        val refreshedTrack = track("bbbbbbbbbbb")
        val initialState = LevyraUiState(
            tracks = listOf(initialTrack),
            homeSections = listOf(HomeSection("Initial", listOf(initialTrack)))
        )
        val previous = buildHomeRenderSnapshot(initialState)
        val refreshedState = initialState.copy(
            tracks = listOf(refreshedTrack),
            homeSections = listOf(HomeSection("Refreshed", listOf(refreshedTrack))),
            isPlaying = true
        )

        val frozen = buildStableHomeRenderSnapshot(refreshedState, previous, freezeContent = true)

        assertSame(previous.state.tracks, frozen.state.tracks)
        assertSame(previous.state.homeSections, frozen.state.homeSections)
        assertEquals(true, frozen.state.isPlaying)
        assertSame(previous.derived, frozen.derived)
    }

    @Test
    fun publishesPersonalOrbitRemovalImmediatelyWhileHomeStructureIsFrozen() {
        val keptTrack = track("aaaaaaaaaaa")
        val removedTrack = track("bbbbbbbbbbb")
        val initialState = LevyraUiState(
            tracks = listOf(keptTrack, removedTrack),
            personalOrbitTracks = listOf(keptTrack, removedTrack),
            homeSections = listOf(HomeSection("Initial", listOf(keptTrack, removedTrack)))
        )
        val previous = buildHomeRenderSnapshot(initialState)
        val updatedState = initialState.copy(
            tracks = listOf(removedTrack),
            personalOrbitTracks = listOf(keptTrack),
            homeSections = listOf(HomeSection("Refreshed", listOf(removedTrack)))
        )

        val frozen = buildStableHomeRenderSnapshot(updatedState, previous, freezeContent = true)

        assertEquals(listOf(keptTrack), frozen.state.personalOrbitTracks)
        assertSame(previous.state.tracks, frozen.state.tracks)
        assertSame(previous.state.homeSections, frozen.state.homeSections)
    }

    @Test
    fun quickPickSeedEnrichmentDoesNotRecomposeHomeByItself() {
        val initial = LevyraUiState()
        val enriched = initial.copy(quickPickSeeds = listOf(track("aaaaaaaaaaa")))

        assertEquals(homeProjection(initial), homeProjection(enriched))
    }

    @Test
    fun artistExclusionChangesHomeProjectionImmediately() {
        val initial = LevyraUiState()
        val excluded = ExcludedArtist("", "Blocked Artist", 1L)
        val updated = initial.copy(
            excludedArtists = listOf(excluded),
            artistExclusions = ArtistExclusions.from(listOf(excluded))
        )

        assertNotEquals(homeProjection(initial), homeProjection(updated))
    }

    @Test
    fun artistExclusionRemovesQuickPickWhileHomeStructureIsFrozen() {
        val blocked = track("aaaaaaaaaaa").copy(artist = "Blocked Artist")
        val allowed = track("bbbbbbbbbbb").copy(artist = "Allowed Artist")
        val initialState = LevyraUiState(
            homeSections = listOf(HomeSection("Quick picks", listOf(blocked, allowed))),
            quickPickSeeds = listOf(blocked, allowed)
        )
        val previous = buildHomeRenderSnapshot(initialState)
        val excluded = ExcludedArtist("", "Blocked Artist", 1L)
        val updatedState = initialState.copy(
            excludedArtists = listOf(excluded),
            artistExclusions = ArtistExclusions.from(listOf(excluded))
        )

        val frozen = buildStableHomeRenderSnapshot(updatedState, previous, freezeContent = true)
        val quickPicks = frozen.derived.quickPicks?.tracks.orEmpty()

        assertFalse(quickPicks.any { it.artist == "Blocked Artist" })
        assertEquals("Allowed Artist", quickPicks.firstOrNull()?.artist)
    }

    @Test
    fun excludedArtistNeverLeadsSoundtrackFromChartsFavoritesOrCurrentTrack() {
        val blockedChart = track("aaaaaaaaaaa").copy(artist = "Marracash")
        val blockedFavorite = track("bbbbbbbbbbb").copy(artist = "Marracash feat. Guè")
        val blockedCurrent = track("ccccccccccc").copy(artist = "Marracash")
        val allowed = track("ddddddddddd").copy(artist = "Elodie")
        val excluded = ExcludedArtist("", "Marracash", 1L)
        val state = LevyraUiState(
            charts = listOf(blockedChart, allowed),
            favorites = listOf(blockedFavorite),
            currentTrack = blockedCurrent,
            excludedArtists = listOf(excluded),
            artistExclusions = ArtistExclusions.from(listOf(excluded))
        )

        val snapshot = buildHomeRenderSnapshot(state)
        val candidates = snapshot.derived.spotlightCandidates.map { it.track }

        assertTrue(candidates.isNotEmpty())
        assertFalse(candidates.any { it.artist.startsWith("Marracash") })
        assertFalse(snapshot.derived.resonanceTracks.any { it.artist.startsWith("Marracash") })
        assertEquals("Elodie", candidates.first().artist)
    }

    @Test
    fun resonanceKeepsAllowedTracksRankedBelowEightExcludedOnes() {
        val blocked = (0 until 8).map { index ->
            track("blocked${index}xxx").copy(artist = "Marracash", replayScore = 100)
        }
        val allowed = (0 until 3).map { index ->
            track("allowed${index}xxx").copy(artist = "Elodie", replayScore = 1)
        }
        val excluded = ExcludedArtist("", "Marracash", 1L)
        val state = LevyraUiState(
            charts = blocked + allowed,
            excludedArtists = listOf(excluded),
            artistExclusions = ArtistExclusions.from(listOf(excluded))
        )

        val resonance = buildHomeRenderSnapshot(state).derived.resonanceTracks

        assertEquals(allowed.map { it.id }.toSet(), resonance.map { it.id }.toSet())
    }

    @Test
    fun removingExclusionRestoresArtistToSoundtrackCandidates() {
        val blocked = track("aaaaaaaaaaa").copy(artist = "Marracash")
        val excluded = ExcludedArtist("UCmarracash", "Marracash", 1L)
        val excludedState = LevyraUiState(
            charts = listOf(blocked),
            followedArtists = listOf(FollowedArtist("UCmarracash", "Marracash", "https://example.com/m.jpg", 1L)),
            excludedArtists = listOf(excluded),
            artistExclusions = ArtistExclusions.from(listOf(excluded))
        )

        val hidden = buildHomeRenderSnapshot(excludedState)
        val restored = buildHomeRenderSnapshot(
            excludedState.copy(excludedArtists = emptyList(), artistExclusions = ArtistExclusions.Empty),
            hidden
        )

        assertFalse(hidden.derived.spotlightCandidates.any { it.track.id == blocked.id })
        assertTrue(hidden.state.followedArtists.isEmpty())
        assertTrue(restored.derived.spotlightCandidates.any { it.track.id == blocked.id })
        assertEquals(1, restored.state.followedArtists.size)
    }

    @Test
    fun publishesLatestStructuralHomeContentAfterScrollingSettles() {
        val initialTrack = track("aaaaaaaaaaa")
        val refreshedTrack = track("bbbbbbbbbbb")
        val initialState = LevyraUiState(
            tracks = listOf(initialTrack),
            homeSections = listOf(HomeSection("Initial", listOf(initialTrack)))
        )
        val previous = buildHomeRenderSnapshot(initialState)
        val refreshedState = initialState.copy(
            tracks = listOf(refreshedTrack),
            homeSections = listOf(HomeSection("Refreshed", listOf(refreshedTrack)))
        )

        val published = buildStableHomeRenderSnapshot(refreshedState, previous, freezeContent = false)

        assertSame(refreshedState.tracks, published.state.tracks)
        assertSame(refreshedState.homeSections, published.state.homeSections)
        assertNotSame(previous.derived, published.derived)
        assertEquals(listOf(refreshedTrack), published.derived.otherSections.single().tracks)
    }

    @Test
    fun exposesQuickPicksWithoutDuplicatingThemInGenericSections() {
        val quickTrack = track("aaaaaaaaaaa")
        val state = LevyraUiState(
            homeSections = listOf(HomeSection("Quick picks", listOf(quickTrack)))
        )

        val snapshot = buildHomeRenderSnapshot(state)

        val quickPicks = snapshot.derived.quickPicks?.tracks.orEmpty()
        assertEquals(quickTrack, quickPicks.first())
        assertEquals(20, quickPicks.size)
        assertEquals(quickPicks.size, quickPicks.map { it.id }.distinct().size)
        assertEquals(emptyList<HomeSection>(), snapshot.derived.otherSections)
    }

    @Test
    fun partialEnrichedQuickPickSeedsAreBackfilledToTwenty() {
        val enrichedSeeds = (0 until 9).map { index ->
            track(("seed" + index.toString().padStart(7, '0')).take(11))
                .copy(
                    title = "Enriched $index",
                    artist = "Enriched Artist $index"
                )
        }
        val state = LevyraUiState(
            languageCode = "it",
            quickPickSeeds = enrichedSeeds
        )

        val snapshot = buildHomeRenderSnapshot(state)
        val quickPicks = snapshot.derived.quickPicks?.tracks.orEmpty()

        assertEquals(20, quickPicks.size)
        assertEquals(20, quickPicks.map(LevyraPersonalOrbit::identityKey).distinct().size)
        assertEquals(
            enrichedSeeds.map(LevyraPersonalOrbit::identityKey),
            quickPicks.take(enrichedSeeds.size).map(LevyraPersonalOrbit::identityKey)
        )
    }

    @Test
    fun personalOrbitOverlapCannotLeaveQuickPicksBelowTwenty() {
        val startupSeeds = LevyraStartupCatalog.quickPickSeeds("it")
        val orbitTracks = startupSeeds.take(8)
        val orbitKeys = orbitTracks.map(LevyraPersonalOrbit::identityKey).toSet()
        val state = LevyraUiState(
            languageCode = "it",
            personalOrbitTracks = orbitTracks
        )

        val quickPicks = buildHomeRenderSnapshot(state).derived.quickPicks?.tracks.orEmpty()

        assertEquals(20, quickPicks.size)
        assertEquals(20, quickPicks.map(LevyraPersonalOrbit::identityKey).distinct().size)
        assertEquals(2, quickPicks.count { LevyraPersonalOrbit.identityKey(it) in orbitKeys })
    }

    @Test
    fun personalOrbitUsesTasteRankedAlternativesWithoutRepeatingQuickPicks() {
        val orbit = (0 until 10).map { index ->
            track("orbt" + index.toString().padStart(7, '0'))
                .copy(artist = "Favorite Artist", moodTags = setOf("rock"))
        }
        val available = (0 until 45).map { index ->
            track("cand" + index.toString().padStart(7, '0'))
                .copy(
                    artist = if (index < 30) "Favorite Artist" else "Other Artist",
                    moodTags = if (index < 30) setOf("rock") else setOf("pop")
                )
        }
        val state = LevyraUiState(
            languageCode = "it",
            personalOrbitTracks = orbit,
            favorites = orbit.take(2),
            recentListens = orbit.take(3),
            tracks = available
        )
        val snapshot = buildHomeRenderSnapshot(state)
        val quickPicks = snapshot.derived.quickPicks?.tracks.orEmpty()
        val displayedOrbit = snapshot.derived.personalOrbitDisplayTracks
        val quickTitles = quickPicks.map(LevyraPersonalOrbit::musicTitleKey).toSet()

        assertEquals(20, quickPicks.size)
        assertEquals(HOME_PERSONAL_ORBIT_MAX_TRACKS, displayedOrbit.size)
        assertEquals(HOME_PERSONAL_ORBIT_MAX_TRACKS, displayedOrbit.map(LevyraPersonalOrbit::musicTitleKey).distinct().size)
        assertTrue(displayedOrbit.none { LevyraPersonalOrbit.musicTitleKey(it) in quickTitles })
        assertTrue(displayedOrbit.drop(orbit.size).any { it.artist == "Favorite Artist" })
    }

    @Test
    fun keepsCachedResonanceStableAcrossOtherHomeChanges() {
        val cachedResonance = track("aaaaaaaaaaa")
        val refreshedTrack = track("bbbbbbbbbbb")
        val initialState = LevyraUiState(
            tracks = listOf(cachedResonance),
            homeResonanceTracks = listOf(cachedResonance),
            homeResonanceUpdatedAt = 100L
        )
        val previous = buildHomeRenderSnapshot(initialState)
        val refreshedState = initialState.copy(
            tracks = listOf(refreshedTrack),
            homeSections = listOf(HomeSection("Refreshed", listOf(refreshedTrack)))
        )

        val refreshed = buildStableHomeRenderSnapshot(refreshedState, previous, freezeContent = false)

        assertEquals(listOf(cachedResonance), refreshed.derived.resonanceTracks)
    }

    @Test
    fun defersResonanceReplacementUntilScrollingSettles() {
        val initialTrack = track("aaaaaaaaaaa")
        val refreshedTrack = track("bbbbbbbbbbb")
        val initialState = LevyraUiState(homeResonanceTracks = listOf(initialTrack))
        val previous = buildHomeRenderSnapshot(initialState)
        val refreshedState = initialState.copy(homeResonanceTracks = listOf(refreshedTrack))

        val frozen = buildStableHomeRenderSnapshot(refreshedState, previous, freezeContent = true)
        val published = buildStableHomeRenderSnapshot(refreshedState, previous, freezeContent = false)

        assertEquals(listOf(initialTrack), frozen.derived.resonanceTracks)
        assertEquals(listOf(refreshedTrack), published.derived.resonanceTracks)
    }

    @Test
    fun keepsContentFingerprintStableWhenPlaybackStartsAndStops() {
        val chartTrack = track("aaaaaaaaaaa")
        val idle = LevyraUiState(
            tracks = listOf(chartTrack),
            homeSections = listOf(HomeSection("Quick picks", listOf(chartTrack))),
            charts = listOf(chartTrack)
        )
        val playing = idle.copy(currentTrack = chartTrack, isPlaying = true, isResolving = true)

        val idleSnapshot = buildHomeRenderSnapshot(idle)
        val playingSnapshot = buildHomeRenderSnapshot(playing)

        // The fingerprint gates the deferred home shelves. If playback flipped it, tapping a chart row
        // or closing the player would unmount everything below the fold and reset the home scroll.
        assertEquals(idleSnapshot.derived.contentFingerprint, playingSnapshot.derived.contentFingerprint)
        assertEquals(true, playingSnapshot.derived.contentAvailability.hasCurrentTrack)
        assertEquals(false, idleSnapshot.derived.contentAvailability.hasCurrentTrack)
    }

    @Test
    fun prioritizesCommentedSectionTracksInResonanceShelf() {
        val standardTrack = track("std11111111").copy(replayScore = 80)
        val commentedTrack = track("cmt11111111").copy(replayScore = 20)
        val state = LevyraUiState(
            charts = listOf(standardTrack),
            homeSections = listOf(
                HomeSection("Tracce più commentate", listOf(commentedTrack))
            ),
            languageCode = "it"
        )

        val snapshot = buildHomeRenderSnapshot(state)

        assertEquals("cmt11111111", snapshot.derived.resonanceTracks.firstOrNull()?.id)
    }

    private fun track(id: String): Track {
        return Track(
            id = id,
            title = "Title $id",
            artist = "Artist $id",
            album = "Album $id",
            durationMs = 180_000L,
            streamUrl = "",
            videoUrl = "https://music.youtube.com/watch?v=$id",
            thumbnailUrl = "https://example.com/$id.jpg",
            largeThumbnailUrl = "https://example.com/$id.jpg",
            source = "YouTube Music",
            moodTags = emptySet(),
            energy = 50,
            vocal = 50,
            replayScore = 50,
            cacheScore = 0,
            accentStart = 0,
            accentEnd = 0
        )
    }

    @Test
    fun blockedTrackLeavesHomeAndItsCharts() {
        val blocked = track("aaaaaaaaaaa").copy(artist = "Same Artist")
        val allowed = track("bbbbbbbbbbb").copy(artist = "Same Artist")
        val state = LevyraUiState(
            charts = listOf(blocked, allowed),
            homeSections = listOf(HomeSection("Quick picks", listOf(blocked, allowed))),
            quickPickSeeds = listOf(blocked, allowed),
            recentListens = listOf(blocked, allowed)
        )

        val shown = buildHomeRenderSnapshot(state.withBlockedTracks(contentTrackKeys(blocked).toSet()))

        val quickPickIds = shown.derived.quickPicks?.tracks.orEmpty().map { it.id }
        assertEquals(allowed.id, quickPickIds.first())
        assertFalse(blocked.id in quickPickIds)
        assertEquals(listOf(allowed.id), shown.state.charts.map { it.id })
        assertEquals(2, shown.chartTitleCount)
        assertFalse(sameHomeRenderSnapshot(shown, buildHomeRenderSnapshot(state.copy(charts = listOf(allowed)).withBlockedTracks(contentTrackKeys(blocked).toSet()))))
        assertEquals(listOf(allowed.id), shown.state.recentListens.map { it.id })
        assertSame(state, state.withBlockedTracks(emptySet()))
    }

    @Test
    fun blockedTrackLeavesTheOfflineHome() {
        val blocked = track("aaaaaaaaaaa").copy(title = "Blocked")
        val allowed = track("bbbbbbbbbbb").copy(title = "Allowed")
        val state = LevyraUiState(
            isDeviceOffline = true,
            favorites = listOf(blocked, allowed),
            mostPlayedTracks = listOf(blocked, allowed),
            downloads = listOf(blocked, allowed).mapIndexed { index, track ->
                DownloadedTrack(index.toLong(), track.id, track.title, track.artist, "", 1L, "a.m4a", "content://levyra/$index", "audio/mp4", true, 1L)
            }
        )

        val shown = buildHomeRenderSnapshot(state.withBlockedTracks(contentTrackKeys(blocked).toSet()))

        assertEquals(listOf(allowed.id), shown.derived.offlineContent.favorites.map { it.id })
        assertEquals(listOf(allowed.id), shown.derived.offlineContent.downloads.map { it.id })
        assertEquals(listOf(allowed.id), shown.state.mostPlayedTracks.map { it.id })
        assertEquals(2, buildHomeRenderSnapshot(state).derived.offlineContent.downloads.size)
    }

    @Test
    fun blockedChartSongsAndFavoritesStayOutOfHomeCollections() {
        val chart = (1..12).map { track("chart%06d".format(it)).copy(artist = "Chart Artist $it", title = "Chart Song $it") }
        val favorites = (1..12).map { track("liked%06d".format(it)).copy(artist = "Liked Artist $it", title = "Liked Song $it") }
        val state = LevyraUiState(charts = chart, favorites = favorites)
        val blocked = listOf(chart.first(), favorites.first())
        fun collectionIds(state: LevyraUiState) =
            buildHomeRenderSnapshot(state).derived.editorialCollections.flatMap { it.tracks }.mapTo(HashSet()) { it.id }

        val before = collectionIds(state)
        val after = collectionIds(state.withBlockedTracks(blocked.flatMap(::contentTrackKeys).toSet()))

        assertTrue(before.containsAll(blocked.map { it.id }))
        assertTrue(after.isNotEmpty() && blocked.none { it.id in after })
    }

    @Test
    fun unblockedTrackReturnsWhileHomeContentIsFrozen() {
        val blocked = track("aaaaaaaaaaa")
        val allowed = track("bbbbbbbbbbb")
        val state = LevyraUiState(homeSections = listOf(HomeSection("Editorial", listOf(blocked, allowed))), recentListens = listOf(blocked, allowed))
        val hidden = buildHomeRenderSnapshot(state.withBlockedTracks(contentTrackKeys(blocked).toSet()))
        val refreshed = state.copy(homeSections = listOf(HomeSection("Editorial", listOf(track("ccccccccccc")))))

        val stillHidden = buildStableHomeRenderSnapshot(refreshed.withBlockedTracks(contentTrackKeys(blocked).toSet()), hidden, freezeContent = true)
        val restored = buildStableHomeRenderSnapshot(refreshed, stillHidden, freezeContent = true)

        assertEquals(listOf(allowed.id), stillHidden.state.recentListens.map { it.id })
        assertSame(hidden.derived, stillHidden.derived)
        assertEquals(listOf(blocked.id, allowed.id), restored.state.recentListens.map { it.id })
        assertEquals(listOf(blocked.id, allowed.id), restored.state.homeSections.single().tracks.map { it.id })
    }
}
