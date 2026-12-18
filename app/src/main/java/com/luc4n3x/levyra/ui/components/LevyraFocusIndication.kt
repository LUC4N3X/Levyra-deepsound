package com.luc4n3x.levyra.ui.components

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusPropertiesModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.tv.LocalLevyraTvFocusStack
import com.luc4n3x.levyra.ui.tv.LocalLevyraTvMode
import com.luc4n3x.levyra.ui.tv.enclosingTvLayer
import kotlinx.coroutines.launch

private val FocusRingOuterWidth = 3.dp
private val FocusRingInnerWidth = 1.5.dp
private val FocusRingCapsuleLimit = 72.dp
private val FocusRingMaxRadius = 20.dp
private const val FocusRingFillAlpha = 0.14f

internal object LevyraFocusIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        InteractionFocusRingNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

internal object LevyraTouchAndFocusIndication : IndicationNodeFactory {
    private val touch = ripple(enableFocusIndication = false)

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TouchAndFocusNode(touch.create(interactionSource), InteractionFocusRingNode(interactionSource))

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

internal fun Modifier.levyraFocusRing(): Modifier = this then LevyraFocusRingElement

internal fun Modifier.levyraPointerOnly(): Modifier = this then LevyraPointerOnlyElement

private object LevyraPointerOnlyElement : ModifierNodeElement<PointerOnlyNode>() {
    override fun create(): PointerOnlyNode = PointerOnlyNode()

    override fun update(node: PointerOnlyNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "levyraPointerOnly"
    }

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class PointerOnlyNode : Modifier.Node(), FocusPropertiesModifierNode, CompositionLocalConsumerModifierNode {
    override fun applyFocusProperties(focusProperties: FocusProperties) {
        if (currentValueOf(LocalLevyraTvMode)) focusProperties.canFocus = false
    }
}

private object LevyraFocusRingElement : ModifierNodeElement<ModifierFocusRingNode>() {
    override fun create(): ModifierFocusRingNode = ModifierFocusRingNode()

    override fun update(node: ModifierFocusRingNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "levyraFocusRing"
    }

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class TouchAndFocusNode(touch: DelegatableNode, ring: DelegatableNode) : DelegatingNode() {
    init {
        delegate(touch)
        delegate(ring)
    }
}

private class InteractionFocusRingNode(private val interactionSource: InteractionSource) : LevyraFocusRingNode() {
    override fun onAttach() {
        coroutineScope.launch {
            var focusCount = 0
            interactionSource.interactions.collect { interaction ->
                focusCount = focusCountAfter(focusCount, interaction)
                showFocus(focusCount > 0)
            }
        }
    }

    override fun onDetach() = showFocus(false)
}

private class ModifierFocusRingNode : LevyraFocusRingNode(), FocusEventModifierNode {
    override fun onFocusEvent(focusState: FocusState) = showFocus(focusState.isFocused)
}

private abstract class LevyraFocusRingNode :
    Modifier.Node(),
    DrawModifierNode,
    FocusRequesterModifierNode,
    CompositionLocalConsumerModifierNode {
    private var focused = false

    protected fun showFocus(value: Boolean) {
        if (focused == value) return
        focused = value
        invalidateDraw()
        if (focused) rememberForRemote()
    }

    private fun rememberForRemote() {
        val stack = currentValueOf(LocalLevyraTvFocusStack) ?: return
        if (currentValueOf(LocalView) === stack.view) (enclosingTvLayer() ?: stack.top)?.remember(this)
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (focused && currentValueOf(LocalLevyraTvMode)) drawFocusRing(outer = LevyraText, inner = LevyraBlack)
    }
}

private fun DrawScope.drawFocusRing(outer: Color, inner: Color) {
    val outerWidth = FocusRingOuterWidth.toPx()
    val innerWidth = FocusRingInnerWidth.toPx()
    val radius = focusRingRadius(size.minDimension, FocusRingCapsuleLimit.toPx(), FocusRingMaxRadius.toPx())
    drawRoundRect(color = outer.copy(alpha = FocusRingFillAlpha), cornerRadius = CornerRadius(radius))
    drawRingStroke(outer, outerWidth, inset = outerWidth / 2f, radius = radius)
    drawRingStroke(inner, innerWidth, inset = outerWidth + innerWidth / 2f, radius = radius)
}

private fun DrawScope.drawRingStroke(color: Color, width: Float, inset: Float, radius: Float) {
    if (size.minDimension <= inset * 2f) return
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2f, size.height - inset * 2f),
        cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f)),
        style = Stroke(width)
    )
}

internal fun focusCountAfter(count: Int, interaction: Interaction): Int = when (interaction) {
    is FocusInteraction.Focus -> count + 1
    is FocusInteraction.Unfocus -> (count - 1).coerceAtLeast(0)
    else -> count
}

internal fun focusRingRadius(minDimension: Float, capsuleLimit: Float, maxRadius: Float): Float =
    if (minDimension <= capsuleLimit) minDimension / 2f else maxRadius
