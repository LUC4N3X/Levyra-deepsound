package com.luc4n3x.levyra.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class HeadphonePlaybackDeviceTest {
    @Test
    fun localMonoAndStereoReachAudioSinkWithEffectOffAndOnAndStayPaused() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        for (channels in 1..2) for (enabled in listOf(false, true)) {
            val file = File.createTempFile("headphone-", ".wav", context.cacheDir)
            file.writeBytes(wav(channels))
            val started = CountDownLatch(1)
            val error = AtomicReference<PlaybackException?>()
            val player = AtomicReference<ExoPlayer>()
            try {
                instrumentation.runOnMainSync {
                    val renderers = object : DefaultRenderersFactory(context) {
                        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                            DefaultAudioSink.Builder(context).setEnableFloatOutput(false)
                                .setAudioProcessors(arrayOf(HeadphoneAudioProcessor().apply { this.enabled = enabled })).build()
                    }
                    player.set(ExoPlayer.Builder(context, renderers).build().apply {
                        addAnalyticsListener(object : AnalyticsListener {
                            override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
                                started.countDown()
                            }
                        })
                        addListener(object : Player.Listener {
                            override fun onPlayerError(failure: PlaybackException) {
                                error.set(failure)
                                started.countDown()
                            }
                        })
                        setMediaItem(MediaItem.fromUri(file.toURI().toString()))
                        prepare()
                        play()
                    })
                }
                assertTrue("Audio sink did not advance: channels=$channels enabled=$enabled", started.await(15, TimeUnit.SECONDS))
                assertNull(error.get())
                instrumentation.runOnMainSync { player.get().pause() }
                Thread.sleep(200)
                instrumentation.runOnMainSync { assertFalse(player.get().playWhenReady) }
            } finally {
                instrumentation.runOnMainSync { player.get()?.release() }
                file.delete()
            }
        }
    }

    private fun wav(channels: Int): ByteArray {
        val frames = 48_000 * 2
        val dataBytes = frames * channels * 2
        return ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataBytes); put("WAVEfmt ".toByteArray())
            putInt(16); putShort(1); putShort(channels.toShort()); putInt(48_000)
            putInt(48_000 * channels * 2); putShort((channels * 2).toShort()); putShort(16)
            put("data".toByteArray()); putInt(dataBytes)
            repeat(frames) { index ->
                val sample = (sin(2 * PI * 440 * index / 48_000) * 2_000).toInt().toShort()
                repeat(channels) { putShort(sample) }
            }
        }.array()
    }
}
