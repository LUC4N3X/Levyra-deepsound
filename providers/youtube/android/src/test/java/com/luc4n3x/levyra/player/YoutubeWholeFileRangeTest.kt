package com.luc4n3x.levyra.player

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeWholeFileRangeTest {
    private val unknownLength = C.LENGTH_UNSET.toLong()

    @Test
    fun `a whole file is asked with an explicit range`() {
        assertEquals(mapOf("Range" to "bytes=0-"), wholeFileRangeHeaders(0L, unknownLength))
    }

    @Test
    fun `a partial read keeps the range the http client writes`() {
        assertEquals(emptyMap<String, String>(), wholeFileRangeHeaders(3_716L, unknownLength))
        assertEquals(emptyMap<String, String>(), wholeFileRangeHeaders(0L, 65_536L))
    }
}
