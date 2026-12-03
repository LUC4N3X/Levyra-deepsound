package com.luc4n3x.levyra.player.jumo

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoBase64Url
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamRegistry
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamSpec
import java.io.ByteArrayOutputStream
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@UnstableApi
class JumoDataSourceTest {

    private val contentKey = JumoContainer.hexToBytes("00112233445566778899aabbccddeeff")
    private val initBytes = JumoBase64Url.decode("AAAAFGZ0eXBtcDQybXA0MmlzbzYAAABxdXVpZMfHXfD92VHpj8IpceSs-NIAAAAAAIt3OAABPCIAAKxEEAIAAAAAAAAAAAAqZkxhQwAFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpAAACAAAAQgAAEgAAAAAjAAAkAAAAABhtb292AAAAAAAAAAAAAAAAAAAAAA")
    private val media1Bytes = JumoBase64Url.decode("AAAAGHN0eXAAAAAAAAAAAAAAAAAAAAAAAAAAVHV1aWQ7QhKSVvNfdZI2Y7aaH1KyAAAAAAAAAHQIAAADAAAAEhIAAAAAAAAAAAAAAAAAABYSAAABAAAAAAAAEAAAAAAVEgAAAQAAAAAAABABAAAAGG1vb2YAAAAAAAAAAAAAAAAAAAAAAAAASm1kYXRmcmFtZS1vbmUtcGxhaW4tYWGbQ-Osemjs7q6g0X6MBDawewNboDR1af3IbDSqFVMBVHXxRutm4YySJncvdGFpbDE")
    private val media2Bytes = JumoBase64Url.decode("AAAAGHN0eXAAAAAAAAAAAAAAAAAAAAAAAAAARHV1aWQ7QhKSVvNfdZI2Y7aaH1KyAAAAAAAAAGQIAAACAAAAEhIAAAAAAAAAAAAAAAAAABESAAABAAAAAAAAIAAAAAAYbW9vZgAAAAAAAAAAAAAAAAAAAAAAAAArbWRhdHNlZzItZnJhbWUtYS1wbGFpbkQnT30GHT1-NpmTNS-Ksl0O")
    private val expectedFlacBytes = JumoBase64Url.decode("ZkxhQ4AFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpZnJhbWUtb25lLXBsYWluLWFhZnJhbWUtdHdvLWVuY3J5cHRlZC1iYmZyYW1lLXRocmVlLWNyeXB0ZWQtY3RhaWwxc2VnMi1mcmFtZS1hLXBsYWluc2VnMi1mcmFtZS1iLWVuY3I")

    private fun mockClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                val bytes = when {
                    url.contains("s=1") -> media1Bytes
                    url.contains("s=2") -> media2Bytes
                    else -> ByteArray(0)
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(bytes.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()
    }

    private fun registerFixtureStream(): String {
        val initInfo = JumoContainer.parseInit(initBytes)
        val spec = JumoStreamSpec(
            manifestId = "fixture_test_stream",
            trackId = "9140024",
            albumId = "0886443927087",
            formatId = "6",
            effectiveFormat = "6",
            contentKey = contentKey,
            urlTemplate = "https://streaming-qobuz-sec.akamaized.net/file?s=${'$'}SEGMENT${'$'}",
            segmentCount = 2,
            initInfo = initInfo,
            durationSeconds = 320,
            bitDepth = initInfo.bitDepth,
            sampleRateHz = initInfo.sampleRateHz,
            contentLength = initInfo.totalAudioBytes,
            expiresAtMs = System.currentTimeMillis() + 60_000L
        )
        return JumoStreamRegistry.register(spec)
    }

    @Test
    fun dataSourceStreamsProgressivelyAndMatchesDecryptedFlac() {
        val streamUri = registerFixtureStream()
        val mockUri = mock(Uri::class.java)
        `when`(mockUri.toString()).thenReturn(streamUri)
        val dataSource = JumoDataSource(mockClient())

        val dataSpec = DataSpec.Builder()
            .setUri(mockUri)
            .build()

        val length = dataSource.open(dataSpec)
        assertEquals(expectedFlacBytes.size.toLong(), length)

        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16)
        while (true) {
            val read = dataSource.read(buffer, 0, buffer.size)
            if (read <= 0) break
            out.write(buffer, 0, read)
        }
        dataSource.close()

        assertArrayEquals(expectedFlacBytes, out.toByteArray())
    }

    @Test
    fun dataSourceSeekAccuratelyStartsAtTargetPosition() {
        val streamUri = registerFixtureStream()
        val mockUri = mock(Uri::class.java)
        `when`(mockUri.toString()).thenReturn(streamUri)
        val dataSource = JumoDataSource(mockClient())

        val seekOffset = 42L
        val dataSpec = DataSpec.Builder()
            .setUri(mockUri)
            .setPosition(seekOffset)
            .build()

        val length = dataSource.open(dataSpec)
        val expectedLength = (expectedFlacBytes.size - seekOffset).toInt()
        assertEquals(expectedLength.toLong(), length)

        val out = ByteArrayOutputStream()
        val buffer = ByteArray(32)
        while (true) {
            val read = dataSource.read(buffer, 0, buffer.size)
            if (read <= 0) break
            out.write(buffer, 0, read)
        }
        dataSource.close()

        val expectedSlice = expectedFlacBytes.copyOfRange(seekOffset.toInt(), expectedFlacBytes.size)
        assertArrayEquals(expectedSlice, out.toByteArray())
    }
}
