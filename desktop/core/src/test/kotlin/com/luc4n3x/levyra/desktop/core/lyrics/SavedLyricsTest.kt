package com.luc4n3x.levyra.desktop.core.lyrics

import com.luc4n3x.levyra.desktop.core.model.Track
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedLyricsTest {
    @get:Rule val temporary = TemporaryFolder()

    private val stream = Track("one", "Song", "Artist", videoUrl = Track.watchUrlOf("one"))
    private val requests = AtomicInteger()

    @Test
    fun `synced lyrics of a download are available offline after a restart`() = runBlocking {
        val download = download()
        val online = LyricsRepository(respondWith("""{"syncedLyrics":"[00:01.25]First\n[01:02.50]Second"}""")).lyricsFor(download)
        val offline = LyricsRepository(offline())

        assertEquals(online?.lines, offline.lyricsFor(download)?.lines)
        assertEquals(listOf(1_250L, 62_500L), offline.lyricsFor(download)?.lines?.map { it.timeMs })
        assertEquals(true, offline.lyricsFor(download)?.synced)
        assertEquals(0, requests.get())
    }

    @Test
    fun `a streamed track uses the lyrics saved with its download`() = runBlocking {
        val download = download()
        LyricsRepository(respondWith("""{"syncedLyrics":"[00:01.25]First"}""")).lyricsFor(download)

        val lyrics = LyricsRepository(offline(), completedDownload = { download }).lyricsFor(stream)

        assertEquals("First", lyrics?.lines?.single()?.text)
    }

    @Test
    fun `lyrics already seen while streaming are saved when the download ends`() = runBlocking {
        val download = download()
        val repository = LyricsRepository(respondWith("""{"syncedLyrics":"[00:01.25]First"}"""))
        repository.lyricsFor(stream)

        repository.lyricsFor(download)

        assertEquals("First", LyricsRepository(offline()).lyricsFor(download)?.lines?.single()?.text)
    }

    @Test
    fun `plain saved lyrics are replaced once synced ones are found`() = runBlocking {
        val download = download()
        LyricsRepository(respondWith("""{"plainLyrics":"First"}""")).lyricsFor(download)
        assertEquals(false, LyricsRepository(offline()).lyricsFor(download)?.synced)

        LyricsRepository(respondWith("""{"syncedLyrics":"[00:00.00]First"}""")).lyricsFor(download)

        assertEquals(true, LyricsRepository(offline()).lyricsFor(download)?.synced)
    }

    @Test
    fun `plain saved lyrics are looked up again once the connection is back`() = runBlocking {
        val download = download()
        LyricsRepository(respondWith("""{"plainLyrics":"First"}""")).lyricsFor(download)
        val online = respondWith("""{"syncedLyrics":"[00:01.25]First"}""")
        var connected = false
        val repository = LyricsRepository(online.newBuilder().apply {
            interceptors().add(0) { chain -> if (connected) chain.proceed(chain.request()) else throw IOException("offline") }
        }.build())
        assertEquals(false, repository.lyricsFor(download)?.synced)

        connected = true

        assertEquals(true, repository.lyricsFor(download)?.synced)
    }

    @Test
    fun `nothing is written when the download is deleted during the lookup`() = runBlocking {
        val download = download()
        val audio = java.nio.file.Path.of(download.offlinePath)
        val online = respondWith("""{"syncedLyrics":"[00:01.25]First"}""")
        val repository = LyricsRepository(online.newBuilder().apply {
            interceptors().add(0) { chain -> chain.proceed(chain.request()).also { Files.deleteIfExists(audio) } }
        }.build())

        repository.lyricsFor(download)

        assertFalse(Files.exists(savedLyricsPath(audio)))
    }

    @Test
    fun `an empty answer does not hide the saved lyrics`() = runBlocking {
        val download = download()
        Files.writeString(savedLyricsPath(java.nio.file.Path.of(download.offlinePath)), "Plain")

        val shown = LyricsRepository(respondWith("""{"syncedLyrics":"[ar:Artist]","plainLyrics":""}""")).lyricsFor(download)

        assertEquals("Plain", shown?.lines?.single()?.text)
    }

    @Test
    fun `a failed save leaves no temporary file behind`() = runBlocking {
        val download = download()
        val target = savedLyricsPath(java.nio.file.Path.of(download.offlinePath))
        Files.write(Files.createDirectory(target).resolve("blocker"), byteArrayOf(1))

        val shown = LyricsRepository(respondWith("""{"syncedLyrics":"[00:01.25]First"}""")).lyricsFor(download)

        assertEquals("First", shown?.lines?.single()?.text)
        assertEquals(emptyList<String>(), target.parent.toFile().list().orEmpty().filter { it.endsWith(".part") })
    }

    @Test
    fun `nothing is written next to the user's own files`() = runBlocking {
        val own = download().copy(videoUrl = "")
        LyricsRepository(respondWith("""{"syncedLyrics":"[00:01.25]First"}""")).lyricsFor(own)

        assertFalse(Files.exists(savedLyricsPath(java.nio.file.Path.of(own.offlinePath))))
        assertNull(LyricsRepository(offline()).lyricsFor(own))
    }

    private fun download(): Track {
        val audio = Files.write(temporary.newFolder().toPath().resolve("Artist - Song [1a].m4a"), byteArrayOf(1))
        return stream.copy(offlinePath = audio.toString())
    }

    private fun offline() = OkHttpClient.Builder().addInterceptor {
        requests.incrementAndGet()
        throw IOException("offline")
    }.build()

    private fun respondWith(body: String) = OkHttpClient.Builder().addInterceptor { chain ->
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(body.toResponseBody()).build()
    }.build()
}
