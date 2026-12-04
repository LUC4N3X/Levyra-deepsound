package com.luc4n3x.levyra.data

import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.data.network.YoutubeStreamClientIdentityRegistry
import com.luc4n3x.levyra.domain.PlaybackDeliveryMethod
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.data.network.LevyraNetworkConfiguration
import com.luc4n3x.levyra.domain.LevyraProxyMode
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val PROBE_LIMIT_BYTES = 65_536

@RunWith(AndroidJUnit4::class)
class YoutubeEngineBenchmark {
    private var benchmarkProxy: Proxy? = null
    private var coldOnly = false
    private var ids = listOf(
        "fJ9rUzIMcZQ", "kJQP7kiw5Fk", "hTWKbfoikeg", "YQHsXMglC9A",
        "09R8_2nJtjg", "RgKAFK5djSk", "JGwWNGJdvx8", "OPf0YbXqDm0",
        "60ItHLz5WEA", "CevxZvSJLk8", "lp-EO5I60KA", "2Vv-BfVoq4g"
    )

    @Test
    fun resolveAndVerifyFirstByte() = runBlocking<Unit> {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("ytEngineBenchmark") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        args.getString("benchmarkIds")?.split(',')?.map(String::trim)?.filter { it.length == 11 }?.takeIf { it.isNotEmpty() }?.let {
            ids = it
            coldOnly = true
        }
        val originalSettings = LevyraNetworkConfiguration.current()
        val requestedProxy = args.getString("benchmarkProxy")?.takeIf { it.contains(':') }
        assumeTrue(
            "benchmarkProxy cannot be applied while a proxy password is set",
            requestedProxy == null || !LevyraNetworkConfiguration.hasProxyPassword()
        )
        benchmarkProxy = requestedProxy?.let { value ->
            val (host, port) = value.split(':', limit = 2)
            LevyraNetworkConfiguration.apply(
                originalSettings.copy(
                    proxyMode = LevyraProxyMode.Http,
                    proxyHost = host,
                    proxyPort = port.toInt(),
                    bypassProxyForStreams = false
                ),
                ""
            )
            Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port.toInt()))
        }
        try {
            runBenchmark(context)
        } finally {
            if (benchmarkProxy != null) LevyraNetworkConfiguration.apply(originalSettings, "")
            benchmarkProxy = null
        }
    }

    private suspend fun runBenchmark(context: android.content.Context) {
        val resolver = PlaybackResolver.getInstance(context)
        val cpuStart = Process.getElapsedCpuTime()
        val rxStart = android.net.TrafficStats.getUidRxBytes(Process.myUid())
        val pssBeforeDecoder = Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss
        val decoderStarted = SystemClock.elapsedRealtime()
        val decoderResult = runCatching {
            YoutubeLocalDecoder.install(context)
            YoutubeLocalDecoder.prewarm()
        }
        report(
            "decoder prewarmMs=${SystemClock.elapsedRealtime() - decoderStarted} ok=${decoderResult.isSuccess} " +
                "appPssDeltaKb=${Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss - pssBeforeDecoder} " +
                "error=${decoderResult.exceptionOrNull()?.javaClass?.simpleName}"
        )

        ids.forEach { id -> measure(resolver, "cold", id) }
        if (!coldOnly) {
            ids.forEach { id -> measure(resolver, "warm", id) }
            coroutineScope {
                ids.take(6).map { id -> async { measure(resolver, "burst", id, verifyBytes = false) } }.awaitAll()
            }
        }

        val memory = Debug.MemoryInfo().also(Debug::getMemoryInfo)
        report(
            "summary cpuMs=${Process.getElapsedCpuTime() - cpuStart} " +
                "rxKb=${(android.net.TrafficStats.getUidRxBytes(Process.myUid()) - rxStart) / 1024} " +
                "pssKb=${memory.totalPss} javaHeapKb=${(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024}"
        )
    }

    private suspend fun measure(resolver: PlaybackResolver, phase: String, id: String, verifyBytes: Boolean = true) {
        val started = SystemClock.elapsedRealtime()
        val resolved = runCatching { resolver.resolve(track(id)) }
        val resolveMs = SystemClock.elapsedRealtime() - started
        val result = resolved.getOrNull()
        if (result == null) {
            report("$phase id=$id ok=false resolveMs=$resolveMs error=${resolved.exceptionOrNull()?.javaClass?.simpleName}:${resolved.exceptionOrNull()?.message?.take(120)}")
            return
        }
        val manifest = result.playbackManifest
        val selected = manifest?.streams?.firstOrNull { it.selected }
        val delivery = selected?.deliveryMethod ?: PlaybackDeliveryMethod.UNKNOWN
        val client = manifest?.provenance?.clientName.orEmpty()
        val byteProbe = if (verifyBytes && delivery != PlaybackDeliveryMethod.SABR && result.streamUrl.startsWith("https://")) {
            probe(result.streamUrl, manifest?.provenance?.userAgent.orEmpty())
        } else {
            "skipped"
        }
        report("$phase id=$id ok=true resolveMs=$resolveMs delivery=$delivery client=$client itag=${selected?.itag} probe=$byteProbe")
    }

    private suspend fun probe(url: String, userAgent: String): String = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        runCatching {
            val connection = (benchmarkProxy?.let { URL(url).openConnection(it) } ?: URL(url).openConnection()) as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Range", "bytes=0-${PROBE_LIMIT_BYTES - 1}")
            val headers = YoutubeStreamClientIdentityRegistry.find(url)?.mediaRequestHeaders()
            headers?.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            if (headers == null && userAgent.isNotBlank()) connection.setRequestProperty("User-Agent", userAgent)
            try {
                val code = connection.responseCode
                val bytes = if (code in 200..299) connection.inputStream.use { stream ->
                    val buffer = ByteArray(PROBE_LIMIT_BYTES)
                    var total = 0
                    while (total < buffer.size) {
                        val read = stream.read(buffer, total, buffer.size - total)
                        if (read < 0) break
                        total += read
                    }
                    total
                } else 0
                "code$code/${bytes}B/${SystemClock.elapsedRealtime() - started}ms"
            } finally {
                connection.disconnect()
            }
        }.getOrElse { "error:${it.javaClass.simpleName}" }
    }

    private fun track(id: String) = Track(
        id = id, title = "", artist = "", album = "", durationMs = 0L, streamUrl = "",
        videoUrl = "https://music.youtube.com/watch?v=$id", thumbnailUrl = "", largeThumbnailUrl = "",
        source = "YouTube Music", moodTags = emptySet(), energy = 0, vocal = 0, replayScore = 0,
        cacheScore = 0, accentStart = 0, accentEnd = 0
    )

    private fun report(line: String) = Log.i("LevyraYtBench", line)
}
