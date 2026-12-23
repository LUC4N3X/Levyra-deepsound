package com.luc4n3x.levyra.desktop.core.localmusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFolderTreeTest {

    @Test
    fun foldersWithoutTracksOfTheirOwnStillLinkTheTree() {
        val tree = tree(
            listOf("C:\\Music"),
            "C:\\Music\\Rock\\Live\\one.mp3",
            "C:\\Music\\Jazz\\two.mp3",
            "C:\\Music\\Rock\\Studio\\three.mp3"
        )

        val music = tree.roots.single()
        assertEquals("Music", music.name)
        assertEquals("C:\\Music", music.path)
        assertNull(music.parentKey)
        assertTrue(music.ownTracks.isEmpty())
        assertEquals(listOf("Jazz", "Rock"), music.subfolders.map { it.name })
        assertEquals(listOf("two", "one", "three"), music.tracks.map { it.title })
        assertEquals(3_000L, music.durationMs)
        val live = music.subfolders.last().subfolders.first()
        assertEquals("Live", live.name)
        assertEquals("c:/music/rock", live.parentKey)
        assertEquals(live, tree.node(live.key))
    }

    @Test
    fun aFolderKeepsItsOwnTracksApartFromItsSubfolders() {
        val music = tree(listOf("/home/me/Music"), "/home/me/Music/live/a.mp3", "/home/me/Music/b.mp3").roots.single()

        assertEquals(listOf("b"), music.ownTracks.map { it.title })
        assertEquals(listOf("b", "a"), music.tracks.map { it.title })
    }

    @Test
    fun aFolderRegisteredInsideAnotherIsNotListedTwice() {
        val tree = tree(listOf("C:\\Music\\Rock", "C:/music/"), "C:\\Music\\Rock\\a.mp3", "C:\\Music\\b.mp3")

        assertEquals(listOf("c:/music"), tree.roots.map { it.key })
        assertEquals(listOf("c:/music/rock"), tree.roots.single().subfolders.map { it.key })
    }

    @Test
    fun foldersWithTheSameNameOnTwoDrivesStayApart() {
        val tree = tree(listOf("C:\\Music", "D:\\Music"), "D:\\Music\\d.mp3", "C:\\Music\\c.mp3")

        assertEquals(setOf("c:/music", "d:/music"), tree.roots.map { it.key }.toSet())
    }

    @Test
    fun aWholeDriveAndTheFileSystemRootCanBeRegistered() {
        val drive = tree(listOf("D:\\"), "D:\\loose.mp3", "D:\\Music\\a.mp3").roots.single()
        assertEquals("D:", drive.name)
        assertEquals(listOf("loose"), drive.ownTracks.map { it.title })
        assertEquals(listOf("Music"), drive.subfolders.map { it.name })

        val system = tree(listOf("/"), "/loose.mp3", "/music/a.mp3").roots.single()
        assertEquals("/", system.name)
        assertEquals(listOf("loose"), system.ownTracks.map { it.title })
        assertEquals(listOf("music"), system.subfolders.map { it.name })
    }

    @Test
    fun aSiblingWithTheSamePrefixIsNotASubfolder() {
        val tree = tree(listOf("C:\\Music"), "C:\\Music\\a.mp3", "C:\\Music2\\b.mp3")

        assertEquals(setOf("c:/music", "c:/music2"), tree.roots.map { it.key }.toSet())
        assertTrue(tree.roots.all { it.subfolders.isEmpty() })
    }

    @Test
    fun linuxFoldersThatDifferOnlyByCaseStayApart() {
        val music = tree(listOf("/music"), "/music/Live/a.mp3", "/music/live/b.mp3").roots.single()

        assertEquals(listOf("Live", "live"), music.subfolders.map { it.name })
        assertEquals(listOf(listOf("a"), listOf("b")), music.subfolders.map { folder -> folder.tracks.map { it.title } })
    }

    @Test
    fun windowsFoldersThatDifferOnlyByCaseAreTheSameFolder() {
        val music = tree(listOf("C:\\Music"), "C:\\Music\\Live\\a.mp3", "c:\\music\\live\\b.mp3").roots.single()

        assertEquals(listOf("Live"), music.subfolders.map { it.name })
        assertEquals(2, music.tracks.size)
    }

    @Test
    fun aBackslashInALinuxNameIsNotASeparator() {
        val music = tree(listOf("/music"), "/music/disc\\one.mp3", "/music/side\\b/two.mp3").roots.single()

        assertEquals(listOf("/music/disc\\one.mp3"), music.ownTracks.map { it.path })
        assertEquals(listOf("side\\b"), music.subfolders.map { it.name })
    }

    @Test
    fun aLinuxFolderEndingWithAColonIsNotADrive() {
        val music = tree(listOf("/music"), "/music/Live:/one.mp3").roots.single()

        assertEquals("music", music.name)
        assertEquals(listOf("Live:"), music.subfolders.map { it.name })
        assertEquals(1, music.tracks.size)
    }

    @Test
    fun theLibraryIndexListsOnlyFoldersWithAvailableTracks() {
        val library = LocalLibraryData(
            folders = listOf(LocalFolder("music", "C:\\Music")),
            tracks = listOf(track("C:\\Music\\Here\\a.mp3"), track("C:\\Music\\Gone\\b.mp3").copy(available = false))
        )

        assertNotNull(library.index.folderTree.node("c:/music/here"))
        assertNull(library.index.folderTree.node("c:/music/gone"))
        assertTrue(LocalLibraryIndex.EMPTY.folderTree.roots.isEmpty())
    }

    @Test
    fun folderSearchMatchesNamesLibraryPathsAndTheTracksInside() {
        val index = LocalLibraryIndex.of(
            listOf("/home/me/Rips/Rock/a.mp3", "/home/me/Rips/Jazz/Live/blue.mp3", "/home/me/Demos/c.mp3").map(::track),
            listOf(LocalFolder("rips", "/home/me/Rips"), LocalFolder("demos", "/home/me/Demos"))
        )
        fun found(query: String) = index.searchFolders(query).map { it.name }

        assertEquals(listOf("Rips", "Jazz", "Live", "Rock"), found("rips"))
        assertEquals(listOf("Live"), found("JAZZ live"))
        assertEquals(listOf("Live"), found("blue"))
        assertTrue(found("home").isEmpty())
        assertTrue(found(" ").isEmpty())
    }

    private fun tree(folders: List<String>, vararg paths: String) =
        LocalFolderTree.of(folders.map { LocalFolder(it, it) }, paths.map(::track))

    private fun track(path: String) = LocalTrack(
        id = path,
        path = path,
        title = path.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".mp3"),
        durationMs = 1_000L
    )
}
