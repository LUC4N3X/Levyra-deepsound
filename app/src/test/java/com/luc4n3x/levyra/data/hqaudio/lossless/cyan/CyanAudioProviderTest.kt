package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackCandidate
import com.luc4n3x.levyra.data.hqaudio.AudioQualityTier
import com.luc4n3x.levyra.data.hqaudio.ProviderSearchOutcome
import com.luc4n3x.levyra.data.hqaudio.ProviderStreamOutcome
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoBase64Url
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoCrypto
import java.security.KeyPair
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CyanAudioProviderTest {

    private val random = SecureRandom()
    private val serverPair: KeyPair = JumoCrypto.generateClientKeyPair()
    private val serverPublic: String = JumoCrypto.exportPublicKey(serverPair)
    private val clientPair: KeyPair = JumoCrypto.generateClientKeyPair()
    private val clientPublic: String = JumoCrypto.exportPublicKey(clientPair)

    private fun mockClient(responder: (Request) -> Response): OkHttpClient =
        OkHttpClient.Builder().addInterceptor { chain -> responder(chain.request()) }.build()

    private fun jsonResponse(req: Request, body: String, code: Int = 200): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    private fun binaryResponse(req: Request, body: ByteArray): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/octet-stream".toMediaType()))
            .build()

    private fun u32(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte()
    )

    private fun box(type: String, payload: ByteArray): ByteArray =
        u32(8 + payload.size) + type.toByteArray(Charsets.US_ASCII) + payload

    private fun initFixture(): ByteArray {
        val streamInfo = ByteArray(34)
        streamInfo[0] = 0x03
        streamInfo[1] = 0x72
        streamInfo[2] = 0x03
        streamInfo[3] = 0x72
        streamInfo[10] = 0x0A
        streamInfo[11] = 0xC4.toByte()
        streamInfo[12] = 0x42
        streamInfo[13] = 0xF0.toByte()
        streamInfo[14] = 0x00
        streamInfo[15] = 0x01
        streamInfo[16] = 0x58
        streamInfo[17] = 0x88.toByte()
        val ftyp = box("ftyp", "mp42".toByteArray(Charsets.US_ASCII) + u32(0) +
            "mp42".toByteArray(Charsets.US_ASCII) + "isom".toByteArray(Charsets.US_ASCII))
        val dfla = box("dfLa", u32(0) + u32(0x80000022.toInt()) + streamInfo)
        return ftyp + box("moov", dfla)
    }

    private fun segmentFixture(framesPerSegment: Int): ByteArray {
        val frame = ByteArray(100) { index -> (index % 251).toByte() }
        val trunEntries = java.io.ByteArrayOutputStream()
        repeat(framesPerSegment) { trunEntries.write(u32(frame.size)) }
        val trun = box("trun", u32(0x200) + u32(framesPerSegment) + trunEntries.toByteArray())
        val sencPayload = java.io.ByteArrayOutputStream()
        repeat(framesPerSegment) { sencPayload.write(ByteArray(8) { index -> (it * 8 + index + 1).toByte() }) }
        val senc = box("senc", u32(0) + u32(framesPerSegment) + sencPayload.toByteArray())
        val moof = box("moof", box("traf", trun + senc))
        val mdatPayload = java.io.ByteArrayOutputStream()
        repeat(framesPerSegment) { mdatPayload.write(frame) }
        return moof + box("mdat", mdatPayload.toByteArray())
    }

    private fun sealedResource(resourceJson: String, plainMr: String, bindingJson: String): String {
        val shared = JumoCrypto.deriveSharedSecret(serverPair.private, clientPublic)
        val salt = ByteArray(32).also { random.nextBytes(it) }
        val iv = ByteArray(60).also { random.nextBytes(it) }
        val seed = ByteArray(32).also { random.nextBytes(it) }
        val padding = ByteArray(16 + (seed[0].toInt() and 0x3F)).also { random.nextBytes(it) }
        val header = CyanSealedHeader(
            expiresMs = 1_700_000_030_000L,
            publicKeyBase64Url = serverPublic,
            saltBase64Url = JumoBase64Url.encode(salt),
            ivBase64Url = JumoBase64Url.encode(iv),
            packetBase64Url = JumoBase64Url.encode(seed + padding)
        )
        val headerJson = header.toJson()
        val bindPlain = "[$bindingJson,$headerJson,0,$plainMr]"
        val bindDigest = MessageDigest.getInstance("SHA-256").digest(bindPlain.toByteArray(Charsets.UTF_8))
        val bindBase64Url = JumoBase64Url.encode(bindDigest)
        var current = resourceJson.toByteArray(Charsets.UTF_8)
        for (layer in 0 until 5) {
            val key = JumoCrypto.hkdfSha256(shared, salt, "cyan-response-v1-layer-$layer".toByteArray(Charsets.US_ASCII), 32)
            val aad = "[\"$bindBase64Url\",$layer]".toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(128, iv.copyOfRange(layer * 12, layer * 12 + 12))
            )
            cipher.updateAAD(aad)
            current = cipher.doFinal(current)
        }
        return CyanCrypto.packPacket(header, current)
    }

    private val searchJson = """
    {
      "region": "GB",
      "albums": [],
      "songs": [
        { "asin": "B001ILJGKU", "title": "One More Time", "artist": "Daft Punk", "duration": 320, "thumbnail_url": "https://img.test/1.jpg" },
        { "asin": "B002GUEST01", "title": "Guest Song", "artist": "Host Artist feat. Guest Singer", "duration": 210, "thumbnail_url": "https://img.test/2.jpg" },
        { "asin": "B003SHORT0", "title": "Too Short", "artist": "Someone", "duration": 0, "thumbnail_url": "https://img.test/3.jpg" }
      ]
    }
    """.trimIndent()

    @Test
    fun searchMapsSongsToAlternativeTrackCandidates() = runBlocking {
        val http = mockClient { req ->
            if (req.url.toString().contains(CyanClient.SEARCH_PATH)) jsonResponse(req, searchJson)
            else jsonResponse(req, "{}", 404)
        }

        val provider = CyanAudioProvider(CyanClient({ http }, { 1_700_000_000_000L }, clientPair))
        val outcome = provider.search("Daft Punk", 1)

        assertTrue(outcome is ProviderSearchOutcome.Found)
        val candidates = (outcome as ProviderSearchOutcome.Found).candidates
        assertEquals(2, candidates.size)
        assertEquals("B001ILJGKU", candidates[0].providerTrackId)
        assertEquals("cyan", candidates[0].providerId)
        assertEquals("One More Time", candidates[0].title)
        assertEquals(listOf("Daft Punk"), candidates[0].primaryArtists)
        assertEquals(320, candidates[0].durationSeconds)
        assertEquals("Host Artist", candidates[1].primaryArtists.first())
        assertEquals(listOf("Guest Singer"), candidates[1].featuredArtists)
    }

    @Test
    fun resolveStreamPeelsSealedResponseAndRegistersSpec() = runBlocking {
        val initBytes = initFixture()
        val segmentBytes = segmentFixture(framesPerSegment = 3)
        var mockError: Throwable? = null
        val http = mockClient { req ->
            val url = req.url.toString()
            when {
                url.contains(CyanClient.SEARCH_PATH) -> jsonResponse(req, searchJson)
                url.startsWith("${CyanClient.ORIGIN}${CyanClient.DOWNLOAD_PATH}") -> {
                    runCatching {
                        val buffer = okio.Buffer()
                        req.body!!.writeTo(buffer)
                        val unpacked = CyanCrypto.unpackPacket(buffer.readUtf8())
                        assertEquals(clientPublic, unpacked.header.publicKeyBase64Url)
                        val sessionId = req.header("x-cyan-context")?.split(".")?.getOrNull(1)
                        val bindingJson = "[\"cyan-response\",1,\"POST\",\"${CyanClient.ORIGIN}\",\"${req.url.encodedPath}\",\"\",\"$sessionId\"]"
                        val plainMr = """{"track":{"asin":"B001ILJGKU"},"metadata":{},"stream":{"bit_depth":16,"sample_rate_hz":44100,"codec":"flac"}}"""
                        val resourceJson = """{"track_key":"00112233445566778899aabbccddeeff","cdn_url":"https://cdn.example.test/file","init_range":"0-1055","media_ranges":["1056-2111","2112-3167"]}"""
                        jsonResponse(
                            req,
                            """{"track":{"asin":"B001ILJGKU"},"metadata":{},"stream":{"bit_depth":16,"sample_rate_hz":44100,"codec":"flac","resource":"${sealedResource(resourceJson, plainMr, bindingJson)}"}}"""
                        )
                    }.fold(
                        onSuccess = { it },
                        onFailure = { failure ->
                            mockError = failure
                            jsonResponse(req, "{}", 500)
                        }
                    )
                }
                url.startsWith("https://cdn.example.test/file") -> {
                    val range = req.header("Range").orEmpty()
                    val start = range.substringAfter("bytes=").substringBefore('-').toLongOrNull() ?: 0L
                    if (start == 0L) binaryResponse(req, initBytes) else binaryResponse(req, segmentBytes)
                }
                else -> jsonResponse(req, "{}", 404)
            }
        }

        val provider = CyanAudioProvider(CyanClient({ http }, { 1_700_000_000_000L }, clientPair))
        val candidate = AlternativeTrackCandidate(
            providerId = "cyan",
            providerTrackId = "B001ILJGKU",
            title = "One More Time",
            primaryArtists = listOf("Daft Punk"),
            featuredArtists = emptyList(),
            album = "",
            durationSeconds = 320,
            explicit = null,
            isrc = "",
            mediaToken = "",
            releaseYear = 0
        )

        val outcome = provider.resolveStream(candidate)
        if (outcome !is ProviderStreamOutcome.Resolved) {
            val lastFailure = provider.health().first().lastFailure
            assertTrue(
                "unexpected outcome: $outcome, mockError: ${mockError?.toString() ?: "none"}, stage: $lastFailure",
                false
            )
        }

        val resolved = (outcome as ProviderStreamOutcome.Resolved).stream
        assertEquals("cyan", resolved.providerId)
        assertEquals("B001ILJGKU", resolved.providerTrackId)
        assertEquals(AudioQualityTier.LOSSLESS, resolved.tier)
        assertEquals("flac", resolved.container)
        assertEquals("audio/flac", resolved.mimeType)
        assertTrue(CyanStreamSpec.isCyanUri(resolved.url))

        val spec = CyanStreamRegistry.getFromUri(resolved.url)
        assertTrue(spec != null)
        assertEquals("B001ILJGKU", spec?.trackId)
        assertEquals(2, spec?.segmentCount)
        assertEquals(16, spec?.bitDepth)
        assertEquals(44100, spec?.sampleRateHz)
        assertEquals(42L + 3L * 100L * 2L, spec?.contentLength)
        assertArrayEquals(
            JumoContainer.hexToBytes("00112233445566778899aabbccddeeff"),
            spec?.contentKey
        )
    }

    @Test
    fun resolveStreamRejectsForeignCandidates() = runBlocking {
        val http = mockClient { req -> jsonResponse(req, "{}", 404) }
        val provider = CyanAudioProvider(CyanClient({ http }, { 1_700_000_000_000L }, clientPair))
        val candidate = AlternativeTrackCandidate(
            providerId = "other",
            providerTrackId = "B001ILJGKU",
            title = "One More Time",
            primaryArtists = listOf("Daft Punk"),
            featuredArtists = emptyList(),
            album = "",
            durationSeconds = 320,
            explicit = null,
            isrc = "",
            mediaToken = "",
            releaseYear = 0
        )
        val outcome = provider.resolveStream(candidate)
        assertTrue(outcome is ProviderStreamOutcome.Unavailable)
    }
}