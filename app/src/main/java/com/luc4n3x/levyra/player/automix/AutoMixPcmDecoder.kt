package com.luc4n3x.levyra.player.automix

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExperimentalAnalyzerModeFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

fun interface PcmSink {
    fun accept(interleavedStereo: FloatArray, frames: Int, sampleRate: Int, streamOffsetUs: Long)
}

@UnstableApi
private class PcmCaptureProcessor(private val sink: PcmSink) : BaseAudioProcessor() {
    private var channels = 2
    private var floatInput = false
    private var scratch = FloatArray(0)
    private var offsetUs = 0L
    private var framesSinceFlush = 0L
    private var lastOutput: ByteBuffer? = null
    private var pending = ByteArray(0)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        channels = inputAudioFormat.channelCount
        floatInput = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        offsetUs = streamMetadata.positionOffsetUs
        framesSinceFlush = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (inputBuffer !== lastOutput) capture(inputBuffer)
        val size = inputBuffer.remaining()
        if (pending.size < size) pending = ByteArray(size)
        inputBuffer.get(pending, 0, size)
        val output = replaceOutputBuffer(size)
        output.put(pending, 0, size)
        output.flip()
        lastOutput = output
    }

    private fun capture(inputBuffer: ByteBuffer) {
        val sampleBytes = if (floatInput) 4 else 2
        val frames = inputBuffer.remaining() / (sampleBytes * channels)
        if (frames > 0) {
            if (scratch.size < frames * 2) scratch = FloatArray(frames * 2)
            val start = inputBuffer.position()
            val source = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
            for (frame in 0 until frames) {
                val base = start + frame * channels * sampleBytes
                val left = sample(source, base, sampleBytes)
                val right = if (channels > 1) sample(source, base + sampleBytes, sampleBytes) else left
                scratch[frame * 2] = left
                scratch[frame * 2 + 1] = right
            }
            val rate = inputAudioFormat.sampleRate
            sink.accept(scratch, frames, rate, offsetUs + framesSinceFlush * 1_000_000L / rate)
            framesSinceFlush += frames
        }
    }

    override fun onReset() {
        lastOutput = null
    }

    private fun sample(buffer: ByteBuffer, index: Int, sampleBytes: Int): Float =
        if (sampleBytes == 4) buffer.getFloat(index) else buffer.getShort(index) / 32768f
}

@UnstableApi
class AutoMixPcmDecoder(private val context: Context, private val mediaSourceFactory: MediaSource.Factory) {
    suspend fun decode(mediaItem: MediaItem, startMs: Long, endMs: Long, sink: PcmSink) {
        val clipped = mediaItem.buildUpon()
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs.coerceAtLeast(0L))
                    .setEndPositionMs(if (endMs > startMs) endMs else C.TIME_END_OF_SOURCE)
                    .build()
            )
            .build()
        val edited = EditedMediaItem.Builder(clipped)
            .setRemoveVideo(true)
            .setEffects(Effects(listOf(PcmCaptureProcessor(sink)), emptyList()))
            .build()
        val output = File(context.cacheDir, "automix-analysis-${System.nanoTime()}.mp4")
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val assetLoader = DefaultAssetLoaderFactory(
                    context,
                    DefaultDecoderFactory.Builder(context).setEnableDecoderFallback(true).build(),
                    Clock.DEFAULT,
                    mediaSourceFactory,
                    DataSourceBitmapLoader(context)
                )
                val base = Transformer.Builder(context).setAssetLoaderFactory(assetLoader).build()
                val transformer = ExperimentalAnalyzerModeFactory.buildAnalyzer(context, base)
                transformer.addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        output.delete()
                        if (continuation.isActive) continuation.resume(Unit)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        output.delete()
                        if (continuation.isActive) continuation.resumeWithException(IOException("AutoMix decode failed", exportException))
                    }
                })
                continuation.invokeOnCancellation {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        transformer.cancel()
                        output.delete()
                    }
                }
                transformer.start(edited, output.path)
            }
        }
    }
}
