package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import java.io.IOException
import java.net.URI
import java.security.KeyPair
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody

data class JumoApiResponse(val status: Int, val body: String)

internal const val JUMO_MAX_API_BYTES = 8L * 1024L * 1024L
internal const val JUMO_MAX_SEGMENT_BYTES = 32L * 1024L * 1024L

internal fun ResponseBody.readJumoBounded(limit: Long): ByteArray {
    val source = source()
    if (source.request(limit + 1)) throw IOException("Jumo response exceeds $limit bytes")
    return source.buffer.readByteArray()
}

internal suspend fun OkHttpClient.executeJumo(
    request: Request,
    limit: Long
): Triple<Int, ByteArray, Map<String, String>> = suspendCancellableCoroutine { continuation ->
    val call = newCall(request)
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            val result = runCatching {
                response.use { res ->
                    val code = res.code
                    val body = res.body.readJumoBounded(limit)
                    val headerMap = HashMap<String, String>()
                    for (name in res.headers.names()) {
                        headerMap[name.lowercase()] = res.headers[name].orEmpty()
                    }
                    Triple(code, body, headerMap)
                }
            }
            if (!continuation.isActive) return
            result.fold(
                onSuccess = { continuation.resume(it) },
                onFailure = { continuation.resumeWithException(it) }
            )
        }
    })
}

internal class JumoClient(
    private val httpClientProvider: () -> OkHttpClient,
    private val clock: () -> Long = System::currentTimeMillis
) {
    constructor(
        httpClient: OkHttpClient,
        clock: () -> Long = System::currentTimeMillis
    ) : this({ httpClient }, clock)
    private val session = JumoCrypto.randomHex(16)
    private val sequence = AtomicInteger(0)
    private val bootedAt = clock()
    private val keyPairLock = Any()
    private var clientKeyPair: KeyPair? = null
    private var clientPublicKeyBase64Url: String? = null

    suspend fun apiGet(url: String, maxRetries: Int = MAX_ATTEMPTS): JumoApiResponse {
        val uri = URI(url)
        val pathname = uri.rawPath

        for (attempt in 0 until maxRetries) {
            val nonce = JumoCrypto.randomHex(12)
            val seq = sequence.incrementAndGet()

            val requestBuilder = Request.Builder()
                .url(url)
                .get()

            addContextHeaders(requestBuilder, pathname, nonce, seq)

            val (code, rawBody, headers) = httpClientProvider().executeJumo(requestBuilder.build(), JUMO_MAX_API_BYTES)

            var bodyBytes = rawBody
            if ((code == 429 || code == 503) && bodyBytes.isNotEmpty()) {
                bodyBytes = runCatching {
                    decodePayload(headers, bodyBytes, url, nonce)
                }.getOrDefault(ByteArray(0))
            } else if (bodyBytes.isNotEmpty() && headers["x-jumo-payload"] == "1") {
                bodyBytes = decodePayload(headers, bodyBytes, url, nonce)
            }

            if ((code == 429 || code == 503) && attempt < maxRetries - 1) {
                val retryAfterHeader = headers["retry-after"]
                val retryAfterSec = retryAfterHeader?.toLongOrNull()
                val waitSeconds = retryAfterSec?.coerceAtMost(2L) ?: minOf(2L, 1L shl attempt)
                val clampedWaitMs = waitSeconds.coerceIn(MIN_RETRY_SECONDS, 2L) * 1_000L
                delay(clampedWaitMs)
                continue
            }

            val bodyString = if (bodyBytes.isEmpty()) "" else bodyBytes.toString(Charsets.UTF_8)
            return JumoApiResponse(code, bodyString)
        }

        return JumoApiResponse(503, "")
    }

    suspend fun downloadBytes(url: String): ByteArray {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", BROWSER_USER_AGENT)
            .build()
        val (_, bytes, _) = httpClientProvider().executeJumo(request, JUMO_MAX_SEGMENT_BYTES)
        return bytes
    }

    private fun addContextHeaders(
        builder: Request.Builder,
        pathname: String,
        nonce: String,
        seq: Int
    ) {
        builder.header("User-Agent", BROWSER_USER_AGENT)
        builder.header("X-Jumo-Client", "browser")
        builder.header("X-Jumo-Session", session)
        builder.header("X-Jumo-Request-Nonce", nonce)
        builder.header("X-Jumo-Sequence", seq.toString())
        builder.header("X-Jumo-Interaction", interactionHeader(nonce, pathname))

        if (pathname == SEARCH_PATH || pathname == FETCH_PATH) {
            builder.header("X-Jumo-Public-Key", getPublicKey())
            if (pathname == SEARCH_PATH) {
                builder.header("X-Jumo-Accept-Encoding", "gzip")
            }
        }
    }

    private fun interactionHeader(nonce: String, pathname: String): String {
        val pageAge = maxOf(MIN_INTERACTION_PAGE_AGE_MS, clock() - bootedAt)
        val json = "{\"v\":1,\"nonce\":\"$nonce\",\"method\":\"GET\",\"path\":\"$pathname\",\"pageAgeMs\":$pageAge,\"lastInputAgeMs\":null,\"pointer\":0,\"key\":0,\"scroll\":0,\"touch\":0,\"focused\":true,\"visibility\":\"visible\",\"botSignals\":[]}"
        return JumoBase64Url.encode(json.toByteArray(Charsets.UTF_8))
    }

    private fun getPublicKey(): String {
        synchronized(keyPairLock) {
            clientPublicKeyBase64Url?.let { return it }
            val pair = JumoCrypto.generateClientKeyPair()
            val pubStr = JumoCrypto.exportPublicKey(pair)
            clientKeyPair = pair
            clientPublicKeyBase64Url = pubStr
            return pubStr
        }
    }

    private fun decodePayload(
        headers: Map<String, String>,
        body: ByteArray,
        href: String,
        nonce: String
    ): ByteArray {
        val serverKey = headers["x-jumo-public-key"]
            ?: throw IOException("Jumo response encrypted but missing X-Jumo-Public-Key")

        val pair = synchronized(keyPairLock) {
            clientKeyPair ?: JumoCrypto.generateClientKeyPair().also {
                clientKeyPair = it
                clientPublicKeyBase64Url = JumoCrypto.exportPublicKey(it)
            }
        }

        val secret = JumoCrypto.deriveSharedSecret(pair.private, serverKey)
        val key = JumoCrypto.hkdfSha256(
            secret = secret,
            salt = "jumo-response-v1".toByteArray(Charsets.US_ASCII),
            info = "fetch-json".toByteArray(Charsets.US_ASCII),
            length = 32
        )

        val aad = "$href\n$nonce".toByteArray(Charsets.UTF_8)
        var plain = JumoCrypto.decryptPayload(body, key, aad)

        if (headers["x-jumo-encoding"] == "gzip") {
            plain = JumoCrypto.gunzip(plain)
        }

        return plain
    }


    companion object {
        const val ORIGIN = "https://jumo-dl.pages.dev"
        const val SEARCH_PATH = "/vsyhquegcdmjivbfyqnl"
        const val FETCH_PATH = "/ozkawvklxavyyqcr"
        const val ALBUM_PATH = "/snfqdjymywipitfjz"
        const val REGIONS_PATH = "/vdbptqeyrubtfxv"

        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36"

        private const val MAX_ATTEMPTS = 5
        private const val MIN_RETRY_SECONDS = 1L
        private const val MAX_RETRY_SECONDS = 20L
        private const val MIN_INTERACTION_PAGE_AGE_MS = 30_000L
    }
}
