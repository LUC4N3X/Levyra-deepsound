package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luc4n3x.levyra.desktop.app.util.Format
import com.luc4n3x.levyra.desktop.core.localmusic.LocalAlbum
import com.luc4n3x.levyra.desktop.core.localmusic.LocalFolderNode
import com.luc4n3x.levyra.desktop.core.localmusic.LocalFolderTree
import com.luc4n3x.levyra.desktop.core.localmusic.LocalLibraryIndex
import com.luc4n3x.levyra.desktop.core.localmusic.LocalTrack
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings

internal enum class LocalMusicTab {
    TRACKS,
    ALBUMS,
    ARTISTS,
    FOLDERS
}

@Stable
internal class LocalMusicNavigator(private val listState: LazyListState) {
    var tab by mutableStateOf(LocalMusicTab.TRACKS)
        private set
    var openKey by mutableStateOf("")
        private set
    private val parentPositions = HashMap<String, Pair<Int, Int>>()

    fun select(tab: LocalMusicTab) {
        this.tab = tab
        openKey = ""
        parentPositions.clear()
    }

    fun open(key: String) {
        parentPositions[openKey] = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        openKey = key
        listState.requestScrollToItem(0)
    }

    fun openFromSearch(key: String) {
        parentPositions.clear()
        openKey = key
        listState.requestScrollToItem(0)
    }

    fun back(parentKey: String?) {
        openKey = parentKey.orEmpty()
        val (index, offset) = parentPositions.remove(openKey) ?: (0 to 0)
        listState.requestScrollToItem(index, offset)
    }
}

internal class LocalOpenCollection(
    val title: String,
    val subtitle: String,
    val parentKey: String? = null,
    val tracks: () -> List<LocalTrack>
)

internal fun LocalLibraryIndex.openCollection(
    tab: LocalMusicTab,
    key: String,
    shared: SharedStrings
): LocalOpenCollection? = when (tab) {
    LocalMusicTab.TRACKS -> null
    LocalMusicTab.ALBUMS -> albums.firstOrNull { it.key == key }?.let { album ->
        LocalOpenCollection(album.title, album.summary(shared)) { albumTracks(key) }
    }
    LocalMusicTab.ARTISTS -> artists.firstOrNull { it.key == key }?.let { artist ->
        LocalOpenCollection(artist.name, shared.formatTrackCount(artist.trackCount)) { artistTracks(key) }
    }
    LocalMusicTab.FOLDERS -> folderTree.node(key)?.let { folder ->
        LocalOpenCollection(
            title = folder.name,
            subtitle = "${folder.path} · ${folder.summary(shared)}",
            parentKey = folder.parentKey?.takeIf { it != folderTree.onlyRoot?.key }
        ) { folder.tracks }
    }
}

internal val LocalFolderTree.onlyRoot: LocalFolderNode?
    get() = roots.singleOrNull()

internal fun LocalAlbum.summary(shared: SharedStrings): String =
    listOf(albumArtist, shared.formatTrackCount(trackCount), Format.duration(durationMs))
        .filter(String::isNotBlank)
        .joinToString(" · ")

internal fun LocalFolderNode.summary(shared: SharedStrings): String =
    "${shared.formatTrackCount(tracks.size)} · ${Format.duration(durationMs)}"
