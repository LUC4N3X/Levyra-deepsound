package com.luc4n3x.levyra.nexus.spotify

import com.luc4n3x.levyra.nexus.playlistimport.BoundedJson
import com.luc4n3x.levyra.nexus.playlistimport.ImportedPlaylistDescriptor
import com.luc4n3x.levyra.nexus.playlistimport.ImportedTrackIdentity
import com.luc4n3x.levyra.nexus.playlistimport.MAX_PLAYLIST_IMPORT_TRACKS
import com.luc4n3x.levyra.nexus.playlistimport.ParsedPlaylist
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistImportCompleteness
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistImportSource
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistParseException
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistParseFailure
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistTextParsers
import com.luc4n3x.levyra.nexus.playlistimport.jsonArray
import com.luc4n3x.levyra.nexus.playlistimport.jsonObject
import com.luc4n3x.levyra.nexus.playlistimport.string
import java.io.ByteArrayOutputStream
import com.luc4n3x.levyra.nexus.playlistimport.long
import java.io.InputStream
import java.util.zip.ZipInputStream

data class SpotifyExportContents(
    val liked: ParsedPlaylist?,
    val playlists: List<ParsedPlaylist>
) {
    val isEmpty: Boolean get() = liked == null && playlists.isEmpty()
}

object SpotifyDataExport {
    const val MAX_ARCHIVE_BYTES = 256L * 1024 * 1024
    const val MAX_ENTRY_BYTES = 8L * 1024 * 1024
    const val MAX_ENTRIES = 512
    const val MAX_PLAYLISTS = 2_000

    private val trackUri = Regex("^spotify:track:([A-Za-z0-9]{22})$")
    private val relevantName = Regex("(^|/)(YourLibrary|Playlist\\d*)\\.json$", RegexOption.IGNORE_CASE)

    fun isRelevantFileName(name: String): Boolean = relevantName.containsMatchIn(name.replace('\\', '/'))

    fun read(input: InputStream, checkActive: () -> Unit = {}): SpotifyExportContents {
        val stream = input.buffered()
        stream.mark(2)
        val zip = stream.read() == 80 && stream.read() == 75
        stream.reset()
        val files = if (zip) readZip(stream, checkActive) else listOf(
            "export.json" to readBounded(stream, MAX_ENTRY_BYTES, checkActive).toString(Charsets.UTF_8)
        )
        checkActive()
        return parse(files, checkActive)
    }

    private fun tooLarge(): Nothing = throw PlaylistParseException(PlaylistParseFailure.TOO_LARGE, "Spotify export exceeds import limits")

    fun parse(files: List<Pair<String, String>>, checkActive: () -> Unit = {}): SpotifyExportContents {
        var liked: ParsedPlaylist? = null
        val playlists = ArrayList<ParsedPlaylist>()
        for ((name, text) in files.sortedBy { it.first }) {
            checkActive()
            val root = BoundedJson.parseOrNull(text.removePrefix("\uFEFF")).jsonObject()
            if (root == null) {
                if (isRelevantFileName(name) || name == "export.json") throw PlaylistParseException(PlaylistParseFailure.MALFORMED, "Invalid Spotify export")
                continue
            }
            root["tracks"].jsonArray()?.let { raw ->
                val parsed = likedTracks(raw)
                if (parsed.isNotEmpty() && liked == null) liked = likedPlaylist(parsed, raw.size)
            }
            root["playlists"].jsonArray()?.forEach { raw ->
                checkActive()
                if (playlists.size >= MAX_PLAYLISTS) tooLarge()
                playlist(raw.jsonObject() ?: return@forEach, playlists.size)?.let(playlists::add)
            }
        }
        val contents = SpotifyExportContents(liked, playlists)
        if (contents.isEmpty) throw PlaylistParseException(PlaylistParseFailure.NO_TRACKS, "Spotify export contains no tracks")
        return contents
    }

    fun readZip(input: InputStream, checkActive: () -> Unit = {}): List<Pair<String, String>> {
        val files = ArrayList<Pair<String, String>>()
        var total = 0L
        var entries = 0
        var retained = 0L
        val skipBuffer = ByteArray(16 * 1024)
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (++entries > MAX_ENTRIES) throw PlaylistParseException(PlaylistParseFailure.TOO_LARGE, "Spotify export archive has too many entries")
                if (entry.isDirectory || !isRelevantFileName(entry.name)) {
                    while (true) {
                        checkActive()
                        val size = zip.read(skipBuffer)
                        if (size < 0) break
                        total += size
                        if (total > MAX_ARCHIVE_BYTES) tooLarge()
                    }
                    continue
                }
                val bytes = readBounded(zip, MAX_ENTRY_BYTES, checkActive)
                retained += bytes.size
                if (retained > 24L * 1024 * 1024) tooLarge()
                total += bytes.size
                if (total > MAX_ARCHIVE_BYTES) throw PlaylistParseException(PlaylistParseFailure.TOO_LARGE, "Spotify export archive is too large")
                files += entry.name to bytes.toString(Charsets.UTF_8)
            }
        }
        return files
    }

    private fun readBounded(stream: InputStream, limit: Long, checkActive: () -> Unit): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var read = 0L
        while (true) {
            checkActive()
            val count = stream.read(buffer)
            if (count < 0) break
            read += count
            if (read > limit) throw PlaylistParseException(PlaylistParseFailure.TOO_LARGE, "Spotify export entry is too large")
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun likedTracks(raw: List<Any?>): List<ImportedTrackIdentity> {
        val tracks = ArrayList<ImportedTrackIdentity>()
        for (entry in raw) {
            if (tracks.size >= MAX_PLAYLIST_IMPORT_TRACKS) tooLarge()
            val item = entry.jsonObject() ?: continue
            identity(item.string("track"), item.string("artist"), item.string("album"), item.string("uri"), item)?.let(tracks::add)
        }
        return tracks
    }

    private fun likedPlaylist(tracks: List<ImportedTrackIdentity>, total: Int): ParsedPlaylist = ParsedPlaylist(
        descriptor = ImportedPlaylistDescriptor(PlaylistImportSource.SPOTIFY_LIBRARY, "liked", declaredTrackCount = total),
        skippedRows = total - tracks.size,
        tracks = tracks.mapIndexed { index, track -> track.copy(position = index) },
        completeness = PlaylistImportCompleteness.Complete
    )

    private fun playlist(root: Map<String, Any?>, index: Int): ParsedPlaylist? {
        val items = root["items"].jsonArray() ?: return null
        val tracks = ArrayList<ImportedTrackIdentity>()
        for (entry in items) {
            if (tracks.size >= MAX_PLAYLIST_IMPORT_TRACKS) tooLarge()
            val wrapper = entry.jsonObject() ?: continue
            val track = wrapper["track"].jsonObject()
            val local = wrapper["localTrack"].jsonObject()
            val parsed = when {
                track != null -> identity(track.string("trackName", "name"), track.string("artistName", "artist"), track.string("albumName", "album"), track.string("trackUri", "uri"), track)
                local != null -> identity(local.string("name", "trackName", "track"), local.string("artist", "artistName"), local.string("album", "albumName"), "")
                else -> null
            }
            parsed?.let(tracks::add)
        }
        if (tracks.isEmpty()) return null
        return ParsedPlaylist(
            descriptor = ImportedPlaylistDescriptor(
                source = PlaylistImportSource.SPOTIFY_LIBRARY,
                sourceId = root.string("playlistUri", "uri").removePrefix("spotify:playlist:")
                    .takeIf { it.matches(Regex("[A-Za-z0-9]{22}")) } ?: "export-$index",
                title = root.string("name").ifBlank { "Playlist ${index + 1}" },
                description = root.string("description"),
                declaredTrackCount = items.size
            ),
            skippedRows = items.size - tracks.size,
            tracks = tracks.mapIndexed { position, track -> track.copy(position = position) },
            completeness = PlaylistImportCompleteness.Complete
        )
    }

    private fun identity(title: String, artist: String, album: String, uri: String, metadata: Map<String, Any?> = emptyMap()): ImportedTrackIdentity? {
        if (title.isBlank()) return null
        return ImportedTrackIdentity(
            position = 0,
            title = title,
            artists = PlaylistTextParsers.splitArtists(artist),
            album = album,
            durationMs = (metadata.long("duration_ms") ?: metadata.long("durationMs") ?: 0L).coerceIn(0L, 86_400_000L),
            isrc = metadata.string("isrc"),
            sourceTrackId = trackUri.find(uri)?.groupValues?.get(1).orEmpty()
        )
    }
}
