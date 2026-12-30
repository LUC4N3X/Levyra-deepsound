package com.luc4n3x.levyra.nexus.identity

private const val ORIGINAL = 0
private const val UNLABELED = 1
private const val COVER_COPY = 2

private val coverRequest = Regex("(?:^|\\s)(?:covers?|karaoke|tribute|кавер|караоке)(?:\\s|$)")
private val coverCredit = Regex("\\s(?:cover(?:ed)? by|in the style of|originally performed by|made famous by|tribute to)\\s")
private val coverWord = Regex("(?:^|\\s)(?:cover band|covers|karaoke|tribute|кавер|караоке)(?:\\s|$)")
private val trailingCoverLabel = Regex("\\s(?:(?:cover|tribute|кавер)(?: version)?|(?:karaoke|караоке)(?:\\s.*)?)$")
private val coverStyle = Regex("\\s(?:acoustic|piano|guitar|violin|drum|bass|vocal|live|rock|metal)$")
private val trailingPackaging = Regex(
    "(?:\\s+(?:official(?: music)?(?: video| audio)?|(?:music|lyrics?) video|lyrics?|hd|hq|4k))+$"
)
private val titleTail = Regex("[(\\[|]|\\s[-–—]\\s")

private class ListedSong<T>(val song: T, title: String, artist: String) {
    val identity = MusicIdentityText.title(title)
    private val titleParts = titleTail.split(title, 2).map(MusicIdentityText::normalize)
    val shortTitle = titleParts.first()
    val artists = MusicIdentityText.artistNames(artist)
        .map { it.removeSuffix("vevo").removeSuffix(" topic").trim() }
        .filter(String::isNotBlank)
    private val labeledCover = TrackVersionMarker.COVER in identity.markers ||
        coverCredit.containsMatchIn(identity.fullNormalized) ||
        titleParts.drop(1).any(coverWord::containsMatchIn) ||
        coverWord.containsMatchIn(MusicIdentityText.normalize(artist))

    fun isCover(listed: List<ListedSong<T>>): Boolean = labeledCover || listOf(identity.core, shortTitle).any { text ->
        val labeledTitle = text.replace(trailingPackaging, "")
        val coveredTitle = labeledTitle.replace(trailingCoverLabel, "")
        coveredTitle != labeledTitle && listed.any { it.isNamedBy(coveredTitle, artists) }
    }

    private fun isNamedBy(coveredTitle: String, performers: List<String>): Boolean {
        if (identity.core.isBlank() || !"$coveredTitle ".startsWith("${identity.core} ")) return false
        val credit = coveredTitle.removePrefix(identity.core).replaceFirst(" by ", " ")
        val known = artists + performers
        return generateSequence(credit) { it.replace(coverStyle, "").takeIf { shorter -> shorter != it } }
            .any { MusicIdentityText.artistNames(it).all(known::contains) }
    }
}

fun <T> originalSongsFirst(
    query: String,
    songs: List<T>,
    title: (T) -> String,
    artist: (T) -> String
): List<T> {
    val queryKey = MusicIdentityText.normalize(query)
    if (songs.size < 2 || queryKey.isBlank()) return songs
    val listed = songs.map { ListedSong(it, title(it), artist(it)) }
    val covers = listed.filterTo(HashSet()) { it.isCover(listed) }
    val asksForCover = coverRequest.containsMatchIn(queryKey) && listed.none { song ->
        val besidesTitle = " $queryKey ".replaceFirst(" ${song.identity.core} ", "  ")
        song !in covers && !coverRequest.containsMatchIn(besidesTitle)
    }
    if (asksForCover) return songs
    val queryIsTitle = listed.any { it.shortTitle == queryKey && it !in covers }
    val requested = if (queryIsTitle) emptySet() else requestedSongs(queryKey, listed)
    return listed.groupBy { song ->
        when {
            song in requested && song !in covers -> ORIGINAL
            song in covers && song !in requested -> COVER_COPY
            else -> UNLABELED
        }
    }.toSortedMap().values.flatten().map { it.song }
}

private fun <T> requestedSongs(queryKey: String, listed: List<ListedSong<T>>): Set<ListedSong<T>> {
    val explainedWords = listed.flatMapTo(HashSet()) { it.artists }
        .filter { " $it " in " $queryKey " }
        .flatMap { artist ->
            val requestedTitle = " $queryKey ".replaceFirst(" $artist ", "  ")
            val matches = listed
                .filter { artist in it.artists || " $artist " !in " ${it.identity.fullNormalized} " }
                .associateWith { matchedWords(requestedTitle, it.identity) }
            val best = matches.values.maxOrNull() ?: 0
            matches.filter { (song, words) -> artist in song.artists && words > 0 && words == best }
                .map { (song, words) -> song to words + artist.split(' ').size }
        }
    val most = explainedWords.maxOfOrNull { it.second }
    return explainedWords.filter { it.second == most }.mapTo(HashSet()) { it.first }
}

private fun matchedWords(requestedTitle: String, title: TitleIdentity): Int {
    val requested = titleWords(requestedTitle)
    val unmatched = titleWords(if (title.versionSignature.isEmpty()) title.core else title.fullNormalized).toMutableList()
    if (requested.isNotEmpty() && requested.all(unmatched::remove)) return requested.size
    return listOf(title.core, title.baseCore)
        .filter { it.isNotBlank() && " $it " in requestedTitle }
        .maxOfOrNull { titleWords(it).size } ?: 0
}

private fun titleWords(text: String): List<String> =
    text.trim().replace(trailingPackaging, "").split(' ').filter(String::isNotEmpty)
