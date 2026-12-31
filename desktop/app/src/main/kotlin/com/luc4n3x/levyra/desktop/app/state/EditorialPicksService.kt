package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.data.editorial.bytesWithin
import com.luc4n3x.levyra.data.editorial.EditorialCoverCleanup
import com.luc4n3x.levyra.data.editorial.EditorialPickCatalog
import com.luc4n3x.levyra.data.editorial.EditorialPickPlaylist
import com.luc4n3x.levyra.data.editorial.EditorialPickSource
import com.luc4n3x.levyra.data.editorial.EditorialPicksClient
import com.luc4n3x.levyra.data.editorial.isYoutubeChartVideoPlaylist
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.moods.MoodPlaylist
import com.luc4n3x.levyra.desktop.core.moods.MoodShelf
import com.luc4n3x.levyra.ui.i18n.editorialPickLabel
import com.luc4n3x.levyra.ui.i18n.editorialPickTitle
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import javax.imageio.ImageIO
import okhttp3.Request

class EditorialPicksService(http: OkHttpClient, private val coverDirectory: Path) {
    private val http = http.newBuilder().callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS).build()
    private val client = EditorialPicksClient(this.http)
    private val memory = ConcurrentHashMap<String, EditorialPickPlaylist>()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val fetchPermit = Semaphore(1)

    suspend fun cards(languageTag: String, country: String): List<MoodPlaylist> = coroutineScope {
        EditorialPickCatalog.sources(languageTag, country).map { source ->
            async { runCatchingKeepingCancellation { card(source, languageTag) } }
        }.awaitAll().filterNotNull()
    }

    suspend fun tracks(playlistId: String): List<Track>? {
        val source = EditorialPickSource.parse(playlistId) ?: return null
        return playlist(source)?.tracks?.map { track ->
            Track(
                id = "editorial-" + digest("${track.title}|${track.artist}".lowercase(Locale.ROOT)),
                title = track.title,
                artist = track.artist,
                album = track.album,
                videoUrl = "",
                artworkUrl = track.artworkUrl,
                durationMs = track.durationMs,
                explicit = track.explicit.takeIf { it }
            )
        }.orEmpty()
    }

    private suspend fun card(source: EditorialPickSource, languageTag: String): MoodPlaylist? {
        val playlist = playlist(source) ?: return null
        val lead = playlist.tracks.firstOrNull() ?: return null
        val title = editorialPickTitle(source.pick, languageTag)
        return MoodPlaylist(id = source.playlistId, title = title, subtitle = editorialPickLabel(source.pick, languageTag), artworkUrl = cover(source.playlistId, playlist.coverUrl, lead.artworkUrl))
    }

    private suspend fun playlist(source: EditorialPickSource): EditorialPickPlaylist? = withContext(Dispatchers.IO) {
        locks.getOrPut(source.cacheKey) { Mutex() }.withLock {
            val cached = memory[source.cacheKey]
            if (cached?.isFresh() == true) return@withLock cached
            val fetched = fetchPermit.withPermit { runCatchingKeepingCancellation { client.fetch(source) } }
            if (fetched == null || fetched.tracks.isEmpty()) return@withLock cached
            EditorialPickPlaylist(System.currentTimeMillis(), fetched.tracks, fetched.coverUrl).also { memory[source.cacheKey] = it }
        }
    }

    private suspend fun cover(playlistId: String, coverUrl: String, fallbackUrl: String): String = withContext(Dispatchers.IO) {
        if (!coverUrl.startsWith("https://")) return@withContext fallbackUrl
        val name = digest("playlist|$playlistId")
        val file = coverDirectory.resolve("$name.jpg")
        val marker = coverDirectory.resolve("$name.source")
        val sourceKey = digest("$COVER_VERSION|$coverUrl")
        if (Files.isRegularFile(file) && runCatching { Files.readString(marker) }.getOrNull() == sourceKey) return@withContext "${file.toUri()}?v=$sourceKey"
        val image = runCatchingKeepingCancellation { download(coverUrl)?.let { ImageIO.read(ByteArrayInputStream(it)) } } ?: return@withContext fallbackUrl
        val written = runCatchingKeepingCancellation {
            val cleaned = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
            val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
            EditorialCoverCleanup.removeBadge(pixels, image.width, image.height)
            cleaned.setRGB(0, 0, image.width, image.height, pixels, 0, image.width)
            Files.createDirectories(coverDirectory)
            val temporary = coverDirectory.resolve(file.fileName.toString() + ".tmp")
            ImageIO.write(cleaned, "jpg", temporary.toFile()) && run {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
                Files.writeString(marker, sourceKey)
                true
            }
        } ?: false
        if (written) "${file.toUri()}?v=$sourceKey" else fallbackUrl
    }

    private fun download(url: String): ByteArray? {
        if (!url.startsWith("https://")) return null
        return http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) null else response.body.bytesWithin(MAX_ARTWORK_BYTES)
        }
    }

    private inline fun <T> runCatchingKeepingCancellation(block: () -> T): T? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).take(12).joinToString("") { "%02x".format(it) }

    private companion object {
        const val CALL_TIMEOUT_S = 25L
        const val COVER_VERSION = 5
        const val MAX_ARTWORK_BYTES = 4L * 1024L * 1024L
    }
}

fun withEditorialPicks(shelves: List<MoodShelf>, picks: List<MoodPlaylist>): List<MoodShelf> {
    if (picks.isEmpty() || shelves.isEmpty()) return shelves
    val target = shelves.indexOfFirst { shelf -> shelf.playlists.any { isYoutubeChartVideoPlaylist(it.id) } }
    if (target < 0) {
        val first = shelves.first()
        return listOf(first.copy(playlists = first.playlists.toMutableList().apply { addAll(minOf(FALLBACK_INDEX, size), picks) })) + shelves.drop(1)
    }
    return shelves.mapIndexed { index, shelf ->
        val position = shelf.playlists.indexOfFirst { isYoutubeChartVideoPlaylist(it.id) }
        if (position < 0) return@mapIndexed shelf
        val kept = shelf.playlists.filterNot { isYoutubeChartVideoPlaylist(it.id) }
        shelf.copy(playlists = if (index == target) kept.toMutableList().apply { addAll(minOf(position, size), picks) } else kept)
    }
}

fun refreshedEditorialPicks(shelves: List<MoodShelf>, picks: List<MoodPlaylist>): List<MoodShelf> {
    val byId = picks.associateBy { it.id }
    val refreshed = shelves.map { shelf -> shelf.copy(playlists = shelf.playlists.map { byId[it.id] ?: it }) }
    val shownIds = shelves.flatMapTo(HashSet()) { shelf -> shelf.playlists.map { it.id } }
    return withEditorialPicks(refreshed, picks.filterNot { it.id in shownIds })
}

private const val FALLBACK_INDEX = 2
