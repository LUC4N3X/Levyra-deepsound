package com.luc4n3x.levyra.data

import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.luc4n3x.levyra.player.LevyraYoutubeDataSource
import com.luc4n3x.levyra.player.PlaybackNetworkStack
import com.luc4n3x.levyra.data.network.YoutubeStreamClientIdentityRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import com.luc4n3x.levyra.domain.PlaybackDeliveryMethod
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.data.local.LevyraDatabase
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
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val PROBE_LIMIT_BYTES = 65_536
private const val PLAYBACK_TIMEOUT_MS = 20_000L

private class BenchmarkSample(
    val phase: String,
    val resolveMs: Long,
    val resolved: Boolean,
    val playable: Boolean?,
    val firstByteMs: Long?,
    val audioStartMs: Long? = null
)

private class PlaybackStart(val audioStartMs: Long?, val detail: String)

private class ByteProbe(val playable: Boolean, val firstByteMs: Long?, val detail: String)

internal fun percentile(sorted: List<Long>, fraction: Double): Long? {
    if (sorted.isEmpty()) return null
    val rank = kotlin.math.ceil(fraction * sorted.size).toInt().coerceIn(1, sorted.size)
    return sorted[rank - 1]
}

@RunWith(AndroidJUnit4::class)
class YoutubeEngineBenchmark {
    private var benchmarkProxy: Proxy? = null
    private var coldOnly = false
    private var coldPhase = "cold"
    private var measurePlayback = false
    private lateinit var appContext: android.content.Context
    private val samples = java.util.Collections.synchronizedList(mutableListOf<BenchmarkSample>())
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
        appContext = context
        measurePlayback = args.getString("benchmarkPlayback") == "true"
        coldPhase = if (args.getString("benchmarkKeepPersisted") == "true") "restored" else "cold"
        args.getString("benchmarkIds")?.split(',')?.map(String::trim)?.filter { it.length == 11 }?.takeIf { it.isNotEmpty() }?.let {
            ids = it
            coldOnly = true
        }
        val originalSettings = LevyraNetworkConfiguration.current()
        val requestedProxy = args.getString("benchmarkProxy")?.trim()?.takeIf(String::isNotEmpty)
        val proxyParts = requestedProxy?.split(':', limit = 2)
        check(requestedProxy == null || (proxyParts?.size == 2 && proxyParts[1].toIntOrNull() in 1..65_535)) {
            "benchmarkProxy must be host:port, got $requestedProxy"
        }
        assumeTrue(
            "benchmarkProxy cannot be applied while a proxy password is set",
            requestedProxy == null || !LevyraNetworkConfiguration.hasProxyPassword()
        )
        benchmarkProxy = proxyParts?.let { (host, port) ->
            LevyraNetworkConfiguration.apply(
                originalSettings.copy(
                    proxyMode = LevyraProxyMode.Http,
                    proxyHost = host,
                    proxyPort = port.toInt(),
                    bypassProxyForStreams = false
                ),
                ""
            )
            val applied = LevyraNetworkConfiguration.current()
            assertEquals(LevyraProxyMode.Http, applied.proxyMode)
            assertEquals(host, applied.proxyHost)
            assertEquals(port.toInt(), applied.proxyPort)
            report("proxy applied=$host:$port generation=${LevyraNetworkConfiguration.generation}")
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

        if (coldPhase == "cold") {
            report("persisted matches cleared=${LevyraDatabase.get(context).playbackSourceMatchDao().deleteOnlineMatches()}")
        }
        ids.forEach { id -> measure(resolver, coldPhase, id) }
        if (!coldOnly) {
            ids.forEach { id -> measure(resolver, "warm", id) }
            coroutineScope {
                ids.take(6).map { id -> async { measure(resolver, "burst", id, verifyBytes = false) } }.awaitAll()
            }
        }

        listOf(coldPhase, "warm", "burst").forEach(::reportPhase)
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
            samples += BenchmarkSample(phase, resolveMs, resolved = false, playable = false, firstByteMs = null)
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
            null
        }
        val playback = if (measurePlayback && verifyBytes && delivery != PlaybackDeliveryMethod.SABR && result.streamUrl.startsWith("https://")) {
            startPlayback(result.streamUrl)
        } else {
            null
        }
        val playable = when {
            playback != null -> playback.audioStartMs != null
            byteProbe?.playable == false -> false
            else -> null
        }
        samples += BenchmarkSample(
            phase,
            resolveMs,
            resolved = true,
            playable = playable,
            firstByteMs = byteProbe?.firstByteMs,
            audioStartMs = playback?.audioStartMs?.let { it + resolveMs }
        )
        val ok = playable?.toString() ?: "unverified"
        report(
            "$phase id=$id ok=$ok resolved=true resolveMs=$resolveMs delivery=$delivery client=$client " +
                "itag=${selected?.itag} probe=${byteProbe?.detail ?: "skipped"} playback=${playback?.detail ?: "skipped"}"
        )
    }

    private fun reportPhase(phase: String) {
        val phaseSamples = synchronized(samples) { samples.filter { it.phase == phase } }
        if (phaseSamples.isEmpty()) return
        val resolve = phaseSamples.map { it.resolveMs }.sorted()
        val firstByte = phaseSamples.mapNotNull { it.firstByteMs }.sorted()
        val audioStart = phaseSamples.mapNotNull { it.audioStartMs }.sorted()
        fun stats(values: List<Long>) = listOf(0.5, 0.9, 0.95, 0.99).joinToString("/") { "${percentile(values, it) ?: "-"}" }
        report(
            "phase=$phase n=${phaseSamples.size} resolved=${phaseSamples.count { it.resolved }} " +
                "playable=${phaseSamples.count { it.playable == true }} failed=${phaseSamples.count { it.playable == false }} " +
                "unverified=${phaseSamples.count { it.playable == null }} resolveMs_p50/p90/p95/p99=${stats(resolve)} " +
                "firstByteMs_n=${firstByte.size} p50/p90/p95/p99=${stats(firstByte)} " +
                "timeToAudioMs_n=${audioStart.size} p50/p90/p95/p99=${stats(audioStart)}"
        )
    }

    private suspend fun startPlayback(url: String): PlaybackStart {
        val audioStarted = CompletableDeferred<Long>()
        val started = SystemClock.elapsedRealtime()
        return withContext(Dispatchers.Main) {
            val dataSource = LevyraYoutubeDataSource.Factory(
                PlaybackNetworkStack.playbackFactory(appContext)
                    .setDefaultRequestProperties(mapOf("Accept" to "*/*", "Accept-Encoding" to "identity"))
            )
            val player = ExoPlayer.Builder(appContext)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
                .build()
            try {
                player.volume = 0f
                player.addAnalyticsListener(object : AnalyticsListener {
                    override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
                        audioStarted.complete(SystemClock.elapsedRealtime() - started)
                    }
                })
                player.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        audioStarted.completeExceptionally(error)
                    }
                })
                player.setMediaItem(MediaItem.fromUri(url))
                player.playWhenReady = true
                player.prepare()
                try {
                    val elapsed = withTimeoutOrNull(PLAYBACK_TIMEOUT_MS) { audioStarted.await() }
                    if (elapsed == null) PlaybackStart(null, "timeout") else PlaybackStart(elapsed, "audio${elapsed}ms")
                } catch (error: PlaybackException) {
                    PlaybackStart(null, "error:${error.errorCodeName}")
                }
            } finally {
                player.release()
            }
        }
    }

    private suspend fun probe(url: String, userAgent: String): ByteProbe = withContext(Dispatchers.IO) {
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
                val firstByteMs = SystemClock.elapsedRealtime() - started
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
                val type = connection.contentType.orEmpty().lowercase()
                val playable = code in 200..299 && bytes > 0 && !type.startsWith("text/") && !type.contains("json")
                ByteProbe(playable, firstByteMs.takeIf { playable }, "code$code/${bytes}B/${SystemClock.elapsedRealtime() - started}ms")
            } finally {
                connection.disconnect()
            }
        }.getOrElse { ByteProbe(playable = false, firstByteMs = null, detail = "error:${it.javaClass.simpleName}") }
    }

    private fun track(id: String) = Track(
        id = id, title = "", artist = "", album = "", durationMs = 0L, streamUrl = "",
        videoUrl = "https://music.youtube.com/watch?v=$id", thumbnailUrl = "", largeThumbnailUrl = "",
        source = "YouTube Music", moodTags = emptySet(), energy = 0, vocal = 0, replayScore = 0,
        cacheScore = 0, accentStart = 0, accentEnd = 0
    )

    private fun report(line: String) = Log.i("LevyraYtBench", line)
}
