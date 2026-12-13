package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.PlaylistAlbumEntry
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.levyraBarTabs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModePolicyTest {

    @After
    fun tearDown() {
        LocalModePolicy.resetForTest(false)
    }

    @Test
    fun localModeDefaultsOffAndPreservesStandardNavigation() {
        LocalModePolicy.resetForTest(false)
        assertFalse(LocalModePolicy.isEnabled())
        assertEquals(LevyraTab.Explore, coerceTabForLocalMode(LevyraTab.Explore, localMode = false))
        assertEquals(LevyraTab.Radio, coerceTabForLocalMode(LevyraTab.Radio, localMode = false))
        assertEquals(
            listOf(LevyraTab.Home, LevyraTab.Search, LevyraTab.Explore, LevyraTab.Library),
            levyraBarTabs(
                listOf(LevyraTab.Home, LevyraTab.Search, LevyraTab.Explore, LevyraTab.Library),
                radioReplacesSearch = false,
                localMode = false
            )
        )
    }

    @Test
    fun localModeHidesExploreAndRadioAcrossAllSkinNavigationOrders() {
        val standardOrder = listOf(LevyraTab.Home, LevyraTab.Search, LevyraTab.Explore, LevyraTab.Library)
        assertEquals(
            listOf(LevyraTab.Home, LevyraTab.Search, LevyraTab.Library),
            levyraBarTabs(standardOrder, radioReplacesSearch = true, localMode = true)
        )
        assertEquals(
            listOf(LevyraTab.Library, LevyraTab.Home, LevyraTab.Search),
            localModeBarTabs(listOf(LevyraTab.Library, LevyraTab.Explore, LevyraTab.Home))
        )
        assertEquals(LevyraTab.Home, coerceTabForLocalMode(LevyraTab.Explore, localMode = true))
        assertEquals(LevyraTab.Home, coerceTabForLocalMode(LevyraTab.Radio, localMode = true))
        assertEquals(LevyraTab.Search, coerceTabForLocalMode(LevyraTab.Search, localMode = true))
        assertEquals(LevyraTab.Library, coerceTabForLocalMode(LevyraTab.Library, localMode = true))
    }

    @Test
    fun playableTrackFilterAllowsOnlyLocalAndDownloadedAudio() {
        val localDeviceTrack = sampleTrack(
            id = "local:external:10",
            streamUrl = "content://media/external/audio/media/10",
            source = LOCAL_MEDIA_SOURCE
        )
        val fileUriTrack = sampleTrack(
            id = "file-1",
            streamUrl = "file:///storage/emulated/0/Music/song.flac",
            source = ""
        )
        val offlineDownloadedTrack = sampleTrack(
            id = "yt-downloaded",
            streamUrl = "",
            source = "YouTube"
        )
        val remoteOnlyTrack = sampleTrack(
            id = "yt-remote-1",
            streamUrl = "https://example.invalid/stream.m4a",
            source = "YouTube"
        )
        val liveRadioTrack = sampleTrack(
            id = "live-radio:station-1",
            streamUrl = "https://radio.example.invalid/live",
            source = "Live Radio"
        )

        val downloadedIds = setOf("yt-downloaded")
        assertTrue(isLocalModePlayableTrack(localDeviceTrack, downloadedIds))
        assertTrue(isLocalModePlayableTrack(fileUriTrack, downloadedIds))
        assertTrue(isLocalModePlayableTrack(offlineDownloadedTrack, downloadedIds))
        assertFalse(isLocalModePlayableTrack(remoteOnlyTrack, downloadedIds))
        assertFalse(isLocalModePlayableTrack(liveRadioTrack, downloadedIds))
    }

    @Test
    fun playlistFilteringKeepsLocalTracksAndEmptyPlaylistsWhileHidingRemoteOnlyPlaylists() {
        val localTrack = sampleTrack(
            id = "local:external:20",
            streamUrl = "content://media/external/audio/media/20",
            source = LOCAL_MEDIA_SOURCE
        )
        val remoteTrack = sampleTrack(
            id = "yt-only",
            streamUrl = "",
            source = "YouTube"
        )
        val mixed = Playlist(
            id = "pl-mixed",
            name = "Mixed",
            coverUrl = "",
            tracks = listOf(localTrack, remoteTrack),
            createdAt = 1L,
            updatedAt = 1L
        )
        val remoteOnly = Playlist(
            id = "pl-remote",
            name = "Remote",
            coverUrl = "",
            tracks = listOf(remoteTrack),
            createdAt = 1L,
            updatedAt = 1L
        )
        val newlyCreatedEmpty = Playlist(
            id = "pl-empty",
            name = "New Local",
            coverUrl = "",
            tracks = emptyList(),
            createdAt = 1L,
            updatedAt = 1L
        )

        val filteredMixed = filterLocalModePlaylist(mixed)
        assertNotNull(filteredMixed)
        assertEquals(listOf(localTrack), filteredMixed!!.tracks)
        assertNull(filterLocalModePlaylist(remoteOnly))
        assertNotNull(filterLocalModePlaylist(newlyCreatedEmpty))

        val visible = filterLocalModePlaylists(listOf(mixed, remoteOnly, newlyCreatedEmpty))
        assertEquals(listOf("pl-mixed", "pl-empty"), visible.map { it.id })
    }

    @Test
    fun playlistFilteringKeepsDownloadedAlbumSongsAndReanchorsAlbums() {
        val remoteTrack = sampleTrack(id = "yt-only", streamUrl = "", source = "YouTube")
        val downloadedSong = sampleTrack(id = "album-1", streamUrl = "", source = "YouTube")
        val missingSong = sampleTrack(id = "album-2", streamUrl = "", source = "YouTube")
        val album = PlaylistAlbumEntry(
            entryId = "entry",
            album = AlbumHit(title = "Album", artist = "Artist", year = "", thumbnailUrl = "", query = ""),
            tracks = listOf(downloadedSong, missingSong),
            trackOffset = 1,
            addedAt = 1L
        )
        val playlist = Playlist(
            id = "pl-album",
            name = "Albums",
            coverUrl = "",
            tracks = listOf(remoteTrack),
            createdAt = 1L,
            updatedAt = 1L,
            albums = listOf(album)
        )

        val filtered = filterLocalModePlaylist(playlist, downloadedTrackIds = setOf("album-1"))

        assertNotNull(filtered)
        assertTrue(filtered!!.tracks.isEmpty())
        assertEquals(listOf(album.copy(tracks = listOf(downloadedSong), trackOffset = 0)), filtered.albums)
        assertNull(filterLocalModePlaylist(playlist))
    }

    @Test
    fun settingsCategoryFilterHidesOnlineCategoriesAndKeepsLocalOnes() {
        assertTrue(isLocalModeSettingsCategoryAllowed("skins"))
        assertTrue(isLocalModeSettingsCategoryAllowed("design"))
        assertTrue(isLocalModeSettingsCategoryAllowed("player"))
        assertTrue(isLocalModeSettingsCategoryAllowed("audio"))
        assertTrue(isLocalModeSettingsCategoryAllowed("backup"))
        assertTrue(isLocalModeSettingsCategoryAllowed("system"))
        assertTrue(isLocalModeSettingsCategoryAllowed("app"))

        assertFalse(isLocalModeSettingsCategoryAllowed("home"))
        assertFalse(isLocalModeSettingsCategoryAllowed("content"))
        assertFalse(isLocalModeSettingsCategoryAllowed("downloads"))
        assertFalse(isLocalModeSettingsCategoryAllowed("youtube_music"))
        assertFalse(isLocalModeSettingsCategoryAllowed("integrations"))
        assertFalse(isLocalModeSettingsCategoryAllowed("network"))
    }

    private fun sampleTrack(
        id: String,
        streamUrl: String,
        source: String
    ): Track = Track(
        id = id,
        title = "Title",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        streamUrl = streamUrl,
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = source,
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )
}
