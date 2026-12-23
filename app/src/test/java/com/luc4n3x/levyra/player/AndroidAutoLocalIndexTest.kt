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

    private fun score(query: String, title: String, artist: String, album: String = ""): Int? =
        androidAutoSearchScore(searchQueryKey(query), searchQueryTokens(query) - setOf("by", "the"), title, artist, album)
}
