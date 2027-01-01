package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.localmusic.LocalLibraryIndex
import com.luc4n3x.levyra.desktop.core.localmusic.LocalMediaSource
import com.luc4n3x.levyra.desktop.core.localmusic.LocalTrack
import com.luc4n3x.levyra.desktop.core.model.*
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorBlockRepository
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorSegment
import com.luc4n3x.levyra.desktop.core.storage.*
import com.luc4n3x.levyra.desktop.core.stream.*
import com.luc4n3x.levyra.desktop.player.*
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayPlayerState
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackRecoveryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun headphonePreferenceAppliesToNewPlayersAndCancelsPreparedAudioWhenChanged() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val settings = SettingsStore.create(paths).apply {
            update { it.copy(headphoneSpatializationEnabled = true, sponsorBlock = false, autoplayRadio = false) }
        }
        val companion = FakePlayer()
        val player = FakePlayer(companion)
        val controller = PlaybackController(backgroundScope, FakeResolver(), CatalogRepository(), settings,
            LibraryStore.create(paths), SessionStore.create(paths), SponsorBlockRepository(), { player })
        try {
            controller.playTracks(listOf(track("AaBbCcDdE01"), track("AaBbCcDdE02")))
            runCurrent()
            assertTrue(player.headphoneEnabled)
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            assertTrue(companion.headphoneEnabled)
            assertNotNull(companion.preparedUrl)
            settings.update { it.copy(headphoneSpatializationEnabled = false) }
            runCurrent()
            assertFalse(player.headphoneEnabled)
            assertFalse(companion.headphoneEnabled)
        } finally { controller.shutdown() }
    }

    @Test fun matchedPlaylistFilePreservesIdentityAndFallsBackOnFailureWhilePaused() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val track = track("AaBbCcDdE01")
        val (index, localUrl) = indexedCopy(track)
        val controller = controller(backgroundScope, player, resolver, findLibraryFile = index::playableMatch)
        try {
            controller.playTracks(listOf(track))
            runCurrent()
            assertEquals(localUrl, player.playingUrl)
            assertEquals(track, controller.state.value.current)
            assertTrue(resolver.resolved.isEmpty())
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(65_000))
            runCurrent()

            controller.togglePlayPause()
            player.events.emit(PlayerEvent.Failed("File changed"))
            runCurrent()
            assertEquals(PlaybackStatus.PAUSED, controller.state.value.status)
            assertTrue(resolver.resolved.isEmpty())
            controller.togglePlayPause()
            runCurrent()

            assertEquals("https://audio.example/${track.id}" to 65_000L, player.starts.last())
            assertEquals(0, resolver.invalidations)
            player.events.emit(PlayerEvent.Failed("STREAM_EXPIRED"))
            runCurrent()
            assertEquals("https://audio.example/${track.id}?fresh=1" to 65_000L, player.starts.last())
            assertEquals(1, resolver.invalidations)
        } finally { controller.shutdown() }
    }

    @Test fun prefetchAndAutomaticHandoffUseTheNextPlaylistFilesLocalSource() = runTest {
        val companion = FakePlayer()
        val player = FakePlayer(companion)
        val resolver = FakeResolver()
        val first = track("AaBbCcDdE01")
        val next = track("AaBbCcDdE02")
        val (index, localUrl) = indexedCopy(next)
        val controller = controller(backgroundScope, player, resolver, findLibraryFile = index::playableMatch, preload = true)
        try {
            controller.playTracks(listOf(first, next))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            assertEquals(localUrl, companion.preparedUrl)
            assertEquals(listOf(first.id), resolver.resolved)

            player.events.emit(PlayerEvent.Finished)
            runCurrent()
            assertEquals(next, controller.state.value.current)
            assertEquals(localUrl, companion.playingUrl)
            assertEquals(listOf(first.id), resolver.resolved)
        } finally { controller.shutdown() }
    }

    @Test fun failedPreparedLocalFileAdvancesToTheOnlineSourceWithoutReopeningTheSameFile() = runTest {
        val companion = FakePlayer().apply { canStartPrepared = false }
        val player = FakePlayer(companion)
        val resolver = FakeResolver()
        val first = track("AaBbCcDdE01")
        val next = track("AaBbCcDdE02")
        val (index, localUrl) = indexedCopy(next)
        val controller = controller(backgroundScope, player, resolver, findLibraryFile = index::playableMatch, preload = true)
        try {
            controller.playTracks(listOf(first, next))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            assertEquals(localUrl, companion.preparedUrl)

            player.events.emit(PlayerEvent.Finished)
            runCurrent()
            assertEquals(next, controller.state.value.current)
            assertEquals("https://audio.example/${next.id}", player.playingUrl)
            assertEquals(listOf(first.id, next.id), resolver.resolved)
        } finally { controller.shutdown() }
    }

    @Test fun failedLocalCrossfadeAdvancesWhenTheOutgoingTrackHasAlreadyFinished() = runTest {
        val companion = FakePlayer()
        val player = FakePlayer(companion)
        val resolver = FakeResolver()
        val first = track("AaBbCcDdE01")
        val next = track("AaBbCcDdE02")
        val (index, localUrl) = indexedCopy(next)
        val controller = controller(backgroundScope, player, resolver,
            findLibraryFile = index::playableMatch, preload = true, crossfadeMs = 2_000)
        try {
            controller.playTracks(listOf(first, next))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            player.events.emit(PlayerEvent.TimeChanged(199_500))
            runCurrent()
            assertEquals(localUrl, companion.playingUrl)

            player.events.emit(PlayerEvent.Finished)
            companion.events.emit(PlayerEvent.Failed("File unavailable"))
            runCurrent()
            advanceTimeBy(CrossfadePlanner.STEP_MS + 1)
            assertEquals(next, controller.state.value.current)
            assertEquals("https://audio.example/${next.id}", player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun preferredOnlineAudioStreamsAndContinuesFromTheDownloadWhenTheStreamBreaks() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver, findDownload = { savedCopy }, preferOnline = true)
        try {
            controller.playTracks(listOf(track("one"), track("two")))
            runCurrent()
            assertEquals("https://audio.example/one", player.playingUrl)
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(65_000))
            player.events.emit(PlayerEvent.Failed("NETWORK_LOST"))
            runCurrent()
            assertEquals(savedCopy.url to 65_000L, player.starts.last())
            assertEquals("one", controller.state.value.current?.id)

            controller.next()
            runCurrent()
            assertEquals("https://audio.example/two?fresh=1", player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun preferredOnlineAudioPlaysTheDownloadWhenTheStreamCannotBeResolved() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { failure = java.io.IOException("offline") }
        val controller = controller(backgroundScope, player, resolver, findDownload = { savedCopy }, preferOnline = true)
        try {
            controller.playTracks(listOf(track("one"), track("two")))
            runCurrent()
            assertEquals(listOf(savedCopy.url to 0L), player.starts)
            assertEquals("one", controller.state.value.current?.id)
        } finally { controller.shutdown() }
    }

    @Test fun preferredOnlineAudioStopsWaitingForAStalledStream() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { pending = CompletableDeferred() }
        val controller = controller(backgroundScope, player, resolver, findDownload = { savedCopy }, preferOnline = true)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertTrue(player.starts.isEmpty())
            advanceTimeBy(12_001)
            runCurrent()
            assertEquals(listOf(savedCopy.url to 0L), player.starts)
            resolver.pending!!.complete(Unit)
            runCurrent()
            assertEquals(1, player.starts.size)
        } finally { controller.shutdown() }
    }

    @Test fun preferredOnlineAudioPlaysTheDownloadWhenTheStreamOnlyBuffers() = runTest {
        val player = FakePlayer()
        val controller = controller(backgroundScope, player, FakeResolver(), findDownload = { savedCopy }, preferOnline = true)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.Buffering(10f))
            advanceTimeBy(12_001)
            runCurrent()
            assertEquals(listOf("https://audio.example/one" to 0L, savedCopy.url to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun lateBufferingAfterASeekDoesNotUndoAPause() = runTest {
        val player = FakePlayer()
        val controller = controller(backgroundScope, player, FakeResolver())
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            controller.seekTo(5_000)
            controller.pause()
            player.events.emit(PlayerEvent.Paused)
            player.events.emit(PlayerEvent.Buffering(100f))
            runCurrent()
            assertEquals(PlaybackStatus.PAUSED, controller.state.value.status)
        } finally { controller.shutdown() }
    }

    @Test fun seekingInAStreamThatOnlyBuffersStillReachesTheDownload() = runTest {
        val player = FakePlayer()
        val controller = controller(backgroundScope, player, FakeResolver(), findDownload = { savedCopy }, preferOnline = true)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            controller.seekTo(60_000)
            player.events.emit(PlayerEvent.TimeChanged(60_000))
            advanceTimeBy(12_001)
            runCurrent()
            assertEquals(savedCopy.url to 60_000L, player.starts.last())
        } finally { controller.shutdown() }
    }

    @Test fun preferredOnlineAudioKeepsAStreamThatStartedOrWasPausedInTime() = runTest {
        for (event in listOf(PlayerEvent.TimeChanged(500), PlayerEvent.Paused)) {
            val player = FakePlayer()
            val controller = controller(backgroundScope, player, FakeResolver(), findDownload = { savedCopy }, preferOnline = true)
            try {
                controller.playTrack(track("one"))
                runCurrent()
                player.events.emit(event)
                advanceTimeBy(30_000)
                runCurrent()
                assertEquals(listOf("https://audio.example/one" to 0L), player.starts)
            } finally { controller.shutdown() }
        }
    }

    @Test fun aPreparedNextSongContinuesFromItsDownloadWhenItsStreamBreaks() = runTest {
        val companion = FakePlayer()
        val player = FakePlayer(companion)
        val controller = controller(backgroundScope, player, FakeResolver(), findDownload = { savedCopy },
            preload = true, crossfadeMs = 2_000, preferOnline = true)
        try {
            controller.playTracks(listOf(track("one"), track("two")))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            player.events.emit(PlayerEvent.TimeChanged(199_500))
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals("two", controller.state.value.current?.id)
            assertEquals(listOf("https://audio.example/two" to 0L), companion.starts)

            companion.events.emit(PlayerEvent.TimeChanged(8_000))
            companion.events.emit(PlayerEvent.Failed("NETWORK_LOST"))
            runCurrent()
            assertEquals(savedCopy.url to 8_000L, companion.starts.last())
            assertEquals("two", controller.state.value.current?.id)
        } finally { controller.shutdown() }
    }

    @Test fun preferredOnlineAudioOverridesTheLibraryFileAndABrokenCopyReturnsToTheStream() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver, findLibraryFile = { savedCopy }, preferOnline = true)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertEquals("https://audio.example/one", player.playingUrl)
            player.events.emit(PlayerEvent.Failed("HTTP_403"))
            runCurrent()
            assertEquals(savedCopy.url, player.playingUrl)
            player.events.emit(PlayerEvent.Failed("File changed"))
            runCurrent()
            assertEquals("https://audio.example/one?fresh=1", player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun highestQualityPlaysTheBestSavedCopyWhenTheStreamCannotBeatIt() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver,
            findDownload = { LocalMediaSource("file:///downloads/one.m4a", "AAC · 128 kbps") },
            findLibraryFile = { savedCopy }, highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertEquals(listOf(savedCopy.url to 0L), player.starts)
            assertTrue(resolver.resolved.isEmpty())
        } finally { controller.shutdown() }
    }

    @Test fun highestQualityStreamsLosslessOverA320Download() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { label = "Provider · FLAC 16-bit/44.1 kHz" }
        val controller = controller(backgroundScope, player, resolver,
            findDownload = { LocalMediaSource("file:///downloads/one.m4a", "Provider · 320 kbps") },
            highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertEquals(listOf("https://audio.example/one" to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun highestQualityStreams320OverA256Download() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { label = "Provider · ~318 kbps" }
        val controller = controller(backgroundScope, player, resolver,
            findDownload = { LocalMediaSource("file:///downloads/one.m4a", "AAC · 256 kbps") },
            highestQuality = HighQualityAudioMode.PREFER_320)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertEquals(listOf("https://audio.example/one" to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun highestQualityReturnsToTheDownloadWhenTheStreamTurnsOutWorse() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { label = "Opus · 137 kbps · itag 251" }
        val copy = LocalMediaSource("file:///downloads/one.m4a", "Provider · 320 kbps")
        val controller = controller(backgroundScope, player, resolver, findDownload = { copy },
            highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertEquals(listOf(copy.url to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun aChosenVersionStreamsBeforeAnOlderCopyAndKeepsItAsFallback() = runTest {
        val song = track("official001")
        val outdated = savedCopy.copy(onlyAsFallback = true)
        for (highestQuality in listOf(null, HighQualityAudioMode.PREFER_320)) {
            for (offline in listOf(false, true)) {
                val player = FakePlayer()
                val resolver = FakeResolver().apply { if (offline) failure = java.io.IOException("offline") }
                val controller = controller(backgroundScope, player, resolver, findDownload = { outdated },
                    highestQuality = highestQuality, audioVersions = chosen(song))
                try {
                    controller.playTrack(song)
                    runCurrent()
                    assertEquals(if (offline) outdated.url else "https://audio.example/official001", player.playingUrl)
                    resolver.failure = null
                    controller.restartCurrent(song, versionChanged = false)
                    runCurrent()
                    assertTrue(player.playingUrl.orEmpty().startsWith("https://audio.example/official001"))
                } finally { controller.shutdown() }
            }
        }
    }

    @Test fun aValidLibraryCopyBeatsAnOutdatedDownload() = runTest {
        val song = track("official001")
        val player = FakePlayer()
        val resolver = FakeResolver().apply { failure = java.io.IOException("offline") }
        val outdated = LocalMediaSource("file:///downloads/other.m4a", "AAC", onlyAsFallback = true)
        val controller = controller(backgroundScope, player, resolver, findDownload = { outdated },
            findLibraryFile = { savedCopy }, audioVersions = chosen(song))
        try {
            controller.playTrack(song)
            runCurrent()
            assertEquals(savedCopy.url, player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun aCopyOfTheChosenVersionBeatsAnOlderOneOfHigherQuality() = runTest {
        val song = track("official001")
        val player = FakePlayer()
        val current = LocalMediaSource("file:///downloads/chosen.m4a", "AAC · 128 kbps")
        val resolver = FakeResolver().apply { failure = java.io.IOException("offline") }
        val controller = controller(backgroundScope, player, resolver, findDownload = { current },
            findLibraryFile = { savedCopy.copy(onlyAsFallback = true) },
            highestQuality = HighQualityAudioMode.PREFER_LOSSLESS, audioVersions = chosen(song))
        try {
            controller.playTrack(song)
            runCurrent()
            assertEquals(current.url, player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun aChosenVersionAsksForItsOwnSegments() = runTest {
        val song = track("official001")
        val requests = mutableListOf<String>()
        val sponsorBlock = recordingSponsorBlock(requests)
        runCatching { sponsorBlock.segmentsFor("olderCopy01") }
        val resolver = FakeResolver().apply { chosenVideoId = "olderCopy01" }
        val controller = controller(backgroundScope, FakePlayer(), resolver, sponsorBlock = sponsorBlock, audioVersions = chosen(song))
        try {
            controller.playTrack(song)
            runCurrent()
            assertEquals(2, requests.size)
            assertEquals(requests.first(), requests.last())
            resolver.chosenVideoId = ""
            controller.playTrack(song)
            runCurrent()
            assertEquals(3, requests.size)
            assertNotEquals(requests.first(), requests.last())
        } finally { controller.shutdown() }
    }

    @Test fun pickingAVersionRestartsOnlyThePlayingSongWhereItWas() = runTest {
        val player = FakePlayer()
        val controller = controller(backgroundScope, player, FakeResolver())
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(42_000))
            runCurrent()
            controller.restartCurrent(track("two"))
            controller.restartCurrent(track("one"), versionChanged = false)
            runCurrent()
            assertEquals(1, player.starts.size)
            controller.restartCurrent(track("one"))
            runCurrent()
            assertEquals("https://audio.example/one" to 42_000L, player.starts.last())
        } finally { controller.shutdown() }
    }

    @Test fun aChosenVersionThatCannotPlayGivesWayToTheOfficialOne() = runTest {
        val song = track("official001")
        val player = FakePlayer()
        val youtube = FakeResolver()
        val official = FakeResolver()
        val versions = chosen(song)
        val controller = controller(backgroundScope, player, ChosenVersionResolver(youtube, official, versions), audioVersions = versions)
        try {
            controller.playTrack(song)
            runCurrent()
            player.events.emit(PlayerEvent.Failed("Broken file"))
            runCurrent()
            assertEquals("olderCopy01", versions.choiceFor(song)?.videoId)
            assertEquals(2, youtube.resolved.size)
            assertTrue(official.resolved.isEmpty())
            player.events.emit(PlayerEvent.Failed("Broken file"))
            runCurrent()
            assertNull(versions.choiceFor(song))
            assertEquals("olderCopy01", versions.savedVideoId(song))
            assertEquals(2, youtube.resolved.size)
            assertEquals(listOf("official001"), official.resolved)
            assertEquals(3, player.starts.size)
            player.events.emit(PlayerEvent.Failed("Broken file"))
            runCurrent()
            assertEquals("olderCopy01", versions.choiceFor(song)?.videoId)
            assertEquals(3, player.starts.size)
            assertNull(player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun pickingTheSameVersionAgainReplacesOnlyTheOfficialFallback() = runTest {
        val song = track("official001")
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver, audioVersions = chosen(song))
        try {
            controller.playTrack(song)
            runCurrent()
            resolver.chosenVideoId = "olderCopy01"
            controller.restartCurrent(song, versionChanged = false)
            runCurrent()
            assertEquals(2, player.starts.size)
            controller.restartCurrent(song, versionChanged = false)
            runCurrent()
            assertEquals(2, player.starts.size)
        } finally { controller.shutdown() }
    }

    @Test fun pickingAVersionWhilePausedWaitsForPlay() = runTest {
        val player = FakePlayer()
        val controller = controller(backgroundScope, player, FakeResolver())
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(42_000))
            runCurrent()
            controller.pause()
            controller.restartCurrent(track("one"))
            runCurrent()
            assertEquals(PlaybackStatus.PAUSED, controller.state.value.status)
            assertEquals(1, player.starts.size)
            controller.play()
            runCurrent()
            assertEquals("https://audio.example/one" to 42_000L, player.starts.last())
            assertEquals(2, player.starts.size)
        } finally { controller.shutdown() }
    }

    @Test fun aBrokenLibraryCopyLeavesTheDownloadAsFallback() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { failure = java.io.IOException("offline") }
        val download = LocalMediaSource("file:///downloads/one.m4a", "Provider · 320 kbps")
        val controller = controller(backgroundScope, player, resolver, findDownload = { download },
            findLibraryFile = { savedCopy }, highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Failed("File changed"))
            runCurrent()
            assertEquals(download.url, player.playingUrl)
            player.events.emit(PlayerEvent.Failed("File changed"))
            runCurrent()
            assertNull(player.playingUrl)
            assertEquals(listOf(savedCopy.url to 0L, download.url to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun aLibraryCopyThatBreaksAroundAHandoffLeavesTheDownload() = runTest {
        val download = LocalMediaSource("file:///downloads/one.m4a", "Provider · 320 kbps")
        for (handoffStarts in listOf(true, false)) {
            val companion = FakePlayer().apply { canStartPrepared = handoffStarts }
            val player = FakePlayer(companion)
            val resolver = FakeResolver().apply { failure = java.io.IOException("offline") }
            val controller = controller(backgroundScope, player, resolver, findDownload = { download },
                findLibraryFile = { savedCopy }, preload = true, highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
            try {
                controller.playTracks(listOf(track("one"), track("two")))
                runCurrent()
                player.events.emit(PlayerEvent.Playing)
                player.events.emit(PlayerEvent.TimeChanged(198_000))
                runCurrent()
                assertEquals(savedCopy.url, companion.preparedUrl)

                player.events.emit(PlayerEvent.Finished)
                runCurrent()
                if (handoffStarts) {
                    assertEquals(savedCopy.url, companion.playingUrl)
                    companion.events.emit(PlayerEvent.Failed("File changed"))
                    runCurrent()
                }
                assertEquals("two", controller.state.value.current?.id)
                assertEquals(download.url, (if (handoffStarts) companion else player).playingUrl)
            } finally { controller.shutdown() }
        }
    }

    @Test fun aSavedCopySkipsOnlyItsOwnSegments() = runTest {
        val download = LocalMediaSource("file:///downloads/one.m4a", "Provider · 320 kbps",
            sponsorSegments = listOf(SponsorSegment(4_000, 10_000, "sponsor")))
        val requests = mutableListOf<String>()
        val sponsorBlock = recordingSponsorBlock(requests)
        val longer = download.copy(url = "file:///downloads/two.m4a", sponsorSegments = listOf(SponsorSegment(4_000, 20_000, "sponsor")))
        val unmarked = download.copy(url = "file:///downloads/three.m4a", sponsorSegments = emptyList())
        fun heardAt(copy: LocalMediaSource) = copy.sponsorSegments.firstOrNull()?.endMs ?: 5_000L
        for ((first, second) in listOf(download to longer, longer to unmarked, unmarked to savedCopy, savedCopy to download)) {
            fun copyOf(track: Track) = if (track.id == "one") first else second
            val companion = FakePlayer()
            val player = FakePlayer(companion)
            val controller = controller(backgroundScope, player, FakeResolver(), findDownload = { track -> copyOf(track).takeIf { it !== savedCopy } },
                findLibraryFile = { track -> copyOf(track).takeIf { it === savedCopy } }, preload = true,
                highestQuality = HighQualityAudioMode.PREFER_320, sponsorBlock = sponsorBlock)
            try {
                controller.playTracks(listOf(track("one"), track("two")))
                runCurrent()
                player.events.emit(PlayerEvent.Playing)
                player.events.emit(PlayerEvent.TimeChanged(5_000))
                runCurrent()
                assertEquals(first.url, player.playingUrl)
                assertEquals(heardAt(first), controller.state.value.positionMs)

                player.events.emit(PlayerEvent.TimeChanged(198_000))
                runCurrent()
                player.events.emit(PlayerEvent.Finished)
                runCurrent()
                companion.events.emit(PlayerEvent.TimeChanged(5_000))
                runCurrent()
                assertEquals("two", controller.state.value.current?.id)
                assertEquals(second.url, companion.playingUrl)
                assertEquals(heardAt(second), controller.state.value.positionMs)
                assertTrue(requests.isEmpty())
            } finally { controller.shutdown() }
        }
    }

    @Test fun onlyYoutubeStreamsAskForSegments() = runTest {
        for (fromProvider in listOf("one", "two")) {
            val requests = mutableListOf<String>()
            val companion = FakePlayer()
            val player = FakePlayer(companion)
            val resolver = FakeResolver().apply { providerTrackId = fromProvider }
            val controller = controller(backgroundScope, player, resolver, preload = true,
                sponsorBlock = recordingSponsorBlock(requests))
            try {
                runCurrent()
                controller.playTracks(listOf(track("one"), track("two")))
                runCurrent()
                assertEquals("https://audio.example/one", player.playingUrl)
                assertEquals(if (fromProvider == "one") 0 else 1, requests.size)

                player.events.emit(PlayerEvent.Playing)
                player.events.emit(PlayerEvent.TimeChanged(198_000))
                runCurrent()
                player.events.emit(PlayerEvent.Finished)
                runCurrent()
                assertEquals("https://audio.example/two", companion.playingUrl)
                assertEquals(1, requests.size)
            } finally { controller.shutdown() }
        }
    }

    @Test fun onlyYoutubeDownloadsWithoutSegmentsAskForThem() = runTest {
        fun download(label: String, streamIdentity: String) = DownloadRecord("one", track("one"),
            filePath = "/downloads/one.m4a", mediaLabel = label, streamIdentity = streamIdentity).playableTrack()
        val expectedRequests = listOf(
            download("Provider · 320 kbps", "provider:source:1:900:mp4a") to 0,
            download("Provider · FLAC", "") to 0,
            download("MP3 · 256 kbps", "provider:source:1:900:") to 0,
            download("MP3 · 256 kbps", "0a1b2c") to 1,
            download("AAC · 130 kbps · itag 140", "") to 1
        )
        for ((download, expected) in expectedRequests) {
            val requests = mutableListOf<String>()
            val controller = controller(backgroundScope, FakePlayer(), FakeResolver(),
                sponsorBlock = recordingSponsorBlock(requests))
            try {
                runCurrent()
                controller.playTrack(download)
                runCurrent()
                assertEquals(download.offlineMediaLabel, expected, requests.size)
            } finally { controller.shutdown() }
        }
    }

    @Test fun highestQualityMeasuresALibraryFileWithItsOwnDuration() = runTest {
        val player = FakePlayer()
        val libraryFile = LocalMediaSource("file:///music/one.m4a", "AAC · 44.1kHz", 8_000_000L, 200_000L)
        val controller = controller(backgroundScope, player, FakeResolver(),
            findDownload = { LocalMediaSource("file:///downloads/one.m4a", "AAC · 128 kbps") },
            findLibraryFile = { libraryFile }, highestQuality = HighQualityAudioMode.PREFER_320)
        try {
            controller.playTrack(track("one").copy(durationMs = 0L))
            runCurrent()
            assertEquals(listOf(libraryFile.url to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun highestQualityMeasuresTheCopyWithTheResolvedDuration() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { label = "Opus · 137 kbps · itag 251"; durationMs = 200_000L }
        val copy = LocalMediaSource("file:///downloads/one.m4a", "Local", 8_000_000L)
        val controller = controller(backgroundScope, player, resolver, findDownload = { copy },
            highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
        try {
            controller.playTrack(track("one").copy(durationMs = 0L))
            runCurrent()
            assertEquals(listOf(copy.url to 0L), player.starts)
        } finally { controller.shutdown() }
    }

    @Test fun aStreamFailureDoesNotOutliveItsPlayAcrossHandoffs() = runTest {
        val companion = FakePlayer()
        val player = FakePlayer(companion)
        val resolver = FakeResolver().apply { label = "Provider · FLAC 16-bit/44.1 kHz" }
        val controller = controller(backgroundScope, player, resolver,
            findDownload = { LocalMediaSource("file:///downloads/${it.id}.m4a", "Provider · 320 kbps") },
            preload = true, crossfadeMs = 2_000, highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
        try {
            controller.playTracks(listOf(track("one"), track("two")))
            while (controller.state.value.queue.repeat != RepeatMode.ALL) controller.cycleRepeat()
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(65_000))
            player.events.emit(PlayerEvent.Failed("NETWORK_LOST"))
            runCurrent()
            assertEquals("file:///downloads/one.m4a", player.playingUrl)

            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            player.events.emit(PlayerEvent.TimeChanged(199_500))
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals("two", controller.state.value.current?.id)

            companion.events.emit(PlayerEvent.Playing)
            companion.events.emit(PlayerEvent.TimeChanged(198_000))
            runCurrent()
            assertEquals("https://audio.example/one?fresh=1", player.preparedUrl)
        } finally { controller.shutdown() }
    }

    @Test fun highestQualityPreparesTheNextSongWithTheSameRule() = runTest {
        for ((label, expected) in listOf(
            "Provider · FLAC 16-bit/44.1 kHz" to "https://audio.example/two",
            "Opus · 137 kbps · itag 251" to "file:///downloads/two.m4a"
        )) {
            val companion = FakePlayer()
            val player = FakePlayer(companion)
            val resolver = FakeResolver().apply { this.label = label }
            val controller = controller(backgroundScope, player, resolver,
                findDownload = { LocalMediaSource("file:///downloads/${it.id}.m4a", "Provider · 320 kbps") },
                preload = true, highestQuality = HighQualityAudioMode.PREFER_LOSSLESS)
            try {
                controller.playTracks(listOf(track("one"), track("two")))
                runCurrent()
                player.events.emit(PlayerEvent.Playing)
                player.events.emit(PlayerEvent.TimeChanged(198_000))
                runCurrent()
                assertEquals(expected, companion.preparedUrl)
            } finally { controller.shutdown() }
        }
    }

    @Test fun downloadsAreNotLookedUpByDefault() = runTest {
        val player = FakePlayer()
        val controller = controller(backgroundScope, player, FakeResolver(), findDownload = { error("unexpected lookup") })
        try {
            controller.playTrack(track("one"))
            runCurrent()
            assertEquals("https://audio.example/one", player.playingUrl)
        } finally { controller.shutdown() }
    }

    @Test fun recoveryResumesInPlaceAndPlayingDoesNotResetItsLimit() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(65_000))
            player.events.emit(PlayerEvent.Failed("STREAM_EXPIRED"))
            runCurrent()
            assertEquals(listOf(0L, 65_000L), player.starts.map { it.second })
            assertEquals(1, resolver.invalidations)
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.Failed("HTTP_403"))
            runCurrent()
            assertEquals(2, player.starts.size)
            assertEquals(PlaybackStatus.IDLE, controller.state.value.status)
        } finally { controller.shutdown() }
    }

    @Test fun pauseDuringRecoveryCancelsResolutionUntilUserResumes() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(61_000))
            resolver.pending = CompletableDeferred()
            player.events.emit(PlayerEvent.Failed("BRIDGE_UPSTREAM_TRUNCATED"))
            runCurrent()
            controller.togglePlayPause()
            resolver.pending!!.complete(Unit)
            runCurrent()
            assertEquals(1, player.starts.size)
            assertEquals(PlaybackStatus.PAUSED, controller.state.value.status)
            controller.togglePlayPause()
            runCurrent()
            assertEquals(61_000L, player.starts.last().second)
        } finally { controller.shutdown() }
    }

    @Test fun listenedTimeCountsOnlyAudiblePlaybackAndSurvivesSkipPauseAndShutdown() = runTest {
        val player = FakePlayer()
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(backgroundScope, player, FakeResolver(), paths, elapsedMillis = { testScheduler.currentTime })
        try {
            controller.playTracks(listOf(track("one"), track("two")))
            runCurrent()
            listen(player, 10)
            controller.togglePlayPause()
            advanceTimeBy(300_000)
            controller.togglePlayPause()
            listen(player, 5)
            controller.next()
            runCurrent()
            listen(player, 3)
        } finally { controller.shutdown() }

        val events = LibraryStore.create(paths).current.listeningEvents
        assertEquals(listOf("two" to 3_000L, "one" to 15_000L), events.map { it.trackId to it.durationMs })
    }

    @Test fun listenedTimeCoversBothEndsOfEachPlayedStretchAndNoPause() = runTest {
        val player = FakePlayer()
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(backgroundScope, player, FakeResolver(), paths, elapsedMillis = { testScheduler.currentTime })
        suspend fun playFor900ms() {
            player.events.emit(PlayerEvent.Playing)
            runCurrent()
            advanceTimeBy(500)
            player.events.emit(PlayerEvent.TimeChanged(500))
            runCurrent()
            advanceTimeBy(400)
        }
        try {
            controller.playTrack(track("one"))
            runCurrent()
            playFor900ms()
            player.events.emit(PlayerEvent.Paused)
            runCurrent()
            advanceTimeBy(700)
            playFor900ms()
            controller.togglePlayPause()
            runCurrent()
            assertEquals(PlaybackStatus.PAUSED, controller.state.value.status)
            advanceTimeBy(700)
            playFor900ms()
        } finally { controller.shutdown() }

        assertEquals(2_700L, LibraryStore.create(paths).current.listeningEvents.single().durationMs)
    }

    @Test fun aSongRecoveredAfterAStreamFailureStaysOnePlay() = runTest {
        val player = FakePlayer()
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(backgroundScope, player, FakeResolver(), paths, elapsedMillis = { testScheduler.currentTime })
        try {
            controller.playTrack(track("one"))
            runCurrent()
            listen(player, 10)
            player.events.emit(PlayerEvent.Failed("STREAM_EXPIRED"))
            runCurrent()
            listen(player, 6)
            controller.togglePlayPause()
            player.events.emit(PlayerEvent.Failed("HTTP_403"))
            runCurrent()
            controller.togglePlayPause()
            runCurrent()
            listen(player, 4)
            assertEquals(3, player.starts.size)
            controller.playTrack(track("one"))
            runCurrent()
            listen(player, 2)
        } finally { controller.shutdown() }

        val library = LibraryStore.create(paths).current
        assertEquals(listOf(2_000L, 20_000L), library.listeningEvents.map { it.durationMs })
        assertEquals(2, library.history.single().playCount)
    }

    @Test fun crossfadeTimeIsCountedOnceOnTheOutgoingSong() = runTest {
        val companion = FakePlayer()
        val player = FakePlayer(companion)
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(backgroundScope, player, FakeResolver(), paths, preload = true, crossfadeMs = 4_000,
            elapsedMillis = { testScheduler.currentTime })
        val startedAt: Long
        try {
            controller.playTracks(listOf(track("one"), track("two")))
            runCurrent()
            startedAt = testScheduler.currentTime
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(190_000))
            runCurrent()
            var position = 190_000L
            while (controller.state.value.current?.id == "one") {
                advanceTimeBy(500)
                position += 500
                player.events.emit(PlayerEvent.TimeChanged(position))
                runCurrent()
            }
            listen(companion, 3)
        } finally { controller.shutdown() }

        val events = LibraryStore.create(paths).current.listeningEvents
        assertEquals(listOf("two", "one"), events.map { it.trackId })
        assertEquals(testScheduler.currentTime - startedAt, events.sumOf { it.durationMs })
        assertTrue(events.last().durationMs in 9_500L..10_500L)
    }

    @Test fun repeatedSystemPlayAndPauseKeepTheRequestedState() = runTest {
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        try {
            controller.playTrack(track("one"))
            runCurrent()
            repeat(2) { controller.pause() }
            assertFalse(controller.state.value.playbackRequested)
            repeat(2) { controller.play() }
            assertTrue(controller.state.value.playbackRequested)
        } finally { controller.shutdown() }
    }

    @Test fun systemControlsReachTheRemoteDeviceAndLeaveLocalPlaybackAlone() = runTest {
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        val sent = mutableListOf<RelayCommand?>()
        try {
            controller.playTrack(track("one"))
            runCurrent()
            val local = controller.state.value
            controller.relayRouter = object : RelayRouter {
                override val controlledDeviceId = "remote"
                override val remoteState = RelayPlayerState()
                override fun route(command: (RelayPlayerState) -> RelayCommand) = sent.add(command(RelayPlayerState(playing = true)))
                override fun routePlay(tracks: List<Track>, index: Int) = false
                override suspend fun awaitRemote(ready: (RelayPlayerState) -> Boolean) = false
            }
            controller.play()
            controller.pause()
            controller.stopFromSystem()
            assertEquals(listOf(RelayCommand.Play, RelayCommand.Pause, RelayCommand.Pause), sent)
            assertEquals(local, controller.state.value)

            controller.relayRouter = null
            controller.stopFromSystem()
            assertEquals(PlaybackStatus.IDLE, controller.state.value.status)
        } finally { controller.shutdown() }
    }

    @Test fun theRestOfAnArtistJoinsOnlyTheQueueThatWasStartedFromIt() = runTest {
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        val started = listOf(track("one"), track("two"))
        val rest = listOf(track("three"))
        fun queued() = controller.state.value.queue.items.map { it.id }
        try {
            controller.playTracks(started, 1)
            runCurrent()
            controller.extendQueue(started, QueueStart.PLAY) { rest }
            runCurrent()
            assertEquals(listOf("one", "two", "three"), queued())
            assertEquals("two", controller.state.value.current?.id)

            controller.playTrack(track("other"))
            runCurrent()
            controller.extendQueue(started, QueueStart.PLAY) { rest }
            runCurrent()
            assertEquals(listOf("other"), queued())
        } finally { controller.shutdown() }
    }

    @Test fun aShuffledArtistOnAnotherDeviceMixesEverySongOnceItsQueueArrives() = runTest {
        val started = (1..5).map { track("top$it") }
        val rest = (1..60).map { track("deep$it") }
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.startQueue(started, QueueStart.SHUFFLE, 0) { rest }
            advanceTimeBy(60 * 60_000L)
            assertEquals(5, host.queue.items.size)
            val skipped = host.queue.current
            host.queue = host.queue.advance(automatic = false)!!
            val playing = host.queue.current

            host.publish()
            runCurrent()

            assertEquals((started + rest).map { it.id }.toSet(), host.queue.items.map { it.id }.toSet())
            assertEquals(playing, host.queue.current)
            assertTrue(host.queue.shuffle)
            assertTrue(host.queue.upcoming.take(20).any { it.id.startsWith("deep") })
            assertTrue(host.queue.upcoming.drop(4).any { it.id.startsWith("top") })
            assertFalse(skipped in host.queue.upcoming)
            assertTrue(controller.state.value.queue.isEmpty)
        } finally { controller.shutdown() }
    }

    @Test fun theRestOfAnArtistLeavesAnotherDeviceAloneWhenItsMusicChanged() = runTest {
        val started = listOf(track("one"), track("two"))
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.playTracks(started)
            controller.extendQueue(started, QueueStart.PLAY) { listOf(track("three")) }
            runCurrent()
            controller.playTrack(track("other"))
            host.publish()
            runCurrent()
            assertEquals(listOf("other"), host.queue.items.map { it.id })

            controller.playTracks(started)
            host.publish()
            controller.enqueueNext(listOf(track("picked")))
            host.publish()
            controller.extendQueue(started, QueueStart.PLAY) { listOf(track("three")) }
            runCurrent()
            assertEquals(listOf("one", "picked", "two", "three"), host.queue.items.map { it.id })
        } finally { controller.shutdown() }
    }

    @Test fun anArtistOf500SongsReachesAnotherDeviceWholeAndAnOlderOneUpToItsLimit() = runTest {
        val started = (1..5).map { track("top$it") }
        val rest = (6..500).map { track("deep$it") }
        for (limit in listOf(RelayPlayerState.MAX_QUEUE, RelayPlayerState.UNDECLARED_MAX_QUEUE)) {
            val host = RemoteHost(limit)
            val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
            controller.relayRouter = host
            try {
                controller.startQueue(started, QueueStart.ENQUEUE, 0) { rest }
                runCurrent()
                host.publish()
                runCurrent()
                assertEquals((started + rest).take(limit).map { it.id }, host.queue.items.map { it.id })
            } finally { controller.shutdown() }
        }
    }

    @Test fun anOlderDeviceGetsTheWholeArtistAtOnceAndNothingAfterItsMusicChanges() = runTest {
        val started = listOf(track("one"), track("two"))
        val host = RemoteHost(RelayPlayerState.UNDECLARED_MAX_QUEUE)
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            val songs = CompletableDeferred<List<Track>>()
            controller.startQueue(started, QueueStart.PLAY, 1) { songs.await() }
            runCurrent()
            assertTrue(host.queue.isEmpty)
            songs.complete(listOf(track("three")))
            runCurrent()
            assertEquals(listOf("one", "two", "three"), host.queue.items.map { it.id })
            assertEquals("two", host.queue.current?.id)
            assertTrue(host.enqueued.isEmpty())

            controller.startQueue(started, QueueStart.PLAY, 0) { CompletableDeferred<List<Track>>().await() }
            controller.playTrack(track("other"))
            advanceTimeBy(60_000L)
            assertEquals(listOf("other"), host.queue.items.map { it.id })

            controller.startQueue(started, QueueStart.SHUFFLE, 0) { CompletableDeferred<List<Track>>().await() }
            advanceTimeBy(60_000L)
            assertEquals(setOf("one", "two"), host.queue.items.map { it.id }.toSet())
            assertTrue(host.queue.shuffle)

            controller.startQueue(listOf(track("late")), QueueStart.PLAY, 0) { CompletableDeferred<List<Track>>().await() }
            host.controlledDeviceId = "second"
            advanceTimeBy(60_000L)
            assertEquals(setOf("one", "two"), host.queue.items.map { it.id }.toSet())
        } finally { controller.shutdown() }
    }

    @Test fun songsLostWithTheConnectionAreSentAgainUntilTheOtherDeviceHasThem() = runTest {
        val started = listOf(track("one"), track("two"))
        val rest = listOf(track("three"), track("four"))
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.playTracks(started)
            host.publish()
            host.lost = 2
            controller.extendQueue(started, QueueStart.PLAY) { rest }
            runCurrent()
            assertEquals(2, host.queue.items.size)
            advanceTimeBy(11_000L)
            assertEquals(listOf("one", "two", "three", "four"), host.queue.items.map { it.id })
            host.publish()
            advanceTimeBy(60_000L)
            assertEquals(3, host.enqueued.size)

            host.queue = PlayerQueue()
            controller.playTracks(started)
            host.publish()
            host.lost = 1
            controller.extendQueue(started, QueueStart.PLAY) { rest }
            runCurrent()
            host.queue = host.queue.clear().enqueueLast(listOf(track("other")))
            host.publish()
            advanceTimeBy(60_000L)
            assertEquals(listOf("other"), host.queue.items.map { it.id })
            assertEquals(4, host.enqueued.size)
        } finally { controller.shutdown() }
    }

    @Test fun aQueuedArtistStaysInOrderWithinTheLimitAndNeverRefillsAnotherQueue() = runTest {
        val started = listOf(track("one"), track("two"))
        val rest = (1..500).map { track("deep$it") }
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.playShuffled((1..100).map { track("before$it") })
            host.queue = host.queue.withShuffle(true)
            controller.enqueueLast(started)
            host.publish()
            controller.extendQueue(started, QueueStart.ENQUEUE) { rest }
            runCurrent()
            assertEquals((started + rest).take(400).map { it.id }, host.queue.items.drop(100).map { it.id })

            host.publish()
            controller.extendQueue(started, QueueStart.ENQUEUE) { listOf(track("late")) }
            runCurrent()
            assertEquals(500, host.queue.items.size)

            val songs = CompletableDeferred<List<Track>>()
            controller.extendQueue(started, QueueStart.ENQUEUE) { songs.await() }
            host.queue = PlayerQueue()
            host.publish()
            songs.complete(rest)
            runCurrent()
            assertTrue(host.queue.isEmpty)
        } finally { controller.shutdown() }
    }

    @Test fun theRestOfAnArtistFollowsTheMusicBackWhenTheOtherDeviceIsLeft() = runTest {
        val started = listOf(track("one"), track("two"))
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.playTracks(started)
            controller.extendQueue(started, QueueStart.PLAY) { listOf(track("three")) }
            runCurrent()
            controller.local { controller.playTracks(started) }
            host.leave()
            runCurrent()
            assertEquals(listOf("one", "two", "three"), controller.state.value.queue.items.map { it.id })
            assertEquals(2, host.queue.items.size)
        } finally { controller.shutdown() }
    }

    @Test fun songsAlreadyQueuedElsewhereTakeNoRoomFromTheOnesStillMissing() = runTest {
        val started = (1..5).map { track("top$it") }
        val rest = (6..500).map { track("deep$it") }
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.playTracks(rest.take(100))
            controller.enqueueLast(started)
            host.publish()
            controller.extendQueue(started, QueueStart.ENQUEUE) { rest }
            runCurrent()
            assertEquals((started + rest).map { it.id }.toSet(), host.queue.items.map { it.id }.toSet())
        } finally { controller.shutdown() }
    }

    @Test fun theRestOfAnArtistStaysOffADeviceItWasNotStartedOn() = runTest {
        val started = listOf(track("one"), track("two"))
        val songs = CompletableDeferred<List<Track>>()
        val host = RemoteHost()
        val controller = controller(backgroundScope, FakePlayer(), FakeResolver())
        controller.relayRouter = host
        try {
            controller.playTracks(started)
            host.publish()
            controller.extendQueue(started, QueueStart.PLAY) { songs.await() }
            runCurrent()
            host.controlledDeviceId = "second"
            songs.complete(listOf(track("three")))
            runCurrent()
            assertEquals(started.map { it.id }, host.queue.items.map { it.id })
            assertTrue(controller.state.value.queue.isEmpty)
        } finally { controller.shutdown() }
    }

    private class RemoteHost(private val maxQueue: Int = RelayPlayerState.MAX_QUEUE) : RelayRouter {
        override var controlledDeviceId = "first"
        var queue = PlayerQueue()
        var lost = 0
        val enqueued = mutableListOf<RelayCommand.Enqueue>()
        private val published = MutableStateFlow<RelayPlayerState?>(RelayPlayerState(maxQueue = maxQueue))
        override val remoteState get() = published.value

        fun publish() {
            published.value = RelayPlayerState(shuffle = queue.shuffle, queue = queue.items.map(::relayTrackOf),
                queueIndex = queue.index, maxQueue = maxQueue)
        }

        fun leave() {
            published.value = null
        }

        override suspend fun awaitRemote(ready: (RelayPlayerState) -> Boolean): Boolean =
            published.first { it == null || ready(it) } != null

        override fun route(command: (RelayPlayerState) -> RelayCommand): Boolean {
            val state = published.value ?: return false
            when (val sent = command(state)) {
                is RelayCommand.Shuffle -> queue = queue.withShuffle(sent.enabled)
                is RelayCommand.Enqueue -> {
                    enqueued += sent
                    if (lost-- > 0) return true
                    val tracks = sent.tracksFor(queue.items.map(::relayTrackOf)).take(maxQueue).map { Track(it.id, it.title, it.artist, videoUrl = Track.watchUrlOf(it.id)) }
                    queue = when {
                        sent.continues.isNotEmpty() -> queue.continueFrom(queue.items.filter { it.id in sent.continues }, tracks, sent.mix)
                        sent.next -> queue.enqueueNext(tracks)
                        else -> queue.enqueueLast(tracks)
                    }
                }
                else -> Unit
            }
            return true
        }

        override fun routePlay(tracks: List<Track>, index: Int): Boolean {
            queue = queue.replace(tracks, index)
            return true
        }
    }

    @Test fun quittingRightAfterPauseOrStopKeepsTheListenedTime() = runTest {
        for (halt in listOf(PlaybackController::togglePlayPause, PlaybackController::stop)) {
            val player = FakePlayer()
            val paths = AppPaths(temporary.newFolder().toPath()).prepare()
            val controller = controller(backgroundScope, player, FakeResolver(), paths, elapsedMillis = { testScheduler.currentTime })
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(0))
            runCurrent()
            advanceTimeBy(1_500)
            player.events.emit(PlayerEvent.TimeChanged(1_500))
            runCurrent()

            halt(controller)
            controller.shutdown()

            assertEquals(1_500L, LibraryStore.create(paths).current.listeningEvents.single().durationMs)
        }
    }

    @Test fun quittingBeforeTheSkippedSongIsSavedKeepsItsListenedTime() = runTest {
        val delayedWrites = DelayedDispatcher(StandardTestDispatcher(testScheduler))
        val player = FakePlayer()
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(CoroutineScope(backgroundScope.coroutineContext + delayedWrites), player, FakeResolver(), paths,
            elapsedMillis = { testScheduler.currentTime })
        controller.playTracks(listOf(track("one"), track("two")))
        runCurrent()
        listen(player, 6)

        delayedWrites.holdNext = true
        controller.next()
        runCurrent()
        listen(player, 3)
        controller.shutdown()

        val events = LibraryStore.create(paths).current.listeningEvents
        assertEquals(listOf("two" to 3_000L, "one" to 6_000L), events.map { it.trackId to it.durationMs })
    }

    @Test fun listenedTimeIsSavedLaterWhenTheLibraryCannotBeWrittenAtFirst() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(backgroundScope, player, resolver, paths, elapsedMillis = { testScheduler.currentTime })
        controller.playTracks(listOf(track("one"), track("two")))
        runCurrent()
        listen(player, 6)
        val blocked = paths.libraryFile.resolve("blocked")
        Files.delete(paths.libraryFile)
        Files.createDirectories(blocked)
        val resolving = CompletableDeferred<Unit>()
        resolver.pending = resolving

        controller.next()
        runCurrent()
        Files.delete(blocked)
        Files.delete(paths.libraryFile)
        resolving.complete(Unit)
        runCurrent()
        listen(player, 3)
        controller.shutdown()

        val events = LibraryStore.create(paths).current.listeningEvents
        assertEquals(listOf("two" to 3_000L, "one" to 6_000L), events.map { it.trackId to it.durationMs })
    }

    @Test fun aLibraryThatCannotBeWrittenDoesNotBlockShutdown() = runTest {
        val player = FakePlayer()
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val controller = controller(backgroundScope, player, FakeResolver(), paths, elapsedMillis = { testScheduler.currentTime })
        controller.playTrack(track("one"))
        runCurrent()
        player.events.emit(PlayerEvent.Playing)
        player.events.emit(PlayerEvent.TimeChanged(0))
        runCurrent()
        advanceTimeBy(1_500)
        player.events.emit(PlayerEvent.TimeChanged(1_500))
        runCurrent()
        Files.delete(paths.libraryFile)
        Files.createDirectories(paths.libraryFile.resolve("blocked"))

        controller.shutdown()

        assertEquals(null, player.playingUrl)
        assertEquals(1_500L, SessionStore.create(paths).read().positionMs)
    }

    @Test fun skippedResolutionCannotTakeOverNewTrack() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver().apply { pending = CompletableDeferred() }
        val controller = controller(backgroundScope, player, resolver)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            val obsolete = resolver.pending!!
            resolver.pending = null
            controller.playTrack(track("two"))
            runCurrent()
            obsolete.complete(Unit)
            runCurrent()
            assertEquals(listOf("https://audio.example/two"), player.starts.map { it.first })
            assertEquals("two", controller.state.value.current?.id)
        } finally { controller.shutdown() }
    }

    @Test fun failedSourceWhilePausedIsRefreshedBeforeTheFirstResumeAttempt() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            player.events.emit(PlayerEvent.TimeChanged(61_000))
            runCurrent()
            controller.togglePlayPause()
            player.events.emit(PlayerEvent.Failed("HTTP_403"))
            runCurrent()
            assertEquals(PlaybackStatus.PAUSED, controller.state.value.status)
            assertEquals(1, player.starts.size)
            assertEquals(1, resolver.invalidations)
            controller.togglePlayPause()
            runCurrent()
            assertEquals("https://audio.example/one?fresh=1", player.starts.last().first)
            assertEquals(61_000L, player.starts.last().second)
        } finally { controller.shutdown() }
    }

    @Test fun selectingAnotherCardStopsOldAudioAndStartsTheSelectionAutomatically() = runTest {
        val player = FakePlayer()
        val resolver = FakeResolver()
        val controller = controller(backgroundScope, player, resolver)
        try {
            controller.playTrack(track("one"))
            runCurrent()
            player.events.emit(PlayerEvent.Playing)
            runCurrent()
            resolver.pending = CompletableDeferred()
            controller.playTracks(listOf(track("one"), track("two")), 1)
            runCurrent()
            assertEquals("two", controller.state.value.current?.id)
            assertNull("Old audio must stop while the selected source resolves", player.playingUrl)
            resolver.pending!!.complete(Unit)
            runCurrent()
            assertEquals("https://audio.example/two", player.playingUrl)
            assertEquals(0L, player.starts.last().second)
        } finally { controller.shutdown() }
    }

    @Test fun restoredSessionWarmsPlayerAndStreamBeforeTheFirstPlay() = runTest {
        val paths = AppPaths(temporary.newFolder().toPath()).prepare()
        val first = controller(backgroundScope, FakePlayer(), FakeResolver(), paths)
        try {
            first.playTrack(track("one"))
            runCurrent()
        } finally { first.shutdown() }
        val player = FakePlayer()
        val resolver = FakeResolver()
        var created = 0
        val restored = controller(backgroundScope, player, resolver, paths) { created++; player }
        try {
            restored.restoreSession()
            runCurrent()
            assertEquals(1, created)
            assertEquals(listOf("one"), resolver.resolved)
            assertTrue(player.starts.isEmpty())
            restored.togglePlayPause()
            runCurrent()
            assertEquals("https://audio.example/one", player.playingUrl)
            assertEquals(1, created)
        } finally { restored.shutdown() }
    }

    private suspend fun TestScope.listen(player: FakePlayer, seconds: Int) {
        player.events.emit(PlayerEvent.Playing)
        player.events.emit(PlayerEvent.TimeChanged(0))
        repeat(seconds) {
            advanceTimeBy(1_000)
            player.events.emit(PlayerEvent.TimeChanged(it * 1_000L))
            runCurrent()
        }
    }

    private fun TestScope.recordingSponsorBlock(requests: MutableList<String>) = SponsorBlockRepository(
        OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request().url.toString()
            throw java.io.IOException("offline")
        }.build(),
        StandardTestDispatcher(testScheduler)
    )

    private fun controller(
        scope: kotlinx.coroutines.CoroutineScope,
        player: FakePlayer,
        resolver: StreamResolver,
        paths: AppPaths = AppPaths(temporary.newFolder().toPath()).prepare(),
        findLibraryFile: suspend (Track) -> LocalMediaSource? = { null },
        preload: Boolean = false,
        crossfadeMs: Int = 0,
        findDownload: suspend (Track) -> LocalMediaSource? = { null },
        preferOnline: Boolean = false,
        highestQuality: HighQualityAudioMode? = null,
        sponsorBlock: SponsorBlockRepository? = null,
        audioVersions: AudioVersionStore? = null,
        elapsedMillis: () -> Long = { 0L },
        factory: () -> AudioPlayer = { player }
    ): PlaybackController {
        val settings = SettingsStore.create(paths).apply {
            update { it.copy(sponsorBlock = sponsorBlock != null, preloadNextTrack = preload, autoplayRadio = false, crossfadeMs = crossfadeMs, preferOnlineAudio = preferOnline) }
            highestQuality?.let { mode -> update { it.copy(highestQualityAudio = true, highQualityAudioMode = mode.storageValue) } }
        }
        return PlaybackController(scope, resolver, CatalogRepository(), settings, LibraryStore.create(paths),
            SessionStore.create(paths), sponsorBlock ?: SponsorBlockRepository(), factory, findLibraryFile, findDownload,
            audioVersions = audioVersions, elapsedMillis = elapsedMillis)
    }

    private fun chosen(song: Track) =
        AudioVersionStore.create(AppPaths(temporary.newFolder().toPath()).prepare()).apply { choose(song, "olderCopy01") }

    private fun indexedCopy(track: Track): Pair<LocalLibraryIndex, String> {
        val file = temporary.newFile("Levyra music.wav").toPath()
        val local = LocalTrack(id = "scanned", path = file.toString(), title = track.title, artist = track.artist, durationMs = track.durationMs)
        return LocalLibraryIndex.of(listOf(local)) to file.toUri().toASCIIString()
    }

    private val savedCopy = LocalMediaSource("file:///downloads/one.flac", "FLAC")

    private fun track(id: String) = Track(id, id, "Artist", videoUrl = Track.watchUrlOf(id), durationMs = 200_000)

    private class DelayedDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var holdNext = false
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (holdNext) holdNext = false else delegate.dispatch(context, block)
        }
    }

    private class FakeResolver : StreamResolver {
        var invalidations = 0
        var pending: CompletableDeferred<Unit>? = null
        var failure: Exception? = null
        var label = "AAC"
        var durationMs: Long? = null
        var providerTrackId = ""
        var chosenVideoId = ""
        val resolved = mutableListOf<String>()
        override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
            resolved += track.id
            pending?.await()
            failure?.let { throw it }
            val suffix = if (invalidations == 0) "" else "?fresh=$invalidations"
            return ResolvedAudio("https://audio.example/${track.id}$suffix", label, 0, durationMs ?: track.durationMs, "", track.title, track.artist,
                sourceIdentity = if (track.id == providerTrackId) "provider:${track.id}" else "", chosenVideoId = chosenVideoId)
        }
        override fun invalidate(track: Track) { invalidations++ }
    }

    private class FakePlayer(private val companion: FakePlayer? = null) : AudioPlayer {
        override val events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 32)
        val starts = mutableListOf<Pair<String, Long>>()
        var playingUrl: String? = null
        var preparedUrl: String? = null
        var canStartPrepared = true
        var headphoneEnabled = false
        override fun play(url: String, startAtMs: Long) { starts += url to startAtMs; playingUrl = url }
        override fun prepare(url: String, startAtMs: Long): Boolean {
            preparedUrl = url
            return true
        }
        override fun startPrepared(): Boolean {
            if (!canStartPrepared) return false
            val url = preparedUrl ?: return false
            preparedUrl = null
            play(url, 0L)
            return true
        }
        override fun createCompanion(): AudioPlayer? = companion
        override fun resume() = Unit
        override fun pause() = Unit
        override fun stop() { playingUrl = null }
        override fun seekTo(positionMs: Long) = Unit
        override fun setVolume(volume: Int) = Unit
        override fun setMuted(muted: Boolean) = Unit
        override fun applyEqualizer(enabled: Boolean, preamp: Float, amps: List<Float>) = Unit
        override fun applyHeadphoneSpatialization(enabled: Boolean) { headphoneEnabled = enabled }
        override fun outputDevices() = emptyList<AudioOutputDevice>()
        override fun applyOutputDevice(deviceId: String) = Unit
        override fun setSpeed(speed: Float) = true
        override fun positionMs() = 0L
        override fun durationMs() = 200_000L
        override fun isPlaying() = playingUrl != null
        override fun close() = Unit
    }
}
