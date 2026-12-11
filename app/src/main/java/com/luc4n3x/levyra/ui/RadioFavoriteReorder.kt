package com.luc4n3x.levyra.ui

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.luc4n3x.levyra.feature.radio.RadioStation
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.speedDialCopy
import com.luc4n3x.levyra.ui.theme.LevyraHapticAction
import com.luc4n3x.levyra.ui.theme.LocalLevyraHaptics

@Stable
internal class RadioFavoriteReorder(
    val stations: List<RadioStation>,
    internal val enabled: Boolean,
    internal val vertical: Boolean,
    internal val rtl: Boolean,
    internal val state: LazyListReorderState,
    internal val keyOf: (RadioStation) -> String,
    internal val gestures: RadioFavoriteReorderGestures
)

internal class RadioFavoriteReorderGestures(
    val lift: (String) -> Unit,
    val move: (Float) -> Unit,
    val drop: (String, Boolean) -> Unit,
    val step: (String, Int) -> Unit
)

@Composable
internal fun rememberRadioFavoriteReorder(
    stations: List<RadioStation>,
    listState: LazyListState,
    onReorder: ((List<String>) -> Unit)?,
    vertical: Boolean = false,
    keyOf: (RadioStation) -> String = RadioStation::uuid
): RadioFavoriteReorder {
    val state = remember(listState) { LazyListReorderState(listState) }
    val keys = remember(stations) { stations.map(keyOf) }
    val byKey = remember(stations) { stations.associateBy(keyOf) }
    LaunchedEffect(keys) { state.reconcile() }
    val displayed = if (onReorder == null) {
        stations
    } else {
        remember(state.localOrder, keys, byKey) { state.displayedKeys(keys).mapNotNull(byKey::get) }
    }
    val latestKeys by rememberUpdatedState(keys)
    val latestByKey by rememberUpdatedState(byKey)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val haptics = LocalLevyraHaptics.current
    val rtl = !vertical && LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val edgePx = with(density) { RadioReorderAutoScrollEdge.toPx() }
    val stepPx = with(density) { RadioReorderAutoScrollStep.toPx() }
    val gestures = remember(state, haptics, rtl, edgePx, stepPx) {
        val persist: (List<String>) -> Unit = { order -> latestOnReorder?.invoke(order.mapNotNull { latestByKey[it]?.uuid }) }
        RadioFavoriteReorderGestures(
            lift = { key ->
                haptics.perform(LevyraHapticAction.Reorder)
                state.start(key, latestKeys)
            },
            move = { delta -> if (state.dragOnScreen(delta, rtl, edgePx, stepPx)) haptics.perform(LevyraHapticAction.Reorder) },
            drop = { key, completed -> state.orderToPersist(key, moved = true, completed = completed, persisted = latestKeys)?.let(persist) },
            step = { key, step -> movedRadioFavoriteKeys(latestKeys, key, step)?.let(persist) }
        )
    }
    return RadioFavoriteReorder(displayed, onReorder != null, vertical, rtl, state, keyOf, gestures)
}

@Composable
internal fun RadioFavoriteLazyRow(
    stations: List<RadioStation>,
    onReorder: ((List<String>) -> Unit)?,
    contentPadding: PaddingValues,
    horizontalArrangement: Arrangement.Horizontal,
    itemKey: (RadioStation) -> String,
    contentType: String,
    modifier: Modifier = Modifier,
    content: @Composable (index: Int, station: RadioStation) -> Unit
) {
    val listState = rememberLazyListState()
    val reorder = rememberRadioFavoriteReorder(stations, listState, onReorder, keyOf = itemKey)
    LazyRow(
        modifier = modifier,
        state = listState,
        contentPadding = contentPadding,
        horizontalArrangement = horizontalArrangement,
        userScrollEnabled = reorder.state.draggingKey == null
    ) {
        itemsIndexed(reorder.stations, key = { _, station -> itemKey(station) }, contentType = { _, _ -> contentType }) { index, station ->
            RadioFavoriteReorderItem(reorder, station) { content(index, station) }
        }
    }
}

@Composable
internal fun LazyItemScope.RadioFavoriteReorderItem(
    reorder: RadioFavoriteReorder,
    station: RadioStation,
    content: @Composable () -> Unit
) {
    if (!reorder.enabled) {
        content()
        return
    }
    val key = reorder.keyOf(station)
    val dragging = reorder.state.draggingKey == key
    val animated = LocalAnimationsEnabled.current
    val lift by animateFloatAsState(
        targetValue = if (dragging) RadioReorderLiftScale else 1f,
        animationSpec = if (animated) spring(dampingRatio = 0.7f, stiffness = 700f) else snap(),
        label = "radio-favorite-lift"
    )
    val strings = LocalLevyraStrings.current
    val copy = remember(strings) { strings.speedDialCopy() }
    val actions = radioFavoriteMoveActions(reorder, station, copy.moveEarlier, copy.moveLater)
    val placement = if (dragging || !animated) null else spring(dampingRatio = 0.86f, stiffness = 520f, visibilityThreshold = IntOffset.VisibilityThreshold)
    Box(
        Modifier
            .zIndex(if (dragging) 1f else 0f)
            .animateItem(fadeInSpec = null, placementSpec = placement, fadeOutSpec = null)
            .radioFavoriteDrag(reorder, key) { lift }
            .semantics(mergeDescendants = true) {
                contentDescription = station.name
                customActions = actions
            }
    ) {
        content()
    }
}

private fun radioFavoriteMoveActions(
    reorder: RadioFavoriteReorder,
    station: RadioStation,
    moveEarlier: String,
    moveLater: String
): List<CustomAccessibilityAction> {
    val key = reorder.keyOf(station)
    val index = reorder.stations.indexOf(station)
    return buildList {
        if (index > 0) add(CustomAccessibilityAction(moveEarlier) { reorder.gestures.step(key, -1); true })
        if (index in 0 until reorder.stations.lastIndex) add(CustomAccessibilityAction(moveLater) { reorder.gestures.step(key, 1); true })
    }
}

private fun Modifier.radioFavoriteDrag(reorder: RadioFavoriteReorder, key: String, lift: () -> Float): Modifier {
    val gestures = reorder.gestures
    val vertical = reorder.vertical
    return graphicsLayer {
        val offset = reorder.state.screenOffsetFor(key, reorder.rtl)
        if (vertical) translationY = offset else translationX = offset
        scaleX = lift()
        scaleY = lift()
    }.pointerInput(key, gestures, vertical) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val slop = viewConfiguration.touchSlop
            var steady = true
            val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (steady) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    steady = change != null && change.pressed && event.changes.size == 1 &&
                        (change.position - down.position).getDistance() <= slop
                }
            } == null
            if (!held) return@awaitEachGesture
            var finished = false
            try {
                gestures.lift(key)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = change.positionChange()
                    change.consume()
                    if (!change.pressed) {
                        finished = true
                        gestures.drop(key, true)
                        break
                    }
                    gestures.move(if (vertical) delta.y else delta.x)
                }
            } finally {
                if (!finished) gestures.drop(key, false)
            }
        }
    }
}

internal fun movedRadioFavoriteKeys(keys: List<String>, key: String, step: Int): List<String>? {
    val index = keys.indexOf(key)
    if (index < 0) return null
    val target = (index + step).coerceIn(0, keys.lastIndex)
    if (target == index) return null
    return keys.toMutableList().apply { add(target, removeAt(index)) }
}

private val RadioReorderAutoScrollEdge = 40.dp
private val RadioReorderAutoScrollStep = 14.dp
private const val RadioReorderLiftScale = 1.06f
