package com.luc4n3x.levyra.player

import android.content.ComponentName
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@UnstableApi
@RunWith(AndroidJUnit4::class)
class PlaybackCorpusTest {
    @Test
    fun allRequestedTracksStartAudio() {
        val args = InstrumentationRegistry.getArguments()
        val input = args.getString("levyraPlaybackVideoIds").orEmpty()
        assumeTrue("Supply approved YouTube video IDs to run the playback corpus", input.isNotBlank())
        val ids = input.split(',')
        require(ids.size in 1..50 && ids.distinct().size == ids.size && ids.all(videoId::matches))
        val passes = args.getString("levyraPlaybackPasses")?.toInt() ?: 1
        require(passes in 1..2 && (passes == 1 || ids.size > 1))
        val tracks = ids.mapIndexed { index, id -> corpusTrack(id, index) }
        val failures = mutableListOf<String>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val playbackSession = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val blockDigest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
        Log.i(TAG, "block_sha256=$blockDigest size=${ids.size} passes=$passes")

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val monitor = AudioStartMonitor()
            lateinit var viewModel: LevyraViewModel
            lateinit var connection: com.google.common.util.concurrent.ListenableFuture<MediaController>
            lateinit var tracking: Job
            scenario.onActivity { activity ->
                viewModel = ViewModelProvider(activity)[LevyraViewModel::class.java]
                connection = MediaController.Builder(context, playbackSession).buildAsync()
                tracking = activity.lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    PlaybackService.activePlayerFlow.collectLatest { player ->
                        if (player == null) return@collectLatest
                        player.addAnalyticsListener(monitor)
                        try {
                            awaitCancellation()
                        } finally {
                            player.removeAnalyticsListener(monitor)
                        }
                    }
                }
            }
            try {
                val controller = connection.get(15, TimeUnit.SECONDS)
                scenario.onActivity {
                    check(controller.isCommandAvailable(Player.COMMAND_GET_TRACKS))
                    check(controller.isCommandAvailable(Player.COMMAND_GET_CURRENT_MEDIA_ITEM))
                }
                repeat(passes) { pass ->
                    tracks.forEachIndexed { index, track ->
                        var startedMs = 0L
                        scenario.onActivity {
                            startedMs = SystemClock.elapsedRealtime()
                            monitor.watch(track.id, startedMs)
                            if (index == 0) viewModel.playAudioFrom(tracks, track)
                            else viewModel.playQueueTrack(track)
                        }
                        val elapsedMs = awaitAudioProgress(scenario, controller, monitor, track.id, startedMs)
                        Log.i(TAG, "pass=${pass + 1} item=${index + 1} started=${elapsedMs != null} startup_ms=${elapsedMs ?: -1}")
                        if (elapsedMs == null) failures += "${pass + 1}/${index + 1}"
                    }
                }
            } finally {
                scenario.onActivity {
                    tracking.cancel()
                    try {
                        viewModel.pause()
                    } finally {
                        MediaController.releaseFuture(connection)
                    }
                }
            }
        }
        assertTrue("No audio progress for pass/item ${failures.joinToString()}", failures.isEmpty())
    }

    private fun awaitAudioProgress(
        scenario: ActivityScenario<MainActivity>,
        controller: MediaController,
        monitor: AudioStartMonitor,
        id: String,
        startedMs: Long
    ): Long? {
        var firstPositionMs = C.TIME_UNSET
        while (SystemClock.elapsedRealtime() - startedMs < STARTUP_TIMEOUT_MS) {
            var sampleMs: Long? = null
            scenario.onActivity {
                if (controller.currentMediaItem?.mediaId == id &&
                    controller.isPlaying && controller.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO) &&
                    monitor.elapsedMs != null
                ) {
                    val positionMs = controller.currentPosition
                    if (firstPositionMs == C.TIME_UNSET || positionMs < firstPositionMs) {
                        firstPositionMs = positionMs
                    } else if (positionMs - firstPositionMs >= REQUIRED_PROGRESS_MS) {
                        sampleMs = monitor.elapsedMs
                    }
                } else {
                    firstPositionMs = C.TIME_UNSET
                }
            }
            sampleMs?.let { return it }
            SystemClock.sleep(50L)
        }
        return null
    }

    private class AudioStartMonitor : AnalyticsListener {
        private val window = Timeline.Window()
        private var expectedId = ""
        private var requestedMs = 0L
        var elapsedMs: Long? = null
            private set

        fun watch(id: String, startedMs: Long) {
            expectedId = id
            requestedMs = startedMs
            elapsedMs = null
        }

        override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
            if (elapsedMs != null || eventTime.realtimeMs < requestedMs ||
                eventTime.windowIndex !in 0 until eventTime.timeline.windowCount
            ) return
            if (eventTime.timeline.getWindow(eventTime.windowIndex, window).mediaItem.mediaId == expectedId) {
                elapsedMs = eventTime.realtimeMs - requestedMs
            }
        }
    }

    private fun corpusTrack(id: String, index: Int) = Track(
        id = id,
        title = "Playback corpus item ${index + 1}",
        artist = "",
        album = "",
        durationMs = 0L,
        streamUrl = "",
        videoUrl = "https://www.youtube.com/watch?v=$id",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "Shared with Levyra",
        moodTags = emptySet(),
        energy = 50,
        vocal = 50,
        replayScore = 80,
        cacheScore = 60,
        accentStart = 0,
        accentEnd = 0
    )

    private companion object {
        const val TAG = "LevyraPlaybackAB"
        const val STARTUP_TIMEOUT_MS = 30_000L
        const val REQUIRED_PROGRESS_MS = 250L
        val videoId = Regex("[A-Za-z0-9_-]{11}")
    }
}
