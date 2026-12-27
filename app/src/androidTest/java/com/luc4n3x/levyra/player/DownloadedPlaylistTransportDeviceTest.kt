package com.luc4n3x.levyra.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.PlaybackResolver
import com.luc4n3x.levyra.data.collections.personalCollectionTrackId
import com.luc4n3x.levyra.data.local.DownloadEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.locallibrary.PreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.isRejectedPreferredLocalStream
import com.luc4n3x.levyra.data.locallibrary.rejectPreferredLocalStream
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import com.luc4n3x.levyra.ui.i18n.LEGAL_TERMS_VERSION
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import com.luc4n3x.levyra.widget.LevyraWidgetBridge
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class DownloadedPlaylistTransportDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val preferences = LevyraPreferences(context)
    private val acceptedTerms = preferences.termsAcceptedVersion()
    private val preferredLocalAudio = preferences.preferLocalAudio()
    private val preferredOnlineAudio = preferences.preferOnlineAudio()
    private val lastTrack = preferences.lastTrack()
    private val lastPositionMs = preferences.lastPositionMs()
    private val downloads = LevyraDatabase.get(context).downloadedTracksDao()
    private val queue = PersistentQueueEngine.get(context)
    private val files = mutableListOf<File>()
    private val downloadIds = mutableListOf<Long>()
    private lateinit var savedQueue: PlaybackQueueSnapshot
    private lateinit var player: LevyraPlayer
    private lateinit var playlist: List<Track>

    @Before
    fun setUp() {
        preferences.setTermsAcceptedVersion(LEGAL_TERMS_VERSION)
        preferences.setPreferLocalAudio(false)
        preferences.setPreferOnlineAudio(false)
        runBlocking { queue.restore(emptyList(), -1, 0L) }
        savedQueue = queue.state.value
        playlist = (1..3).map { downloadedPlaylistTrack(it) }
        queue.beginTransientPlayback(savedQueue, playlist, 0)
        queue.setRepeatMode(RepeatMode.Off)
        queue.setShuffle(false)
        instrumentation.runOnMainSync { player = LevyraPlayer(context) }
        await("The player did not connect") { player.controller != null }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync {
            PlaybackService.clearPreparedQueueNext()
            player.stop()
            player.release()
        }
        queue.endTransientPlayback(savedQueue)
        runBlocking { downloadIds.forEach { downloads.deleteById(it) } }
        preferences.saveLastPlayback(lastTrack, lastPositionMs)
        preferences.setPreferLocalAudio(preferredLocalAudio)
        preferences.setPreferOnlineAudio(preferredOnlineAudio)
        preferences.setTermsAcceptedVersion(acceptedTerms)
        files.forEach(File::delete)
    }

    @Test
    fun mediaButtonsControlADownloadedPlaylist() {
        playFirstTrack()
        pressMediaButton("next")
        awaitPlayingDownload(1)
        pressMediaButton("next")
        awaitPlayingDownload(2)
        pressMediaButton("previous")
        awaitPlayingDownload(1)
        pressMediaButton("pause")
        awaitPlayer("Pause was ignored") { !it.playWhenReady }
        pressMediaButton("play")
        awaitPlayer("Play was ignored") { it.isPlaying }
    }

    @Test
    fun offlineNextReachesTheNextDownloadPastMissingTracks() {
        assumeOffline()
        queue.replaceTransient(queueWithMissingTracks(), 0)
        playFirstTrack()
        pressMediaButton("next")
        awaitPlayingDownload(1, queueIndex = 5)
    }

    @Test
    fun finishedDownloadAdvancesToTheNextOne() {
        playFirstTrack()
        finishTrack()
        awaitPlayingDownload(1)
    }

    @Test
    fun offlineFinishedDownloadAdvancesPastMissingTracks() {
        assumeOffline()
        queue.replaceTransient(queueWithMissingTracks(), 0)
        playFirstTrack()
        finishTrack()
        awaitPlayingDownload(1, queueIndex = 5)
    }

    @Test
    fun offlineFinishedDownloadAdvancesToADownloadedPersonalTrack() {
        assumeOffline()
        val personal = downloadedPlaylistTrack(4, personalCollectionTrackId("levyra-test", "4"))
        queue.replaceTransient(queueWithMissingTracks().dropLast(1) + personal, 0)
        playFirstTrack()
        finishTrack()
        awaitPlayingDownload(3, queueIndex = 5)
    }

    @Test
    fun offlineFinishedDownloadPassesAPreparedStreamWithoutCachedAudio() {
        assumeOffline()
        val tracks = queueWithMissingTracks()
        queue.replaceTransient(tracks, 0)
        playFirstTrack()
        instrumentation.runOnMainSync { prepareNext(tracks[0], tracks[1].copy(streamUrl = streamAddress())) }
        finishTrack()
        awaitPlayingDownload(1, queueIndex = 5)
    }

    @Test
    fun offlineNextPassesAPreparedStreamWithoutCachedAudio() {
        assumeOffline()
        val tracks = queueWithMissingTracks()
        queue.replaceTransient(tracks, 0)
        playFirstTrack()
        instrumentation.runOnMainSync { prepareNext(tracks[0], tracks[1].copy(streamUrl = streamAddress())) }
        pressMediaButton("next")
        awaitPlayingDownload(1, queueIndex = 5)
    }

    @Test
    fun offlineEntryWithoutAnAddressIsFoundByItsDownload() {
        val stored = playlist[1].copy(source = "Offline")
        assertTrue(runBlocking { PreferredLocalAudio.get(context).isOnDevice(stored) })
    }

    @Test
    fun offlineFinishedDownloadWaitsWhenNothingElseIsDownloaded() {
        assumeOffline()
        queue.replaceTransient(queueWithMissingTracks().dropLast(1), 0)
        playFirstTrack()
        finishTrack()
        await("The queue did not reach the missing track") { queue.state.value.currentIndex == 1 }
        SystemClock.sleep(2_000L)
        assertEquals(1, queue.state.value.currentIndex)
    }

    @Test
    fun offlineFinishedDownloadAdvancesPastMissingTracksWithTheAppOpen() {
        assumeOffline()
        val generation = queue.state.value.generation
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var model: LevyraViewModel
            scenario.onActivity { model = ViewModelProvider(it)[LevyraViewModel::class.java] }
            await("The app did not restore the queue") {
                LevyraWidgetBridge.onNext != null && queue.state.value.generation > generation
            }
            scenario.onActivity {
                queue.beginTransientPlayback(savedQueue, emptyList(), 0)
                queue.setRepeatMode(RepeatMode.Off)
                queue.setShuffle(false)
                model.playAll(queueWithMissingTracks())
            }
            awaitPlayingDownload(0)
            finishTrack()
            awaitPlayingDownload(1, queueIndex = 5)
        }
    }

    @Test
    fun offlineNextPassesAStreamAddressWithoutCachedAudio() {
        assumeOffline()
        val stream = streamAddress()
        val tracks = queueWithMissingTracks()
        val resolver = PlaybackResolver.getInstance(context)
        rememberStreamAddress(resolver, tracks[1], stream)
        try {
            assertEquals(stream, resolver.cached(tracks[1])?.streamUrl)
            queue.replaceTransient(listOf(tracks[0], tracks[1], tracks.last()), 0)
            playFirstTrack()
            pressMediaButton("next")
            awaitPlayingDownload(1, queueIndex = 2)
        } finally {
            resolver.invalidate(tracks[1])
        }
    }

    @Test
    fun offlineServiceRestartResumesTheDownload() {
        assumeOffline()
        restartService()
        awaitPlayingDownload(0)
    }

    @Test
    fun undecodableDownloadIsNotPreparedAgain() {
        assumeOffline()
        files[1].writeBytes(ByteArray(4_096) { 1 })
        playFirstTrack()
        pressMediaButton("next")
        val broken = Uri.fromFile(files[1]).toString()
        await("The broken download was not rejected") { isRejectedPreferredLocalStream(broken) }
        SystemClock.sleep(2_000L)
        awaitPlayer("The broken download was prepared again") { it.playbackState == Player.STATE_IDLE }
        pressMediaButton("next")
        awaitPlayingDownload(2)
    }

    @Test
    fun localModeDoesNotReplayARejectedDownload() = inLocalMode {
        val local = PreferredLocalAudio.get(context)
        rejectPreferredLocalStream(runBlocking { local.playableMatch(playlist[1]) }!!.streamUrl)
        playFirstTrack()
        pressMediaButton("next")
        awaitPlayingDownload(2)
    }

    @Test
    fun localModeRecoveryDoesNotReplayABrokenDownloadWithTheAppClosed() = inLocalMode {
        files[1].writeBytes(files[1].readBytes().also { it[WAV_FORMAT_OFFSET] = 0x55 })
        queue.replaceTransient(listOf(playlist[1], playlist[0], playlist[2]), 1)
        playFirstTrack(queueIndex = 1)
        val errors = AtomicInteger()
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                errors.incrementAndGet()
            }
        }
        instrumentation.runOnMainSync {
            player.release()
            PlaybackService.activePlayer!!.addListener(listener)
        }
        try {
            pressMediaButton("previous")
            await("The broken download did not fail") { errors.get() > 0 }
            SystemClock.sleep(3_000L)
            assertEquals(1, errors.get())
            pressMediaButton("next")
            awaitPlayingDownload(0, queueIndex = 1)
        } finally {
            instrumentation.runOnMainSync {
                PlaybackService.activePlayer?.run {
                    removeListener(listener)
                    pause()
                    clearMediaItems()
                }
            }
        }
    }

    @Test
    fun serviceRestartDoesNotReplayARejectedDownload() {
        val broken = runBlocking { PreferredLocalAudio.get(context).playableMatch(playlist[0]) }!!.streamUrl
        rejectPreferredLocalStream(broken)
        queue.replaceTransient(listOf(playlist[0].copy(source = "Offline", streamUrl = broken)), 0)
        restartService()
        SystemClock.sleep(2_000L)
        awaitPlayer("The rejected download was restored") { it.mediaItemCount == 0 }
    }

    @Test
    fun androidAutoPlaysTheDownloadAndKeepsRadioAvailable() {
        val library = AndroidAutoLibrary(context)
        val items = runBlocking { library.children(AndroidAutoLibrary.ID_QUEUE, 0, 10) }
        val selected = runBlocking { library.playableSelection(items, 1) }
        assertEquals(Uri.fromFile(files[1]).toString(), selected.localConfiguration?.uri.toString())
        assertTrue(queue.state.value.radioEnabled)
    }

    @Test
    fun unusableDownloadsAreNotOffered() {
        val local = PreferredLocalAudio.get(context)
        val offered = runBlocking { playlist.map { local.playableMatch(it)?.streamUrl } }
        assertEquals(files.map { Uri.fromFile(it).toString() }, offered)
        files[0].delete()
        files[1].writeBytes(ByteArray(0))
        rejectPreferredLocalStream(offered[2]!!)
        assertEquals(listOf(null, null, null), runBlocking { playlist.map { local.playableMatch(it)?.streamUrl } })
    }

    @Test
    fun offlinePlaybackKeepsTheDownloadsWhenOnlineAudioIsPreferred() {
        assumeOffline()
        preferences.setPreferOnlineAudio(true)
        playFirstTrack()
        pressMediaButton("next")
        awaitPlayingDownload(1)
        finishTrack()
        awaitPlayingDownload(2)
    }

    @Test
    fun aFailedStreamFallsBackToTheDownloadWhenOnlineAudioIsPreferred() {
        assumeOnline()
        preferences.setPreferOnlineAudio(true)
        val local = PreferredLocalAudio.get(context)
        val stream = streamAddress()
        assertEquals(null, runBlocking { local.playableMatch(playlist[1]) })
        assertEquals(stream, runBlocking { local.streamOrCopy(playlist[1]) { playlist[1].copy(streamUrl = stream) } }.streamUrl)
        val fallback = runBlocking { local.streamOrCopy(playlist[1]) { throw java.io.IOException("HTTP 403") } }
        assertEquals(Uri.fromFile(files[1]).toString(), fallback.streamUrl)
        assertEquals(fallback.streamUrl, runBlocking { local.playableMatch(playlist[1]) }?.streamUrl)
    }

    @Test
    fun aBrokenStreamContinuesFromTheDownloadWithTheAppClosed() {
        assumeOnline()
        preferences.setPreferOnlineAudio(true)
        instrumentation.runOnMainSync {
            player.play(playlist[0].copy(streamUrl = "https://127.0.0.1:9/missing.m4a"), videoMode = false, startPositionMs = 0L)
            player.release()
        }
        awaitPlayingDownload(0)
    }

    private fun restartService() {
        context.getSharedPreferences("levyra.playback.service.state", Context.MODE_PRIVATE).edit()
            .putBoolean("playbackExpected", true)
            .putLong("playbackHeartbeatAt", System.currentTimeMillis())
            .commit()
        instrumentation.runOnMainSync { activeService().onStartCommand(null, 0, 1) }
    }

    private fun inLocalMode(test: () -> Unit) {
        val localMode = LocalModePolicy.isEnabled()
        LocalModePolicy.resetForTest(true)
        try {
            test()
        } finally {
            LocalModePolicy.resetForTest(localMode)
        }
    }

    private fun activeService(): PlaybackService =
        PlaybackService::class.java.getDeclaredField("activeService").apply { isAccessible = true }.get(null) as PlaybackService

    private fun prepareNext(source: Track, resolved: Track) {
        val prepared = Class.forName("com.luc4n3x.levyra.player.PlaybackService\$PreparedQueueNext")
            .declaredConstructors.single { it.parameterCount == 5 }
            .apply { isAccessible = true }
            .newInstance(
                playbackQueueIdentity(source),
                playbackQueueIdentity(resolved),
                resolved.id,
                resolved,
                SystemClock.elapsedRealtime()
            )
        PlaybackService::class.java.getDeclaredField("preparedQueueNext").apply { isAccessible = true }.set(activeService(), prepared)
    }

    private fun streamAddress(): String {
        val expiresAt = System.currentTimeMillis() / 1_000L + 3_600L
        return "https://rr1---sn-levyra.googlevideo.com/videoplayback?expire=$expiresAt&itag=140&mime=audio%2Fmp4"
    }

    private fun rememberStreamAddress(resolver: PlaybackResolver, track: Track, stream: String) {
        val type = PlaybackResolver::class.java
        val generation = type.getDeclaredField("resolverGeneration").apply { isAccessible = true }.get(resolver) as AtomicLong
        val quality = type.getDeclaredField("selectedAudioQuality").apply { isAccessible = true }.get(resolver) as String
        type.declaredMethods.single { it.name == "store" }.apply { isAccessible = true }
            .invoke(resolver, track, track.copy(streamUrl = stream), false, quality, false, generation.get())
    }

    private fun assumeOffline() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        assumeTrue("Run this test in airplane mode", connectivity.activeNetwork == null)
    }

    private fun assumeOnline() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        assumeTrue("Run this test with a network", connectivity.activeNetwork != null)
    }

    private fun queueWithMissingTracks(): List<Track> {
        val missing = (1..4).map {
            playlist[1].copy(id = "LvyMissing$it", videoUrl = "https://www.youtube.com/watch?v=LvyMissing$it")
        }
        return playlist.take(1) + missing + playlist[1]
    }

    private fun finishTrack() =
        instrumentation.runOnMainSync { PlaybackService.activePlayer!!.seekTo(TRACK_MS - 500L) }

    private fun playFirstTrack(queueIndex: Int = 0) {
        val first = playlist.first().copy(streamUrl = Uri.fromFile(files.first()).toString(), source = "Offline")
        instrumentation.runOnMainSync { player.play(first) }
        awaitPlayingDownload(0, queueIndex)
    }

    private fun pressMediaButton(key: String) {
        val output = instrumentation.uiAutomation.executeShellCommand("cmd media_session dispatch $key")
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun awaitPlayingDownload(index: Int, queueIndex: Int = index) {
        val uri = Uri.fromFile(files[index]).toString()
        awaitPlayer("Track ${index + 1} did not play from its download") {
            it.isPlaying && it.currentMediaItem?.localConfiguration?.uri.toString() == uri
        }
        assertEquals(queueIndex, queue.state.value.currentIndex)
    }

    private fun awaitPlayer(message: String, condition: (Player) -> Boolean) =
        await(message) { PlaybackService.activePlayer?.let(condition) == true }

    private fun await(message: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            var met = false
            instrumentation.runOnMainSync { met = condition() }
            if (met) return
            SystemClock.sleep(50L)
        }
        fail(message)
    }

    private fun downloadedPlaylistTrack(number: Int, id: String = "LvyOffline$number"): Track {
        val file = silentWav()
        val track = Track(
            id = id,
            title = "Downloaded $number",
            artist = "Levyra",
            album = "",
            durationMs = TRACK_MS,
            streamUrl = "",
            videoUrl = "https://www.youtube.com/watch?v=$id",
            thumbnailUrl = "",
            largeThumbnailUrl = "",
            source = "YouTube Music",
            moodTags = emptySet(),
            energy = 0,
            vocal = 0,
            replayScore = 0,
            cacheScore = 0,
            accentStart = 0,
            accentEnd = 0
        )
        downloadIds += runBlocking {
            downloads.insert(
                DownloadEntity(
                    trackId = id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationMs = TRACK_MS,
                    fileName = file.name,
                    uri = Uri.fromFile(file).toString(),
                    mimeType = "audio/wav",
                    embeddedMetadata = false,
                    downloadPreset = "",
                    downloadQuality = "",
                    savedAt = 0L
                )
            )
        }
        return track
    }

    private fun silentWav(): File {
        val dataBytes = (SAMPLE_RATE * TRACK_MS / 1_000L).toInt() * 2
        val wav = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataBytes); put("WAVEfmt ".toByteArray())
            putInt(16); putShort(1); putShort(1); putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(dataBytes)
        }.array()
        return File.createTempFile("downloaded-", ".wav", context.cacheDir).apply { writeBytes(wav) }.also(files::add)
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val TRACK_MS = 20_000L
        const val WAV_FORMAT_OFFSET = 20
    }
}
