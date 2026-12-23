package com.luc4n3x.levyra.player

import android.icu.text.AlphabeticIndex
import com.luc4n3x.levyra.feature.search.searchQueryKey
import java.util.Locale

internal class AndroidAutoAlphabet(locale: Locale) {
    private val index = AlphabeticIndex<Unit>(locale).addLabels(Locale.ENGLISH).buildImmutableIndex()

    fun bucketOf(name: String): Int {
        val bucket = index.getBucketIndex(name.dropWhile { !it.isLetterOrDigit() })
        return if (index.getBucket(bucket).labelType == AlphabeticIndex.Bucket.LabelType.NORMAL) bucket else OTHER_BUCKET
    }

    fun labelOf(bucket: Int): String = if (bucket == OTHER_BUCKET) "#" else index.getBucket(bucket).label

    private companion object {
        const val OTHER_BUCKET = 0
    }
}

internal fun <T> List<T>.androidAutoSections(
    maxItems: Int,
    bucketOf: (T) -> Int,
    labelOf: (Int) -> String
): Map<String, List<T>> = groupBy(bucketOf).toSortedMap().flatMap { (bucket, members) ->
    val label = labelOf(bucket)
    members.chunked(maxItems).mapIndexed { part, chunk -> (if (part == 0) label else "$label ${part + 1}") to chunk }
}.toMap()

internal const val WHOLE_WORD_SCORE = 1

private const val LAST_SPACED_ALPHABET_CHAR = '\u058F'

private fun String.hasWordStartingWith(token: String): Boolean =
    if (token.all { it <= LAST_SPACED_ALPHABET_CHAR }) " $token" in " $this" else token in this

internal fun androidAutoSearchScore(
    needle: String,
    tokens: List<String>,
    title: String,
    artist: String,
    album: String
): Int? {
    if (needle.isEmpty()) return null
    val searchable = searchQueryKey("$title $artist $album")
    if (needle !in searchable && (tokens.isEmpty() || !tokens.all(searchable::contains))) return null
    val titleKey = searchQueryKey(title)
    val artistKey = searchQueryKey(artist)
    return when {
        !tokens.all(searchable::hasWordStartingWith) -> 0
        titleKey == needle -> 6
        artistKey.isNotEmpty() && titleKey in needle && artistKey in needle -> 5
        titleKey.startsWith(needle) -> 4
        artistKey == needle -> 3
        needle in titleKey || needle in artistKey -> 2
        else -> WHOLE_WORD_SCORE
    }
}
