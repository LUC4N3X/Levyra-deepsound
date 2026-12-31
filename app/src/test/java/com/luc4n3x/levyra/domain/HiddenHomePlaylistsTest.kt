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
    fun aHiddenCollectionStaysHiddenWhenItsPositionChanges() {
        fun collection(id: String) =
            HomeEditorialCollection(id, HomeCollectionKind.Editorial, "", emptyList(), HomeCollectionSource.Editorial, false, 0, 0)
        val hidden = setOf(homeCollectionKey("editorial-123-4"))

        val shown = listOf(collection("editorial-123-0"), collection("editorial-99-4"), collection("charts")).withoutHiddenCollections(hidden)

        assertEquals(listOf("editorial-99-4", "charts"), shown.map { it.id })
    }

    @Test
    fun blockedSongsAndExcludedArtistsLeaveTheFeed() {
        val blocked = song("dQw4w9WgXcQ", "First")
        val kept = song("aaaaaaaaaaa", "First")
        val excluded = song("bbbbbbbbbbb", "Second")
        val artist = YoutubeMusicHomeItem("artist", YoutubeMusicHomeItemKind.Artist, "Second", "", "", artist = ArtistHit("Second", "", "", 0, 0, browseId = "UC2"))
        val songs = shelf("songs").copy(items = listOf(blocked, kept, excluded))
        val shelves = listOf(songs, shelf("artists").copy(items = listOf(artist)), shelf("lists", hit("one")))
        val exclusions = ArtistExclusions.from(listOf(ExcludedArtist("", "Second", 0L)))
            .copy(blockedTrackKeys = contentTrackKeys(checkNotNull(blocked.track)).toSet())

        val shown = shelves.withoutExcluded(exclusions)

        assertEquals(listOf("songs", "lists"), shown.map { it.key })
        assertEquals(listOf(kept), shown.first().items)
        assertSame(shelves, shelves.withoutExcluded(ArtistExclusions.Empty))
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

    private fun song(id: String, artist: String) =
        YoutubeMusicHomeItem(id, YoutubeMusicHomeItemKind.Song, id, artist, "", track = Track(
            id = id,
            title = id,
            artist = artist,
            album = "",
            durationMs = 1_000L,
            streamUrl = "",
            videoUrl = "",
            thumbnailUrl = "",
            largeThumbnailUrl = "",
            source = "test",
            moodTags = emptySet(),
            energy = 0,
            vocal = 0,
            replayScore = 0,
            cacheScore = 0,
            accentStart = 0,
            accentEnd = 0
        ))

    private fun shelf(key: String, vararg playlists: PlaylistHit) = YoutubeMusicHomeShelf(
        key = key,
        title = key,
        strapline = "",
        thumbnailUrl = "",
        style = YoutubeMusicHomeShelfStyle.Cards,
        items = playlists.map { YoutubeMusicHomeItem(it.catalogId, YoutubeMusicHomeItemKind.Playlist, it.title, "", "", playlist = it) }
    )
}
