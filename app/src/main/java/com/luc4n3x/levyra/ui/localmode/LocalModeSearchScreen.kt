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
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val gutter = localModeHorizontalGutter()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(LocalSearchFilter.All.name) }
    val filter = LocalSearchFilter.entries.firstOrNull { it.name == filterName } ?: LocalSearchFilter.All
    var detailType by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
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
            val localIds = catalog.songs.mapTo(HashSet()) { it.id }
            val localPlaylists = filterLocalModePlaylists(
                playlists = state.playlists.filterNot { it.hidden },
                downloadedTrackIds = state.downloadedTrackIds,
                localTrackIds = localIds
            )
            if (clean.isEmpty()) {
                val recent = catalog.songs
                    .sortedByDescending { catalog.mediaByUri[it.streamUrl]?.dateAddedMs ?: 0L }
                    .take(10)
                LocalSearchSnapshot(
                    query = "",
                    recentlyAdded = recent,
                    allLocalPlaylists = localPlaylists
                )
            } else {
                val matchedSongs = catalog.songs.filterLocalTracks(clean, catalog.mediaByUri)
                val matchedAlbums = catalog.albums.filterLocalAlbums(clean, catalog.mediaByUri)
                val matchedArtists = catalog.artists.filterLocalArtists(clean, catalog.mediaByUri)
                val matchedPlaylists = localPlaylists.filter { playlist ->
                    playlist.name.contains(clean, ignoreCase = true) ||
                        playlist.tracks.any { track ->
                            track.title.contains(clean, ignoreCase = true) ||
                                track.artist.contains(clean, ignoreCase = true) ||
                                track.album.contains(clean, ignoreCase = true)
                        }
                }
                LocalSearchSnapshot(
                    query = clean,
                    songs = matchedSongs,
                    albums = matchedAlbums,
                    artists = matchedArtists,
                    playlists = matchedPlaylists,
                    allLocalPlaylists = localPlaylists
                )
            }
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
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = gutter)
        ) {
            LocalModeTopHeader(
                title = strings.search,
                subtitle = copy.formatTrackCount(catalog.totalCount),
                scanning = state.localLibrary.scanning,
                onOpenSettings = viewModel::openSettings
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = copy.searchPlaceholder,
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
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(48.dp)) {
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

            if (query.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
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
                    onSelect = { filterName = it.name }
                )
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (results.query.isBlank()) {
                    if (results.recentlyAdded.isNotEmpty()) {
                        item(key = "local-search-recent-label", contentType = "section-label") {
                            Text(
                                text = copy.recentlyAdded,
                                color = LevyraText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .padding(top = 6.dp, bottom = 2.dp)
                                    .semantics { heading() }
                            )
                        }
                        items(
                            items = results.recentlyAdded,
                            key = { "lm-recent-${it.streamUrl}" },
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
                                metadata = media?.localAudioSummary(),
                                onClick = { viewModel.playLocalTracks(results.recentlyAdded, track) },
                                onLongClick = { onTrackActions(track) },
                                onFavorite = { viewModel.toggleFavorite(track) },
                                onDownload = {},
                                onQueue = { viewModel.addToQueue(track) },
                                onAddToPlaylist = { addToPlaylistTarget = track },
                                onEditTags = media?.takeIf { it.isSafeTagEditorFormat() }?.let { { tagEditorTarget = it } }
                            )
                        }
                    } else {
                        item(key = "local-search-prompt", contentType = "empty") {
                            LibraryEmpty(Icons.Rounded.Search, copy.searchEmptyBody)
                        }
                    }
                } else {
                    val showSongs = (filter == LocalSearchFilter.All || filter == LocalSearchFilter.Songs) && results.songs.isNotEmpty()
                    val showAlbums = (filter == LocalSearchFilter.All || filter == LocalSearchFilter.Albums) && results.albums.isNotEmpty()
                    val showArtists = (filter == LocalSearchFilter.All || filter == LocalSearchFilter.Artists) && results.artists.isNotEmpty()
                    val showPlaylists = (filter == LocalSearchFilter.All || filter == LocalSearchFilter.Playlists) && results.playlists.isNotEmpty()
                    val hasAny = showSongs || showAlbums || showArtists || showPlaylists

                    if (!hasAny) {
                        item(key = "local-search-no-results", contentType = "empty") {
                            LibraryEmpty(Icons.Rounded.Search, copy.formatNoResults(results.query))
                        }
                    } else {
                        if (showSongs) {
                            item(key = "local-search-songs-heading", contentType = "section-label") {
                                Text(
                                    text = "${strings.songsPlain} · ${results.songs.size}",
                                    color = LevyraText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .semantics { heading() }
                                )
                            }
                            val visibleSongs = if (filter == LocalSearchFilter.All) results.songs.take(15) else results.songs
                            items(
                                items = visibleSongs,
                                key = { "lm-search-song-${it.streamUrl}" },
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
                                    metadata = media?.localAudioSummary(),
                                    onClick = { viewModel.playLocalTracks(results.songs, track) },
                                    onLongClick = { onTrackActions(track) },
                                    onFavorite = { viewModel.toggleFavorite(track) },
                                    onDownload = {},
                                    onQueue = { viewModel.addToQueue(track) },
                                    onAddToPlaylist = { addToPlaylistTarget = track },
                                    onEditTags = media?.takeIf { it.isSafeTagEditorFormat() }?.let { { tagEditorTarget = it } }
                                )
                            }
                        }

                        if (showAlbums) {
                            item(key = "local-search-albums-heading", contentType = "section-label") {
                                Text(
                                    text = "${strings.albumsPlain} · ${results.albums.size}",
                                    color = LevyraText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .semantics { heading() }
                                )
                            }
                            val albumRows = (if (filter == LocalSearchFilter.All) results.albums.take(6) else results.albums).chunked(2)
                            items(
                                items = albumRows,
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
                                            onClick = {
                                                keyboardController?.hide()
                                                openDetail(LocalModeDetailTarget.Album(album.key))
                                            },
                                            onPlay = {
                                                album.tracks.firstOrNull()?.let { viewModel.playLocalTracks(album.tracks, it) }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (showArtists) {
                            item(key = "local-search-artists-heading", contentType = "section-label") {
                                Text(
                                    text = "${strings.artists} · ${results.artists.size}",
                                    color = LevyraText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .semantics { heading() }
                                )
                            }
                            val visibleArtists = if (filter == LocalSearchFilter.All) results.artists.take(8) else results.artists
                            items(
                                items = visibleArtists,
                                key = { "lm-search-artist-${it.key}" },
                                contentType = { "local-artist" }
                            ) { artist ->
                                LocalModeArtistItemRow(
                                    artist = artist,
                                    onClick = {
                                        keyboardController?.hide()
                                        openDetail(LocalModeDetailTarget.Artist(artist.key))
                                    },
                                    onPlay = {
                                        artist.tracks.firstOrNull()?.let { viewModel.playLocalTracks(artist.tracks, it) }
                                    }
                                )
                            }
                        }

                        if (showPlaylists) {
                            item(key = "local-search-playlists-heading", contentType = "section-label") {
                                Text(
                                    text = "${strings.playlistsPlain} · ${results.playlists.size}",
                                    color = LevyraText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .semantics { heading() }
                                )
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
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.openPlaylist(playlist.id)
                                    },
                                    onLongClick = { viewModel.openPlaylist(playlist.id) },
                                    onPlay = { viewModel.playPlaylist(playlist.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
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
