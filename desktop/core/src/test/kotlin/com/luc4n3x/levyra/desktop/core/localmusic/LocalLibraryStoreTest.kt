package com.luc4n3x.levyra.desktop.core.localmusic

import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import java.nio.file.Files
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryStoreTest {

    @Test
    fun essentialPublicationPreservesCompletionTimeUntilTheScanFinishes() {
        val root = Files.createTempDirectory("levyra-essential-store")
        val backing = JsonFileStore(root.resolve("localmusic.json"), LocalLibraryData.serializer(), { LocalLibraryData() })
        var now = 100L
        val store = LocalLibraryStore(backing, nowMillis = { now })
        val folder = requireNotNull(store.addFolder(root.resolve("Music").toString()))
        val tracks = listOf(LocalTrack("track", root.resolve("Music/song.flac").toString()))

        store.replaceScannedTracks(tracks, listOf(folder), complete = false)
        assertEquals(tracks, store.current.tracks)
        assertEquals(0L, store.current.lastScanAtMs)
        assertTrue(backing.read().tracks.isEmpty())

        now = 200L
        store.replaceScannedTracks(tracks.map { it.copy(metadataIndexed = true) }, listOf(folder), complete = true)
        assertEquals(200L, store.current.lastScanAtMs)
        assertTrue(store.current.tracks.single().metadataIndexed)
        assertEquals(store.current, backing.read())
    }

    @Test
    fun publicationsFromAChangedFolderSelectionCannotRestoreRemovedTracks() {
        val root = Files.createTempDirectory("levyra-stale-scan-store")
        val backing = JsonFileStore(root.resolve("localmusic.json"), LocalLibraryData.serializer(), { LocalLibraryData() })
        val store = LocalLibraryStore(backing, nowMillis = { 100L })
        val folder = requireNotNull(store.addFolder(root.resolve("Music").toString()))
        val tracks = listOf(LocalTrack("track", root.resolve("Music/song.flac").toString(), folderId = folder.id))
        store.replaceScannedTracks(tracks, listOf(folder), complete = false)
        store.removeFolder(folder.id)
        val current = store.current

        store.replaceScannedTracks(tracks, listOf(folder), complete = false)
        store.replaceScannedTracks(tracks, listOf(folder), complete = true)

        assertEquals(current, store.current)
        assertEquals(current, backing.read())
    }

    @Test
    fun removingParentFolderPreservesTracksCoveredByRemainingChildFolder() {
        val root = Files.createTempDirectory("levyra-local-store")
        val parent = root.resolve("Music")
        val child = parent.resolve("Albums")
        Files.createDirectories(child)
        val backing = JsonFileStore(
            file = root.resolve("localmusic.json"),
            serializer = LocalLibraryData.serializer(),
            defaultValue = { LocalLibraryData() },
            json = JsonFileStore.DEFAULT_JSON
        )
        val store = LocalLibraryStore(backing, nowMillis = { 1_000L })
        val parentFolder = requireNotNull(store.addFolder(parent.toString()))
        val childFolder = requireNotNull(store.addFolder(child.toString()))
        store.replaceTracks(
            listOf(
                LocalTrack(id = "parent", path = parent.resolve("loose.flac").toString(), folderId = parentFolder.id),
                LocalTrack(id = "child", path = child.resolve("album.flac").toString(), folderId = childFolder.id)
            )
        )

        store.removeFolder(parentFolder.id)

        assertEquals(listOf(childFolder.id), store.current.folders.map { it.id })
        assertEquals(listOf("child"), store.current.tracks.map { it.id })
        assertTrue(LocalMusicIdentity.isWithin(store.current.tracks.single().path, childFolder.path))
    }
}
