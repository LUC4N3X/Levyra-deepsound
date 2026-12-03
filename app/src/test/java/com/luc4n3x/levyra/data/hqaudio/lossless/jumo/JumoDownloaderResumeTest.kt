package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import org.junit.Assert.assertEquals
import org.junit.Test

class JumoDownloaderResumeTest {
    private val lengths = listOf(100L, 200L, 300L)

    @Test
    fun startsOverWhenOnlyTheHeaderIsWritten() {
        assertEquals(0, completedJumoSegments(lengths, headerBytes = 42L, existingBytes = 42L))
    }

    @Test
    fun keepsOnlyWholeSegments() {
        assertEquals(1, completedJumoSegments(lengths, headerBytes = 42L, existingBytes = 42L + 100L + 150L))
        assertEquals(2, completedJumoSegments(lengths, headerBytes = 42L, existingBytes = 42L + 300L))
    }

    @Test
    fun reportsAFinishedFile() {
        assertEquals(3, completedJumoSegments(lengths, headerBytes = 0L, existingBytes = 600L))
    }
}
