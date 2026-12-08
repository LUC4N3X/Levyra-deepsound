package com.luc4n3x.levyra.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.ui.text.style.TextOverflow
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
private val ToolMedallion = 36.dp
private val ToolRise = 40.dp
private val ToolRiseStep = 32.dp
private val ToolDrift = 6.dp
private const val ToolLaunchDelayMs = 120L
private const val ToolStaggerMs = 60L
private const val ToolSpinMillis = 2_400L

private class SearchTool(
    val label: String,
    val icon: ImageVector,
    val seed: Color,
    val shape: Shape,
    val primary: Boolean,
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
    val visible = recognitionBusy || (show && !collapsed() && !WindowInsets.isImeVisible)
    val tools = buildList {
        if (onLyrics != null) {
            add(SearchTool(strings.lyrics, Icons.Rounded.FormatQuote, LevyraPastelLavender, MaterialShapes.Cookie4Sided.toShape(), false, false, onLyrics))
        }
        if (recognitionAvailable) {
            add(SearchTool(strings.recognizeMusic, Icons.Rounded.GraphicEq, LevyraUtilitySeed, MaterialShapes.Cookie9Sided.toShape(), true, recognitionBusy, actions.recognize))
        }
    }
    if (tools.isEmpty()) return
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
            flight.animateTo(target, spring(dampingRatio = 0.68f, stiffness = 400f))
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
    enabled: Boolean,
    animated: Boolean
) {
    val tone = levyraUtilityColors(tool.seed)
    val spin = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tool.spinning, animated) {
        spin.floatValue = 0f
        if (!tool.spinning || !animated) return@LaunchedEffect
        val startMillis = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            spin.floatValue = ((now - startMillis) % ToolSpinMillis) * 360f / ToolSpinMillis
            delay(MiniPlayerSpinStepMillis)
        }
    }
    val scheme = MaterialTheme.colorScheme
    val medallionFill = if (tool.primary) tone.accent else tone.container
    val medallionInk = if (tool.primary) tone.onAccent else tone.onContainer
    val turn = { (1f - flight()) * -70f + spin.floatValue }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .graphicsLayer {
                val progress = flight()
                val remaining = 1f - progress
                transformOrigin = TransformOrigin(1f, 1f)
                translationY = remaining * rise.toPx()
                translationX = remaining * ToolDrift.toPx()
                scaleX = 0.82f + 0.18f * progress
                scaleY = 0.82f + 0.18f * progress
                alpha = progress.coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .shadow(3.dp, ToolPill)
            .clip(ToolPill)
            .background(scheme.surfaceContainerHigh)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), ToolPill)
            .levyraPressable(
                onClick = tool.onClick,
                enabled = enabled,
                role = Role.Button,
                pressedScale = LevyraPressScale.Control
            )
            .clearAndSetSemantics {
                contentDescription = tool.label
                role = Role.Button
                if (enabled) onClick { tool.onClick(); true }
            }
            .heightIn(min = 48.dp)
            .padding(6.dp)
    ) {
        Text(
            text = tool.label,
            color = scheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(start = 12.dp, end = 10.dp)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ToolMedallion)
                .graphicsLayer { rotationZ = turn() }
                .clip(tool.shape)
                .background(medallionFill)
        ) {
            Icon(
                imageVector = tool.icon,
                contentDescription = null,
                tint = medallionInk,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = -turn() }
            )
        }
    }
}
