package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JUMO_MAX_API_BYTES
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JUMO_MAX_SEGMENT_BYTES
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoBase64Url
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoCrypto
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.executeJumo
import java.io.IOException
import java.net.URLEncoder
import java.security.KeyPair
import java.security.SecureRandom
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class CyanApiResponse(val status: Int, val body: String)

internal data class CyanResource(
    val trackKey: ByteArray,
    val cdnUrl: String,
    val initRange: String,
    val mediaRanges: List<String>
)

internal class CyanClient(
    private val httpClientProvider: () -> OkHttpClient,
    private val clock: () -> Long = System::currentTimeMillis,
    keyPair: KeyPair? = null
) {
    constructor(httpClient: OkHttpClient, clock: () -> Long = System::currentTimeMillis) : this({ httpClient }, clock)

    private val secureRandom = SecureRandom()
    private val keyPairLock = Any()
    private var clientKeyPair: KeyPair? = keyPair

    suspend fun search(query: String, region: String): CyanApiResponse {
        val url = "${CyanClient.ORIGIN}${CyanClient.SEARCH_PATH}" +
            "?region=${URLEncoder.encode(region, "UTF-8")}&search=${URLEncoder.encode(query.trim(), "UTF-8")}"
        val (code, body, _) = executeWithRetry {
            Request.Builder()
                .url(url)
                .get()
                .header("Referer", "${CyanClient.ORIGIN}/")
                .header("User-Agent", BROWSER_USER_AGENT)
                .build()
        }
        return CyanApiResponse(code, body.toString(Charsets.UTF_8))
    }

    suspend fun requestResource(asin: String, region: String): CyanResource {
        val route = "${CyanClient.DOWNLOAD_PATH}/$asin"
        val pair = obtainKeyPair()
        val publicKey = JumoCrypto.exportPublicKey(pair)
        val sessionId = JumoBase64Url.encode(randomBytes(32))
        val shared = JumoCrypto.deriveSharedSecret(pair.private, CyanClient.SERVER_PUBLIC_KEY)
        val salt = randomBytes(32)
        val iv = randomBytes(60)
        val requestKey = JumoCrypto.hkdfSha256(
            secret = shared,
            salt = salt,
            info = "cyan-request-v1".toByteArray(Charsets.US_ASCII),
            length = 32
        )
        val seed = randomBytes(32)
        val padding = randomBytes(16 + (seed[0].toInt() and 0x3F))
        val header = CyanSealedHeader(
            expiresMs = clock() + HEADER_TTL_MS,
            publicKeyBase64Url = publicKey,
            saltBase64Url = JumoBase64Url.encode(salt),
            ivBase64Url = JumoBase64Url.encode(iv),
            packetBase64Url = JumoBase64Url.encode(seed + padding)
        )
        val bindingJson = "[\"cyan-response\",1,\"POST\",\"${CyanClient.ORIGIN}\",\"$route\",\"\",\"$sessionId\"]"
        val headerJson = header.toJson()
        val requestAad = "[\"cyan-request\",1,\"${escapeJson(bindingJson)}\",$headerJson,\"${CyanClient.SERVER_PUBLIC_KEY}\"]"
            .toByteArray(Charsets.UTF_8)
        val payload = "{\"params\":{\"region\":\"$region\",\"codec\":\"flac\",\"quality\":\"best\"}}"
            .padEnd(PAYLOAD_PAD_LENGTH, ' ')
        val ciphertext = CyanCrypto.encryptGcm(payload.toByteArray(Charsets.UTF_8), requestKey, iv.copyOfRange(0, 12), requestAad)
        val body = CyanCrypto.packPacket(header, ciphertext)
        val request = Request.Builder()
            .url(CyanClient.ORIGIN + route)
            .post(body.toRequestBody("application/octet-stream".toMediaType()))
            .header("Referer", "${CyanClient.ORIGIN}/")
            .header("x-cyan-request", "1")
            .header("x-cyan-context", "1.$sessionId.$publicKey")
            .header("User-Agent", BROWSER_USER_AGENT)
            .build()
        val (code, bodyBytes, _) = executeWithRetry { request }
        if (code !in 200..299) throw IOException("Cyan resource request HTTP $code")
        val responseText = bodyBytes.toString(Charsets.UTF_8)
        val sealedResource = runCatching { JSONObject(responseText).getJSONObject("stream").getString("resource") }
            .getOrNull() ?: throw IOException("Cyan response carries no sealed stream resource")
        val plainJson = stripResourceField(responseText)
        val resourceJson = CyanCrypto.peelResponse(sealedResource, pair.private, bindingJson, plainJson)
            .toString(Charsets.UTF_8)
        return parseResource(resourceJson)
    }

    suspend fun fetchRange(url: String, range: String): ByteArray {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Range", "bytes=$range")
            .header("Referer", "${CyanClient.ORIGIN}/")
            .header("User-Agent", BROWSER_USER_AGENT)
            .build()
        val (code, body, _) = httpClientProvider().executeJumo(request, JUMO_MAX_SEGMENT_BYTES)
        if (code !in 200..299) throw IOException("Cyan range request HTTP $code")
        return body
    }

    private suspend fun executeWithRetry(build: () -> Request): Triple<Int, ByteArray, Map<String, String>> {
        var lastCode = 503
        for (attempt in 0 until MAX_ATTEMPTS) {
            val result = httpClientProvider().executeJumo(build(), JUMO_MAX_API_BYTES)
            if (result.first != 429 && result.first != 503) return result
            lastCode = result.first
            if (attempt < MAX_ATTEMPTS - 1) delay(minOf(2L, 1L shl attempt) * 1_000L)
        }
        return Triple(lastCode, ByteArray(0), emptyMap())
    }

    private fun obtainKeyPair(): KeyPair = synchronized(keyPairLock) {
        clientKeyPair ?: JumoCrypto.generateClientKeyPair().also { clientKeyPair = it }
    }

    private fun randomBytes(count: Int): ByteArray = ByteArray(count).also { secureRandom.nextBytes(it) }

    private fun escapeJson(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun stripResourceField(json: String): String {
        RESOURCE_WITH_LEADING_COMMA.find(json)?.let { return json.removeRange(it.range) }
        RESOURCE_FIELD.find(json)?.let { return json.removeRange(it.range) }
        return json
    }

    private fun parseResource(json: String): CyanResource {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: throw IOException("Cyan resource JSON invalid")
        val trackKey = JumoContainer.hexToBytes(root.optString("track_key"))
        if (trackKey.size != 16) throw IOException("Cyan resource track key invalid")
        val cdnUrl = root.optString("cdn_url").takeIf { it.startsWith("https://") }
            ?: throw IOException("Cyan resource cdn url invalid")
        val initRange = root.optString("init_range").takeIf { RANGE_PATTERN.matches(it) }
            ?: throw IOException("Cyan resource init range invalid")
        val rangesArray = root.optJSONArray("media_ranges") ?: throw IOException("Cyan resource has no media ranges")
        val mediaRanges = ArrayList<String>(rangesArray.length())
        for (i in 0 until rangesArray.length()) {
            val range = rangesArray.optString(i)
            if (!RANGE_PATTERN.matches(range)) throw IOException("Cyan resource media range invalid")
            mediaRanges.add(range)
        }
        if (mediaRanges.isEmpty()) throw IOException("Cyan resource media ranges empty")
        return CyanResource(trackKey, cdnUrl, initRange, mediaRanges)
    }

    companion object {
        const val ORIGIN = "https://cyan-dl.pages.dev"
        const val SEARCH_PATH = "/d7c14873104355fbda20805b6312593909c1a8fa"
        const val DOWNLOAD_PATH = "/ec75634136189a4b3d47455c72046c00673a4a34"
        const val SERVER_PUBLIC_KEY =
            "BL2cBzBSEvtYmcGtvnkBr4z_wx9aFasKWlr11BcD9vOKBeMBsZbermo56_RfeBpcmMtuzrN5j6vd2OdAFIGaeTg"
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36"

        private const val HEADER_TTL_MS = 30_000L
        private const val PAYLOAD_PAD_LENGTH = 64
        private const val MAX_ATTEMPTS = 3
        private val RANGE_PATTERN = Regex("^\\d+-\\d+$")
        private val RESOURCE_WITH_LEADING_COMMA = Regex(",\"resource\":\"[^\"]*\"")
        private val RESOURCE_FIELD = Regex("\"resource\":\"[^\"]*\",?")
    }
}