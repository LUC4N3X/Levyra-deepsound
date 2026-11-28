package com.luc4n3x.levyra.data.apple

import com.luc4n3x.levyra.domain.Track
import org.json.JSONArray

internal fun appleTrendingSongs(page: AppleCatalogPage?): List<Track> =
    page?.shelves.orEmpty()
        .filter { shelf -> shelf.kind == AppleCatalogShelfKind.Songs }
        .getOrNull(TRENDING_SONGS_SHELF_INDEX)
        ?.items.orEmpty()
        .mapNotNull(AppleCatalogTracks::fromItem)

internal fun withAppleSongDetails(tracks: List<Track>, songs: JSONArray?): List<Track> {
    songs ?: return tracks
    val attributesById = (0 until songs.length())
        .mapNotNull(songs::optJSONObject)
        .mapNotNull { song -> song.optJSONObject("attributes")?.let { song.optString("id") to it } }
        .toMap()
    return tracks.map { track ->
        val attributes = attributesById[track.appleSongId] ?: return@map track
        track.copy(
            durationMs = attributes.optLong("durationInMillis", 0L).takeIf { it > 0L } ?: track.durationMs,
            isrc = attributes.optString("isrc").trim().ifBlank { track.isrc },
            album = track.album.ifBlank { attributes.optString("albumName").trim() }
        )
    }
}

private const val TRENDING_SONGS_SHELF_INDEX = 1
