package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.YoutubeMusicHomeFeed
import com.luc4n3x.levyra.domain.YoutubeMusicHomeShelf
import com.luc4n3x.levyra.domain.YoutubeMusicHomeShelfStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeMusicHomeUiStateTest {
    private val shown = YouTubeMusicHomeUiState(shelves = listOf(shelf("old")), discovery = listOf(shelf("old discovery")), loading = true)

    @Test
    fun newCountryFeedDropsTheOldDiscoveryShelves() {
        val feed = YoutubeMusicHomeFeed(shelves = listOf(shelf("new")))

        assertEquals(listOf("new"), shown.withMainFeed(feed, sameSource = false).allShelves.map { it.title })
        assertEquals(listOf("new", "old discovery"), shown.withMainFeed(feed, sameSource = true).allShelves.map { it.title })
    }

    @Test
    fun failedCountryFeedKeepsTheShelvesOnScreen() {
        val kept = shown.withMainFeed(YoutubeMusicHomeFeed(), sameSource = false)

        assertEquals(shown.allShelves, kept.allShelves)
        assertFalse(kept.failed || kept.loading)
        assertTrue(YouTubeMusicHomeUiState().withMainFeed(YoutubeMusicHomeFeed(), sameSource = false).failed)
    }

    private fun shelf(title: String) = YoutubeMusicHomeShelf(
        key = title,
        title = title,
        strapline = "",
        thumbnailUrl = "",
        style = YoutubeMusicHomeShelfStyle.Cards,
        items = emptyList()
    )
}
