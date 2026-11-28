package com.luc4n3x.levyra.feature.dearrow

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.awaitInternetReconnect
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal class VideoSectionMetadataController(
    private val scope: CoroutineScope,
    private val context: Context
) {
    private val reconnectMutex = Mutex()
    private val reconnectDeadlineMs = AtomicLong()
    private val repository = lazy {
        DeArrowRepository(DeArrowApi(awaitReconnect = {
            val remaining = reconnectDeadlineMs.get() - SystemClock.elapsedRealtime()
            val connectivity = context.getSystemService(ConnectivityManager::class.java)
            if (remaining > 0L) connectivity?.awaitInternetReconnect(remaining, reconnectMutex) else null
        }))
    }
    private val enhancer by lazy { VideoMetadataEnhancer(repository.value) }
    private var job: Job? = null

    fun enhance(videos: List<Track>, isCurrent: () -> Boolean, publish: (List<Track>) -> Unit) {
        if (!isCurrent()) {
            cancel()
            return
        }
        val candidates = videos.filter { DEARROW_VIDEO_ID_PATTERN.matches(it.id) }.take(MAX_VIDEOS)
        if (candidates.isEmpty()) return
        cancel()
        reconnectDeadlineMs.set(SystemClock.elapsedRealtime() + RECONNECT_WINDOW_MS)
        job = scope.launch(Dispatchers.IO) {
            val limiter = Semaphore(CONCURRENCY)
            val enhanced = candidates.map { track ->
                async { limiter.withPermit { enhancedMetadata(track) } }
            }.awaitAll().filterNotNull().associateBy(VideoMetadata::videoId)
            if (enhanced.isEmpty()) return@launch
            withContext(Dispatchers.Main.immediate) {
                if (isCurrent()) publish(videos.map { track ->
                    val metadata = enhanced[track.id] ?: return@map track
                    track.copy(
                        title = metadata.title,
                        thumbnailUrl = metadata.thumbnailUrl.ifBlank { track.thumbnailUrl },
                        largeThumbnailUrl = metadata.thumbnailUrl.ifBlank { track.largeThumbnailUrl }
                    )
                })
            }
        }
    }

    private suspend fun enhancedMetadata(track: Track): VideoMetadata? {
        val original = VideoMetadata(track.id, track.title, track.largeThumbnailUrl.ifBlank { track.thumbnailUrl })
        return enhancer.enhance(original).takeUnless { it == original }
    }

    fun cancel() {
        job?.cancel()
        job = null
        reconnectDeadlineMs.set(0)
    }

    fun close() {
        cancel()
        if (repository.isInitialized()) repository.value.close()
    }

    private companion object {
        const val MAX_VIDEOS = 30
        const val CONCURRENCY = 4
        const val RECONNECT_WINDOW_MS = 30_000L
    }
}
