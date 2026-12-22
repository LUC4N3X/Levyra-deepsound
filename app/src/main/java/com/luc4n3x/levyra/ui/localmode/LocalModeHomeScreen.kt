package com.luc4n3x.levyra.ui.localmode

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import com.luc4n3x.levyra.viewmodel.LocalLibraryUiState
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.ui.i18n.LocalModeCopy
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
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
import com.luc4n3x.levyra.data.locallibrary.LocalFolderTree
import com.luc4n3x.levyra.data.locallibrary.localFolderTree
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
    val folderTree: LocalFolderTree = LocalFolderTree(emptyMap(), emptyList()),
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

    var activeTabName by rememberSaveable { mutableStateOf(LocalModeHomeTab.Songs.name) }
    val activeTab = LocalModeHomeTab.entries.firstOrNull { it.name == activeTabName } ?: LocalModeHomeTab.Songs
    var qualityFilterName by rememberSaveable { mutableStateOf(LocalLibraryQualityFilter.All.name) }
    val qualityFilter = LocalLibraryQualityFilter.entries.firstOrNull { it.name == qualityFilterName }
        ?: LocalLibraryQualityFilter.All
    var detailType by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var addToPlaylistTarget by remember { mutableStateOf<Track?>(null) }
    var tagEditorTarget by remember { mutableStateOf<LocalMediaEntity?>(null) }
    val listState = rememberLazyListState()

    val detailTarget = remember(detailType, detailKey) { LocalModeDetailTarget.of(detailType, detailKey) }
    val openDetail: (LocalModeDetailTarget?) -> Unit = { target ->
        detailType = target?.typeName
        detailKey = target?.key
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
    val nowMs = remember(catalog.totalCount, library.lastScanAt) { System.currentTimeMillis() }

    val projection by produceState(
        initialValue = LocalModeHomeProjection(
            songs = catalog.songs,
            albums = catalog.albums,
            artists = catalog.artists,
            folders = catalog.folderTree.roots(),
            folderTree = catalog.folderTree
        ),
        keys = arrayOf(library, activeTab, qualityFilter, state.playlists, state.downloadedTrackIds, sort)
    ) {
        value = withContext(Dispatchers.Default) {
            buildLocalModeHomeProjection(
                library = library,
                activeTab = activeTab,
                qualityFilter = qualityFilter,
                playlists = state.playlists,
                downloadedTrackIds = state.downloadedTrackIds,
                sort = sort,
                nowMs = nowMs
            )
        }
    }

    if (detailTarget != null) {
        LocalModeDetailScreen(
            target = detailTarget,
            albums = catalog.albums,
            artists = catalog.artists,
            folderTree = projection.folderTree,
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
        LocalModeHomeList(
            viewModel = viewModel,
            state = state,
            projection = projection,
            activeTab = activeTab,
            listState = listState,
            bottomPadding = bottomPadding,
            actions = LocalModeHomeActions(
                onSelectTab = { activeTabName = it.name },
                onSelectQuality = { qualityFilterName = it.name },
                onOpenDetail = openDetail,
                onOpenSort = { showSortSheet = true },
                onCreatePlaylist = { showCreatePlaylistDialog = true },
                onAddToPlaylist = { addToPlaylistTarget = it },
                onEditTags = { tagEditorTarget = it },
                onTrackActions = onTrackActions
            )
        )
    }

    if (showSortSheet) {
        LocalModeSortSheet(
            sort = sort,
            direction = state.interfaceSettings.librarySortDirection,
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

private class LocalModeHomeActions(
    val onSelectTab: (LocalModeHomeTab) -> Unit,
    val onSelectQuality: (LocalLibraryQualityFilter) -> Unit,
    val onOpenDetail: (LocalModeDetailTarget?) -> Unit,
    val onOpenSort: () -> Unit,
    val onCreatePlaylist: () -> Unit,
    val onAddToPlaylist: (Track) -> Unit,
    val onEditTags: (LocalMediaEntity) -> Unit,
    val onTrackActions: (Track) -> Unit
)

private fun buildLocalModeHomeProjection(
    library: LocalLibraryUiState,
    activeTab: LocalModeHomeTab,
    qualityFilter: LocalLibraryQualityFilter,
    playlists: List<Playlist>,
    downloadedTrackIds: Set<String>,
    sort: LibrarySort,
    nowMs: Long
): LocalModeHomeProjection {
    val catalog = library.catalog
    val availableFilters = localLibraryQualityFilters(catalog.mediaByUri.values, nowMs)
    val effectiveFilter = qualityFilter.takeIf { it in availableFilters } ?: LocalLibraryQualityFilter.All
    val localIds = catalog.songs.mapTo(HashSet()) { it.id }
    val folderTree = if (effectiveFilter == LocalLibraryQualityFilter.All) {
        catalog.folderTree
    } else {
        localFolderTree(catalog.folders.mapNotNull { it.filteredByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs) })
    }
    return LocalModeHomeProjection(
        songs = catalog.songs.filterByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs),
        albums = catalog.albums.mapNotNull { it.filteredByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs) },
        artists = catalog.artists.mapNotNull { it.filteredByLocalQuality(effectiveFilter, catalog.mediaByUri, nowMs) },
        folders = folderTree.roots(),
        folderTree = folderTree,
        playlists = filterLocalModePlaylists(
            playlists = playlists.filterNot { it.hidden },
            downloadedTrackIds = downloadedTrackIds,
            localTrackIds = localIds
        ),
        availableQualityFilters = availableFilters,
        effectiveQualityFilter = effectiveFilter,
        alphabetIndex = localModeHomeAlphabetIndex(library, activeTab, effectiveFilter, sort, nowMs)
    )
}

private fun localModeHomeAlphabetIndex(
    library: LocalLibraryUiState,
    activeTab: LocalModeHomeTab,
    qualityFilter: LocalLibraryQualityFilter,
    sort: LibrarySort,
    nowMs: Long
): LocalLibraryAlphabetIndex {
    val tab = when (activeTab) {
        LocalModeHomeTab.Songs -> LocalLibraryTab.Songs
        LocalModeHomeTab.Artists -> LocalLibraryTab.Artists
        else -> return LocalLibraryAlphabetIndex()
    }
    return localLibraryAlphabetIndex(
        library = library,
        tab = tab,
        qualityFilter = qualityFilter,
        query = "",
        nowMs = nowMs,
        songsAlphabetical = sort == LibrarySort.Title
    )
}

private fun localModeHomeSubtitle(
    library: LocalLibraryUiState,
    strings: LevyraStrings,
    copy: LocalModeCopy
): String = when {
    !library.permissionGranted -> strings.localPermissionRequired
    library.scanning -> strings.localScanning
    library.catalog.totalCount > 0 ->
        "${copy.formatTrackCount(library.catalog.totalCount)} · ${copy.formatAlbumCount(library.catalog.albums.size)}"
    library.message.isNotBlank() -> library.message
    else -> strings.localOnDeviceSubtitle
}

private fun localModeHomeShowsQuality(projection: LocalModeHomeProjection, activeTab: LocalModeHomeTab): Boolean =
    projection.availableQualityFilters.size > 1 && activeTab != LocalModeHomeTab.Playlists

private fun localModeHomeLeadingItems(
    library: LocalLibraryUiState,
    projection: LocalModeHomeProjection,
    activeTab: LocalModeHomeTab
): Int = when {
    !library.permissionGranted || library.catalog.totalCount == 0 -> 0
    localModeHomeShowsQuality(projection, activeTab) -> 4
    else -> 3
}

@Composable
private fun LocalModeHomeList(
    viewModel: LibraryViewModel,
    state: LevyraUiState,
    projection: LocalModeHomeProjection,
    activeTab: LocalModeHomeTab,
    listState: LazyListState,
    bottomPadding: Dp,
    actions: LocalModeHomeActions
) {
    val library = state.localLibrary
    val scope = rememberCoroutineScope()
    val gutter = localModeHorizontalGutter()
    val leadingItemCount = remember(
        library.permissionGranted,
        library.catalog.totalCount,
        projection.availableQualityFilters.size,
        activeTab
    ) {
        localModeHomeLeadingItems(library, projection, activeTab)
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
        val content = LocalModeHomeContent(
            viewModel = viewModel,
            state = state,
            projection = projection,
            activeTab = activeTab,
            gutter = gutter,
            albumColumns = albumColumns,
            albumRows = albumRows,
            actions = actions
        )
        val header = rememberLocalModeHomeHeader(viewModel, library, actions)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = gutter, end = rightInset, top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "local-home-header", contentType = "header") { header() }
            localModeHomeBody(content)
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

@Composable
private fun rememberLocalModeHomeHeader(
    viewModel: LibraryViewModel,
    library: LocalLibraryUiState,
    actions: LocalModeHomeActions
): @Composable () -> Unit {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val subtitle = localModeHomeSubtitle(library, strings, copy)
    val granted = library.permissionGranted
    val scan: (LocalScanMode) -> (() -> Unit)? = { mode ->
        if (granted) {
            { viewModel.requestLocalLibraryScan(mode) }
        } else {
            null
        }
    }
    return {
        LocalModeTopHeader(
            title = copy.homeTitle,
            subtitle = subtitle,
            scanning = library.scanning,
            onOpenSort = actions.onOpenSort.takeIf { granted && library.catalog.totalCount > 0 },
            onQuickScan = scan(LocalScanMode.Quick),
            onFullScan = scan(LocalScanMode.Full),
            onRebuildDownloads = scan(LocalScanMode.RebuildLevyra),
            onOpenSettings = viewModel::openSettings
        )
    }
}

private class LocalModeHomeContent(
    val viewModel: LibraryViewModel,
    val state: LevyraUiState,
    val projection: LocalModeHomeProjection,
    val activeTab: LocalModeHomeTab,
    val gutter: Dp,
    val albumColumns: Int,
    val albumRows: List<List<LocalAlbumGroup>>,
    val actions: LocalModeHomeActions
)

private fun LazyListScope.localModeHomeBody(content: LocalModeHomeContent) {
    val library = content.state.localLibrary
    when {
        !library.permissionGranted -> item(key = "local-home-permission", contentType = "permission") {
            LocalModeHomePermission(content.viewModel)
        }
        library.catalog.totalCount == 0 && content.projection.playlists.isEmpty() ->
            item(key = "local-home-empty", contentType = "empty") {
                LocalModeEmptyLibraryCard(
                    scanning = library.scanning,
                    onRescan = { content.viewModel.requestLocalLibraryScan(LocalScanMode.Full) },
                    onExitLocalMode = { content.viewModel.setLocalModeEnabled(false) }
                )
            }
        else -> localModeHomeLibrary(content)
    }
}

@Composable
private fun LocalModeHomePermission(viewModel: LibraryViewModel) {
    val context = LocalContext.current
    val activity = context as? Activity
    val state by viewModel.state.collectAsStateWithLifecycle()
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    val permission = remember { LocalMediaStoreScanner.requiredPermission() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionRequestedOnce = true
        viewModel.refreshLocalLibraryAccess()
    }
    val showSettingsFallback = permissionRequestedOnce &&
        !state.localLibrary.permissionGranted &&
        activity != null &&
        !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    LocalModePermissionPrompt(
        showSettingsFallback = showSettingsFallback,
        onRequestPermission = { permissionLauncher.launch(permission) },
        onOpenAppSettings = { openAppStorageSettings(context) },
        onExitLocalMode = { viewModel.setLocalModeEnabled(false) }
    )
}

private fun LazyListScope.localModeHomeLibrary(content: LocalModeHomeContent) {
    val projection = content.projection
    val activeTab = content.activeTab
    item(key = "local-home-cta", contentType = "cta") {
        val actionTracks = if (activeTab == LocalModeHomeTab.Playlists) {
            projection.playlists.flatMap { it.tracks }.distinctBy { it.streamUrl }
        } else {
            projection.songs
        }
        LocalModePlayShuffleBar(
            enabled = actionTracks.isNotEmpty(),
            onPlayAll = { actionTracks.firstOrNull()?.let { content.viewModel.playLocalTracks(actionTracks, it) } },
            onShuffle = { content.viewModel.playLocalTracksShuffled(actionTracks) }
        )
    }
    item(key = "local-home-tabs", contentType = "tabs") {
        LocalModeHomeTabStrip(activeTab, content.gutter, content.actions.onSelectTab)
    }
    if (localModeHomeShowsQuality(projection, activeTab)) {
        item(key = "local-home-quality", contentType = "quality-filters") {
            LocalModeQualityChipRow(
                filters = projection.availableQualityFilters,
                selected = projection.effectiveQualityFilter,
                gutter = content.gutter,
                onSelect = content.actions.onSelectQuality
            )
        }
    }
    when (activeTab) {
        LocalModeHomeTab.Songs -> localModeHomeSongs(content)
        LocalModeHomeTab.Albums -> localModeHomeAlbums(content)
        LocalModeHomeTab.Artists -> localModeHomeArtists(content)
        LocalModeHomeTab.Playlists -> localModeHomePlaylists(content)
        LocalModeHomeTab.Folders -> localModeHomeFolders(content)
    }
    val hiddenDuplicates = content.state.localLibrary.catalog.hiddenDuplicateCount
    if (hiddenDuplicates > 0 && activeTab == LocalModeHomeTab.Songs) {
        item(key = "local-home-duplicates", contentType = "note") {
            Text(
                text = "${LocalLevyraStrings.current.localDuplicatesHidden} · $hiddenDuplicates",
                color = LevyraMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun LocalModeHomeTabStrip(
    activeTab: LocalModeHomeTab,
    gutter: Dp,
    onSelect: (LocalModeHomeTab) -> Unit
) {
    val strings = LocalLevyraStrings.current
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
        onSelect = onSelect
    )
}

private fun LazyListScope.localModeHomeEmpty(key: String) {
    item(key = key, contentType = "empty") {
        LibraryEmpty(Icons.Rounded.LibraryMusic, LocalLevyraStrings.current.localEmpty)
    }
}

private fun LazyListScope.localModeHomeSongs(content: LocalModeHomeContent) {
    val songs = content.projection.songs
    if (songs.isEmpty()) return localModeHomeEmpty("local-songs-empty")
    items(
        items = songs,
        key = { "lm-song-${it.streamUrl}" },
        contentType = { "local-track" }
    ) { track ->
        LocalModeHomeSongRow(track, content)
    }
}

@Composable
private fun LocalModeHomeSongRow(track: Track, content: LocalModeHomeContent) {
    val state = content.state
    val media = state.localLibrary.catalog.mediaByUri[track.streamUrl]
    val isCurrent = state.currentTrack?.streamUrl == track.streamUrl
    val metadata = if (track.streamUrl in state.queueUnavailableUris) {
        LocalLevyraStrings.current.localFileUnavailable
    } else {
        media?.localAudioSummary()
    }
    val editable = media?.takeIf { it.isSafeTagEditorFormat() }
    LibraryTrackRow(
        track = track,
        selected = false,
        selectionActive = false,
        isCurrent = isCurrent,
        isPlaying = state.isPlaying && isCurrent,
        isFavorite = track.id in state.favoriteIds,
        isDownloaded = true,
        downloadProgress = null,
        metadata = metadata,
        onClick = { content.viewModel.playLocalTracks(content.projection.songs, track) },
        onLongClick = { content.actions.onTrackActions(track) },
        onFavorite = { content.viewModel.toggleFavorite(track) },
        onDownload = {},
        onQueue = { content.viewModel.addToQueue(track) },
        onAddToPlaylist = { content.actions.onAddToPlaylist(track) },
        onEditTags = editable?.let { { content.actions.onEditTags(it) } }
    )
}

private fun LazyListScope.localModeHomeAlbums(content: LocalModeHomeContent) {
    if (content.albumRows.isEmpty()) return localModeHomeEmpty("local-albums-empty")
    items(
        items = content.albumRows,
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
                    onClick = { content.actions.onOpenDetail(LocalModeDetailTarget.Album(album.key)) },
                    onPlay = { content.viewModel.playLocalGroup(album.tracks) },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(content.albumColumns - rowAlbums.size) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun LazyListScope.localModeHomeArtists(content: LocalModeHomeContent) {
    val artists = content.projection.artists
    if (artists.isEmpty()) return localModeHomeEmpty("local-artists-empty")
    items(
        items = artists,
        key = { "lm-artist-${it.key}" },
        contentType = { "local-artist" }
    ) { artist ->
        LocalModeArtistItemRow(
            artist = artist,
            onClick = { content.actions.onOpenDetail(LocalModeDetailTarget.Artist(artist.key)) },
            onPlay = { content.viewModel.playLocalGroup(artist.tracks) }
        )
    }
}

private fun LazyListScope.localModeHomePlaylists(content: LocalModeHomeContent) {
    item(key = "local-playlist-create", contentType = "create-playlist") {
        FilledTonalButton(
            onClick = content.actions.onCreatePlaylist,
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
    val playlists = content.projection.playlists
    if (playlists.isEmpty()) {
        item(key = "local-playlists-empty", contentType = "empty") {
            val strings = LocalLevyraStrings.current
            LibraryEmpty(Icons.Rounded.LibraryMusic, remember(strings.code) { localModeCopy(strings.code) }.noPlaylists)
        }
        return
    }
    items(
        items = playlists,
        key = { "lm-playlist-${it.id}" },
        contentType = { "local-playlist" }
    ) { playlist ->
        LibraryPlaylistRow(
            playlist = playlist,
            selected = false,
            selectionActive = false,
            onClick = { content.viewModel.openPlaylist(playlist.id) },
            onLongClick = { content.viewModel.openPlaylist(playlist.id) },
            onPlay = { content.viewModel.playPlaylist(playlist.id) }
        )
    }
}

private fun LazyListScope.localModeHomeFolders(content: LocalModeHomeContent) {
    val folders = content.projection.folders
    if (folders.isEmpty()) return localModeHomeEmpty("local-folders-empty")
    items(
        items = folders,
        key = { "lm-folder-${it.key}" },
        contentType = { "local-folder" }
    ) { folder ->
        LocalModeFolderItemRow(
            folder = folder,
            onClick = { content.actions.onOpenDetail(LocalModeDetailTarget.Folder(folder.key)) },
            onPlay = { content.viewModel.playLocalGroup(folder.tracks) },
            onHide = { content.viewModel.setLocalFolderHidden(folder.key, true) }
        )
    }
}

private fun LibraryViewModel.playLocalGroup(tracks: List<Track>) {
    tracks.firstOrNull()?.let { playLocalTracks(tracks, it) }
}
