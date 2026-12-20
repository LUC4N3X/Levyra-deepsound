package com.luc4n3x.levyra.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerMotionSuspendedTest {
    private fun suspended(
        playerAboveDetail: Boolean = false,
        showLyrics: Boolean = false,
        showQueue: Boolean = false,
        showAmbient: Boolean = false,
        showLyricsStudio: Boolean = false,
        showThemeStudio: Boolean = false,
        showHomeStudio: Boolean = false,
        showJam: Boolean = false,
        showRecognition: Boolean = false,
        showYourSound: Boolean = false,
        showListeningInsights: Boolean = false,
        showListeningRecap: Boolean = false,
        showDownloadsFolder: Boolean = false,
        showComments: Boolean = false,
        showAlbum: Boolean = false,
        showArtist: Boolean = false,
        openPlaylist: Boolean = false,
        playlistHitPreview: Boolean = false,
        sharedMediaPreview: Boolean = false,
        moodJourneyOpen: Boolean = false,
        musicExperienceOpen: Boolean = false
    ) = playerMotionSuspended(
        playerAboveDetail = playerAboveDetail,
        showLyrics = showLyrics,
        showQueue = showQueue,
        showAmbient = showAmbient,
        showLyricsStudio = showLyricsStudio,
        showThemeStudio = showThemeStudio,
        showHomeStudio = showHomeStudio,
        showJam = showJam,
        showRecognition = showRecognition,
        showYourSound = showYourSound,
        showListeningInsights = showListeningInsights,
        showListeningRecap = showListeningRecap,
        showDownloadsFolder = showDownloadsFolder,
        showComments = showComments,
        showAlbum = showAlbum,
        showArtist = showArtist,
        openPlaylist = openPlaylist,
        playlistHitPreview = playlistHitPreview,
        sharedMediaPreview = sharedMediaPreview,
        moodJourneyOpen = moodJourneyOpen,
        musicExperienceOpen = musicExperienceOpen
    )

    @Test
    fun `active when nothing covers the player`() {
        assertFalse(suspended())
    }

    @Test
    fun `suspended when portrait overlays cover the player`() {
        assertTrue(suspended(showLyrics = true))
        assertTrue(suspended(showQueue = true))
        assertTrue(suspended(showAmbient = true))
        assertTrue(suspended(showLyricsStudio = true))
        assertTrue(suspended(showJam = true))
        assertTrue(suspended(showRecognition = true))
        assertTrue(suspended(showComments = true))
        assertTrue(suspended(musicExperienceOpen = true))
    }

    @Test
    fun `detail sheets suspend only when player is below them`() {
        assertTrue(suspended(playerAboveDetail = false, showAlbum = true))
        assertTrue(suspended(playerAboveDetail = false, showArtist = true))
        assertFalse(suspended(playerAboveDetail = true, showAlbum = true))
        assertFalse(suspended(playerAboveDetail = true, showArtist = true))
    }
}
