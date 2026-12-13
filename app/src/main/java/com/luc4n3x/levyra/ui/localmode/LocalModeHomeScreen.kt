package com.luc4n3x.levyra.ui.localmode

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalAlbumGroup
import com.luc4n3x.levyra.data.locallibrary.LocalArtistGroup
import com.luc4n3x.levyra.data.locallibrary.LocalFolderGroup
import com.luc4n3x.levyra.data.locallibrary.LocalMediaStoreScanner
import com.luc4n3x.levyra.data.locallibrary.LocalScanMode
import com.luc4n3x.levyra.data.locallibrary.filterLocalModePlaylists
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.domain.LibrarySort
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.library.AddTracksToPlaylistDialog
import com.luc4n3x.levyra.ui.library.LibraryEmpty
import com.luc4n3x.levyra.ui.library.LibraryNameDialog
import com.luc4n3x.levyra.ui.library.LibraryPlaylistRow
import com.luc4n3x.levyra.ui.library.LibraryTrackRow
import com.luc4n3x.levyra.ui.library.LocalLibraryAlphabetIndex
import com.luc4n3x.levyra.ui.library.LocalLibraryAlphabetRail
import com.luc4n3x.levyra.ui.library.LocalLibraryQualityFilter
import com.luc4n3x.levyra.ui.library.LocalLibraryTab
import com.luc4n3x.levyra.ui.library.filterByLocalQuality
import com.luc4n3x.levyra.ui.library.filteredByLocalQuality
import com.luc4n3x.levyra.ui.library.localAudioSummary
import com.luc4n3x.levyra.ui.library.localLibraryAlphabetIndex
import com.luc4n3x.levyra.ui.library.localLibraryQualityFilters
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.PrismDesign
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LocalModeHomeTab { Songs, Albums, Artists, Playlists, Folders }

private data class LocalModeHomeProjection(
    val songs: List<Track> = emptyList(),
    val albums: List<LocalAlbumGroup> = emptyList(),
    val artists: List<LocalArtistGroup> = emptyList(),
    val folders: List<LocalFolderGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val availableQualityFilters: List<LocalLibraryQualityFilter> = listOf(LocalLibraryQualityFilter.All),
    val effectiveQualityFilter: LocalLibraryQualityFilter = LocalLibraryQualityFilter.All,
    val alphabetIndex: LocalLibraryAlphabetIndex = LocalLibraryAlphabetIndex()
)

@Composable
internal fun LocalModeHomeScreen(
    viewModel: LibraryViewModel,
    bottomPadding: Dp,
    backEnabled: Boolean,
    onTrackActions: (Track) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val gutter = localModeHorizontalGutter()

    var activeTabName by rememberSaveable { mutableStateOf(LocalModeHomeTab.Songs.name) }
    val activeTab = LocalModeHomeTab.entries.firstOrNull { it.name == activeTabName } ?: LocalModeHomeTab.Songs
    var qualityFilterName by rememberSaveable { mutableStateOf(LocalLibraryQualityFilter.All.name) }
    val qualityFilter = LocalLibraryQualityFilter.entries.firstOrNull { it.name == qualityFilterName }
        ?: LocalLibraryQualityFilter.All
    var detailType by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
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

    val permission = remember { LocalMediaStoreScanner.requiredPermission() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionRequestedOnce = true
        viewModel.refreshLocalLibraryAccess()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLocalLibraryAccess()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshLocalLibraryAccess()
    }

    BackHandler(enabled = backEnabled && detailTarget == null && activeTab != LocalModeHomeTab.Songs) {
        activeTabName = LocalModeHomeTab.Songs.name
    }

    val library = state.localLibrary
    val catalog = library.catalog
    val sort = state.interfaceSettings.librarySort
    val sortDirection = state.interfaceSettings.librarySortDirection
    val nowMs = remember(catalog.totalCount, library.lastScanAt) { System.currentTimeMillis() }

    val projection by produceState(
        initialValue = LocalModeHomeProjection(
            songs = catalog.songs,
            albums = catalog.albums,
            artists = catalog.artists,
            folders = catalog.folders
        ),
        keys = arrayOf(library, activeTab, qualityFilter, state.playlists, state.downloadedTrackIds, sort)
    ) {
        value = withContext(Dispatchers.Default) {
            val availableFilters = localLibraryQualityFilters(catalog.mediaByUri.values, nowMs)
            val effectiveFilter = qualityFilter.takeIf { it in availableFilters } ?: LocalLibraryQualityFilter.All
            val filteredSongs = catalog.songs.filterByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs)
            val filteredAlbums = catalog.albums.mapNotNull { it.filteredByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs) }
            val filteredArtists = catalog.artists.mapNotNull { it.filteredByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs) }
            val filteredFolders = catalog.folders.mapNotNull { it.filteredByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs) }
            val localIds = catalog.songs.mapTo(HashSet()) { it.id }
            val localPlaylists = filterLocalModePlaylists(
                playlists = state.playlists.filterNot { it.hidden },
                downloadedTrackIds = state.downloadedTrackIds,
                localTrackIds = localIds
            )
            val mappedTab = when (activeTab) {
                LocalModeHomeTab.Songs -> LocalLibraryTab.Songs
                LocalModeHomeTab.Albums -> LocalLibraryTab.Albums
                LocalModeHomeTab.Artists -> LocalLibraryTab.Artists
                LocalModeHomeTab.Playlists, LocalModeHomeTab.Folders -> LocalLibraryTab.Folders
            }
            val alphabetIndex = if (activeTab == LocalModeHomeTab.Songs || activeTab == LocalModeHomeTab.Artists) {
                localLibraryAlphabetIndex(
                    library = library,
                    tab = mappedTab,
                    qualityFilter = effectiveFilter,
                    query = "",
                    nowMs = nowMs,
                    songsAlphabetical = sort == LibrarySort.Title
                )
            } else {
                LocalLibraryAlphabetIndex()
            }
            LocalModeHomeProjection(
                songs = filteredSongs,
                albums = filteredAlbums,
                artists = filteredArtists,
                folders = filteredFolders,
                playlists = localPlaylists,
                availableQualityFilters = availableFilters,
                effectiveQualityFilter = effectiveFilter,
                alphabetIndex = alphabetIndex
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
        val showSettingsFallback = permissionRequestedOnce &&
            !library.permissionGranted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)

        val headerSubtitle = when {
            !library.permissionGranted -> strings.localPermissionRequired
            library.scanning -> strings.localScanning
            catalog.totalCount > 0 -> "${copy.formatTrackCount(catalog.totalCount)} · ${copy.formatAlbumCount(catalog.albums.size)}"
            library.message.isNotBlank() -> library.message
            else -> strings.localOnDeviceSubtitle
        }

        val leadingItemCount = remember(
            library.permissionGranted,
            catalog.totalCount,
            projection.availableQualityFilters.size,
            activeTab
        ) {
            if (!library.permissionGranted || catalog.totalCount == 0) {
                0
            } else {
                3 + if (projection.availableQualityFilters.size > 1 && activeTab != LocalModeHomeTab.Playlists) 1 else 0
            }
        }

        val activeLetter by remember(projection.alphabetIndex, leadingItemCount) {
            derivedStateOf {
                if (!projection.alphabetIndex.visible) return@derivedStateOf null
                val firstContent = (listState.firstVisibleItemIndex - leadingItemCount).coerceAtLeast(0)
                projection.alphabetIndex.targets.lastOrNull { it.contentIndex <= firstContent }?.letter
                    ?: projection.alphabetIndex.targets.firstOrNull()?.letter
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            val albumColumns = remember(maxWidth) {
                ((maxWidth.value - (gutter.value * 2f)) / 172f).toInt().coerceIn(2, 4)
            }
            val albumRows = remember(projection.albums, albumColumns) {
                projection.albums.chunked(albumColumns)
            }
            val rightInset = if (projection.alphabetIndex.visible) gutter + 24.dp else gutter

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = gutter, end = rightInset, top = 6.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "local-home-header", contentType = "header") {
                    LocalModeTopHeader(
                        title = copy.homeTitle,
                        subtitle = headerSubtitle,
                        scanning = library.scanning,
                        onOpenSort = if (library.permissionGranted && catalog.totalCount > 0) {
                            { showSortSheet = true }
                        } else null,
                        onQuickScan = if (library.permissionGranted) {
                            { viewModel.requestLocalLibraryScan(LocalScanMode.Quick) }
                        } else null,
                        onFullScan = if (library.permissionGranted) {
                            { viewModel.requestLocalLibraryScan(LocalScanMode.Full) }
                        } else null,
                        onRebuildDownloads = if (library.permissionGranted) {
                            { viewModel.requestLocalLibraryScan(LocalScanMode.RebuildLevyra) }
                        } else null,
                        onOpenSettings = viewModel::openSettings
                    )
                }

                if (!library.permissionGranted) {
                    item(key = "local-home-permission", contentType = "permission") {
                        LocalModePermissionPrompt(
                            showSettingsFallback = showSettingsFallback,
                            onRequestPermission = { permissionLauncher.launch(permission) },
                            onOpenAppSettings = { openAppStorageSettings(context) },
                            onExitLocalMode = { viewModel.setLocalModeEnabled(false) }
                        )
                    }
                } else if (catalog.totalCount == 0 && projection.playlists.isEmpty()) {
                    item(key = "local-home-empty", contentType = "empty") {
                        LocalModeEmptyLibraryCard(
                            scanning = library.scanning,
                            onRescan = { viewModel.requestLocalLibraryScan(LocalScanMode.Full) },
                            onExitLocalMode = { viewModel.setLocalModeEnabled(false) }
                        )
                    }
                } else {
                    item(key = "local-home-cta", contentType = "cta") {
                        val actionTracks = when (activeTab) {
                            LocalModeHomeTab.Playlists -> projection.playlists.flatMap { it.tracks }.distinctBy { it.streamUrl }
                            else -> projection.songs
                        }
                        LocalModePlayShuffleBar(
                            enabled = actionTracks.isNotEmpty(),
                            onPlayAll = { actionTracks.firstOrNull()?.let { viewModel.playLocalTracks(actionTracks, it) } },
                            onShuffle = { viewModel.playLocalTracksShuffled(actionTracks) }
                        )
                    }

                    item(key = "local-home-tabs", contentType = "tabs") {
                        LocalModeFilterStrip(
                            items = LocalModeHomeTab.entries,
                            selected = activeTab,
                            labelOf = { tab ->
                                when (tab) {
                                    LocalModeHomeTab.Songs -> strings.songsPlain
                                    LocalModeHomeTab.Albums -> strings.albumsPlain
                                    LocalModeHomeTab.Artists -> strings.artists
                                    LocalModeHomeTab.Playlists -> strings.playlistsPlain
                                    LocalModeHomeTab.Folders -> strings.localFolders
                                }
                            },
                            keyOf = { "tab-${it.name}" },
                            gutter = gutter,
                            onSelect = { selected -> activeTabName = selected.name }
                        )
                    }

                    if (projection.availableQualityFilters.size > 1 && activeTab != LocalModeHomeTab.Playlists) {
                        item(key = "local-home-quality", contentType = "quality-filters") {
                            LocalModeQualityChipRow(
                                filters = projection.availableQualityFilters,
                                selected = projection.effectiveQualityFilter,
                                gutter = gutter,
                                onSelect = { selected -> qualityFilterName = selected.name }
                            )
                        }
                    }

                    when (activeTab) {
                        LocalModeHomeTab.Songs -> {
                            if (projection.songs.isEmpty()) {
                                item(key = "local-songs-empty", contentType = "empty") {
                                    LibraryEmpty(Icons.Rounded.LibraryMusic, strings.localEmpty)
                                }
                            } else {
                                items(
                                    items = projection.songs,
                                    key = { "lm-song-${it.streamUrl}" },
                                    contentType = { "local-track" }
                                ) { track ->
                                    val media = catalog.mediaByUri[track.streamUrl]
                                    LibraryTrackRow(
                                        track = track,
                                        selected = false,
                                        selectionActive = false,
                                        isCurrent = state.currentTrack?.streamUrl == track.streamUrl,
                                        isPlaying = state.isPlaying && state.currentTrack?.streamUrl == track.streamUrl,
                                        isFavorite = track.id in state.favoriteIds,
                                        isDownloaded = true,
                                        downloadProgress = null,
                                        metadata = if (track.streamUrl in state.queueUnavailableUris) {
                                            strings.localFileUnavailable
                                        } else {
                                            media?.localAudioSummary()
                                        },
                                        onClick = { viewModel.playLocalTracks(projection.songs, track) },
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

                        LocalModeHomeTab.Albums -> {
                            if (albumRows.isEmpty()) {
                                item(key = "local-albums-empty", contentType = "empty") {
                                    LibraryEmpty(Icons.Rounded.LibraryMusic, strings.localEmpty)
                                }
                            } else {
                                items(
                                    items = albumRows,
                                    key = { row -> "lm-album-row-${row.first().key}" },
                                    contentType = { "album-grid-row" }
                                ) { rowAlbums ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowAlbums.forEach { album ->
                                            LocalModeAlbumTile(
                                                album = album,
                                                onClick = { openDetail(LocalModeDetailTarget.Album(album.key)) },
                                                onPlay = {
                                                    album.tracks.firstOrNull()?.let { viewModel.playLocalTracks(album.tracks, it) }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(albumColumns - rowAlbums.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        LocalModeHomeTab.Artists -> {
                            if (projection.artists.isEmpty()) {
                                item(key = "local-artists-empty", contentType = "empty") {
                                    LibraryEmpty(Icons.Rounded.LibraryMusic, strings.localEmpty)
                                }
                            } else {
                                items(
                                    items = projection.artists,
                                    key = { "lm-artist-${it.key}" },
                                    contentType = { "local-artist" }
                                ) { artist ->
                                    LocalModeArtistItemRow(
                                        artist = artist,
                                        onClick = { openDetail(LocalModeDetailTarget.Artist(artist.key)) },
                                        onPlay = {
                                            artist.tracks.firstOrNull()?.let { viewModel.playLocalTracks(artist.tracks, it) }
                                        }
                                    )
                                }
                            }
                        }

                        LocalModeHomeTab.Playlists -> {
                            item(key = "local-playlist-create", contentType = "create-playlist") {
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
                                item(key = "local-playlists-empty", contentType = "empty") {
                                    LibraryEmpty(Icons.Rounded.LibraryMusic, copy.noPlaylists)
                                }
                            } else {
                                items(
                                    items = projection.playlists,
                                    key = { "lm-playlist-${it.id}" },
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

                        LocalModeHomeTab.Folders -> {
                            if (projection.folders.isEmpty()) {
                                item(key = "local-folders-empty", contentType = "empty") {
                                    LibraryEmpty(Icons.Rounded.LibraryMusic, strings.localEmpty)
                                }
                            } else {
                                items(
                                    items = projection.folders,
                                    key = { "lm-folder-${it.key}" },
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

                    if (catalog.hiddenDuplicateCount > 0 && activeTab == LocalModeHomeTab.Songs) {
                        item(key = "local-home-duplicates", contentType = "note") {
                            Text(
                                text = "${strings.localDuplicatesHidden} · ${catalog.hiddenDuplicateCount}",
                                color = LevyraMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            if (projection.alphabetIndex.visible) {
                LocalLibraryAlphabetRail(
                    index = projection.alphabetIndex,
                    activeLetter = activeLetter,
                    onJump = { contentIndex ->
                        scope.launch {
                            listState.scrollToItem((leadingItemCount + contentIndex).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp, bottom = bottomPadding / 2)
                )
            }
        }
    }

    if (showSortSheet) {
        LocalModeSortSheet(
            sort = sort,
            direction = sortDirection,
            onSelectSort = viewModel::setLibrarySort,
            onDismiss = { showSortSheet = false }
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
