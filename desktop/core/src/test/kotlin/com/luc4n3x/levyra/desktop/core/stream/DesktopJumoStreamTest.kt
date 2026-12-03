package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoBase64Url
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamSpec
import java.io.ByteArrayOutputStream
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopJumoStreamTest {
    private val initBytes = JumoBase64Url.decode("AAAAFGZ0eXBtcDQybXA0MmlzbzYAAABxdXVpZMfHXfD92VHpj8IpceSs-NIAAAAAAIt3OAABPCIAAKxEEAIAAAAAAAAAAAAqZkxhQwAFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpAAACAAAAQgAAEgAAAAAjAAAkAAAAABhtb292AAAAAAAAAAAAAAAAAAAAAA")
    private val segments = mapOf(
        "1" to JumoBase64Url.decode("AAAAGHN0eXAAAAAAAAAAAAAAAAAAAAAAAAAAVHV1aWQ7QhKSVvNfdZI2Y7aaH1KyAAAAAAAAAHQIAAADAAAAEhIAAAAAAAAAAAAAAAAAABYSAAABAAAAAAAAEAAAAAAVEgAAAQAAAAAAABABAAAAGG1vb2YAAAAAAAAAAAAAAAAAAAAAAAAASm1kYXRmcmFtZS1vbmUtcGxhaW4tYWGbQ-Osemjs7q6g0X6MBDawewNboDR1af3IbDSqFVMBVHXxRutm4YySJncvdGFpbDE"),
        "2" to JumoBase64Url.decode("AAAAGHN0eXAAAAAAAAAAAAAAAAAAAAAAAAAARHV1aWQ7QhKSVvNfdZI2Y7aaH1KyAAAAAAAAAGQIAAACAAAAEhIAAAAAAAAAAAAAAAAAABESAAABAAAAAAAAIAAAAAAYbW9vZgAAAAAAAAAAAAAAAAAAAAAAAAArbWRhdHNlZzItZnJhbWUtYS1wbGFpbkQnT30GHT1-NpmTNS-Ksl0O")
    )
    private val expectedFlac = JumoBase64Url.decode("ZkxhQ4AFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpZnJhbWUtb25lLXBsYWluLWFhZnJhbWUtdHdvLWVuY3J5cHRlZC1iYmZyYW1lLXRocmVlLWNyeXB0ZWQtY3RhaWwxc2VnMi1mcmFtZS1hLXBsYWluc2VnMi1mcmFtZS1iLWVuY3I")
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val body = segments.getValue(request.url.queryParameter("segment")!!)
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(body.toResponseBody("application/octet-stream".toMediaType())).build()
    }.build()
    private val stream = DesktopJumoStream { client }
    private val spec = JumoContainer.parseInit(initBytes).let { init ->
        JumoStreamSpec("manifest", "track", "album", "6", "6",
            JumoContainer.hexToBytes("00112233445566778899aabbccddeeff"),
            "https://example.invalid/media?segment=\$SEGMENT\$", init.table.size, init,
            0, init.bitDepth, init.sampleRateHz, init.totalAudioBytes, Long.MAX_VALUE)
    }

    private fun served(start: Long, end: Long): ByteArray =
        ByteArrayOutputStream().also { stream.write(spec, start, end, it) }.toByteArray()

    @Test
    fun servesDecryptedFlacAcrossSegments() {
        assertEquals(expectedFlac.size.toLong(), spec.contentLength)
        assertArrayEquals(expectedFlac, served(0, spec.contentLength - 1))
    }

    @Test
    fun servesByteRangesInsideAndAcrossSegments() {
        assertArrayEquals(expectedFlac.copyOfRange(10, 50), served(10, 49))
        assertArrayEquals(expectedFlac.copyOfRange(100, expectedFlac.size), served(100, spec.contentLength - 1))
    }

    @Test
    fun parsesRangeHeaders() {
        assertEquals(0L to 99L, DesktopJumoStream.byteRange(null, 100))
        assertEquals(10L to 99L, DesktopJumoStream.byteRange("bytes=10-", 100))
        assertEquals(90L to 99L, DesktopJumoStream.byteRange("bytes=-10", 100))
        assertEquals(5L to 99L, DesktopJumoStream.byteRange("bytes=5-500", 100))
        assertNull(DesktopJumoStream.byteRange("bytes=100-", 100))
        assertNull(DesktopJumoStream.byteRange("bytes=-", 100))
    }
}
