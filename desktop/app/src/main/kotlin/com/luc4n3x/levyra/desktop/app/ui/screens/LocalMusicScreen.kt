package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.state.LocalMusicUiState
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraChip
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.desktop.core.localmusic.LocalFolderTree
import com.luc4n3x.levyra.desktop.core.localmusic.LocalLibraryIndex
import com.luc4n3x.levyra.desktop.core.localmusic.LocalMusicIdentity
import com.luc4n3x.levyra.desktop.core.localmusic.LocalTrack
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LocalMusicScreen(
    state: LocalMusicUiState,
    actions: TrackActions,
    onAddFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRescan: (Boolean) -> Unit,
    onForgetMissing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val softColors = remember(colors) {
        colors.copy(
            primary = colors.secondary,
            onPrimary = colors.onSecondary,
            primaryContainer = colors.secondaryContainer,
            onPrimaryContainer = colors.onSecondaryContainer
        )
    }
    val glow = remember(colors) {
        Brush.verticalGradient(0f to colors.secondary.copy(alpha = 0.16f), 0.5f to colors.secondary.copy(alpha = 0.05f), 1f to Color.Transparent)
    }
    MaterialTheme(colorScheme = softColors) {
        Box(modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(420.dp).background(glow))
            LocalMusicContent(state, actions, onAddFolder, onRemoveFolder, onRescan, onForgetMissing)
        }
    }
}

@Composable
private fun LocalMusicContent(
    state: LocalMusicUiState,
    actions: TrackActions,
    onAddFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRescan: (Boolean) -> Unit,
    onForgetMissing: () -> Unit
) {
    val strings = LocalStrings.current
    val shared = remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val navigator = remember(listState) { LocalMusicNavigator(listState) }
    val index = state.index
    var query by remember { mutableStateOf("") }
    var visible by remember(index) { mutableStateOf(index.tracks) }
    var queue by remember(index) { mutableStateOf<List<Track>>(emptyList()) }
    val searching = query.isNotBlank()
    val opened = remember(index, navigator.tab, navigator.openKey, shared) {
        index.openCollection(navigator.tab, navigator.openKey, shared)
    }.takeUnless { searching }
    val browsedTab = navigator.tab.takeIf { !searching && (opened == null || it == LocalMusicTab.FOLDERS) }
    val trackSource = navigator.openKey.takeIf { navigator.tab != LocalMusicTab.FOLDERS }.orEmpty()

    LaunchedEffect(index, query, trackSource) {
        if (query.isNotBlank()) delay(LOCAL_QUERY_DEBOUNCE_MS)
        val derived = withContext(Dispatchers.Default) {
            if (query.isNotBlank()) index.search(query) else index.collectionTracks(navigator.tab, trackSource)
        }
        val preparedQueue = withContext(Dispatchers.Default) { derived.map(LocalTrack::toTrack) }
        visible = derived
        queue = preparedQueue
    }

    ScrollableColumn(
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        state = listState
    ) {
        item(key = "local-header") {
            LibraryHeader(
                title = opened?.title ?: strings.localMusic,
                subtitle = opened?.subtitle ?: state.summary(strings),
                backLabel = shared.back,
                onBack = opened?.let { { navigator.back(it.parentKey) } }
            ) {
                if (opened == null) {
                    LocalHeaderAction(strings.localMusicAddFolder, LevyraIcons.Add, enabled = !state.scanning, onClick = onAddFolder)
                } else {
                    LocalHeaderAction(strings.playAll, LevyraIcons.Play) { scope.playLocal(actions, tracks = opened.tracks) }
                }
            }
        }

        if (!state.hasFolders) {
            item(key = "local-no-folders") {
                EmptyState(
                    icon = OfflineIcons.Folder,
                    title = strings.localMusicEmptyTitle,
                    body = strings.localMusicSubtitle
                )
            }
            return@ScrollableColumn
        }

        if (opened == null) {
            item(key = "local-sources") {
                LocalMusicSources(state, onRemoveFolder, onRescan, onForgetMissing, Modifier.padding(top = 18.dp))
            }
        }

        item(key = "local-search") {
            LibrarySearchField(
                query = query,
                placeholder = strings.searchPlaceholder,
                clearLabel = shared.clear,
                onQueryChange = { query = it },
                modifier = Modifier.padding(top = 18.dp)
            )
        }

        item(key = "local-tabs") {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                LocalMusicTab.entries.forEach { entry ->
                    LevyraChip(label = entry.label(strings), selected = entry == navigator.tab, onClick = { navigator.select(entry) })
                }
            }
        }

        when {
            browsedTab == LocalMusicTab.ALBUMS && index.albums.isNotEmpty() ->
                localAlbumItems(index, navigator, shared, actions, scope)
            browsedTab == LocalMusicTab.ARTISTS && index.artists.isNotEmpty() ->
                localArtistItems(index, navigator, shared, actions, scope)
            browsedTab == LocalMusicTab.FOLDERS && index.folderTree.roots.isNotEmpty() ->
                localFolderItems(index.folderTree, navigator, shared, actions, scope)
            else -> localTrackItems(visible, queue, actions, scope)
        }

        item(key = "local-bottom") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

private fun LocalLibraryIndex.collectionTracks(tab: LocalMusicTab, key: String): List<LocalTrack> = when {
    key.isEmpty() -> tracks
    tab == LocalMusicTab.ALBUMS -> albumTracks(key)
    else -> artistTracks(key)
}

private fun LazyListScope.localAlbumItems(
    index: LocalLibraryIndex,
    navigator: LocalMusicNavigator,
    shared: SharedStrings,
    actions: TrackActions,
    scope: CoroutineScope
) {
    items(index.albums.size, key = { "album:${index.albums[it].key}" }) { row ->
        val album = index.albums[row]
        LocalCollectionRow(
            title = album.title,
            subtitle = album.summary(shared),
            artworkUrl = album.artworkPath,
            row = row,
            rows = index.albums.size,
            onOpen = { navigator.open(album.key) },
            onPlay = { scope.playLocal(actions) { index.albumTracks(album.key) } }
        )
    }
}

private fun LazyListScope.localArtistItems(
    index: LocalLibraryIndex,
    navigator: LocalMusicNavigator,
    shared: SharedStrings,
    actions: TrackActions,
    scope: CoroutineScope
) {
    items(index.artists.size, key = { "artist:${index.artists[it].key}" }) { row ->
        val artist = index.artists[row]
        LocalCollectionRow(
            title = artist.name,
            subtitle = shared.formatTrackCount(artist.trackCount),
            artworkUrl = artist.artworkPath,
            row = row,
            rows = index.artists.size,
            onOpen = { navigator.open(artist.key) },
            onPlay = { scope.playLocal(actions) { index.artistTracks(artist.key) } }
        )
    }
}

private fun LazyListScope.localFolderItems(
    tree: LocalFolderTree,
    navigator: LocalMusicNavigator,
    shared: SharedStrings,
    actions: TrackActions,
    scope: CoroutineScope
) {
    val folder = tree.node(navigator.openKey) ?: tree.onlyRoot
    val subfolders = folder?.subfolders ?: tree.roots
    items(subfolders.size, key = { "folder:${subfolders[it].key}" }) { row ->
        val subfolder = subfolders[row]
        LocalCollectionRow(
            title = subfolder.name,
            subtitle = if (folder == null) "${subfolder.path} · ${subfolder.summary(shared)}" else subfolder.summary(shared),
            artworkUrl = "",
            row = row,
            rows = subfolders.size,
            onOpen = { navigator.open(subfolder.key) },
            onPlay = { scope.playLocal(actions) { subfolder.tracks } },
            icon = OfflineIcons.Folder
        )
    }
    if (folder != null && folder.ownTracks.isNotEmpty()) localTrackItems(folder.ownTracks, emptyList(), actions, scope)
}

private fun LazyListScope.localTrackItems(
    tracks: List<LocalTrack>,
    queue: List<Track>,
    actions: TrackActions,
    scope: CoroutineScope
) {
    if (tracks.isEmpty()) {
        item(key = "local-empty") {
            val strings = LocalStrings.current
            EmptyState(icon = LevyraIcons.Disc, title = strings.searchNoResults, body = strings.localMusicSubtitle)
        }
        return
    }
    items(tracks.size, key = { tracks[it].id }) { index ->
        val local = tracks[index]
        val track = queue.getOrNull(index)?.takeIf {
            it.id == LocalMusicIdentity.trackId(local.id)
        } ?: remember(local) { local.toTrack() }
        TrackRow(
            track = track,
            isCurrent = track.id == actions.currentTrackId,
            isFavorite = actions.isFavorite(track),
            onPlay = {
                if (queue.size == tracks.size) {
                    actions.onPlay(queue, index)
                } else {
                    scope.playLocal(actions, index) { tracks }
                }
            },
            onPlayNext = { actions.onPlayNext(track) },
            onEnqueue = { actions.onEnqueue(track) },
            onToggleFavorite = { actions.onToggleFavorite(track) },
            onAddToPlaylist = { actions.onAddToPlaylist(track) },
            position = if (local.trackNumber > 0) local.trackNumber else index + 1
        )
    }
}

private fun CoroutineScope.playLocal(actions: TrackActions, index: Int = 0, tracks: () -> List<LocalTrack>) {
    launch {
        val queue = withContext(Dispatchers.Default) { tracks().map(LocalTrack::toTrack) }
        if (index in queue.indices) actions.onPlay(queue, index)
    }
}

@Composable
private fun LocalCollectionRow(
    title: String,
    subtitle: String,
    artworkUrl: String,
    row: Int,
    rows: Int,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    icon: ImageVector? = null
) {
    LibraryCollectionRow(
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        shape = LibraryShapes.grouped(row, 0, rows, 1),
        onOpen = onOpen,
        onPlay = onPlay,
        leadingSize = 56.dp,
        leadingIcon = icon,
        tone = LibraryTone(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), MaterialTheme.colorScheme.primary)
    )
}

@Composable
private fun LocalHeaderAction(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}

private fun LocalMusicTab.label(strings: LevyraStrings): String = when (this) {
    LocalMusicTab.TRACKS -> strings.filterSongs
    LocalMusicTab.ALBUMS -> strings.filterAlbums
    LocalMusicTab.ARTISTS -> strings.filterArtists
    LocalMusicTab.FOLDERS -> strings.filterFolders
}

private fun LocalMusicUiState.summary(strings: LevyraStrings): String =
    if (trackCount == 0) {
        strings.localMusicSubtitle
    } else {
        "$trackCount ${strings.filterSongs} · ${index.albums.size} ${strings.filterAlbums} · ${index.artists.size} ${strings.filterArtists}"
    }

private const val LOCAL_QUERY_DEBOUNCE_MS = 140L
