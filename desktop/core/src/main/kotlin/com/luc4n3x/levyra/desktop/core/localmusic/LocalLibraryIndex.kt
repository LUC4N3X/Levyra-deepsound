package com.luc4n3x.levyra.desktop.core.localmusic

import com.luc4n3x.levyra.desktop.core.model.Track
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

class LocalLibraryIndex private constructor(
    val tracks: List<LocalTrack>,
    private val entries: List<Entry>,
    folders: List<LocalFolder>
) {

    class Entry(
        val track: LocalTrack,
        val title: String,
        val artist: String,
        val album: String
    )

    val albums: List<LocalAlbum> = buildAlbums()
    val artists: List<LocalArtist> = buildArtists()
    val folderTree: LocalFolderTree = LocalFolderTree.of(folders, tracks)
    private val bySourceVideoId = tracks.filter { !it.sourceVideoId.isNullOrBlank() }
        .groupBy { it.sourceVideoId }
    private val byTitleAndArtist = tracks.groupBy { playbackKey(it.title) to playbackKey(it.artist) }
    private val byExportFileName by lazy {
        tracks.filter { it.sourceVideoId.isNullOrBlank() }
            .groupBy { playbackKey(it.fileName().substringBeforeLast('.', "")) }
    }

    fun playableMatch(track: Track): LocalMediaSource? {
        if (track.isOffline || track.live || tracks.isEmpty()) return null
        val sourceVideoId = youtubeVideoIdFromUrl(track.videoUrl)
        if (sourceVideoId.isEmpty() && track.videoUrl.isNotBlank()) return null
        if (sourceVideoId.isNotEmpty()) {
            bySourceVideoId[sourceVideoId]?.firstNotNullOfOrNull { it.playableSource() }?.let { return it }
        }
        return matchByMetadata(track)
    }

    private fun matchByMetadata(track: Track): LocalMediaSource? {
        val title = playbackKey(track.title)
        val artist = playbackKey(track.artist)
        if (title.isEmpty() || artist.isEmpty()) return null
        val album = playbackKey(track.album)
        val filenameKey = playbackKey("${androidExportPart(track.artist)} - ${androidExportPart(track.title)}")
        val byFileName = byExportFileName[filenameKey].orEmpty().asSequence().filter { local ->
            val inferred = AudioTagReader.fromFileName(local.fileName())
            (local.title == inferred.title || playbackKey(local.title) == title) &&
                (local.artist == inferred.artist || playbackKey(local.artist) == artist)
        }
        return (byTitleAndArtist[title to artist].orEmpty().asSequence() + byFileName)
            .distinctBy { it.path }
            .filter { local ->
                local.sourceVideoId.isNullOrBlank() &&
                    (album.isEmpty() || local.album.isBlank() || playbackKey(local.album) == album) &&
                    local.durationMs > 0L &&
                    (track.durationMs <= 0L || abs(track.durationMs - local.durationMs) <= MATCH_DURATION_TOLERANCE_MS)
            }
            .mapNotNull { it.playableSource() }
            .take(2)
            .toList()
            .singleOrNull()
    }

    private fun LocalTrack.fileName(): String = runCatching { Path.of(path).fileName?.toString().orEmpty() }
        .getOrDefault("")

    private fun LocalTrack.playableSource(): LocalMediaSource? {
        val file = runCatching { Path.of(path) }.getOrNull() ?: return null
        if (!file.isAbsolute) return null
        val attributes = try {
            Files.readAttributes(file, BasicFileAttributes::class.java)
        } catch (_: IOException) {
            return null
        }
        if (!attributes.isRegularFile || !Files.isReadable(file)) return null
        if (fileSize > 0L && attributes.size() != fileSize) return null
        if (modifiedAtMs > 0L && attributes.lastModifiedTime().toMillis() != modifiedAtMs) return null
        return LocalMediaSource(
            url = file.toUri().toASCIIString(),
            label = qualityLabel.ifBlank { "Local" },
            sizeBytes = attributes.size(),
            durationMs = durationMs,
            savedAtMs = attributes.lastModifiedTime().toMillis()
        )
    }

    fun search(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): List<LocalTrack> {
        val terms = searchTerms(query)
        if (terms.isEmpty()) return emptyList()
        val matches = ArrayList<Pair<Int, LocalTrack>>()
        entries.forEach { entry ->
            val score = score(entry, terms)
            if (score > 0) matches.add(score to entry.track)
        }
        return matches
            .sortedWith(compareByDescending<Pair<Int, LocalTrack>> { it.first }.thenBy { it.second.title })
            .take(limit)
            .map { it.second }
    }

    fun searchFolders(query: String): List<LocalFolderNode> {
        val terms = searchTerms(query)
        if (terms.isEmpty()) return emptyList()
        val matchingTracks = entries.filter { score(it, terms) > 0 }.mapTo(HashSet()) { it.track.path }
        val matches = ArrayList<LocalFolderNode>()
        fun visit(folder: LocalFolderNode, parentPath: String) {
            val libraryPath = "$parentPath/${folder.name.lowercase(Locale.ROOT)}"
            if (terms.all { it in libraryPath } || folder.ownTracks.any { it.path in matchingTracks }) matches += folder
            folder.subfolders.forEach { visit(it, libraryPath) }
        }
        folderTree.roots.forEach { visit(it, "") }
        return matches
    }

    private fun searchTerms(query: String): List<String> =
        query.lowercase(Locale.ROOT).split(' ').filter { it.isNotBlank() }

    fun albumTracks(key: String): List<LocalTrack> = tracks.filter {
        LocalMusicIdentity.albumKey(it.album, it.effectiveAlbumArtist) == key
    }

    fun artistTracks(key: String): List<LocalTrack> = tracks.filter {
        LocalMusicIdentity.normalizeKey(it.effectiveAlbumArtist) == key ||
            LocalMusicIdentity.normalizeKey(it.artist) == key
    }

    private fun score(entry: Entry, terms: List<String>): Int {
        var total = 0
        terms.forEach { term ->
            val termScore = when {
                entry.title.startsWith(term) -> 6
                entry.artist.startsWith(term) -> 5
                entry.album.startsWith(term) -> 4
                entry.title.contains(term) -> 3
                entry.artist.contains(term) -> 2
                entry.album.contains(term) -> 1
                else -> return 0
            }
            total += termScore
        }
        return total
    }

    private fun buildAlbums(): List<LocalAlbum> {
        val grouped = LinkedHashMap<String, MutableList<LocalTrack>>()
        tracks.forEach { track ->
            if (track.album.isBlank()) return@forEach
            val key = LocalMusicIdentity.albumKey(track.album, track.effectiveAlbumArtist)
            grouped.getOrPut(key) { ArrayList() }.add(track)
        }
        return grouped.map { (key, items) ->
            val reference = items.first()
            LocalAlbum(
                key = key,
                title = reference.album,
                albumArtist = reference.effectiveAlbumArtist,
                year = items.maxOf { it.year },
                artworkPath = items.firstOrNull { it.artworkPath.isNotBlank() }?.artworkPath.orEmpty(),
                trackCount = items.size,
                durationMs = items.sumOf { it.durationMs }
            )
        }.sortedWith(
            compareBy(
                { it.albumArtist.lowercase(Locale.ROOT) },
                { it.title.lowercase(Locale.ROOT) }
            )
        )
    }

    private fun buildArtists(): List<LocalArtist> {
        val grouped = LinkedHashMap<String, MutableList<LocalTrack>>()
        tracks.forEach { track ->
            val name = track.effectiveAlbumArtist
            if (name.isBlank()) return@forEach
            grouped.getOrPut(LocalMusicIdentity.normalizeKey(name)) { ArrayList() }.add(track)
        }
        return grouped.map { (key, items) ->
            LocalArtist(
                key = key,
                name = items.first().effectiveAlbumArtist,
                artworkPath = items.firstOrNull { it.artworkPath.isNotBlank() }?.artworkPath.orEmpty(),
                trackCount = items.size,
                albumCount = items.mapTo(HashSet()) { LocalMusicIdentity.normalizeKey(it.album) }
                    .count { it.isNotBlank() }
            )
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 120
        private const val MATCH_DURATION_TOLERANCE_MS = 3_000L
        private const val ANDROID_FILE_NAME_PART_LIMIT = 120
        private val FILE_NAME_RESERVED_CHARACTERS = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
        private val WHITESPACE = Regex("\\s+")

        private fun androidExportPart(value: String): String = value.trim()
            .replace(FILE_NAME_RESERVED_CHARACTERS, " ")
            .replace(WHITESPACE, " ")
            .take(ANDROID_FILE_NAME_PART_LIMIT)
            .trim('.', ' ')

        private fun playbackKey(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFC)
            .replace(FILE_NAME_RESERVED_CHARACTERS, " ")
            .replace('_', ' ')
            .replace(WHITESPACE, " ")
            .trim('.', ' ')
            .lowercase(Locale.ROOT)

        val EMPTY = LocalLibraryIndex(emptyList(), emptyList(), emptyList())

        fun of(tracks: List<LocalTrack>, folders: List<LocalFolder> = emptyList()): LocalLibraryIndex {
            val available = tracks.filter { it.available }
            if (available.isEmpty()) return EMPTY
            return LocalLibraryIndex(
                tracks = available,
                entries = available.map { track ->
                    Entry(
                        track = track,
                        title = track.title.lowercase(Locale.ROOT),
                        artist = track.artist.lowercase(Locale.ROOT),
                        album = track.album.lowercase(Locale.ROOT)
                    )
                },
                folders = folders
            )
        }
    }
}
