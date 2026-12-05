package com.luc4n3x.levyra.player.automix

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import com.luc4n3x.levyra.automix.analysis.BeatActivationModel
import com.luc4n3x.levyra.automix.analysis.FeatureExtractor
import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import com.luc4n3x.levyra.automix.analysis.TrackAnalyzer
import com.luc4n3x.levyra.automix.analysis.WindowResult
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import timber.log.Timber

data class AutoMixAnalysisStatus(
    val analyzing: Set<String> = emptySet(),
    val completed: Int = 0,
    val failed: Int = 0,
    val neuralRuns: Int = 0
)

@UnstableApi
class AutoMixAnalysisRepository(
    context: Context,
    private val decoder: AutoMixPcmDecoder,
    private val scope: CoroutineScope,
    private val modelProvider: () -> BeatActivationModel?
) {
    private val appContext = context.applicationContext
    private val inFlight = ConcurrentHashMap<String, Deferred<TrackAnalysis?>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val worker = Dispatchers.Default.limitedParallelism(1)

    private fun updateStatus(transform: (AutoMixAnalysisStatus) -> AutoMixAnalysisStatus) =
        AutoMixMonitor.update { it.copy(analysisStatus = transform(it.analysisStatus)) }

    fun cached(key: String): TrackAnalysis? = AutoMixAnalysisStore.get(appContext, key)

    fun retain(keys: Set<String>) {
        inFlight.forEach { (key, job) ->
            if (key !in keys) {
                job.cancel()
                inFlight.remove(key, job)
            }
        }
    }

    fun request(key: String, mediaItem: MediaItem, durationMs: Long): Deferred<TrackAnalysis?> {
        cached(key)?.takeIf { it.neural || modelProvider() == null }?.let { return CompletableDeferred(it) }
        return checkNotNull(inFlight.compute(key) { _, existing ->
            existing?.takeUnless { it.isCancelled } ?: scope.async(worker) {
                try {
                    updateStatus { it.copy(analyzing = it.analyzing + key) }
                    analyze(key, mediaItem, durationMs)?.also { analysis ->
                        AutoMixAnalysisStore.put(appContext, analysis)
                        updateStatus { it.copy(completed = it.completed + 1, neuralRuns = it.neuralRuns + if (analysis.neural) 1 else 0) }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Timber.w(error, "AutoMix analysis failed")
                    updateStatus { it.copy(failed = it.failed + 1) }
                    null
                } finally {
                    updateStatus { it.copy(analyzing = it.analyzing - key) }
                    inFlight.remove(key, coroutineContext.job)
                }
            }
        })
    }

    private suspend fun analyze(key: String, mediaItem: MediaItem, durationMs: Long): TrackAnalysis? {
        if (durationMs < MIN_DURATION_MS) return null
        val model = modelProvider()
        val headEnd = (TrackAnalyzer.HEAD_SECONDS * 1000).toLong()
        val tailLength = (TrackAnalyzer.TAIL_SECONDS * 1000).toLong()
        val head: WindowResult?
        val tail: WindowResult?
        if (durationMs <= headEnd + tailLength + SINGLE_PASS_SLACK_MS) {
            val whole = window(mediaItem, 0L, durationMs, model) ?: return null
            head = whole
            tail = whole
        } else {
            head = window(mediaItem, 0L, headEnd, model)
            tail = window(mediaItem, durationMs - tailLength, durationMs, model)
        }
        if (head == null && tail == null) return null
        return TrackAnalyzer.combine(key, durationMs / 1000.0, head, tail, System.currentTimeMillis())
    }

    private suspend fun window(mediaItem: MediaItem, startMs: Long, endMs: Long, model: BeatActivationModel?): WindowResult? {
        var extractor: FeatureExtractor? = null
        var firstOffsetUs = Long.MIN_VALUE
        decoder.decode(mediaItem, startMs, endMs) { samples, frames, sampleRate, streamOffsetUs ->
            val target = extractor ?: FeatureExtractor(sampleRate, 2).also { extractor = it }
            if (firstOffsetUs == Long.MIN_VALUE) firstOffsetUs = streamOffsetUs
            target.accept(samples, frames)
        }
        val features = extractor?.finish() ?: return null
        if (features.frames < MIN_FRAMES) return null
        val requested = startMs / 1000.0
        val offset = firstOffsetUs.coerceAtLeast(0L) / 1_000_000.0
        val windowStart = if (requested > 1.0 && offset >= requested - ABSOLUTE_OFFSET_TOLERANCE_S) offset else requested + offset
        Timber.d("AutoMix window requested=%.3f offset=%.3f start=%.3f frames=%d", requested, offset, windowStart, features.frames)
        return withContext(worker) { TrackAnalyzer.analyzeWindow(features, windowStart, model) }
    }

    private companion object {
        const val MIN_DURATION_MS = 30_000L
        const val SINGLE_PASS_SLACK_MS = 15_000L
        const val MIN_FRAMES = 500
        const val ABSOLUTE_OFFSET_TOLERANCE_S = 0.5
    }
}
