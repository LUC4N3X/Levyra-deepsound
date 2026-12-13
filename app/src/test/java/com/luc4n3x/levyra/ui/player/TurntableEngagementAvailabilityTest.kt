package com.luc4n3x.levyra.ui.player

import com.luc4n3x.levyra.domain.YoutubeCommentsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurntableEngagementAvailabilityTest {

    @Test
    fun `no teaser is absent even while a track resolves`() {
        assertEquals(
            TurntableEngagementAvailability.Absent,
            turntableEngagementAvailability(hasTeaser = false, comments = YoutubeCommentsState(), isResolving = true)
        )
    }

    @Test
    fun `a fresh track that is still resolving is pending`() {
        assertEquals(
            TurntableEngagementAvailability.Pending,
            turntableEngagementAvailability(hasTeaser = true, comments = YoutubeCommentsState(), isResolving = true)
        )
    }

    @Test
    fun `comments being fetched are pending`() {
        assertEquals(
            TurntableEngagementAvailability.Pending,
            turntableEngagementAvailability(
                hasTeaser = true,
                comments = YoutubeCommentsState(videoId = "abc", loading = true),
                isResolving = false
            )
        )
    }

    @Test
    fun `loaded or failed comments are available`() {
        assertEquals(
            TurntableEngagementAvailability.Available,
            turntableEngagementAvailability(
                hasTeaser = true,
                comments = YoutubeCommentsState(videoId = "abc", loaded = true),
                isResolving = true
            )
        )
        assertEquals(
            TurntableEngagementAvailability.Available,
            turntableEngagementAvailability(
                hasTeaser = true,
                comments = YoutubeCommentsState(videoId = "abc", error = "unavailable"),
                isResolving = false
            )
        )
    }

    @Test
    fun `a resolved track whose comments were never requested stays available`() {
        assertEquals(
            TurntableEngagementAvailability.Available,
            turntableEngagementAvailability(hasTeaser = true, comments = YoutubeCommentsState(), isResolving = false)
        )
    }

    @Test
    fun `pending keeps a row that was shown`() {
        assertTrue(turntableEngagementShown(TurntableEngagementAvailability.Pending, settledShown = true))
    }

    @Test
    fun `pending keeps a row that was hidden`() {
        assertFalse(turntableEngagementShown(TurntableEngagementAvailability.Pending, settledShown = false))
    }

    @Test
    fun `settling resolves a pending row either way`() {
        assertTrue(turntableEngagementShown(TurntableEngagementAvailability.Available, settledShown = false))
        assertFalse(turntableEngagementShown(TurntableEngagementAvailability.Absent, settledShown = true))
    }
}
