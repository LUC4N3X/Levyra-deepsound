package com.luc4n3x.levyra.domain

import java.text.Normalizer
import java.util.Locale

enum class PlaylistTrackSort {
    Custom,
    TitleAscending,
    TitleDescending,
    NewestFirst,
    OldestFirst,
    ShortestFirst,
    LongestFirst;

    val storageValue: String?
        get() = name.takeUnless { this == Custom }

    companion object {
        fun fromStorage(value: String?): PlaylistTrackSort =
            entries.firstOrNull { it.name == value } ?: Custom
    }
}

const val MAX_PLAYLIST_TRACK_SORTS = 500

fun Map<String, String>.withPlaylistTrackSort(playlistId: String, sort: String?): Map<String, String> {
    if (playlistId.isBlank()) return this
    val updated = LinkedHashMap(this)
    updated.remove(playlistId)
    if (!sort.isNullOrBlank()) updated[playlistId] = sort
    while (updated.size > MAX_PLAYLIST_TRACK_SORTS) {
        updated.remove(updated.keys.first())
    }
    return updated
}

fun Map<String, String>.boundedPlaylistTrackSorts(): Map<String, String> {
    val valid = filter { (id, sort) -> id.isNotBlank() && sort.isNotBlank() }
    if (valid.size <= MAX_PLAYLIST_TRACK_SORTS && valid.size == size) return this
    return valid.entries.toList().takeLast(MAX_PLAYLIST_TRACK_SORTS).associateTo(LinkedHashMap()) { it.key to it.value }
}

class PlaylistSortFields(
    val title: String,
    val artist: String,
    val addedAt: Long,
    val durationMs: Long
)

fun <T> sortPlaylistEntries(items: List<T>, sort: PlaylistTrackSort, fields: (T) -> PlaylistSortFields): List<T> {
    if (items.size < 2) return items
    val comparator = playlistSortComparator<T>(sort) ?: return items
    return items.mapIndexed { index, item ->
        val itemFields = fields(item)
        PlaylistSortEntry(
            value = item,
            position = index,
            title = normalizeCatalogText(itemFields.title),
            artist = normalizeCatalogText(itemFields.artist),
            addedAt = itemFields.addedAt,
            durationMs = itemFields.durationMs
        )
    }.sortedWith(comparator).map { it.value }
}

private val CatalogDiacriticsPattern = Regex("\\p{M}+")
private val CatalogNonAlphanumericPattern = Regex("[^\\p{L}\\p{N}]+")
private val CatalogWhitespacePattern = Regex("\\s+")

fun normalizeCatalogText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(CatalogDiacriticsPattern, "")
        .lowercase(Locale.ROOT)
        .replace(CatalogNonAlphanumericPattern, " ")
        .replace(CatalogWhitespacePattern, " ")
        .trim()

private class PlaylistSortEntry<T>(
    val value: T,
    val position: Int,
    val title: String,
    val artist: String,
    val addedAt: Long,
    val durationMs: Long
)

private fun <T> playlistSortComparator(sort: PlaylistTrackSort): Comparator<PlaylistSortEntry<T>>? {
    val titleOrder = compareBy<PlaylistSortEntry<T>> { it.title.isEmpty() }.thenBy { it.title }
    val tieBreak = compareBy<PlaylistSortEntry<T>> { it.artist }.thenBy { it.position }
    val durationKnown = compareBy<PlaylistSortEntry<T>> { it.durationMs <= 0L }
    return when (sort) {
        PlaylistTrackSort.Custom -> null
        PlaylistTrackSort.TitleAscending -> titleOrder.then(tieBreak)
        PlaylistTrackSort.TitleDescending -> compareBy<PlaylistSortEntry<T>> { it.title.isEmpty() }
            .thenByDescending { it.title }
            .then(tieBreak)
        PlaylistTrackSort.NewestFirst -> compareByDescending<PlaylistSortEntry<T>> { it.addedAt }
            .thenByDescending { it.position }
        PlaylistTrackSort.OldestFirst -> compareBy<PlaylistSortEntry<T>> { it.addedAt }
            .thenBy { it.position }
        PlaylistTrackSort.ShortestFirst -> durationKnown
            .thenBy { it.durationMs }
            .then(titleOrder)
            .then(tieBreak)
        PlaylistTrackSort.LongestFirst -> durationKnown
            .thenByDescending { it.durationMs }
            .then(titleOrder)
            .then(tieBreak)
    }
}
