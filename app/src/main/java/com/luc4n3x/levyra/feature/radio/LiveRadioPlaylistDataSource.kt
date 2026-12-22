package com.luc4n3x.levyra.feature.radio

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.net.URI
import java.util.Locale

internal const val LIVE_RADIO_PLAYLIST_MAX_BYTES = 64 * 1024
internal const val LIVE_RADIO_PLAYLIST_MAX_DEPTH = 3
internal const val LIVE_RADIO_SNIFF_BYTES = 64

private val liveRadioPlaylistContentTypes = setOf(
    "audio/x-scpls",
    "audio/scpls",
    "application/pls+xml",
    "audio/x-mpegurl",
    "audio/mpegurl",
    "application/x-mpegurl"
)

internal class LiveRadioHlsManifestException(val manifestUrl: String) : IOException("Live radio stream is an HLS manifest")

internal fun isLiveRadioHlsResponse(url: String, contentType: String?): Boolean {
    val path = runCatching { URI(url.trim()).path }.getOrNull().orEmpty()
    return path.endsWith(".m3u8", ignoreCase = true) ||
        contentType?.substringBefore(';')?.trim().equals("application/vnd.apple.mpegurl", ignoreCase = true)
}

internal fun isHlsManifest(body: String): Boolean = body.contains("#EXT-X-", ignoreCase = true)

internal fun liveRadioHlsManifestUrl(error: Throwable): String? =
    generateSequence(error) { it.cause }.filterIsInstance<LiveRadioHlsManifestException>().firstOrNull()?.manifestUrl

private val liveRadioPlaylistKeyValue = Regex("""^([A-Za-z]+)\d*\s*=\s*(.*)$""")

internal fun isResolvableRadioPlaylistUrl(value: String): Boolean {
    val path = runCatching { URI(value.trim()).path }.getOrNull().orEmpty().lowercase(Locale.ROOT)
    return path.endsWith(".pls") || path.endsWith(".m3u")
}

internal fun isLiveRadioPlaylistResponse(url: String, contentType: String?): Boolean {
    val path = runCatching { URI(url.trim()).path }.getOrNull().orEmpty().lowercase(Locale.ROOT)
    if (path.endsWith(".m3u8")) return false
    val type = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (type in liveRadioPlaylistContentTypes) return true
    if (type.startsWith("audio/") || type.startsWith("video/") || type == "application/ogg") return false
    return isResolvableRadioPlaylistUrl(url)
}

internal fun liveRadioPlaylistStreamUrl(body: String, baseUrl: String): String? {
    if (isHlsManifest(body)) return null
    val base = runCatching { URI(baseUrl.trim()) }.getOrNull() ?: return null
    return body.lineSequence()
        .map { it.trim().removePrefix("\uFEFF") }
        .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("[") }
        .mapNotNull { line ->
            val entry = liveRadioPlaylistKeyValue.matchEntire(line)
            when {
                entry == null -> line
                entry.groupValues[1].equals("file", ignoreCase = true) -> entry.groupValues[2].trim()
                else -> null
            }
        }
        .mapNotNull { candidate -> runCatching { base.resolve(candidate).toString() }.getOrNull() }
        .firstOrNull { it != baseUrl && RadioUrlPolicy.isAllowed(it) }
}

internal fun isGenericLiveRadioType(contentType: String?): Boolean {
    val type = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return type.isEmpty() || type == "application/octet-stream" || type == "binary/octet-stream" || type == "text/plain"
}

internal fun looksLikeLiveRadioPlaylist(prefix: ByteArray): Boolean {
    val text = String(prefix, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
    return text.startsWith("#EXTM3U", ignoreCase = true) || text.startsWith("[playlist]", ignoreCase = true)
}

internal class LiveRadioPrefixReader(private val upstream: (ByteArray, Int, Int) -> Int) {
    private var prefix = ByteArray(0)
    private var position = 0

    fun peek(count: Int): ByteArray {
        val buffer = ByteArray(count)
        var total = 0
        while (total < count) {
            val read = upstream(buffer, total, count - total)
            if (read == C.RESULT_END_OF_INPUT) break
            total += read
        }
        prefix = buffer.copyOf(total)
        position = 0
        return prefix
    }

    fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (position >= prefix.size || length == 0) return upstream(buffer, offset, length)
        val count = minOf(length, prefix.size - position)
        System.arraycopy(prefix, position, buffer, offset, count)
        position += count
        return count
    }

    fun clear() {
        prefix = ByteArray(0)
        position = 0
    }
}

@UnstableApi
internal class LiveRadioPlaylistDataSource(private val upstream: DataSource) : DataSource {

    class Factory(private val upstreamFactory: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource = LiveRadioPlaylistDataSource(upstreamFactory.createDataSource())
    }

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    private val reader = LiveRadioPrefixReader { buffer, offset, length -> upstream.read(buffer, offset, length) }

    override fun open(dataSpec: DataSpec): Long {
        reader.clear()
        if (dataSpec.position != 0L) return upstream.open(dataSpec)
        var spec = dataSpec
        repeat(LIVE_RADIO_PLAYLIST_MAX_DEPTH) {
            val length = upstream.open(spec)
            val url = upstream.uri?.toString() ?: spec.uri.toString()
            val contentType = contentTypeOf(upstream.responseHeaders)
            if (isLiveRadioHlsResponse(url, contentType)) {
                upstream.close()
                throw LiveRadioHlsManifestException(url)
            }
            val body = if (isLiveRadioPlaylistResponse(url, contentType)) {
                try { readBounded(ByteArray(0)) } finally { upstream.close() }
            } else {
                if (!isGenericLiveRadioType(contentType)) return length
                val prefix = reader.peek(LIVE_RADIO_SNIFF_BYTES)
                if (!looksLikeLiveRadioPlaylist(prefix)) return length
                reader.clear()
                try { readBounded(prefix) } finally { upstream.close() }
            }
            if (isHlsManifest(body)) throw LiveRadioHlsManifestException(url)
            val next = liveRadioPlaylistStreamUrl(body, url)
                ?: throw IOException("Live radio playlist has no playable entry")
            spec = spec.buildUpon()
                .setUri(Uri.parse(next))
                .setPosition(0L)
                .setLength(C.LENGTH_UNSET.toLong())
                .build()
        }
        throw IOException("Live radio playlist nesting exceeds $LIVE_RADIO_PLAYLIST_MAX_DEPTH levels")
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = reader.read(buffer, offset, length)

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        reader.clear()
        upstream.close()
    }

    private fun readBounded(initial: ByteArray): String {
        val buffer = ByteArray(LIVE_RADIO_PLAYLIST_MAX_BYTES)
        initial.copyInto(buffer)
        var total = initial.size
        while (total < buffer.size) {
            val read = upstream.read(buffer, total, buffer.size - total)
            if (read == C.RESULT_END_OF_INPUT) break
            total += read
        }
        if (total == buffer.size && upstream.read(ByteArray(1), 0, 1) != C.RESULT_END_OF_INPUT) {
            throw IOException("Live radio playlist too large")
        }
        return String(buffer, 0, total, Charsets.UTF_8)
    }

    private fun contentTypeOf(headers: Map<String, List<String>>): String? =
        headers.entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value?.firstOrNull()
}
