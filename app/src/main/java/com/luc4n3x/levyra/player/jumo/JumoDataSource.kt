package com.luc4n3x.levyra.player.jumo

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JUMO_MAX_SEGMENT_BYTES
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamRegistry
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamSpec
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.executeJumo
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.readJumoBounded
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request

@UnstableApi
internal class JumoDataSource(
    private val httpClient: OkHttpClient
) : BaseDataSource(true) {

    class Factory(
        private val httpClientProvider: () -> OkHttpClient
    ) : DataSource.Factory {
        constructor(httpClient: OkHttpClient) : this({ httpClient })
        override fun createDataSource(): DataSource = JumoDataSource(httpClientProvider())
    }

    private var dataSpec: DataSpec? = null
    private var streamSpec: JumoStreamSpec? = null
    private var opened = false

    private var position = 0L
    private var bytesRemaining = 0L

    private var currentSegmentIndex = -1
    private var currentBuffer: ByteArray? = null
    private var currentBufferOffset = 0

    private var scope: CoroutineScope? = null
    private var prefetchJob: Job? = null
    private val prefetchLock = Any()
    private val prefetchedSegments = HashMap<Int, ByteArray>()

    override fun open(spec: DataSpec): Long {
        transferInitializing(spec)
        val uriStr = spec.uri.toString()
        val stream = JumoStreamRegistry.getFromUri(uriStr)
            ?: throw IOException("Expired or unknown Jumo stream descriptor: $uriStr")

        dataSpec = spec
        streamSpec = stream
        opened = true

        position = spec.position
        val totalLength = stream.contentLength
        val available = (totalLength - position).coerceAtLeast(0L)
        bytesRemaining = if (spec.length != C.LENGTH_UNSET.toLong()) {
            minOf(spec.length, available)
        } else {
            available
        }

        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        synchronized(prefetchLock) {
            prefetchedSegments.clear()
        }

        seekToPosition(position)
        transferStarted(spec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining <= 0L) return C.RESULT_END_OF_INPUT

        val stream = streamSpec ?: return C.RESULT_END_OF_INPUT

        while (currentBuffer == null || currentBufferOffset >= (currentBuffer?.size ?: 0)) {
            if (!advanceToNextSegment(stream)) {
                return C.RESULT_END_OF_INPUT
            }
        }

        val buf = currentBuffer ?: return C.RESULT_END_OF_INPUT
        val availableInBuffer = buf.size - currentBufferOffset
        val bytesToRead = minOf(length.toLong(), availableInBuffer.toLong(), bytesRemaining).toInt()

        System.arraycopy(buf, currentBufferOffset, buffer, offset, bytesToRead)
        currentBufferOffset += bytesToRead
        position += bytesToRead
        bytesRemaining -= bytesToRead

        bytesTransferred(bytesToRead)
        return bytesToRead
    }

    override fun getUri(): Uri? = dataSpec?.uri

    override fun close() {
        val wasOpen = opened
        opened = false
        dataSpec = null
        streamSpec = null
        currentBuffer = null
        currentBufferOffset = 0
        currentSegmentIndex = -1

        prefetchJob?.cancel()
        prefetchJob = null
        scope?.cancel()
        scope = null

        synchronized(prefetchLock) {
            prefetchedSegments.clear()
        }

        if (wasOpen) {
            transferEnded()
        }
    }

    private fun seekToPosition(targetPosition: Long) {
        val stream = streamSpec ?: return
        val isFlac = stream.isLossless
        val headerLength = if (isFlac) stream.initInfo.header.size.toLong() else 0L

        if (isFlac && targetPosition < headerLength) {
            currentSegmentIndex = -1
            currentBuffer = stream.initInfo.header
            currentBufferOffset = targetPosition.toInt()
            triggerPrefetch(0)
            return
        }

        var accumulated = headerLength
        val table = stream.initInfo.table
        var foundSegment = -1
        var offsetInSegment = 0L

        for ((idx, entry) in table.withIndex()) {
            val nextAccumulated = accumulated + entry.byteLength
            if (targetPosition < nextAccumulated || idx == table.lastIndex) {
                foundSegment = idx
                offsetInSegment = (targetPosition - accumulated).coerceAtLeast(0L)
                break
            }
            accumulated = nextAccumulated
        }

        if (foundSegment >= 0 && foundSegment < table.size) {
            currentSegmentIndex = foundSegment
            val segmentBytes = fetchAndDecryptSegmentSynchronously(stream, foundSegment)
            currentBuffer = segmentBytes
            currentBufferOffset = offsetInSegment.toInt().coerceAtMost(segmentBytes.size)
            triggerPrefetch(foundSegment + 1)
        } else {
            currentBuffer = null
            currentBufferOffset = 0
        }
    }

    private fun advanceToNextSegment(stream: JumoStreamSpec): Boolean {
        val nextSegment = currentSegmentIndex + 1
        if (nextSegment >= stream.segmentCount) {
            return false
        }

        val decrypted = getOrFetchSegment(stream, nextSegment)
        currentSegmentIndex = nextSegment
        currentBuffer = decrypted
        currentBufferOffset = 0

        triggerPrefetch(nextSegment + 1)
        return true
    }

    private fun getOrFetchSegment(stream: JumoStreamSpec, index: Int): ByteArray {
        synchronized(prefetchLock) {
            val prefetched = prefetchedSegments.remove(index)
            if (prefetched != null) {
                return prefetched
            }
        }
        return fetchAndDecryptSegmentSynchronously(stream, index)
    }

    private fun segmentRequest(stream: JumoStreamSpec, index: Int): Request =
        Request.Builder()
            .url(stream.segmentUrl(index + 1))
            .get()
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36")
            .build()

    private fun fetchAndDecryptSegmentSynchronously(stream: JumoStreamSpec, index: Int): ByteArray {
        val rawSegment = httpClient.newCall(segmentRequest(stream, index)).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Jumo CDN segment ${index + 1} failed: HTTP ${response.code}")
            }
            response.body.readJumoBounded(JUMO_MAX_SEGMENT_BYTES)
        }
        return verifyAndDecrypt(stream, index, rawSegment)
    }

    private suspend fun fetchAndDecryptSegment(stream: JumoStreamSpec, index: Int): ByteArray {
        val (code, rawSegment, _) = httpClient.executeJumo(segmentRequest(stream, index), JUMO_MAX_SEGMENT_BYTES)
        if (code !in 200..299) {
            throw IOException("Jumo CDN segment ${index + 1} failed: HTTP $code")
        }
        return verifyAndDecrypt(stream, index, rawSegment)
    }

    private fun verifyAndDecrypt(stream: JumoStreamSpec, index: Int, rawSegment: ByteArray): ByteArray {
        val layout = JumoContainer.parseSegment(rawSegment)
        val mdatBytes = (layout.mdatEnd - layout.dataStart).toLong()
        if (index < stream.initInfo.table.size && mdatBytes != stream.initInfo.table[index].byteLength) {
            throw IOException("Jumo segment ${index + 1} truncated ($mdatBytes vs ${stream.initInfo.table[index].byteLength})")
        }

        return JumoContainer.decryptSegment(rawSegment, stream.contentKey, layout)
    }

    private fun triggerPrefetch(nextIndex: Int) {
        val stream = streamSpec ?: return
        if (nextIndex >= stream.segmentCount) return

        val coroutineScope = scope ?: return
        prefetchJob?.cancel()
        prefetchJob = coroutineScope.launch {
            for (idx in nextIndex..minOf(nextIndex + PREFETCH_AHEAD_COUNT - 1, stream.segmentCount - 1)) {
                if (!isActive) break
                val alreadyPrefetched = synchronized(prefetchLock) { prefetchedSegments.containsKey(idx) }
                if (alreadyPrefetched) continue

                try {
                    val decrypted = fetchAndDecryptSegment(stream, idx)
                    if (isActive) {
                        synchronized(prefetchLock) {
                            if (prefetchedSegments.size >= MAX_PREFETCH_BUFFER) {
                                val oldest = prefetchedSegments.keys.minOrNull()
                                if (oldest != null) prefetchedSegments.remove(oldest)
                            }
                            prefetchedSegments[idx] = decrypted
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    break
                }
            }
        }
    }

    companion object {
        private const val PREFETCH_AHEAD_COUNT = 2
        private const val MAX_PREFETCH_BUFFER = 2
    }
}
