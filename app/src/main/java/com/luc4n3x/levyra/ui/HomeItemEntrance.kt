package com.luc4n3x.levyra.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

internal fun homeEntrance(scope: LazyListScope, listState: LazyListState): LazyListScope =
    if (LevyraIsDefaultSkin) HomeEntranceLazyListScope(scope, listState) else scope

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
    if (!LocalAnimationsEnabled.current || !LevyraIsDefaultSkin || !LocalLevyraVisualCapabilities.current.decorativeMotion) {
        content()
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
