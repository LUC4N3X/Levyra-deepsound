package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.feature.search.searchQueryKey
import com.luc4n3x.levyra.feature.search.searchQueryTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAutoLocalIndexTest {
    @Test
    fun everySongStaysReachableThroughItsLetter() {
        val songs = ('A'..'Z').flatMap { letter -> (1..90).map { "$letter song $it" } }
        val sections = songs.androidAutoSections(80, { it.first() - 'A' }, { ('A' + it).toString() })
        assertEquals(songs, sections.values.flatten())
        assertTrue(sections.values.all { it.size <= 80 })
        assertEquals(listOf("A", "A 2", "B", "B 2"), sections.keys.take(4))
    }

    @Test
    fun lettersAreOrderedWhileSongsKeepTheLibraryOrder() {
        val sections = listOf("Zebra", "Beta", "Alpha", "Bravo")
            .androidAutoSections(80, { it.first() - 'A' }, { ('A' + it).toString() })
        assertEquals(listOf("A", "B", "Z"), sections.keys.toList())
        assertEquals(listOf("Beta", "Bravo"), sections["B"])
    }

    @Test
    fun aHugeListGroupsItsSectionsByLetter() {
        val songs = ('A'..'Z').flatMap { letter -> (1..if (letter == 'B') 10 else 330).map { "$letter song $it" } }
        val sections = songs.androidAutoSections(80, { it.first() - 'A' }, { ('A' + it).toString() })
        assertTrue(sections.size > 80)
        val folders = sections.androidAutoSectionFolders(null, 80).keys.toList()
        assertEquals(listOf("A…", "B", "C…"), folders.take(3))
        val opened = folders.flatMap { label ->
            sections[label] ?: sections.androidAutoSectionFolders(label, 80).keys.flatMap(sections::getValue)
        }
        assertEquals(songs, opened)
        val fewer = sections.filterKeys { it.startsWith("A") }
        assertEquals(fewer.keys, fewer.androidAutoSectionFolders(null, 80).keys)
    }

    @Test
    fun oneLetterWithThousandsOfSongsStaysWithinEveryRowLimit() {
        val songs = (1..6_401).map { "A song $it" }
        val sections = songs.androidAutoSections(80, { 0 }, { "A" })
        val folders = sections.androidAutoSectionFolders(null, 80).keys.toList()
        assertEquals(listOf("A…", "A 81"), folders)
        val opened = folders.flatMap { label ->
            sections[label] ?: sections.androidAutoSectionFolders(label, 80).keys.also { assertTrue(it.size <= 80) }.flatMap(sections::getValue)
        }
        assertEquals(songs, opened)
        val more = (1..6_500).map { "A song $it" }.androidAutoSections(80, { 0 }, { "A" })
        assertEquals(listOf("A…", "A… 2"), more.androidAutoSectionFolders(null, 80).keys.toList())
        assertEquals(listOf("A 81", "A 82"), more.androidAutoSectionFolders("A… 2", 80).keys.toList())
    }

    @Test
    fun aLongAlbumOrArtistKeepsItsOrderInNumberedSections() {
        val tracks = (1..170).toList()
        val sections = tracks.androidAutoNumberedSections(80)
        assertEquals(listOf("1–80", "81–160", "161–170"), sections.keys.toList())
        assertEquals(tracks, sections.values.flatten())
        assertTrue(tracks.take(80).androidAutoNumberedSections(80).isEmpty())
    }

    @Test
    fun aSpokenTitleIsNeverAnsweredByAnAlbumOrArtistName() {
        val titled = AndroidAutoSpokenRequest(listOf("Morning Light"), "Morning Light", namesAlbum = false)
        assertNull(spoken(titled, "Another Day", "Someone", "Morning Light"))
        assertNull(spoken(titled, "Another Day", "Morning Light"))
        assertEquals(6, spoken(titled, "Morning Light", "Someone"))
        assertNull(spoken(titled.copy(title = null), "Another Day", "Someone", "Morning Light"))
        assertEquals(WHOLE_WORD_SCORE, spoken(titled.copy(title = null, namesAlbum = true), "Another Day", "Someone", "Morning Light"))
    }

    @Test
    fun anArtistHintKeepsTheRequestedSong() {
        val words = androidAutoNamedWords("Hotel California", null, "Eagles", artistOnly = false)
        assertEquals("Hotel California Eagles", words)
        assertEquals(5, score(words, "Hotel California", "Eagles"))
        assertNull(score(words, "Desperado", "Eagles"))
        assertEquals("Eagles", androidAutoNamedWords("songs by Eagles", null, "Eagles", artistOnly = true))
        assertEquals("Desperado Eagles", androidAutoNamedWords("play it", "Desperado", "Eagles", artistOnly = false))
        assertEquals("", androidAutoNamedWords("Hotel California", null, null, artistOnly = false))
    }

    @Test
    fun aSpokenTitleWithAnEditionStillFindsTheSong() {
        val request = AndroidAutoSpokenRequest(listOf("it's all i can do by the cars"), "It's All I Can Do (2003 Remaster)", namesAlbum = false)
        assertEquals(5, spoken(request, "It’s All I Can Do", "The Cars"))
    }

    @Test
    fun spokenTitleAndArtistBeatALooserMatch() {
        val exact = score("it's all I can do by the cars", "It’s All I Can Do", "The Cars")
        val loose = score("it's all I can do by the cars", "It's All I Can Do (Live)", "The Cars", "Cars Unlocked")
        assertEquals(5, exact)
        assertEquals(WHOLE_WORD_SCORE, loose)
    }

    @Test
    fun partOfAWordIsTooWeakForASpokenRequest() {
        assertEquals(0, score("hello", "Othello", "Someone"))
        assertEquals(6, score("hello", "Hello", "Someone"))
        assertEquals(2, score("駆ける", "夜に駆ける", "YOASOBI"))
    }

    @Test
    fun accentsAndPunctuationDoNotHideASong() {
        assertEquals(6, score("dont fear the reaper", "(Dont Fear) The Reaper", "Blue Öyster Cult"))
        assertEquals(3, score("blue oyster cult", "(Don't Fear) The Reaper", "Blue Öyster Cult"))
    }

    @Test
    fun unrelatedAndEmptyRequestsDoNotMatch() {
        assertNull(score("hotel california", "It's All I Can Do", "The Cars"))
        assertNull(score("--", "It's All I Can Do", "The Cars"))
    }

    private fun spoken(request: AndroidAutoSpokenRequest, title: String, artist: String, album: String = ""): Int? =
        request.queries.first().let { query ->
            request.score(searchQueryKey(query), searchQueryTokens(query) - setOf("by", "the"), title, artist, album)
        }

    private fun score(query: String, title: String, artist: String, album: String = ""): Int? =
        androidAutoSearchScore(searchQueryKey(query), searchQueryTokens(query) - setOf("by", "the"), title, artist, album)
}
