package com.luc4n3x.levyra.desktop.core.model

import com.luc4n3x.levyra.nexus.identity.originalSongsFirst
import kotlinx.serialization.Serializable
import org.schabi.newpipe.extractor.Page

enum class SearchFilter(val contentFilter: String) {
    SONGS("music_songs"),
    VIDEOS("music_videos"),
    ALBUMS("music_albums"),
    PLAYLISTS("music_playlists"),
    ARTISTS("music_artists")
}

enum class CollectionKind {
    ALBUM,
    PLAYLIST,
    ARTIST
}

@Serializable
data class CollectionRef(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String = "",
    val url: String,
    val kind: CollectionKind,
    val itemCount: Long = 0L
)

@JvmInline
value class PageCursor(val page: Page)

data class CatalogPage(
    val tracks: List<Track> = emptyList(),
    val collections: List<CollectionRef> = emptyList(),
    val cursor: PageCursor? = null
) {
    val isEmpty: Boolean get() = tracks.isEmpty() && collections.isEmpty()

    fun mergedWith(other: CatalogPage): CatalogPage {
        val knownTracks = tracks.mapTo(HashSet()) { it.id }
        val knownCollections = collections.mapTo(HashSet()) { it.id }
        return CatalogPage(
            tracks = tracks + other.tracks.filterNot { it.id in knownTracks },
            collections = collections + other.collections.filterNot { it.id in knownCollections },
            cursor = other.cursor
        )
    }

    fun originalsFirst(query: String): CatalogPage =
        copy(tracks = originalSongsFirst(query, tracks, Track::title, Track::artist))
}

data class ArtistDetail(
    val name: String,
    val biography: String = "",
    val biographySource: String = "",
    val biographySourceUrl: String = "",
    val portraitUrl: String = "",
    val bannerUrl: String = "",
    val subscriberCount: Long = -1L,
    val tracks: List<Track> = emptyList(),
    val songsBrowseId: String = "",
    val videos: List<Track> = emptyList(),
    val albums: List<CollectionRef> = emptyList(),
    val playlists: List<CollectionRef> = emptyList(),
    val relatedArtists: List<CollectionRef> = emptyList(),
    val singles: List<CollectionRef> = emptyList(),
    val compilations: List<CollectionRef> = emptyList(),
    val featuredPlaylists: List<CollectionRef> = emptyList(),
    val monthlyListeners: Long? = null,
    val viewsLabel: String = "",
    val channelUrl: String = ""
) {
    val hasContent: Boolean
        get() = tracks.isNotEmpty() ||
            videos.isNotEmpty() ||
            albums.isNotEmpty() || singles.isNotEmpty() || compilations.isNotEmpty() || featuredPlaylists.isNotEmpty() ||
            playlists.isNotEmpty() ||
            relatedArtists.isNotEmpty() ||
            biography.isNotBlank()
}

data class CollectionDetail(
    val ref: CollectionRef,
    val page: CatalogPage,
    val artist: ArtistDetail? = null,
    val description: String = "",
    val metadata: String = ""
)
