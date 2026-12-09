package com.luc4n3x.levyra.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.FluidMotion
import com.luc4n3x.levyra.domain.ListEntranceStyle
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities
import kotlinx.coroutines.delay

private const val HomeEntranceStepMillis = 35L
private const val HomeEntranceMaxDelayMillis = 280L
private const val HomeEntranceBurstGapNanos = 500_000_000L
private const val HomeEntranceDamping = 0.8f
private const val HomeEntranceStiffness = 520f
private val HomeEntranceRise = 48.dp
private const val HomeEntranceScale = 0.94f
private const val HomeScrollRevealDamping = 1f
private const val HomeScrollRevealStiffness = 600f
private val HomeScrollRevealRise = 24.dp
private const val HomeScrollRevealScale = 0.97f

private object HomeEntranceSequence {
    private var lastStartNanos = 0L
    private var count = 0

    fun nextDelayMillis(nowNanos: Long): Long {
        if (nowNanos - lastStartNanos > HomeEntranceBurstGapNanos) count = 0
        lastStartNanos = nowNanos
        return (count++ * HomeEntranceStepMillis).coerceAtMost(HomeEntranceMaxDelayMillis)
    }
}

@Immutable
data class ListEntrance(
    val style: ListEntranceStyle = ListEntranceStyle.Default,
    val onlyFirst: Boolean = false
)

internal val LocalListEntrance = staticCompositionLocalOf { ListEntrance() }

private object ListEntranceSequence {
    private var lastNanos = 0L
    private var order = 0

    fun next(nowNanos: Long): Int {
        if (nowNanos - lastNanos > FluidMotion.CascadeBurstGapMillis * 1_000_000L) order = 0
        lastNanos = nowNanos
        return order++
    }
}

@Composable
internal fun rememberListEntranceModifier(listState: LazyListState?, shown: Boolean = false): Modifier {
    val entrance = LocalListEntrance.current
    val style = entrance.style
    if (!style.custom || !LocalAnimationsEnabled.current || !LocalLevyraVisualCapabilities.current.decorativeMotion) return Modifier
    val scrolling = remember { Snapshot.withoutReadObservation { listState?.isScrollInProgress == true } }
    val forward = remember { Snapshot.withoutReadObservation { listState?.lastScrolledForward ?: true } }
    val skip = shown || scrolling && (entrance.onlyFirst || !forward)
    val order = remember { if (scrolling) 0 else ListEntranceSequence.next(System.nanoTime()) }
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
internal fun ListEntranceItem(
    listState: LazyListState?,
    placement: Modifier = Modifier,
    shown: Boolean = false,
    content: @Composable () -> Unit
) {
    val entrance = rememberListEntranceModifier(listState, shown)
    if (entrance === Modifier) content() else Column(placement.then(entrance)) { content() }
}

internal fun listEntrance(scope: LazyListScope, listState: LazyListState, placement: Boolean = false): LazyListScope =
    ListEntranceLazyListScope(scope, listState, placement)

private class ListEntranceLazyListScope(
    private val delegate: LazyListScope,
    private val listState: LazyListState,
    private val placement: Boolean
) : LazyListScope by delegate {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        val state = listState
        val animatePlacement = placement
        delegate.item(key, contentType) {
            ListEntranceItem(state, if (animatePlacement) Modifier.animateItem() else Modifier) { content() }
        }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit
    ) {
        val state = listState
        val animatePlacement = placement
        delegate.items(count, key, contentType) { index ->
            ListEntranceItem(state, if (animatePlacement) Modifier.animateItem() else Modifier) { itemContent(index) }
        }
    }
}

internal fun homeEntrance(scope: LazyListScope, listState: LazyListState): LazyListScope =
    if (LevyraIsDefaultSkin) HomeEntranceLazyListScope(scope, listState) else ListEntranceLazyListScope(scope, listState, placement = true)

private class HomeEntranceLazyListScope(
    private val delegate: LazyListScope,
    private val listState: LazyListState
) : LazyListScope by delegate {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        val state = listState
        delegate.item(key, contentType) { LazyRevealItem(state, Modifier.animateItem(fadeInSpec = null)) { content() } }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit
    ) {
        val state = listState
        delegate.items(count, key, contentType) { index -> LazyRevealItem(state, Modifier.animateItem(fadeInSpec = null)) { itemContent(index) } }
    }
}

@Stable
internal class LazyRevealMemory {
    private val keys = HashSet<Any>()

    fun seen(key: Any): Boolean = key in keys

    fun markSeen(key: Any) {
        keys += key
    }
}

@Composable
internal fun rememberLazyRevealMemory(vararg inputs: Any?): LazyRevealMemory = remember(*inputs) { LazyRevealMemory() }

@Composable
internal fun LazyRevealItem(
    listState: LazyListState,
    itemMotion: Modifier = Modifier,
    entrance: Boolean = true,
    revealed: LazyRevealMemory? = null,
    revealKey: Any? = null,
    content: @Composable () -> Unit
) {
    val listStyle = LocalListEntrance.current.style
    if (listStyle.custom) {
        val memoryKey = revealKey?.takeIf { revealed != null }
        val shown = remember { memoryKey != null && revealed?.seen(memoryKey) == true }
        if (memoryKey != null) LaunchedEffect(memoryKey) { revealed?.markSeen(memoryKey) }
        ListEntranceItem(listState, itemMotion, shown, content)
        return
    }
    if (!LocalAnimationsEnabled.current || !LevyraIsDefaultSkin || !LocalLevyraVisualCapabilities.current.decorativeMotion) {
        content()
        return
    }
    if (listStyle == ListEntranceStyle.None) {
        if (itemMotion === Modifier) content() else Box(itemMotion) { content() }
        return
    }
    val revealedByScroll = remember { Snapshot.withoutReadObservation { listState.isScrollInProgress } }
    val style = if (revealedByScroll) ScrollRevealStyle else EntranceRevealStyle
    val memoryKey = revealKey?.takeIf { revealed != null }
    val played = rememberRevealPlayed(entrance, revealedByScroll, revealed, memoryKey)
    val progress = remember { Animatable(if (played.value) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played.value) {
            if (style.staggered) delay(HomeEntranceSequence.nextDelayMillis(System.nanoTime()))
            progress.animateTo(1f, spring(style.damping, style.stiffness))
            played.value = true
        }
        if (memoryKey != null) revealed?.markSeen(memoryKey)
    }
    Box(itemMotion.revealMotion(progress, style)) { content() }
}

private class RevealStyle(val rise: Dp, val restScale: Float, val damping: Float, val stiffness: Float, val staggered: Boolean)

private val EntranceRevealStyle = RevealStyle(HomeEntranceRise, HomeEntranceScale, HomeEntranceDamping, HomeEntranceStiffness, staggered = true)
private val ScrollRevealStyle = RevealStyle(HomeScrollRevealRise, HomeScrollRevealScale, HomeScrollRevealDamping, HomeScrollRevealStiffness, staggered = false)

@Composable
private fun rememberRevealPlayed(entrance: Boolean, revealedByScroll: Boolean, revealed: LazyRevealMemory?, memoryKey: Any?): MutableState<Boolean> =
    if (memoryKey != null) {
        remember { mutableStateOf(!revealedByScroll || revealed?.seen(memoryKey) == true) }
    } else {
        rememberSaveable { mutableStateOf(!entrance && !revealedByScroll) }
    }

private fun Modifier.revealMotion(progress: Animatable<Float, *>, style: RevealStyle): Modifier =
    graphicsLayer {
        val value = progress.value
        translationY = (1f - value) * style.rise.toPx()
        val scale = style.restScale + (1f - style.restScale) * value
        scaleX = scale
        scaleY = scale
        alpha = value.coerceIn(0f, 1f)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

@Composable
internal fun discussableResonanceTracks(
    tracks: List<com.luc4n3x.levyra.domain.Track>,
    comments: Map<String, com.luc4n3x.levyra.domain.ResonanceCommentSnippet>
): List<com.luc4n3x.levyra.domain.Track> = remember(tracks, comments) {
    val visible = tracks.filterNot { comments[it.id]?.disabled == true }
    if (visible.size == tracks.size) tracks else visible
}
