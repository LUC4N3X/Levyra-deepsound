package com.luc4n3x.levyra.ui

import android.os.Build
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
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

private val SoundtrackScrollBlur = 12.dp
private const val SOUNDTRACK_ITEM_KEY = "home-top"
private const val SOUNDTRACK_SCROLL_FOLLOW = 0.2f
private const val SOUNDTRACK_SCROLL_ZOOM = 0.22f
private const val SOUNDTRACK_SCROLL_DIM = 0.22f
private const val SOUNDTRACK_SOFT_BY = 0.55f
private const val SOUNDTRACK_FADE_FROM = 0.2f
private const val SOUNDTRACK_FADE_TO = 0.85f

@Stable
internal class SoundtrackScrollState(private val list: LazyListState) {
    val progress: Float
        get() {
            val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == SOUNDTRACK_ITEM_KEY } ?: return 1f
            if (hero.size <= 0) return 0f
            return (-hero.offset / hero.size.toFloat()).coerceIn(0f, 1f)
        }
}

internal fun Modifier.soundtrackScrollAway(state: SoundtrackScrollState): Modifier =
    graphicsLayer {
            val progress = state.progress
            val moving = progress > 0f && progress < SOUNDTRACK_FADE_TO
            translationY = progress * size.height * SOUNDTRACK_SCROLL_FOLLOW
            val zoom = 1f + progress * SOUNDTRACK_SCROLL_ZOOM
            scaleX = zoom
            scaleY = zoom
            transformOrigin = TransformOrigin(0.5f, 0.35f)
            alpha = 1f - soundtrackSmoothstep(SOUNDTRACK_FADE_FROM, SOUNDTRACK_FADE_TO, progress)
            compositingStrategy = if (moving) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            renderEffect = if (moving && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val radius = SoundtrackScrollBlur.toPx() * soundtrackSmoothstep(0f, SOUNDTRACK_SOFT_BY, progress)
                if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
            } else {
                null
            }
        }
        .drawWithContent {
            drawContent()
            val progress = state.progress
            if (progress > 0f && progress < SOUNDTRACK_FADE_TO) {
                drawRect(Color.Black.copy(alpha = SOUNDTRACK_SCROLL_DIM * progress))
                val clear = 0.1f + 0.45f * soundtrackSmoothstep(0f, 0.8f, progress)
                val top = size.height * (1f - clear)
                drawRect(
                    brush = Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = top, endY = size.height),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, size.height - top),
                    blendMode = BlendMode.DstIn
                )
            }
        }

private fun soundtrackSmoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
