package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.data.hqaudio.ProviderSearchOutcome
import com.luc4n3x.levyra.data.hqaudio.ProviderStreamOutcome
import com.luc4n3x.levyra.player.jumo.JumoDataSource
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@UnstableApi
@RunWith(AndroidJUnit4::class)
class JumoLosslessLiveTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun testHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Test
    fun liveJumoSearchStreamPlayAndSeekOnMedia3() = runBlocking {
        val http = testHttpClient()
        val provider = JumoAudioProvider(http)

        // 1. Search for a standard track
        val searchOutcome = withTimeout(30_000) {
            provider.search("Daft Punk One More Time", 1)
        }
        assertTrue("Search should succeed", searchOutcome is ProviderSearchOutcome.Found)
        val candidates = (searchOutcome as ProviderSearchOutcome.Found).candidates
        assertTrue("Search should return candidates", candidates.isNotEmpty())

        val candidate = candidates.firstOrNull { it.title.contains("One More Time", ignoreCase = true) }
            ?: candidates.first()
        assertNotNull(candidate)

        // 2. Resolve stream
        val resolveOutcome = withTimeout(30_000) {
            provider.resolveStream(candidate)
        }
        assertTrue("Stream should resolve: $resolveOutcome", resolveOutcome is ProviderStreamOutcome.Resolved)
        val stream = (resolveOutcome as ProviderStreamOutcome.Resolved).stream
        assertTrue("Stream URL should use jumo scheme", stream.url.startsWith("jumo://stream"))

        // 3. Play progressive stream via ExoPlayer and JumoDataSource on Android main thread
        val error = AtomicReference<String?>()
        var ownedPlayer: ExoPlayer? = null
        lateinit var player: ExoPlayer

        val startPlayMs = SystemClock.elapsedRealtime()
        var firstAudioMs = 0L

        try {
            instrumentation.runOnMainSync {
                val jumoDataSourceFactory = JumoDataSource.Factory(http)
                val mediaSource = ProgressiveMediaSource.Factory(jumoDataSourceFactory)
                    .createMediaSource(
                        MediaItem.Builder()
                            .setUri(Uri.parse(stream.url))
                            .setMimeType(MimeTypes.AUDIO_FLAC)
                            .build()
                    )

                player = ExoPlayer.Builder(context)
                    .setLoadControl(
                        DefaultLoadControl.Builder()
                            .setBufferDurationsMs(500, 3000, 250, 500)
                            .build()
                    )
                    .build()
                    .also { ownedPlayer = it }
                    .apply {
                        volume = 0.05f
                        addListener(object : Player.Listener {
                            override fun onPlayerError(failure: PlaybackException) {
                                error.set("${failure.errorCodeName}: ${failure.message}")
                            }
                        })
                        setMediaSource(mediaSource)
                        prepare()
                        play()
                    }
            }

            // Wait for playback to begin and advance
            val deadline = SystemClock.elapsedRealtime() + 45_000
            var position = 0L
            var playing = false
            var mime = ""

            while (SystemClock.elapsedRealtime() < deadline && position < 2_000 && error.get() == null) {
                instrumentation.runOnMainSync {
                    position = player.currentPosition
                    playing = player.isPlaying
                    mime = player.audioFormat?.sampleMimeType.orEmpty()
                    if (playing && firstAudioMs == 0L) {
                        firstAudioMs = SystemClock.elapsedRealtime() - startPlayMs
                    }
                }
                SystemClock.sleep(100)
            }

            check(error.get() == null) { "Media3 Error: ${error.get()}" }
            assertTrue("Playback should be active and advancing past 2s", position >= 2_000 && playing)
            assertEquals(MimeTypes.AUDIO_FLAC, mime)

            // 4. Test Pause
            instrumentation.runOnMainSync { player.pause() }
            SystemClock.sleep(300)
            instrumentation.runOnMainSync {
                assertTrue("Player should be paused", !player.isPlaying)
            }

            // 5. Test Seek Forward (to 30s) and Resume
            instrumentation.runOnMainSync {
                player.seekTo(30_000)
                player.play()
            }

            val seekDeadline = SystemClock.elapsedRealtime() + 20_000
            var seekResumed = false
            while (SystemClock.elapsedRealtime() < seekDeadline && !seekResumed && error.get() == null) {
                instrumentation.runOnMainSync {
                    seekResumed = player.isPlaying && player.currentPosition >= 30_500
                }
                SystemClock.sleep(100)
            }
            check(error.get() == null) { "Media3 Error after forward seek: ${error.get()}" }
            assertTrue("Player should resume playback after forward seek past 30s", seekResumed)

            // 6. Test Seek Backward (to 5s)
            instrumentation.runOnMainSync {
                player.seekTo(5_000)
            }
            SystemClock.sleep(500)
            var backwardResumed = false
            val backwardDeadline = SystemClock.elapsedRealtime() + 20_000
            while (SystemClock.elapsedRealtime() < backwardDeadline && !backwardResumed && error.get() == null) {
                instrumentation.runOnMainSync {
                    backwardResumed = player.isPlaying && player.currentPosition in 5_000..15_000
                }
                SystemClock.sleep(100)
            }
            check(error.get() == null) { "Media3 Error after backward seek: ${error.get()}" }
            assertTrue("Player should resume playback after backward seek", backwardResumed)

        } finally {
            instrumentation.runOnMainSync {
                ownedPlayer?.release()
            }
        }

        // 7. Test Download pipeline via JumoDownloader
        val spec = JumoStreamRegistry.getFromUri(stream.url)
        assertNotNull("Spec should be retrievable from registry via URI", spec)

        val downloader = JumoDownloader(http)
        val outputFile = File(context.cacheDir, "test_download_jumo_${spec!!.manifestId.replace(':', '_')}.flac")
        if (outputFile.exists()) outputFile.delete()

        try {
            var observedProgress = 0
            val downloadedFile = withTimeout(60_000) {
                downloader.download(
                    spec = spec,
                    destinationFile = outputFile
                ) { percent ->
                    observedProgress = percent
                }
            }
            assertTrue("Downloaded file should exist and match return value", downloadedFile.exists())
            assertTrue("Observed progress should advance: $observedProgress%", observedProgress > 0)
            assertTrue("Downloaded file should have positive size", outputFile.length() > 500_000)

            // Verify FLAC magic header ("fLaC")
            val magic = ByteArray(4)
            FileInputStream(outputFile).use { it.read(magic) }
            assertEquals("fLaC", String(magic, Charsets.US_ASCII))
        } finally {
            if (outputFile.exists()) outputFile.delete()
        }
    }
}
