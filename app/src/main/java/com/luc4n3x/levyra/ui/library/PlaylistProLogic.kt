package com.luc4n3x.levyra.ui.library

import com.luc4n3x.levyra.domain.PlaylistItem
import com.luc4n3x.levyra.domain.PlaylistSortFields
import com.luc4n3x.levyra.domain.PlaylistTrackSort
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.sortPlaylistEntries

internal typealias PlaylistSearchIndex = Map<String, String>

internal fun buildPlaylistSearchIndex(tracks: List<Track>): PlaylistSearchIndex =
    tracks.associate { track ->
        playlistEntryKey(track) to listOf(track.title, track.artist, track.album)
            .joinToString("\u0000", transform = ::normalizeLibraryText)
    }

internal fun filterPlaylistTracks(
    tracks: List<Track>,
    query: String,
    searchIndex: PlaylistSearchIndex
): List<Track> {
    val normalizedQuery = normalizeLibraryText(query)
    if (normalizedQuery.isEmpty()) return tracks
    return tracks.filter { track ->
        searchIndex[playlistEntryKey(track)]?.contains(normalizedQuery) == true
    }
}

internal fun togglePlaylistTrackSelection(selectedKeys: Set<String>, key: String): Set<String> =
    if (key in selectedKeys) selectedKeys - key else selectedKeys + key

internal fun selectAllPlaylistTrackKeys(tracks: List<Track>): Set<String> =
    tracks.mapTo(linkedSetOf(), ::playlistEntryKey)

internal fun selectPlaylistTracks(
    selectedKeys: Set<String>,
    tracks: List<Track>
): Set<String> = selectedKeys + selectAllPlaylistTrackKeys(tracks)

internal fun areAllPlaylistTracksSelected(
    tracks: List<Track>,
    selectedKeys: Set<String>
): Boolean = tracks.isNotEmpty() && tracks.all { playlistEntryKey(it) in selectedKeys }

internal fun clearPlaylistTrackSelection(): Set<String> = emptySet()

internal fun selectedPlaylistTracks(tracks: List<Track>, selectedKeys: Set<String>): List<Track> =
    tracks.filter { playlistEntryKey(it) in selectedKeys }

internal fun sortPlaylistTracks(tracks: List<Track>, sort: PlaylistTrackSort): List<Track> =
    sortPlaylistEntries(tracks, sort) { track ->
        PlaylistSortFields(track.title, track.artist, track.playlistAddedAt, track.durationMs)
    }

internal fun sortPlaylistItems(items: List<PlaylistItem>, sort: PlaylistTrackSort): List<PlaylistItem> =
    sortPlaylistEntries(items, sort) { item ->
        when (item) {
            is PlaylistItem.Song -> PlaylistSortFields(
                item.track.title,
                item.track.artist,
                item.track.playlistAddedAt,
                item.track.durationMs
            )
            is PlaylistItem.Album -> PlaylistSortFields(
                item.entry.album.title,
                item.entry.album.artist,
                item.entry.addedAt,
                item.entry.durationMs
            )
        }
    }

internal fun buildPlaylistItemSearchIndex(items: List<PlaylistItem>): PlaylistSearchIndex =
    items.associate { item ->
        val fields = when (item) {
            is PlaylistItem.Song -> listOf(item.track.title, item.track.artist, item.track.album)
            is PlaylistItem.Album -> listOf(item.entry.album.title, item.entry.album.artist) +
                item.entry.tracks.map { it.title }
        }
        item.key to fields.joinToString("\u0000", transform = ::normalizeLibraryText)
    }

internal fun filterPlaylistItems(
    items: List<PlaylistItem>,
    query: String,
    searchIndex: PlaylistSearchIndex
): List<PlaylistItem> {
    val normalizedQuery = normalizeLibraryText(query)
    if (normalizedQuery.isEmpty()) return items
    return items.filter { item -> searchIndex[item.key]?.contains(normalizedQuery) == true }
}

internal fun selectedPlaylistItems(items: List<PlaylistItem>, selectedKeys: Set<String>): List<PlaylistItem> =
    items.filter { it.key in selectedKeys }

internal fun selectAllPlaylistItemKeys(items: List<PlaylistItem>): Set<String> =
    items.mapTo(linkedSetOf()) { it.key }

internal fun areAllPlaylistItemsSelected(items: List<PlaylistItem>, selectedKeys: Set<String>): Boolean =
    items.isNotEmpty() && items.all { it.key in selectedKeys }
