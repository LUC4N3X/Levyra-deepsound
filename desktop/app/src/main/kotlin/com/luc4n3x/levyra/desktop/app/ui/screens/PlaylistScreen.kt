package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.ArtworkHeaderBackdrop
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraOption
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraOptionPicker
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRowAction
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.LocalPlaylist
import com.luc4n3x.levyra.desktop.core.storage.PlaylistSyncLink
import com.luc4n3x.levyra.domain.PlaylistSortFields
import com.luc4n3x.levyra.domain.PlaylistTrackSort
import com.luc4n3x.levyra.domain.sortPlaylistEntries
import com.luc4n3x.levyra.ui.i18n.PlaylistSyncText
import com.luc4n3x.levyra.ui.i18n.label
import com.luc4n3x.levyra.ui.i18n.playlistSyncCopy
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistScreen(
    playlist: LocalPlaylist?,
    actions: TrackActions,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onRemoveTrack: (String, Int) -> Unit,
    onExport: () -> Unit,
    syncLink: PlaylistSyncLink? = null,
    syncing: Boolean = false,
    onOpenSync: () -> Unit = {},
    sort: PlaylistTrackSort = PlaylistTrackSort.Custom,
    onSort: (PlaylistTrackSort) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var renaming by remember(playlist?.id) { mutableStateOf(false) }
    var draftName by remember(playlist?.id) { mutableStateOf(playlist?.name.orEmpty()) }

    if (playlist == null) {
        EmptyState(icon = LevyraIcons.Playlist, title = strings.playlistEmpty, modifier = modifier)
        return
    }

    val listState = rememberLazyListState()
    val rows = remember(playlist.tracks, sort) { sortedPlaylistRows(playlist.tracks, sort) }
    val tracks = remember(rows) { rows.map { it.first } }
    val occurrences = remember(rows) { rows.map { it.second } }
    ScrollableColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        state = listState
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = LevyraIcons.ChevronLeft,
                        contentDescription = strings.navBack,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = strings.homePlaylists,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = PLAYLIST_HERO_KEY) {
            ArtworkHeaderBackdrop(playlist.artworkUrl, Modifier.heroScrollAway(listState, PLAYLIST_HERO_KEY).padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Artwork(
                        url = playlist.artworkUrl,
                        modifier = Modifier.size(160.dp),
                        cornerRadius = 16.dp,
                        iconSize = 40.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (renaming) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = draftName,
                                    onValueChange = { draftName = it },
                                    singleLine = true,
                                    label = { Text(strings.playlistName) },
                                    modifier = Modifier.tracksTextInputFocus()
                                )
                                Button(
                                    onClick = {
                                        onRename(draftName)
                                        renaming = false
                                    },
                                    enabled = draftName.isNotBlank()
                                ) {
                                    Text(strings.save)
                                }
                            }
                        } else {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${playlist.tracks.size} ${strings.playlistTracks}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (syncLink != null) {
                            val syncCopy = remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode).playlistSyncCopy }
                            Text(
                                text = listOfNotNull(
                                    syncCopy[PlaylistSyncText.Linked],
                                    when {
                                        syncing -> syncCopy[PlaylistSyncText.Syncing]
                                        syncLink.lastError.isNotBlank() -> null
                                        syncLink.lastSyncedAt > 0L -> syncCopy.format(PlaylistSyncText.LastSynced, time = desktopSyncTime(syncLink.lastSyncedAt, strings.languageCode))
                                        else -> syncCopy[PlaylistSyncText.NotSynced]
                                    }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (syncLink.lastError.isNotBlank() && !syncing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = onPlayAll, enabled = playlist.tracks.isNotEmpty()) {
                                Text(strings.playAll)
                            }
                            OutlinedButton(onClick = onShuffleAll, enabled = playlist.tracks.isNotEmpty()) {
                                Text(strings.shufflePlay)
                            }
                            OutlinedButton(onClick = { renaming = !renaming }) {
                                Text(strings.playlistRename)
                            }
                            OutlinedButton(onClick = onExport, enabled = playlist.tracks.isNotEmpty()) {
                                Text(strings.playlistExport)
                            }
                            OutlinedButton(onClick = onOpenSync) {
                                Text(remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode).playlistSyncCopy[PlaylistSyncText.MenuAction] })
                            }
                            OutlinedButton(onClick = onDelete) {
                                Text(strings.playlistDelete)
                            }
                        }
                    }
                }
            }
        }

        if (playlist.tracks.isEmpty()) {
            item {
                EmptyState(icon = LevyraIcons.Playlist, title = strings.playlistEmpty)
            }
        } else if (playlist.tracks.size > 1) {
            item(key = PLAYLIST_SORT_KEY) {
                val sharedStrings = remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode) }
                val options = remember(sharedStrings) {
                    PlaylistTrackSort.entries.map { LevyraOption(id = it.name, label = it.label(sharedStrings)) }
                }
                LevyraOptionPicker(
                    label = sharedStrings.librarySortBy,
                    options = options,
                    selectedId = sort.name,
                    contentDescription = sharedStrings.librarySortBy,
                    onSelect = { id -> onSort(PlaylistTrackSort.fromStorage(id)) },
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }

        itemsIndexed(tracks, key = { index, track -> "${track.id}#${occurrences[index]}" }) { index, track ->
            TrackRow(
                track = track,
                isCurrent = track.id == actions.currentTrackId,
                isFavorite = actions.isFavorite(track),
                onPlay = { actions.onPlay(tracks, index) },
                onPlayNext = { actions.onPlayNext(track) },
                onEnqueue = { actions.onEnqueue(track) },
                onToggleFavorite = { actions.onToggleFavorite(track) },
                onAddToPlaylist = { actions.onAddToPlaylist(track) },
                extraAction = TrackRowAction(
                    label = strings.removeFromPlaylist,
                    onClick = { onRemoveTrack(track.id, occurrences[index]) }
                ),
                position = index + 1
            )
        }
    }
}

private const val PLAYLIST_HERO_KEY = "playlist-hero"
private const val PLAYLIST_SORT_KEY = "playlist-sort"

internal fun trackOccurrences(tracks: List<Track>): List<Int> {
    val seen = HashMap<String, Int>()
    return tracks.map { track -> seen.getOrDefault(track.id, 0).also { seen[track.id] = it + 1 } }
}

internal fun sortedPlaylistRows(tracks: List<Track>, sort: PlaylistTrackSort): List<Pair<Track, Int>> =
    sortPlaylistEntries(tracks.zip(trackOccurrences(tracks)), sort) { it.first.sortFields() }

fun sortedPlaylistTracks(tracks: List<Track>, sort: PlaylistTrackSort): List<Track> =
    sortPlaylistEntries(tracks, sort) { it.sortFields() }

private fun Track.sortFields() = PlaylistSortFields(title, artist, 0L, durationMs)
