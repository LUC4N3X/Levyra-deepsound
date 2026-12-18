package com.luc4n3x.levyra.ui.tv

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

private const val LandingAttempts = 20
private const val LandingRetryMs = 60L
private const val ConfirmSettleMs = 240L
private val ConfirmKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

internal val LocalLevyraTvFocusStack = staticCompositionLocalOf<LevyraTvFocusStack?> { null }

private val LocalLevyraTvLayerZ = staticCompositionLocalOf { 0f }

internal const val PlayerAboveDetailZ = 41f

@Composable
internal fun LevyraTvLayerZ(z: Float, content: @Composable () -> Unit) {
    val current = LocalLevyraTvLayerZ.current
    val layerZ = if (LocalLevyraTvMode.current) maxOf(current, z) else current
    CompositionLocalProvider(LocalLevyraTvLayerZ provides layerZ, content = content)
}

internal class LevyraTvFocusLayer(val z: Float = 0f) {
    val container = FocusRequester()
    var hasFocus by mutableStateOf(false)
    var childFocused by mutableStateOf(false)
    var railFocused by mutableStateOf(false)
    var confirmations by mutableIntStateOf(0)
    var railItem: FocusRequester? = null
    var parent: LevyraTvFocusLayer? = null
    var landOnTarget = true
    var backPressed = false
    var coordinates: LayoutCoordinates? = null
    private var lastFocused: FocusRequesterModifierNode? = null

    fun remember(node: FocusRequesterModifierNode) {
        lastFocused = node
    }

    fun land(landing: FocusRequester?, focusManager: FocusManager): Boolean {
        if (hasFocus) return restore() || focusManager.moveFocus(FocusDirection.Enter)
        if (landing != null && landOnTarget) {
            landOnTarget = railItem?.requestFocus() != true && !landing.requestFocus()
            return !landOnTarget
        }
        if (restore()) return true
        container.requestFocus()
        return false
    }

    private fun restore(): Boolean = lastFocused?.takeIf { it.node.isAttached }?.requestFocus() == true
}

internal class LevyraTvFocusStack(val view: View) {
    private val layers = mutableStateListOf<LevyraTvFocusLayer>()

    val top: LevyraTvFocusLayer? get() = layers.lastOrNull()

    fun admits(layer: LevyraTvFocusLayer): Boolean = generateSequence(top) { it.parent }.any { it === layer }

    fun open(layer: LevyraTvFocusLayer) {
        if (layer in layers) return
        val previous = top
        val above = layers.indexOfFirst { it.z > layer.z }
        layers.add(if (above < 0) layers.size else above, layer)
        if (top === layer) previous?.let { it.landOnTarget = it.railFocused }
    }

    fun openBase(layer: LevyraTvFocusLayer) {
        if (layer !in layers) layers.add(0, layer)
    }

    fun close(layer: LevyraTvFocusLayer) {
        layers -= layer
    }
}

internal fun DelegatableNode.enclosingTvLayer(): LevyraTvFocusLayer? =
    (findNearestAncestor(TvLayerKey) as? TvLayerNode)?.layer

private object TvLayerKey

private data class TvLayerElement(val layer: LevyraTvFocusLayer) : ModifierNodeElement<TvLayerNode>() {
    override fun create(): TvLayerNode = TvLayerNode(layer)

    override fun update(node: TvLayerNode) = node.replace(layer)

    override fun InspectorInfo.inspectableProperties() {
        name = "levyraTvLayer"
    }
}

private class TvLayerNode(var layer: LevyraTvFocusLayer) : Modifier.Node(), TraversableNode {
    override val traverseKey: Any get() = TvLayerKey

    override fun onAttach() {
        layer.parent = enclosingTvLayer()
    }

    override fun onDetach() {
        layer.parent = null
    }

    fun replace(next: LevyraTvFocusLayer) {
        layer.parent = null
        layer = next
        next.parent = enclosingTvLayer()
    }
}

@Composable
internal fun rememberLevyraTvBaseLayer(): LevyraTvFocusLayer? {
    val stack = LocalLevyraTvFocusStack.current ?: return null
    val layer = remember(stack) { LevyraTvFocusLayer(Float.NEGATIVE_INFINITY) }
    DisposableEffect(stack, layer) {
        stack.openBase(layer)
        onDispose { stack.close(layer) }
    }
    return layer
}

@Composable
internal fun Modifier.levyraTvBaseContent(layer: LevyraTvFocusLayer, selectedTab: FocusRequester): Modifier {
    val stack = LocalLevyraTvFocusStack.current ?: return this
    LevyraTvLayerEffects(stack, layer, landing = selectedTab)
    return levyraTvLayerTarget(stack, layer)
}

@Composable
internal fun Modifier.levyraTvBaseRail(layer: LevyraTvFocusLayer, selectedTab: FocusRequester): Modifier {
    val stack = LocalLevyraTvFocusStack.current ?: return this
    val focusManager = LocalFocusManager.current
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return onKeyEvent { event -> handleBackKey(event, layer, back) || handleRailKey(event, focusManager) }
        .focusProperties {
            onEnter = {
                if (stack.top !== layer) cancelFocusChange()
                else if (requestedFocusDirection.isHorizontal) selectedTab.requestFocus()
            }
        }
        .onFocusChanged { layer.railFocused = it.hasFocus }
        .focusGroup()
}

@Composable
internal fun Modifier.levyraTvOverlay(
    visible: Boolean = true,
    landing: FocusRequester? = null,
    zIndex: Float = 0f
): Modifier {
    val layered = this.zIndex(zIndex)
    val stack = LocalLevyraTvFocusStack.current ?: return layered
    val z = maxOf(LocalLevyraTvLayerZ.current, zIndex)
    val layer = remember(stack, z) { LevyraTvFocusLayer(z) }
    DisposableEffect(stack, layer, visible) {
        if (visible) stack.open(layer)
        onDispose { stack.close(layer) }
    }
    LevyraTvLayerEffects(stack, layer, landing)
    return layered.levyraTvLayerTarget(stack, layer)
}

@Composable
internal fun LevyraOverlayVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    zIndex: Float = 0f,
    enter: EnterTransition,
    exit: ExitTransition,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val tv = LocalLevyraTvMode.current
    val z = maxOf(LocalLevyraTvLayerZ.current, zIndex)
    AnimatedVisibility(
        visible = visible,
        modifier = if (tv) modifier.levyraTvOverlay(visible, zIndex = zIndex) else modifier.zIndex(zIndex),
        enter = enter,
        exit = exit
    ) {
        CompositionLocalProvider(LocalLevyraTvLayerZ provides z) { content() }
    }
}

@Composable
private fun LevyraTvLayerEffects(stack: LevyraTvFocusStack, layer: LevyraTvFocusLayer, landing: FocusRequester?) {
    val focusManager = LocalFocusManager.current
    val top = stack.top === layer
    LaunchedEffect(layer, top, layer.hasFocus, layer.childFocused, layer.railFocused) {
        if (!top || layer.childFocused || layer.railFocused) return@LaunchedEffect
        repeat(LandingAttempts) {
            if (layer.land(landing, focusManager)) return@LaunchedEffect
            delay(LandingRetryMs)
        }
        if (!layer.hasFocus) layer.container.requestFocus()
    }
}

@Composable
private fun Modifier.levyraTvLayerTarget(stack: LevyraTvFocusStack, layer: LevyraTvFocusLayer): Modifier {
    val focusManager = LocalFocusManager.current
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    LaunchedEffect(layer, layer.confirmations) {
        if (layer.confirmations == 0) return@LaunchedEffect
        delay(ConfirmSettleMs)
        if (stack.top !== layer || !layer.childFocused || stack.view.onCheckIsTextEditor()) return@LaunchedEffect
        if (layer.container.saveFocusedChild()) {
            focusManager.clearFocus(force = true)
            layer.container.restoreFocusedChild()
        }
    }
    return then(TvLayerElement(layer))
        .onPlaced { layer.coordinates = it }
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyUp && event.key in ConfirmKeys) layer.confirmations++
            false
        }
        .onKeyEvent { event -> handleLayerKey(event, stack, layer, focusManager, back) }
        .focusProperties {
            canFocus = stack.top === layer && !layer.childFocused
            onEnter = { if (!stack.admits(layer)) cancelFocusChange() }
            onExit = {
                val leaving = requestedFocusDirection != FocusDirection.Exit
                if (leaving && layer.parent != null && stack.top === layer) cancelFocusChange()
            }
        }
        .focusRequester(layer.container)
        .onFocusChanged {
            layer.hasFocus = it.hasFocus
            layer.childFocused = it.hasFocus && !it.isFocused
        }
        .focusTarget()
}

private val FocusDirection.isVertical: Boolean
    get() = this == FocusDirection.Up || this == FocusDirection.Down

private val FocusDirection.isHorizontal: Boolean
    get() = this == FocusDirection.Left || this == FocusDirection.Right

private val KeyEvent.focusDirection: FocusDirection?
    get() = when (key) {
        Key.DirectionUp -> FocusDirection.Up
        Key.DirectionDown -> FocusDirection.Down
        Key.DirectionLeft -> FocusDirection.Left
        Key.DirectionRight -> FocusDirection.Right
        else -> null
    }

private fun handleBackKey(event: KeyEvent, layer: LevyraTvFocusLayer, back: OnBackPressedDispatcher?): Boolean {
    if (event.key != Key.Back || back == null) return false
    if (event.type == KeyEventType.KeyDown) {
        layer.backPressed = true
    } else if (layer.backPressed) {
        layer.backPressed = false
        if (!event.nativeKeyEvent.isCanceled) back.onBackPressed()
    }
    return true
}

private fun handleRailKey(event: KeyEvent, focusManager: FocusManager): Boolean {
    val direction = event.focusDirection ?: return false
    if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
    return true
}

private fun handleLayerKey(
    event: KeyEvent,
    stack: LevyraTvFocusStack,
    layer: LevyraTvFocusLayer,
    focusManager: FocusManager,
    back: OnBackPressedDispatcher?
): Boolean {
    if (handleBackKey(event, layer, back)) return true
    if (event.type != KeyEventType.KeyDown) return false
    val direction = event.focusDirection ?: return false
    if ((layer.childFocused || direction.isHorizontal) && focusManager.moveFocus(direction)) return true
    if (!layer.childFocused && focusManager.moveFocus(FocusDirection.Enter)) return true
    if (direction.isVertical) stack.view.scrollByWheel(layer.coordinates, up = direction == FocusDirection.Up)
    return true
}

private fun View.scrollByWheel(target: LayoutCoordinates?, up: Boolean) {
    val center = target?.takeIf { it.isAttached }?.let { it.localToRoot(it.size.center.toOffset()) } ?: return
    post { dispatchGenericMotionEvent(wheelEvent(center, if (up) 1f else -1f)) }
}

private fun wheelEvent(position: Offset, ticks: Float): MotionEvent {
    val now = SystemClock.uptimeMillis()
    val pointer = MotionEvent.PointerProperties().apply {
        id = 0
        toolType = MotionEvent.TOOL_TYPE_MOUSE
    }
    val coordinates = MotionEvent.PointerCoords().apply {
        x = position.x
        y = position.y
        setAxisValue(MotionEvent.AXIS_VSCROLL, ticks)
    }
    return MotionEvent.obtain(
        now,
        now,
        MotionEvent.ACTION_SCROLL,
        1,
        arrayOf(pointer),
        arrayOf(coordinates),
        0,
        0,
        1f,
        1f,
        0,
        0,
        InputDevice.SOURCE_MOUSE,
        0
    )
}
