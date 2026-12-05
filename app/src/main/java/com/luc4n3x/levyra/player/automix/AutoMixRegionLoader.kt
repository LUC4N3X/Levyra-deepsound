package com.luc4n3x.levyra.player.automix

import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import com.luc4n3x.levyra.automix.dsp.resampleInterleaved
import com.luc4n3x.levyra.automix.render.PcmRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@UnstableApi
class AutoMixRegionLoader(private val decoder: AutoMixPcmDecoder) {
    suspend fun load(mediaItem: MediaItem, startSeconds: Double, endSeconds: Double, outputRate: Int, gain: Float, maxSeconds: Double): PcmRegion? {
        val boundedEnd = minOf(endSeconds, startSeconds + maxSeconds)
        var samples = ShortArray(0)
        var frames = 0
        var sourceRate = 0
        var firstOffsetUs = Long.MIN_VALUE
        val scale = gain.coerceIn(0f, 4f) * 32767f
        decoder.decode(mediaItem, (startSeconds * 1000).toLong(), (boundedEnd * 1000).toLong()) { input, count, rate, streamOffsetUs ->
            if (sourceRate == 0) sourceRate = rate
            if (firstOffsetUs == Long.MIN_VALUE) firstOffsetUs = streamOffsetUs
            val limit = ((maxSeconds + 1.0) * rate).toInt()
            val accepted = minOf(count, limit - frames)
            if (accepted <= 0) return@decode
            if (samples.size < (frames + accepted) * 2) {
                samples = samples.copyOf(maxOf((frames + accepted) * 2, samples.size * 3 / 2 + 8192).coerceAtMost(limit * 2))
            }
            for (index in 0 until accepted * 2) {
                samples[frames * 2 + index] = (input[index] * scale).toInt().coerceIn(-32768, 32767).toShort()
            }
            frames += accepted
        }
        if (frames == 0 || sourceRate == 0) return null
        val offset = firstOffsetUs.coerceAtLeast(0L) / 1_000_000.0
        val actualStart = if (startSeconds > 1.0 && offset >= startSeconds - 0.5) offset else startSeconds + offset
        val output = withContext(Dispatchers.Default) {
            if (sourceRate == outputRate) samples.copyOf(frames * 2) else resampleInterleaved(samples, frames, 2, sourceRate, outputRate)
        }
        return PcmRegion(output, output.size / 2, outputRate, actualStart)
    }
}
