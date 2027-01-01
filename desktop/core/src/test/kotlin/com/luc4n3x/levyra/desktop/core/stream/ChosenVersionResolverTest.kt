package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.PreferredCodec
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.model.videoId
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChosenVersionResolverTest {
    @get:Rule val temporary = TemporaryFolder()
    private val song = Track("official001", "Road", "North Wind", videoUrl = Track.watchUrlOf("official001"), artworkUrl = "cover")
    private val youtube = RecordingResolver("youtube")
    private val official = RecordingResolver("official")
    private lateinit var versions: AudioVersionStore
    private lateinit var resolver: ChosenVersionResolver

    @Before
    fun open() {
        versions = AudioVersionStore.create(AppPaths(temporary.root.toPath()))
        resolver = ChosenVersionResolver(youtube, official, versions)
    }

    @Test
    fun withoutAChoiceTheUsualResolverAnswers() {
        assertEquals("official:official001", resolve().url)
        assertEquals("", resolve().chosenVideoId)
        resolver.invalidate(song)
        assertTrue(youtube.calls.isEmpty())
        assertEquals(listOf("resolve official001", "resolve official001", "invalidate official001"), official.calls)
    }

    @Test
    fun aChosenUploadPlaysUnderTheSongsOwnDetails() {
        versions.choose(song, "olderCopy01")
        val resolved = resolve()
        assertEquals("youtube:olderCopy01", resolved.url)
        assertEquals("olderCopy01", resolved.chosenVideoId)
        assertEquals(listOf("Road", "North Wind", "cover"), listOf(resolved.title, resolved.artist, resolved.artworkUrl))
        resolver.invalidate(song)
        assertEquals(listOf("resolve olderCopy01", "invalidate olderCopy01"), youtube.calls)
        assertTrue(official.calls.isEmpty())
    }

    @Test
    fun aRemovedUploadReturnsToTheOfficialOne() {
        versions.choose(song, "olderCopy01")
        youtube.failure = IOException("removed")
        assertEquals("official:official001", resolve().url)
        assertEquals("official:official001", resolve().url)
        assertEquals(1, youtube.calls.size)
    }

    @Test
    fun anOutageKeepsTheChoice() {
        versions.choose(song, "olderCopy01")
        youtube.failure = IOException("offline")
        official.failure = IOException("offline")
        assertThrows(IOException::class.java) { resolve() }
        youtube.failure = null
        assertEquals("youtube:olderCopy01", resolve().url)
    }

    @Test
    fun anUploadSetAsideReturnsWhenTheOfficialOneFailsToo() {
        versions.choose(song, "olderCopy01")
        versions.markUnavailable("olderCopy01")
        official.failure = CancellationException("skipped")
        assertThrows(CancellationException::class.java) { resolve() }
        assertNull(versions.choiceFor(song))
        official.failure = IOException("offline")
        assertThrows(IOException::class.java) { resolve() }
        assertEquals("youtube:olderCopy01", resolve().url)
    }

    @Test
    fun aCancelledLookupDoesNotFallBack() {
        versions.choose(song, "olderCopy01")
        youtube.failure = CancellationException("skipped")
        assertThrows(CancellationException::class.java) { resolve() }
        assertTrue(official.calls.isEmpty())
    }

    private fun resolve() = runBlocking { resolver.resolve(song, AudioQuality.HIGH, PreferredCodec.AUTO) }

    private class RecordingResolver(private val name: String) : StreamResolver {
        val calls = mutableListOf<String>()
        var failure: Exception? = null
        override suspend fun resolve(track: Track, quality: AudioQuality, codec: PreferredCodec): ResolvedAudio {
            calls += "resolve ${track.videoId}"
            failure?.let { throw it }
            return ResolvedAudio("$name:${track.videoId}", "AAC", 0L, 200_000L, "upload cover", "Upload title", "Upload channel")
        }
        override fun invalidate(track: Track) { calls += "invalidate ${track.videoId}" }
    }
}
