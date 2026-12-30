package com.luc4n3x.levyra.nexus.identity

private const val ORIGINAL = 0
private const val UNLABELED = 1
private const val COVER_COPY = 2

private val coverMarkers = setOf(TrackVersionMarker.COVER, TrackVersionMarker.KARAOKE)
private val coverRequest = Regex("(?:^|\\s)(?:covers?|karaoke|tribute|кавер|караоке)(?:\\s|$)")
private val coverCredit = Regex("(?:^|\\s)(?:cover(?:ed)? by|cover band|covers|karaoke|tribute|кавер|караоке)(?:\\s|$)")
private val titleTail = Regex("[(\\[|]|\\s[-–—]\\s")

fun <T> originalSongsFirst(
    query: String,
    songs: List<T>,
    title: (T) -> String,
    artist: (T) -> String
): List<T> {
    val queryKey = MusicIdentityText.normalize(query)
    if (songs.size < 2 || queryKey.isBlank() || coverRequest.containsMatchIn(queryKey)) return songs
    val queryIsTitle = songs.any { MusicIdentityText.normalize(titleTail.split(title(it), 2).first()) == queryKey }
    val titles = songs.mapTo(HashSet()) { MusicIdentityText.title(title(it)).core }
    return songs.groupBy { song ->
        val identity = MusicIdentityText.title(title(song))
        val cover = identity.markers.any(coverMarkers::contains) ||
            coverCredit.containsMatchIn(identity.fullNormalized) ||
            endsWithCoverLabel(identity.fullNormalized, titles) ||
            coverCredit.containsMatchIn(MusicIdentityText.normalize(artist(song)))
        val requested = !queryIsTitle && MusicIdentityText.artistNames(artist(song)).any { name ->
            queryNamesSong(queryKey, name.removeSuffix("vevo").removeSuffix(" topic").trim(), identity)
        }
        when {
            requested && !cover -> ORIGINAL
            cover && !requested -> COVER_COPY
            else -> UNLABELED
        }
    }.toSortedMap().values.flatten()
}

private fun endsWithCoverLabel(title: String, listedTitles: Set<String>): Boolean {
    val coveredTitle = title.removeSuffix(" cover")
    return coveredTitle != title && listedTitles.any { it.isNotBlank() && "$coveredTitle ".startsWith("$it ") }
}

private fun queryNamesSong(queryKey: String, artist: String, title: TitleIdentity): Boolean {
    val paddedQuery = " $queryKey "
    if (artist.isBlank() || " $artist " !in paddedQuery) return false
    val requestedTitle = paddedQuery.replaceFirst(" $artist ", "  ")
    if (listOf(title.core, title.baseCore).any { it.isNotBlank() && " $it " in requestedTitle }) return true
    val words = requestedTitle.split(' ').filter(String::isNotEmpty)
    return words.isNotEmpty() && title.fullNormalized.split(' ').containsAll(words)
}
