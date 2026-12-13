package com.luc4n3x.levyra.nexus.spotify

import com.luc4n3x.levyra.nexus.playlistimport.PlaylistImportSource
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistParseException
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistParseFailure
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpotifyDataExportTest {
    private val library = """{"tracks":[
        {"artist":"Daft Punk","album":"Discovery","track":"One More Time","uri":"spotify:track:0DiWol3AO6WpXZgp0goxAV"},
        {"artist":"Air","album":"Moon Safari","track":"La femme d'argent","uri":"spotify:track:1111111111111111111111"},
        {"artist":"","album":"","track":"","uri":""}],"albums":[{"artist":"X","album":"Y","uri":"spotify:album:z"}],"shows":[]}"""

    private val playlists = """{"playlists":[
        {"name":"Road trip","lastModifiedDate":"2023-02-01","description":null,"items":[
            {"track":{"trackName":"Song 1","artistName":"Band, Other","albumName":"LP","trackUri":"spotify:track:0DiWol3AO6WpXZgp0goxAV"},"episode":null,"localTrack":null,"addedDate":"2023-01-01"},
            {"track":null,"episode":{"episodeName":"Pod"},"localTrack":null},
            {"track":null,"episode":null,"localTrack":{"uri":"spotify:local:x","artist":"Me","album":"","name":"Demo"}}]},
        {"name":"Empty","items":[]}]}"""

    @Test
    fun readsLargeLibraryInOrderAndRefusesSilentTruncation() {
        fun input(count: Int) = (1..count).joinToString(",", """{"tracks":[""", "]}") {
            """{"track":"Song $it","artist":"Band","isrc":"ITABC1234567","duration_ms":181000}"""
        }.byteInputStream()
        val tracks = assertNotNull(SpotifyDataExport.read(input(5000)).liked).tracks
        assertEquals(5000, tracks.size)
        assertEquals("Song 5000", tracks.last().title)
        assertEquals("ITABC1234567", tracks.first().isrc)
        assertEquals(181000L, tracks.first().durationMs)
        assertEquals(PlaylistParseFailure.TOO_LARGE, assertFailsWith<PlaylistParseException> {
            SpotifyDataExport.read(input(10001))
        }.failure)
    }

    @Test
    fun detectsZipAndAccountsForNonMusicEntries() {
        val data = SpotifyDataExport.read(zip("nested/Playlist1.json" to playlists, "YourLibrary.json" to library).inputStream())
        assertEquals(1, data.playlists.single().skippedRows)
        assertEquals(1, data.liked?.skippedRows)
        assertFailsWith<PlaylistParseException> {
            SpotifyDataExport.read(zip("Playlist1.json" to playlists, "Playlist2.json" to "{").inputStream())
        }
    }

    @Test
    fun parsesLibraryAndPlaylists() {
        val contents = SpotifyDataExport.parse(listOf("Spotify Account Data/YourLibrary.json" to library, "Spotify Account Data/Playlist1.json" to playlists))
        val liked = assertNotNull(contents.liked)
        assertEquals(PlaylistImportSource.SPOTIFY_LIBRARY, liked.descriptor.source)
        assertEquals(listOf("One More Time", "La femme d'argent"), liked.tracks.map { it.title })
        assertEquals(listOf(0, 1), liked.tracks.map { it.position })
        assertEquals("0DiWol3AO6WpXZgp0goxAV", liked.tracks.first().sourceTrackId)
        assertEquals("Discovery", liked.tracks.first().album)
        val road = contents.playlists.single()
        assertEquals("Road trip", road.descriptor.title)
        assertEquals(listOf("Song 1", "Demo"), road.tracks.map { it.title })
        assertEquals(listOf("Band", "Other"), road.tracks.first().artists)
        assertEquals("", road.tracks.last().sourceTrackId)
    }

    @Test
    fun unrelatedOrEmptyFilesAreRejected() {
        val error = assertFailsWith<PlaylistParseException> {
            SpotifyDataExport.parse(listOf("StreamingHistory0.json" to """[{"artistName":"A","trackName":"B"}]"""))
        }
        assertEquals(PlaylistParseFailure.NO_TRACKS, error.failure)
        assertFailsWith<PlaylistParseException> { SpotifyDataExport.parse(listOf("Playlist1.json" to "not json")) }
    }

    @Test
    fun relevantNamesAreMatchedWithinFolders() {
        assertTrue(SpotifyDataExport.isRelevantFileName("Spotify Account Data/YourLibrary.json"))
        assertTrue(SpotifyDataExport.isRelevantFileName("Playlist12.json"))
        assertTrue(SpotifyDataExport.isRelevantFileName("a\\b\\Playlist.json"))
        assertFalse(SpotifyDataExport.isRelevantFileName("Userdata.json"))
        assertFalse(SpotifyDataExport.isRelevantFileName("Playlist1.json.exe"))
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            entries.forEach { (name, text) ->
                out.putNextEntry(ZipEntry(name))
                out.write(text.toByteArray())
                out.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test
    fun zipReadsOnlyRelevantEntries() {
        val archive = zip("Spotify Account Data/YourLibrary.json" to library, "Spotify Account Data/Identity.json" to "{}", "../evil/Playlist1.json" to playlists)
        val files = SpotifyDataExport.readZip(ByteArrayInputStream(archive))
        assertEquals(setOf("Spotify Account Data/YourLibrary.json", "../evil/Playlist1.json"), files.map { it.first }.toSet())
        assertNotNull(SpotifyDataExport.parse(files).liked)
    }

    @Test
    fun zipWithTooManyEntriesIsRejected() {
        val entries = (0..SpotifyDataExport.MAX_ENTRIES + 1).map { "f$it.txt" to "x" }.toTypedArray()
        val error = assertFailsWith<PlaylistParseException> { SpotifyDataExport.readZip(ByteArrayInputStream(zip(*entries))) }
        assertEquals(PlaylistParseFailure.TOO_LARGE, error.failure)
    }

    @Test
    fun oversizedEntryIsRejected() {
        val big = "a".repeat((SpotifyDataExport.MAX_ENTRY_BYTES + 1).toInt())
        val error = assertFailsWith<PlaylistParseException> { SpotifyDataExport.readZip(ByteArrayInputStream(zip("YourLibrary.json" to big))) }
        assertEquals(PlaylistParseFailure.TOO_LARGE, error.failure)
    }
}
