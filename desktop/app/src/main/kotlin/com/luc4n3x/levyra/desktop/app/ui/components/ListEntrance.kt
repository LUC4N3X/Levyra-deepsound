package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.luc4n3x.levyra.domain.FluidMotion
import com.luc4n3x.levyra.domain.ListEntranceStyle
import kotlinx.coroutines.delay

@Immutable
data class DesktopListEntrance(
    val style: ListEntranceStyle = ListEntranceStyle.Default,
    val onlyFirst: Boolean = false
)

val LocalDesktopListEntrance = staticCompositionLocalOf { DesktopListEntrance() }

private object DesktopEntranceSequence {
    private var lastNanos = 0L
    private var order = 0

    fun next(nowNanos: Long): Int {
        if (nowNanos - lastNanos > FluidMotion.CascadeBurstGapMillis * 1_000_000L) order = 0
        lastNanos = nowNanos
        return order++
    }
}

@Composable
internal fun rememberListEntranceModifier(listState: LazyListState): Modifier {
    val entrance = LocalDesktopListEntrance.current
    val style = entrance.style
    if (!style.custom) return Modifier
    val scrolling = remember { Snapshot.withoutReadObservation { listState.isScrollInProgress } }
    val forward = remember { Snapshot.withoutReadObservation { listState.lastScrolledForward } }
    val skip = scrolling && (entrance.onlyFirst || !forward)
    val order = remember { if (scrolling) 0 else DesktopEntranceSequence.next(System.nanoTime()) }
    val progress = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(FluidMotion.cascadeDelayMillis(order, style))
            progress.animateTo(1f, tween(style.durationMillis, easing = LinearEasing))
        }
    }
    return Modifier.graphicsLayer {
        val frame = style.frame(progress.value)
        alpha = frame.alpha
        scaleX = frame.scale
        scaleY = frame.scale
        translationX = frame.offsetXFraction * size.width
        translationY = frame.offsetYFraction * size.height
        transformOrigin = TransformOrigin(0f, 0f)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

@Composable
private fun EntranceItem(listState: LazyListState, content: @Composable () -> Unit) {
    val entrance = rememberListEntranceModifier(listState)
    if (entrance === Modifier) content() else Column(entrance) { content() }
}

internal fun listEntrance(scope: LazyListScope, listState: LazyListState): LazyListScope =
    DesktopEntranceLazyListScope(scope, listState)

private class DesktopEntranceLazyListScope(
    private val delegate: LazyListScope,
    private val listState: LazyListState
) : LazyListScope by delegate {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        val state = listState
        delegate.item(key, contentType) { EntranceItem(state) { content() } }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit
    ) {
        val state = listState
        delegate.items(count, key, contentType) { index -> EntranceItem(state) { itemContent(index) } }
    }
}
