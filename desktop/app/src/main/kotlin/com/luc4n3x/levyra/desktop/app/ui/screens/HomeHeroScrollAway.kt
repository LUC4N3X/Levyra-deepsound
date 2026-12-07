package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val HeroScrollBlur = 12.dp
private const val HERO_SCROLL_FOLLOW = 0.2f
private const val HERO_SCROLL_ZOOM = 0.22f
private const val HERO_SCROLL_DIM = 0.22f
private const val HERO_SOFT_BY = 0.55f
private const val HERO_FADE_FROM = 0.2f
private const val HERO_FADE_TO = 0.85f

internal fun Modifier.homeHeroScrollAway(list: LazyListState, itemKey: Any): Modifier =
    graphicsLayer {
        val progress = list.heroProgress(itemKey)
        val moving = progress > 0f && progress < HERO_FADE_TO
        translationY = progress * size.height * HERO_SCROLL_FOLLOW
        val zoom = 1f + progress * HERO_SCROLL_ZOOM
        scaleX = zoom
        scaleY = zoom
        transformOrigin = TransformOrigin(0.5f, 0.35f)
        alpha = 1f - heroSmoothstep(HERO_FADE_FROM, HERO_FADE_TO, progress)
        compositingStrategy = if (moving) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        val radius = HeroScrollBlur.toPx() * heroSmoothstep(0f, HERO_SOFT_BY, progress)
        renderEffect = if (moving && radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
    }.drawWithContent {
        drawContent()
        val progress = list.heroProgress(itemKey)
        if (progress > 0f && progress < HERO_FADE_TO) {
            drawRect(Color.Black.copy(alpha = HERO_SCROLL_DIM * progress))
            val clear = 0.1f + 0.45f * heroSmoothstep(0f, 0.8f, progress)
            val top = size.height * (1f - clear)
            drawRect(
                brush = Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = top, endY = size.height),
                topLeft = Offset(0f, top),
                size = Size(size.width, size.height - top),
                blendMode = BlendMode.DstIn
            )
        }
    }

private fun LazyListState.heroProgress(itemKey: Any): Float {
    val hero = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return 1f
    if (hero.size <= 0) return 0f
    return (-hero.offset / hero.size.toFloat()).coerceIn(0f, 1f)
}

private fun heroSmoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
