package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.domain.Track
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFolderTreeTest {
    private val names = LocalNameOrder(Locale.ROOT)

    @Test
    fun intermediateFoldersAreCreatedAndLinked() {
        val tree = localFolderTree(
            listOf(
                folder("v:music/a/x/", "Music/A/X/", "x1", "x2"),
                folder("v:music/b/", "Music/B/", "b1"),
                folder("v:music/a/y/", "Music/A/Y/", "y1")
            ),
            names
        )

        assertEquals(listOf("v:music/"), tree.rootKeys)
        val music = tree.roots().single()
        assertEquals("Music", music.name)
        assertEquals("Music/", music.path)
        assertEquals(listOf("A", "B"), tree.children("v:music/").map { it.name })
        assertEquals(listOf("X", "Y"), tree.children("v:music/a/").map { it.name })
        assertTrue(tree.nodes.getValue("v:music/").ownTracks.isEmpty())
        assertEquals(listOf("x1", "x2", "y1", "b1"), music.tracks.map { it.id })
        assertEquals(4_000L, music.durationMs)
        assertEquals("v:music/a/", tree.nodes.getValue("v:music/a/x/").parentKey)
        assertNull(tree.nodes.getValue("v:music/").parentKey)
    }

    @Test
    fun expandingADeepFolderOpensItsAncestorsOnly() {
        val tree = localFolderTree(
            listOf(
                folder("v:music/a/x/", "Music/A/X/", "x1"),
                folder("v:music/b/", "Music/B/", "b1"),
                folder("v:podcasts/", "Podcasts/", "p1")
            ),
            names
        )

        assertEquals(listOf("v:music/", "v:podcasts/"), tree.visibleRows(null).map { it.group.key })

        val rows = tree.visibleRows("v:music/a/")
        assertEquals(listOf("v:music/", "v:music/a/", "v:music/a/x/", "v:music/b/", "v:podcasts/"), rows.map { it.group.key })
        assertEquals(listOf(0, 1, 2, 1, 0), rows.map { it.depth })
        assertEquals(listOf(true, true, false, false, false), rows.map { it.expanded })
        assertEquals("v:music/", rows[1].parentKey)
        assertEquals(listOf("v:music/", "v:podcasts/"), tree.visibleRows("album-key").map { it.group.key })
    }

    @Test
    fun folderWithTracksAndSubfoldersKeepsBoth() {
        val tree = localFolderTree(
            listOf(
                folder("v:music/live/", "Music/Live/", "l1"),
                folder("v:music/", "Music/", "m1")
            ),
            names
        )

        val music = tree.nodes.getValue("v:music/")
        assertEquals(listOf("m1"), music.ownTracks.map { it.id })
        assertEquals(listOf("m1", "l1"), music.group.tracks.map { it.id })
        assertEquals(listOf("v:music/live/"), music.childKeys)
    }

    @Test
    fun anOpenFolderListsItsSubfoldersBeforeItsOwnTracks() {
        val tree = localFolderTree(
            listOf(
                folder("v:music/live/", "Music/Live/", "l1"),
                folder("v:music/", "Music/", "m1")
            ),
            names
        )

        val rows = tree.visibleRows("v:music/")
        assertEquals(listOf("v:music/", "v:music/live/", "v:music/"), rows.map { it.group.key })
        assertEquals(listOf(false, false, true), rows.map { it.tracksOnly })
        assertEquals(listOf("m1"), rows.last().ownTracks.map { it.id })
        assertEquals(0, rows.last().depth)
    }

    @Test
    fun volumeRootTracksStayARootOfTheirOwn() {
        val tree = localFolderTree(
            listOf(folder("v:", "", "r1"), folder("v:music/", "Music/", "m1")),
            names
        )

        assertEquals(setOf("v:", "v:music/"), tree.rootKeys.toSet())
        assertTrue(tree.children("v:").isEmpty())
        assertEquals(listOf("r1"), tree.nodes.getValue("v:").group.tracks.map { it.id })
    }

    @Test
    fun sameFolderOnTwoVolumesStaysApart() {
        val tree = localFolderTree(
            listOf(
                folder("sd:music/", "Music/", "s1", volume = "sd"),
                folder("internal:music/", "Music/", "i1", volume = "internal")
            ),
            names
        )

        assertEquals(listOf("internal:music/", "sd:music/"), tree.rootKeys)
        assertEquals(listOf("i1"), tree.roots().first().tracks.map { it.id })
    }

    private fun folder(key: String, path: String, vararg ids: String, volume: String = "v") = LocalFolderGroup(
        key = key,
        name = localFolderName(path),
        path = path,
        volumeName = volume,
        durationMs = ids.size * 1_000L,
        tracks = ids.map(::track)
    )

    private fun track(id: String) = Track(
        id = id,
        title = id,
        artist = "",
        album = "",
        durationMs = 1_000L,
        streamUrl = "content://media/$id",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "Local",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )
}
