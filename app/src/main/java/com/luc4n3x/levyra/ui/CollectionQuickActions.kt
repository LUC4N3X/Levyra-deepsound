package com.luc4n3x.levyra.ui

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.PlaylistHit
import com.luc4n3x.levyra.domain.SpeedDial
import com.luc4n3x.levyra.domain.SpeedDialPin
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.catalogId
import com.luc4n3x.levyra.domain.homeCollectionKey
import com.luc4n3x.levyra.ui.components.LevyraCollectionActionSheet
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.homePlaylistCopy

internal sealed interface CollectionQuickTarget {
    data class Album(val album: AlbumHit) : CollectionQuickTarget
    data class Playlist(val playlist: PlaylistHit, val onHome: Boolean = false) : CollectionQuickTarget
    data class HomeCard(val card: PlaylistHit, val open: () -> Unit) : CollectionQuickTarget
}

internal class CollectionQuickActions(private val show: (CollectionQuickTarget) -> Unit) {
    fun album(album: AlbumHit): () -> Unit = { show(CollectionQuickTarget.Album(album)) }
    fun playlist(playlist: PlaylistHit): () -> Unit = { show(CollectionQuickTarget.Playlist(playlist)) }
    fun homePlaylist(playlist: PlaylistHit): () -> Unit = { show(CollectionQuickTarget.Playlist(playlist, onHome = true)) }
    fun homeCard(card: PlaylistHit, open: () -> Unit): () -> Unit = { show(CollectionQuickTarget.HomeCard(card, open)) }
    fun homeCollection(id: String, title: String, tracks: List<Track>, open: (String) -> Unit): () -> Unit =
        homeCard(PlaylistHit(title, "", tracks.firstOrNull()?.thumbnailUrl.orEmpty(), playlistId = homeCollectionKey(id))) { open(id) }
}

internal val LocalCollectionQuickActions = staticCompositionLocalOf<CollectionQuickActions?> { null }

internal class CollectionQuickHandlers(
    val openAlbum: (AlbumHit) -> Unit,
    val downloadAlbum: (AlbumHit) -> Unit,
    val togglePinAlbum: (AlbumHit) -> Unit,
    val openPlaylist: (PlaylistHit) -> Unit,
    val playPlaylist: (PlaylistHit) -> Unit,
    val downloadPlaylist: (PlaylistHit) -> Unit,
    val hidePlaylistFromHome: (PlaylistHit) -> Unit
)

@Composable
internal fun CollectionQuickActionSheet(
    target: CollectionQuickTarget,
    handlers: CollectionQuickHandlers,
    speedDialPins: List<SpeedDialPin>,
    animationsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    when (target) {
        is CollectionQuickTarget.Album -> {
            val album = target.album
            val pinKey = SpeedDial.albumKey(album)
            LevyraCollectionActionSheet(
                title = album.title,
                subtitle = album.artist,
                artworkUrl = album.thumbnailUrl,
                explicit = album.explicit,
                animationsEnabled = animationsEnabled,
                onDismiss = onDismiss,
                onOpen = { handlers.openAlbum(album) },
                openLabel = strings.openAlbum,
                onShare = { shareAlbumHit(context, album, strings) },
                onDownload = { handlers.downloadAlbum(album) },
                isPinnedToHome = pinKey != null && speedDialPins.any { it.key == pinKey },
                onTogglePinToHome = pinKey?.let { { handlers.togglePinAlbum(album) } }
            )
        }
        is CollectionQuickTarget.Playlist -> {
            val playlist = target.playlist
            LevyraCollectionActionSheet(
                title = playlist.title,
                subtitle = playlist.author,
                artworkUrl = playlist.thumbnailUrl,
                explicit = false,
                animationsEnabled = animationsEnabled,
                onDismiss = onDismiss,
                onOpen = { handlers.openPlaylist(playlist) },
                openLabel = strings.open,
                openIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                onPlay = { handlers.playPlaylist(playlist) },
                onShare = { sharePlaylistHit(context, playlist, strings) },
                onDownload = { handlers.downloadPlaylist(playlist) },
                downloadLabel = strings.downloadPlaylist,
                hideFromHomeLabel = homePlaylistCopy(strings.code).hide,
                onHideFromHome = { handlers.hidePlaylistFromHome(playlist) }.takeIf { target.onHome && playlist.catalogId.isNotBlank() }
            )
        }
        is CollectionQuickTarget.HomeCard -> LevyraCollectionActionSheet(
            title = target.card.title,
            subtitle = "",
            artworkUrl = target.card.thumbnailUrl,
            explicit = false,
            animationsEnabled = animationsEnabled,
            onDismiss = onDismiss,
            onOpen = target.open,
            openLabel = strings.open,
            openIcon = Icons.AutoMirrored.Rounded.QueueMusic,
            hideFromHomeLabel = homePlaylistCopy(strings.code).hide,
            onHideFromHome = { handlers.hidePlaylistFromHome(target.card) }
        )
    }
}

internal fun shareAlbumHit(context: Context, album: AlbumHit, strings: LevyraStrings) {
    val text = buildString {
        append(album.title)
        if (album.artist.isNotBlank()) append(" - ").append(album.artist)
        if (album.browseId.isNotBlank()) append("\nhttps://music.youtube.com/browse/").append(album.browseId)
    }
    shareText(context, text, strings.share)
}

internal fun sharePlaylistHit(context: Context, playlist: PlaylistHit, strings: LevyraStrings) {
    val id = playlist.catalogId
        .takeUnless {
            com.luc4n3x.levyra.data.apple.AppleCatalogIds.playlist(it) != null ||
                com.luc4n3x.levyra.data.editorial.EditorialPickSource.parse(it) != null
        }.orEmpty()
    val text = buildString {
        append(playlist.title)
        if (id.isNotBlank()) append("\nhttps://music.youtube.com/playlist?list=").append(id)
    }
    shareText(context, text, strings.share)
}

private fun shareText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}
