package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val HoverLiftSpec = spring<Float>(dampingRatio = 0.68f, stiffness = 420f)

fun Modifier.hoverScale(target: Float = 1.03f): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val lift by animateHoverLift(hovered)
    hoverable(interactionSource).graphicsLayer {
        val scale = 1f + (target - 1f) * lift
        scaleX = scale
        scaleY = scale
        translationY = -3.dp.toPx() * lift
    }
}

@Composable
fun animateHoverLift(hovered: Boolean): State<Float> =
    animateFloatAsState(if (hovered) 1f else 0f, HoverLiftSpec, label = "card-hover")

fun Modifier.hoverLift(lift: () -> Float, shape: Shape = RectangleShape, glow: Color = Color.Black): Modifier =
    graphicsLayer {
        val amount = lift()
        translationY = -5.dp.toPx() * amount
        shadowElevation = 18.dp.toPx() * amount
        this.shape = shape
        clip = false
        ambientShadowColor = glow
        spotShadowColor = glow
    }

@Composable
fun InteractionSource.collectIsHoveredOrFocusedAsState(): State<Boolean> {
    val hovered = collectIsHoveredAsState()
    val focused = collectIsFocusedAsState()
    return remember(this) { derivedStateOf { hovered.value || focused.value } }
}

@Composable
fun rememberHoverState(key: Any? = null): Pair<MutableInteractionSource, Boolean> {
    val interactionSource = remember(key) { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    return interactionSource to hovered
}
