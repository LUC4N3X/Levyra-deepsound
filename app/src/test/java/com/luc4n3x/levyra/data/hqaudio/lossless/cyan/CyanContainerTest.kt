package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoContainer
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoCrypto
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CyanContainerTest {

    private val contentKey = JumoContainer.hexToBytes("00112233445566778899aabbccddeeff")

    private fun u32(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte()
    )

    private fun box(type: String, payload: ByteArray): ByteArray =
        u32(8 + payload.size) + type.toByteArray(Charsets.US_ASCII) + payload

    private fun streamInfoFixture(): ByteArray {
        val si = ByteArray(34)
        si[0] = 0x03
        si[1] = 0x72
        si[2] = 0x03
        si[3] = 0x72
        si[10] = 0x0A
        si[11] = 0xC4.toByte()
        si[12] = 0x42
        si[13] = 0xF0.toByte()
        si[14] = 0x00
        si[15] = 0x01
        si[16] = 0x58
        si[17] = 0x88.toByte()
        return si
    }

    private fun initFixture(): ByteArray {
        val ftyp = box("ftyp", "mp42".toByteArray(Charsets.US_ASCII) + u32(0) +
            "mp42".toByteArray(Charsets.US_ASCII) + "isom".toByteArray(Charsets.US_ASCII))
        val dflaPayload = u32(0) + u32(0x80000022.toInt()) + streamInfoFixture()
        val dfla = box("dfLa", dflaPayload)
        return ftyp + box("moov", dfla)
    }

    private fun segmentFixture(frames: List<ByteArray>, ivs: List<ByteArray>? = null): ByteArray {
        val trunEntries = ByteArrayOutputStream()
        for (frame in frames) trunEntries.write(u32(frame.size))
        val trunPayload = u32(0x200) + u32(frames.size) + trunEntries.toByteArray()
        val trun = box("trun", trunPayload)
        val sencPayload = if (ivs != null) {
            val ivBytes = ByteArrayOutputStream()
            for (iv in ivs) ivBytes.write(iv)
            u32(0) + u32(frames.size) + ivBytes.toByteArray()
        } else {
            byteArrayOf(0, 0, 0, 0) + u32(0)
        }
        val senc = box("senc", sencPayload)
        val moof = box("moof", box("traf", trun + senc))
        val mdatPayload = ByteArrayOutputStream().apply { for (frame in frames) write(frame) }.toByteArray()
        return moof + box("mdat", mdatPayload)
    }

    @Test
    fun parseInitReadsFlacHeaderAndStreamInfo() {
        val info = CyanContainer.parseInit(initFixture())
        assertEquals(42, info.header.size)
        assertEquals('f'.code.toByte(), info.header[0])
        assertEquals('L'.code.toByte(), info.header[1])
        assertEquals('a'.code.toByte(), info.header[2])
        assertEquals('C'.code.toByte(), info.header[3])
        assertEquals(0x80, info.header[4].toInt() and 0x80)
        assertEquals(44100, info.sampleRateHz)
        assertEquals(2, info.channels)
        assertEquals(16, info.bitDepth)
        assertEquals(88200L, info.totalSamples)
        assertTrue(info.table.isEmpty())
    }

    @Test(expected = IOException::class)
    fun parseInitRejectsSegmentWithoutDfla() {
        val ftyp = box("ftyp", "mp42".toByteArray(Charsets.US_ASCII) + u32(0) +
            "mp42".toByteArray(Charsets.US_ASCII) + "isom".toByteArray(Charsets.US_ASCII))
        CyanContainer.parseInit(ftyp)
    }

    @Test
    fun parseSegmentInfoReadsTrunSizesAndSampleIvs() {
        val frames = listOf(byteArrayOf(0x01, 0x02, 0x03, 0x04), byteArrayOf(0x05, 0x06, 0x07, 0x08))
        val ivs = listOf(
            byteArrayOf(0x10, 0x20, 0x30, 0x40, 0x50, 0x60, 0x70, 0x01),
            byteArrayOf(0x11, 0x21, 0x31, 0x41, 0x51, 0x61, 0x71, 0x02)
        )
        val segment = segmentFixture(frames, ivs)
        val info = CyanContainer.parseSegmentInfo(segment)
        assertEquals(2, info.sampleCount)
        assertEquals(4, info.frameSizes[0])
        assertEquals(4, info.frameSizes[1])
        assertTrue(info.encrypted)
        assertEquals(16, info.ivs?.size)
        assertEquals(0x10, info.ivs!![0].toInt() and 0xFF)
        assertEquals(1, info.ivs[7].toInt() and 0xFF)
        assertEquals(0x11, info.ivs[8].toInt() and 0xFF)
        assertEquals(segment.size, info.mdatEnd)
    }

    @Test
    fun parseSegmentInfoMarksSyncedFramesAsPlain() {
        val frames = listOf(
            byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x79, 0x18, 1, 2, 3),
            byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x79, 0x18, 4, 5, 6)
        )
        val info = CyanContainer.parseSegmentInfo(segmentFixture(frames))
        assertFalse(info.encrypted)
    }

    @Test
    fun decryptSegmentRestoresFramesForEncryptedAndPlainSegments() {
        val frameA = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55, 0x66)
        val frameB = byteArrayOf(0x77.toByte(), 0x88.toByte(), 0x99.toByte(), 0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte())
        val ivA = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val ivB = byteArrayOf(9, 10, 11, 12, 13, 14, 15, 16)

        val encryptedFrameA = JumoCrypto.decryptFrame(contentKey, ivA, frameA)
        val encryptedFrameB = JumoCrypto.decryptFrame(contentKey, ivB, frameB)
        val encryptedSegment = segmentFixture(listOf(encryptedFrameA, encryptedFrameB), listOf(ivA, ivB))
        val encryptedInfo = CyanContainer.parseSegmentInfo(encryptedSegment)
        assertTrue(encryptedInfo.encrypted)

        val decrypted = CyanContainer.decryptSegment(encryptedSegment, contentKey, encryptedInfo)
        assertArrayEquals(frameA, decrypted.copyOfRange(0, 6))
        assertArrayEquals(frameB, decrypted.copyOfRange(6, 12))
        assertEquals(12, decrypted.size)

        val plainFrames = listOf(
            byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 1, 2, 3, 4),
            byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 5, 6, 7, 8)
        )
        val plainSegment = segmentFixture(plainFrames)
        val plainInfo = CyanContainer.parseSegmentInfo(plainSegment)
        assertFalse(plainInfo.encrypted)
        val plainDecrypted = CyanContainer.decryptSegment(plainSegment, contentKey, plainInfo)
        assertArrayEquals(plainFrames[0] + plainFrames[1], plainDecrypted)
    }
}