package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.data.hqaudio.HighQualityProviderHttpClient
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanClient
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanDownloader
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanStreamRegistry
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanStreamSpec
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JUMO_MAX_SEGMENT_BYTES
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.readJumoBounded
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

class DesktopCyanStream internal constructor(private val client: () -> OkHttpClient) {
    private val lock = Any()
    private val sessions = LinkedHashMap<String, String>()
    private var server: HttpServer? = null
    private var serverWorkers: ThreadPoolExecutor? = null
    private val prefetch = Executors.newFixedThreadPool(2) { task -> Thread(task, "levyra-cyan-prefetch").apply { isDaemon = true } }
    @Volatile
    private var cachedSegment: Triple<String, Int, ByteArray>? = null

    fun playbackUrl(cyanUrl: String): String = synchronized(lock) {
        val manifestId = CyanStreamSpec.manifestIdFromUri(cyanUrl) ?: throw IOException("Invalid Cyan stream")
        val running = server ?: start().also { server = it }
        val streamKey = sessions.entries.firstOrNull { it.value == manifestId }?.key ?: newStreamKey().also { streamKey ->
            if (sessions.size >= MAX_SESSIONS) sessions.remove(sessions.keys.first())
            sessions[streamKey] = manifestId
        }
        "http://$LOOPBACK:${running.address.port}$PATH/$streamKey"
    }

    suspend fun download(cyanUrl: String, output: Path, onProgress: (written: Long, total: Long) -> Unit) {
        val spec = CyanStreamRegistry.getFromUri(cyanUrl) ?: throw StreamSourceExpiredException()
        CyanDownloader(client()).download(spec, output.toFile(), resume = true) { onProgress(Files.size(output), spec.contentLength) }
        if (spec.isLossless) {
            try {
                DownloadedAudioValidation.requireFlac(output, spec.durationSeconds * 1000L)
            } catch (failure: Throwable) {
                Files.deleteIfExists(output)
                throw failure
            }
        }
    }

    fun close() = synchronized(lock) {
        server?.stop(0)
        server = null
        serverWorkers?.shutdownNow()
        serverWorkers = null
        prefetch.shutdownNow()
        sessions.clear()
        cachedSegment = null
    }

    private fun start(): HttpServer {
        val created = HttpServer.create(InetSocketAddress(InetAddress.getByName(LOOPBACK), 0), 16)
        val workers = ThreadPoolExecutor(4, 4, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(32),
            { task -> Thread(task, "levyra-cyan-stream").apply { isDaemon = true } }, ThreadPoolExecutor.AbortPolicy())
        created.executor = workers
        serverWorkers = workers
        created.createContext(PATH, ::handle)
        created.start()
        return created
    }

    private fun handle(exchange: HttpExchange) {
        try {
            val streamKey = exchange.requestURI.path.removePrefix("$PATH/")
            val spec = synchronized(lock) { sessions[streamKey] }?.let(CyanStreamRegistry::get)
            val method = exchange.requestMethod.uppercase(Locale.ROOT)
            when {
                spec == null || spec.segmentCount != spec.initInfo.table.size -> exchange.sendResponseHeaders(404, -1L)
                method == "GET" || method == "HEAD" -> serve(exchange, spec, method == "HEAD")
                else -> exchange.sendResponseHeaders(405, -1L)
            }
        } catch (_: IOException) {
        } catch (_: Exception) {
            runCatching { exchange.sendResponseHeaders(502, -1L) }
        } finally {
            exchange.close()
        }
    }

    private fun serve(exchange: HttpExchange, spec: CyanStreamSpec, headOnly: Boolean) {
        val total = spec.contentLength
        val rangeHeader = exchange.requestHeaders.getFirst("Range")
        val range = byteRange(rangeHeader, total)
        val headers = exchange.responseHeaders
        if (range == null) {
            headers.set("Content-Range", "bytes */$total")
            exchange.sendResponseHeaders(416, -1L)
            return
        }
        val (start, end) = range
        headers.set("Content-Type", spec.mimeType)
        headers.set("Accept-Ranges", "bytes")
        if (rangeHeader != null) headers.set("Content-Range", "bytes $start-$end/$total")
        val status = if (rangeHeader != null) 206 else 200
        if (headOnly) {
            headers.set("Content-Length", (end - start + 1).toString())
            exchange.sendResponseHeaders(status, -1L)
            return
        }
        exchange.sendResponseHeaders(status, end - start + 1)
        exchange.responseBody.use { write(spec, start, end, it) }
    }

    internal fun write(spec: CyanStreamSpec, start: Long, end: Long, out: OutputStream) {
        val header = if (spec.isLossless) spec.initInfo.header else ByteArray(0)
        var position = start
        if (position < header.size) {
            val stop = minOf(end + 1, header.size.toLong())
            out.write(header, position.toInt(), (stop - position).toInt())
            position = stop
        }
        val table = spec.initInfo.table
        var segmentStart = header.size.toLong()
        var pending: Future<ByteArray>? = null
        try {
            for ((index, entry) in table.withIndex()) {
                if (position > end) break
                val segmentEnd = segmentStart + entry.byteLength
                if (position < segmentEnd) {
                    val bytes = pending?.let(::await) ?: segment(spec, index)
                    pending = if (index + 1 < table.size && segmentEnd <= end) {
                        prefetch.submit<ByteArray> { segment(spec, index + 1) }
                    } else {
                        null
                    }
                    val from = (position - segmentStart).toInt()
                    val to = (minOf(end + 1, segmentEnd) - segmentStart).toInt()
                    out.write(bytes, from, to - from)
                    position = segmentStart + to
                }
                segmentStart = segmentEnd
            }
        } finally {
            pending?.cancel(true)
        }
    }

    private fun await(future: Future<ByteArray>): ByteArray = try {
        future.get()
    } catch (failure: ExecutionException) {
        throw failure.cause as? IOException ?: IOException(failure.cause)
    }

    private fun segment(spec: CyanStreamSpec, index: Int): ByteArray {
        cachedSegment?.takeIf { it.first == spec.manifestId && it.second == index }?.let { return it.third }
        val request = Request.Builder()
            .url(spec.cdnUrl)
            .header("Range", "bytes=${spec.segmentRange(index)}")
            .header("Referer", "${CyanClient.ORIGIN}/")
            .header("User-Agent", USER_AGENT)
            .build()
        val raw = client().newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Cyan segment ${index + 1} HTTP ${response.code}")
            response.body.readJumoBounded(JUMO_MAX_SEGMENT_BYTES)
        }
        val info = CyanContainer.parseSegmentInfo(raw)
        val decrypted = CyanContainer.decryptSegment(raw, spec.contentKey, info)
        if (decrypted.size.toLong() != spec.initInfo.table[index].byteLength) {
            throw IOException("Cyan segment ${index + 1} length mismatch")
        }
        cachedSegment = Triple(spec.manifestId, index, decrypted)
        return decrypted
    }

    private fun newStreamKey(): String = ByteArray(18).also(random::nextBytes).let {
        Base64.getUrlEncoder().withoutPadding().encodeToString(it)
    }

    companion object {
        private const val LOOPBACK = "127.0.0.1"
        private const val PATH = "/cyan"
        private const val MAX_SESSIONS = 64
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36"
        private val random = SecureRandom()
        val shared = DesktopCyanStream(HighQualityProviderHttpClient::downloadClient)

        fun isCyanUrl(url: String): Boolean = CyanStreamSpec.isCyanUri(url)

        internal fun byteRange(header: String?, total: Long): Pair<Long, Long>? {
            if (total <= 0L) return null
            if (header == null) return 0L to total - 1
            val match = Regex("""bytes=(\d*)-(\d*)""").matchEntire(header.trim()) ?: return null
            val (first, last) = match.destructured
            val range = when {
                first.isEmpty() && last.isEmpty() -> return null
                first.isEmpty() -> (total - (last.toLongOrNull() ?: return null)).coerceAtLeast(0L) to total - 1
                else -> (first.toLongOrNull() ?: return null) to (last.toLongOrNull()?.coerceAtMost(total - 1) ?: (total - 1))
            }
            return range.takeIf { it.first <= it.second && it.first < total }
        }
    }
}