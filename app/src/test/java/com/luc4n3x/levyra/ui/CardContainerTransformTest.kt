package com.luc4n3x.levyra.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import coil3.memory.MemoryCache
import com.luc4n3x.levyra.ui.artwork.cachedArtworkKey
import com.luc4n3x.levyra.ui.media.immersiveHeroFraction
import com.luc4n3x.levyra.ui.media.immersiveTopBarProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardContainerTransformTest {
    private val page = Size(1080f, 2400f)
    private val card = Rect(left = 60f, top = 1320f, right = 492f, bottom = 1752f)

    @Test
    fun startFrameCoversTheCardExactly() {
        val frame = cardTransformFrame(card, Offset.Zero, page, cornerPx = 72f, progress = 0f)
        assertEquals(card.left, frame.translationX, 0.01f)
        assertEquals(card.top, frame.translationY, 0.01f)
        assertEquals(card.width, page.width * frame.scale, 0.01f)
        assertEquals(card.height, frame.clipHeight * frame.scale, 0.01f)
        assertEquals(72f, frame.clipRadius * frame.scale, 0.01f)
        assertEquals(1f, frame.coverAlpha, 0f)
    }

    @Test
    fun endFrameIsTheUntransformedPage() {
        val frame = cardTransformFrame(card, Offset.Zero, page, cornerPx = 72f, progress = 1f)
        assertEquals(1f, frame.scale, 0f)
        assertEquals(0f, frame.translationX, 0f)
        assertEquals(0f, frame.translationY, 0f)
        assertEquals(page.height, frame.clipHeight, 0.01f)
        assertEquals(0f, frame.clipRadius, 0f)
        assertEquals(0f, frame.coverAlpha, 0f)
    }

    @Test
    fun widthLeadsHeightSoTheShapeStaysCoverLikeAndOvershootIsClamped() {
        val half = cardTransformFrame(card, Offset.Zero, page, cornerPx = 72f, progress = 0.5f)
        assertEquals((card.width + page.width) / 2f, page.width * half.scale, 0.01f)
        assertEquals(card.height + (page.height - card.height) * 0.25f, half.clipHeight * half.scale, 0.01f)
        assertEquals(card.left / 2f, half.translationX, 0.01f)
        assertEquals(cardTransformFrame(card, Offset.Zero, page, 72f, 1f), cardTransformFrame(card, Offset.Zero, page, 72f, 1.04f))
    }

    @Test
    fun pageOffsetIsSubtractedFromTheCardPosition() {
        val frame = cardTransformFrame(card, Offset(0f, 100f), page, cornerPx = 0f, progress = 0f)
        assertEquals(card.top - 100f, frame.translationY, 0.01f)
    }

    @Test
    fun coverStaysSolidWhileItGrowsThenHandsOffToThePage() {
        assertEquals(1f, cardCoverAlpha(0f), 0f)
        assertEquals(1f, cardCoverAlpha(0.35f), 0f)
        assertEquals(0.5f, cardCoverAlpha(0.575f), 0.0001f)
        assertEquals(0f, cardCoverAlpha(0.8f), 0f)
        assertEquals(0f, cardCoverAlpha(1f), 0f)
    }

    @Test
    fun heroFractionFollowsScrollAndStaysBounded() {
        assertEquals(0f, immersiveHeroFraction(0f, 1000f), 0f)
        assertEquals(0.25f, immersiveHeroFraction(250f, 1000f), 0f)
        assertEquals(1f, immersiveHeroFraction(Float.POSITIVE_INFINITY, 1000f), 0f)
        assertEquals(0f, immersiveHeroFraction(400f, 0f), 0f)
    }

    @Test
    fun topBarHandsOffJustBeforeTheHeroLeaves() {
        val hero = 1080f
        val bar = 200f
        assertEquals(0f, immersiveTopBarProgress(hero - bar - bar * 0.9f, hero, bar), 0f)
        assertEquals(1f, immersiveTopBarProgress(hero - bar, hero, bar), 0.0001f)
        assertEquals(0.5f, immersiveTopBarProgress(hero - bar - bar * 0.45f, hero, bar), 0.0001f)
        assertEquals(1f, immersiveTopBarProgress(Float.POSITIVE_INFINITY, hero, bar), 0f)
    }

    @Test
    fun cachedArtworkKeyPrefersCandidateOrder() {
        val small = MemoryCache.Key("https://img.test/a=w120")
        val raw = MemoryCache.Key("https://img.test/a")
        val other = MemoryCache.Key("https://img.test/b")
        val keys = setOf(small, raw, other)
        assertEquals(raw, cachedArtworkKey(keys, listOf("https://img.test/a", "https://img.test/a=w120")))
        assertEquals(small, cachedArtworkKey(keys, listOf("https://img.test/missing", "https://img.test/a=w120")))
        assertNull(cachedArtworkKey(keys, listOf("https://img.test/missing")))
    }
}
