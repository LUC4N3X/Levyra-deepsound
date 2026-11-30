package com.luc4n3x.levyra.desktop.core.extractor

import com.luc4n3x.levyra.desktop.core.stream.YoutubeStreamNetworkPolicy
import com.luc4n3x.levyra.extraction.youtube.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.services.youtube.YoutubeApiDecoder
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptDecoder
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class DesktopYoutubeLocalDecoder(
    private val fetch: suspend (String, Int) -> String = ::fetchPlayerText,
    private val nowMillis: () -> Long = System::currentTimeMillis
) : YoutubeJavaScriptDecoder {
    private data class Player(val hash: String, val source: String, val sts: Int, val loadedAt: Long)
    private val mutex = Mutex()
    private var player: Player? = null
    private var runtime: YoutubeChallengeRuntime? = null

    override fun getPlayerData(videoId: String): YoutubeJavaScriptDecoder.PlayerData = blocking {
        mutex.withLock {
            val current = loadPlayer()
            YoutubeJavaScriptDecoder.PlayerData(current.hash, current.sts)
        }
    }

    override fun decodeBatch(playerId: String, signatures: MutableList<String>?, throttlingParameters: MutableList<String>?): YoutubeApiDecoder.BatchDecodeResult = blocking {
        mutex.withLock {
            val current = loadPlayer()
            if (playerId != current.hash) throw YoutubeChallengeException(YoutubeChallengeFailure.STALE_CONFIGURATION)
            try {
                val active = runtime?.takeUnless { it.isDead } ?: prepareRuntime(current.source).also { runtime = it }
                decodeInBatches(active, signatures.orEmpty().distinct(), throttlingParameters.orEmpty().distinct())
            } catch (error: Exception) {
                runtime?.close()
                runtime = null
                throw error
            }
        }
    }

    private suspend fun decodeInBatches(
        active: YoutubeChallengeRuntime,
        signatures: List<String>,
        nParameters: List<String>
    ): YoutubeApiDecoder.BatchDecodeResult {
        val decodedSignatures = linkedMapOf<String, String>()
        val decodedNs = linkedMapOf<String, String>()
        var signatureOffset = 0
        var nOffset = 0
        do {
            currentCoroutineContext().ensureActive()
            val signatureEnd = signatureOffset + minOf(
                YoutubeChallengeRuntime.MAX_BATCH, signatures.size - signatureOffset
            )
            val nEnd = nOffset + minOf(
                YoutubeChallengeRuntime.MAX_BATCH - (signatureEnd - signatureOffset),
                nParameters.size - nOffset
            )
            val result = active.decodeBatch(
                signatures.subList(signatureOffset, signatureEnd),
                nParameters.subList(nOffset, nEnd)
            )
            decodedSignatures.putAll(result.signatures)
            decodedNs.putAll(result.nParameters)
            signatureOffset = signatureEnd
            nOffset = nEnd
        } while (signatureOffset < signatures.size || nOffset < nParameters.size)
        return YoutubeApiDecoder.BatchDecodeResult(decodedSignatures, decodedNs)
    }

    private suspend fun loadPlayer(): Player {
        val now = nowMillis()
        player?.takeIf { now >= it.loadedAt && now - it.loadedAt < PLAYER_TTL_MS }?.let { return it }
        val iframe = fetch(IFRAME_URL, 1_000_000).replace("\\/", "/")
        val hash = playerHash.find(iframe)?.groupValues?.get(1)
            ?: throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
        val source = fetch("https://www.youtube.com/s/player/$hash/player_ias.vflset/en_GB/base.js", YoutubePlayerAnalyzer.MAX_SOURCE_LENGTH)
        val sts = YoutubePlayerAnalyzer.extractSignatureTimestamp(source)
            ?: throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
        val next = Player(hash, source, sts, now)
        if (player?.hash != hash || player?.source != source) {
            runtime?.close()
            runtime = null
        }
        player = next
        return next
    }

    private suspend fun prepareRuntime(source: String): YoutubeChallengeRuntime {
        val transform = (YoutubePlayerAnalyzer.analyze(source) as? YoutubePlayerAnalysis.Candidates)?.transforms?.firstOrNull()
        if (transform != null) {
            try {
                return verifiedRuntime(source, transform.signatureExpression, transform.nExpression)
            } catch (error: YoutubeChallengeException) {
                if (error.failure != YoutubeChallengeFailure.ANALYSIS && error.failure != YoutubeChallengeFailure.INVALID_RESULT && error.failure != YoutubeChallengeFailure.RUNTIME) throw error
            }
        }
        return verifiedRuntime(source, null, null)
    }

    private suspend fun verifiedRuntime(source: String, signature: String?, n: String?): YoutubeChallengeRuntime {
        val created = YoutubeChallengeRuntime.create(source, signature, n)
        try {
            created.decodeBatch(listOf("abcdefghijklmnopqrstuvwxyz"), listOf("KdrqFlzJXl9EcCwlmEy"))
            return created
        } catch (error: Exception) {
            created.close()
            throw error
        }
    }

    private fun <T> blocking(block: suspend () -> T): T = try {
        runBlocking(Dispatchers.IO) { withTimeout(10_000) { block() } }
    } catch (error: TimeoutCancellationException) {
        throw ParsingException("Local YouTube challenge timed out", YoutubeChallengeException(YoutubeChallengeFailure.TIMEOUT, error))
    } catch (error: CancellationException) {
        throw error
    } catch (error: InterruptedException) {
        Thread.currentThread().interrupt()
        throw CancellationException("Local YouTube decoder interrupted").apply { initCause(error) }
    } catch (error: Exception) {
        throw ParsingException("Local YouTube challenge failed", error)
    }

    companion object {
        private const val PLAYER_TTL_MS = 6L * 60 * 60 * 1000
        private const val IFRAME_URL = "https://www.youtube.com/iframe_api"
        private val playerHash = Regex("/s/player/([a-f0-9]{8})/")
        private val sourceClient by lazy {
            ExtractorHttp.client.newBuilder().followRedirects(false).followSslRedirects(false)
                .dns(YoutubeStreamNetworkPolicy.validatingDns())
                .connectTimeout(3, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).callTimeout(5, TimeUnit.SECONDS).build()
        }

        private suspend fun fetchPlayerText(url: String, maxBytes: Int): String = suspendCancellableCoroutine { continuation ->
            val call = sourceClient.newCall(Request.Builder().url(url).build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(YoutubeChallengeException(YoutubeChallengeFailure.NETWORK, error))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        try {
                            if (it.code == 403 || it.code == 429) throw YoutubeChallengeException(YoutubeChallengeFailure.ACCESS_RESTRICTION)
                            if (!it.isSuccessful) throw YoutubeChallengeException(YoutubeChallengeFailure.NETWORK)
                            val body = it.body ?: throw YoutubeChallengeException(YoutubeChallengeFailure.NETWORK)
                            if (body.contentLength() > maxBytes) throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
                            val source = body.source()
                            source.request(maxBytes + 1L)
                            val bytes = source.buffer.readByteArray(minOf(source.buffer.size, maxBytes + 1L))
                            if (bytes.size > maxBytes) throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
                            if (continuation.isActive) continuation.resume(bytes.toString(Charsets.UTF_8))
                        } catch (error: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(error)
                        }
                    }
                }
            })
        }
    }
}
