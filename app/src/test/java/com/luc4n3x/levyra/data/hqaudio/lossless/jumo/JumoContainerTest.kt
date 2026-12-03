package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JumoContainerTest {

    private val contentKey = JumoContainer.hexToBytes("00112233445566778899aabbccddeeff")
    private val initBytes = JumoBase64Url.decode("AAAAFGZ0eXBtcDQybXA0MmlzbzYAAABxdXVpZMfHXfD92VHpj8IpceSs-NIAAAAAAIt3OAABPCIAAKxEEAIAAAAAAAAAAAAqZkxhQwAFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpAAACAAAAQgAAEgAAAAAjAAAkAAAAABhtb292AAAAAAAAAAAAAAAAAAAAAA")
    private val media1Bytes = JumoBase64Url.decode("AAAAGHN0eXAAAAAAAAAAAAAAAAAAAAAAAAAAVHV1aWQ7QhKSVvNfdZI2Y7aaH1KyAAAAAAAAAHQIAAADAAAAEhIAAAAAAAAAAAAAAAAAABYSAAABAAAAAAAAEAAAAAAVEgAAAQAAAAAAABABAAAAGG1vb2YAAAAAAAAAAAAAAAAAAAAAAAAASm1kYXRmcmFtZS1vbmUtcGxhaW4tYWGbQ-Osemjs7q6g0X6MBDawewNboDR1af3IbDSqFVMBVHXxRutm4YySJncvdGFpbDE")
    private val media2Bytes = JumoBase64Url.decode("AAAAGHN0eXAAAAAAAAAAAAAAAAAAAAAAAAAARHV1aWQ7QhKSVvNfdZI2Y7aaH1KyAAAAAAAAAGQIAAACAAAAEhIAAAAAAAAAAAAAAAAAABESAAABAAAAAAAAIAAAAAAYbW9vZgAAAAAAAAAAAAAAAAAAAAAAAAArbWRhdHNlZzItZnJhbWUtYS1wbGFpbkQnT30GHT1-NpmTNS-Ksl0O")
    private val expectedFlacBytes = JumoBase64Url.decode("ZkxhQ4AFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpZnJhbWUtb25lLXBsYWluLWFhZnJhbWUtdHdvLWVuY3J5cHRlZC1iYmZyYW1lLXRocmVlLWNyeXB0ZWQtY3RhaWwxc2VnMi1mcmFtZS1hLXBsYWluc2VnMi1mcmFtZS1iLWVuY3I")
    private val expectedMp3Bytes = JumoBase64Url.decode("ZnJhbWUtb25lLXBsYWluLWFhZnJhbWUtdHdvLWVuY3J5cHRlZC1iYmZyYW1lLXRocmVlLWNyeXB0ZWQtY3RhaWwxc2VnMi1mcmFtZS1hLXBsYWluc2VnMi1mcmFtZS1iLWVuY3I")

    @Test
    fun parseInitSyntheticFixtureReadsHeaderAndTable() {
        val initInfo = JumoContainer.parseInit(initBytes)
        assertEquals("flac", initInfo.kind)
        assertEquals(42, initInfo.header.size)
        assertEquals('f'.code.toByte(), initInfo.header[0])
        assertEquals(0x80, initInfo.header[4].toInt() and 0x80)
        assertEquals(2, initInfo.table.size)
        assertEquals(66L, initInfo.table[0].byteLength)
        assertEquals(35L, initInfo.table[1].byteLength)
        assertEquals(4608L, initInfo.table[0].sampleCount)
    }

    @Test
    fun parseSegmentSyntheticFixtureReadsFrames() {
        val layout = JumoContainer.parseSegment(media1Bytes)
        assertEquals(3, layout.frames.size)
        assertEquals(0, layout.frames[0].flags)
        assertEquals(1, layout.frames[1].flags)
        assertEquals(1, layout.frames[2].flags)
        assertEquals(18L, layout.frames[0].size)
        assertEquals(66, layout.mdatEnd - layout.dataStart)
    }

    @Test(expected = IOException::class)
    fun parseSegmentRejectsDataOffsetOutsideMedia() {
        val segment = media1Bytes.copyOf()
        val offsetAt = String(segment, Charsets.ISO_8859_1).indexOf("uuid") - 4 + 28
        segment[offsetAt] = 0xC0.toByte()
        segment[offsetAt + 1] = 0
        segment[offsetAt + 2] = 0
        segment[offsetAt + 3] = 0
        JumoContainer.parseSegment(segment)
    }

    @Test
    fun assembleStreamProducesExactFlacAndMp3Bytes() {
        val initInfo = JumoContainer.parseInit(initBytes)
        val mediaSegments = listOf(media1Bytes, media2Bytes)

        val assembledFlac = JumoContainer.assembleStream(initInfo, mediaSegments, contentKey, "6")
        assertArrayEquals(expectedFlacBytes, assembledFlac)

        val assembledMp3 = JumoContainer.assembleStream(initInfo, mediaSegments, contentKey, "5")
        assertArrayEquals(expectedMp3Bytes, assembledMp3)
    }
}
