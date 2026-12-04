package com.luc4n3x.levyra.ui.media

import android.os.Build
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities
import kotlin.math.roundToInt

@Stable
internal class ImmersiveHeroScroll(private val listState: LazyListState) {
    internal var heroHeightPx = 0f
    internal var blur = false
    internal val blurEffects = HashMap<Int, RenderEffect>()

    fun offsetPx(): Float =
        if (listState.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY else listState.firstVisibleItemScrollOffset.toFloat()

    fun heroFraction(): Float = immersiveHeroFraction(offsetPx(), heroHeightPx)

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

internal fun Modifier.immersiveHeroArtworkMotion(scroll: ImmersiveHeroScroll?): Modifier =
    if (scroll == null) this else graphicsLayer {
        val height = size.height
        if (height <= 0f) return@graphicsLayer
        val offset = scroll.offsetPx().coerceIn(0f, height)
        val fraction = offset / height
        val zoom = 1f + HERO_ZOOM * fraction
        transformOrigin = TransformOrigin(0.5f, 0f)
        translationY = offset * HERO_PARALLAX
        scaleX = zoom
        scaleY = zoom
        renderEffect = if (scroll.blur) scroll.heroBlur(fraction, HeroMaxBlur.toPx()) else null
    }

internal fun Modifier.immersiveHeroDim(scroll: ImmersiveHeroScroll?, base: Color): Modifier =
    if (scroll == null) this else drawBehind {
        val fraction = scroll.heroFraction()
        if (fraction > 0f) drawRect(base, alpha = HERO_MAX_DIM * fraction)
    }

internal fun Modifier.immersiveHeroTitleMotion(scroll: ImmersiveHeroScroll?): Modifier =
    if (scroll == null) this else graphicsLayer {
        val fraction = scroll.heroFraction()
        alpha = 1f - ((fraction - HERO_TITLE_FADE_START) / (1f - HERO_TITLE_FADE_START)).coerceIn(0f, 1f)
        translationY = -fraction * HeroTitleLift.toPx()
        compositingStrategy = CompositingStrategy.ModulateAlpha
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

private fun ImmersiveHeroScroll.heroBlur(fraction: Float, maxRadiusPx: Float): RenderEffect? {
    val step = kotlin.math.ceil(fraction.coerceIn(0f, 1f) * HERO_BLUR_STEPS).toInt()
    if (step == 0) return null
    val radius = (blurRadiusCap(maxRadiusPx) * step / HERO_BLUR_STEPS).roundToInt()
    if (radius < 1) return null
    return blurEffects.getOrPut(radius) { BlurEffect(radius.toFloat(), radius.toFloat(), TileMode.Clamp) }
}

internal fun blurRadiusCap(radiusPx: Float, sdk: Int = Build.VERSION.SDK_INT): Float =
    if (sdk <= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) radiusPx.coerceAtMost(SINGLE_PASS_BLUR_PX) else radiusPx

private const val HERO_BLUR_STEPS = 6
private const val SINGLE_PASS_BLUR_PX = 54f
private const val HERO_PARALLAX = 0.45f
private const val HERO_ZOOM = 0.06f
private const val HERO_MAX_DIM = 0.6f
private const val HERO_TITLE_FADE_START = 0.72f
private const val TOP_BAR_HANDOFF_SPAN = 0.9f
private val HeroMaxBlur = 24.dp
private val HeroTitleLift = 24.dp
private val TopBarSoftEdge = 20.dp
private val TopBarTitleRise = 10.dp
