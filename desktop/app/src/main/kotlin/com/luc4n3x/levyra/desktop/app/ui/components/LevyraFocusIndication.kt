package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val FocusRingWidth = 2.dp
private val FocusRingCapsuleLimit = 56.dp
private val FocusRingMaxRadius = 14.dp

object LevyraFocusIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        LevyraFocusRingNode(interactionSource, shape = null)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

data class LevyraShapedFocusIndication(private val shape: Shape) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        LevyraFocusRingNode(interactionSource, shape)
}

private class LevyraFocusRingNode(
    private val interactionSource: InteractionSource,
    private val shape: Shape?
) : Modifier.Node(), DrawModifierNode {
    private var focusCount = 0

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focusCount++
                    is FocusInteraction.Unfocus -> focusCount--
                    else -> return@collect
                }
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        focusCount = 0
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (focusCount <= 0) return
        val width = FocusRingWidth.toPx()
        if (shape != null) {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, Color.Black, style = Stroke(width * 4f))
            drawOutline(outline, Color.White, style = Stroke(width * 2f))
            return
        }
        drawRing(Color.White, width, inset = width / 2f)
        drawRing(Color.Black, width, inset = width * 1.5f)
    }
}

private fun DrawScope.drawRing(color: Color, width: Float, inset: Float) {
    if (size.minDimension <= inset * 2f) return
    val capsule = size.minDimension <= FocusRingCapsuleLimit.toPx()
    val radius = if (capsule) size.minDimension / 2f else FocusRingMaxRadius.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2f, size.height - inset * 2f),
        cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f)),
        style = Stroke(width)
    )
}
