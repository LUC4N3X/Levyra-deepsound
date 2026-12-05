package com.luc4n3x.levyra.data.editorial

import android.content.Context
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.domain.Track
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import timber.log.Timber

internal class EditorialPicksRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val client: EditorialPicksClient by lazy {
        EditorialPicksClient(LevyraHttpClientFactory.general(appContext).newBuilder().callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS).build())
    }
    private val cacheDir: File by lazy { File(appContext.cacheDir, CACHE_DIRECTORY) }
    private val memory = ConcurrentHashMap<String, EditorialPickPlaylist>()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val fetchPermit = Semaphore(1)

    suspend fun cached(source: EditorialPickSource): EditorialPickPlaylist? =
        withContext(Dispatchers.IO) { read(source.cacheKey) }

    suspend fun playlist(source: EditorialPickSource): EditorialPickPlaylist? = withContext(Dispatchers.IO) {
        val key = source.cacheKey
        locks.getOrPut(key) { Mutex() }.withLock {
            val cached = read(key)
            if (cached?.isFresh() == true) return@withLock cached
            val fetched = try {
                fetchPermit.withPermit { client.fetch(source) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Editorial pick refresh failed")
                null
            }
            if (fetched == null || fetched.tracks.isEmpty()) return@withLock cached
            EditorialPickPlaylist(System.currentTimeMillis(), fetched.tracks, fetched.coverUrl).also { write(key, it) }
        }
    }

    private fun read(key: String): EditorialPickPlaylist? {
        memory[key]?.let { return it }
        val file = File(cacheDir, "$key.json")
        if (!file.isFile || file.length() > MAX_CACHE_BYTES) return null
        return runCatching { EditorialPickCodec.decode(file.readText()) }.getOrNull()?.also { memory[key] = it }
    }

    private fun write(key: String, playlist: EditorialPickPlaylist) {
        memory[key] = playlist
        runCatching {
            cacheDir.mkdirs()
            val target = File(cacheDir, "$key.json")
            val temporary = File(cacheDir, "$key.json.tmp")
            temporary.writeText(EditorialPickCodec.encode(playlist))
            if (!temporary.renameTo(target)) {
                target.delete()
                temporary.renameTo(target)
            }
        }.onFailure { error -> Timber.w(error, "Editorial pick cache write failed") }
    }

    companion object {
        private const val CACHE_DIRECTORY = "editorial-picks"
        private const val CALL_TIMEOUT_S = 25L
        private const val MAX_CACHE_BYTES = 512L * 1024L

        @Volatile
        private var instance: EditorialPicksRepository? = null

        fun get(context: Context): EditorialPicksRepository =
            instance ?: synchronized(this) { instance ?: EditorialPicksRepository(context).also { instance = it } }
    }
}

internal const val EDITORIAL_TRACK_SOURCE = "Editorial Picks"

internal fun EditorialPlaylistTrack.toTrack(): Track {
    val digest = MessageDigest.getInstance("SHA-256").digest("$title|$artist".lowercase(Locale.ROOT).toByteArray())
    val seed = digest.take(4).fold(0) { acc, byte -> (acc shl 8) or (byte.toInt() and 0xFF) } and Int.MAX_VALUE
    return Track(
        id = "editorial-" + digest.take(8).joinToString("") { "%02x".format(it) },
        title = title,
        artist = artist.ifBlank { "Various Artists" },
        album = album,
        durationMs = durationMs,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = artworkUrl,
        largeThumbnailUrl = artworkUrl,
        source = EDITORIAL_TRACK_SOURCE,
        moodTags = setOf("chart"),
        energy = 70,
        vocal = 55,
        replayScore = 80,
        cacheScore = 70,
        accentStart = 0xFF000000.toInt() or (seed and 0xFFFFFF),
        accentEnd = 0xFF000000.toInt() or ((seed ushr 8) and 0xFFFFFF),
        explicit = explicit
    )
}
