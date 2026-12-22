package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.data.hqaudio.ProviderHttpResponse
import com.luc4n3x.levyra.data.hqaudio.tidal.LoudlStreams
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalDashManifest
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalNetwork
import com.luc4n3x.levyra.desktop.core.localmusic.resolveLocalFile
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

class DesktopDashRelay internal constructor(private val fetch: suspend (HttpUrl) -> ProviderHttpResponse) {
    private val path = "/dash/${UUID.randomUUID()}/"
    private var server: HttpServer? = null
    private var workers: ExecutorService? = null

    fun playbackUrl(manifestUrl: String): String {
        val source = resolveLocalFile(manifestUrl) ?: throw IOException("FLAC manifest unavailable")
        val manifest = TidalDashManifest.parse(Files.readAllBytes(source))
        if (!LoudlStreams.accepts(manifest.initialization)) return manifestUrl
        val sessionId = manifest.initialization.pathSegments[2]
        val base = "http://$LOOPBACK:${port()}$path$sessionId/"
        val relayed = manifest.copy(initialization = "${base}0".toHttpUrl(), mediaTemplate = base + TidalDashManifest.NUMBER_TOKEN)
        return Files.write(source.resolveSibling("relay-${source.fileName}"), relayed.toMpd()).toUri().toString()
    }

    @Synchronized
    fun close() {
        server?.stop(0)
        server = null
        workers?.shutdownNow()
        workers = null
    }

    @Synchronized
    private fun port(): Int = (server ?: start().also { server = it }).address.port

    private fun start(): HttpServer = HttpServer.create(InetSocketAddress(InetAddress.getByName(LOOPBACK), 0), 16).apply {
        executor = Executors.newFixedThreadPool(4) { task -> Thread(task, "levyra-dash-relay").apply { isDaemon = true } }.also { workers = it }
        createContext(path, ::handle)
        start()
    }

    private fun handle(exchange: HttpExchange) {
        try {
            val parts = exchange.requestURI.path.removePrefix(path).split('/')
            val index = parts.getOrNull(1)?.toIntOrNull()
            if (exchange.requestMethod != "GET" || parts.size != 2 || index == null) {
                exchange.sendResponseHeaders(404, -1L)
                return
            }
            val response = runBlocking { fetch(LoudlStreams.segmentUrl(parts[0], index)) }
            if (!response.isSuccessful) {
                exchange.sendResponseHeaders(response.code, -1L)
                return
            }
            exchange.responseHeaders.set("Content-Type", "audio/mp4")
            exchange.sendResponseHeaders(200, response.body.size.toLong())
            exchange.responseBody.use { it.write(response.body) }
        } catch (_: IOException) {
            runCatching { exchange.sendResponseHeaders(502, -1L) }
        } finally {
            exchange.close()
        }
    }

    companion object {
        private const val LOOPBACK = "127.0.0.1"
        val shared = DesktopDashRelay { TidalNetwork.execute(Request.Builder().url(it).build(), TidalNetwork.MAX_RESPONSE_BYTES) }
    }
}
