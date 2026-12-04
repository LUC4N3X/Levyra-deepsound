package com.luc4n3x.levyra.desktop.core.localmusic

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.PhoneLibraryImport
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryScannerTest {

    @Test
    fun cancellationKeepsEssentialRowsPendingAndTheNextScanCompletesThem() = runTest {
        val root = Files.createTempDirectory("levyra-cancel-scan")
        val file = Files.write(root.resolve("Local song.flac"), byteArrayOf(1, 2, 3))
        val folders = listOf(LocalFolder("folder", root.toString()))
        var essential = emptyList<LocalTrack>()
        val interrupted = LocalLibraryScanner(LocalArtworkCache(root.resolve("art")).prepare(), readTags = {
            throw CancellationException("cancelled")
        })
        try {
            interrupted.scan(folders, emptyList(), onEssential = { essential = it })
            error("Cancellation was swallowed")
        } catch (_: CancellationException) {
            assertEquals(file.toString(), essential.single().path)
            assertFalse(essential.single().metadataIndexed)
        }

        val resumed = scanner(root).scan(folders, essential)
        assertTrue(resumed.tracks.single().metadataIndexed)
        assertEquals(essential.single().id, resumed.tracks.single().id)
        assertEquals(1, scanner(root).scan(folders, resumed.tracks).reused)
    }

    @Test
    fun unreadableTagsRemainPendingWhileSuccessfulEmptyTagsAreIndexed() = runTest {
        val root = Files.createTempDirectory("levyra-retry-tags")
        Files.write(root.resolve("Artist - Untagged.flac"), byteArrayOf(1, 2, 3))
        val folders = listOf(LocalFolder("folder", root.toString()))
        val unreadable = LocalLibraryScanner(LocalArtworkCache(root.resolve("art")).prepare(), readTags = { null })
            .scan(folders, emptyList())
        assertEquals(1, unreadable.failed)
        assertFalse(unreadable.tracks.single().metadataIndexed)
        assertTrue(unreadable.tracks.single().available)

        val successful = scanner(root).scan(folders, unreadable.tracks)
        assertTrue(successful.tracks.single().metadataIndexed)
        assertEquals("Untagged", successful.tracks.single().title)
        assertEquals(1, scanner(root).scan(folders, successful.tracks).reused)
        assertNull(AudioTagReader.readForIndex(root.resolve("missing.flac")))
    }

    @Test
    fun replacedFilesPublishFreshEssentialMetadataAndRejectTagsReadBeforeAnotherReplacement() = runTest {
        val root = Files.createTempDirectory("levyra-replaced-tags")
        val file = Files.write(root.resolve("New artist - New title.flac"), byteArrayOf(1, 2, 3))
        val previous = LocalTrack(
            id = "kept-id", path = file.toString(), fileSize = 1L, modifiedAtMs = 1L,
            title = "Old title", artist = "Old artist", sourceVideoId = "AaBbCcDdE01", metadataIndexed = true,
            addedAtMs = 42L
        )
        var essential = emptyList<LocalTrack>()
        val result = LocalLibraryScanner(LocalArtworkCache(root.resolve("art")).prepare(), readTags = {
            Files.write(it, byteArrayOf(4, 5, 6, 7))
            AudioTags(title = "Stale read", sourceVideoId = "AaBbCcDdE02")
        }).scan(listOf(LocalFolder("folder", root.toString())), listOf(previous), onEssential = { essential = it })

        val row = essential.single()
        assertEquals("kept-id", row.id)
        assertEquals(42L, row.addedAtMs)
        assertEquals("New title", row.title)
        assertEquals("New artist", row.artist)
        assertNull(row.sourceVideoId)
        assertFalse(row.metadataIndexed)
        assertEquals(row, result.tracks.single())
        assertEquals(1, result.failed)
    }

    @Test
    fun anEnumeratedFileWhoseAttributesBecomeUnavailableIsNotMarkedMissing() = runTest {
        val root = Files.createTempDirectory("levyra-missing-attributes")
        val file = Files.write(root.resolve("Song.flac"), byteArrayOf(1, 2, 3))
        val previous = LocalTrack(id = "kept-id", path = file.toString(), title = "Kept title")
        val result = scanner(root).scan(
            listOf(LocalFolder("folder", root.toString())), listOf(previous),
            onProgress = { if (it.processed == 0) Files.delete(file) }
        )
        assertEquals(1, result.failed)
        assertEquals(0, result.missing)
        assertEquals(previous, result.tracks.single())
    }

    @Test
    fun aDirectoryBeyondTheEnumerationDepthDoesNotMakeKnownTracksMissing() = runTest {
        val root = Files.createTempDirectory("levyra-scan-depth")
        val deep = (1..13).fold(root) { path, _ -> path.resolve("nested") }
        Files.createDirectories(deep)
        val file = Files.write(deep.resolve("Song.flac"), byteArrayOf(1, 2, 3))
        val previous = LocalTrack(id = "kept-id", path = file.toString())

        val result = scanner(root).scan(listOf(LocalFolder("folder", root.toString())), listOf(previous))

        assertEquals(0, result.missing)
        assertEquals(previous, result.tracks.single())
    }

    @Test
    fun essentialFilesArePlayableBeforeTheFirstTagReadAndCanResumeAfterInterruption() = runTest {
        val root = Files.createTempDirectory("levyra-essential")
        val file = Files.write(root.resolve("Local song.flac"), byteArrayOf(1, 2, 3))
        val folder = LocalFolder(id = "folder", path = root.toString())
        var essential = emptyList<LocalTrack>()
        val progress = mutableListOf<LocalScanProgress>()
        var reads = 0
        val scanner = LocalLibraryScanner(
            LocalArtworkCache(root.resolve("art")).prepare(),
            readTags = {
                assertEquals(file.toString(), essential.single().path)
                assertTrue(essential.single().available)
                assertTrue(progress.last().enriching)
                reads++
                AudioTagReader.read(it)
            }
        )
        val result = scanner.scan(listOf(folder), emptyList(), onProgress = { progress += it }, onEssential = { essential = it })
        assertEquals(1, reads)
        assertEquals(essential.single().id, result.tracks.single().id)
        assertTrue(result.tracks.single().metadataIndexed)
        assertTrue(progress.any { !it.enriching })
        assertEquals(1, progress.last().processed)
        assertEquals(1, progress.last().total)
    }

    @Test
    fun essentialRowsFromAnInterruptedScanStillReadTagsNextTime() = runTest {
        val root = Files.createTempDirectory("levyra-resume-essential")
        val file = Files.write(root.resolve("Local song.flac"), byteArrayOf(1, 2, 3))
        var reads = 0
        val scanner = LocalLibraryScanner(
            LocalArtworkCache(root.resolve("art")).prepare(),
            readTags = { reads++; AudioTagReader.read(it) }
        )
        val row = LocalTrack(
            id = LocalMusicIdentity.hashOf(file.toString()), path = file.toString(),
            fileSize = Files.size(file), modifiedAtMs = Files.getLastModifiedTime(file).toMillis(),
            metadataIndexed = false
        )
        scanner.scan(listOf(LocalFolder("folder", root.toString())), listOf(row))
        assertEquals(1, reads)
    }

    @Test
    fun restoredPlaylistUsesTheScannedAndroidSourceIdAfterAnExistingIndexIsRefreshed() = runTest {
        val sourceId = "AaBbCcDdE01"
        val root = Files.createTempDirectory("levyra-exported-audio")
        val folder = LocalFolder(id = "f1", path = root.toString())
        val file = root.resolve("renamed download.m4a")
        val tag = atom("----", atom("mean", ByteArray(4) + AudioTagBuilders.ascii("com.luc4n3x.levyra")) +
            atom("name", ByteArray(4) + AudioTagBuilders.ascii("SOURCE_URL")) +
            atom("data", AudioTagBuilders.beInt(1) + ByteArray(4) + AudioTagBuilders.ascii("https://youtu.be/$sourceId")))
        Files.write(file, atom("ftyp", AudioTagBuilders.ascii("M4A ")) + atom("moov", atom("ilst", tag)))
        val previous = Json.decodeFromString<LocalTrack>("""{"id":"old","path":""}""")
            .copy(path = file.toString(), fileSize = Files.size(file), modifiedAtMs = Files.getLastModifiedTime(file).toMillis())
        val result = scanner(root).scan(listOf(folder), listOf(previous))
        assertEquals(1, result.updated)
        assertEquals(sourceId, result.tracks.single().sourceVideoId)

        val backup = ByteArrayOutputStream()
        ZipOutputStream(backup).use { zip ->
            zip.putNextEntry(ZipEntry("data/playlists.json"))
            zip.write("""[{"name":"Road","tracks":[{"id":"original","title":"Track","artist":"Artist","videoUrl":"https://music.youtube.com/watch?v=$sourceId"}]}]""".toByteArray())
            zip.closeEntry()
        }
        val track = PhoneLibraryImport.read(backup.toByteArray().inputStream()).playlists.single().tracks.single()
        assertEquals("original", track.id)
        assertEquals(file.toUri().toASCIIString(), LocalLibraryData(tracks = result.tracks).index.playableMatch(track)?.url)
        assertEquals(1, scanner(root).scan(listOf(folder), result.tracks).reused)
    }

    @Test
    fun matchesUntaggedAndroidFilenameAndSkipsConflictsAndMissingFiles() = runTest {
        val root = Files.createTempDirectory("levyra-untagged-audio")
        val folder = LocalFolder(id = "f1", path = root.toString())
        val file = Files.write(root.resolve("Beyoncé - Song Live.webm"), ByteArray(16))
        val result = scanner(root).scan(listOf(folder), emptyList())
        val local = result.tracks.single().copy(durationMs = 121_000L)
        val track = Track("id", "Song: Live", "Beyonce\u0301", "Album", Track.watchUrlOf("AaBbCcDdE01"), durationMs = 120_000L)
        val index = LocalLibraryIndex.of(listOf(local))
        assertEquals(file.toUri().toASCIIString(), index.playableMatch(track)?.url)
        assertNull(index.playableMatch(track.copy(title = "Song")))
        assertNull(index.playableMatch(track.copy(live = true)))
        assertNull(index.playableMatch(track.copy(videoUrl = "https://example.com/song")))
        assertNull(LocalLibraryIndex.of(listOf(local.copy(durationMs = 90_000L))).playableMatch(track))
        assertNull(LocalLibraryIndex.of(listOf(local.copy(album = "Another album"))).playableMatch(track))
        assertNull(LocalLibraryIndex.of(listOf(local.copy(sourceVideoId = "AaBbCcDdE02"))).playableMatch(track))

        val other = Files.write(root.resolve("copy.webm"), ByteArray(16))
        val duplicate = local.copy(id = "other", path = other.toString(), modifiedAtMs = Files.getLastModifiedTime(other).toMillis())
        val ambiguous = LocalLibraryIndex.of(listOf(local, duplicate))
        assertNull(ambiguous.playableMatch(track))
        Files.write(file, ByteArray(32))
        assertNull(index.playableMatch(track))
        Files.delete(file)
        assertNull(index.playableMatch(track))
        assertEquals(other.toUri().toASCIIString(), ambiguous.playableMatch(track)?.url)
    }

    @Test
    fun untaggedFileWithoutDurationNeverMatchesByTitleAndArtist() = runTest {
        val root = Files.createTempDirectory("levyra-untagged-no-duration")
        val file = Files.write(root.resolve("song.m4a"), ByteArray(16))
        val untagged = LocalTrack(
            id = "untagged",
            path = file.toString(),
            title = "Song",
            artist = "Artist",
            fileSize = Files.size(file),
            modifiedAtMs = Files.getLastModifiedTime(file).toMillis()
        )
        val track = Track("id", "Song", "Artist", videoUrl = Track.watchUrlOf("AaBbCcDdE01"), durationMs = 200_000L)

        assertEquals(0L, untagged.durationMs)
        assertNull(LocalLibraryIndex.of(listOf(untagged)).playableMatch(track))
        assertNull(LocalLibraryIndex.of(listOf(untagged)).playableMatch(track.copy(durationMs = 0L)))
        assertEquals(
            file.toUri().toASCIIString(),
            LocalLibraryIndex.of(listOf(untagged.copy(sourceVideoId = "AaBbCcDdE01"))).playableMatch(track)?.url
        )
    }

    @Test
    fun matchesTheFullAndroidFilenameWhenMetadataIsInferredFromAnAmbiguousDelimiter() = runTest {
        val root = Files.createTempDirectory("levyra-export-filename")
        val folder = LocalFolder(id = "f1", path = root.toString())
        val track = Track("id", "Track ".repeat(22) + "finale", "Artist - Duo", videoUrl = Track.watchUrlOf("AaBbCcDdE01"))
        val stem = "${track.artist} - ${track.title.take(120).trimEnd()}"
        val file = Files.write(root.resolve("$stem.m4a"), ByteArray(16))
        val result = scanner(root).scan(listOf(folder), emptyList())
        val local = result.tracks.single().copy(durationMs = 180_000L)

        assertEquals(file.toUri().toASCIIString(), LocalLibraryIndex.of(listOf(local)).playableMatch(track)?.url)
        assertNull(LocalLibraryIndex.of(listOf(local.copy(title = "Conflicting embedded title"))).playableMatch(track))
    }

    @Test
    fun scanReadsTagsAndKeepsAlbumOrdering() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val folder = LocalFolder(id = "f1", path = root.toString())
        writeFlac(root.resolve("02.flac"), title = "Second", track = 2)
        writeFlac(root.resolve("01.flac"), title = "First", track = 1)

        val result = scanner(root).scan(listOf(folder), emptyList())

        assertEquals(2, result.added)
        assertEquals(listOf("First", "Second"), result.tracks.map { it.title })
        assertEquals("Kiasmos", result.tracks.first().albumArtist)
        assertEquals("f1", result.tracks.first().folderId)

        val index = LocalLibraryIndex.of(result.tracks)
        assertEquals(1, index.albums.size)
        assertEquals("Blurred", index.albums.first().title)
        assertEquals(2, index.albums.first().trackCount)
        assertEquals(listOf("First"), index.search("firs").map { it.title })
    }

    @Test
    fun unchangedFilesAreReusedWithoutRereadingTags() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val folder = LocalFolder(id = "f1", path = root.toString())
        writeFlac(root.resolve("01.flac"), title = "First", track = 1)
        var reads = 0
        val counting = LocalLibraryScanner(
            artwork = LocalArtworkCache(root.resolve("art")).prepare(),
            readTags = { path -> reads += 1; AudioTagReader.read(path) }
        )

        val first = counting.scan(listOf(folder), emptyList())
        val second = counting.scan(listOf(folder), first.tracks)

        assertEquals(1, reads)
        assertEquals(1, second.reused)
        assertEquals(0, second.added)
        assertEquals(first.tracks.map { it.id }, second.tracks.map { it.id })
    }

    @Test
    fun deepRescanRereadsUnchangedFiles() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val folder = LocalFolder(id = "f1", path = root.toString())
        writeFlac(root.resolve("01.flac"), title = "First", track = 1)
        var reads = 0
        val counting = LocalLibraryScanner(
            artwork = LocalArtworkCache(root.resolve("art")).prepare(),
            readTags = { path -> reads += 1; AudioTagReader.read(path) }
        )

        val first = counting.scan(listOf(folder), emptyList())
        counting.scan(listOf(folder), first.tracks, deep = true)

        assertEquals(2, reads)
    }

    @Test
    fun deletedFilesAreMarkedUnavailableInsteadOfDropped() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val folder = LocalFolder(id = "f1", path = root.toString())
        val file = root.resolve("01.flac")
        writeFlac(file, title = "First", track = 1)

        val first = scanner(root).scan(listOf(folder), emptyList())
        Files.delete(file)
        val second = scanner(root).scan(listOf(folder), first.tracks)

        assertEquals(1, second.missing)
        assertEquals(1, second.tracks.size)
        assertFalse(second.tracks.first().available)
        assertTrue(LocalLibraryIndex.of(second.tracks).tracks.isEmpty())
    }

    @Test
    fun tracksOutsideTheScannedFoldersAreLeftUntouched() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val other = LocalTrack(id = "x", path = "D:/elsewhere/song.flac", available = true)

        val result = scanner(root).scan(
            folders = listOf(LocalFolder(id = "f1", path = root.toString())),
            existing = listOf(other)
        )

        assertEquals(0, result.missing)
        assertTrue(result.tracks.single().available)
    }

    @Test
    fun unavailableFolderDoesNotMarkPreviouslyIndexedTracksMissing() = runTest {
        val cacheRoot = Files.createTempDirectory("levyra-scan")
        val unavailableRoot = cacheRoot.resolve("missing")
        val folder = LocalFolder(id = "f1", path = unavailableRoot.toString())
        val existing = LocalTrack(
            id = "known",
            path = unavailableRoot.resolve("01.flac").toString(),
            folderId = folder.id,
            available = true
        )

        val second = scanner(cacheRoot).scan(listOf(folder), listOf(existing))

        assertEquals(0, second.missing)
        assertTrue(second.tracks.single().available)
    }

    @Test
    fun folderCoverIsUsedWhenTheFileHasNoEmbeddedPicture() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val folder = LocalFolder(id = "f1", path = root.toString())
        writeFlac(root.resolve("01.flac"), title = "First", track = 1, picture = false)
        val cover = root.resolve("cover.jpg")
        Files.write(cover, AudioTagBuilders.JPEG_BYTES)

        val result = scanner(root).scan(listOf(folder), emptyList())

        assertEquals(cover.toString(), result.tracks.single().artworkPath)
    }

    @Test
    fun embeddedPictureIsCachedOnceForIdenticalArtwork() = runTest {
        val root = Files.createTempDirectory("levyra-scan")
        val cacheDirectory = root.resolve("art")
        val folder = LocalFolder(id = "f1", path = root.toString())
        writeFlac(root.resolve("01.flac"), title = "First", track = 1)
        writeFlac(root.resolve("02.flac"), title = "Second", track = 2)

        val result = LocalLibraryScanner(LocalArtworkCache(cacheDirectory).prepare())
            .scan(listOf(folder), emptyList())

        val stored = Files.list(cacheDirectory).use { it.toList() }
        assertEquals(1, stored.size)
        assertEquals(1, result.tracks.mapTo(HashSet()) { it.artworkPath }.size)
    }

    private fun scanner(root: Path) =
        LocalLibraryScanner(LocalArtworkCache(root.resolve("art")).prepare())

    private fun atom(type: String, payload: ByteArray): ByteArray =
        AudioTagBuilders.beInt(payload.size + 8) + AudioTagBuilders.ascii(type) + payload

    private fun writeFlac(path: Path, title: String, track: Int, picture: Boolean = true) {
        Files.write(
            path,
            AudioTagBuilders.flac(
                sampleRate = 44_100,
                channels = 2,
                bitDepth = 16,
                totalSamples = 44_100L * 120L,
                comments = listOf(
                    "TITLE=$title",
                    "ARTIST=Kiasmos",
                    "ALBUMARTIST=Kiasmos",
                    "ALBUM=Blurred",
                    "TRACKNUMBER=$track"
                ),
                picture = if (picture) AudioTagBuilders.JPEG_BYTES else null
            )
        )
    }
}
