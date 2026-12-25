package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLibraryImportTest {

    private fun zip(vararg entries: Pair<String, String>): ByteArrayInputStream {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            entries.forEach { (name, body) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(body.toByteArray())
                zip.closeEntry()
            }
        }
        return ByteArrayInputStream(bytes.toByteArray())
    }

    private fun track(id: String) =
        """{"id":"$id","title":"T$id","artist":"A","videoUrl":"https://music.youtube.com/watch?v=$id","thumbnailUrl":"https://i/$id.jpg","durationMs":1000}"""

    @Test
    fun readsVaultSectionsAndSkipsUnplayableTracks() {
        val library = PhoneLibraryImport.read(
            zip(
                "manifest.json" to "{}",
                "data/favorites.json" to "[${track("a")},{\"id\":\"local\",\"videoUrl\":\"content://x\"}]",
                "data/playlists.json" to """[{"name":"Road","tracks":[${track("b")}]},{"name":" ","tracks":[]}]""",
                "data/history.json" to """[{"trackId":"c","title":"C","videoUrl":"https://youtube.com/watch?v=c","startedAt":42}]"""
            )
        )
        assertEquals(listOf("a"), library.favorites.map { it.id })
        assertEquals("https://i/a.jpg", library.favorites.single().artworkUrl)
        assertEquals(listOf("Road"), library.playlists.map { it.name })
        assertEquals(42L, library.history.single().playedAt)
    }

    @Test
    fun readsLegacyPayload() {
        val library = PhoneLibraryImport.read(zip("payload.json" to """{"favorites":[${track("x")}]}"""))
        assertEquals(listOf("x"), library.favorites.map { it.id })
    }

    @Test(expected = IOException::class)
    fun rejectsArchivesWithoutLibraryData() {
        PhoneLibraryImport.read(zip("other.txt" to "hello"))
    }

    @Test
    fun mergeKeepsExistingDataAndAvoidsDuplicates() {
        val existing = Track(id = "a", title = "A", videoUrl = "https://youtube.com/watch?v=a")
        val current = LibraryData(
            favorites = listOf(existing),
            playlists = listOf(LocalPlaylist("p1", "Road", 1L, listOf(existing)))
        )
        val incomingB = existing.copy(id = "b")
        val phone = PhoneLibrary(
            favorites = listOf(existing, incomingB),
            playlists = listOf(PhonePlaylist("road", listOf(existing, incomingB)), PhonePlaylist("Gym", listOf(incomingB))),
            history = listOf(HistoryEntry(incomingB, 10L))
        )
        val (merged, result) = PhoneLibraryImport.merge(current, phone, maxHistory = 200, nowMillis = 5L) { "new" }
        assertEquals(listOf("a", "b"), merged.favorites.map { it.id })
        assertEquals(listOf("a", "b"), merged.playlists.first { it.id == "p1" }.tracks.map { it.id })
        assertEquals(listOf("Road", "Gym"), merged.playlists.map { it.name })
        assertEquals(PhoneImportResult(favorites = 1, playlists = 1, history = 1), result)
    }

    @Test
    fun newerPhoneHistoryKeepsDesktopPlayCountAcrossRepeatedImports() {
        val track = Track(id = "a", title = "Desktop title", videoUrl = "https://youtube.com/watch?v=a")
        val current = LibraryData(history = listOf(HistoryEntry(track, playedAt = 10L, playCount = 50)))
        val phoneTrack = track.copy(title = "Phone title")
        val phone = PhoneLibrary(history = listOf(HistoryEntry(phoneTrack, playedAt = 20L)))
        val (merged, result) = PhoneLibraryImport.merge(current, phone, maxHistory = 200, nowMillis = 21L) { "new" }

        assertEquals(HistoryEntry(phoneTrack, playedAt = 20L, playCount = 50), merged.history.single())
        assertEquals(0, result.history)
        assertEquals(merged, PhoneLibraryImport.merge(merged, phone, maxHistory = 200, nowMillis = 22L) { "new" }.first)
    }

    @Test
    fun aPhonePlayWithoutListenedTimeIsNeverStoredAsAMeasurement() {
        val video = """"videoUrl":"https://youtube.com/watch?v=a","durationMs":240000"""
        val library = PhoneLibraryImport.read(
            zip("data/history.json" to """[{"trackId":"zero","listenedMs":0,"startedAt":2,$video},{"trackId":"old","startedAt":1,$video}]""")
        )

        assertEquals(listOf("zero" to 0L), library.listeningEvents.map { it.trackId to it.durationMs })
        assertEquals(listOf("zero" to true, "old" to false), library.history.map { it.track.id to it.tracked })
    }

    @Test
    fun listenedTimeFromABackupStaysWithinOneDay() {
        val library = PhoneLibraryImport.read(
            zip("data/history.json" to """[{"trackId":"a","listenedMs":${Long.MAX_VALUE},"startedAt":2},{"trackId":"b","listenedMs":-5,"startedAt":1}]""")
        )

        assertEquals(listOf(86_400_000L, 0L), library.listeningEvents.map { it.durationMs })
    }

    @Test
    fun reimportKeepsTheLongestListenAndFillsAMissingGenre() {
        val partial = ListeningEventRecord("g1", startedAt = 9_000L, durationMs = 30_000L)
        val complete = partial.copy(durationMs = 150_000L, genre = "Jazz")
        fun merge(current: ListeningEventRecord, incoming: ListeningEventRecord) = PhoneLibraryImport.merge(
            LibraryData(listeningEvents = listOf(current)),
            PhoneLibrary(listeningEvents = listOf(incoming)),
            maxHistory = 200,
            nowMillis = 10_000L
        ) { "id" }.first.listeningEvents

        assertEquals(listOf(complete), merge(partial, complete))
        assertEquals(listOf(complete), merge(complete, partial))
    }

    @Test
    fun importsPhoneHistoryGenreAndListenedDurationIntoListeningEvents() {
        val library = PhoneLibraryImport.read(
            zip(
                "data/history.json" to """[{"trackId":"g1","title":"Song","artist":"Art","videoUrl":"https://youtube.com/watch?v=g1","durationMs":240000,"listenedMs":150000,"startedAt":9000,"genre":"Jazz"}]"""
            )
        )
        assertEquals("Jazz", library.history.single().track.genre)
        assertTrue(library.history.single().tracked)
        assertEquals(240_000L, library.history.single().track.durationMs)
        assertEquals(1, library.listeningEvents.size)
        assertEquals(150_000L, library.listeningEvents.single().durationMs)
        assertEquals("Jazz", library.listeningEvents.single().genre)

        val (merged, _) = PhoneLibraryImport.merge(LibraryData(), library, maxHistory = 200, nowMillis = 10_000L) { "id" }
        assertEquals(1, merged.listeningEvents.size)
        assertEquals("Jazz", merged.listeningEvents.single().genre)
    }
}
