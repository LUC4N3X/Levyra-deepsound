package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.domain.LibrarySort
import com.luc4n3x.levyra.domain.LibrarySortDirection
import com.luc4n3x.levyra.domain.Track
import java.text.CollationKey
import java.text.Collator
import java.util.Locale

data class LocalLibraryEntry(
    val track: Track,
    val albumKey: String,
    val artistKey: String,
    val folderKey: String,
    val discNumber: Int,
    val trackNumber: Int,
    val dateAddedMs: Long,
    val isLevyraDownload: Boolean
)

data class LocalAlbumGroup(
    val key: String,
    val title: String,
    val artist: String,
    val year: String,
    val artworkModel: String,
    val durationMs: Long,
    val tracks: List<Track>
)

data class LocalArtistGroup(
    val key: String,
    val name: String,
    val artworkModel: String,
    val albumCount: Int,
    val tracks: List<Track>
)

data class LocalFolderGroup(
    val key: String,
    val name: String,
    val path: String,
    val volumeName: String,
    val durationMs: Long,
    val tracks: List<Track>
)

data class LocalFolderNode(
    val group: LocalFolderGroup,
    val parentKey: String?,
    val childKeys: List<String>,
    val ownTracks: List<Track>
)

data class LocalFolderTree(
    val nodes: Map<String, LocalFolderNode>,
    val rootKeys: List<String>
) {
    fun roots(): List<LocalFolderGroup> = rootKeys.mapNotNull { nodes[it]?.group }

    fun children(key: String): List<LocalFolderGroup> =
        nodes[key]?.childKeys.orEmpty().mapNotNull { nodes[it]?.group }
}

data class LocalFolderRow(
    val group: LocalFolderGroup,
    val depth: Int,
    val expanded: Boolean,
    val ownTracks: List<Track>,
    val parentKey: String?,
    val tracksOnly: Boolean = false
)

fun LocalFolderTree.visibleRows(expandedKey: String?): List<LocalFolderRow> {
    val open = generateSequence(expandedKey?.takeIf { it in nodes }) { nodes[it]?.parentKey }.toHashSet()
    val rows = mutableListOf<LocalFolderRow>()
    fun visit(key: String, depth: Int) {
        val node = nodes[key] ?: return
        val expanded = key in open
        rows += LocalFolderRow(node.group, depth, expanded, node.ownTracks, node.parentKey)
        if (!expanded) return
        node.childKeys.forEach { visit(it, depth + 1) }
        if (node.ownTracks.isNotEmpty()) {
            rows += LocalFolderRow(node.group, depth, true, node.ownTracks, node.parentKey, tracksOnly = true)
        }
    }
    rootKeys.forEach { visit(it, 0) }
    return rows
}

internal fun localFolderParentKey(key: String): String? {
    val volumeEnd = key.indexOf(':')
    if (volumeEnd < 0) return null
    val path = key.substring(volumeEnd + 1).trimEnd('/')
    if ('/' !in path) return null
    return key.substring(0, volumeEnd + 1) + path.substringBeforeLast('/') + "/"
}

internal fun localFolderTree(
    folders: List<LocalFolderGroup>,
    names: LocalNameOrder = LocalNameOrder()
): LocalFolderTree {
    val drafts = LinkedHashMap<String, LocalFolderDraft>()
    folders.forEach { folder ->
        val draft = drafts.getOrPut(folder.key) { LocalFolderDraft(folder.key, folder.name, folder.path, folder.volumeName) }
        draft.name = folder.name
        draft.path = folder.path
        draft.own += folder.tracks
        var childKey = folder.key
        var childPath = folder.path
        while (true) {
            val parentKey = localFolderParentKey(childKey) ?: break
            val parentPath = childPath.trimEnd('/').substringBeforeLast('/') + "/"
            val parent = drafts.getOrPut(parentKey) {
                LocalFolderDraft(parentKey, localFolderName(parentPath), parentPath, folder.volumeName)
            }
            if (!parent.children.add(childKey)) break
            childKey = parentKey
            childPath = parentPath
        }
    }
    val order = names.by<LocalFolderDraft> { it.name }
    val nodes = HashMap<String, LocalFolderNode>()
    fun build(draft: LocalFolderDraft): LocalFolderNode {
        nodes[draft.key]?.let { return it }
        val children = draft.children.mapNotNull(drafts::get).sortedWith(order).map(::build)
        val tracks = draft.own + children.flatMap { it.group.tracks }
        val node = LocalFolderNode(
            group = LocalFolderGroup(
                key = draft.key,
                name = draft.name,
                path = draft.path,
                volumeName = draft.volumeName,
                durationMs = tracks.sumOf { it.durationMs.coerceAtLeast(0L) },
                tracks = tracks
            ),
            parentKey = localFolderParentKey(draft.key)?.takeIf { it in drafts },
            childKeys = children.map { it.group.key },
            ownTracks = draft.own.toList()
        )
        nodes[draft.key] = node
        return node
    }
    val roots = drafts.values
        .filter { draft -> localFolderParentKey(draft.key) == null }
        .sortedWith(compareBy<LocalFolderDraft> { it.volumeName }.then(order))
    roots.forEach(::build)
    return LocalFolderTree(nodes = nodes, rootKeys = roots.map { it.key })
}

private class LocalFolderDraft(val key: String, var name: String, var path: String, val volumeName: String) {
    val own = mutableListOf<Track>()
    val children = linkedSetOf<String>()
}

data class LocalLibraryCatalog(
    val songs: List<Track> = emptyList(),
    val albums: List<LocalAlbumGroup> = emptyList(),
    val artists: List<LocalArtistGroup> = emptyList(),
    val folders: List<LocalFolderGroup> = emptyList(),
    val mediaByUri: Map<String, LocalMediaEntity> = emptyMap(),
    val totalCount: Int = 0,
    val levyraDownloadCount: Int = 0,
    val hiddenDuplicateCount: Int = 0,
    val folderTree: LocalFolderTree = LocalFolderTree(emptyMap(), emptyList())
)

internal fun localMediaIdentityKey(track: Track): String? =
    track.id.takeIf { it.startsWith(LOCAL_MEDIA_TRACK_ID_PREFIX) }
        ?.removePrefix(LOCAL_MEDIA_TRACK_ID_PREFIX)
        ?.takeIf(String::isNotBlank)

internal fun isLocalPlaybackUri(value: String): Boolean {
    val clean = value.trim()
    return clean.startsWith("content://", ignoreCase = true) ||
        clean.startsWith("file://", ignoreCase = true)
}

internal fun Track.withLocalMediaStream(media: LocalMediaEntity?): Track {
    if (media == null || !media.available || !isLocalPlaybackUri(media.contentUri)) return this
    return copy(streamUrl = media.contentUri, videoStreamUrl = "")
}

fun LocalMediaEntity.toLocalTrack(): Track {
    val artwork = localArtworkModel(contentUri, albumId, dateModifiedMs)
    val replayGain = parseLocalReplayGainTags(customTags)
    return Track(
        id = levyraTrackId.ifEmpty { LOCAL_MEDIA_TRACK_ID_PREFIX + identityKey },
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        streamUrl = contentUri,
        videoUrl = "",
        thumbnailUrl = artwork,
        largeThumbnailUrl = artwork,
        source = LOCAL_MEDIA_SOURCE,
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0,
        replayGainTrackDb = replayGain.trackGainDb,
        replayGainAlbumDb = replayGain.albumGainDb,
        replayGainTrackPeak = replayGain.trackPeak,
        replayGainAlbumPeak = replayGain.albumPeak,
        year = year.takeIf { it > 0 }?.toString().orEmpty(),
        albumArtist = albumArtist,
        trackNumber = trackNumber,
        discNumber = discNumber,
        genre = genre.trim()
    )
}

fun buildLocalLibraryCatalog(
    rows: List<LocalMediaEntity>,
    sort: LibrarySort = LibrarySort.Title,
    direction: LibrarySortDirection = LibrarySortDirection.Ascending
): LocalLibraryCatalog {
    if (rows.isEmpty()) return LocalLibraryCatalog()
    val names = LocalNameOrder()
    val visible = preferredLocalCopies(rows)
    val entries = visible.map { row ->
        LocalLibraryEntry(
            track = row.toLocalTrack(),
            albumKey = row.albumKey,
            artistKey = row.artistKey,
            folderKey = row.folderKey,
            discNumber = row.discNumber,
            trackNumber = row.trackNumber,
            dateAddedMs = row.dateAddedMs,
            isLevyraDownload = row.isLevyraDownload
        )
    }
    val albumTitles = HashMap<String, String>()
    val albumArtists = HashMap<String, String>()
    val albumYears = HashMap<String, Int>()
    val artistNames = HashMap<String, String>()
    val folderNames = HashMap<String, String>()
    val folderPaths = HashMap<String, String>()
    val folderVolumes = HashMap<String, String>()
    for (row in visible) {
        if (row.album.isNotEmpty()) albumTitles.putIfAbsent(row.albumKey, row.album)
        val albumArtist = row.albumArtist.ifEmpty { row.artist }
        if (albumArtist.isNotEmpty()) albumArtists.putIfAbsent(row.albumKey, localPrimaryArtist(albumArtist))
        if (row.year > (albumYears[row.albumKey] ?: 0)) albumYears[row.albumKey] = row.year
        if (row.artist.isNotEmpty()) artistNames.putIfAbsent(row.artistKey, localPrimaryArtist(row.artist))
        folderNames.putIfAbsent(row.folderKey, row.folderName)
        folderPaths.putIfAbsent(row.folderKey, row.relativePath)
        folderVolumes.putIfAbsent(row.folderKey, row.volumeName)
    }

    val albums = entries.groupBy { it.albumKey }.map { (key, group) ->
        val ordered = group.sortedWith(names.albumTrack).map { it.track }
        LocalAlbumGroup(
            key = key,
            title = albumTitles[key].orEmpty(),
            artist = albumArtists[key].orEmpty(),
            year = albumYears[key]?.takeIf { it > 0 }?.toString().orEmpty(),
            artworkModel = ordered.firstOrNull()?.thumbnailUrl.orEmpty(),
            durationMs = ordered.sumOf { it.durationMs.coerceAtLeast(0L) },
            tracks = ordered
        )
    }.sortedWith(names.by { it.title })

    val artists = entries.groupBy { it.artistKey }.map { (key, group) ->
        val ordered = group.sortedWith(names.title).map { it.track }
        LocalArtistGroup(
            key = key,
            name = artistNames[key].orEmpty(),
            artworkModel = ordered.firstOrNull()?.thumbnailUrl.orEmpty(),
            albumCount = group.mapTo(hashSetOf()) { it.albumKey }.size,
            tracks = ordered
        )
    }.sortedWith(names.by { it.name })

    val folders = entries.groupBy { it.folderKey }.map { (key, group) ->
        val ordered = group.sortedWith(names.albumTrack).map { it.track }
        LocalFolderGroup(
            key = key,
            name = folderNames[key].orEmpty(),
            path = folderPaths[key].orEmpty(),
            volumeName = folderVolumes[key].orEmpty(),
            durationMs = ordered.sumOf { it.durationMs.coerceAtLeast(0L) },
            tracks = ordered
        )
    }.sortedWith(names.by { it.path })

    return LocalLibraryCatalog(
        songs = sortLocalSongs(entries, sort, direction, names),
        albums = albums,
        artists = artists,
        folders = folders,
        mediaByUri = visible.associateBy { it.contentUri },
        totalCount = entries.size,
        levyraDownloadCount = entries.count { it.isLevyraDownload },
        hiddenDuplicateCount = rows.size - visible.size,
        folderTree = localFolderTree(folders, names)
    )
}

internal fun sortLocalSongs(
    entries: List<LocalLibraryEntry>,
    sort: LibrarySort,
    direction: LibrarySortDirection,
    names: LocalNameOrder = LocalNameOrder()
): List<Track> {
    val comparator = when (sort) {
        LibrarySort.Recent -> compareBy<LocalLibraryEntry> { it.dateAddedMs }.then(names.title)
        LibrarySort.Title -> names.title
        LibrarySort.Artist -> names.artist.then(names.title)
        LibrarySort.Album -> names.album.then(names.albumTrack)
        LibrarySort.Duration -> compareBy<LocalLibraryEntry> { it.track.durationMs }.then(names.title)
    }
    val ordered = entries.sortedWith(comparator)
    return (if (direction == LibrarySortDirection.Descending) ordered.asReversed() else ordered).map { it.track }
}

internal class LocalNameOrder(locale: Locale = Locale.getDefault()) {
    private val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
    private val keys = HashMap<String, CollationKey>()

    val title = by<LocalLibraryEntry> { it.track.title }
    val artist = by<LocalLibraryEntry> { it.track.artist }
    val album = by<LocalLibraryEntry> { it.track.album }
    val albumTrack: Comparator<LocalLibraryEntry> = compareBy<LocalLibraryEntry> { entry ->
        entry.discNumber.takeIf { it > 0 } ?: 1
    }
        .thenBy { entry -> entry.trackNumber.takeIf { it > 0 } ?: Int.MAX_VALUE }
        .then(title)

    fun <T> by(name: (T) -> String): Comparator<T> = compareBy { item -> key(name(item)) }

    private fun key(name: String): CollationKey = keys.getOrPut(name) { collator.getCollationKey(name) }
}
