package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.PlaylistAlbumEntry
import com.luc4n3x.levyra.domain.PlaylistItem
import com.luc4n3x.levyra.domain.items
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LocalModePolicy {
    private val initialized = AtomicBoolean(false)
    private val _enabled = MutableStateFlow(false)

    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun isEnabled(): Boolean = _enabled.value

    fun initialize(context: Context): Boolean {
        val current = LevyraPreferences(context.applicationContext).localModeEnabled()
        if (initialized.compareAndSet(false, true)) {
            _enabled.value = current
        }
        return _enabled.value
    }

    fun syncFromPreferences(context: Context): Boolean {
        val current = LevyraPreferences(context.applicationContext).localModeEnabled()
        initialized.set(true)
        _enabled.value = current
        return current
    }

    fun setEnabled(context: Context, value: Boolean) {
        initialized.set(true)
        _enabled.value = value
        LevyraPreferences(context.applicationContext).setLocalModeEnabled(value)
    }

    internal fun publish(value: Boolean) {
        initialized.set(true)
        _enabled.value = value
    }

    internal fun resetForTest(value: Boolean = false) {
        initialized.set(true)
        _enabled.value = value
    }
}

private val LocalModeAllowedTabs = listOf(LevyraTab.Home, LevyraTab.Search, LevyraTab.Library)

private val LocalModeHiddenSettingsCategories = setOf(
    "home",
    "content",
    "downloads",
    "youtube_music",
    "integrations",
    "network"
)

internal fun isLocalModePlayableTrack(
    track: Track,
    downloadedTrackIds: Set<String> = emptySet(),
    localTrackIds: Set<String> = emptySet()
): Boolean {
    if (track.isLiveRadio()) return false
    if (track.isPersonalCollectionTrack()) return track.id.isNotBlank() && track.id in downloadedTrackIds
    val rawStream = track.withoutPreferredLocalStream().streamUrl.trim()
    if (isLocalPlaybackUri(rawStream)) return true
    if (track.source.equals(LOCAL_MEDIA_SOURCE, ignoreCase = true)) return true
    if (localMediaIdentityKey(track) != null) return true
    if (track.id.isNotBlank() && (track.id in downloadedTrackIds || track.id in localTrackIds)) return true
    return false
}

internal fun filterLocalModeTracks(
    tracks: List<Track>,
    downloadedTrackIds: Set<String> = emptySet(),
    localTrackIds: Set<String> = emptySet()
): List<Track> = tracks.filter { isLocalModePlayableTrack(it, downloadedTrackIds, localTrackIds) }

internal fun filterLocalModePlaylist(
    playlist: Playlist,
    downloadedTrackIds: Set<String> = emptySet(),
    localTrackIds: Set<String> = emptySet()
): Playlist? {
    val isPureEmpty = playlist.tracks.isEmpty() && playlist.albums.isEmpty()
    if (isPureEmpty) return playlist
    val items = localModePlaylistItems(playlist.items()) { isLocalModePlayableTrack(it, downloadedTrackIds, localTrackIds) }
    if (items.isEmpty()) return null
    val tracks = ArrayList<Track>()
    val albums = ArrayList<PlaylistAlbumEntry>()
    items.forEach { item ->
        when (item) {
            is PlaylistItem.Song -> tracks += item.track
            is PlaylistItem.Album -> albums += item.entry.copy(trackOffset = tracks.size)
        }
    }
    return playlist.copy(tracks = tracks, albums = albums)
}

internal fun localModePlaylistItems(items: List<PlaylistItem>, allowed: (Track) -> Boolean): List<PlaylistItem> =
    items.mapNotNull { item ->
        when (item) {
            is PlaylistItem.Song -> item.takeIf { allowed(it.track) }
            is PlaylistItem.Album -> item.entry.tracks.filter(allowed)
                .takeIf { it.isNotEmpty() }
                ?.let { PlaylistItem.Album(item.entry.copy(tracks = it)) }
        }
    }

internal fun filterLocalModePlaylists(
    playlists: List<Playlist>,
    downloadedTrackIds: Set<String> = emptySet(),
    localTrackIds: Set<String> = emptySet()
): List<Playlist> = playlists.mapNotNull { filterLocalModePlaylist(it, downloadedTrackIds, localTrackIds) }

internal fun localModeBarTabs(order: List<LevyraTab>): List<LevyraTab> {
    val preferred = order.filter { it in LocalModeAllowedTabs }.distinct()
    val missing = LocalModeAllowedTabs.filterNot { it in preferred }
    return preferred + missing
}

internal fun coerceTabForLocalMode(tab: LevyraTab, localMode: Boolean): LevyraTab =
    if (localMode && (tab == LevyraTab.Explore || tab == LevyraTab.Radio)) LevyraTab.Home else tab

internal fun isLocalModeSettingsCategoryAllowed(categoryId: String): Boolean =
    categoryId !in LocalModeHiddenSettingsCategories
