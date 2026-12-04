package com.luc4n3x.levyra.ui.discovery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraSectionHeader
import com.luc4n3x.levyra.ui.components.levyraPressable
import kotlinx.coroutines.launch
import kotlin.math.abs

private val StackCorner = 28.dp
private val StackPeek = 10.dp
private const val STACK_RATIO = 1.22f
private const val STACK_OPEN_FRACTION = 0.32f
private const val STACK_TILT_DEGREES = 8f
private val StackScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.45f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.78f)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DefaultDiscoveryStack(model: DiscoveryTeaserModel, inset: Dp, animationsEnabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val lead = model.lead
    val accent = discoveryAccent(lead)
    val play = remember(accent) { lerp(accent, Color.White, 0.55f) }
    val ink = remember(accent) { lerp(accent, Color.Black, 0.7f) }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(StackCorner)
    Column(Modifier.fillMaxWidth().padding(horizontal = inset)) {
        LevyraSectionHeader(title = model.copy.title, subtitle = model.copy.lead)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = StackPeek * 2 + 6.dp)) {
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val dragState = rememberDraggableState { delta -> scope.launch { offset.snapTo(offset.value + delta) } }
            val progress = (abs(offset.value) / (widthPx * STACK_OPEN_FRACTION)).coerceIn(0f, 1f)
            StackSheet(model.card(2), depth = 2, progress = progress, shape = shape)
            StackSheet(model.card(1), depth = 1, progress = progress, shape = shape)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(STACK_RATIO)
                    .graphicsLayer {
                        translationX = offset.value
                        rotationZ = if (animationsEnabled) offset.value / widthPx * STACK_TILT_DEGREES else 0f
                    }
                    .clip(shape)
                    .background(lerp(accent, scheme.surface, 0.6f))
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Horizontal,
                        onDragStopped = {
                            val open = abs(offset.value) > widthPx * STACK_OPEN_FRACTION
                            if (open) model.onOpen()
                            if (animationsEnabled) offset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f)) else offset.snapTo(0f)
                        }
                    )
                    .levyraPressable(onClick = model.onOpen, onClickLabel = model.copy.start, pressedScale = LevyraPressScale.Tile, role = Role.Button)
                    .semantics { contentDescription = model.copy.title + ". " + model.copy.swipeHint }
            ) {
                DiscoveryArtwork(lead, Modifier.fillMaxSize(), highRes = true)
                Box(Modifier.fillMaxSize().background(StackScrim))
                Row(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (lead != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = play, modifier = Modifier.size(13.dp))
                                Text(
                                    discoveryReasonLabel(lead, model.copy, model.music),
                                    color = Color.White.copy(alpha = 0.86f),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(lead.track.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(lead.track.artist, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text(model.copy.loading, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        }
                    }
                    Box(
                        Modifier.padding(start = 12.dp).size(52.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(play),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = ink, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
        Text(
            model.copy.swipeHint,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 10.dp)
        )
    }
}

@Composable
private fun StackSheet(card: com.luc4n3x.levyra.feature.discovery.DiscoveryCard?, depth: Int, progress: Float, shape: RoundedCornerShape) {
    if (card == null) return
    val step = depth - progress
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(STACK_RATIO)
            .graphicsLayer {
                val scale = 1f - 0.06f * step
                scaleX = scale
                scaleY = scale
                translationY = -StackPeek.toPx() * step - size.height * (1f - scale) / 2f
                alpha = 1f - 0.25f * step
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .clip(shape)
    ) {
        DiscoveryArtwork(card, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
    }
}
