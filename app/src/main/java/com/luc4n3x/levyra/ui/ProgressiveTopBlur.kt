package com.luc4n3x.levyra.ui

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

@Composable
internal fun rememberTopBlurGlass(): GlassBackdropState =
    rememberGlassBackdropState(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && rememberGlassBlurAllowed())

internal fun topBlurProgress(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    distancePx: Float,
    leadingItemSize: (Int) -> Int? = { null }
): Float {
    val distance = distancePx.coerceAtLeast(1f)
    var scrolled = firstVisibleItemScrollOffset.toFloat()
    for (index in 0 until firstVisibleItemIndex) {
        scrolled += leadingItemSize(index) ?: return 1f
        if (scrolled >= distance) return 1f
    }
    return (scrolled / distance).coerceIn(0f, 1f)
}

internal fun topBlurStep(progress: Float): Int =
    ceil(progress.coerceIn(0f, 1f) * TopBlurSteps).toInt()

internal fun topBlurSolidShare(heightPx: Float, fadePx: Float): Float =
    if (heightPx <= 0f) 0f else (1f - fadePx / heightPx).coerceIn(0f, 1f)

private fun LazyListState.topBlurProgress(minDistancePx: Float, followFirstItem: Boolean, leadingSizes: MutableMap<Int, Int>): Float {
    layoutInfo.visibleItemsInfo.forEach { item ->
        if (item.index < TopBlurTrackedItems) leadingSizes[item.index] = item.size
    }
    val firstItem = if (followFirstItem) leadingSizes[0]?.toFloat() ?: 0f else 0f
    return topBlurProgress(firstVisibleItemIndex, firstVisibleItemScrollOffset, maxOf(minDistancePx, firstItem), leadingSizes::get)
}

@Composable
internal fun ProgressiveTopBlur(
    glass: GlassBackdropState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    followFirstItem: Boolean = false,
    fadeHeight: Dp = TopBlurFadeHeight
) {
    val distance = with(LocalDensity.current) { TopBlurDistance.toPx() }
    val progress = remember(listState, distance, followFirstItem) {
        val leadingSizes = HashMap<Int, Int>()
        val read: () -> Float = { listState.topBlurProgress(distance, followFirstItem, leadingSizes) }
        read
    }
    val canvas = homeCanvasColor(LevyraIsLight)
    val veil = if (LevyraIsLight || com.luc4n3x.levyra.ui.theme.LevyraFlatCanvas) canvas else lerp(canvas, Color.Black, TopBlurVeilDarken)
    ProgressiveTopBlurLayer(glass, progress, canvas, veil, modifier, fadeHeight, TopBlurScreenVeil)
}

@Composable
internal fun ProgressiveTopBlurLayer(
    glass: GlassBackdropState?,
    progress: () -> Float,
    canvas: Color,
    veil: Color,
    modifier: Modifier = Modifier,
    fadeHeight: Dp = TopBlurFadeHeight,
    veilStrength: Float = 1f
) {
    val step by remember(progress) { derivedStateOf { topBlurStep(progress()) } }
    val blur = glass?.takeIf { it.enabled && !it.legacy && it.layer != null }
    SideEffect { glass?.sampling = blur != null && step > 0 }
    if (step == 0) return
    Box(
        modifier.graphicsLayer {
            alpha = progress()
            compositingStrategy = if (blur != null) CompositingStrategy.Offscreen else CompositingStrategy.ModulateAlpha
        }
    ) {
        if (blur != null) {
            val radius = TopBlurMaxRadius * (step.toFloat() / TopBlurSteps)
            TopBlurLayers.forEach { layer ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithCache {
                            val solid = topBlurSolidShare(size.height, fadeHeight.toPx())
                            val mask = topBlurFade(Color.Black, 1f, layer.opaqueUntil ?: solid, layer.clearAt ?: 1f)
                            onDrawWithContent {
                                drawContent()
                                drawRect(mask, blendMode = BlendMode.DstIn)
                            }
                        }
                        .glassFrost(
                            state = blur,
                            blurRadius = radius * layer.radiusShare,
                            groundColor = canvas,
                            onDrawFrosted = {},
                            onDrawFallback = {}
                        )
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val wash = if (blur != null) {
                        Brush.verticalGradient(
                            0f to veil.copy(alpha = 0.9f * veilStrength),
                            0.3f to veil.copy(alpha = 0.6f * veilStrength),
                            0.6f to veil.copy(alpha = 0.3f * veilStrength),
                            1f to veil.copy(alpha = 0f)
                        )
                    } else {
                        topBlurFade(veil, 0.94f * veilStrength.coerceAtLeast(TopBlurFallbackMinVeil), topBlurSolidShare(size.height, fadeHeight.toPx()), 1f)
                    }
                    onDrawBehind { drawRect(wash) }
                }
        )
    }
}

private fun topBlurFade(color: Color, alpha: Float, opaqueUntil: Float, clearAt: Float): Brush {
    val span = clearAt - opaqueUntil
    return Brush.verticalGradient(
        0f to color.copy(alpha = alpha),
        opaqueUntil to color.copy(alpha = alpha),
        opaqueUntil + span / 3f to color.copy(alpha = alpha * 0.74f),
        opaqueUntil + span * 2f / 3f to color.copy(alpha = alpha * 0.26f),
        clearAt to color.copy(alpha = 0f)
    )
}

private class TopBlurLayer(val radiusShare: Float, val opaqueUntil: Float?, val clearAt: Float?)

private val TopBlurLayers = listOf(
    TopBlurLayer(radiusShare = 0.2f, opaqueUntil = null, clearAt = null),
    TopBlurLayer(radiusShare = 0.5f, opaqueUntil = 0.5f, clearAt = 0.85f),
    TopBlurLayer(radiusShare = 1f, opaqueUntil = 0.28f, clearAt = 0.62f)
)

internal val TopBlurFadeHeight = 40.dp
internal val TopBlurBandHeight = 96.dp
private val TopBlurDistance = 140.dp
private val TopBlurMaxRadius = 16.dp
private const val TopBlurSteps = 5
private const val TopBlurTrackedItems = 8
private const val TopBlurVeilDarken = 0.55f
private const val TopBlurFallbackMinVeil = 0.8f
private const val TopBlurScreenVeil = 0.65f
