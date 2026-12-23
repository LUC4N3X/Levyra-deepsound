package com.luc4n3x.levyra.player

import android.net.ConnectivityManager
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.local.DownloadEntity
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.locallibrary.PreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.rejectPreferredLocalStream
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.ui.i18n.LEGAL_TERMS_VERSION
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import com.luc4n3x.levyra.widget.LevyraWidgetBridge
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
        runBlocking { queue.restore(emptyList(), -1, 0L) }
        savedQueue = queue.state.value
        playlist = (1..3).map(::downloadedPlaylistTrack)
        queue.beginTransientPlayback(savedQueue, playlist, 0)
        queue.setRepeatMode(RepeatMode.Off)
        queue.setShuffle(false)
        instrumentation.runOnMainSync { player = LevyraPlayer(context) }
        await("The player did not connect") { player.controller != null }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync {
            player.stop()
            player.release()
        }
        queue.endTransientPlayback(savedQueue)
        runBlocking { downloadIds.forEach { downloads.deleteById(it) } }
        preferences.setPreferLocalAudio(preferredLocalAudio)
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
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var model: LevyraViewModel
            scenario.onActivity { model = ViewModelProvider(it)[LevyraViewModel::class.java] }
            await("The app did not take over the queue") { LevyraWidgetBridge.onNext != null }
            scenario.onActivity { model.playAll(queueWithMissingTracks()) }
            awaitPlayingDownload(0)
            finishTrack()
            awaitPlayingDownload(1, queueIndex = 5)
        }
    }

    @Test
    fun localModeDoesNotReplayARejectedDownload() {
        val localMode = LocalModePolicy.isEnabled()
        LocalModePolicy.resetForTest(true)
        try {
            val local = PreferredLocalAudio.get(context)
            rejectPreferredLocalStream(runBlocking { local.playableMatch(playlist[1]) }!!.streamUrl)
            playFirstTrack()
            pressMediaButton("next")
            awaitPlayingDownload(2)
        } finally {
            LocalModePolicy.resetForTest(localMode)
        }
    }

    @Test
    fun androidAutoPlaysTheDownloadAndKeepsRadioAvailable() {
        val library = AndroidAutoLibrary(context)
        val items = runBlocking { library.children(AndroidAutoLibrary.ID_QUEUE, 0, 10) }
        val selected = runBlocking { library.playableSelection(items, 1) }
        assertEquals(files[1].toURI().toString(), selected.localConfiguration?.uri.toString())
        assertTrue(queue.state.value.radioEnabled)
    }

    @Test
    fun unusableDownloadsAreNotOffered() {
        val local = PreferredLocalAudio.get(context)
        val offered = runBlocking { playlist.map { local.playableMatch(it)?.streamUrl } }
        assertEquals(files.map { it.toURI().toString() }, offered)
        files[0].delete()
        files[1].writeBytes(ByteArray(0))
        rejectPreferredLocalStream(offered[2]!!)
        assertEquals(listOf(null, null, null), runBlocking { playlist.map { local.playableMatch(it)?.streamUrl } })
    }

    private fun assumeOffline() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        assumeTrue("Run this test in airplane mode", connectivity.activeNetwork == null)
    }

    private fun queueWithMissingTracks(): List<Track> {
        val missing = (1..4).map {
            playlist[1].copy(id = "LvyMissing$it", videoUrl = "https://www.youtube.com/watch?v=LvyMissing$it")
        }
        return playlist.take(1) + missing + playlist[1]
    }

    private fun finishTrack() =
        instrumentation.runOnMainSync { PlaybackService.activePlayer!!.seekTo(TRACK_MS - 500L) }

    private fun playFirstTrack() {
        val first = playlist.first().copy(streamUrl = files.first().toURI().toString(), source = "Offline")
        instrumentation.runOnMainSync { player.play(first) }
        awaitPlayingDownload(0)
    }

    private fun pressMediaButton(key: String) {
        val output = instrumentation.uiAutomation.executeShellCommand("cmd media_session dispatch $key")
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun awaitPlayingDownload(index: Int, queueIndex: Int = index) {
        val uri = files[index].toURI().toString()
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

    private fun downloadedPlaylistTrack(number: Int): Track {
        val id = "LvyOffline$number"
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
                    uri = file.toURI().toString(),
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
    }
}
