package com.luc4n3x.levyra.feature.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveRadioArtworkProviderTest {
    private val name = "0123456789abcdef".repeat(4)

    @Test
    fun storedArtworkIsSharedThroughTheAppContentAuthority() {
        val uri = liveRadioArtworkUri("com.luc4n3x.levyra.debug", name)

        assertEquals("content://com.luc4n3x.levyra.debug.live-radio-artwork/$name", uri)
        assertTrue(isLiveRadioArtworkContentUri(uri))
    }

    @Test
    fun onlyStoredArtworkNamesAreServed() {
        assertEquals(name, liveRadioArtworkFileName(name))
        assertNull(liveRadioArtworkFileName("../shared_prefs/levyra.xml"))
        assertNull(liveRadioArtworkFileName(name.uppercase()))
        assertNull(liveRadioArtworkFileName(name.dropLast(1)))
        assertNull(liveRadioArtworkFileName(null))
    }

    @Test
    fun otherContentUrisAreNotTreatedAsRadioArtwork() {
        assertFalse(isLiveRadioArtworkContentUri("content://media/external/audio/albumart/12"))
        assertFalse(isLiveRadioArtworkContentUri("content://com.luc4n3x.levyra.live-radio-artwork/../$name"))
        assertFalse(isLiveRadioArtworkContentUri("https://cdn.radio.example/$name"))
    }
}
