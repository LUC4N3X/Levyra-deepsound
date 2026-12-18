package com.luc4n3x.levyra.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntSize
import com.luc4n3x.levyra.ui.tv.LocalLevyraTvMode

internal const val LevyraSeekKeyStepMs = 10_000L
private const val KeyAdjustBurstMs = 900L
private const val KeyAdjustSteps = 40f
private const val KeyAdjustDrift = 0.25f

@Composable
internal fun Modifier.levyraKeyAdjustable(
    value: Float,
    step: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    vertical: Boolean = false,
    reversed: Boolean = false,
    interactionKey: Any? = null,
    restartsAtEnd: Boolean = false,
    onValue: (Float) -> Unit
): Modifier {
    if (!LocalLevyraTvMode.current) return this
    return this
        .then(KeyAdjustElement(value, step, range, enabled, vertical, reversed, interactionKey, restartsAtEnd, onValue))
        .levyraFocusRing()
        .focusable(enabled)
}

@Composable
internal fun Modifier.levyraKeySeekable(
    positionMs: Long,
    durationMs: Long,
    interactionKey: Any?,
    onSeek: (Float) -> Unit
): Modifier {
    val enabled = durationMs > 0L
    return levyraKeyAdjustable(
        value = if (enabled) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
        step = if (enabled) LevyraSeekKeyStepMs.toFloat() / durationMs else 0f,
        enabled = enabled,
        interactionKey = interactionKey,
        restartsAtEnd = true,
        onValue = onSeek
    )
}

internal fun Modifier.levyraSliderFocus(): Modifier = levyraFocusRing().then(SliderFocusExitElement)

internal fun keyAdjustedValue(
    current: Float,
    direction: Int,
    step: Float,
    range: ClosedFloatingPointRange<Float>
): Float? {
    val target = (current + direction * step).coerceIn(range.start, range.endInclusive)
    return target.takeIf { it != current }
}

internal fun keyAdjustStep(range: ClosedFloatingPointRange<Float>, minimum: Float): Float =
    maxOf((range.endInclusive - range.start) / KeyAdjustSteps, minimum)

internal fun keyAdjustDirection(key: Key, vertical: Boolean, reversed: Boolean): Int {
    val direction = when (key) {
        Key.DirectionRight -> if (vertical) 0 else 1
        Key.DirectionLeft -> if (vertical) 0 else -1
        Key.DirectionUp -> if (vertical) 1 else 0
        Key.DirectionDown -> if (vertical) -1 else 0
        else -> 0
    }
    return if (reversed) -direction else direction
}

internal class KeyAdjustBurst {
    private var target: Float? = null
    private var key: Any? = null
    private var time = 0L
    private var observed = 0f

    fun base(interactionKey: Any?, now: Long, value: Float, step: Float): Float {
        val drift = step * KeyAdjustDrift
        val pending = target?.takeIf {
            key == interactionKey &&
                now - time < KeyAdjustBurstMs &&
                value in minOf(observed, it) - drift..maxOf(observed, it) + drift
        }
        if (pending == null) target = null
        observed = value
        return pending ?: value
    }

    fun record(interactionKey: Any?, now: Long, value: Float, restarts: Boolean) {
        key = interactionKey
        time = now
        target = value.takeUnless { restarts }
    }

    fun onPointer(event: PointerEvent) {
        if (event.changes.any { it.pressed || it.previousPressed }) target = null
    }
}

private data class KeyAdjustElement(
    val value: Float,
    val step: Float,
    val range: ClosedFloatingPointRange<Float>,
    val enabled: Boolean,
    val vertical: Boolean,
    val reversed: Boolean,
    val interactionKey: Any?,
    val restartsAtEnd: Boolean,
    val onValue: (Float) -> Unit
) : ModifierNodeElement<KeyAdjustNode>() {
    override fun create(): KeyAdjustNode = KeyAdjustNode(this)

    override fun update(node: KeyAdjustNode) {
        node.spec = this
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "levyraKeyAdjustable"
    }
}

private class KeyAdjustNode(var spec: KeyAdjustElement) :
    Modifier.Node(),
    KeyInputModifierNode,
    PointerInputModifierNode {
    private val burst = KeyAdjustBurst()

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial) burst.onPointer(pointerEvent)
    }

    override fun onCancelPointerInput() = Unit

    override fun onPreKeyEvent(event: KeyEvent): Boolean = false

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val current = spec
        if (!current.enabled || event.type != KeyEventType.KeyDown) return false
        val direction = keyAdjustDirection(event.key, current.vertical, current.reversed)
        if (direction == 0) return false
        val now = event.nativeKeyEvent.eventTime
        val base = burst.base(current.interactionKey, now, current.value, current.step)
        val target = keyAdjustedValue(base, direction, current.step, current.range) ?: return false
        burst.record(current.interactionKey, now, target, current.restartsAtEnd && target >= current.range.endInclusive)
        current.onValue(target)
        return true
    }
}

private object SliderFocusExitElement : ModifierNodeElement<SliderFocusExitNode>() {
    override fun create(): SliderFocusExitNode = SliderFocusExitNode()

    override fun update(node: SliderFocusExitNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "levyraSliderFocus"
    }

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class SliderFocusExitNode : Modifier.Node(), KeyInputModifierNode, CompositionLocalConsumerModifierNode {
    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        val direction = when (event.key) {
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return false
        }
        if (!currentValueOf(LocalLevyraTvMode)) return false
        if (event.type == KeyEventType.KeyDown) currentValueOf(LocalFocusManager).moveFocus(direction)
        return true
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false
}
