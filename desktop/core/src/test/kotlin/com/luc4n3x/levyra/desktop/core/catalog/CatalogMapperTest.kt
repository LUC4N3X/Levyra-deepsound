package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.domain.AudioVersionUpload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

class CatalogMapperTest {

    @Test
    fun `playlist ids come from the list parameter`() {
        assertEquals(
            "PL123",
            CatalogMapper.collectionIdOf("https://www.youtube.com/playlist?list=PL123")
        )
        assertEquals(
            "PL123",
            CatalogMapper.collectionIdOf("https://www.youtube.com/watch?v=abc&list=PL123&index=2")
        )
    }

    @Test
    fun `channel ids come from the channel path`() {
        assertEquals(
            "UC123",
            CatalogMapper.collectionIdOf("https://www.youtube.com/channel/UC123")
        )
        assertEquals(
            "UC123",
            CatalogMapper.collectionIdOf("https://www.youtube.com/channel/UC123/videos")
        )
    }

    @Test
    fun `unknown urls are used as identifier`() {
        assertEquals("https://example.com", CatalogMapper.collectionIdOf("https://example.com"))
    }

    @Test
    fun `uploads keep what tells two versions apart`() {
        fun item(seconds: Long) = StreamInfoItem(0, "https://www.youtube.com/watch?v=olderCopy01", "Song", StreamType.VIDEO_STREAM).apply {
            uploaderName = "Archive"
            duration = seconds
            textualUploadDate = "8 years ago"
        }

        assertEquals(
            AudioVersionUpload("olderCopy01", "Song", "Archive", 200_000L, "8 years ago"),
            CatalogMapper.toUpload(item(200))
        )
        assertNull(CatalogMapper.toUpload(item(-1)))
        assertNull(CatalogMapper.toUpload(item(30).apply { isShortFormContent = true }))
    }

    @Test
    fun `music songs keep the channel of their artist`() {
        fun track(url: String, uploaderUrl: String?) = requireNotNull(
            CatalogMapper.toTrack(
                StreamInfoItem(0, url, "Song", StreamType.AUDIO_STREAM).apply {
                    uploaderName = "Synthetic"
                    this.uploaderUrl = uploaderUrl
                }
            )
        )
        val channel = "https://www.youtube.com/channel/UCquiet"
        val song = track("https://music.youtube.com/watch?v=abc", channel)

        assertEquals(CollectionRef("UCquiet", "Synthetic", url = channel, kind = CollectionKind.ARTIST), song.artistRef())
        assertEquals(unresolvedArtist("Synthetic"), track("https://www.youtube.com/watch?v=abc", channel).artistRef())
        assertEquals(unresolvedArtist("Synthetic"), track("https://music.youtube.com/watch?v=abc", null).artistRef())
    }

    @Test
    fun `topic suffix is removed from artist names`() {
        assertEquals("Artista", CatalogMapper.cleanArtist("Artista - Topic"))
        assertEquals("Artista", CatalogMapper.cleanArtist("  Artista  "))
        assertEquals("", CatalogMapper.cleanArtist("   "))
    }
}
