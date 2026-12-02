package com.luc4n3x.levyra.data.lastfm

import android.content.Context
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

internal fun interleaveSimilarAlbums(perArtist: List<List<LastFmDiscoveryAlbum>>, limit: Int): List<LastFmDiscoveryAlbum> {
    val seen = HashSet<String>()
    val result = ArrayList<LastFmDiscoveryAlbum>()
    val deepest = perArtist.maxOfOrNull { it.size } ?: 0
    for (depth in 0 until deepest) {
        for (albums in perArtist) {
            val album = albums.getOrNull(depth) ?: continue
            if (seen.add("${album.artist}\u0000${album.title}".lowercase(Locale.ROOT))) result += album
            if (result.size >= limit) return result
        }
    }
    return result
}

internal fun pruneDiskCache(directory: File, maxFiles: Int, ttlMs: Long, now: Long = System.currentTimeMillis()) {
    val files = directory.listFiles { file -> file.isFile }?.sortedByDescending(File::lastModified) ?: return
    files.forEachIndexed { index, file ->
        if (index >= maxFiles || now - file.lastModified() !in 0 until ttlMs) file.delete()
    }
}

class LastFmSimilarAlbumsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val httpClient: OkHttpClient by lazy { LevyraHttpClientFactory.feeds(appContext) }
    private val cacheDir: File by lazy { File(appContext.cacheDir, CACHE_DIRECTORY) }
    private val memory = object : LinkedHashMap<String, List<LastFmDiscoveryAlbum>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<LastFmDiscoveryAlbum>>?): Boolean = size > MEMORY_LIMIT
    }

    suspend fun similarAlbums(artist: String): List<LastFmDiscoveryAlbum> = withContext(Dispatchers.IO) {
        val name = artist.trim()
        if (name.isBlank()) return@withContext emptyList()
        val key = name.lowercase(Locale.ROOT)
        synchronized(memory) { memory[key] }?.let { return@withContext it }
        readCache(key)?.let { stored ->
            synchronized(memory) { memory[key] = stored }
            return@withContext stored
        }
        val similar = page(name, "+similar", SIMILAR_PAGE_PREFIX)?.let(LastFmGenreDiscoveryParser::parseSimilarArtistsPage)
            ?.filterNot { it.equals(name, ignoreCase = true) }
            ?: return@withContext emptyList()
        val perArtist = coroutineScope {
            similar.take(SIMILAR_ARTISTS).map { similarArtist ->
                async { page(similarArtist, "+albums", ALBUMS_PAGE_PREFIX)?.let(LastFmGenreDiscoveryParser::parseAlbumsPage).orEmpty().take(ALBUMS_PER_ARTIST) }
            }.awaitAll()
        }
        interleaveSimilarAlbums(perArtist, ALBUM_LIMIT).also { albums ->
            if (albums.isNotEmpty()) {
                synchronized(memory) { memory[key] = albums }
                writeCache(key, albums)
            }
        }
    }

    private suspend fun page(artist: String, section: String, prefixBytes: Long): String? =
        fetchLastFmHtml(httpClient, lastFmArtistPageRequest(artist, section), prefixBytes)

    private fun cacheFile(key: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray(Charsets.UTF_8))
        return File(cacheDir, digest.joinToString("") { "%02x".format(it) } + ".json")
    }

    private fun readCache(key: String): List<LastFmDiscoveryAlbum>? = runCatching {
        val file = cacheFile(key)
        if (!file.isFile) return@runCatching null
        val json = JSONObject(file.readText())
        if (System.currentTimeMillis() - json.optLong("savedAtMs") !in 0 until CACHE_TTL_MS) return@runCatching null
        val items = json.optJSONArray("albums") ?: return@runCatching null
        (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            LastFmDiscoveryAlbum(item.optString("title"), item.optString("artist"), item.optString("image"))
                .takeIf { it.title.isNotBlank() && it.artist.isNotBlank() && it.imageUrl.startsWith("https://") }
        }.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun writeCache(key: String, albums: List<LastFmDiscoveryAlbum>) {
        runCatching {
            cacheDir.mkdirs()
            val payload = JSONObject()
                .put("savedAtMs", System.currentTimeMillis())
                .put("albums", JSONArray().apply {
                    albums.forEach { album -> put(JSONObject().put("title", album.title).put("artist", album.artist).put("image", album.imageUrl)) }
                })
            val target = cacheFile(key)
            val temporary = File(cacheDir, target.name + ".tmp")
            temporary.writeText(payload.toString())
            if (!temporary.renameTo(target)) {
                target.delete()
                temporary.renameTo(target)
            }
            pruneDiskCache(cacheDir, DISK_CACHE_FILES, CACHE_TTL_MS)
        }
    }

    private companion object {
        const val CACHE_DIRECTORY = "lastfm-similar-albums"
        const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
        const val SIMILAR_ARTISTS = 8
        const val ALBUMS_PER_ARTIST = 2
        const val ALBUM_LIMIT = 15
        const val MEMORY_LIMIT = 32
        const val DISK_CACHE_FILES = 64
        const val SIMILAR_PAGE_PREFIX = 112L * 1024L
        const val ALBUMS_PAGE_PREFIX = 64L * 1024L
    }
}
