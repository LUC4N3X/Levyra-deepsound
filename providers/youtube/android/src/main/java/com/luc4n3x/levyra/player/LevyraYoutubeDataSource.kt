package com.luc4n3x.levyra.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import com.luc4n3x.levyra.data.network.YoutubeStreamClientIdentityRegistry
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

internal fun wholeFileRangeHeaders(position: Long, length: Long): Map<String, String> =
    if (position == 0L && length == C.LENGTH_UNSET.toLong()) mapOf("Range" to "bytes=0-") else emptyMap()

@UnstableApi
class LevyraYoutubeDataSource private constructor(
    private val delegate: DataSource
) : DataSource {
    private var openedSpec: DataSpec? = null
    private var activeUri: Uri? = null
    private var bytesReadSinceOpen = 0L
    private var readRetries = 0
    private var firstByteMarked = false

    companion object {
        private val requestNumber = AtomicLong(1L)
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return LevyraYoutubeDataSource(upstreamFactory.createDataSource())
        }
    }

    override fun addTransferListener(transferListener: TransferListener) {
        delegate.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        openedSpec = dataSpec
        activeUri = dataSpec.uri
        bytesReadSinceOpen = 0L
        readRetries = 0
        firstByteMarked = false
        PlaybackStartTimeline.shared.mark("ds.open@${dataSpec.position / 1024}k")
        return openDelegate(dataSpec).also { PlaybackStartTimeline.shared.mark("ds.opened") }
    }

    private fun openDelegate(dataSpec: DataSpec): Long {
        val originalUrl = dataSpec.uri.toString()
        if (!isYoutubeMediaUrl(dataSpec.uri)) return delegate.open(dataSpec)
        val headers = requestHeaders(originalUrl)
        try {
            return openWithHeaders(dataSpec, headers)
        } catch (error: IOException) {
            if (!isMediaNetworkFailure(error)) throw error
            return openOnAlternateMediaNetwork(dataSpec, headers, error)
        }
    }

    private fun openWithHeaders(dataSpec: DataSpec, headers: Map<String, String>): Long {
        val adaptedUri = appendRequestNumber(dataSpec.uri)
        val httpDelegate = delegate as? HttpDataSource
        if (httpDelegate != null) {
            httpDelegate.clearAllRequestProperties()
            headers.forEach { (name, value) -> httpDelegate.setRequestProperty(name, value) }
        }
        val rangeHeaders = if (isProgressiveGoogleVideo(dataSpec.uri)) {
            wholeFileRangeHeaders(dataSpec.position, dataSpec.length)
        } else {
            emptyMap()
        }
        val adaptedSpec = dataSpec
            .withUri(adaptedUri)
            .withAdditionalHeaders(headers.filterKeys { !it.equals("User-Agent", true) } + rangeHeaders)
        return delegate.open(adaptedSpec)
    }

    private fun openOnAlternateMediaNetwork(
        dataSpec: DataSpec,
        headers: Map<String, String>,
        failure: IOException
    ): Long {
        runCatching { delegate.close() }
        val alternates = GooglevideoMediaNetwork.alternateUrls(dataSpec.uri.toString())
        for (candidate in alternates) {
            val candidateUri = Uri.parse(candidate)
            try {
                val opened = openWithHeaders(dataSpec.withUri(candidateUri), headers)
                activeUri = candidateUri
                Timber.i("googlevideo media network failover applied")
                return opened
            } catch (retryFailure: IOException) {
                runCatching { delegate.close() }
                if (!isMediaNetworkFailure(retryFailure)) throw retryFailure
            }
        }
        throw failure
    }

    private fun isMediaNetworkFailure(error: IOException): Boolean {
        val responseCode = generateSequence(error as Throwable) { it.cause }
            .filterIsInstance<InvalidResponseCodeException>()
            .firstOrNull()
            ?.responseCode
        return GooglevideoMediaNetwork.isEndpointFailure(responseCode)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        while (true) {
            try {
                val read = delegate.read(buffer, offset, length)
                if (read > 0) {
                    bytesReadSinceOpen += read
                    if (!firstByteMarked) {
                        firstByteMarked = true
                        PlaybackStartTimeline.shared.markOnce("ds.first.byte")
                    }
                }
                return read
            } catch (error: IOException) {
                val recoverable = isRecoverableStreamEnd(error) || isTransientStreamTransportFailure(error)
                if (!recoverable || !resumeAfterStreamEnd(error)) throw error
            }
        }
    }

    private fun resumeAfterStreamEnd(failure: IOException): Boolean {
        val original = openedSpec ?: return false
        if (readRetries >= PLAYBACK_STREAM_READ_RETRIES) return false
        if (Thread.currentThread().isInterrupted) return false
        val remaining = if (original.length == C.LENGTH_UNSET.toLong()) {
            C.LENGTH_UNSET.toLong()
        } else {
            (original.length - bytesReadSinceOpen).coerceAtLeast(0L)
        }
        if (remaining == 0L) return false
        readRetries++
        val resumeSpec = original.buildUpon()
            .setUri(activeUri ?: original.uri)
            .setPosition(original.position + bytesReadSinceOpen)
            .setLength(remaining)
            .build()
        runCatching { delegate.close() }
        return try {
            openDelegate(resumeSpec)
            Timber.i(
                "stream read resumed attempt=%d offset=%d reason=%s",
                readRetries,
                resumeSpec.position,
                failure.cause?.javaClass?.simpleName ?: failure.javaClass.simpleName
            )
            true
        } catch (retryFailure: IOException) {
            Timber.d(retryFailure, "stream resume failed")
            false
        }
    }

    override fun getUri(): Uri? = delegate.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    override fun close() {
        openedSpec = null
        activeUri = null
        bytesReadSinceOpen = 0L
        readRetries = 0
        delegate.close()
    }

    private fun appendRequestNumber(uri: Uri): Uri {
        if (!isProgressiveGoogleVideo(uri)) return uri
        if (!uri.getQueryParameter("rn").isNullOrBlank()) return uri
        return uri.buildUpon()
            .appendQueryParameter("rn", requestNumber.getAndIncrement().toString())
            .build()
    }

    private fun requestHeaders(url: String): Map<String, String> {
        YoutubeStreamClientIdentityRegistry.find(url)?.let { return it.mediaRequestHeaders() }
        val userAgent = when {
            runCatching { YoutubeParsingHelper.isIosStreamingUrl(url) }.getOrDefault(false) -> YoutubeParsingHelper.getIosUserAgent(null)
            runCatching { YoutubeParsingHelper.isAndroidStreamingUrl(url) }.getOrDefault(false) -> YoutubeParsingHelper.getAndroidUserAgent(null)
            else -> "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Mobile Safari/537.36"
        }
        val web = runCatching { YoutubeParsingHelper.isWebStreamingUrl(url) }.getOrDefault(false)
        val embedded = runCatching { YoutubeParsingHelper.isTvHtml5SimplyEmbeddedPlayerStreamingUrl(url) }.getOrDefault(false)
        return linkedMapOf(
            "User-Agent" to userAgent,
            "Accept" to "*/*",
            "Accept-Encoding" to "identity"
        ).apply {
            if (web || embedded) {
                put("Origin", "https://www.youtube.com")
                put("Referer", if (embedded) "https://www.youtube.com/embed/" else "https://www.youtube.com/")
                put("Sec-Fetch-Dest", "empty")
                put("Sec-Fetch-Mode", "cors")
                put("Sec-Fetch-Site", "cross-site")
            }
        }
    }

    private fun isYoutubeMediaUrl(uri: Uri): Boolean {
        val host = uri.host.orEmpty().lowercase()
        return host.endsWith("googlevideo.com") ||
            host.endsWith("youtube.com") ||
            host.endsWith("youtube-nocookie.com") ||
            host.endsWith("ytimg.com")
    }

    private fun isProgressiveGoogleVideo(uri: Uri): Boolean {
        val host = uri.host.orEmpty().lowercase()
        val path = uri.path.orEmpty().lowercase()
        if (!host.endsWith("googlevideo.com")) return false
        if (!path.contains("videoplayback")) return false
        if (uri.getQueryParameter("sq") != null) return false
        if (path.endsWith(".m3u8") || path.endsWith(".mpd")) return false
        return true
    }
}
