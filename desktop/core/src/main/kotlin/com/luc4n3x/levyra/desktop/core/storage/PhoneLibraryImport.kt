package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

data class PhonePlaylist(val name: String, val tracks: List<Track>)

data class PhoneLibrary(
    val favorites: List<Track> = emptyList(),
    val playlists: List<PhonePlaylist> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val listeningEvents: List<ListeningEventRecord> = emptyList()
) {
    val isEmpty: Boolean get() = favorites.isEmpty() && playlists.isEmpty() && history.isEmpty() && listeningEvents.isEmpty()
}

data class PhoneImportResult(val favorites: Int, val playlists: Int, val history: Int)

object PhoneLibraryImport {
    private const val FAVORITES_ENTRY = "data/favorites.json"
    private const val PLAYLISTS_ENTRY = "data/playlists.json"
    private const val HISTORY_ENTRY = "data/history.json"
    private const val LEGACY_PAYLOAD_ENTRY = "payload.json"
    private const val MAX_ZIP_ENTRIES = 544
    private const val MAX_ENTRY_BYTES = 64L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 96L * 1024L * 1024L
    private const val MAX_LISTENED_MS = 24L * 60L * 60L * 1_000L
    private val wanted = setOf(FAVORITES_ENTRY, PLAYLISTS_ENTRY, HISTORY_ENTRY, LEGACY_PAYLOAD_ENTRY)
    private val json = Json { ignoreUnknownKeys = true }

    fun read(input: InputStream): PhoneLibrary {
        val entries = HashMap<String, ByteArray>()
        var count = 0
        var total = 0L
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                count += 1
                if (count > MAX_ZIP_ENTRIES) throw IOException("Too many backup entries")
                val bytes = readBounded(zip, MAX_ENTRY_BYTES)
                total += bytes.size
                if (total > MAX_TOTAL_BYTES) throw IOException("Backup too large")
                if (!entry.isDirectory && entry.name in wanted) entries[entry.name] = bytes
                zip.closeEntry()
            }
        }
        val legacy = entries[LEGACY_PAYLOAD_ENTRY]?.let { parse(it) as? JsonObject }
        val favorites = entries[FAVORITES_ENTRY]?.let(::parse) ?: legacy?.get("favorites")
        val playlists = entries[PLAYLISTS_ENTRY]?.let(::parse) ?: legacy?.get("playlists")
        val history = entries[HISTORY_ENTRY]?.let(::parse) ?: legacy?.get("history")
        if (favorites == null && playlists == null && history == null) throw IOException("Not a Levyra backup")
        val historyObjects = history.objects()
        return PhoneLibrary(
            favorites = favorites.objects().mapNotNull(::trackOf),
            playlists = playlists.objects().mapNotNull { playlist ->
                val name = playlist.text("name").trim()
                if (name.isEmpty()) null else PhonePlaylist(name, (playlist["tracks"] as? JsonArray).objects().mapNotNull(::trackOf))
            },
            history = historyObjects.mapNotNull { event ->
                val track = trackOf(event, idKey = "trackId") ?: return@mapNotNull null
                HistoryEntry(track, event.long("startedAt"), tracked = "listenedMs" in event)
            },
            listeningEvents = historyObjects.mapNotNull(::listeningEventOf)
        )
    }

    private fun listeningEventOf(event: JsonObject): ListeningEventRecord? {
        val trackId = event.text("trackId").trim()
        val startedAt = event.long("startedAt")
        if (trackId.isEmpty() || startedAt <= 0L || "listenedMs" !in event) return null
        return ListeningEventRecord(
            trackId = trackId,
            startedAt = startedAt,
            durationMs = event.long("listenedMs").coerceIn(0L, MAX_LISTENED_MS),
            genre = event.text("genre").trim()
        )
    }

    fun merge(current: LibraryData, phone: PhoneLibrary, maxHistory: Int, nowMillis: Long, newId: () -> String): Pair<LibraryData, PhoneImportResult> {
        val knownFavorites = current.favorites.mapTo(HashSet()) { it.id }
        val addedFavorites = phone.favorites.distinctBy { it.id }.filterNot { it.id in knownFavorites }
        var playlists = current.playlists
        var addedPlaylists = 0
        phone.playlists.forEach { incoming ->
            val existing = playlists.firstOrNull { it.name.equals(incoming.name, ignoreCase = true) }
            playlists = if (existing == null) {
                addedPlaylists += 1
                playlists + LocalPlaylist(newId(), incoming.name, nowMillis, incoming.tracks.distinctBy { it.id })
            } else {
                val known = existing.tracks.mapTo(HashSet()) { it.id }
                val merged = existing.copy(tracks = existing.tracks + incoming.tracks.distinctBy { it.id }.filterNot { it.id in known })
                playlists.map { if (it.id == existing.id) merged else it }
            }
        }
        val knownHistory = current.history.mapTo(HashSet()) { it.track.id }
        val entries = current.history + phone.history
        val playCounts = entries.groupingBy { it.track.id }
            .fold(0) { count, entry -> maxOf(count, entry.playCount) }
        val history = entries.sortedByDescending { it.playedAt }
            .distinctBy { it.track.id }
            .take(maxHistory)
            .map { it.copy(playCount = playCounts.getValue(it.track.id)) }
        val listeningEvents = (current.listeningEvents + phone.listeningEvents)
            .groupingBy { it.trackId to it.startedAt }
            .reduce { _, kept, other ->
                kept.copy(
                    durationMs = maxOf(kept.durationMs, other.durationMs),
                    genre = kept.genre.ifBlank { other.genre }
                )
            }
            .values
            .sortedByDescending { it.startedAt }
            .take(LibraryStore.MAX_LISTENING_EVENTS)
        val addedHistory = history.count { it.track.id !in knownHistory }
        val updated = current.copy(
            favorites = current.favorites + addedFavorites,
            playlists = playlists,
            history = history,
            listeningEvents = listeningEvents
        )
        return updated to PhoneImportResult(addedFavorites.size, addedPlaylists, addedHistory)
    }

    private fun trackOf(value: JsonObject, idKey: String = "id"): Track? {
        val id = value.text(idKey).trim()
        val videoUrl = value.text("videoUrl").trim()
        if (id.isEmpty() || !videoUrl.startsWith("https://", ignoreCase = true)) return null
        return Track(
            id = id,
            title = value.text("title"),
            artist = value.text("artist"),
            album = value.text("album"),
            videoUrl = videoUrl,
            artworkUrl = value.text("largeThumbnailUrl").ifBlank { value.text("thumbnailUrl") },
            durationMs = value.long("durationMs"),
            isrc = value.text("isrc"),
            genre = value.text("genre").trim()
        )
    }

    private fun parse(bytes: ByteArray): JsonElement = json.parseToJsonElement(bytes.toString(Charsets.UTF_8))

    private fun JsonElement?.objects(): List<JsonObject> = (this as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

    private fun JsonObject.text(key: String): String =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.long(key: String): Long =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.longOrNull ?: 0L

    private fun readBounded(input: InputStream, limit: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var read = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            read += count
            if (read > limit) throw IOException("Backup entry too large")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
