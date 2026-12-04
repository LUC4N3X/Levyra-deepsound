package com.luc4n3x.levyra.ui.discovery

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.LevyraIsLight

private val HandCorner = 28.dp
private val HandCoverSize = 86.dp
private val HandCoverCorner = 16.dp
private val HandWidth = 132.dp
private val HandMinHeight = 136.dp
private const val HAND_TILT_DEGREES = 11f
private const val HAND_SPREAD_PRESSED = 1.45f

private class HandSlot(val index: Int, val side: Float)

private val HandSlots = listOf(HandSlot(2, 1f), HandSlot(1, -1f), HandSlot(0, 0f))

@Composable
internal fun DefaultDiscoveryStack(model: DiscoveryTeaserModel, inset: Dp, animationsEnabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val lead = model.lead
    val accent = discoveryAccent(lead)
    val container = scheme.surfaceContainerHigh
    val wash = remember(accent, container) { lerp(accent, container, if (LevyraIsLight) 0.84f else 0.78f) }
    val action = remember(accent) { if (LevyraIsLight) lerp(accent, Color.Black, 0.28f) else lerp(accent, Color.White, 0.5f) }
    val onAction = if (LevyraIsLight) Color.White else lerp(accent, Color.Black, 0.78f)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val spread by animateFloatAsState(
        targetValue = if (pressed) HAND_SPREAD_PRESSED else 1f,
        animationSpec = if (animationsEnabled) spring(dampingRatio = 0.6f, stiffness = 500f) else snap(),
        label = "discovery-hand-spread"
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = inset)) {
        LevyraSectionHeader(title = model.copy.title, subtitle = model.copy.lead)
        Row(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .heightIn(min = HandMinHeight)
                .clip(RoundedCornerShape(HandCorner))
                .background(Brush.horizontalGradient(listOf(wash, container)))
                .levyraPressable(
                    onClick = model.onOpen,
                    interactionSource = interaction,
                    onClickLabel = model.copy.start,
                    pressedScale = LevyraPressScale.Tile,
                    role = Role.Button
                )
                .semantics { contentDescription = model.copy.title + ". " + model.copy.lead }
                .padding(start = 10.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(HandWidth).height(HandCoverSize + 20.dp), contentAlignment = Alignment.Center) {
                HandSlots.forEach { slot ->
                    val card = model.card(slot.index)
                    if (card != null || model.loading) {
                        DiscoveryArtwork(
                            card,
                            Modifier
                                .zIndex(if (slot.side == 0f) 1f else 0f)
                                .size(HandCoverSize)
                                .graphicsLayer {
                                    val reach = 22.dp.toPx() * spread
                                    translationX = slot.side * reach
                                    translationY = if (slot.side == 0f) -4.dp.toPx() * (spread - 1f) else 4.dp.toPx()
                                    rotationZ = slot.side * HAND_TILT_DEGREES * spread
                                    shadowElevation = if (slot.side == 0f) 10.dp.toPx() else 2.dp.toPx()
                                    shape = RoundedCornerShape(HandCoverCorner)
                                    clip = true
                                },
                            highRes = slot.side == 0f
                        )
                    }
                }
            }
            Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (lead != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = action, modifier = Modifier.size(13.dp))
                        Text(
                            discoveryReasonLabel(lead, model.copy, model.music),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(lead.track.title, color = scheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(lead.track.artist, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text(model.copy.loading, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    Modifier
                        .padding(top = 8.dp)
                        .clip(CircleShape)
                        .background(action)
                        .padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(model.copy.start, color = onAction, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = onAction, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
