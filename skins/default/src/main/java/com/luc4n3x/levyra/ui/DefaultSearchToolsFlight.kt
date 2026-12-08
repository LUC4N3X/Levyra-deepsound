package com.luc4n3x.levyra.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.ui.components.LevyraPastelLavender
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.components.levyraUtilityColors
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.delay

private val ToolPill = RoundedCornerShape(50)
private val ToolMedallion = 44.dp
private val ToolRise = 72.dp
private val ToolRiseStep = 68.dp
private val ToolDrift = 14.dp
private const val ToolLaunchDelayMs = 140L
private const val ToolStaggerMs = 70L

private class SearchTool(
    val label: String,
    val icon: ImageVector,
    val seed: Color,
    val shape: Shape,
    val spinning: Boolean,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DefaultSearchToolsFlight(
    show: Boolean,
    collapsed: () -> Boolean,
    recognitionAvailable: Boolean,
    recognitionBusy: Boolean,
    onRecognize: () -> Unit,
    onCancelRecognition: () -> Unit,
    onQuery: (String) -> Unit,
    onSearch: (String) -> Unit,
    onLyrics: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val animated = LocalAnimationsEnabled.current
    val actions = rememberSearchVoiceActions(recognitionBusy, onRecognize, onCancelRecognition, onQuery, onSearch)
    val visible = recognitionBusy || (show && !WindowInsets.isImeVisible)
    val tools = buildList {
        if (onLyrics != null) {
            add(SearchTool(strings.lyrics, Icons.Rounded.FormatQuote, LevyraPastelLavender, MaterialShapes.Cookie4Sided.toShape(), false, onLyrics))
        }
        if (recognitionAvailable) {
            add(SearchTool(strings.recognizeMusic, Icons.Rounded.GraphicEq, LevyraUtilitySeed, MaterialShapes.Cookie9Sided.toShape(), recognitionBusy, actions.recognize))
        }
    }
    if (tools.isEmpty()) return
    val expanded = !collapsed()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        tools.forEachIndexed { index, tool ->
            val launchOrder = tools.lastIndex - index
            val flight = rememberToolFlight(visible, launchOrder, index, animated)
            val airborne by remember(flight) { derivedStateOf { flight.value > 0.01f } }
            if (visible || airborne) {
                FlyingSearchTool(
                    tool = tool,
                    flight = { flight.value },
                    rise = ToolRise + ToolRiseStep * launchOrder,
                    expanded = expanded,
                    enabled = visible,
                    animated = animated
                )
            }
        }
    }
}

@Composable
private fun rememberToolFlight(visible: Boolean, launchOrder: Int, exitOrder: Int, animated: Boolean): Animatable<Float, AnimationVector1D> {
    val flight = remember { Animatable(0f) }
    LaunchedEffect(visible, animated) {
        val target = if (visible) 1f else 0f
        if (!animated) {
            flight.snapTo(target)
            return@LaunchedEffect
        }
        if (visible) {
            delay(ToolLaunchDelayMs + launchOrder * ToolStaggerMs)
            flight.animateTo(target, spring(dampingRatio = 0.55f, stiffness = 320f))
        } else {
            delay(exitOrder * ToolStaggerMs / 2)
            flight.animateTo(target, spring(dampingRatio = 1f, stiffness = 700f))
        }
    }
    return flight
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FlyingSearchTool(
    tool: SearchTool,
    flight: () -> Float,
    rise: Dp,
    expanded: Boolean,
    enabled: Boolean,
    animated: Boolean
) {
    val tone = levyraUtilityColors(tool.seed)
    val spin = if (tool.spinning && animated) {
        rememberInfiniteTransition(label = "search-tool-spin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2_400, easing = LinearEasing)),
            label = "search-tool-rotation"
        )
    } else {
        null
    }
    val turn = { (1f - flight()) * -150f + (spin?.value ?: 0f) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .graphicsLayer {
                val progress = flight()
                val remaining = 1f - progress
                transformOrigin = TransformOrigin(1f, 1f)
                translationY = remaining * rise.toPx()
                translationX = remaining * ToolDrift.toPx()
                scaleX = 0.35f + 0.65f * progress
                scaleY = 0.35f + 0.65f * progress
                alpha = progress.coerceIn(0f, 1f)
            }
            .shadow(6.dp, ToolPill)
            .clip(ToolPill)
            .background(tone.container)
            .levyraPressable(
                onClick = tool.onClick,
                enabled = enabled,
                role = Role.Button,
                pressedScale = LevyraPressScale.Control
            )
            .clearAndSetSemantics {
                contentDescription = tool.label
                role = Role.Button
                onClick { tool.onClick(); true }
            }
            .heightIn(min = 56.dp)
            .padding(6.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = if (animated) fadeIn() + expandHorizontally(expandFrom = Alignment.End) else EnterTransition.None,
            exit = if (animated) fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End) else ExitTransition.None
        ) {
            Text(
                text = tool.label,
                color = tone.onContainer,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(start = 14.dp, end = 10.dp)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ToolMedallion)
                .graphicsLayer { rotationZ = turn() }
                .clip(tool.shape)
                .background(tone.accent)
        ) {
            Icon(
                imageVector = tool.icon,
                contentDescription = null,
                tint = tone.onAccent,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = -turn() }
            )
        }
    }
}
