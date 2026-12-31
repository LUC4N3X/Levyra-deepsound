package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.Track
import java.nio.file.Files
import java.nio.file.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LibraryStoreTest {

    private lateinit var directory: Path

    private val track = Track(
        id = "abc",
        title = "Titolo",
        artist = "Artista",
        videoUrl = "https://www.youtube.com/watch?v=abc"
    )

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("levyra-library")
    }

    @After
    fun tearDown() {
        directory.toFile().deleteRecursively()
    }

    private fun newStore(clock: () -> Long = { 1_000L }): LibraryStore = LibraryStore(
        store = JsonFileStore(
            file = directory.resolve("library.json"),
            serializer = LibraryData.serializer(),
            defaultValue = { LibraryData() }
        ),
        nowMillis = clock
    )

    @Test
    fun `library import is additive and idempotent after reload`() {
        val store = newStore()
        store.toggleFavorite(track)
        val old = store.createPlaylist("Previous")
        store.addToPlaylist(old, listOf(track))
        val next = track.copy(id = "next")
        assertEquals(1, store.importTracks("liked", "Likes", true, listOf(next, track, next)))
        assertEquals(2, store.importTracks("spotify-1", "New", false, listOf(next, track, next)))
        val reopened = newStore()
        assertEquals(0, reopened.importTracks("spotify-1", "New", false, listOf(next, track)))
        assertEquals(listOf(next, track), reopened.current.favorites)
        assertEquals(listOf(track), reopened.current.playlists.single { it.id == old }.tracks)
        assertEquals(listOf(next, track), reopened.current.playlists.single { it.id == "spotify-1" }.tracks)
        val recovered = track.copy(id = "recovered")
        assertEquals(1, reopened.importTracks("spotify-1", "New", false, listOf(next, recovered, track)))
        assertEquals(listOf(next, recovered, track), newStore().current.playlists.single { it.id == "spotify-1" }.tracks)
    }

    @Test
    fun `favorites toggle and persist`() {
        val store = newStore()
        store.toggleFavorite(track)
        assertTrue(store.isFavorite("abc"))

        val reloaded = newStore()
        assertTrue(reloaded.isFavorite("abc"))

        reloaded.toggleFavorite(track)
        assertFalse(reloaded.isFavorite("abc"))
        assertFalse(newStore().isFavorite("abc"))
    }

    @Test
    fun `playlists accept unique tracks only`() {
        val store = newStore()
        val playlistId = store.createPlaylist("  Preferiti estate ")
        store.addToPlaylist(playlistId, listOf(track, track))
        store.addToPlaylist(playlistId, listOf(track))

        val playlist = store.current.playlists.single()
        assertEquals("Preferiti estate", playlist.name)
        assertEquals(1, playlist.tracks.size)

        store.removeFromPlaylist(playlistId, "abc")
        assertTrue(store.current.playlists.single().tracks.isEmpty())

        store.deletePlaylist(playlistId)
        assertTrue(store.current.playlists.isEmpty())
    }

    @Test
    fun `addToPlaylist reports the added count and honors the duplicates policy`() {
        val store = newStore()
        val playlistId = store.createPlaylist("Weekly")
        val other = track.copy(id = "def")

        assertEquals(2, store.addToPlaylist(playlistId, listOf(track, track, other)))
        assertEquals(0, store.addToPlaylist(playlistId, listOf(track), skipDuplicates = true))
        assertEquals(1, store.addToPlaylist(playlistId, listOf(track), skipDuplicates = false))
        assertEquals(3, store.current.playlists.single().tracks.size)
        assertEquals(0, store.addToPlaylist("missing", listOf(track)))

        store.removeFromPlaylist(playlistId, track.id, occurrence = 1)
        assertEquals(listOf(track.id, other.id), store.current.playlists.single().tracks.map { it.id })
    }

    @Test
    fun `history keeps the latest entry first without duplicates`() {
        var now = 10L
        val store = newStore { now }
        val other = track.copy(id = "def", title = "Altro")

        store.recordPlayback(track)
        now = 20L
        store.recordPlayback(other)
        now = 30L
        store.recordPlayback(track)

        val history = store.current.history
        assertEquals(2, history.size)
        assertEquals("abc", history.first().track.id)
        assertEquals(30L, history.first().playedAt)
        assertEquals(2, history.first().playCount)
        assertEquals(1, history.last().playCount)

        store.clearHistory()
        assertTrue(store.current.history.isEmpty())
    }

    @Test
    fun `recent searches are capped and normalised`() {
        val store = newStore()
        store.recordSearch("a")
        store.recordSearch("rock")
        store.recordSearch("ROCK")

        assertEquals(listOf("ROCK"), store.current.recentSearches)

        repeat(LibraryStore.MAX_RECENT_SEARCHES + 4) { index -> store.recordSearch("query$index") }

        val searches = store.current.recentSearches
        assertEquals(LibraryStore.MAX_RECENT_SEARCHES, searches.size)
        assertEquals("query${LibraryStore.MAX_RECENT_SEARCHES + 3}", searches.first())
        assertFalse(searches.any { it.equals("rock", ignoreCase = true) })
    }

    @Test
    fun `listening events keep repeated plays with genre and clear with history`() {
        var now = 1_000L
        val store = newStore { now }
        val tagged = track.copy(durationMs = 180_000L, genre = "  Electronic ")

        store.recordPlayback(tagged)
        now = 200_000L
        store.recordPlayback(tagged)

        val reloaded = newStore { now }
        assertEquals(2, reloaded.current.listeningEvents.size)
        assertEquals(200_000L, reloaded.current.listeningEvents[0].startedAt)
        assertEquals(1_000L, reloaded.current.listeningEvents[1].startedAt)
        assertEquals("Electronic", reloaded.current.listeningEvents[0].genre)
        assertTrue(reloaded.current.history.single().tracked)

        reloaded.clearHistory()
        assertTrue(reloaded.current.listeningEvents.isEmpty())
    }

    @Test
    fun `listened time starts at zero and only grows for its own event`() {
        var now = 1_000L
        val store = newStore { now }
        val first = store.recordPlayback(track.copy(durationMs = 180_000L))
        now = 200_000L
        store.recordPlayback(track.copy(durationMs = 180_000L))
        assertEquals(listOf(0L, 0L), store.current.listeningEvents.map { it.durationMs })

        store.updateListenedTime(first.copy(durationMs = 42_000L))
        store.updateListenedTime(first.copy(durationMs = 10_000L))

        assertEquals(listOf(0L, 42_000L), newStore { now }.current.listeningEvents.map { it.durationMs })
    }

    @Test
    fun `legacy library json without listeningEvents or track genre still loads`() {
        val legacyJson = """
            {
              "favorites": [],
              "playlists": [],
              "history": [
                {
                  "track": {
                    "id": "old",
                    "title": "Old Song",
                    "artist": "Old Artist",
                    "videoUrl": "https://www.youtube.com/watch?v=old",
                    "durationMs": 120000
                  },
                  "playedAt": 5000,
                  "playCount": 3
                }
              ]
            }
        """.trimIndent()
        Files.writeString(directory.resolve("library.json"), legacyJson)

        val store = newStore()
        assertEquals(1, store.current.history.size)
        assertEquals("", store.current.history.single().track.genre)
        assertFalse(store.current.history.single().tracked)
        assertTrue(store.current.listeningEvents.isEmpty())
    }

    @Test
    fun `hidden home playlists are saved and can be shown again`() {
        val playlist = CollectionRef("one", "One", url = "https://www.youtube.com/playlist?list=one", kind = CollectionKind.PLAYLIST)
        val other = playlist.copy(id = "two")
        val store = newStore()
        assertTrue(store.current.hiddenHomePlaylists.isEmpty())

        store.setHomePlaylistHidden(playlist, hidden = true)
        store.setHomePlaylistHidden(other, hidden = true)
        store.setHomePlaylistHidden(playlist, hidden = true)
        assertEquals(listOf("one", "two"), newStore().current.hiddenHomePlaylists.map { it.id })

        store.setHomePlaylistHidden(playlist, hidden = false)
        assertEquals(listOf(other), newStore().current.hiddenHomePlaylists)
    }
}
