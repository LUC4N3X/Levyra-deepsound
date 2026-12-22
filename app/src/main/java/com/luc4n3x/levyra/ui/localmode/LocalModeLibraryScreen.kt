package com.luc4n3x.levyra.ui.localmode

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalScanMode
import com.luc4n3x.levyra.data.locallibrary.filterLocalModePlaylists
import com.luc4n3x.levyra.data.locallibrary.filterLocalModeTracks
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.library.AddTracksToPlaylistDialog
import com.luc4n3x.levyra.ui.library.LibraryEmpty
import com.luc4n3x.levyra.ui.library.LibraryNameDialog
import com.luc4n3x.levyra.ui.library.LibraryPlaylistRow
import com.luc4n3x.levyra.ui.library.LibraryTrackRow
import com.luc4n3x.levyra.ui.library.localAudioSummary
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.PrismDesign
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class LocalLibrarySection { Playlists, Favorites, Folders }

private data class LocalLibraryProjection(
    val playlists: List<Playlist> = emptyList(),
    val favorites: List<Track> = emptyList()
)

@Composable
internal fun LocalModeLibraryScreen(
    viewModel: LibraryViewModel,
    bottomPadding: Dp,
    backEnabled: Boolean,
    onTrackActions: (Track) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current

    var sectionName by rememberSaveable { mutableStateOf(LocalLibrarySection.Playlists.name) }
    val section = LocalLibrarySection.entries.firstOrNull { it.name == sectionName } ?: LocalLibrarySection.Playlists
    var detailType by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var addToPlaylistTarget by remember { mutableStateOf<Track?>(null) }
    var tagEditorTarget by remember { mutableStateOf<LocalMediaEntity?>(null) }

    val detailTarget = remember(detailType, detailKey) { LocalModeDetailTarget.of(detailType, detailKey) }
    val openDetail: (LocalModeDetailTarget?) -> Unit = { target ->
        detailType = target?.typeName
        detailKey = target?.key
    }

    BackHandler(enabled = backEnabled && detailTarget == null && section != LocalLibrarySection.Playlists) {
        sectionName = LocalLibrarySection.Playlists.name
    }

    val catalog = state.localLibrary.catalog
    val projection by produceState(
        initialValue = LocalLibraryProjection(),
        keys = arrayOf(state.playlists, state.favorites, state.downloadedTrackIds, catalog.songs)
    ) {
        value = withContext(Dispatchers.Default) {
            buildLocalLibraryProjection(catalog.songs, state.playlists, state.favorites, state.downloadedTrackIds)
        }
    }

    if (detailTarget != null) {
        LocalModeDetailScreen(
            target = detailTarget,
            albums = catalog.albums,
            artists = catalog.artists,
            folderTree = catalog.folderTree,
            mediaByUri = catalog.mediaByUri,
            currentTrack = state.currentTrack,
            isPlaying = state.isPlaying,
            favoriteIds = state.favoriteIds,
            unavailableUris = state.queueUnavailableUris,
            bottomPadding = bottomPadding,
            onBack = { openDetail(null) },
            onOpenAlbum = { key -> openDetail(LocalModeDetailTarget.Album(key)) },
            onOpenArtist = { key -> openDetail(LocalModeDetailTarget.Artist(key)) },
            onPlayTracks = viewModel::playLocalTracks,
            onShuffleTracks = viewModel::playLocalTracksShuffled,
            onAddToQueue = viewModel::addToQueue,
            onToggleFavorite = viewModel::toggleFavorite,
            onAddToPlaylist = { addToPlaylistTarget = it },
            onEditTags = { track -> tagEditorTarget = catalog.mediaByUri[track.streamUrl] },
            onTrackActions = onTrackActions,
            onHideFolder = { folderKey -> viewModel.setLocalFolderHidden(folderKey, true) },
            onOpenFolder = { key -> openDetail(LocalModeDetailTarget.Folder(key)) }
        )
    } else {
        LocalLibraryList(
            viewModel = viewModel,
            state = state,
            projection = projection,
            section = section,
            bottomPadding = bottomPadding,
            onSelectSection = { sectionName = it.name },
            onCreatePlaylist = { showCreatePlaylistDialog = true },
            onOpenDetail = openDetail,
            onAddToPlaylist = { addToPlaylistTarget = it },
            onEditTags = { tagEditorTarget = it },
            onTrackActions = onTrackActions
        )
    }

    if (showCreatePlaylistDialog) {
        LibraryNameDialog(
            title = strings.createNewPlaylist,
            initialValue = "",
            confirmLabel = strings.create,
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    addToPlaylistTarget?.let { target ->
        AddTracksToPlaylistDialog(
            tracks = listOf(target),
            playlists = projection.playlists,
            onDismiss = { addToPlaylistTarget = null },
            onAdd = { playlistId ->
                viewModel.addToPlaylist(playlistId, target)
                addToPlaylistTarget = null
            },
            onCreate = { name ->
                viewModel.createPlaylist(name, target)
                addToPlaylistTarget = null
            }
        )
    }

    LocalModeTagEditorHost(
        viewModel = viewModel,
        target = tagEditorTarget,
        onDismiss = { tagEditorTarget = null }
    )
}

private fun buildLocalLibraryProjection(
    songs: List<Track>,
    playlists: List<Playlist>,
    favorites: List<Track>,
    downloadedTrackIds: Set<String>
): LocalLibraryProjection {
    val localIds = songs.mapTo(HashSet()) { it.id }
    val localTrackById = songs.associateBy { it.id }
    return LocalLibraryProjection(
        playlists = filterLocalModePlaylists(
            playlists = playlists.filterNot { it.hidden },
            downloadedTrackIds = downloadedTrackIds,
            localTrackIds = localIds
        ),
        favorites = filterLocalModeTracks(
            tracks = favorites,
            downloadedTrackIds = downloadedTrackIds,
            localTrackIds = localIds
        ).map { fav -> localTrackById[fav.id] ?: fav }
    )
}

private class LocalLibraryListScope(
    val viewModel: LibraryViewModel,
    val state: LevyraUiState,
    val projection: LocalLibraryProjection,
    val onCreatePlaylist: () -> Unit,
    val onOpenDetail: (LocalModeDetailTarget?) -> Unit,
    val onAddToPlaylist: (Track) -> Unit,
    val onEditTags: (LocalMediaEntity) -> Unit,
    val onTrackActions: (Track) -> Unit
)

@Composable
private fun LocalLibraryList(
    viewModel: LibraryViewModel,
    state: LevyraUiState,
    projection: LocalLibraryProjection,
    section: LocalLibrarySection,
    bottomPadding: Dp,
    onSelectSection: (LocalLibrarySection) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenDetail: (LocalModeDetailTarget?) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditTags: (LocalMediaEntity) -> Unit,
    onTrackActions: (Track) -> Unit
) {
    val gutter = localModeHorizontalGutter()
    val scope = LocalLibraryListScope(
        viewModel = viewModel,
        state = state,
        projection = projection,
        onCreatePlaylist = onCreatePlaylist,
        onOpenDetail = onOpenDetail,
        onAddToPlaylist = onAddToPlaylist,
        onEditTags = onEditTags,
        onTrackActions = onTrackActions
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = gutter, end = gutter, top = 6.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "local-lib-header", contentType = "header") {
            LocalLibraryHeader(viewModel, state, projection)
        }
        item(key = "local-lib-tabs", contentType = "tabs") {
            LocalLibrarySectionStrip(section, gutter, onSelectSection)
        }
        when (section) {
            LocalLibrarySection.Playlists -> localLibraryPlaylists(scope)
            LocalLibrarySection.Favorites -> localLibraryFavorites(scope)
            LocalLibrarySection.Folders -> localLibraryFolders(scope)
        }
    }
}

@Composable
private fun LocalLibraryHeader(viewModel: LibraryViewModel, state: LevyraUiState, projection: LocalLibraryProjection) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val granted = state.localLibrary.permissionGranted
    val scan: (LocalScanMode) -> (() -> Unit)? = { mode ->
        if (granted) {
            { viewModel.requestLocalLibraryScan(mode) }
        } else {
            null
        }
    }
    LocalModeTopHeader(
        title = strings.libraryTitle,
        subtitle = "${projection.playlists.size} ${strings.playlistsPlain} · ${copy.formatTrackCount(projection.favorites.size)}",
        scanning = state.localLibrary.scanning,
        onQuickScan = scan(LocalScanMode.Quick),
        onFullScan = scan(LocalScanMode.Full),
        onOpenSettings = viewModel::openSettings
    )
}

@Composable
private fun LocalLibrarySectionStrip(
    section: LocalLibrarySection,
    gutter: Dp,
    onSelect: (LocalLibrarySection) -> Unit
) {
    val strings = LocalLevyraStrings.current
    LocalModeFilterStrip(
        items = LocalLibrarySection.entries,
        selected = section,
        labelOf = { tab ->
            when (tab) {
                LocalLibrarySection.Playlists -> strings.playlistsPlain
                LocalLibrarySection.Favorites -> strings.favorites
                LocalLibrarySection.Folders -> strings.localFolders
            }
        },
        keyOf = { "lib-tab-${it.name}" },
        gutter = gutter,
        onSelect = onSelect
    )
}

private fun LazyListScope.localLibraryPlaylists(scope: LocalLibraryListScope) {
    item(key = "local-lib-new-playlist", contentType = "cta") {
        FilledTonalButton(
            onClick = scope.onCreatePlaylist,
            shape = RoundedCornerShape(PrismDesign.controlCorner),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(LocalLevyraStrings.current.createNewPlaylist, fontWeight = FontWeight.Bold)
        }
    }
    val playlists = scope.projection.playlists
    if (playlists.isEmpty()) {
        item(key = "local-lib-playlists-empty", contentType = "empty") {
            val strings = LocalLevyraStrings.current
            LibraryEmpty(Icons.Rounded.LibraryMusic, remember(strings.code) { localModeCopy(strings.code) }.noPlaylists)
        }
        return
    }
    items(
        items = playlists,
        key = { "lm-lib-playlist-${it.id}" },
        contentType = { "local-playlist" }
    ) { playlist ->
        LibraryPlaylistRow(
            playlist = playlist,
            selected = false,
            selectionActive = false,
            onClick = { scope.viewModel.openPlaylist(playlist.id) },
            onLongClick = { scope.viewModel.openPlaylist(playlist.id) },
            onPlay = { scope.viewModel.playPlaylist(playlist.id) }
        )
    }
}

private fun LazyListScope.localLibraryFavorites(scope: LocalLibraryListScope) {
    val favorites = scope.projection.favorites
    if (favorites.isEmpty()) {
        item(key = "local-lib-favorites-empty", contentType = "empty") {
            val strings = LocalLevyraStrings.current
            LibraryEmpty(Icons.Rounded.FavoriteBorder, remember(strings.code) { localModeCopy(strings.code) }.noFavorites)
        }
        return
    }
    item(key = "local-lib-favorites-cta", contentType = "cta") {
        LocalModePlayShuffleBar(
            enabled = favorites.isNotEmpty(),
            onPlayAll = { favorites.firstOrNull()?.let { scope.viewModel.playLocalTracks(favorites, it) } },
            onShuffle = { scope.viewModel.playLocalTracksShuffled(favorites) }
        )
    }
    items(
        items = favorites,
        key = { "lm-lib-fav-${it.id}-${it.streamUrl}" },
        contentType = { "local-track" }
    ) { track ->
        LocalLibraryFavoriteRow(track, scope)
    }
}

@Composable
private fun LocalLibraryFavoriteRow(track: Track, scope: LocalLibraryListScope) {
    val state = scope.state
    val media = state.localLibrary.catalog.mediaByUri[track.streamUrl]
    val isCurrent = state.currentTrack?.streamUrl == track.streamUrl
    val editable = media?.takeIf { it.isSafeTagEditorFormat() }
    LibraryTrackRow(
        track = track,
        selected = false,
        selectionActive = false,
        isCurrent = isCurrent,
        isPlaying = state.isPlaying && isCurrent,
        isFavorite = true,
        isDownloaded = true,
        downloadProgress = null,
        metadata = media?.localAudioSummary(),
        onClick = { scope.viewModel.playLocalTracks(scope.projection.favorites, track) },
        onLongClick = { scope.onTrackActions(track) },
        onFavorite = { scope.viewModel.toggleFavorite(track) },
        onDownload = {},
        onQueue = { scope.viewModel.addToQueue(track) },
        onAddToPlaylist = { scope.onAddToPlaylist(track) },
        onEditTags = editable?.let { { scope.onEditTags(it) } }
    )
}

private fun LazyListScope.localLibraryFolders(scope: LocalLibraryListScope) {
    val library = scope.state.localLibrary
    if (library.excludedFolders.isNotEmpty()) {
        item(key = "local-lib-hidden-folders", contentType = "hidden-folders") {
            LocalLibraryHiddenFoldersCard(library.excludedFolders) { folderKey ->
                scope.viewModel.setLocalFolderHidden(folderKey, false)
            }
        }
    }
    if (library.catalog.folders.isEmpty()) {
        item(key = "local-lib-folders-empty", contentType = "empty") {
            LibraryEmpty(Icons.Rounded.Folder, LocalLevyraStrings.current.localEmpty)
        }
        return
    }
    items(
        items = library.catalog.folderTree.roots(),
        key = { "lm-lib-folder-${it.key}" },
        contentType = { "local-folder" }
    ) { folder ->
        LocalModeFolderItemRow(
            folder = folder,
            onClick = { scope.onOpenDetail(LocalModeDetailTarget.Folder(folder.key)) },
            onPlay = { folder.tracks.firstOrNull()?.let { scope.viewModel.playLocalTracks(folder.tracks, it) } },
            onHide = { scope.viewModel.setLocalFolderHidden(folder.key, true) }
        )
    }
}

@Composable
private fun LocalLibraryHiddenFoldersCard(excludedFolders: Collection<String>, onRestore: (String) -> Unit) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(PrismDesign.tileCorner),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = copy.formatHiddenFolders(excludedFolders.size),
                    color = LevyraText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            TextButton(onClick = { excludedFolders.forEach(onRestore) }) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(copy.restoreFolders, color = LevyraCyan, fontWeight = FontWeight.Bold)
            }
        }
    }
}
