package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.Track
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LibraryStore(
    private val store: JsonFileStore<LibraryData>,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val state = MutableStateFlow(store.read())

    val library: StateFlow<LibraryData> = state.asStateFlow()

    val current: LibraryData get() = state.value

    fun isFavorite(trackId: String): Boolean = state.value.favorites.any { it.id == trackId }

    fun toggleFavorite(track: Track) = mutate { data ->
        val existing = data.favorites.any { it.id == track.id }
        val favorites = if (existing) {
            data.favorites.filterNot { it.id == track.id }
        } else {
            listOf(track) + data.favorites
        }
        data.copy(favorites = favorites)
    }

    fun toggleFollowArtist(artist: CollectionRef) = mutate { data ->
        data.copy(followedArtists = data.followedArtists.toggleArtist(artist))
    }

    fun togglePinnedArtist(artist: CollectionRef) = mutate { data ->
        data.copy(pinnedArtists = data.pinnedArtists.toggleArtist(artist))
    }

    fun toggleExcludedArtist(artist: CollectionRef) = mutate { data ->
        val excluded = data.excludedArtists
        data.copy(excludedArtists = if (artist.id in excluded) excluded - artist.id else excluded + (artist.id to artist.title))
    }

    fun setHomePlaylistHidden(playlist: CollectionRef, hidden: Boolean) = mutate { data ->
        val others = data.hiddenHomePlaylists.filterNot { it.id == playlist.id }
        data.copy(hiddenHomePlaylists = if (hidden) listOf(playlist) + others else others)
    }

    private fun List<CollectionRef>.toggleArtist(artist: CollectionRef): List<CollectionRef> =
        if (any { it.id == artist.id }) filterNot { it.id == artist.id } else this + artist

    fun createPlaylist(name: String): String {
        val trimmed = name.trim().ifBlank { "Nuova playlist" }
        val id = UUID.randomUUID().toString()
        mutate { data ->
            data.copy(
                playlists = data.playlists + LocalPlaylist(
                    id = id,
                    name = trimmed,
                    createdAt = nowMillis()
                )
            )
        }
        return id
    }

    fun importTracks(id: String, name: String, favorites: Boolean, tracks: List<Track>): Int {
        var count = 0
        mutate { data ->
            val playlist = data.playlists.firstOrNull { it.id == id }
            val previous = if (favorites) data.favorites else playlist?.tracks.orEmpty()
            val ids = previous.mapTo(hashSetOf()) { it.id }
            val additions = tracks.filter { ids.add(it.id) }.map { it.asLibraryEntry() }
            count = additions.size
            when {
                additions.isEmpty() -> data
                favorites -> data.copy(favorites = additions + previous)
                playlist == null -> data.copy(playlists = data.playlists + LocalPlaylist(
                    id = id, name = name, createdAt = nowMillis(), tracks = additions
                ))
                else -> data.copy(playlists = data.playlists.map {
                    if (it.id == id) it.copy(tracks = com.luc4n3x.levyra.nexus.playlistimport.PlaylistImportReview.mergeRecovered(
                        previous, tracks.map { candidate -> candidate.asLibraryEntry() }, Track::id
                    )) else it
                })
            }
        }
        return count
    }

    fun ensurePlaylist(playlistId: String, name: String) = mutate { data ->
        if (data.playlists.any { it.id == playlistId }) data
        else data.copy(playlists = data.playlists + LocalPlaylist(id = playlistId, name = name.trim(), createdAt = nowMillis()))
    }

    fun renamePlaylist(playlistId: String, name: String) = mutate { data ->
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@mutate data
        data.copy(
            playlists = data.playlists.map { playlist ->
                if (playlist.id == playlistId) playlist.copy(name = trimmed) else playlist
            }
        )
    }

    fun deletePlaylist(playlistId: String) = mutate { data ->
        data.copy(
            playlists = data.playlists.filterNot { it.id == playlistId },
            playlistSyncs = data.playlistSyncs.filterNot { it.playlistId == playlistId }
        )
    }

    fun removeTracks(playlistId: String, trackIds: Set<String>) = mutate { data ->
        if (trackIds.isEmpty()) return@mutate data
        data.copy(playlists = data.playlists.map { playlist ->
            if (playlist.id == playlistId) playlist.copy(tracks = playlist.tracks.filterNot { it.id in trackIds }) else playlist
        })
    }

    fun saveSyncLink(link: PlaylistSyncLink): Boolean {
        var saved = false
        mutate { data ->
            if (data.playlists.none { it.id == link.playlistId }) return@mutate data
            val conflict = data.playlistSyncs.any {
                it.playlistId != link.playlistId && it.accountId == link.accountId && it.remotePlaylistId == link.remotePlaylistId
            }
            if (conflict) return@mutate data
            saved = true
            data.copy(playlistSyncs = data.playlistSyncs.filterNot { it.playlistId == link.playlistId } + link)
        }
        return saved
    }

    fun updateSyncLink(playlistId: String, accountId: String, remotePlaylistId: String, transform: (PlaylistSyncLink) -> PlaylistSyncLink) = mutate { data ->
        data.copy(playlistSyncs = data.playlistSyncs.map { link ->
            if (link.playlistId == playlistId && link.accountId == accountId && link.remotePlaylistId == remotePlaylistId) transform(link) else link
        })
    }

    fun removeSyncLink(playlistId: String) = mutate { data ->
        data.copy(playlistSyncs = data.playlistSyncs.filterNot { it.playlistId == playlistId })
    }

    fun addToPlaylist(playlistId: String, tracks: List<Track>, skipDuplicates: Boolean = true): Int {
        var added = 0
        mutate { data ->
            if (tracks.isEmpty()) return@mutate data
            data.copy(
                playlists = data.playlists.map { playlist ->
                    if (playlist.id != playlistId) {
                        playlist
                    } else {
                        val existing = playlist.tracks.map { it.id }.toSet()
                        val candidates = if (skipDuplicates) tracks.distinctBy { it.id } else tracks
                        val additions = if (skipDuplicates) candidates.filterNot { it.id in existing } else candidates
                        added += additions.size
                        playlist.copy(tracks = playlist.tracks + additions)
                    }
                }
            )
        }
        return added
    }

    fun removeFromPlaylist(playlistId: String, trackId: String, occurrence: Int = 0) = mutate { data ->
        data.copy(
            playlists = data.playlists.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else {
                    val index = playlist.tracks.withIndex().filter { it.value.id == trackId }.getOrNull(occurrence)?.index
                    if (index == null) playlist else playlist.copy(tracks = playlist.tracks.filterIndexed { i, _ -> i != index })
                }
            }
        )
    }

    fun recordPlayback(track: Track): ListeningEventRecord {
        val event = ListeningEventRecord(
            trackId = track.id,
            startedAt = nowMillis(),
            durationMs = 0L,
            genre = track.genre.trim()
        )
        mutate { data ->
            val previous = data.history.firstOrNull { it.track.id == track.id }?.playCount ?: 0
            val entry = HistoryEntry(track = track, playedAt = event.startedAt, playCount = previous + 1, tracked = true)
            val history = (listOf(entry) + data.history.filterNot { it.track.id == track.id })
                .take(MAX_HISTORY)
            val events = (listOf(event) + data.listeningEvents).take(MAX_LISTENING_EVENTS)
            data.copy(history = history, listeningEvents = events)
        }
        return event
    }

    fun updateListenedTime(event: ListeningEventRecord) = mutate { data ->
        data.copy(listeningEvents = data.listeningEvents.map { stored ->
            if (stored.trackId == event.trackId && stored.startedAt == event.startedAt) {
                stored.copy(durationMs = maxOf(stored.durationMs, event.durationMs))
            } else {
                stored
            }
        })
    }

    fun clearHistory() = mutate { data ->
        data.copy(history = emptyList(), listeningEvents = emptyList())
    }

    fun recordSearch(query: String) = mutate { data ->
        val trimmed = query.trim()
        if (trimmed.length < 2) return@mutate data
        val searches = (listOf(trimmed) + data.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(MAX_RECENT_SEARCHES)
        data.copy(recentSearches = searches)
    }

    fun clearRecentSearches() = mutate { data -> data.copy(recentSearches = emptyList()) }

    fun importPhoneLibrary(phone: PhoneLibrary): PhoneImportResult {
        var result = PhoneImportResult(0, 0, 0)
        mutate { data ->
            val (updated, counts) = PhoneLibraryImport.merge(data, phone, MAX_HISTORY, nowMillis()) { UUID.randomUUID().toString() }
            result = counts
            updated
        }
        return result
    }

    @Synchronized
    private fun mutate(transform: (LibraryData) -> LibraryData) {
        val previous = state.value
        val transformed = transform(previous)
        if (transformed == previous) return
        val before = previous.playlists.associateBy { it.id }
        val now = nowMillis()
        val updated = transformed.copy(playlists = transformed.playlists.map { playlist ->
            val old = before[playlist.id]
            if (old != null && old.name == playlist.name && old.tracks == playlist.tracks) playlist
            else playlist.copy(updatedAt = maxOf(now, playlist.updatedAt))
        })
        store.write(updated)
        state.value = updated
    }

    companion object {
        const val MAX_HISTORY = 200
        const val MAX_LISTENING_EVENTS = 1_500
        const val MAX_RECENT_SEARCHES = 12

        fun create(paths: AppPaths): LibraryStore = LibraryStore(
            JsonFileStore(
                file = paths.libraryFile,
                serializer = LibraryData.serializer(),
                defaultValue = { LibraryData() }
            )
        )
    }
}
