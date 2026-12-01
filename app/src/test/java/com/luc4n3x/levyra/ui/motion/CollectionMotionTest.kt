package com.luc4n3x.levyra.ui.motion

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CollectionMotionTest {
    private val page = Rect(40f, 60f, 440f, 860f)
    private val card = Rect(120f, 240f, 280f, 400f)

    @Test fun startsAtTappedCardInWindowCoordinates() {
        val transform = collectionTransform(card, page, 0f, true)!!
        assertEquals(0.4f, transform.scaleX, 0.0001f)
        assertEquals(0.2f, transform.scaleY, 0.0001f)
        assertEquals(80f, transform.translationX, 0.0001f)
        assertEquals(180f, transform.translationY, 0.0001f)
    }

    @Test fun fullyOpenHasNoResidualTransform() {
        val transform = collectionTransform(card, page, 1f, true)!!
        assertEquals(1f, transform.scaleX, 0f)
        assertEquals(1f, transform.scaleY, 0f)
        assertEquals(0f, transform.translationX, 0f)
        assertEquals(0f, transform.translationY, 0f)
    }

    @Test fun absentOrInvalidGeometryUsesFallback() {
        assertNull(collectionTransform(null, page, 0f, true))
        assertNull(collectionTransform(Rect.Zero, page, 0f, true))
        assertNull(collectionTransform(card, Rect.Zero, 0f, true))
        assertNull(collectionTransform(Rect(Float.NaN, 0f, 10f, 10f), page, 0f, true))
        assertNull(collectionTransform(card, page, Float.NaN, true))
    }

    @Test fun reducedMotionDoesNotTransformThePage() {
        assertNull(collectionTransform(card, page, 0f, false))
    }

    @Test fun scrollProgressClampsAndHandlesHeaderRecycling() {
        assertEquals(0f, collectionHeaderProgress(0, 0, 400f), 0f)
        assertEquals(0.5f, collectionHeaderProgress(0, 200, 400f), 0f)
        assertEquals(1f, collectionHeaderProgress(0, 600, 400f), 0f)
        assertEquals(1f, collectionHeaderProgress(2, 0, 400f), 0f)
        assertEquals(0f, collectionHeaderProgress(0, 0, 0f), 0f)
    }

    @Test fun rapidTapsOnlyUseTheMostRecentCard() {
        val motion = CollectionMotionState()
        val first = CollectionCardSource("album:first", motion)
        val second = CollectionCardSource("album:second", motion)
        first.open {}
        second.open {}
        assertSame(second, motion.take("album:second"))
        assertNull(motion.take("album:first"))
    }

    @Test fun unrelatedOverlayCannotConsumeAnotherCardsOrigin() {
        val motion = CollectionMotionState()
        val source = CollectionCardSource("playlist:first", motion)
        source.open {}
        assertNull(motion.take("album:other"))
        assertSame(source, motion.take("playlist:first"))
    }

    @Test fun delayedProgrammaticNavigationCannotReuseAStaleTap() {
        var now = 0L
        val motion = CollectionMotionState { now }
        CollectionCardSource("album:first", motion).open {}
        now = 3_000_000_000L
        assertNull(motion.take("album:first"))
    }

    @Test fun originIsConsumedOncePerOpen() {
        val motion = CollectionMotionState()
        val source = CollectionCardSource("album:first", motion)
        source.open {}
        assertSame(source, motion.take("album:first"))
        assertNull(motion.take("album:first"))
    }
}
