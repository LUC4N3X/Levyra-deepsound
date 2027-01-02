package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuGroupShapes
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.FlowerPlayButton
import com.luc4n3x.levyra.desktop.app.ui.components.HeroIconButton
import com.luc4n3x.levyra.desktop.app.ui.components.MediaGutter
import com.luc4n3x.levyra.desktop.app.ui.components.MediaHero
import com.luc4n3x.levyra.desktop.app.ui.components.MediaHeroTitle
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRowAction
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.LocalPlaylist
import com.luc4n3x.levyra.desktop.core.storage.PlaylistSyncLink
import com.luc4n3x.levyra.domain.PlaylistSortFields
import com.luc4n3x.levyra.domain.PlaylistTrackSort
import com.luc4n3x.levyra.domain.sortPlaylistEntries
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings
import com.luc4n3x.levyra.ui.i18n.PlaylistSyncText
import com.luc4n3x.levyra.ui.i18n.formatLibraryDuration
import com.luc4n3x.levyra.ui.i18n.label
import com.luc4n3x.levyra.ui.i18n.playlistSyncCopy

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
    onDownloadAll: () -> Unit,
    sort: PlaylistTrackSort = PlaylistTrackSort.Custom,
    onSort: (PlaylistTrackSort) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    if (playlist == null) {
        EmptyState(icon = LevyraIcons.Playlist, title = strings.playlistEmpty, modifier = modifier)
        return
    }

    val listState = key(playlist.id) { rememberLazyListState() }
    val heroKey = "playlist-hero-${playlist.id}"
    val rows = remember(playlist.tracks, sort) { sortedPlaylistRows(playlist.tracks, sort) }
    val tracks = remember(rows) { rows.map { it.first } }
    val occurrences = remember(rows) { rows.map { it.second } }
    ScrollableColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        state = listState
    ) {
        item(key = heroKey) {
            MediaHero(playlist.artworkUrl, onBack, Modifier.heroScrollAway(listState, heroKey)) {
                PlaylistHeroDetails(
                    playlist = playlist,
                    syncLink = syncLink,
                    syncing = syncing,
                    sort = sort,
                    onSort = onSort,
                    onPlayAll = onPlayAll,
                    onShuffleAll = onShuffleAll,
                    onDownloadAll = onDownloadAll,
                    onRename = onRename,
                    onExport = onExport,
                    onOpenSync = onOpenSync,
                    onDelete = onDelete
                )
            }
        }

        if (playlist.tracks.isEmpty()) {
            item {
                EmptyState(icon = LevyraIcons.Playlist, title = strings.playlistEmpty)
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
                position = index + 1,
                modifier = Modifier.padding(horizontal = MediaGutter)
            )
        }
    }
}

@Composable
private fun ColumnScope.PlaylistHeroDetails(
    playlist: LocalPlaylist,
    syncLink: PlaylistSyncLink?,
    syncing: Boolean,
    sort: PlaylistTrackSort,
    onSort: (PlaylistTrackSort) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onDownloadAll: () -> Unit,
    onRename: (String) -> Unit,
    onExport: () -> Unit,
    onOpenSync: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    val shared = remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode) }
    val enabled = playlist.tracks.isNotEmpty()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }

    Text(
        text = strings.homePlaylists.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp),
        color = MaterialTheme.colorScheme.secondary
    )
    if (renaming) {
        PlaylistNameField(playlist.name) { name ->
            name?.let(onRename)
            renaming = false
        }
    } else {
        MediaHeroTitle(playlist.name)
    }
    Text(
        text = listOfNotNull(
            "${playlist.tracks.size} ${strings.playlistTracks.lowercase()}",
            playlist.tracks.sumOf { it.durationMs }.takeIf { it > 0L }?.let(shared::formatLibraryDuration)
        ).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (syncLink != null) PlaylistSyncStatus(syncLink, syncing, shared)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            FlowerPlayButton(strings.playAll, onPlayAll, enabled = enabled)
            HeroIconButton(LevyraIcons.Shuffle, strings.shufflePlay, onShuffleAll, enabled = enabled)
            HeroIconButton(OfflineIcons.Download, strings.downloadAction, onDownloadAll, enabled = enabled)
            PlaylistMenu(
                canExport = enabled,
                syncLabel = shared.playlistSyncCopy[PlaylistSyncText.MenuAction],
                onRename = { renaming = true },
                onExport = onExport,
                onOpenSync = onOpenSync,
                onDelete = { confirmingDelete = true }
            )
        }
        if (playlist.tracks.size > 1) PlaylistSortButton(sort, shared, onSort)
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            icon = { Icon(LevyraIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(strings.playlistDelete) },
            text = { Text(playlist.name, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmingDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError)
                ) {
                    Text(strings.playlistDelete)
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun PlaylistNameField(name: String, onClose: (String?) -> Unit) {
    val strings = LocalStrings.current
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focus = remember { FocusRequester() }
    fun submit() {
        if (draft.text.isNotBlank()) onClose(draft.text)
    }
    LaunchedEffect(focus) { focus.requestFocus() }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            singleLine = true,
            label = { Text(strings.playlistName) },
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .tracksTextInputFocus()
                .onPreviewKeyEvent { event ->
                    (event.key == Key.Escape && event.type == KeyEventType.KeyDown).also { if (it) onClose(null) }
                }
        )
        Button(onClick = ::submit, enabled = draft.text.isNotBlank()) { Text(strings.save) }
        TextButton(onClick = { onClose(null) }) { Text(strings.cancel) }
    }
}

@Composable
private fun PlaylistSyncStatus(link: PlaylistSyncLink, syncing: Boolean, shared: SharedStrings) {
    val copy = remember(shared) { shared.playlistSyncCopy }
    val failed = link.lastError.isNotBlank() && !syncing
    Text(
        text = listOfNotNull(
            copy[PlaylistSyncText.Linked],
            when {
                syncing -> copy[PlaylistSyncText.Syncing]
                failed -> null
                link.lastSyncedAt > 0L -> copy.format(PlaylistSyncText.LastSynced, time = desktopSyncTime(link.lastSyncedAt, shared.code))
                else -> copy[PlaylistSyncText.NotSynced]
            }
        ).joinToString(" · "),
        style = MaterialTheme.typography.labelLarge,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistMenu(
    canExport: Boolean,
    syncLabel: String,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onOpenSync: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }
    fun choose(action: () -> Unit) {
        expanded = false
        action()
    }
    Box {
        HeroIconButton(LevyraIcons.More, strings.moreOptions, { expanded = true })
        ExpressiveMenu(expanded, onDismiss = { expanded = false }) {
            ExpressiveMenuGroup(MenuDefaults.groupShape(0, 2)) {
                DropdownMenuItem(
                    text = { Text(strings.playlistRename) },
                    onClick = { choose(onRename) },
                    shape = MenuDefaults.itemShape(0, 3).shape,
                    leadingIcon = { MenuIcon(LevyraIcons.Edit) }
                )
                DropdownMenuItem(
                    text = { Text(syncLabel) },
                    onClick = { choose(onOpenSync) },
                    shape = MenuDefaults.itemShape(1, 3).shape,
                    leadingIcon = { MenuIcon(LevyraIcons.Refresh) }
                )
                DropdownMenuItem(
                    text = { Text(strings.playlistExport) },
                    onClick = { choose(onExport) },
                    shape = MenuDefaults.itemShape(2, 3).shape,
                    leadingIcon = { MenuIcon(OfflineIcons.Folder) },
                    enabled = canExport
                )
            }
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            ExpressiveMenuGroup(MenuDefaults.groupShape(1, 2)) {
                DropdownMenuItem(
                    text = { Text(strings.playlistDelete) },
                    onClick = { choose(onDelete) },
                    shape = MenuDefaults.itemShape(0, 1).shape,
                    leadingIcon = { MenuIcon(LevyraIcons.Trash) },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.error,
                        leadingIconColor = MaterialTheme.colorScheme.error
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistSortButton(sort: PlaylistTrackSort, shared: SharedStrings, onSort: (PlaylistTrackSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { expanded = true },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
        ) {
            Icon(LevyraIcons.Sort, contentDescription = shared.librarySortBy, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(sort.label(shared), maxLines = 1)
        }
        ExpressiveMenu(expanded, onDismiss = { expanded = false }) {
            val options = PlaylistTrackSort.entries
            ExpressiveMenuGroup(MenuDefaults.groupShape(0, 1)) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        selected = option == sort,
                        onClick = {
                            expanded = false
                            onSort(option)
                        },
                        text = { Text(option.label(shared)) },
                        shapes = MenuDefaults.itemShape(index, options.size),
                        selectedLeadingIcon = { MenuIcon(OfflineIcons.Check) },
                        colors = MenuDefaults.selectableItemColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, 6.dp),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveMenuGroup(shapes: MenuGroupShapes, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenuGroup(
        shapes = shapes,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 0.dp,
        content = content
    )
}

@Composable
private fun MenuIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
}


internal fun trackOccurrences(tracks: List<Track>): List<Int> {
    val seen = HashMap<String, Int>()
    return tracks.map { track -> seen.getOrDefault(track.id, 0).also { seen[track.id] = it + 1 } }
}

internal fun sortedPlaylistRows(tracks: List<Track>, sort: PlaylistTrackSort): List<Pair<Track, Int>> =
    sortPlaylistEntries(tracks.zip(trackOccurrences(tracks)), sort) { it.first.sortFields() }

fun sortedPlaylistTracks(tracks: List<Track>, sort: PlaylistTrackSort): List<Track> =
    sortPlaylistEntries(tracks, sort) { it.sortFields() }

private fun Track.sortFields() = PlaylistSortFields(title, artist, 0L, durationMs)
