package com.luc4n3x.levyra.domain

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class HiddenHomePlaylist(val id: String, val title: String, val artworkUrl: String = "")

val PlaylistHit.catalogId: String
    get() = playlistId.ifBlank { browseId.removePrefix("VL") }

fun List<YoutubeMusicHomeShelf>.withoutHiddenPlaylists(hiddenIds: Set<String>): List<YoutubeMusicHomeShelf> {
    if (hiddenIds.isEmpty()) return this
    return withoutItems { it.playlist?.catalogId in hiddenIds }
}

fun YoutubeMusicHomeShelf.withoutHiddenPlaylists(hiddenIds: Set<String>): YoutubeMusicHomeShelf =
    withoutItems { it.playlist?.catalogId in hiddenIds }

fun List<YoutubeMusicHomeShelf>.withoutExcluded(exclusions: ArtistExclusions): List<YoutubeMusicHomeShelf> {
    if (exclusions.isEmpty) return this
    return withoutItems { item ->
        item.track?.let(exclusions::excludesTrack) ?: item.artist?.let(exclusions::excludesArtistHit) ?: false
    }
}

private const val HOME_COLLECTION_PREFIX = "levyra-collection:"
private val collectionPosition = Regex("-\\d+$")

fun homeCollectionKey(collectionId: String): String = HOME_COLLECTION_PREFIX + collectionId.replace(collectionPosition, "")

fun List<HomeEditorialCollection>.withoutHiddenCollections(hiddenIds: Set<String>): List<HomeEditorialCollection> =
    if (hiddenIds.isEmpty()) this else filterNot { homeCollectionKey(it.id) in hiddenIds }

private fun List<YoutubeMusicHomeShelf>.withoutItems(hidden: (YoutubeMusicHomeItem) -> Boolean): List<YoutubeMusicHomeShelf> =
    mapNotNull { shelf ->
        val shown = shelf.withoutItems(hidden)
        shown.takeIf { it === shelf || it.items.isNotEmpty() }
    }

private fun YoutubeMusicHomeShelf.withoutItems(hidden: (YoutubeMusicHomeItem) -> Boolean): YoutubeMusicHomeShelf {
    val shown = items.filterNot(hidden)
    return if (shown.size == items.size) this else copy(items = shown)
}

object HiddenHomePlaylists {
    const val LIMIT = 500

    fun add(current: List<HiddenHomePlaylist>, playlist: PlaylistHit): List<HiddenHomePlaylist> {
        val id = playlist.catalogId
        if (id.isBlank()) return current
        return (listOf(HiddenHomePlaylist(id, playlist.title, playlist.thumbnailUrl)) + current.filterNot { it.id == id }).take(LIMIT)
    }

    fun toJson(hidden: List<HiddenHomePlaylist>): JSONArray = JSONArray().apply {
        hidden.forEach { put(JSONObject().put("id", it.id).put("title", it.title).put("artworkUrl", it.artworkUrl)) }
    }

    fun decode(raw: String?): List<HiddenHomePlaylist> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            fromJson(JSONArray(raw))
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun fromJson(json: JSONArray): List<HiddenHomePlaylist> =
        (0 until json.length()).mapNotNull { index ->
            val entry = json.optJSONObject(index) ?: return@mapNotNull null
            val id = entry.optString("id").trim().ifEmpty { return@mapNotNull null }
            HiddenHomePlaylist(id, entry.optString("title"), entry.optString("artworkUrl"))
        }.distinctBy { it.id }.take(LIMIT)
}
