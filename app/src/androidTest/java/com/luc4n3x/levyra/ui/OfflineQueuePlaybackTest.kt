package com.luc4n3x.levyra.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.player.GentleWakeToneGenerator
import com.luc4n3x.levyra.player.PlaybackService
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import java.io.File
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineQueuePlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun tappingDownloadPlaysNextTrackOnSkipAndOnCompletion() {
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val tone = GentleWakeToneGenerator.ensureToneTrack(context, "Offline queue", "Device test")
        val source = File(checkNotNull(Uri.parse(tone.streamUrl).path))
        val files = (1..5).map { File.createTempFile("offline-queue-$it-", ".wav", context.cacheDir) }
        try {
            val downloads = files.mapIndexed { index, file ->
                source.copyTo(file, overwrite = true)
                DownloadedTrack(
                    id = index.toLong(),
                    trackId = if (index in 1..3) "offline-queue-copy" else "offline-queue-fixture-$index",
                    title = "Offline fixture ${index + 1}",
                    artist = tone.artist,
                    album = tone.album,
                    durationMs = tone.durationMs,
                    fileName = file.name,
                    uri = Uri.fromFile(file).toString(),
                    mimeType = "audio/wav",
                    embeddedMetadata = false,
                    savedAt = 0L
                )
            }
            val queue = PersistentQueueEngine.get(context)
            val initialGeneration = queue.state.value.generation
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var model: LevyraViewModel
                scenario.onActivity { activity ->
                    model = ViewModelProvider(activity)[LevyraViewModel::class.java]
                    activity.setContent {
                        val state by model.state.collectAsStateWithLifecycle()
                        LevyraTheme {
                            DownloadsFolderOverlay(
                                state.copy(downloads = downloads, downloadQueue = emptyList(), downloadBatches = emptyList()),
                                model,
                                onClose = {}
                            )
                        }
                    }
                }
                await("Playback queue did not restore") { queue.state.value.generation > initialGeneration }
                val preserved = queue.state.value
                try {
                    scenario.onActivity {
                        queue.beginTransientPlayback(preserved, emptyList(), 0)
                        queue.setRepeatMode(RepeatMode.Off)
                        queue.setShuffle(false)
                    }
                    val start = downloads[1]
                    await("Could not tap ${start.title}") {
                        val root = instrumentation.uiAutomation.rootInActiveWindow
                        var node = findTitle(root, start.title)
                        while (node != null && !node.isClickable) node = node.parent
                        node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                    }
                    awaitPlaying(start)
                    scenario.onActivity { model.seekTo(0.5f) }
                    awaitPlayer("First file did not seek") { it.currentPosition in 5_000L..12_000L }
                    scenario.onActivity { model.next() }
                    awaitPlaying(downloads[2])
                    scenario.onActivity { model.seekTo(0.98f) }
                    awaitPlaying(downloads[3])
                    scenario.onActivity { model.next() }
                    awaitPlaying(downloads[4])
                } finally {
                    scenario.onActivity {
                        model.pause()
                        queue.endTransientPlayback(preserved)
                    }
                }
            }
        } finally {
            files.forEach(File::delete)
        }
    }

    private fun findTitle(node: AccessibilityNodeInfo?, title: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.text?.contains(title) == true) return node
        return (0 until node.childCount).firstNotNullOfOrNull { findTitle(node.getChild(it), title) }
    }

    private fun awaitPlaying(download: DownloadedTrack) {
        awaitPlayer("${download.title} did not start at the beginning") { player ->
            val item = player.currentMediaItem
            player.isPlaying && player.currentPosition < 3_000L && item?.mediaId == download.trackId &&
                item.localConfiguration?.uri.toString() == download.uri
        }
    }

    private fun awaitPlayer(message: String, condition: (Player) -> Boolean) {
        await(message) {
            var playing = false
            instrumentation.runOnMainSync {
                playing = PlaybackService.activePlayer?.let(condition) == true
            }
            playing
        }
    }

    private fun await(message: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return
            SystemClock.sleep(50L)
        }
        fail(message)
    }
}
