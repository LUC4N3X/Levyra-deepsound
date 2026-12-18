package com.luc4n3x.levyra.feature.radio

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LiveRadioArtworkProviderTest {
    @get:Rule
    val temporary = TemporaryFolder()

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

    @Test
    fun providerReadsOnlyStoredArtworkFromTheSharedFolder() {
        val cacheDir = temporary.newFolder("cache")
        val stored = File(cacheDir, LIVE_RADIO_ARTWORK_DIRECTORY).apply { mkdirs() }.resolve(name)
        stored.writeBytes(byteArrayOf(1, 2, 3))

        assertEquals(stored, servedLiveRadioArtwork(cacheDir, name, "r"))
        assertNull(servedLiveRadioArtwork(cacheDir, name, "w"))
        assertNull(servedLiveRadioArtwork(cacheDir, name, "rw"))
        assertNull(servedLiveRadioArtwork(cacheDir, "b".repeat(64), "r"))
        assertNull(servedLiveRadioArtwork(cacheDir, "../$LIVE_RADIO_ARTWORK_DIRECTORY/$name", "r"))
    }

    @Test
    fun providerNeverServesArtworkCachedBeforeSharing() {
        val cacheDir = temporary.newFolder("cache")
        File(cacheDir, "live-radio-artwork").apply { mkdirs() }.resolve(name).writeBytes(byteArrayOf(1))

        assertNull(servedLiveRadioArtwork(cacheDir, name, "r"))
    }

    @Test
    fun missingCachedLogoIsReportedSoTheStationLogoIsFetchedAgain() {
        val cacheDir = temporary.newFolder("cache")
        val uri = liveRadioArtworkUri("com.luc4n3x.levyra", name)
        val legacy = File(cacheDir, "live-radio-artwork").apply { mkdirs() }.resolve(name)

        assertNull(cachedLiveRadioArtworkFile(cacheDir, uri))
        assertNull(cachedLiveRadioArtworkFile(cacheDir, legacy.toURI().toString()))

        val stored = File(cacheDir, LIVE_RADIO_ARTWORK_DIRECTORY).apply { mkdirs() }.resolve(name)
        stored.writeBytes(byteArrayOf(1))
        legacy.writeBytes(byteArrayOf(1))

        assertEquals(stored, cachedLiveRadioArtworkFile(cacheDir, uri))
        assertEquals(legacy, cachedLiveRadioArtworkFile(cacheDir, legacy.toURI().toString()))
        assertNull(cachedLiveRadioArtworkFile(cacheDir, "https://cdn.radio.example/logo.png"))
    }
}
