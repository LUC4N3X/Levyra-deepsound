package com.luc4n3x.levyra.ui.media

import android.os.Build
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities

@Stable
internal class ImmersiveHeroScroll(private val listState: LazyListState) {
    internal var heroHeightPx = 0f
    internal var blur = false

    fun offsetPx(): Float =
        if (listState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY else listState.firstVisibleItemScrollOffset.toFloat()

    fun topBarProgress(topBarPx: Float): Float = immersiveTopBarProgress(offsetPx(), heroHeightPx, topBarPx)
}

internal fun immersiveHeroFraction(offsetPx: Float, heroHeightPx: Float): Float =
    if (heroHeightPx <= 0f) 0f else (offsetPx / heroHeightPx).coerceIn(0f, 1f)

internal fun immersiveTopBarProgress(offsetPx: Float, heroHeightPx: Float, topBarPx: Float): Float {
    if (heroHeightPx <= 0f || topBarPx <= 0f) return if (offsetPx > 0f) 1f else 0f
    val range = topBarPx * TOP_BAR_HANDOFF_SPAN
    val start = (heroHeightPx - topBarPx - range).coerceAtLeast(0f)
    return ((offsetPx - start) / range).coerceIn(0f, 1f)
}

@Composable
internal fun rememberImmersiveHeroScroll(listState: LazyListState): ImmersiveHeroScroll =
    remember(listState) { ImmersiveHeroScroll(listState) }

@Composable
internal fun ImmersiveHeroScroll?.activeMotion(): ImmersiveHeroScroll? {
    if (this == null || !LevyraIsDefaultSkin || !LocalAnimationsEnabled.current) return null
    val capabilities = LocalLevyraVisualCapabilities.current
    if (!capabilities.decorativeMotion) return null
    blur = capabilities.heavyBlur
    return this
}

internal fun Modifier.immersiveHeroFrame(scroll: ImmersiveHeroScroll?): Modifier =
    if (scroll == null) this else clipToBounds().onSizeChanged { scroll.heroHeightPx = it.height.toFloat() }

internal fun Modifier.immersiveHeroScrollAway(scroll: ImmersiveHeroScroll?): Modifier =
    if (scroll == null) this else heroScrollAway(scroll.blur) { height -> immersiveHeroFraction(scroll.offsetPx(), height) }

internal fun Modifier.heroScrollAway(blur: Boolean, progress: (heightPx: Float) -> Float): Modifier =
    graphicsLayer {
            val value = progress(size.height)
            translationY = value * size.height * HERO_SCROLL_FOLLOW
            val zoom = 1f + value * HERO_SCROLL_ZOOM
            scaleX = zoom
            scaleY = zoom
            transformOrigin = TransformOrigin(0.5f, 0.35f)
            alpha = 1f - heroSmoothstep(HERO_FADE_FROM, HERO_FADE_TO, value)
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        .graphicsLayer {
            val value = progress(size.height)
            val moving = value > 0f && value < HERO_FADE_TO
            compositingStrategy = if (moving) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            renderEffect = if (blur && moving && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val radius = HeroScrollBlur.toPx() * heroSmoothstep(0f, HERO_SOFT_BY, value)
                if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
            } else {
                null
            }
        }
        .drawWithContent {
            drawContent()
            val value = progress(size.height)
            if (value > 0f && value < HERO_FADE_TO) {
                drawRect(Color.Black.copy(alpha = HERO_SCROLL_DIM * value))
                val clear = 0.1f + 0.45f * heroSmoothstep(0f, 0.8f, value)
                val top = size.height * (1f - clear)
                drawRect(
                    brush = Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = top, endY = size.height),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, size.height - top),
                    blendMode = BlendMode.DstIn
                )
            }
        }

private fun heroSmoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun ImmersiveHeroScroll?.measured(): ImmersiveHeroScroll? = this?.takeIf { it.heroHeightPx > 0f }

internal fun immersiveTopBarTitleHidden(continuous: Boolean, collapsed: Boolean, collapseAnimation: Float): Boolean =
    if (continuous) !collapsed else collapseAnimation <= 0.05f

internal fun Modifier.immersiveTopBarBackground(fill: Color, continuous: () -> Boolean, progress: Density.() -> Float): Modifier =
    drawBehind {
        val value = progress()
        if (value < 1f) {
            drawRect(brush = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.42f * (1f - value)), 1f to Color.Transparent))
        }
        if (value <= 0f) return@drawBehind
        val solid = fill.copy(alpha = value * 0.96f)
        drawRect(solid)
        if (!continuous()) return@drawBehind
        val edge = TopBarSoftEdge.toPx()
        drawRect(
            brush = Brush.verticalGradient(0f to solid, 1f to solid.copy(alpha = 0f), startY = size.height, endY = size.height + edge),
            topLeft = Offset(0f, size.height),
            size = Size(size.width, edge)
        )
    }

internal fun Modifier.immersiveTopBarTitle(continuous: () -> Boolean, progress: Density.() -> Float): Modifier =
    graphicsLayer {
        val value = progress()
        alpha = value
        translationY = if (continuous()) (1f - value) * TopBarTitleRise.toPx() else 0f
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

internal fun blurRadiusCap(radiusPx: Float, sdk: Int = Build.VERSION.SDK_INT): Float =
    if (sdk <= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) radiusPx.coerceAtMost(SINGLE_PASS_BLUR_PX) else radiusPx

private const val SINGLE_PASS_BLUR_PX = 54f
private const val HERO_SCROLL_FOLLOW = 0.2f
private const val HERO_SCROLL_ZOOM = 0.22f
private const val HERO_SCROLL_DIM = 0.22f
private const val HERO_SOFT_BY = 0.55f
private const val HERO_FADE_FROM = 0.2f
private const val HERO_FADE_TO = 0.85f
private const val TOP_BAR_HANDOFF_SPAN = 0.9f
private val HeroScrollBlur = 12.dp
private val TopBarSoftEdge = 20.dp
private val TopBarTitleRise = 10.dp
