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
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val gutter = localModeHorizontalGutter()

    var sectionName by rememberSaveable { mutableStateOf(LocalLibrarySection.Playlists.name) }
    val section = LocalLibrarySection.entries.firstOrNull { it.name == sectionName } ?: LocalLibrarySection.Playlists
    var detailType by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var addToPlaylistTarget by remember { mutableStateOf<Track?>(null) }
    var tagEditorTarget by remember { mutableStateOf<LocalMediaEntity?>(null) }

    val detailTarget = remember(detailType, detailKey) {
        val key = detailKey ?: return@remember null
        when (detailType) {
            "album" -> LocalModeDetailTarget.Album(key)
            "artist" -> LocalModeDetailTarget.Artist(key)
            "folder" -> LocalModeDetailTarget.Folder(key)
            else -> null
        }
    }

    fun openDetail(target: LocalModeDetailTarget?) {
        when (target) {
            is LocalModeDetailTarget.Album -> {
                detailType = "album"
                detailKey = target.key
            }
            is LocalModeDetailTarget.Artist -> {
                detailType = "artist"
                detailKey = target.key
            }
            is LocalModeDetailTarget.Folder -> {
                detailType = "folder"
                detailKey = target.key
            }
            null -> {
                detailType = null
                detailKey = null
            }
        }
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
            val localIds = catalog.songs.mapTo(HashSet()) { it.id }
            val localTrackById = catalog.songs.associateBy { it.id }
            val localPlaylists = filterLocalModePlaylists(
                playlists = state.playlists.filterNot { it.hidden },
                downloadedTrackIds = state.downloadedTrackIds,
                localTrackIds = localIds
            )
            val localFavorites = filterLocalModeTracks(
                tracks = state.favorites,
                downloadedTrackIds = state.downloadedTrackIds,
                localTrackIds = localIds
            ).map { fav -> localTrackById[fav.id] ?: fav }
            LocalLibraryProjection(
                playlists = localPlaylists,
                favorites = localFavorites
            )
        }
    }

    if (detailTarget != null) {
        LocalModeDetailScreen(
            target = detailTarget,
            albums = catalog.albums,
            artists = catalog.artists,
            folders = catalog.folders,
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
            onHideFolder = { folderKey -> viewModel.setLocalFolderHidden(folderKey, true) }
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = gutter, end = gutter, top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "local-lib-header", contentType = "header") {
                LocalModeTopHeader(
                    title = strings.libraryTitle,
                    subtitle = "${projection.playlists.size} ${strings.playlistsPlain} · ${copy.formatTrackCount(projection.favorites.size)}",
                    scanning = state.localLibrary.scanning,
                    onQuickScan = if (state.localLibrary.permissionGranted) {
                        { viewModel.requestLocalLibraryScan(LocalScanMode.Quick) }
                    } else null,
                    onFullScan = if (state.localLibrary.permissionGranted) {
                        { viewModel.requestLocalLibraryScan(LocalScanMode.Full) }
                    } else null,
                    onOpenSettings = viewModel::openSettings
                )
            }

            item(key = "local-lib-tabs", contentType = "tabs") {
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
                    onSelect = { sectionName = it.name }
                )
            }

            when (section) {
                LocalLibrarySection.Playlists -> {
                    item(key = "local-lib-new-playlist", contentType = "cta") {
                        FilledTonalButton(
                            onClick = { showCreatePlaylistDialog = true },
                            shape = RoundedCornerShape(PrismDesign.controlCorner),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.createNewPlaylist, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (projection.playlists.isEmpty()) {
                        item(key = "local-lib-playlists-empty", contentType = "empty") {
                            LibraryEmpty(Icons.Rounded.LibraryMusic, copy.noPlaylists)
                        }
                    } else {
                        items(
                            items = projection.playlists,
                            key = { "lm-lib-playlist-${it.id}" },
                            contentType = { "local-playlist" }
                        ) { playlist ->
                            LibraryPlaylistRow(
                                playlist = playlist,
                                selected = false,
                                selectionActive = false,
                                onClick = { viewModel.openPlaylist(playlist.id) },
                                onLongClick = { viewModel.openPlaylist(playlist.id) },
                                onPlay = { viewModel.playPlaylist(playlist.id) }
                            )
                        }
                    }
                }

                LocalLibrarySection.Favorites -> {
                    if (projection.favorites.isEmpty()) {
                        item(key = "local-lib-favorites-empty", contentType = "empty") {
                            LibraryEmpty(Icons.Rounded.FavoriteBorder, copy.noFavorites)
                        }
                    } else {
                        item(key = "local-lib-favorites-cta", contentType = "cta") {
                            LocalModePlayShuffleBar(
                                enabled = projection.favorites.isNotEmpty(),
                                onPlayAll = {
                                    projection.favorites.firstOrNull()?.let { viewModel.playLocalTracks(projection.favorites, it) }
                                },
                                onShuffle = { viewModel.playLocalTracksShuffled(projection.favorites) }
                            )
                        }
                        items(
                            items = projection.favorites,
                            key = { "lm-lib-fav-${it.id}-${it.streamUrl}" },
                            contentType = { "local-track" }
                        ) { track ->
                            val media = catalog.mediaByUri[track.streamUrl]
                            LibraryTrackRow(
                                track = track,
                                selected = false,
                                selectionActive = false,
                                isCurrent = state.currentTrack?.streamUrl == track.streamUrl,
                                isPlaying = state.isPlaying && state.currentTrack?.streamUrl == track.streamUrl,
                                isFavorite = true,
                                isDownloaded = true,
                                downloadProgress = null,
                                metadata = media?.localAudioSummary(),
                                onClick = { viewModel.playLocalTracks(projection.favorites, track) },
                                onLongClick = { onTrackActions(track) },
                                onFavorite = { viewModel.toggleFavorite(track) },
                                onDownload = {},
                                onQueue = { viewModel.addToQueue(track) },
                                onAddToPlaylist = { addToPlaylistTarget = track },
                                onEditTags = media?.takeIf { it.isSafeTagEditorFormat() }?.let { { tagEditorTarget = it } }
                            )
                        }
                    }
                }

                LocalLibrarySection.Folders -> {
                    if (state.localLibrary.excludedFolders.isNotEmpty()) {
                        item(key = "local-lib-hidden-folders", contentType = "hidden-folders") {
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
                                            text = copy.formatHiddenFolders(state.localLibrary.excludedFolders.size),
                                            color = LevyraText,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            state.localLibrary.excludedFolders.forEach { folderKey ->
                                                viewModel.setLocalFolderHidden(folderKey, false)
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(copy.restoreFolders, color = LevyraCyan, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    if (catalog.folders.isEmpty()) {
                        item(key = "local-lib-folders-empty", contentType = "empty") {
                            LibraryEmpty(Icons.Rounded.Folder, strings.localEmpty)
                        }
                    } else {
                        items(
                            items = catalog.folders,
                            key = { "lm-lib-folder-${it.key}" },
                            contentType = { "local-folder" }
                        ) { folder ->
                            LocalModeFolderItemRow(
                                folder = folder,
                                onClick = { openDetail(LocalModeDetailTarget.Folder(folder.key)) },
                                onPlay = {
                                    folder.tracks.firstOrNull()?.let { viewModel.playLocalTracks(folder.tracks, it) }
                                },
                                onHide = { viewModel.setLocalFolderHidden(folder.key, true) }
                            )
                        }
                    }
                }
            }
        }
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
