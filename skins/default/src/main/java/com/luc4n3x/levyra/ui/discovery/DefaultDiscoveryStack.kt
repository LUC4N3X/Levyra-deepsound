package com.luc4n3x.levyra.ui.discovery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.luc4n3x.levyra.ui.HOME_MEDALLION_DISCOVERY
import com.luc4n3x.levyra.ui.LevyraIsLight
import com.luc4n3x.levyra.ui.homeSectionMedallion
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.levyraPressable
import kotlin.math.abs

private val HandCorner = 28.dp
private val HandCoverSize = 86.dp
private val HandCoverCorner = 16.dp
private val HandWidth = 132.dp
private val HandMinHeight = 136.dp
private val HandOpenDistance = 96.dp
private const val HAND_TILT_DEGREES = 11f
private const val HAND_SPREAD_PRESSED = 1.45f
private const val HAND_SWAY_DEGREES = 1.6f
private const val HAND_SWAY_MILLIS = 1600
private const val HAND_SWAY_CYCLES = 2
private const val HAND_DRAG_FOLLOW = 0.35f

private class HandSlot(val index: Int, val side: Float)

private val HandSlots = listOf(HandSlot(2, 1f), HandSlot(1, -1f), HandSlot(0, 0f))

private class HandColors(val wash: Color, val container: Color, val action: Color, val onAction: Color)

@Composable
private fun rememberHandColors(accent: Color): HandColors {
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    val light = LevyraIsLight
    return remember(accent, container, light) {
        HandColors(
            wash = lerp(accent, container, if (light) 0.84f else 0.78f),
            container = container,
            action = if (light) lerp(accent, Color.Black, 0.28f) else lerp(accent, Color.White, 0.5f),
            onAction = if (light) Color.White else lerp(accent, Color.Black, 0.78f)
        )
    }
}

@Composable
internal fun DefaultDiscoveryStack(model: DiscoveryTeaserModel, inset: Dp, animationsEnabled: Boolean) {
    val dragOffset = remember { mutableFloatStateOf(0f) }
    val dragState = remember { DraggableState { delta -> dragOffset.floatValue += delta } }
    val interaction = remember { MutableInteractionSource() }
    val colors = rememberHandColors(discoveryAccent(model.lead))
    val openPx = with(LocalDensity.current) { HandOpenDistance.toPx() }
    Column(Modifier.fillMaxWidth().padding(horizontal = inset)) {
        val medallion = homeSectionMedallion(HOME_MEDALLION_DISCOVERY)
        LevyraSectionHeader(
            title = model.copy.title,
            subtitle = model.copy.refresh,
            leadingIcon = medallion?.icon,
            leadingSeed = medallion?.seed ?: LevyraUtilitySeed
        )
        Row(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .heightIn(min = HandMinHeight)
                .graphicsLayer { translationX = dragOffset.floatValue * HAND_DRAG_FOLLOW }
                .clip(RoundedCornerShape(HandCorner))
                .background(Brush.horizontalGradient(listOf(colors.wash, colors.container)))
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        dragState.drag {
                            val offset = dragOffset.floatValue
                            if (abs(offset) > openPx) model.onOpen()
                            if (animationsEnabled) {
                                animate(offset, 0f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)) { value, _ ->
                                    dragOffset.floatValue = value
                                }
                            } else {
                                dragOffset.floatValue = 0f
                            }
                        }
                    }
                )
                .levyraPressable(
                    onClick = model.onOpen,
                    interactionSource = interaction,
                    onClickLabel = model.copy.start,
                    pressedScale = LevyraPressScale.Tile,
                    role = Role.Button
                )
                .semantics { contentDescription = model.copy.title + ". " + model.copy.swipeHint }
                .padding(start = 10.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DiscoveryHand(model, interaction, dragOffset, animationsEnabled)
            DiscoveryHandCopy(model, colors, Modifier.weight(1f).padding(start = 8.dp))
        }
    }
}

@Composable
private fun HandSwayEffect(sway: Animatable<Float, AnimationVector1D>, animationsEnabled: Boolean) {
    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) {
            sway.snapTo(0f)
            return@LaunchedEffect
        }
        repeat(HAND_SWAY_CYCLES) {
            sway.animateTo(1f, tween(HAND_SWAY_MILLIS, easing = FastOutSlowInEasing))
            sway.animateTo(-1f, tween(HAND_SWAY_MILLIS, easing = FastOutSlowInEasing))
        }
        sway.animateTo(0f, tween(HAND_SWAY_MILLIS, easing = FastOutSlowInEasing))
    }
}

@Composable
private fun DiscoveryHand(
    model: DiscoveryTeaserModel,
    interaction: InteractionSource,
    dragOffset: FloatState,
    animationsEnabled: Boolean
) {
    val sway = remember { Animatable(0f) }
    val pressed by interaction.collectIsPressedAsState()
    val spread = animateFloatAsState(
        targetValue = if (pressed) HAND_SPREAD_PRESSED else 1f,
        animationSpec = if (animationsEnabled) spring(dampingRatio = 0.6f, stiffness = 500f) else snap(),
        label = "discovery-hand-spread"
    )
    HandSwayEffect(sway, animationsEnabled)
    Box(Modifier.width(HandWidth).height(HandCoverSize + 20.dp), contentAlignment = Alignment.Center) {
        HandSlots.forEach { slot ->
            val card = model.card(slot.index)
            if (card != null || model.loading) {
                val front = slot.side == 0f
                DiscoveryArtwork(
                    card,
                    Modifier
                        .zIndex(if (front) 1f else 0f)
                        .size(HandCoverSize)
                        .graphicsLayer {
                            val open = spread.value + abs(dragOffset.floatValue) / HandOpenDistance.toPx() * 0.4f
                            translationX = slot.side * 22.dp.toPx() * open
                            translationY = if (front) -4.dp.toPx() * (open - 1f) else 4.dp.toPx()
                            rotationZ = slot.side * HAND_TILT_DEGREES * open + if (front) sway.value * HAND_SWAY_DEGREES * 0.6f else sway.value * HAND_SWAY_DEGREES
                            shadowElevation = if (front) 10.dp.toPx() else 2.dp.toPx()
                            shape = RoundedCornerShape(HandCoverCorner)
                            clip = true
                        },
                    highRes = front
                )
            }
        }
    }
}

@Composable
private fun DiscoveryHandCopy(model: DiscoveryTeaserModel, colors: HandColors, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val lead = model.lead
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (lead != null) {
            Text(
                discoveryReasonLabel(lead, model.copy, model.music),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(lead.track.title, color = scheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(lead.track.artist, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text(model.copy.loading, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier
                .padding(top = 8.dp)
                .clip(CircleShape)
                .background(colors.action)
                .padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(model.copy.start, color = colors.onAction, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = colors.onAction, modifier = Modifier.size(16.dp))
        }
    }
}
