package com.luc4n3x.levyra.player

import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.session.SessionCommand
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.ui.i18n.LEGAL_TERMS_VERSION
import com.luc4n3x.levyra.widget.LevyraWidgetBridge
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class RepeatTrackPlaybackDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val preferences = LevyraPreferences(context)
    private val acceptedTerms = preferences.termsAcceptedVersion()
    private val files = mutableListOf<File>()
    private val queue = PersistentQueueEngine.get(context)
    private lateinit var savedQueue: PlaybackQueueSnapshot
    private lateinit var player: LevyraPlayer

    @Before
    fun setUp() {
        preferences.setTermsAcceptedVersion(LEGAL_TERMS_VERSION)
        runBlocking { queue.restore(emptyList(), -1, 0L) }
        savedQueue = queue.state.value
        queue.setRepeatMode(RepeatMode.Off)
        instrumentation.runOnMainSync { player = LevyraPlayer(context) }
        assertEventually("connected", true) { player.controller != null }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync {
            LevyraWidgetBridge.clear()
            player.stop()
            player.release()
        }
        queue.endTransientPlayback(savedQueue)
        preferences.setTermsAcceptedVersion(acceptedTerms)
        files.forEach(File::delete)
    }

    @Test
    fun finishedTrackPlaysAgainFromTheStart() {
        val track = track(durationMs = TRACK_MS)
        assertReplaysInFull(first = track, repeated = track)
    }

    @Test
    fun finishedTrackWithRenewedStreamPlaysAgainFromTheStart() {
        val first = track(durationMs = TRACK_MS * 2)
        assertReplaysInFull(first, repeated = first.copy(streamUrl = wavUri()))
    }

    @Test
    fun playerFollowsTheRepeatModeOfTheQueue() {
        instrumentation.runOnMainSync { player.play(track(durationMs = TRACK_MS)) }
        queue.setRepeatMode(RepeatMode.One)
        assertPlayerRepeatMode(Player.REPEAT_MODE_ONE)
        queue.beginTransientPlayback(queue.state.value, listOf(track(durationMs = TRACK_MS)), 0)
        assertPlayerRepeatMode(Player.REPEAT_MODE_OFF)
        instrumentation.runOnMainSync { PlaybackService.activePlayer?.repeatMode = Player.REPEAT_MODE_ONE }
        assertPlayerRepeatMode(Player.REPEAT_MODE_ONE)
        instrumentation.runOnMainSync {
            val repeatOff = SessionCommand(SystemMediaCommand.SetRepeatOff.customAction, Bundle.EMPTY)
            player.controller!!.sendCustomCommand(repeatOff, Bundle.EMPTY)
        }
        assertPlayerRepeatMode(Player.REPEAT_MODE_OFF)
    }

    @Test
    fun snoozedAlarmStopsRepeating() {
        instrumentation.runOnMainSync { player.play(track(durationMs = TRACK_MS)) }
        assertPlayerRepeatMode(Player.REPEAT_MODE_OFF)
        try {
            instrumentation.runOnMainSync { PlaybackService.startGentleWakePreview(GentleWakeSettings()) }
            assertPlayerRepeatMode(Player.REPEAT_MODE_ONE)
            instrumentation.runOnMainSync { PlaybackService.snoozeGentleWakeAlarm(context) }
            assertPlayerRepeatMode(Player.REPEAT_MODE_OFF)
        } finally {
            GentleWakeScheduler.clearSnooze(context, preferences.gentleWakeSettings())
        }
    }

    private fun assertPlayerRepeatMode(expected: Int) =
        assertEventually("repeatMode", expected) { PlaybackService.activePlayer?.repeatMode }

    private fun assertEventually(name: String, expected: Any, read: () -> Any?) {
        val deadline = SystemClock.elapsedRealtime() + 5_000L
        var actual: Any? = null
        while (actual != expected && SystemClock.elapsedRealtime() < deadline) {
            instrumentation.runOnMainSync { actual = read() }
            Thread.sleep(50)
        }
        assertEquals(name, expected, actual)
    }

    private fun assertReplaysInFull(first: Track, repeated: Track) {
        val completions = LinkedBlockingQueue<Long>()
        instrumentation.runOnMainSync {
            val completed = {
                completions.add(SystemClock.elapsedRealtime())
                if (completions.size == 1) player.play(repeated)
            }
            player.onCompletion = completed
            LevyraWidgetBridge.onNext = {}
            LevyraWidgetBridge.onTrackCompleted = { if (player.claimCompletion()) completed() }
            player.play(first)
        }
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (completions.size < 2 && SystemClock.elapsedRealtime() < deadline) Thread.sleep(50)
        val firstEnd = completions.poll(0, TimeUnit.MILLISECONDS)
        val secondEnd = completions.poll(0, TimeUnit.MILLISECONDS)
        assertNotNull("The track never finished", firstEnd)
        assertNotNull("The repeated track never played to its end", secondEnd)
        val replayMs = secondEnd!! - firstEnd!!
        assertTrue("The repeated track lasted only $replayMs ms", replayMs >= TRACK_MS - 300L)
    }

    private fun track(durationMs: Long) = Track(
        id = "repeat-device-test",
        title = "Repeat",
        artist = "Levyra",
        album = "",
        durationMs = durationMs,
        streamUrl = wavUri(),
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "Offline",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )

    private fun wavUri(): String {
        val dataBytes = (SAMPLE_RATE * TRACK_MS / 1_000L).toInt() * 2
        val wav = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataBytes); put("WAVEfmt ".toByteArray())
            putInt(16); putShort(1); putShort(1); putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(dataBytes)
        }.array()
        val file = File.createTempFile("repeat-", ".wav", context.cacheDir).apply { writeBytes(wav) }
        files += file
        return file.toURI().toString()
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val TRACK_MS = 2_000L
        const val TIMEOUT_MS = 15_000L
    }
}
