package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.model.CatalogPage
import com.luc4n3x.levyra.desktop.core.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogPageOrderTest {
    @Test fun anOriginalFoundOnALaterPageMovesAboveTheCovers() {
        val cover = Track(id = "cover", title = "Song", artist = "Someone", videoUrl = "")
        val original = Track(id = "original", title = "Song", artist = "The Artist", videoUrl = "")

        val page = CatalogPage(tracks = listOf(cover))
            .mergedWith(CatalogPage(tracks = listOf(original)))
            .originalsFirst("song - artist")

        assertEquals(listOf("original", "cover"), page.tracks.map(Track::id))
    }
}
