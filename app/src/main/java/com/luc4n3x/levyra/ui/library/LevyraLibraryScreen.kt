package com.luc4n3x.levyra.ui.library

import com.luc4n3x.levyra.ui.components.seekbarProgressFraction
import com.luc4n3x.levyra.ui.components.rememberLastNonNull
import com.luc4n3x.levyra.ui.theme.LevyraMotion
import androidx.compose.material.icons.rounded.LibraryMusic
import com.luc4n3x.levyra.ui.levyraTabContentBottomPadding
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import com.luc4n3x.levyra.ui.theme.LevyraIsPureBlack
import com.luc4n3x.levyra.ui.theme.Nocturne78Design

import androidx.compose.foundation.shape.CircleShape
import android.Manifest
import android.app.Activity
import android.os.Build
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalScanMode
import com.luc4n3x.levyra.data.locallibrary.LocalTagEdits
import com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult
import com.luc4n3x.levyra.data.locallibrary.toLocalTrack
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.domain.playableTrackCount
import com.luc4n3x.levyra.domain.SpeedDial
import com.luc4n3x.levyra.domain.offlineDownloadStageOf
import com.luc4n3x.levyra.ui.LevyraHorizontalSafeInsets
import com.luc4n3x.levyra.ui.components.LevyraConnectedPosition
import com.luc4n3x.levyra.ui.components.LevyraExpressiveScrollbar
import com.luc4n3x.levyra.ui.components.LevyraLoadingIndicator
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.DownloadOwnership
import com.luc4n3x.levyra.ui.components.levyraGroupedListShape
import com.luc4n3x.levyra.domain.LibrarySort
import com.luc4n3x.levyra.domain.LibrarySortDirection
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.filterByTagIds
import com.luc4n3x.levyra.domain.hiddenInLibrary
import com.luc4n3x.levyra.domain.visibleInLibrary
import com.luc4n3x.levyra.domain.PlaylistItem
import com.luc4n3x.levyra.domain.PlaylistTrackSort
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.albumCount
import com.luc4n3x.levyra.domain.items
import com.luc4n3x.levyra.domain.playableTracks
import com.luc4n3x.levyra.ui.i18n.playlistImportCopy
import com.luc4n3x.levyra.ui.i18n.playlistAlbumCopy
import com.luc4n3x.levyra.domain.visibleDownloadBatches
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.formatLibraryBytes
import com.luc4n3x.levyra.ui.i18n.playlistProCopy
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraGlass
import com.luc4n3x.levyra.ui.theme.LevyraInk
import com.luc4n3x.levyra.ui.theme.LevyraHapticAction
import com.luc4n3x.levyra.ui.theme.LocalLevyraHaptics
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.ui.i18n.LevyraStoryPostCatalog
import com.luc4n3x.levyra.viewmodel.StoryPostImportState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.luc4n3x.levyra.viewmodel.PersonalCollectionEvent
import com.luc4n3x.levyra.ui.i18n.LevyraPersonalCollectionCatalog
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.luc4n3x.levyra.ui.glassBackdropSource
import com.luc4n3x.levyra.ui.listEntrance
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.luc4n3x.levyra.data.ArtworkPalette
import com.luc4n3x.levyra.data.ArtworkPaletteCache
import com.luc4n3x.levyra.ui.LevyraPlayerPane
import com.luc4n3x.levyra.ui.resolvePlayerPane
import com.luc4n3x.levyra.ui.album.AlbumNeutralPaletteEnd
import com.luc4n3x.levyra.ui.album.AlbumNeutralPaletteStart
import com.luc4n3x.levyra.ui.artwork.ArtworkBackdropWash
import com.luc4n3x.levyra.ui.artwork.rememberArtworkPalette
import com.luc4n3x.levyra.ui.i18n.formatLibraryDuration
import com.luc4n3x.levyra.ui.i18n.speedDialCopy
import com.luc4n3x.levyra.ui.i18n.smartOfflineCopy
import com.luc4n3x.levyra.ui.i18n.offlineQueueCopy
import com.luc4n3x.levyra.player.offline.work.OfflineTransferLane
import com.luc4n3x.levyra.ui.media.ImmersiveMediaActionRow
import com.luc4n3x.levyra.ui.media.ImmersiveMediaHero
import com.luc4n3x.levyra.ui.media.ImmersiveMediaPrimaryAction
import com.luc4n3x.levyra.ui.media.ImmersiveMediaTopBar
import com.luc4n3x.levyra.ui.media.animatedImmersiveMediaColors
import com.luc4n3x.levyra.ui.media.immersiveHeroHeight
import com.luc4n3x.levyra.ui.media.immersiveMediaColors
import com.luc4n3x.levyra.ui.media.immersiveMediaGutter
import com.luc4n3x.levyra.ui.media.rememberImmersiveHeroScroll
import com.luc4n3x.levyra.ui.theme.LevyraActivePalette
import java.util.Locale

private val playlistSelectionSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toSet() }
)

private const val PLAYLIST_DRAG_EDGE_FACTOR = 1.35f
private const val PLAYLIST_DRAG_SCROLL_FACTOR = 0.38f
private const val DEVICE_LIBRARY_PARENT_LEADING_ITEMS = 4
internal val LibraryCategoriesGutter = 16.dp
private val SpotifyLibraryMoreCategories = setOf(LibraryCategory.Songs, LibraryCategory.Collections)
private val LibraryScrollbarTopInset = 72.dp
private val LibraryBrowseCategories = LibraryCategory.entries.filter { it != LibraryCategory.Overview }

internal fun Modifier.libraryCategoriesBleed(gutter: Dp): Modifier = layout { measurable, constraints ->
    val gutterPx = gutter.roundToPx()
    val width = constraints.maxWidth + gutterPx * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-gutterPx, 0)
    }
}

private data class PlaylistDragUpdate(
    val targetIndex: Int = -1,
    val offsetAdjustment: Float = 0f,
    val scrollDelta: Float = 0f
)

private fun playlistDragUpdate(
    layoutInfo: LazyListLayoutInfo,
    draggedEntryKey: String,
    orderedKeys: List<String>,
    dragOffsetY: Float
): PlaylistDragUpdate {
    val draggedLayout = layoutInfo.visibleItemsInfo.firstOrNull {
        it.key == "reorder-$draggedEntryKey"
    } ?: return PlaylistDragUpdate()

    val draggedCenter = draggedLayout.offset + draggedLayout.size / 2f + dragOffsetY
    val targetLayout = layoutInfo.visibleItemsInfo
        .asSequence()
        .filter { (it.key as? String)?.startsWith("reorder-") == true }
        .minByOrNull { item ->
            kotlin.math.abs(item.offset + item.size / 2f - draggedCenter)
        }

    val targetKey = (targetLayout?.key as? String)
        ?.takeIf { it != draggedLayout.key }
        ?.removePrefix("reorder-")
    val targetIndex = targetKey?.let(orderedKeys::indexOf) ?: -1
    val offsetAdjustment = if (targetIndex >= 0 && targetLayout != null) {
        (draggedLayout.offset - targetLayout.offset).toFloat()
    } else {
        0f
    }

    val edge = draggedLayout.size.coerceAtLeast(1) * PLAYLIST_DRAG_EDGE_FACTOR
    val viewportStart = layoutInfo.viewportStartOffset.toFloat()
    val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
    val scrollDelta = when {
        draggedCenter < viewportStart + edge ->
            -((viewportStart + edge - draggedCenter) / edge)
                .coerceIn(0f, 1f) * draggedLayout.size * PLAYLIST_DRAG_SCROLL_FACTOR
        draggedCenter > viewportEnd - edge ->
            ((draggedCenter - (viewportEnd - edge)) / edge)
                .coerceIn(0f, 1f) * draggedLayout.size * PLAYLIST_DRAG_SCROLL_FACTOR
        else -> 0f
    }

    return PlaylistDragUpdate(
        targetIndex = targetIndex,
        offsetAdjustment = offsetAdjustment,
        scrollDelta = scrollDelta
    )
}

internal data class PlaylistDragSnapshot(
    val entryKey: String,
    val orderedKeys: List<String>,
    val dragOffsetY: Float
)

internal data class PlaylistDragFrameActions(
    val onMove: (fromIndex: Int, toIndex: Int, offsetAdjustment: Float) -> Unit,
    val onScrollConsumed: (Float) -> Unit
)

@Composable
internal fun PlaylistDragFrameLoop(
    activeEntryKey: String?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    snapshotProvider: () -> PlaylistDragSnapshot?,
    actions: PlaylistDragFrameActions
) {
    val currentSnapshotProvider by rememberUpdatedState(snapshotProvider)
    val currentActions by rememberUpdatedState(actions)

    LaunchedEffect(activeEntryKey, listState) {
        if (activeEntryKey == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val snapshot = currentSnapshotProvider() ?: break
            val update = playlistDragUpdate(
                layoutInfo = listState.layoutInfo,
                draggedEntryKey = snapshot.entryKey,
                orderedKeys = snapshot.orderedKeys,
                dragOffsetY = snapshot.dragOffsetY
            )
            val currentIndex = snapshot.orderedKeys.indexOf(snapshot.entryKey)
            if (currentIndex >= 0 && update.targetIndex >= 0 && currentIndex != update.targetIndex) {
                currentActions.onMove(currentIndex, update.targetIndex, update.offsetAdjustment)
            }
            if (update.scrollDelta != 0f) {
                val consumed = listState.scrollBy(update.scrollDelta)
                if (consumed != 0f) currentActions.onScrollConsumed(consumed)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LevyraLibraryScreen(
    viewModel: LibraryViewModel,
    state: LevyraUiState,
    onOpenDownloads: () -> Unit,
    youtubeMusicAccount: com.luc4n3x.levyra.data.youtubemusic.YoutubeMusicAccount? = null,
    onOpenYoutubeMusic: () -> Unit = {},
    backEnabled: Boolean = true,
    atelierShelf: @Composable (onOpenCollection: () -> Unit) -> Unit = {}
) {
    val browse = viewModel.browse.collectAsStateWithLifecycle().value

    var qobuzTools by rememberSaveable { mutableStateOf(false) }
    var atelierOnShelf by rememberSaveable { mutableStateOf(true) }
    val categoryNameState = rememberSaveable { mutableStateOf(LibraryCategory.Overview.name) }
    var categoryName by categoryNameState
    if (com.luc4n3x.levyra.ui.theme.LevyraIsAtelier && !qobuzTools) {
        BackHandler(enabled = backEnabled && !atelierOnShelf) { atelierOnShelf = true }
        when {
            atelierOnShelf -> atelierShelf { atelierOnShelf = false }
            browse == null -> LibraryCatalogLoading()
            else -> AtelierLibraryScreen(viewModel, state, browse.catalog, onOpenDownloads, { qobuzTools = true }, { atelierOnShelf = true }, backEnabled)
        }
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsQobuz && !qobuzTools) {
        if (browse == null) {
            LibraryCatalogLoading()
        } else {
            QobuzLibraryScreen(
                viewModel = viewModel,
                state = state,
                catalog = browse.catalog,
                onOpenDownloads = onOpenDownloads,
                onOpenDevice = {
                    categoryName = LibraryCategory.Device.name
                    qobuzTools = true
                },
                onOpenTools = {
                    categoryName = LibraryCategory.Overview.name
                    qobuzTools = true
                }
            )
        }
        return
    }
    BackHandler(enabled = backEnabled && (com.luc4n3x.levyra.ui.theme.LevyraIsQobuz || com.luc4n3x.levyra.ui.theme.LevyraIsAtelier) && qobuzTools) { qobuzTools = false }
    if (browse == null) {
        LibraryCatalogLoading()
        return
    }
    LevyraLibraryBrowseScreen(
        viewModel = viewModel,
        state = state,
        browse = browse,
        categoryNameState = categoryNameState,
        youtubeMusicAccount = youtubeMusicAccount,
        onOpenYoutubeMusic = onOpenYoutubeMusic,
        backEnabled = backEnabled
    )
}

@Composable
private fun LibraryCatalogLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LevyraLoadingIndicator(modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun LevyraLibraryBrowseScreen(
    viewModel: LibraryViewModel,
    state: LevyraUiState,
    browse: LibraryBrowseSnapshot,
    categoryNameState: MutableState<String>,
    youtubeMusicAccount: com.luc4n3x.levyra.data.youtubemusic.YoutubeMusicAccount?,
    onOpenYoutubeMusic: () -> Unit,
    backEnabled: Boolean
) {
    val strings = LocalLevyraStrings.current
    val colors = MaterialTheme.colorScheme
    val deleteOfflineDownloads = rememberOfflineDeleteHandler(viewModel)
    val libraryRadioSkin = com.luc4n3x.levyra.ui.levyraSearchOwnsBrowse(
        com.luc4n3x.levyra.ui.theme.LevyraIsSpotify,
        com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic,
        com.luc4n3x.levyra.ui.theme.LevyraIsAtelier || com.luc4n3x.levyra.ui.theme.LevyraIsQobuz || com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic
    )
    val catalog = browse.catalog
    var categoryName by categoryNameState
    val category = LibraryCategory.entries.firstOrNull { it.name == categoryName } ?: LibraryCategory.Overview
    var layoutName by rememberSaveable { mutableStateOf(LibraryLayout.List.name) }
    val layout = LibraryLayout.entries.firstOrNull { it.name == layoutName } ?: LibraryLayout.List
    val sort = state.interfaceSettings.librarySort
    val direction = state.interfaceSettings.librarySortDirection
    var query by rememberSaveable { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf(emptySet<String>()) }
    var sortExpanded by remember { mutableStateOf(false) }
    var addToPlaylistTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingDownloadDelete by remember { mutableStateOf<DownloadedTrack?>(null) }
    var showImportPlaylistCard by rememberSaveable { mutableStateOf(true) }
    var openSmartCollectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var spotifyFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var spotifySortName by rememberSaveable { mutableStateOf(SpotifyLibrarySort.Recents.name) }
    var spotifyGrid by rememberSaveable { mutableStateOf(false) }
    var spotifySortOpen by remember { mutableStateOf(false) }
    var spotifyCreateOpen by remember { mutableStateOf(false) }
    var spotifySearchOpen by rememberSaveable { mutableStateOf(false) }
    val collectionStrings = remember(strings.code) { LevyraPersonalCollectionCatalog.forCode(strings.code) }
    val personalCollections by viewModel.personalCollections.summaries.collectAsStateWithLifecycle()
    val personalCollectionSyncing by viewModel.personalCollections.syncingIds.collectAsStateWithLifecycle()
    val collectionImportState by viewModel.personalCollections.importState.collectAsStateWithLifecycle()
    val storyPostList by viewModel.storyPosts.posts.collectAsStateWithLifecycle()
    val storyPostImportState by viewModel.storyPosts.importState.collectAsStateWithLifecycle()
    val storyPostStrings = remember(strings.code) { LevyraStoryPostCatalog.forCode(strings.code) }
    val storyPostFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.storyPosts.importFolder(uri)
    }
    val storyPostZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.storyPosts.importZip(uri)
    }
    val storyPostCallbacks = remember(viewModel) {
        StoryPostLibraryCallbacks(
            onImportFolder = { storyPostFolderLauncher.launch(null) },
            onImportZip = { storyPostZipLauncher.launch(STORY_POST_ZIP_TYPES) },
            onPlay = viewModel::playStoryPost,
            onDelete = { post -> viewModel.storyPosts.delete(post.id) }
        )
    }
    var openCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCollectionImport by rememberSaveable { mutableStateOf(false) }
    val openCollection = openCollectionId?.let { id -> personalCollections.firstOrNull { it.id == id } }
    val collectionScope = rememberCoroutineScope()
    fun playPersonalCollection(collectionId: String) {
        collectionScope.launch {
            val tracks = viewModel.personalCollections.tracks(collectionId).first()
            tracks.firstOrNull()?.let { viewModel.playLocalTracks(tracks, it) }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.personalCollections.events.collect { event ->
            if (event is PersonalCollectionEvent.Imported) {
                showCollectionImport = false
                categoryName = LibraryCategory.Collections.name
                openCollectionId = event.collectionId
            }
        }
    }
    var selectedTagIds by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var showHiddenPlaylists by rememberSaveable { mutableStateOf(false) }
    val scrollPositions = rememberSaveable(
        saver = listSaver<SnapshotStateMap<String, Pair<Int, Int>>, Any>(
            save = { positions -> positions.flatMap { (name, position) -> listOf(name, position.first, position.second) } },
            restore = { saved ->
                mutableStateMapOf<String, Pair<Int, Int>>().apply {
                    saved.chunked(3).forEach { (name, index, offset) -> put(name as String, index as Int to offset as Int) }
                }
            }
        )
    ) { mutableStateMapOf() }
    val listState = rememberSaveable(categoryName, saver = LazyListState.Saver) {
        val position = scrollPositions[categoryName] ?: (0 to 0)
        LazyListState(position.first, position.second)
    }

    fun switchCategory(next: LibraryCategory) {
        if (next == category) return
        scrollPositions[category.name] = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        categoryName = next.name
        selectedKeys = emptySet()
        if (next != LibraryCategory.Playlists) {
            selectedTagIds = emptySet()
            showHiddenPlaylists = false
        }
    }

    val hiddenPlaylistCount = remember(state.playlists) { state.playlists.count { it.hidden } }
    val knownTagIds = remember(state.playlistTags) { state.playlistTags.mapTo(hashSetOf()) { it.id } }
    LaunchedEffect(knownTagIds) {
        val pruned = selectedTagIds.filterTo(hashSetOf()) { it in knownTagIds }
        if (pruned.size != selectedTagIds.size) selectedTagIds = pruned
    }
    LaunchedEffect(hiddenPlaylistCount) {
        if (hiddenPlaylistCount == 0 && showHiddenPlaylists) showHiddenPlaylists = false
    }
    val scopedPlaylists = remember(state.playlists, showHiddenPlaylists, selectedTagIds) {
        val scoped = if (showHiddenPlaylists) state.playlists.hiddenInLibrary() else state.playlists.visibleInLibrary()
        scoped.filterByTagIds(selectedTagIds)
    }
    val visiblePlaylists = remember(scopedPlaylists, query, sort, direction) {
        filterLibraryPlaylists(scopedPlaylists, query, sort, direction)
    }
    val savedPlaylists by viewModel.savedPlaylists.collectAsStateWithLifecycle()
    val visibleSavedPlaylists = remember(savedPlaylists, query, showHiddenPlaylists, selectedTagIds, sort, direction) {
        if (showHiddenPlaylists || selectedTagIds.isNotEmpty()) emptyList() else filterSavedPlaylists(savedPlaylists, query, sort, direction)
    }
    val savedPlaylistCopy = remember(strings.code) { com.luc4n3x.levyra.ui.i18n.savedPlaylistCopy(strings.code) }
    val presorted = browse.presortedFor(query, sort, direction)
    val emptyCopy = remember(strings.code) { com.luc4n3x.levyra.ui.i18n.libraryEmptyCopy(strings.code) }
    val visibleAlbums = remember(browse, query, sort, direction) {
        if (presorted) browse.albums else filterLibraryAlbums(catalog.albums, query, sort, direction)
    }
    val visibleArtists = remember(browse, query, sort, direction) {
        if (presorted) browse.artists else filterLibraryArtists(catalog.artists, query, sort, direction)
    }
    val visibleTracks = remember(browse, query, sort, direction) {
        if (presorted) {
            browse.tracks
        } else {
            filterLibraryTracks(
                tracks = catalog.tracks,
                query = query,
                sort = sort,
                direction = direction,
                recencyProvider = catalog::recencyOf
            )
        }
    }
    var localTabName by rememberSaveable { mutableStateOf(LocalLibraryTab.Songs.name) }
    val localTab = LocalLibraryTab.entries.firstOrNull { it.name == localTabName } ?: LocalLibraryTab.Songs
    var localQualityFilterName by rememberSaveable { mutableStateOf(LocalLibraryQualityFilter.All.name) }
    val localQualityFilter = LocalLibraryQualityFilter.entries
        .firstOrNull { it.name == localQualityFilterName }
        ?: LocalLibraryQualityFilter.All
    val localFilterNowMs = remember(state.localLibrary.catalog.mediaByUri) { System.currentTimeMillis() }
    val localAlphabetIndex = remember(
        state.localLibrary,
        localTab,
        localQualityFilter,
        query,
        localFilterNowMs,
        sort,
        direction
    ) {
        localLibraryAlphabetIndex(
            library = state.localLibrary,
            tab = localTab,
            qualityFilter = localQualityFilter,
            query = query,
            nowMs = localFilterNowMs,
            songsAlphabetical = sort == LibrarySort.Title &&
                direction == LibrarySortDirection.Ascending
        )
    }
    val localFolderTree = remember(state.localLibrary.catalog, localTab, localQualityFilter, localFilterNowMs) {
        if (localTab == LocalLibraryTab.Folders) {
            state.localLibrary.catalog.folderTreeFor(localQualityFilter, localFilterNowMs)
        } else {
            state.localLibrary.catalog.folderTree
        }
    }
    val localContentStartIndex = remember(state.localLibrary, localFilterNowMs) {
        DEVICE_LIBRARY_PARENT_LEADING_ITEMS +
            localLibraryLeadingItemCount(state.localLibrary, localFilterNowMs)
    }
    val localActiveAlphabetLetter by remember(localAlphabetIndex, localContentStartIndex) {
        derivedStateOf {
            localAlphabetIndex.targets
                .lastOrNull { target ->
                    localContentStartIndex + target.contentIndex <= listState.firstVisibleItemIndex
                }
                ?.letter
                ?: localAlphabetIndex.targets.firstOrNull()?.letter
        }
    }
    var expandedLocalGroupKey by rememberSaveable { mutableStateOf<String?>(null) }
    var localTagEditorTarget by remember { mutableStateOf<LocalMediaEntity?>(null) }
    var localTagEditorSaving by remember { mutableStateOf(false) }
    var localTagEditorError by remember { mutableStateOf<String?>(null) }
    var localTagEditorLyrics by remember { mutableStateOf<String?>(null) }
    var pendingLocalTagWrite by remember { mutableStateOf<Pair<LocalMediaEntity, LocalTagEdits>?>(null) }

    fun handleTagWriteResult(
        target: LocalMediaEntity,
        edits: LocalTagEdits,
        result: LocalTagWriteResult,
        allowPermissionRequest: Boolean,
        permissionLauncher: ((android.content.IntentSender) -> Unit)?
    ) {
        when (result) {
            is LocalTagWriteResult.Success -> {
                localTagEditorSaving = false
                localTagEditorError = null
                localTagEditorTarget = null
                pendingLocalTagWrite = null
            }
            is LocalTagWriteResult.PermissionRequired -> {
                localTagEditorSaving = false
                if (allowPermissionRequest && permissionLauncher != null) {
                    pendingLocalTagWrite = target to edits
                    permissionLauncher(result.intentSender)
                } else {
                    localTagEditorError = strings.localTagPermissionDenied
                }
            }
            LocalTagWriteResult.UnsupportedFormat -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagUnsupported
            }
            LocalTagWriteResult.FileTooLarge -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagTooLarge
            }
            LocalTagWriteResult.FileUnavailable -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagFileMissing
            }
            LocalTagWriteResult.WriteDenied -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagPermissionDenied
            }
            LocalTagWriteResult.InsufficientSpace -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagNoSpace
            }
            LocalTagWriteResult.InvalidArtwork -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagArtworkInvalid
            }
            LocalTagWriteResult.Failed -> {
                localTagEditorSaving = false
                localTagEditorError = strings.localTagWriteFailed
            }
        }
    }

    val localMediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val localPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshLocalLibraryAccess() }
    val localTagWritePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val pending = pendingLocalTagWrite
        pendingLocalTagWrite = null
        if (activityResult.resultCode == Activity.RESULT_OK && pending != null) {
            val (target, edits) = pending
            localTagEditorSaving = true
            localTagEditorError = null
            viewModel.saveLocalAudioTags(target.identityKey, edits) { retry ->
                handleTagWriteResult(
                    target = target,
                    edits = edits,
                    result = retry,
                    allowPermissionRequest = false,
                    permissionLauncher = null
                )
            }
        } else if (pending != null) {
            localTagEditorSaving = false
            localTagEditorError = strings.localTagPermissionDenied
        }
    }
    val localLibraryCallbacks = remember(viewModel, state.localLibrary.catalog.mediaByUri) {
        LocalLibraryCallbacks(
            onPlay = viewModel::playLocalTracks,
            onAddToQueue = viewModel::addTracksToQueue,
            onToggleFavorite = viewModel::toggleFavorite,
            onQuickScan = { viewModel.requestLocalLibraryScan(LocalScanMode.Quick) },
            onFullScan = { viewModel.requestLocalLibraryScan(LocalScanMode.Full) },
            onRebuildLevyra = { viewModel.requestLocalLibraryScan(LocalScanMode.RebuildLevyra) },
            onGrantPermission = { localPermissionLauncher.launch(localMediaPermission) },
            onToggleFolderHidden = viewModel::setLocalFolderHidden,
            onEditTags = { track ->
                state.localLibrary.catalog.mediaByUri[track.streamUrl]?.let { media ->
                    localTagEditorTarget = media
                    localTagEditorError = null
                    localTagEditorLyrics = null
                    viewModel.loadLocalEmbeddedLyrics(media.identityKey) { lyrics ->
                        if (localTagEditorTarget?.identityKey == media.identityKey) localTagEditorLyrics = lyrics
                    }
                }
            }
        )
    }
    LaunchedEffect(category) {
        if (category == LibraryCategory.Device) {
            viewModel.refreshLocalLibraryAccess()
        }
    }

    var offlineFilterKey by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedOfflineLanes by remember { mutableStateOf(emptySet<OfflineTransferLane>()) }
    val offlineQueueStrings = offlineQueueCopy(strings.code)
    val offlineFilter = remember(browse.offlineCollections, offlineFilterKey) { browse.offlineCollections.find(offlineFilterKey) }
    val offlineFilterTitle = offlineFilter?.let { filter -> filter.mix?.let { offlineMixTitle(it, strings, offlineQueueStrings) } ?: filter.title }
    val visibleOffline = remember(browse, query, sort, direction, offlineFilter) {
        val sorted = if (presorted) browse.offlineItems else filterLibraryOfflineItems(catalog.offlineItems, query, sort, direction)
        offlineFilter?.itemKeys?.toHashSet()?.let { keys -> sorted.filter { it.key in keys } } ?: sorted
    }

    val selectedTracks = remember(category, selectedKeys, catalog, state.playlists) {
        when (category) {
            LibraryCategory.Playlists -> state.playlists
                .filter { "playlist:${it.id}" in selectedKeys }
                .flatMap { it.tracks }
            LibraryCategory.Albums -> catalog.albums
                .filter { "album:${it.key}" in selectedKeys }
                .flatMap { it.tracks }
            LibraryCategory.Artists -> catalog.artists
                .filter { "artist:${it.key}" in selectedKeys }
                .flatMap { it.tracks }
            LibraryCategory.Offline -> catalog.offlineItems
                .filter { it.key in selectedKeys }
                .map { it.track }
            LibraryCategory.Device, LibraryCategory.Collections -> emptyList()
            LibraryCategory.Overview, LibraryCategory.Songs -> catalog.tracks.filter { libraryTrackKey(it) in selectedKeys }
        }.distinctBy(::libraryTrackKey)
    }
    val selectedPlaylists = remember(selectedKeys, state.playlists) {
        state.playlists.filter { "playlist:${it.id}" in selectedKeys }
    }
    val smartOfflineSummary = remember(state.downloads) {
        val smart = state.downloads.filter { it.ownership == DownloadOwnership.SMART_OFFLINE }
        smart.size to smart.sumOf(DownloadedTrack::sizeBytes)
    }
    val selectedDownloads = remember(category, selectedKeys, selectedTracks, state.downloads, catalog.offlineItems) {
        if (category == LibraryCategory.Offline) {
            catalog.offlineItems.filter { it.key in selectedKeys }.map { it.download }
        } else {
            selectedTracks.mapNotNull { libraryDownloadForTrack(it, state.downloads) }.distinctBy { it.id }
        }
    }
    val selectionActive = selectedKeys.isNotEmpty()
    fun categorySummary(target: LibraryCategory): String = when (target) {
        LibraryCategory.Overview -> ""
        LibraryCategory.Songs -> strings.formatTrackCount(catalog.tracks.size)
        LibraryCategory.Playlists -> "${state.playlists.visibleInLibrary().size} ${strings.playlistsPlain}"
        LibraryCategory.Albums -> "${catalog.albums.size} ${strings.albumsPlain}"
        LibraryCategory.Artists -> "${catalog.artists.size} ${strings.artists}"
        LibraryCategory.Offline -> strings.formatDownloadedTrackCount(state.downloads.size)
        LibraryCategory.Device -> strings.formatTrackCount(state.localLibrary.catalog.totalCount)
        LibraryCategory.Collections -> collectionStrings.title
    }
    val librarySections = remember(
        strings,
        catalog,
        state.playlists,
        state.downloads.size,
        state.localLibrary.catalog.totalCount,
        collectionStrings
    ) {
        LibraryBrowseCategories.map { LibrarySectionEntry(it, categorySummary(it)) }
    }
    val overviewSearchActions = LibraryOverviewSearchActions(
        onShowAll = { switchCategory(it) },
        onOpenPlaylist = { viewModel.openPlaylist(it.id) },
        onPlayPlaylist = { viewModel.playPlaylist(it.id) },
        onOpenAlbum = { viewModel.openAlbum(it.toAlbumHit()) },
        onPlayAlbum = { album -> album.tracks.firstOrNull()?.let { viewModel.playFrom(album.tracks, it) } },
        onOpenArtist = { viewModel.openArtistReference(it.name, it.browseId, it.artworkUrl) },
        onPlayArtist = { artist -> artist.tracks.firstOrNull()?.let { viewModel.playFrom(artist.tracks, it) } },
        trackRow = { track, rowModifier ->
            LibraryTrackRow(
                track = track,
                selected = false,
                selectionActive = false,
                isCurrent = track.id == state.currentTrack?.id,
                isPlaying = state.isPlaying && track.id == state.currentTrack?.id,
                isFavorite = track.id in state.favoriteIds,
                isDownloaded = libraryDownloadForTrack(track, state.downloads) != null,
                downloadProgress = downloadProgressFor(track, state),
                onClick = { viewModel.playFrom(visibleTracks, track) },
                onLongClick = null,
                onFavorite = { viewModel.toggleFavorite(track) },
                onDownload = { viewModel.exportTrack(track) },
                onQueue = { viewModel.addToQueue(track) },
                onAddToPlaylist = { addToPlaylistTracks = listOf(track) },
                modifier = rowModifier
            )
        }
    )

    val spotifyOverview = com.luc4n3x.levyra.ui.theme.LevyraIsSpotify && category == LibraryCategory.Overview
    val spotifyCopy = remember(strings.code) { com.luc4n3x.levyra.ui.i18n.spotifyLibraryCopy(strings.code) }
    val spotifyFilter = SpotifyLibraryFilter.entries.firstOrNull { it.name == spotifyFilterName }
    val spotifySort = SpotifyLibrarySort.entries.firstOrNull { it.name == spotifySortName } ?: SpotifyLibrarySort.Recents
    val spotifyItems = if (spotifyOverview) {
        remember(state.favorites, state.downloads.size, visiblePlaylists, visibleSavedPlaylists, catalog, state.downloadedTrackIds, state.userName, state.recentListens, state.localLibrary.catalog.totalCount, strings, spotifyFilter, spotifySort) {
            spotifyLibraryArrange(
                buildSpotifyLibraryItems(
                    state.favorites, state.downloads.size, visiblePlaylists, catalog, state.downloadedTrackIds,
                    state.userName, strings.favorites, strings.downloads, state.recentListens, visibleSavedPlaylists,
                    deviceTitle = strings.localOnDevice, deviceCount = state.localLibrary.catalog.totalCount,
                    recentTitle = strings.offlineHomeRecent, recentCount = catalog.recent.size
                ),
                spotifyFilter,
                spotifySort
            )
        }
    } else emptyList()
    val spotifyLabels = remember(strings, spotifyCopy, state.userName) {
        SpotifyLibraryLabels(
            title = strings.libraryTitle,
            userName = state.userName,
            copy = spotifyCopy,
            filterLabel = { filter ->
                when (filter) {
                    SpotifyLibraryFilter.Playlists -> strings.playlistsPlain.replaceFirstChar { it.uppercase() }
                    SpotifyLibraryFilter.Artists -> strings.artists
                    SpotifyLibraryFilter.Albums -> strings.albumsPlain.replaceFirstChar { it.uppercase() }
                    SpotifyLibraryFilter.Downloaded -> strings.downloaded
                }
            },
            subtitle = { entry ->
                when (entry.kind) {
                    SpotifyLibraryKind.Liked -> "${spotifyCopy.playlist} • ${strings.formatTrackCount(entry.count)}"
                    SpotifyLibraryKind.Downloads -> strings.formatTrackCount(entry.count)
                    SpotifyLibraryKind.Device -> if (entry.count > 0) strings.formatTrackCount(entry.count) else strings.localScanQuick
                    SpotifyLibraryKind.Recent -> strings.formatTrackCount(entry.count)
                    SpotifyLibraryKind.Playlist -> "${spotifyCopy.playlist} • ${entry.creator.ifBlank { strings.formatTrackCount(entry.count) }}"
                    SpotifyLibraryKind.SavedPlaylist -> listOf(spotifyCopy.playlist, entry.creator).filter(String::isNotBlank).joinToString(" • ")
                    SpotifyLibraryKind.Album -> "${strings.albumPlain} • ${entry.creator}"
                    SpotifyLibraryKind.Artist -> strings.artistLabel
                }
            },
            jam = strings.jamTitle,
            search = strings.search,
            create = strings.newPlaylist,
            clear = strings.clear,
            cancel = strings.cancel
        )
    }
    val spotifyActions = SpotifyLibraryActions(
        onJam = viewModel::openJam,
        onSearch = {
            spotifySearchOpen = !spotifySearchOpen
            if (!spotifySearchOpen) query = ""
        },
        onCreate = { spotifyCreateOpen = true },
        onFilter = { spotifyFilterName = it?.name },
        onSortOpen = { spotifySortOpen = true },
        onToggleLayout = { spotifyGrid = !spotifyGrid },
        onOpen = { entry ->
            when (entry.kind) {
                SpotifyLibraryKind.Liked -> openSmartCollectionName = SMART_COLLECTION_FAVORITES
                SpotifyLibraryKind.Downloads -> switchCategory(LibraryCategory.Offline)
                SpotifyLibraryKind.Device -> switchCategory(LibraryCategory.Device)
                SpotifyLibraryKind.Recent -> openSmartCollectionName = SMART_COLLECTION_RECENT
                SpotifyLibraryKind.Playlist -> viewModel.openPlaylist(entry.id)
                SpotifyLibraryKind.SavedPlaylist -> savedPlaylists.firstOrNull { it.key == entry.id }?.let(viewModel::openSavedPlaylist)
                SpotifyLibraryKind.Album -> catalog.albums.firstOrNull { it.key == entry.id }?.let { viewModel.openAlbum(it.toAlbumHit()) }
                SpotifyLibraryKind.Artist -> catalog.artists.firstOrNull { it.key == entry.id }?.let { viewModel.openArtistReference(it.name, it.browseId, it.artworkUrl) }
            }
        }
    )
    if (spotifyCreateOpen) {
        SpotifyLibraryCreateSheet(
            newLabel = strings.newPlaylist,
            importLabel = strings.playlistImportCopy().action,
            onNew = {
                spotifyCreateOpen = false
                viewModel.openPlaylistStudio()
            },
            onImport = {
                spotifyCreateOpen = false
                viewModel.openPlaylistImport()
            },
            onDismiss = { spotifyCreateOpen = false }
        )
    }
    if (spotifySortOpen) {
        SpotifyLibrarySortSheet(
            sort = spotifySort,
            copy = spotifyCopy,
            cancel = strings.cancel,
            onSelect = { option ->
                spotifySortName = option.name
                spotifySortOpen = false
            },
            onDismiss = { spotifySortOpen = false }
        )
    }

    BackHandler(
        enabled = backEnabled && !selectionActive && openSmartCollectionName == null && openCollection == null &&
            category != LibraryCategory.Overview
    ) {
        switchCategory(LibraryCategory.Overview)
    }
    BackHandler(enabled = backEnabled && !selectionActive && openSmartCollectionName != null) { openSmartCollectionName = null }
    BackHandler(enabled = backEnabled && selectionActive) { selectedKeys = emptySet() }
    BackHandler(enabled = backEnabled && !selectionActive && category == LibraryCategory.Offline && offlineFilter != null) { offlineFilterKey = null }

    val libraryFrost = LevyraIsDefaultSkin
    val librarySearchFocus = remember(listState) { FocusRequester() }
    var focusLibrarySearch by remember(listState) { mutableStateOf(false) }
    val libraryGlass = com.luc4n3x.levyra.ui.rememberGlassBackdropState(libraryFrost && com.luc4n3x.levyra.ui.rememberGlassBlurAllowed())
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val libraryBackground = if (com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) com.luc4n3x.levyra.ui.theme.YouTubeMusicDesign.background else LevyraInk
    val celesteHalo = libraryFrost && category == LibraryCategory.Overview && query.isBlank() && !LevyraIsPureBlack
    Box(modifier = Modifier.fillMaxSize().background(libraryBackground)) {
        if (celesteHalo) {
            com.luc4n3x.levyra.ui.components.LevyraUtilityBackdrop(
                accent = com.luc4n3x.levyra.ui.components.LevyraUtilitySeed,
                strength = LibraryHaloStrength,
                listState = listState
            )
        }
        LazyColumn(
            state = listState,
            modifier = if (libraryFrost) Modifier.fillMaxSize().glassBackdropSource(libraryGlass) else Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp + if (libraryFrost) statusTop else 0.dp,
                bottom = if (selectionActive) 230.dp else levyraTabContentBottomPadding(state.currentTrack != null)
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            with(listEntrance(this, listState, placement = true)) {
            if (spotifyOverview) item(key = "library-title") {
                SpotifyLibraryHeader(spotifyLabels, spotifyActions)
            } else item(key = "library-title") {
                com.luc4n3x.levyra.ui.LevyraTopLevelSearchRow(
                    onSearch = viewModel::openSearch.takeIf { !libraryFrost && libraryRadioSkin && category == LibraryCategory.Overview },
                    onJam = viewModel::openJam.takeIf { libraryRadioSkin && category == LibraryCategory.Overview }
                ) {
                    Box(Modifier.weight(1f)) {
                        LibraryHero(
                            title = if (category == LibraryCategory.Overview) strings.libraryTitle else category.libraryLabel(strings),
                            subtitle = when (category) {
                                LibraryCategory.Overview -> ""
                                LibraryCategory.Playlists -> "${visiblePlaylists.size} ${strings.playlistsPlain}"
                                else -> categorySummary(category)
                            },
                            onBack = { switchCategory(LibraryCategory.Overview) }.takeIf { category != LibraryCategory.Overview }
                        )
                    }
                }
            }

            if (youtubeMusicAccount != null && category == LibraryCategory.Overview) {
                item(key = "youtube-music-library") {
                    com.luc4n3x.levyra.ui.youtubemusic.YoutubeMusicLibraryLink(youtubeMusicAccount, onOpenYoutubeMusic)
                }
            }

            if (!(com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic && category == LibraryCategory.Overview && query.isEmpty()) && (!spotifyOverview || spotifySearchOpen || query.isNotBlank())) item(key = "library-search") {
                if (libraryFrost && focusLibrarySearch) {
                    val keyboard = LocalSoftwareKeyboardController.current
                    LaunchedEffect(librarySearchFocus) {
                        withFrameNanos { }
                        if (librarySearchFocus.requestFocus()) keyboard?.show()
                        focusLibrarySearch = false
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .then(if (libraryFrost) Modifier.focusRequester(librarySearchFocus) else Modifier),
                    singleLine = true,
                    shape = when {
                        libraryFrost -> LevyraCardDesign.EditorialShape
                        LevyraIsNocturne -> RoundedCornerShape(Nocturne78Design.controlCorner)
                        else -> CircleShape
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedContainerColor = colors.surfaceContainerHigh,
                        unfocusedContainerColor = colors.surfaceContainer,
                        focusedBorderColor = colors.primary.copy(alpha = 0.42f),
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = colors.primary,
                        focusedLeadingIconColor = colors.primary,
                        unfocusedLeadingIconColor = colors.onSurfaceVariant,
                        focusedTrailingIconColor = colors.onSurfaceVariant,
                        unfocusedTrailingIconColor = colors.onSurfaceVariant
                    ),
                    placeholder = {
                        Text(
                            if (category == LibraryCategory.Device) strings.localFullTagSearchHint else strings.searchPlaceholder,
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.clear, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                )
            }

            if (category != LibraryCategory.Overview) item(key = "library-categories") {
                val chipRowState = rememberLazyListState(
                    initialFirstVisibleItemIndex = LibraryBrowseCategories.indexOf(category).coerceAtLeast(0)
                )
                val animateCategoryScroll = !libraryFrost || state.animationsEnabled
                LaunchedEffect(category, animateCategoryScroll) {
                    val index = LibraryBrowseCategories.indexOf(category)
                    if (index >= 0) {
                        if (animateCategoryScroll) chipRowState.animateScrollToItem(index)
                        else chipRowState.scrollToItem(index)
                    }
                }
                LazyRow(
                    state = chipRowState,
                    modifier = Modifier.libraryCategoriesBleed(LibraryCategoriesGutter),
                    contentPadding = PaddingValues(horizontal = LibraryCategoriesGutter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryBrowseCategories, key = { "category-${it.name}" }, contentType = { "LevyraLibraryScreen-LibraryBrowseCategories" }) { item ->
                        LibraryCategoryChip(
                            label = item.libraryLabel(strings),
                            selected = item == category,
                            onClick = { switchCategory(item) }
                        )
                    }
                }
            }

            val categoryEmpty = query.isBlank() && when (category) {
                LibraryCategory.Albums -> visibleAlbums.isEmpty()
                LibraryCategory.Artists -> visibleArtists.isEmpty()
                LibraryCategory.Songs -> visibleTracks.isEmpty()
                LibraryCategory.Offline -> visibleOffline.isEmpty()
                else -> false
            }
            if (
                category != LibraryCategory.Overview &&
                category != LibraryCategory.Collections &&
                (category != LibraryCategory.Playlists || state.playlists.isNotEmpty()) &&
                !categoryEmpty
            ) {
                item(key = "library-toolbar") {
                    LibraryToolbar(
                        category = category,
                        sort = sort,
                        direction = direction,
                        layout = layout,
                        sortExpanded = sortExpanded,
                        onSortExpanded = { sortExpanded = it },
                        onSort = { nextSort, nextDirection -> viewModel.setLibrarySort(nextSort, nextDirection) },
                        onToggleDirection = { viewModel.setLibrarySort(sort, direction.inverted) },
                        onLayout = {
                            layoutName = if (layout == LibraryLayout.List) LibraryLayout.Grid.name else LibraryLayout.List.name
                        },
                        onSelectAll = {
                            selectedKeys = when (category) {
                                LibraryCategory.Playlists -> visiblePlaylists.mapTo(linkedSetOf()) { "playlist:${it.id}" }
                                LibraryCategory.Albums -> visibleAlbums.mapTo(linkedSetOf()) { "album:${it.key}" }
                                LibraryCategory.Artists -> visibleArtists.mapTo(linkedSetOf()) { "artist:${it.key}" }
                                LibraryCategory.Offline -> visibleOffline.mapTo(linkedSetOf()) { it.key }
                                LibraryCategory.Device, LibraryCategory.Collections -> linkedSetOf()
                                LibraryCategory.Overview, LibraryCategory.Songs ->
                                    visibleTracks.mapTo(linkedSetOf(), ::libraryTrackKey)
                            }
                        }
                    )
                }
            }

            when (category) {
                LibraryCategory.Overview -> if (query.isNotBlank()) {
                    libraryOverviewSearch(
                        tracks = visibleTracks,
                        playlists = visiblePlaylists,
                        albums = visibleAlbums,
                        artists = visibleArtists,
                        strings = strings,
                        actions = overviewSearchActions,
                        savedPlaylists = visibleSavedPlaylists,
                        saved = LibrarySavedPlaylistActions(
                            section = savedPlaylistCopy.section,
                            remove = savedPlaylistCopy.remove,
                            onOpen = viewModel::openSavedPlaylist,
                            onRemove = { viewModel.removeSavedPlaylist(it.key) }
                        )
                    )
                } else if (spotifyOverview) {
                    spotifyLibraryOverview(
                        items = spotifyItems,
                        filter = spotifyFilter,
                        sort = spotifySort,
                        grid = spotifyGrid,
                        labels = spotifyLabels,
                        actions = spotifyActions,
                        more = librarySections.filter { it.category in SpotifyLibraryMoreCategories },
                        onOpenSection = { switchCategory(it) },
                        pinned = { SpotifyLibraryPulseRow(state.listeningPulse, viewModel::openListeningInsights) }
                    )
                } else if (com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic) {
                    item(key = "ytm-library-chips") {
                        YouTubeMusicLibraryChips(
                            categories = librarySections.map { it.category to it.category.libraryLabel(strings) },
                            onSelect = { switchCategory(it) }
                        )
                    }
                    item(key = "ytm-library-rows") {
                        YouTubeMusicLibraryOverview(
                            favorites = state.favorites,
                            playlists = visiblePlaylists,
                            albums = catalog.albums,
                            artists = catalog.artists,
                            copy = YouTubeMusicLibraryRows(
                                likedTitle = strings.favorites,
                                likedSubtitle = strings.formatTrackCount(state.favorites.size),
                                playlistLabel = strings.playlists,
                                albumLabel = strings.albumsPlain.replaceFirstChar { it.uppercase() },
                                artistLabel = strings.artists,
                                moreLabel = strings.more,
                                trackCount = strings::formatTrackCount
                            ),
                            actions = YouTubeMusicLibraryActions(
                                onOpenLiked = { openSmartCollectionName = SMART_COLLECTION_FAVORITES },
                                onOpenPlaylist = { viewModel.openPlaylist(it.id) },
                                onPlaylistMore = { viewModel.openPlaylistStudio(it.id) },
                                onOpenAlbum = { viewModel.openAlbum(it.toAlbumHit()) },
                                onOpenArtist = { viewModel.openArtistReference(it.name, it.browseId, it.artworkUrl) }
                            ),
                            savedPlaylists = visibleSavedPlaylists,
                            onOpenSavedPlaylist = viewModel::openSavedPlaylist,
                            shortcuts = listOfNotNull(
                                YouTubeMusicShortcutRow(
                                    title = strings.pulseTitle,
                                    subtitle = pulseWeekSummary(state.listeningPulse, strings),
                                    icon = Icons.Rounded.Insights,
                                    colors = YouTubeMusicPulseColors,
                                    onOpen = viewModel::openListeningInsights
                                ),
                                catalog.recent.takeIf { it.isNotEmpty() }?.let { recent ->
                                    YouTubeMusicShortcutRow(
                                        title = strings.offlineHomeRecent,
                                        subtitle = strings.formatTrackCount(recent.size),
                                        icon = Icons.Rounded.History,
                                        colors = listOf(Color(0xFF3A1C71), Color(0xFFD76D77)),
                                        onOpen = { openSmartCollectionName = SMART_COLLECTION_RECENT }
                                    )
                                },
                                YouTubeMusicShortcutRow(
                                    title = strings.localOnDevice,
                                    subtitle = state.localLibrary.catalog.totalCount.let { count ->
                                        if (count > 0) strings.formatTrackCount(count) else strings.localScanQuick
                                    },
                                    icon = Icons.Rounded.PhoneAndroid,
                                    colors = listOf(Color(0xFF2A2A2A), Color(0xFF5F6368)),
                                    onOpen = { switchCategory(LibraryCategory.Device) }
                                )
                            )
                        )
                    }
                } else {
                    val sectionsItem: LazyListScope.() -> Unit = {
                        item(key = "overview-sections") {
                            LibrarySectionGrid(
                                entries = librarySections,
                                onOpen = { switchCategory(it) }
                            )
                        }
                    }
                    val smartGridItem: LazyListScope.() -> Unit = {
                        item(key = "overview-smart-grid") {
                            SmartCollectionGrid(
                                favorites = state.favorites,
                                recent = catalog.recent,
                                mostPlayed = catalog.mostPlayed,
                                onOpenCollection = { openSmartCollectionName = it },
                                onPlayTracks = { tracks -> tracks.firstOrNull()?.let { viewModel.playFrom(tracks, it) } }
                            )
                        }
                    }
                    if (com.luc4n3x.levyra.ui.theme.LevyraIsMono) {
                        item(key = "glacier-overview") {
                            GlacierLibraryOverview(
                                favorites = state.favorites,
                                recent = catalog.recent,
                                mostPlayed = catalog.mostPlayed,
                                entries = librarySections,
                                pulse = state.listeningPulse,
                                onOpenCollection = { openSmartCollectionName = it },
                                onPlayTracks = { tracks -> tracks.firstOrNull()?.let { viewModel.playFrom(tracks, it) } },
                                onOpenCategory = { switchCategory(it) },
                                onOpenInsights = viewModel::openListeningInsights
                            )
                        }
                        item(key = "glacier-pulse") { MonoPulseCard(state.listeningPulse, viewModel::openListeningInsights) }
                        item(key = "glacier-journey") {
                            com.luc4n3x.levyra.ui.moodjourney.MoodJourneyEntryCard(
                                onOpen = { preset -> if (preset == null) viewModel.openMoodJourney() else viewModel.openMoodJourney(preset) },
                                modifier = Modifier.padding(top = 20.dp)
                            )
                        }
                    } else if (com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic) {
                        sectionsItem()
                        item(key = "apple-smart-links") {
                            Column {
                                AppleLibraryLinkRow(strings.favoritesPlain) { openSmartCollectionName = SMART_COLLECTION_FAVORITES }
                                AppleLibraryLinkRow(strings.recent) { openSmartCollectionName = SMART_COLLECTION_RECENT }
                                AppleLibraryLinkRow(strings.pulsePlays) { openSmartCollectionName = SMART_COLLECTION_MOST_PLAYED }
                            }
                        }
                        if (catalog.recent.isNotEmpty()) {
                            item(key = "apple-recently-added") {
                                Column {
                                    AppleLibrarySectionTitle(strings.recent)
                                    AppleLibraryRecentlyAdded(catalog.recent, onPlay = { track -> viewModel.playFrom(catalog.recent, track) })
                                }
                            }
                        }
                        item(key = "apple-listening-pulse") {
                            Column {
                                AppleLibrarySectionTitle(strings.pulseTitle)
                                LibraryTasteCard(pulse = state.listeningPulse, onOpenInsights = viewModel::openListeningInsights)
                            }
                        }
                    } else if (LevyraIsDefaultSkin) {
                        defaultLibraryOverview(
                            favorites = state.favorites,
                            recent = catalog.recent,
                            mostPlayed = catalog.mostPlayed,
                            entries = librarySections,
                            playlists = visiblePlaylists,
                            savedPlaylists = visibleSavedPlaylists,
                            strings = strings,
                            onOpenCollection = { openSmartCollectionName = it },
                            onPlayFavorites = { state.favorites.firstOrNull()?.let { viewModel.playFrom(state.favorites, it) } },
                            onPlayRecent = { viewModel.playFrom(catalog.recent, it) },
                            onOpenCategory = { switchCategory(it) },
                            onOpenPlaylist = { viewModel.openPlaylist(it.id) },
                            onOpenSavedPlaylist = viewModel::openSavedPlaylist
                        )
                    } else {
                        sectionsItem()
                        item(key = "overview-smart-title") {
                            LibrarySectionTitle(strings.quickPicks, "")
                        }
                        smartGridItem()
                    }
                    if (libraryRadioSkin && !com.luc4n3x.levyra.ui.theme.LevyraIsMono && !LevyraIsDefaultSkin) {
                        item(key = "overview-mood-journey") {
                            com.luc4n3x.levyra.ui.moodjourney.MoodJourneyEntryCard(
                                onOpen = { preset -> if (preset == null) viewModel.openMoodJourney() else viewModel.openMoodJourney(preset) }
                            )
                        }
                    }
                    if (LevyraIsDefaultSkin) {
                        item(key = "overview-insights-title") {
                            LibrarySectionTitle(
                                title = strings.pulseTitle,
                                detail = strings.pulseSubtitle
                            )
                        }
                        item(key = "overview-taste-card") {
                            LibraryTasteCard(
                                pulse = state.listeningPulse,
                                onOpenInsights = viewModel::openListeningInsights
                            )
                        }
                    } else if (!com.luc4n3x.levyra.ui.theme.LevyraIsAppleMusic && !com.luc4n3x.levyra.ui.theme.LevyraIsMono) {
                        item(key = "overview-insights-title") {
                            LibrarySectionTitle(
                                title = strings.pulseTitle,
                                detail = strings.pulseSubtitle
                            )
                        }
                        item(key = "overview-insights-card") {
                            LibraryListeningDashboard(
                                pulse = state.listeningPulse,
                                onOpenInsights = viewModel::openListeningInsights
                            )
                        }
                    }
                }

                LibraryCategory.Playlists -> {
                    item(key = "playlist-filters") {
                        LibraryPlaylistFilterRow(
                            tags = state.playlistTags,
                            selectedTagIds = selectedTagIds,
                            hiddenVisible = showHiddenPlaylists,
                            hiddenCount = hiddenPlaylistCount,
                            onClearTags = { selectedTagIds = emptySet() },
                            onToggleTag = { tagId -> selectedTagIds = selectedTagIds.toggle(tagId) },
                            onToggleHidden = {
                                showHiddenPlaylists = !showHiddenPlaylists
                                selectedKeys = emptySet()
                            }
                        )
                    }
                    item(key = "playlist-import-action") {
                        Box(Modifier.padding(top = 12.dp)) {
                            if (showImportPlaylistCard) {
                                LibraryImportPlaylistCard(
                                    onClick = { viewModel.openPlaylistImport() },
                                    onDismiss = { showImportPlaylistCard = false }
                                )
                            } else {
                                LibraryImportPlaylistCompactAction(onClick = { viewModel.openPlaylistImport() })
                            }
                        }
                    }
                    if (visiblePlaylists.isEmpty() && visibleSavedPlaylists.isEmpty()) {
                        item {
                            when {
                                query.isNotBlank() -> LibraryEmpty(Icons.Rounded.Search, strings.emptySearchPrompt)
                                showHiddenPlaylists -> LibraryEmpty(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    strings.hiddenPlaylistsEmpty
                                )
                                selectedTagIds.isNotEmpty() -> LibraryEmpty(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    strings.filterByTag
                                )
                                else -> LibraryPlaylistEmpty(onCreate = { viewModel.openPlaylistStudio() })
                            }
                        }
                    } else if (layout == LibraryLayout.List) {
                        items(visiblePlaylists, key = { "playlist-${it.id}" }, contentType = { "LevyraLibraryScreen-visiblePlaylists" }) { playlist ->
                            val key = "playlist:${playlist.id}"
                            LibraryPlaylistRow(
                                playlist = playlist,
                                selected = key in selectedKeys,
                                selectionActive = selectionActive,
                                onClick = {
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.openPlaylist(playlist.id)
                                },
                                onLongClick = { selectedKeys = selectedKeys.toggle(key) },
                                onPlay = { viewModel.playPlaylist(playlist.id) }
                            )
                        }
                    } else {
                        items(
                            items = visiblePlaylists.chunked(2),
                            key = { row -> "playlist-grid-row-${row.joinToString("-") { it.id }}" },
                            contentType = { "LevyraLibraryScreen-chunked" }
                        ) { rowItems ->
                            LibraryPlaylistGridRow(
                                playlists = rowItems,
                                selectedKeys = selectedKeys,
                                selectionActive = selectionActive,
                                onOpen = { playlist ->
                                    val key = "playlist:${playlist.id}"
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.openPlaylist(playlist.id)
                                },
                                onSelect = { playlist -> selectedKeys = selectedKeys.toggle("playlist:${playlist.id}") }
                            )
                        }
                    }
                    if (visibleSavedPlaylists.isNotEmpty() && !selectionActive) {
                        item(key = "saved-playlists-title") {
                            LibrarySectionTitle(savedPlaylistCopy.section, "${visibleSavedPlaylists.size} ${strings.playlistsPlain}")
                        }
                        items(visibleSavedPlaylists, key = { "saved-playlist-${it.key}" }, contentType = { "LevyraLibraryScreen-visibleSavedPlaylists" }) { saved ->
                            LibrarySavedPlaylistRow(
                                saved = saved,
                                removeLabel = savedPlaylistCopy.remove,
                                onOpen = { viewModel.openSavedPlaylist(saved) },
                                onRemove = { viewModel.removeSavedPlaylist(saved.key) }
                            )
                        }
                    }
                }

                LibraryCategory.Albums -> {
                    if (visibleAlbums.isEmpty()) {
                        item {
                            LibraryEmpty(
                                Icons.Rounded.Album,
                                if (query.isBlank()) emptyCopy.albumsTitle else strings.emptySearchPrompt,
                                if (query.isBlank()) emptyCopy.albumsDetail else null
                            )
                        }
                    } else if (layout == LibraryLayout.Grid) {
                        items(
                            items = visibleAlbums.chunked(2),
                            key = { row -> "album-grid-row-${row.joinToString("-") { it.key }}" },
                            contentType = { "LevyraLibraryScreen-chunked" }
                        ) { rowItems ->
                            LibraryAlbumGridRow(
                                albums = rowItems,
                                selectedKeys = selectedKeys,
                                selectionActive = selectionActive,
                                onOpen = { album ->
                                    val key = "album:${album.key}"
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.openAlbum(album.toAlbumHit())
                                },
                                onSelect = { album -> selectedKeys = selectedKeys.toggle("album:${album.key}") }
                            )
                        }
                    } else {
                        items(visibleAlbums, key = { "album-${it.key}" }, contentType = { "LevyraLibraryScreen-visibleAlbums" }) { album ->
                            val key = "album:${album.key}"
                            LibraryAlbumRow(
                                album = album,
                                selected = key in selectedKeys,
                                selectionActive = selectionActive,
                                onClick = {
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.openAlbum(album.toAlbumHit())
                                },
                                onLongClick = { selectedKeys = selectedKeys.toggle(key) },
                                onPlay = { album.tracks.firstOrNull()?.let { viewModel.playFrom(album.tracks, it) } }
                            )
                        }
                    }
                }

                LibraryCategory.Artists -> {
                    if (visibleArtists.isEmpty()) {
                        item {
                            LibraryEmpty(
                                Icons.Rounded.Person,
                                if (query.isBlank()) emptyCopy.artistsTitle else strings.emptySearchPrompt,
                                if (query.isBlank()) emptyCopy.artistsDetail else null
                            )
                        }
                    } else if (layout == LibraryLayout.Grid) {
                        items(
                            items = visibleArtists.chunked(2),
                            key = { row -> "artist-grid-row-${row.joinToString("-") { it.key }}" },
                            contentType = { "LevyraLibraryScreen-chunked" }
                        ) { rowItems ->
                            LibraryArtistGridRow(
                                artists = rowItems,
                                selectedKeys = selectedKeys,
                                selectionActive = selectionActive,
                                onOpen = { artist ->
                                    val key = "artist:${artist.key}"
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.openArtistReference(artist.name, artist.browseId, artist.artworkUrl)
                                },
                                onSelect = { artist -> selectedKeys = selectedKeys.toggle("artist:${artist.key}") }
                            )
                        }
                    } else {
                        items(visibleArtists, key = { "artist-${it.key}" }, contentType = { "LevyraLibraryScreen-visibleArtists" }) { artist ->
                            val key = "artist:${artist.key}"
                            LibraryArtistRow(
                                artist = artist,
                                selected = key in selectedKeys,
                                selectionActive = selectionActive,
                                onClick = {
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.openArtistReference(artist.name, artist.browseId, artist.artworkUrl)
                                },
                                onLongClick = { selectedKeys = selectedKeys.toggle(key) },
                                onPlay = { artist.tracks.firstOrNull()?.let { viewModel.playFrom(artist.tracks, it) } }
                            )
                        }
                    }
                }

                LibraryCategory.Songs -> {
                    if (visibleTracks.isEmpty()) {
                        item {
                            LibraryEmpty(
                                if (query.isBlank()) Icons.Rounded.MusicNote else Icons.Rounded.Search,
                                if (query.isBlank()) strings.savedTracks else strings.emptySearchPrompt,
                                if (query.isBlank()) strings.tapHeartToAdd else null
                            )
                        }
                    } else {
                        items(visibleTracks, key = { "song-${libraryTrackKey(it)}" }, contentType = { "LevyraLibraryScreen-visibleTracks" }) { track ->
                            val key = libraryTrackKey(track)
                            LibraryTrackRow(
                                track = track,
                                selected = key in selectedKeys,
                                selectionActive = selectionActive,
                                isCurrent = track.id == state.currentTrack?.id,
                                isPlaying = state.isPlaying && track.id == state.currentTrack?.id,
                                isFavorite = track.id in state.favoriteIds,
                                isDownloaded = libraryDownloadForTrack(track, state.downloads) != null,
                                downloadProgress = downloadProgressFor(track, state),
                                onClick = {
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.playFrom(visibleTracks, track)
                                },
                                onLongClick = { selectedKeys = selectedKeys.toggle(key) },
                                onFavorite = { viewModel.toggleFavorite(track) },
                                onDownload = { viewModel.exportTrack(track) },
                                onQueue = { viewModel.addToQueue(track) },
                                onAddToPlaylist = { addToPlaylistTracks = listOf(track) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                LibraryCategory.Collections -> personalCollectionsSection(
                    collections = personalCollections,
                    syncingIds = personalCollectionSyncing,
                    query = query,
                    strings = strings,
                    collectionStrings = collectionStrings,
                    onAdd = { showCollectionImport = true },
                    onOpen = { openCollectionId = it },
                    onPlay = { collectionId -> playPersonalCollection(collectionId) }
                )

                LibraryCategory.Device -> localLibrarySection(
                    library = state.localLibrary,
                    tab = localTab,
                    onTab = { localTabName = it.name },
                    qualityFilter = localQualityFilter,
                    onQualityFilter = { localQualityFilterName = it.name },
                    nowMs = localFilterNowMs,
                    expandedGroupKey = expandedLocalGroupKey,
                    onExpandGroup = { expandedLocalGroupKey = it },
                    folderTree = localFolderTree,
                    query = query,
                    currentTrack = state.currentTrack,
                    isPlaying = state.isPlaying,
                    favoriteIds = state.favoriteIds,
                    unavailableUris = state.queueUnavailableUris,
                    callbacks = localLibraryCallbacks,
                    storyPosts = StoryPostLibrarySection(
                        posts = storyPostList,
                        reading = storyPostImportState is StoryPostImportState.Reading,
                        strings = storyPostStrings,
                        callbacks = storyPostCallbacks
                    )
                )

                LibraryCategory.Offline -> {
                    val activeBatches = visibleDownloadBatches(state.downloadBatches)
                    val hasTransfers = activeBatches.isNotEmpty() || state.downloadQueue.isNotEmpty()
                    val offlineCollections = browse.offlineCollections
                    if (catalog.offlineItems.isNotEmpty()) {
                        item(key = "offline-hero", contentType = "offline-hero") {
                            val covers = remember(visibleOffline) {
                                visibleOffline.asSequence()
                                    .map { item ->
                                        item.track.largeThumbnailUrl.ifBlank { item.track.thumbnailUrl }
                                            .ifBlank { com.luc4n3x.levyra.domain.LevyraPersonalOrbit.youtubeFallbackArtwork(item.track).orEmpty() }
                                    }
                                    .filter(String::isNotBlank)
                                    .distinct()
                                    .take(3)
                                    .toList()
                            }
                            OfflineHero(
                                badge = strings.formatLibraryBytes(if (offlineFilter == null) state.downloadStorageBytes else visibleOffline.sumOf { it.download.sizeBytes }),
                                title = offlineFilterTitle ?: strings.offlineDownloadsPlain,
                                subtitle = strings.formatTrackCount(visibleOffline.size),
                                covers = covers,
                                playLabel = strings.playAll,
                                shuffleLabel = strings.shuffle,
                                clearFilterLabel = strings.showAll.takeIf { offlineFilter != null },
                                enabled = visibleOffline.isNotEmpty(),
                                onClearFilter = { offlineFilterKey = null },
                                onPlay = { viewModel.playDownloads(visibleOffline.map { it.download }, shuffled = false) },
                                onShuffle = { viewModel.playDownloads(visibleOffline.map { it.download }, shuffled = true) }
                            )
                        }
                    }
                    if (hasTransfers && offlineFilter == null) {
                        item(key = "offline-queue-title") {
                            LibrarySectionTitle(strings.downloadsInProgress, strings.downloadInProgress)
                        }
                    }
                    if (offlineFilter == null) offlineTransferLanes(
                        transfers = viewModel.offlineTransfers,
                        tasks = state.downloadQueue,
                        expandedLanes = expandedOfflineLanes,
                        strings = strings,
                        copy = offlineQueueStrings,
                        onToggleLane = { lane -> expandedOfflineLanes = expandedOfflineLanes + lane },
                        taskRow = { task ->
                            LibraryDownloadTaskRow(
                                task = task,
                                onPause = { viewModel.pauseDownload(task.taskKey) },
                                onResume = { viewModel.resumeDownload(task.taskKey) },
                                onCancel = { viewModel.cancelDownload(task.taskKey) },
                                position = LevyraConnectedPosition.Single
                            )
                        },
                        leadingManualContent = {
                            items(activeBatches, key = { "batch-${it.key}" }, contentType = { "LevyraLibraryScreen-activeBatches" }) { batch ->
                                LibraryBatchDownloadRow(
                                    batch = batch,
                                    onRetry = { viewModel.retryBatchDownload(batch.key) },
                                    onCancel = { viewModel.cancelBatchDownload(batch.key) }
                                )
                            }
                        }
                    )
                    if (catalog.offlineItems.isNotEmpty() && offlineFilter == null) {
                        listOf(
                            OfflineRailStyle.Mix to offlineCollections.mixes,
                            OfflineRailStyle.Artist to offlineCollections.artists,
                            OfflineRailStyle.Playlist to offlineCollections.playlists
                        ).filter { it.second.isNotEmpty() }.forEach { (railStyle, collections) ->
                            item(key = "offline-rail-${railStyle.name}", contentType = "offline-collection-rail") {
                                OfflineCollectionRail(
                                    title = when (railStyle) {
                                        OfflineRailStyle.Mix -> offlineQueueStrings.offlineMixes
                                        OfflineRailStyle.Artist -> strings.artists
                                        OfflineRailStyle.Playlist -> strings.playlists
                                    },
                                    icon = when (railStyle) {
                                        OfflineRailStyle.Mix -> Icons.Rounded.AutoAwesome
                                        OfflineRailStyle.Artist -> Icons.Rounded.Person
                                        OfflineRailStyle.Playlist -> Icons.AutoMirrored.Rounded.PlaylistPlay
                                    },
                                    seed = when (railStyle) {
                                        OfflineRailStyle.Mix -> com.luc4n3x.levyra.ui.components.LevyraPastelPeriwinkle
                                        OfflineRailStyle.Artist -> com.luc4n3x.levyra.ui.components.LevyraPastelRose
                                        OfflineRailStyle.Playlist -> com.luc4n3x.levyra.ui.components.LevyraPastelLavender
                                    },
                                    style = railStyle,
                                    collections = collections,
                                    selectedKey = offlineFilterKey,
                                    label = { collection -> collection.mix?.let { offlineMixTitle(it, strings, offlineQueueStrings) } ?: collection.title },
                                    countLabel = strings::formatTrackCount,
                                    onSelect = { collection ->
                                        offlineFilterKey = collection.key
                                        collectionScope.launch {
                                            if (state.animationsEnabled) listState.animateScrollToItem(0)
                                            else listState.scrollToItem(0)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (offlineFilter == null) item(key = "download-health-entry") {
                        com.luc4n3x.levyra.ui.downloadhealth.DownloadHealthEntry()
                    }
                    if (offlineFilter == null) item(key = "offline-storage") {
                        val showSmartOffline = state.smartOfflineSettings.enabled || smartOfflineSummary.first > 0
                        val showStorageRow = catalog.offlineItems.isEmpty()
                        val groupCount = listOf(showSmartOffline, showStorageRow).count { it }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (showStorageRow) LibraryOfflineSummary(
                                bytes = state.downloadStorageBytes,
                                activeCount = state.downloadQueue.count {
                                    offlineDownloadStageOf(it.state).isActive
                                },
                                shape = levyraGroupedListShape(0, groupCount)
                            )
                            if (showSmartOffline) {
                                LibrarySmartOfflineSummary(
                                    songCount = smartOfflineSummary.first,
                                    bytes = smartOfflineSummary.second,
                                    lastUpdatedAt = state.smartOfflineSettings.lastRefreshAt,
                                    refreshEnabled = state.smartOfflineSettings.enabled,
                                    onRefresh = viewModel::refreshSmartOffline,
                                    shape = levyraGroupedListShape(if (showStorageRow) 1 else 0, groupCount)
                                )
                            }
                        }
                    }
                    if ((hasTransfers || catalog.offlineItems.isNotEmpty()) && visibleOffline.isNotEmpty()) {
                        item(key = "offline-saved-title") {
                            LibrarySectionTitle(strings.downloaded, "")
                        }
                    }
                    if (visibleOffline.isEmpty()) {
                        item {
                            LibraryEmpty(
                                if (query.isBlank()) Icons.Rounded.OfflinePin else Icons.Rounded.Search,
                                if (query.isBlank()) strings.noOfflineDownloads else strings.emptySearchPrompt,
                                if (query.isBlank()) strings.downloadTrackHint else null
                            )
                        }
                    } else {
                        items(visibleOffline, key = { "offline-${it.key}" }, contentType = { "LevyraLibraryScreen-visibleOffline" }) { item ->
                            val track = item.track
                            val key = item.key
                            LibraryTrackRow(
                                track = track,
                                selected = key in selectedKeys,
                                selectionActive = selectionActive,
                                isCurrent = track.id == state.currentTrack?.id,
                                isPlaying = state.isPlaying && track.id == state.currentTrack?.id,
                                isFavorite = track.id in state.favoriteIds,
                                isDownloaded = true,
                                downloadProgress = null,
                                metadata = listOf(
                                    if (item.download.ownership == DownloadOwnership.SMART_OFFLINE) {
                                        strings.smartOfflineCopy().title
                                    } else {
                                        ""
                                    },
                                    item.download.mimeType.substringAfter('/').uppercase(Locale.ROOT),
                                    strings.formatLibraryBytes(item.download.sizeBytes)
                                ).filter(String::isNotBlank).joinToString(" · "),
                                onClick = {
                                    if (selectionActive) selectedKeys = selectedKeys.toggle(key)
                                    else viewModel.playDownloaded(item.download, visibleOffline.map { it.download })
                                },
                                onLongClick = { selectedKeys = selectedKeys.toggle(key) },
                                onFavorite = { viewModel.toggleFavorite(track) },
                                onDownload = {},
                                onQueue = { viewModel.addToQueue(track) },
                                onAddToPlaylist = { addToPlaylistTracks = listOf(track) },
                                onKeepOffline = item.download.takeIf { it.ownership == DownloadOwnership.SMART_OFFLINE }?.let {
                                    { viewModel.exportTrack(track) }
                                },
                                onDeleteDownload = { pendingDownloadDelete = item.download },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
            }
        }

        if (libraryFrost) com.luc4n3x.levyra.ui.components.LevyraScrolledTopBar(libraryGlass, listState)

        if (category == LibraryCategory.Device && localAlphabetIndex.visible) {
            LocalLibraryAlphabetRail(
                index = localAlphabetIndex,
                activeLetter = localActiveAlphabetLetter,
                onJump = { contentIndex ->
                    listState.requestScrollToItem(localContentStartIndex + contentIndex)
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp)
            )
        }

        if (LevyraIsDefaultSkin && category in LibraryScrollbarCategories) {
            val scrollbarLabels = remember(category, sort, visibleTracks, visibleAlbums, visibleArtists, visiblePlaylists, visibleOffline) {
                libraryScrollbarLabels(category, sort, visibleTracks, visibleAlbums, visibleArtists, visiblePlaylists, visibleOffline)
            }
            LevyraExpressiveScrollbar(
                state = listState,
                label = { key -> scrollbarLabels[key] },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(
                        top = LibraryScrollbarTopInset,
                        bottom = if (selectionActive) 230.dp else levyraTabContentBottomPadding(state.currentTrack != null)
                    )
            )
        }

        AnimatedVisibility(
            visible = selectionActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = if (state.currentTrack != null) 160.dp else 84.dp)
        ) {
            LibrarySelectionBar(
                count = selectedKeys.size,
                canOperateTracks = selectedTracks.isNotEmpty(),
                canDelete = when (category) {
                    LibraryCategory.Playlists -> selectedPlaylists.isNotEmpty()
                    LibraryCategory.Offline -> selectedDownloads.isNotEmpty()
                    else -> selectedTracks.any { it.id in state.favoriteIds }
                },
                onClear = { selectedKeys = emptySet() },
                onPlay = {
                    selectedTracks.firstOrNull()?.let { viewModel.playFrom(selectedTracks, it) }
                    selectedKeys = emptySet()
                },
                onQueue = {
                    viewModel.addTracksToQueue(selectedTracks)
                    selectedKeys = emptySet()
                },
                onDownload = {
                    viewModel.exportTracks(selectedTracks, strings.offline)
                    selectedKeys = emptySet()
                },
                onAddToPlaylist = { addToPlaylistTracks = selectedTracks },
                onDelete = { confirmDelete = true },
                canQueueTracks = selectedTracks.isNotEmpty() && (
                    !state.jam.isActive ||
                        state.jam.canAddTracks && (selectedTracks.size == 1 || state.jam.supportsBatchAddTracks)
                    )
            )
        }

        if (com.luc4n3x.levyra.ui.theme.LevyraIsYouTubeMusic && category == LibraryCategory.Overview && !selectionActive) {
            YouTubeMusicNewButton(
                label = strings.newPlaylist,
                onClick = { viewModel.openPlaylistStudio() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = levyraTabContentBottomPadding(state.currentTrack != null) - 8.dp)
            )
        } else if (category == LibraryCategory.Playlists && !selectionActive && (state.playlists.isNotEmpty() || query.isNotBlank() || showHiddenPlaylists || selectedTagIds.isNotEmpty())) {
            FloatingActionButton(
                onClick = { viewModel.openPlaylistStudio() },
                containerColor = LevyraCyan,
                contentColor = Color.Black,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = if (state.currentTrack != null) 168.dp else 92.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = strings.newPlaylist)
            }
        }

        val shownCollection = rememberLastNonNull(openCollection)
        AnimatedVisibility(
            visible = openCollection != null,
            enter = LevyraMotion.pageEnter(state.animationsEnabled, LocalLayoutDirection.current == LayoutDirection.Rtl),
            exit = LevyraMotion.pageExit(state.animationsEnabled, LocalLayoutDirection.current == LayoutDirection.Rtl)
        ) {
            shownCollection?.let { collection ->
                PersonalCollectionScreen(
                    collection = collection,
                    syncing = collection.id in personalCollectionSyncing,
                    state = state,
                    viewModel = viewModel,
                    collectionStrings = collectionStrings,
                    backEnabled = backEnabled,
                    onClose = { openCollectionId = null }
                )
            }
        }

        val shownSmartCollection = rememberLastNonNull(openSmartCollectionName)
        AnimatedVisibility(
            visible = openSmartCollectionName != null,
            enter = LevyraMotion.pageEnter(state.animationsEnabled, LocalLayoutDirection.current == LayoutDirection.Rtl),
            exit = LevyraMotion.pageExit(state.animationsEnabled, LocalLayoutDirection.current == LayoutDirection.Rtl)
        ) {
            shownSmartCollection?.let { collectionId ->
                SmartCollectionDetail(
                    collectionId = collectionId,
                    state = state,
                    tracks = when (collectionId) {
                        SMART_COLLECTION_RECENT -> catalog.recent
                        SMART_COLLECTION_MOST_PLAYED -> catalog.mostPlayed
                        else -> state.favorites
                    },
                    viewModel = viewModel,
                    onClose = { openSmartCollectionName = null }
                )
            }
        }
    }

    StoryPostImportHost(
        state = storyPostImportState,
        storyStrings = storyPostStrings,
        onSelect = viewModel.storyPosts::select,
        onSave = viewModel.storyPosts::save,
        onDismiss = viewModel.storyPosts::dismiss
    )

    if (showCollectionImport) {
        PersonalCollectionImportSheet(
            state = collectionImportState,
            strings = strings,
            collectionStrings = collectionStrings,
            onPreview = { source, allowCleartext -> viewModel.personalCollections.preview(source, allowCleartext) },
            onConfirm = { name, autoRefresh, allowCleartext ->
                viewModel.personalCollections.confirmImport(name, autoRefresh, allowCleartext)
            },
            onReset = viewModel.personalCollections::resetImport,
            onDismiss = {
                viewModel.personalCollections.resetImport()
                showCollectionImport = false
            }
        )
    }

    localTagEditorTarget?.let { target ->
        val targetArtwork = remember(target) { target.toLocalTrack().thumbnailUrl }
        LocalTagEditorSheet(
            media = target,
            artworkModel = targetArtwork,
            embeddedLyrics = localTagEditorLyrics,
            saving = localTagEditorSaving,
            error = localTagEditorError,
            onDismiss = {
                if (!localTagEditorSaving) {
                    localTagEditorTarget = null
                    localTagEditorError = null
                    localTagEditorLyrics = null
                    pendingLocalTagWrite = null
                }
            },
            onSave = { edits ->
                localTagEditorSaving = true
                localTagEditorError = null
                viewModel.saveLocalAudioTags(target.identityKey, edits) { result ->
                    handleTagWriteResult(
                        target = target,
                        edits = edits,
                        result = result,
                        allowPermissionRequest = true,
                        permissionLauncher = { sender ->
                            localTagWritePermissionLauncher.launch(
                                IntentSenderRequest.Builder(sender).build()
                            )
                        }
                    )
                }
            }
        )
    }

    if (addToPlaylistTracks.isNotEmpty()) {
        AddTracksToPlaylistDialog(
            tracks = addToPlaylistTracks,
            playlists = state.playlists,
            onDismiss = { addToPlaylistTracks = emptyList() },
            onAdd = { playlistId ->
                viewModel.addTracksToPlaylist(playlistId, addToPlaylistTracks)
                addToPlaylistTracks = emptyList()
                selectedKeys = emptySet()
            },
            onCreate = { name ->
                viewModel.createPlaylistWithTracks(name, addToPlaylistTracks)
                addToPlaylistTracks = emptyList()
                selectedKeys = emptySet()
            }
        )
    }

    pendingDownloadDelete?.let { download ->
        AlertDialog(
            onDismissRequest = { pendingDownloadDelete = null },
            title = { Text(strings.deleteDownload) },
            text = { Text(download.title) },
            confirmButton = {
                TextButton(onClick = {
                    deleteOfflineDownloads(listOf(download))
                    selectedKeys = selectedKeys - "download:${download.id}"
                    pendingDownloadDelete = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDownloadDelete = null }) { Text(strings.cancel) }
            }
        )
    }

    if (confirmDelete) {
        val targetCount = when (category) {
            LibraryCategory.Playlists -> selectedPlaylists.size
            LibraryCategory.Offline -> selectedDownloads.size
            else -> selectedTracks.size
        }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(strings.check) },
            text = { Text("${category.libraryLabel(strings)} · $targetCount") },
            confirmButton = {
                TextButton(onClick = {
                    when (category) {
                        LibraryCategory.Playlists -> viewModel.deletePlaylists(selectedPlaylists.map { it.id })
                        LibraryCategory.Offline -> deleteOfflineDownloads(selectedDownloads)
                        else -> viewModel.removeFavorites(selectedTracks)
                    }
                    selectedKeys = emptySet()
                    confirmDelete = false
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LevyraPlaylistDetailScreen(
    viewModel: LevyraViewModel,
    state: LevyraUiState,
    onOpenYoutubeMusic: () -> Unit = {}
) {
    val playlist = state.openPlaylist ?: return
    val strings = LocalLevyraStrings.current
    val syncLinks by viewModel.playlistSync.links.collectAsStateWithLifecycle()
    val syncingIds by viewModel.playlistSync.syncing.collectAsStateWithLifecycle()
    val syncLink = syncLinks[playlist.id]
    val playlistProCopy = strings.playlistProCopy()
    var query by rememberSaveable(playlist.id) { mutableStateOf("") }
    var searchActive by rememberSaveable(playlist.id) { mutableStateOf(false) }
    var selectedKeys by rememberSaveable(playlist.id, stateSaver = playlistSelectionSaver) {
        mutableStateOf(emptySet<String>())
    }
    var selectionMode by rememberSaveable(playlist.id) { mutableStateOf(false) }
    var reorderMode by rememberSaveable(playlist.id) { mutableStateOf(false) }
    val trackSorts by viewModel.playlistTrackSorts.collectAsStateWithLifecycle()
    val trackSort = PlaylistTrackSort.fromStorage(trackSorts[playlist.id])
    val localMode = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalMode.current
    val localTrackIds = remember(state.localLibrary.catalog.songs) {
        state.localLibrary.catalog.songs.mapTo(HashSet()) { it.id }
    }
    fun playlistVisibleItems(source: Playlist): List<PlaylistItem> =
        if (!localMode) {
            source.items()
        } else {
            com.luc4n3x.levyra.data.locallibrary.localModePlaylistItems(source.items()) { track ->
                com.luc4n3x.levyra.data.locallibrary.isLocalModePlayableTrack(
                    track = track,
                    downloadedTrackIds = state.downloadedTrackIds,
                    localTrackIds = localTrackIds
                )
            }
        }
    var orderedItems by remember(playlist.id, localMode) { mutableStateOf(playlistVisibleItems(playlist)) }
    val orderedTracks = remember(orderedItems) { orderedItems.mapNotNull { (it as? PlaylistItem.Song)?.track } }
    val albumCopy = strings.playlistAlbumCopy()
    var renameDialog by remember { mutableStateOf(false) }
    var tagEditorOpen by remember(playlist.id) { mutableStateOf(false) }
    var itemsToRemove by remember(playlist.id) { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var addTracksDialog by remember { mutableStateOf(false) }
    var changeMatchTrack by remember(playlist.id) { mutableStateOf<Track?>(null) }
    var coverSource by remember(playlist.id) { mutableStateOf<android.net.Uri?>(null) }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) coverSource = uri
    }
    val playlistListState = rememberLazyListState()
    val haptics = LocalLevyraHaptics.current
    var draggedEntryKey by remember(playlist.id) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(playlist.id) { mutableStateOf(0f) }

    PlaylistDragFrameLoop(
        activeEntryKey = draggedEntryKey,
        listState = playlistListState,
        snapshotProvider = {
            draggedEntryKey?.let { entryKey ->
                PlaylistDragSnapshot(entryKey, orderedItems.map { it.key }, dragOffsetY)
            }
        },
        actions = PlaylistDragFrameActions(
            onMove = { fromIndex, toIndex, offsetAdjustment ->
                orderedItems = orderedItems.move(fromIndex, toIndex)
                dragOffsetY += offsetAdjustment
                haptics.perform(LevyraHapticAction.Reorder)
            },
            onScrollConsumed = { consumedScroll ->
                dragOffsetY += consumedScroll
            }
        )
    )

    LaunchedEffect(playlist, reorderMode, localMode, state.downloadedTrackIds, localTrackIds) {
        if (!reorderMode) {
            orderedItems = playlistVisibleItems(playlist)
            draggedEntryKey = null
            dragOffsetY = 0f
        }
    }

    val sortedItems = remember(orderedItems, trackSort, reorderMode) {
        if (reorderMode) orderedItems else sortPlaylistItems(orderedItems, trackSort)
    }
    val playInDisplayOrder: (List<PlaylistItem>) -> List<PlaylistItem> = remember(trackSort) {
        { items -> sortPlaylistItems(items, trackSort) }
    }
    val searchIndex = remember(orderedItems) { buildPlaylistItemSearchIndex(orderedItems) }
    val visibleItems = remember(sortedItems, query, searchIndex) {
        filterPlaylistItems(sortedItems, query, searchIndex)
    }
    val selectedItems = remember(sortedItems, selectedKeys) {
        selectedPlaylistItems(sortedItems, selectedKeys)
    }
    val selectedTracks = remember(selectedItems) {
        selectedItems.flatMap { it.playableTracks() }.distinctBy { it.id }
    }
    val playableTracks = remember(orderedItems) {
        orderedItems.flatMap { it.playableTracks() }.distinctBy { it.id }
    }
    val selectionActive = selectionMode

    LaunchedEffect(orderedItems) {
        val available = selectAllPlaylistItemKeys(orderedItems)
        selectedKeys = selectedKeys.intersect(available)
    }

    val closeOrExitMode: () -> Unit = {
        if (selectionMode) {
            selectedKeys = clearPlaylistTrackSelection()
            selectionMode = false
        } else if (reorderMode) {
            reorderMode = false
            orderedItems = playlist.items()
        } else if (searchActive) {
            query = ""
            searchActive = false
        } else {
            viewModel.closePlaylist()
        }
    }

    BackHandler { closeOrExitMode() }

    val heroArtworkUrl = remember(playlist.coverMode, playlist.coverUrl, playlist.tracks) {
        playlistHeroArtworkUrl(playlist)
    }
    val paletteKey = remember(playlist.id, heroArtworkUrl) {
        if (heroArtworkUrl.isBlank()) {
            ""
        } else {
            ArtworkPaletteCache.key(
                trackId = "user-playlist:${playlist.id}",
                thumbnailUrl = heroArtworkUrl,
                largeThumbnailUrl = heroArtworkUrl
            )
        }
    }
    val fallbackPalette = remember {
        ArtworkPalette(AlbumNeutralPaletteStart.toArgb(), AlbumNeutralPaletteEnd.toArgb())
    }
    val palette by rememberArtworkPalette(paletteKey, heroArtworkUrl, fallbackPalette)
    val lightTheme = LevyraActivePalette.isLight
    val targetColors = remember(palette, lightTheme, LevyraActivePalette) {
        immersiveMediaColors(Color(palette.start), Color(palette.end), lightTheme)
    }
    val colors = animatedImmersiveMediaColors(targetColors, animated = state.animationsEnabled, labelPrefix = "user-playlist")
    val totalDurationMs = remember(orderedItems) {
        orderedItems.sumOf { item -> item.playableTracks().sumOf { it.durationMs.coerceAtLeast(0L) } }
    }
    val heroMetadata = remember(playlist.size, playlist.albumCount, totalDurationMs, strings) {
        listOf(
            if (playlist.size > 0 || playlist.albumCount == 0) strings.formatTrackCount(playlist.size) else "",
            if (playlist.albumCount > 0) albumCopy.albumCount(playlist.albumCount) else "",
            if (totalDurationMs > 0L) strings.formatLibraryDuration(totalDurationMs) else ""
        )
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.base)
            .windowInsetsPadding(LevyraHorizontalSafeInsets)
    ) {
        val wide = resolvePlayerPane(maxWidth.value, maxHeight.value) == LevyraPlayerPane.SideBySide
        val topBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
        val heroHeight = immersiveHeroHeight(wide, maxWidth, maxHeight, topBarHeight)
        val gutter = immersiveMediaGutter(maxWidth)
        val collapseThreshold = with(LocalDensity.current) { (heroHeight - topBarHeight).coerceAtLeast(0.dp).toPx() }
        val heroScroll = rememberImmersiveHeroScroll(playlistListState)
        val collapsedState = remember(playlistListState, collapseThreshold) {
            derivedStateOf {
                reorderMode ||
                    playlistListState.firstVisibleItemIndex > 0 ||
                    playlistListState.firstVisibleItemScrollOffset > collapseThreshold
            }
        }
        val playlistGlass = com.luc4n3x.levyra.ui.rememberTopBlurGlass()

        Box(modifier = Modifier.fillMaxSize().glassBackdropSource(playlistGlass)) {
            ArtworkBackdropWash(
                artworkUrl = heroArtworkUrl,
                tint = colors.fieldTop,
                base = colors.base,
                modifier = Modifier.fillMaxSize()
            )
            LazyColumn(
                state = playlistListState,
                modifier = Modifier.fillMaxSize().then(if (searchActive) Modifier.imePadding() else Modifier),
                contentPadding = PaddingValues(
                    bottom = if (selectionActive) 220.dp else levyraTabContentBottomPadding(state.currentTrack != null)
                )
            ) {
                with(listEntrance(this, playlistListState, placement = true)) {
                if (reorderMode) {
                    item(key = "playlist-detail-reorder-hint") {
                        Text(
                            text = strings.dragToReorder,
                            color = colors.contentMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = gutter, end = gutter, top = topBarHeight + 8.dp, bottom = 12.dp)
                        )
                    }
                } else {
                    item(key = "playlist-detail-header", contentType = "playlist-detail-hero") {
                        ImmersiveMediaHero(
                            title = playlist.name,
                            overline = strings.speedDialCopy().playlist,
                            subtitle = "",
                            metadata = heroMetadata,
                            colors = colors,
                            wide = wide,
                            viewportWidth = this@BoxWithConstraints.maxWidth,
                            viewportHeight = this@BoxWithConstraints.maxHeight,
                            topBarHeight = topBarHeight,
                            onSubtitleClick = null,
                            scroll = heroScroll,
                            actions = {
                                ImmersiveMediaActionRow(
                                    primary = ImmersiveMediaPrimaryAction(
                                        enabled = playableTracks.isNotEmpty(),
                                        label = strings.play,
                                        contentDescription = strings.playAll,
                                        icon = Icons.Rounded.PlayArrow,
                                        onClick = { viewModel.playPlaylistItems(playlist.id, arrangeItems = playInDisplayOrder) }
                                    ),
                                    shuffleLabel = strings.shuffle,
                                    downloadLabel = strings.downloadPlaylist,
                                    colors = colors,
                                    shuffleEnabled = playableTracks.size > 1,
                                    downloadEnabled = playableTracks.isNotEmpty(),
                                    onShuffle = { viewModel.playPlaylistItems(playlist.id, shuffle = true) },
                                    onDownload = { viewModel.exportTracks(playableTracks, strings.offline) }
                                )
                            },
                            artwork = {
                                PlaylistCoverArt(
                                    coverMode = playlist.coverMode,
                                    coverUrl = playlist.coverUrl,
                                    tracks = playlist.tracks,
                                    contentDescription = playlist.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        )
                    }
                    if (syncLink != null) {
                        item(key = "playlist-detail-sync") {
                            PlaylistSyncStatusChip(
                                link = syncLink,
                                syncing = playlist.id in syncingIds,
                                contentColor = colors.content,
                                onClick = { viewModel.playlistSync.open(playlist) },
                                modifier = Modifier.padding(start = gutter, end = gutter, bottom = 8.dp)
                            )
                        }
                    }
                    if (playlist.tags.isNotEmpty()) {
                        item(key = "playlist-detail-organization") {
                            PlaylistTagsLine(
                                playlist = playlist,
                                contentColor = colors.content,
                                onEditTags = { tagEditorOpen = true },
                                modifier = Modifier.padding(start = gutter, end = gutter, bottom = 8.dp)
                            )
                        }
                    }
                    item(key = "playlist-detail-search") {
                        AnimatedVisibility(visible = searchActive, enter = fadeIn(), exit = fadeOut()) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = gutter, end = gutter, bottom = 8.dp),
                                singleLine = true,
                                shape = RoundedCornerShape(LevyraCardDesign.EditorialCorner),
                                placeholder = { Text(strings.searchPlaceholder) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = if (query.isNotBlank()) {
                                    { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = strings.clear) } }
                                } else null
                            )
                        }
                    }
                    if (orderedItems.size > 1) {
                        item(key = "playlist-detail-sort") {
                            PlaylistTrackSortControl(
                                sort = trackSort,
                                colors = colors,
                                onSort = { viewModel.setPlaylistTrackSort(playlist.id, it.storageValue) },
                                modifier = Modifier.padding(start = gutter, end = gutter, bottom = 8.dp)
                            )
                        }
                    }
                }

                val rowPadding = Modifier.padding(horizontal = gutter - LevyraCardDesign.RowHorizontalPadding)
                if (orderedItems.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = gutter)) {
                            LibraryEmpty(Icons.AutoMirrored.Rounded.QueueMusic, strings.playlistEmpty)
                        }
                    }
                } else if (reorderMode) {
                    items(orderedItems, key = { "reorder-${it.key}" }, contentType = { "LevyraLibraryScreen-orderedItems" }) { item ->
                        val entryKey = item.key
                        val index = orderedItems.indexOfFirst { it.key == entryKey }
                        if (index < 0) return@items
                        val isDragging = draggedEntryKey == entryKey
                        val presentation = playlistItemReorderPresentation(item, albumCopy.albumLabel)
                        PlaylistReorderRow(
                            dragKey = entryKey,
                            artworkUrl = presentation.artworkUrl,
                            title = presentation.title,
                            subtitle = presentation.subtitle,
                            state = PlaylistReorderRowState(
                                index = index,
                                count = orderedItems.size,
                                isDragging = isDragging,
                                dragOffsetY = if (isDragging) dragOffsetY else 0f
                            ),
                            actions = PlaylistReorderRowActions(
                                onMoveUp = {
                                    if (index > 0) {
                                        orderedItems = orderedItems.move(index, index - 1)
                                        haptics.perform(LevyraHapticAction.Reorder)
                                    }
                                },
                                onMoveDown = {
                                    if (index in 0 until orderedItems.lastIndex) {
                                        orderedItems = orderedItems.move(index, index + 1)
                                        haptics.perform(LevyraHapticAction.Reorder)
                                    }
                                },
                                onDragStart = {
                                    draggedEntryKey = entryKey
                                    dragOffsetY = 0f
                                },
                                onDrag = drag@{ deltaY ->
                                    if (draggedEntryKey != entryKey) return@drag
                                    dragOffsetY += deltaY
                                },
                                onDragEnd = {
                                    draggedEntryKey = null
                                    dragOffsetY = 0f
                                }
                            ),
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = gutter, vertical = 4.dp)
                        )
                    }
                } else if (visibleItems.isEmpty()) {
                    item(key = "playlist-search-empty") {
                        Box(modifier = Modifier.padding(horizontal = gutter)) {
                            LibraryEmpty(Icons.Rounded.Search, playlistProCopy.noSearchResults)
                        }
                    }
                } else {
                    items(visibleItems, key = { "playlist-item-${it.key}" }, contentType = { "LevyraLibraryScreen-visibleItems" }) { item ->
                        val key = item.key
                        val toggleSelection = { selectedKeys = togglePlaylistTrackSelection(selectedKeys, key) }
                        val startSelection = {
                            selectionMode = true
                            selectedKeys = togglePlaylistTrackSelection(selectedKeys, key)
                        }
                        when (item) {
                            is PlaylistItem.Song -> {
                                val track = item.track
                                LibraryTrackRow(
                                    track = track,
                                    selected = key in selectedKeys,
                                    selectionActive = selectionActive,
                                    isCurrent = track.id == state.currentTrack?.id,
                                    isPlaying = state.isPlaying && track.id == state.currentTrack?.id,
                                    isFavorite = track.id in state.favoriteIds,
                                    isDownloaded = libraryDownloadForTrack(track, state.downloads) != null,
                                    downloadProgress = downloadProgressFor(track, state),
                                    onClick = {
                                        if (selectionActive) toggleSelection()
                                        else viewModel.playPlaylistItems(playlist.id, key, arrangeItems = playInDisplayOrder)
                                    },
                                    onLongClick = startSelection,
                                    onFavorite = { viewModel.toggleFavorite(track) },
                                    onDownload = { viewModel.exportTrack(track) },
                                    onRemoveFromPlaylist = { itemsToRemove = listOf(item) },
                                    onChangeMatch = { changeMatchTrack = track },
                                    modifier = Modifier.animateItem().then(rowPadding)
                                )
                            }
                            is PlaylistItem.Album -> {
                                val entry = item.entry
                                val currentId = state.currentTrack?.id
                                val containsCurrent = remember(entry, currentId) {
                                    currentId != null && entry.tracks.any { it.id == currentId }
                                }
                                PlaylistAlbumRow(
                                    entry = entry,
                                    selected = key in selectedKeys,
                                    selectionActive = selectionActive,
                                    isCurrent = containsCurrent,
                                    isPlaying = containsCurrent && state.isPlaying,
                                    actions = PlaylistAlbumRowActions(
                                        onPlay = { viewModel.playPlaylistItems(playlist.id, key, arrangeItems = playInDisplayOrder) },
                                        onOpenAlbum = if (localMode) null else { { viewModel.openPlaylistAlbum(entry) } },
                                        onLongClick = startSelection,
                                        onPlayNext = { viewModel.playTracksNext(entry.tracks) },
                                        onAddToQueue = { viewModel.addTracksToQueue(entry.tracks) },
                                        onRemove = { itemsToRemove = listOf(item) }
                                    ),
                                    onSelectionToggle = toggleSelection,
                                    modifier = Modifier.animateItem().then(rowPadding)
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        if (!reorderMode) {
            val scrollbarLabels = remember(visibleItems, trackSort) { playlistScrollbarLabels(visibleItems, trackSort) }
            LevyraExpressiveScrollbar(
                state = playlistListState,
                label = { key -> scrollbarLabels[key] },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (searchActive) Modifier.imePadding() else Modifier)
                    .padding(
                        top = topBarHeight,
                        bottom = if (selectionActive) 220.dp else levyraTabContentBottomPadding(state.currentTrack != null)
                    )
            )
        }

        ImmersiveMediaTopBar(
            title = playlist.name,
            colors = colors,
            collapsedState = collapsedState,
            height = topBarHeight,
            animated = state.animationsEnabled,
            backLabel = strings.back,
            onBack = closeOrExitMode,
            heroScroll = heroScroll.takeIf { !reorderMode },
            glass = playlistGlass,
            artworkUrl = heroArtworkUrl,
            actions = {
                PlaylistDetailTopActions(
                    playlist = playlist,
                    reorderMode = reorderMode,
                    searchActive = searchActive,
                    menuBackground = colors.fieldTop,
                    onToggleSearch = {
                        searchActive = !searchActive
                        if (!searchActive) query = ""
                    },
                    onSaveOrder = {
                        viewModel.reorderPlaylistItems(playlist.id, mergeVisiblePlaylistOrder(playlist.items(), orderedItems))
                        reorderMode = false
                    },
                    onRename = { renameDialog = true },
                    onReorder = {
                        reorderMode = !reorderMode
                        if (trackSort != PlaylistTrackSort.Custom) {
                            viewModel.setPlaylistTrackSort(playlist.id, PlaylistTrackSort.Custom.storageValue)
                        }
                        orderedItems = playlist.items()
                        selectedKeys = emptySet()
                        selectionMode = false
                        searchActive = false
                        query = ""
                    },
                    onChangeCover = {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onResetCover = { viewModel.resetPlaylistCover(playlist.id) },
                    onOpenStudio = { viewModel.openPlaylistStudio(playlist.id) },
                    onEditTags = { tagEditorOpen = true },
                    onToggleHidden = { viewModel.setPlaylistHidden(playlist.id, !playlist.hidden) },
                    isPinnedToHome = SpeedDial.playlistKey(playlist.id)?.let { key -> state.speedDialPins.any { it.key == key } } == true,
                    onTogglePinToHome = { viewModel.toggleSpeedDialPlaylist(playlist) },
                    onLikeAll = { viewModel.likeAllTracks(playlist.tracks) },
                    onSelectAll = {
                        searchActive = false
                        query = ""
                        selectionMode = true
                        selectedKeys = selectAllPlaylistItemKeys(orderedItems)
                    },
                    onExport = { viewModel.playlistExport.open(playlist) },
                    onSyncYoutubeMusic = { viewModel.playlistSync.open(playlist) }
                )
            }
        )

        if (selectionActive) {
            LibrarySelectionBar(
                count = selectedKeys.size,
                canOperateTracks = selectedTracks.isNotEmpty(),
                canDelete = selectedItems.isNotEmpty(),
                onClear = {
                    selectedKeys = clearPlaylistTrackSelection()
                    selectionMode = false
                },
                onPlay = {
                    viewModel.playTracksNext(selectedTracks)
                    selectedKeys = clearPlaylistTrackSelection()
                    selectionMode = false
                },
                onQueue = {
                    viewModel.addTracksToQueue(selectedTracks)
                    selectedKeys = clearPlaylistTrackSelection()
                    selectionMode = false
                },
                onDownload = {
                    viewModel.exportTracks(selectedTracks, strings.offline)
                    selectedKeys = clearPlaylistTrackSelection()
                    selectionMode = false
                },
                onAddToPlaylist = { addTracksDialog = true },
                onDelete = { itemsToRemove = selectedItems },
                deleteLabel = strings.remove,
                onSelectAll = { selectedKeys = selectedKeys + selectAllPlaylistItemKeys(visibleItems) },
                allSelected = areAllPlaylistItemsSelected(visibleItems, selectedKeys),
                primaryLabel = strings.playNext,
                canPlayTracks = selectedTracks.isNotEmpty() && (!state.jam.isActive || state.jam.isHost),
                canQueueTracks = selectedTracks.isNotEmpty() && (
                    !state.jam.isActive ||
                        state.jam.canAddTracks && (selectedTracks.size == 1 || state.jam.supportsBatchAddTracks)
                    ),
                onFavorite = {
                    viewModel.likeAllTracks(selectedTracks)
                    selectedKeys = clearPlaylistTrackSelection()
                    selectionMode = false
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = if (state.currentTrack != null) 82.dp else 12.dp)
            )
        } else if (state.currentTrack != null) {
            LibraryNowPlayingDock(
                track = state.currentTrack,
                isPlaying = state.isPlaying,
                isResolving = state.isResolving,
                progress = seekbarProgressFraction(state.positionMs, state.durationMs),
                animated = state.animationsEnabled,
                onToggle = viewModel::togglePlay,
                onOpen = viewModel::openPlayerScreen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
            )
        }
    }

    val exportState by viewModel.playlistExport.state.collectAsStateWithLifecycle()
    if (exportState.visible && exportState.playlistId == playlist.id) {
        PlaylistExportSheet(viewModel.playlistExport, exportState)
    }
    val syncSheet by viewModel.playlistSync.sheet.collectAsStateWithLifecycle()
    if (syncSheet.visible && syncSheet.playlistId == playlist.id) {
        PlaylistSyncSheet(
            controller = viewModel.playlistSync,
            state = syncSheet,
            link = syncLink,
            syncing = playlist.id in syncingIds,
            onSignIn = {
                viewModel.playlistSync.dismiss()
                onOpenYoutubeMusic()
            }
        )
    }

    changeMatchTrack?.let { target ->
        DisposableEffect(Unit) {
            onDispose { viewModel.cancelPlaylistReplacementSearch() }
        }
        com.luc4n3x.levyra.ui.playlistimport.PlaylistChangeMatchSheet(
            track = target,
            onSearch = { query, origin, onResult -> viewModel.searchPlaylistReplacements(target, query, origin, onResult) },
            onReplace = { replacement ->
                viewModel.replacePlaylistTrack(playlist.id, target, replacement)
                changeMatchTrack = null
            },
            onDismiss = { changeMatchTrack = null }
        )
    }

    if (tagEditorOpen) {
        val assignedTagIds = remember(playlist.tags) { playlist.tags.mapTo(hashSetOf()) { it.id } }
        PlaylistTagEditorDialog(
            assignedTagIds = assignedTagIds,
            tags = state.playlistTags,
            onDismiss = { tagEditorOpen = false },
            onToggleTag = { tagId ->
                val next = if (tagId in assignedTagIds) {
                    playlist.tags.map { it.id }.filterNot { it == tagId }
                } else {
                    playlist.tags.map { it.id } + tagId
                }
                viewModel.setPlaylistTags(playlist.id, next)
            },
            onCreateTag = { name -> viewModel.createPlaylistTag(name, playlist.id) },
            onRenameTag = { tagId, name -> viewModel.renamePlaylistTag(tagId, name) },
            onDeleteTag = { tagId -> viewModel.deletePlaylistTag(tagId) }
        )
    }

    if (renameDialog) {
        LibraryNameDialog(
            title = strings.playlistName,
            initialValue = playlist.name,
            confirmLabel = strings.save,
            onDismiss = { renameDialog = false },
            onConfirm = { name ->
                viewModel.renamePlaylist(playlist.id, name)
                renameDialog = false
            }
        )
    }

    if (addTracksDialog && selectedTracks.isNotEmpty()) {
        AddTracksToPlaylistDialog(
            tracks = selectedTracks,
            playlists = state.playlists,
            onDismiss = { addTracksDialog = false },
            onAdd = { playlistId ->
                viewModel.addTracksToPlaylist(playlistId, selectedTracks)
                selectedKeys = clearPlaylistTrackSelection()
                selectionMode = false
                addTracksDialog = false
            },
            onCreate = { name ->
                viewModel.createPlaylistWithTracks(name, selectedTracks)
                selectedKeys = clearPlaylistTrackSelection()
                selectionMode = false
                addTracksDialog = false
            }
        )
    }

    if (itemsToRemove.isNotEmpty()) {
        val removedAlbums = itemsToRemove.count { it is PlaylistItem.Album }
        val removedSongs = itemsToRemove.size - removedAlbums
        AlertDialog(
            onDismissRequest = { itemsToRemove = emptyList() },
            title = { Text(if (removedSongs == 0) albumCopy.removeAlbum else strings.removeFromPlaylist) },
            text = {
                Text(
                    listOf(
                        if (removedSongs > 0) strings.formatTrackCount(removedSongs) else "",
                        if (removedAlbums > 0) albumCopy.albumCount(removedAlbums) else ""
                    ).filter(String::isNotBlank).joinToString(" · ")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removePlaylistItems(playlist.id, itemsToRemove)
                    selectedKeys = clearPlaylistTrackSelection()
                    selectionMode = false
                    itemsToRemove = emptyList()
                }) { Text(strings.remove) }
            },
            dismissButton = {
                TextButton(onClick = { itemsToRemove = emptyList() }) { Text(strings.cancel) }
            }
        )
    }

    coverSource?.let { source ->
        PlaylistCoverCropDialog(
            source = source,
            onDismiss = { coverSource = null },
            onConfirm = { crop ->
                viewModel.setPlaylistCover(playlist.id, source, crop)
                coverSource = null
            }
        )
    }
}

private data class PlaylistItemReorderPresentation(
    val artworkUrl: String,
    val title: String,
    val subtitle: String
)

private fun playlistItemReorderPresentation(item: PlaylistItem, albumLabel: String): PlaylistItemReorderPresentation =
    when (item) {
        is PlaylistItem.Song -> PlaylistItemReorderPresentation(
            artworkUrl = item.track.largeThumbnailUrl.ifBlank { item.track.thumbnailUrl },
            title = item.track.title,
            subtitle = item.track.artist
        )
        is PlaylistItem.Album -> PlaylistItemReorderPresentation(
            artworkUrl = item.entry.artworkUrl,
            title = item.entry.album.title,
            subtitle = listOf(albumLabel, item.entry.album.artist).filter(String::isNotBlank).joinToString(" · ")
        )
    }

private val STORY_POST_ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

private const val LibraryHaloStrength = 0.5f

internal fun mergeVisiblePlaylistOrder(original: List<PlaylistItem>, reorderedVisible: List<PlaylistItem>): List<PlaylistItem> {
    val visibleKeys = reorderedVisible.mapTo(HashSet()) { it.key }
    val originalByKey = original.associateBy { it.key }
    val reordered = reorderedVisible.iterator()
    return original.map { item ->
        if (item.key in visibleKeys && reordered.hasNext()) reordered.next().let { originalByKey[it.key] ?: it } else item
    }
}
