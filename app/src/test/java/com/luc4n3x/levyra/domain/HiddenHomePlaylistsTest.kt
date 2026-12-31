package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenHomePlaylistsTest {
    @Test
    fun hidingKeepsTheNewestFirstWithoutDuplicates() {
        val first = HiddenHomePlaylists.add(emptyList(), hit("one"))
        val both = HiddenHomePlaylists.add(first, hit("two"))

        assertEquals(listOf("two", "one"), both.map { it.id })
        assertEquals(listOf("one", "two"), HiddenHomePlaylists.add(both, hit("one")).map { it.id })
        assertSame(both, HiddenHomePlaylists.add(both, hit("")))
    }

    @Test
    fun aPlaylistKnownOnlyByBrowseIdMatchesItsPlaylistId() {
        val byBrowseId = PlaylistHit("Mix", "", "", browseId = "VLone")

        assertEquals("one", byBrowseId.catalogId)
        assertTrue(listOf(shelf("a", byBrowseId)).withoutHiddenPlaylists(setOf("one")).isEmpty())
    }

    @Test
    fun hiddenPlaylistsLeaveTheirShelfAndEmptyShelvesDisappear() {
        val shelves = listOf(shelf("a", hit("one"), hit("two")), shelf("b", hit("one")), shelf("c"))

        val shown = shelves.withoutHiddenPlaylists(setOf("one"))

        assertEquals(listOf("a", "c"), shown.map { it.key })
        assertEquals(listOf("two"), shown.first().items.map { it.key })
        assertSame(shelves, shelves.withoutHiddenPlaylists(emptySet()))
    }

    @Test
    fun savedListSurvivesARoundTripAndRejectsDamagedData() {
        val hidden = listOf(HiddenHomePlaylist("one", "Fresh \"drops\"", "https://img/a.jpg"), HiddenHomePlaylist("two", ""))

        assertEquals(hidden, HiddenHomePlaylists.decode(HiddenHomePlaylists.toJson(hidden).toString()))
        assertTrue(HiddenHomePlaylists.decode(null).isEmpty())
        assertTrue(HiddenHomePlaylists.decode("{broken").isEmpty())
        assertEquals(
            listOf("one"),
            HiddenHomePlaylists.decode("""[1, {"title": "no id"}, {"id": "one"}, {"id": " one "}]""").map { it.id }
        )
    }

    private fun hit(id: String) = PlaylistHit(title = "Playlist $id", author = "", thumbnailUrl = "", playlistId = id)

    private fun shelf(key: String, vararg playlists: PlaylistHit) = YoutubeMusicHomeShelf(
        key = key,
        title = key,
        strapline = "",
        thumbnailUrl = "",
        style = YoutubeMusicHomeShelfStyle.Cards,
        items = playlists.map { YoutubeMusicHomeItem(it.catalogId, YoutubeMusicHomeItemKind.Playlist, it.title, "", "", playlist = it) }
    )
}
