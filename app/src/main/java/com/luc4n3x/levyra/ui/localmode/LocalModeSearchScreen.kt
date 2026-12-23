package com.luc4n3x.levyra.ui.localmode

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.ui.i18n.LocalModeCopy
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryCatalog
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalAlbumGroup
import com.luc4n3x.levyra.data.locallibrary.LocalArtistGroup
import com.luc4n3x.levyra.data.locallibrary.filterLocalModePlaylists
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.library.AddTracksToPlaylistDialog
import com.luc4n3x.levyra.ui.library.LibraryEmpty
import com.luc4n3x.levyra.ui.library.LibraryPlaylistRow
import com.luc4n3x.levyra.ui.library.LibraryTrackRow
import com.luc4n3x.levyra.ui.library.filterLocalAlbums
import com.luc4n3x.levyra.ui.library.filterLocalArtists
import com.luc4n3x.levyra.ui.library.filterLocalTracks
import com.luc4n3x.levyra.ui.library.localAudioSummary
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.PrismDesign
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class LocalSearchFilter { All, Songs, Albums, Artists, Playlists }

private data class LocalSearchSnapshot(
    val query: String = "",
    val songs: List<Track> = emptyList(),
    val albums: List<LocalAlbumGroup> = emptyList(),
    val artists: List<LocalArtistGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val recentlyAdded: List<Track> = emptyList(),
    val allLocalPlaylists: List<Playlist> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty()
}

@Composable
internal fun LocalModeSearchScreen(
    viewModel: LibraryViewModel,
    bottomPadding: Dp,
    backEnabled: Boolean,
    onTrackActions: (Track) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current

    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(LocalSearchFilter.All.name) }
    val filter = LocalSearchFilter.entries.firstOrNull { it.name == filterName } ?: LocalSearchFilter.All
    var detailType by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var addToPlaylistTarget by remember { mutableStateOf<Track?>(null) }
    var tagEditorTarget by remember { mutableStateOf<LocalMediaEntity?>(null) }

    val detailTarget = remember(detailType, detailKey) { LocalModeDetailTarget.of(detailType, detailKey) }
    val openDetail: (LocalModeDetailTarget?) -> Unit = { target ->
        detailType = target?.typeName
        detailKey = target?.key
    }

    BackHandler(enabled = backEnabled && detailTarget == null && query.isNotBlank()) {
        query = ""
    }

    val catalog = state.localLibrary.catalog
    val results by produceState(
        initialValue = LocalSearchSnapshot(),
        keys = arrayOf(query, catalog, state.playlists, state.downloadedTrackIds)
    ) {
        val clean = query.trim()
        if (clean.isNotEmpty()) delay(90L)
        value = withContext(Dispatchers.Default) {
            buildLocalSearchSnapshot(clean, catalog, state.playlists, state.downloadedTrackIds)
        }
    }

    if (detailTarget != null) {
        LocalModeDetailScreen(
            target = detailTarget,
            albums = catalog.albums,
            artists = catalog.artists,
            folderTree = catalog.folderTree,
            libraryFolderTree = catalog.folderTree,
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
        LocalSearchContent(
            query = query,
            onQueryChange = { query = it },
            filter = filter,
            onFilterChange = { filterName = it.name },
            results = results,
            bottomPadding = bottomPadding,
            scope = LocalSearchScope(
                viewModel = viewModel,
                state = state,
                onOpenDetail = { target ->
                    keyboardController?.hide()
                    openDetail(target)
                },
                onOpenPlaylist = { id ->
                    keyboardController?.hide()
                    viewModel.openPlaylist(id)
                },
                onAddToPlaylist = { addToPlaylistTarget = it },
                onEditTags = { tagEditorTarget = it },
                onTrackActions = onTrackActions
            )
        )
    }

    addToPlaylistTarget?.let { target ->
        AddTracksToPlaylistDialog(
            tracks = listOf(target),
            playlists = results.allLocalPlaylists,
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

private class LocalSearchScope(
    val viewModel: LibraryViewModel,
    val state: LevyraUiState,
    val onOpenDetail: (LocalModeDetailTarget) -> Unit,
    val onOpenPlaylist: (String) -> Unit,
    val onAddToPlaylist: (Track) -> Unit,
    val onEditTags: (LocalMediaEntity) -> Unit,
    val onTrackActions: (Track) -> Unit
)

private fun buildLocalSearchSnapshot(
    clean: String,
    catalog: LocalLibraryCatalog,
    playlists: List<Playlist>,
    downloadedTrackIds: Set<String>
): LocalSearchSnapshot {
    val localIds = catalog.songs.mapTo(HashSet()) { it.id }
    val localPlaylists = filterLocalModePlaylists(
        playlists = playlists.filterNot { it.hidden },
        downloadedTrackIds = downloadedTrackIds,
        localTrackIds = localIds
    )
    if (clean.isEmpty()) {
        val recent = catalog.songs
            .sortedByDescending { catalog.mediaByUri[it.streamUrl]?.dateAddedMs ?: 0L }
            .take(10)
        return LocalSearchSnapshot(query = "", recentlyAdded = recent, allLocalPlaylists = localPlaylists)
    }
    return LocalSearchSnapshot(
        query = clean,
        songs = catalog.songs.filterLocalTracks(clean, catalog.mediaByUri),
        albums = catalog.albums.filterLocalAlbums(clean, catalog.mediaByUri),
        artists = catalog.artists.filterLocalArtists(clean, catalog.mediaByUri),
        playlists = localPlaylists.filter { localSearchPlaylistMatches(it, clean) },
        allLocalPlaylists = localPlaylists
    )
}

private fun localSearchPlaylistMatches(playlist: Playlist, clean: String): Boolean =
    playlist.name.contains(clean, ignoreCase = true) ||
        playlist.tracks.any { track ->
            track.title.contains(clean, ignoreCase = true) ||
                track.artist.contains(clean, ignoreCase = true) ||
                track.album.contains(clean, ignoreCase = true)
        }

@Composable
private fun LocalSearchContent(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: LocalSearchFilter,
    onFilterChange: (LocalSearchFilter) -> Unit,
    results: LocalSearchSnapshot,
    bottomPadding: Dp,
    scope: LocalSearchScope
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val gutter = localModeHorizontalGutter()
    val library = scope.state.localLibrary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = gutter)
    ) {
        LocalModeTopHeader(
            title = strings.search,
            subtitle = copy.formatTrackCount(library.catalog.totalCount),
            scanning = library.scanning,
            onOpenSettings = scope.viewModel::openSettings
        )
        LocalSearchField(query = query, onQueryChange = onQueryChange, placeholder = copy.searchPlaceholder)
        if (query.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            LocalSearchFilterStrip(filter = filter, gutter = gutter, onSelect = onFilterChange)
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (results.query.isBlank()) {
                localSearchIdle(results, scope, copy)
            } else {
                localSearchResults(results, filter, scope, copy)
            }
        }
    }
}

@Composable
private fun LocalSearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String) {
    val strings = LocalLevyraStrings.current
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                color = LevyraMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = LevyraMuted)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.clear, tint = LevyraMuted)
                }
            }
        },
        shape = RoundedCornerShape(PrismDesign.controlCorner),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.85f),
            unfocusedContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.65f),
            focusedBorderColor = LevyraCyan.copy(alpha = 0.7f),
            unfocusedBorderColor = scheme.outlineVariant.copy(alpha = 0.25f),
            focusedTextColor = LevyraText,
            unfocusedTextColor = LevyraText
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                keyboardController?.hide()
                focusManager.clearFocus()
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    )
}

@Composable
private fun LocalSearchFilterStrip(filter: LocalSearchFilter, gutter: Dp, onSelect: (LocalSearchFilter) -> Unit) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    LocalModeFilterStrip(
        items = LocalSearchFilter.entries,
        selected = filter,
        labelOf = { item ->
            when (item) {
                LocalSearchFilter.All -> copy.allResults
                LocalSearchFilter.Songs -> strings.songsPlain
                LocalSearchFilter.Albums -> strings.albumsPlain
                LocalSearchFilter.Artists -> strings.artists
                LocalSearchFilter.Playlists -> strings.playlistsPlain
            }
        },
        keyOf = { "search-filter-${it.name}" },
        gutter = gutter,
        onSelect = onSelect
    )
}

@Composable
private fun LocalSearchHeading(text: String, top: Dp, bottom: Dp = 0.dp) {
    Text(
        text = text,
        color = LevyraText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .padding(top = top, bottom = bottom)
            .semantics { heading() }
    )
}

@Composable
private fun LocalSearchTrackRow(track: Track, queue: List<Track>, scope: LocalSearchScope) {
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
        isFavorite = track.id in state.favoriteIds,
        isDownloaded = true,
        downloadProgress = null,
        metadata = media?.localAudioSummary(),
        onClick = { scope.viewModel.playLocalTracks(queue, track) },
        onLongClick = { scope.onTrackActions(track) },
        onFavorite = { scope.viewModel.toggleFavorite(track) },
        onDownload = {},
        onQueue = { scope.viewModel.addToQueue(track) },
        onAddToPlaylist = { scope.onAddToPlaylist(track) },
        onEditTags = editable?.let { { scope.onEditTags(it) } }
    )
}

private fun LazyListScope.localSearchIdle(results: LocalSearchSnapshot, scope: LocalSearchScope, copy: LocalModeCopy) {
    if (results.recentlyAdded.isEmpty()) {
        item(key = "local-search-prompt", contentType = "empty") {
            LibraryEmpty(Icons.Rounded.Search, copy.searchEmptyBody)
        }
        return
    }
    item(key = "local-search-recent-label", contentType = "section-label") {
        LocalSearchHeading(copy.recentlyAdded, top = 6.dp, bottom = 2.dp)
    }
    items(
        items = results.recentlyAdded,
        key = { "lm-recent-${it.streamUrl}" },
        contentType = { "local-track" }
    ) { track ->
        LocalSearchTrackRow(track, results.recentlyAdded, scope)
    }
}

private fun LocalSearchFilter.includes(section: LocalSearchFilter): Boolean =
    this == LocalSearchFilter.All || this == section

private fun LazyListScope.localSearchResults(
    results: LocalSearchSnapshot,
    filter: LocalSearchFilter,
    scope: LocalSearchScope,
    copy: LocalModeCopy
) {
    val showSongs = filter.includes(LocalSearchFilter.Songs) && results.songs.isNotEmpty()
    val showAlbums = filter.includes(LocalSearchFilter.Albums) && results.albums.isNotEmpty()
    val showArtists = filter.includes(LocalSearchFilter.Artists) && results.artists.isNotEmpty()
    val showPlaylists = filter.includes(LocalSearchFilter.Playlists) && results.playlists.isNotEmpty()
    if (!(showSongs || showAlbums || showArtists || showPlaylists)) {
        item(key = "local-search-no-results", contentType = "empty") {
            LibraryEmpty(Icons.Rounded.Search, copy.formatNoResults(results.query))
        }
        return
    }
    val all = filter == LocalSearchFilter.All
    if (showSongs) localSearchSongs(results, all, scope)
    if (showAlbums) localSearchAlbums(results, all, scope)
    if (showArtists) localSearchArtists(results, all, scope)
    if (showPlaylists) localSearchPlaylists(results, scope)
}

private fun LazyListScope.localSearchSongs(results: LocalSearchSnapshot, all: Boolean, scope: LocalSearchScope) {
    item(key = "local-search-songs-heading", contentType = "section-label") {
        LocalSearchHeading("${LocalLevyraStrings.current.songsPlain} · ${results.songs.size}", top = 4.dp)
    }
    items(
        items = if (all) results.songs.take(15) else results.songs,
        key = { "lm-search-song-${it.streamUrl}" },
        contentType = { "local-track" }
    ) { track ->
        LocalSearchTrackRow(track, results.songs, scope)
    }
}

private fun LazyListScope.localSearchAlbums(results: LocalSearchSnapshot, all: Boolean, scope: LocalSearchScope) {
    item(key = "local-search-albums-heading", contentType = "section-label") {
        LocalSearchHeading("${LocalLevyraStrings.current.albumsPlain} · ${results.albums.size}", top = 10.dp)
    }
    items(
        items = (if (all) results.albums.take(6) else results.albums).chunked(2),
        key = { row -> "lm-search-album-row-${row.first().key}" },
        contentType = { "album-grid-row" }
    ) { pair ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            pair.forEach { album ->
                LocalModeAlbumTile(
                    album = album,
                    onClick = { scope.onOpenDetail(LocalModeDetailTarget.Album(album.key)) },
                    onPlay = { scope.viewModel.playLocalSearchGroup(album.tracks) },
                    modifier = Modifier.weight(1f)
                )
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

private fun LazyListScope.localSearchArtists(results: LocalSearchSnapshot, all: Boolean, scope: LocalSearchScope) {
    item(key = "local-search-artists-heading", contentType = "section-label") {
        LocalSearchHeading("${LocalLevyraStrings.current.artists} · ${results.artists.size}", top = 10.dp)
    }
    items(
        items = if (all) results.artists.take(8) else results.artists,
        key = { "lm-search-artist-${it.key}" },
        contentType = { "local-artist" }
    ) { artist ->
        LocalModeArtistItemRow(
            artist = artist,
            onClick = { scope.onOpenDetail(LocalModeDetailTarget.Artist(artist.key)) },
            onPlay = { scope.viewModel.playLocalSearchGroup(artist.tracks) }
        )
    }
}

private fun LazyListScope.localSearchPlaylists(results: LocalSearchSnapshot, scope: LocalSearchScope) {
    item(key = "local-search-playlists-heading", contentType = "section-label") {
        LocalSearchHeading("${LocalLevyraStrings.current.playlistsPlain} · ${results.playlists.size}", top = 10.dp)
    }
    items(
        items = results.playlists,
        key = { "lm-search-playlist-${it.id}" },
        contentType = { "local-playlist" }
    ) { playlist ->
        LibraryPlaylistRow(
            playlist = playlist,
            selected = false,
            selectionActive = false,
            onClick = { scope.onOpenPlaylist(playlist.id) },
            onLongClick = { scope.viewModel.openPlaylist(playlist.id) },
            onPlay = { scope.viewModel.playPlaylist(playlist.id) }
        )
    }
}

private fun LibraryViewModel.playLocalSearchGroup(tracks: List<Track>) {
    tracks.firstOrNull()?.let { playLocalTracks(tracks, it) }
}
