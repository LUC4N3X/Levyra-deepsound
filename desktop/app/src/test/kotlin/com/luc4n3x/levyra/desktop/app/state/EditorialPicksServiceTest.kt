package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.moods.MoodPlaylist
import com.luc4n3x.levyra.desktop.core.moods.MoodShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class EditorialPicksServiceTest {
    private fun playlist(id: String) = MoodPlaylist(id, id, "", "")
    private fun shelf(vararg ids: String) = MoodShelf("Shelf", ids.map(::playlist))
    private val picks = listOf(playlist("editorial:viral:IT:B08DK7Z72X"), playlist("editorial:rising:IT:B08T9JFDLM"))

    @Test
    fun refreshReplacesPickCardsInPlace() {
        val shelves = listOf(shelf("a", "pick", "b"))
        val refreshed = refreshedEditorialPicks(shelves, listOf(MoodPlaylist("pick", "New", "", "cover")))
        assertEquals(listOf("a", "pick", "b"), refreshed.single().playlists.map { it.id })
        assertEquals("cover", refreshed.single().playlists[1].artworkUrl)
    }

    @Test
    fun refreshAddsPicksThatFailedToLoadBefore() {
        val refreshed = refreshedEditorialPicks(listOf(shelf("a", "b", "c", picks.first().id)), picks)
        assertEquals(listOf("a", "b", picks.last().id, "c", picks.first().id), refreshed.single().playlists.map { it.id })
    }

    @Test
    fun replacesChartVideoPlaylists() {
        val result = withEditorialPicks(listOf(shelf("trend", "PL4fGSI1pDJn4BS_9asdKGOdwGJr-5JJVu", "PL4fGSI1pDJn5BPviUFX4a3IMnAgyknC68", "mix")), picks)
        assertEquals(listOf("trend", "editorial:viral:IT:B08DK7Z72X", "editorial:rising:IT:B08T9JFDLM", "mix"), result.single().playlists.map { it.id })
    }

    @Test
    fun insertsWhenNoChartVideosAndKeepsUntouchedWithoutPicks() {
        assertEquals(listOf("a", "b", "editorial:viral:IT:B08DK7Z72X", "editorial:rising:IT:B08T9JFDLM"), withEditorialPicks(listOf(shelf("a", "b")), picks).single().playlists.map { it.id })
        val shelves = listOf(shelf("a"))
        assertSame(shelves, withEditorialPicks(shelves, emptyList()))
    }
}
