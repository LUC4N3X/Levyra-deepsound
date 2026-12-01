package com.luc4n3x.levyra.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

private val CollectionOpenEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val CollectionCloseEasing = CubicBezierEasing(0.4f, 0f, 0.1f, 1f)

@Stable
internal class CollectionMotionState(private val nanoTime: () -> Long = System::nanoTime) {
    private var openedAtNanos = 0L
    private var pending: CollectionCardSource? = null

    fun open(source: CollectionCardSource) {
        pending = source
        openedAtNanos = nanoTime()
    }

    fun take(key: String): CollectionCardSource? {
        val source = pending ?: return null
        if (nanoTime() - openedAtNanos > 2_000_000_000L) {
            pending = null
            return null
        }
        if (source.key != key) return null
        pending = null
        return source
    }
}

internal val LocalCollectionMotion = compositionLocalOf<CollectionMotionState?> { null }

@Stable
internal class CollectionCardSource(val key: String, private val motion: CollectionMotionState?) {
    private var coordinates: LayoutCoordinates? = null
    private var openingBounds: Rect? = null
    val modifier: Modifier = Modifier.onGloballyPositioned { coordinates = it }

    fun bounds(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: openingBounds

    fun open(action: () -> Unit) {
        openingBounds = coordinates?.takeIf { it.isAttached }?.boundsInWindow()
        motion?.open(this)
        action()
    }
}

@Composable
internal fun rememberCollectionCardSource(key: String): CollectionCardSource {
    val motion = LocalCollectionMotion.current
    return remember(key, motion) { CollectionCardSource(key, motion) }
}

@Composable
internal fun AnimatedVisibilityScope.collectionContainerMotion(
    key: String,
    enabled: Boolean,
    spatialEnabled: Boolean = enabled,
    modulateAlpha: Boolean = true
): Modifier {
    val motion = LocalCollectionMotion.current
    val source = remember(motion) { motion?.take(key) }
    var target by remember { mutableStateOf(Rect.Zero) }
    val progress = transition.animateFloat(
        transitionSpec = {
            when {
                !enabled -> snap()
                targetState == EnterExitState.Visible -> tween(380, easing = CollectionOpenEasing)
                else -> tween(320, easing = CollectionCloseEasing)
            }
        },
        label = "collection-container"
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    return Modifier
        .onGloballyPositioned { target = it.boundsInWindow() }
        .graphicsLayer {
            val fraction = progress.value.coerceIn(0f, 1f)
            val transform = collectionTransform(source?.bounds(), target, fraction, spatialEnabled)
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = transform?.scaleX ?: 1f
            scaleY = transform?.scaleY ?: 1f
            translationX = transform?.translationX ?: 0f
            translationY = transform?.translationY ?: 0f
            alpha = if (!enabled || transform != null) 1f else fraction
            shape = RoundedCornerShape((28f * (1f - fraction)).dp)
            clip = fraction < 1f
            compositingStrategy = if (modulateAlpha) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
        }
}

@Composable
internal fun rememberCollectionHeaderProgress(state: LazyListState, distance: Float): () -> Float =
    remember(state, distance) {
        { collectionHeaderProgress(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, distance) }
    }
