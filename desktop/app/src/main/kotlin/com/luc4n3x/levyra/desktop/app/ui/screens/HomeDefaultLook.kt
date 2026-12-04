package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.rememberArtworkRequest
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.ArtworkPalette
import com.luc4n3x.levyra.feature.discovery.DiscoveryCard
import com.luc4n3x.levyra.ui.i18n.DiscoveryCopy
import com.luc4n3x.levyra.ui.i18n.SmartMusicCopy
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

@Composable
internal fun homePageGlow(artworkUrl: String?): Modifier {
    val canvas = MaterialTheme.colorScheme.surfaceContainerLowest
    val light = canvas.luminance() > 0.5f
    val fallback = MaterialTheme.colorScheme.primary
    val accent by produceState(fallback, artworkUrl, fallback) {
        value = artworkUrl?.takeIf(String::isNotBlank)?.let { ArtworkPalette.accentFor(it) } ?: fallback
    }
    val target = remember(accent, light, canvas) { homeGlowColor(accent, light, canvas) }
    val glow by animateColorAsState(target, tween(HomeGlowFadeMillis), label = "home-page-glow")
    return Modifier.drawBehind {
        val height = min(size.height, HomeGlowHeight.toPx())
        if (size.width <= 0f || height <= 0f) return@drawBehind
        drawRect(
            brush = Brush.linearGradient(
                colorStops = homeGlowStops(glow, canvas),
                start = Offset(0f, 0f),
                end = Offset(height * HomeGlowSlope, height)
            ),
            size = Size(size.width, height)
        )
    }
}

private fun homeGlowColor(accent: Color, light: Boolean, canvas: Color): Color {
    if (light) return lerp(accent, canvas, 0.85f)
    return Color(accent.red * HomeGlowDarkFactor, accent.green * HomeGlowDarkFactor, accent.blue * HomeGlowDarkFactor)
}

private fun homeGlowStops(from: Color, to: Color): Array<Pair<Float, Color>> =
    Array(HomeGlowSteps + 1) { index ->
        val t = index / HomeGlowSteps.toFloat()
        t to lerp(from, to, t * t * (3f - 2f * t))
    }

private const val HomeGlowFadeMillis = 500
private const val HomeGlowDarkFactor = 0.3f
private const val HomeGlowSteps = 24
private const val HomeGlowSlope = 0.4663f
private val HomeGlowHeight = 640.dp

@Composable
internal fun GenreTopTile(title: String, kicker: String, artists: String, artworkUrl: String, onClick: () -> Unit) {
    val request = rememberArtworkRequest(artworkUrl)
    val label = remember(kicker) { kicker.uppercase() }
    Column(Modifier.width(GenreTileSize).clickable(role = Role.Button, onClick = onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = GenrePhotoGrade,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(Modifier.fillMaxSize().background(GenreDim))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, shadow = GenreTextShadow),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, shadow = GenreTextShadow),
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        Text(artists, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private val GenreTileSize = 200.dp
private val GenrePhotoGrade = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.94f) })
private val GenreDim = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.58f), Color.Black.copy(alpha = 0.32f)))
private val GenreTextShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)

@Composable
internal fun DiscoveryStack(
    cards: List<DiscoveryCard>,
    action: Pair<Color, Color>,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    compact: Boolean,
    lift: () -> Float,
    onOpen: () -> Unit
) {
    val front = cards.firstOrNull() ?: return
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val cardWidth = if (compact) StackCompactWidth else StackWidth
    val density = LocalDensity.current
    val widthPx = with(density) { cardWidth.toPx() }
    val peekPx = with(density) { StackPeek.toPx() }
    val progress = (abs(offset.value) / (widthPx * StackOpenFraction)).coerceIn(0f, 1f)
    val dragState = rememberDraggableState { delta -> scope.launch { offset.snapTo(offset.value + delta) } }
    Box(Modifier.fillMaxWidth().height(cardWidth / StackRatio + StackPeek * 2), contentAlignment = Alignment.BottomCenter) {
        for (depth in 2 downTo 1) {
            val card = cards.getOrNull(depth) ?: continue
            val step = (depth - progress).coerceAtLeast(0f)
            Artwork(
                discoveryArtworkUrl(card),
                Modifier.zIndex(-depth.toFloat()).width(cardWidth).aspectRatio(StackRatio).graphicsLayer {
                    val fan = lift() * depth
                    scaleX = 1f - 0.06f * step
                    scaleY = 1f - 0.06f * step
                    translationY = -peekPx * step - fan * 6f
                    rotationZ = if (depth == 1) -2f * fan else 2f * fan
                    alpha = 1f - 0.18f * step
                },
                cornerRadius = StackCorner
            )
        }
        Box(
            Modifier.zIndex(1f).width(cardWidth).aspectRatio(StackRatio)
                .graphicsLayer {
                    translationX = offset.value
                    rotationZ = offset.value / widthPx * StackTilt
                    translationY = -lift() * 4f
                }
                .clip(RoundedCornerShape(StackCorner))
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        if (abs(offset.value) > widthPx * StackOpenFraction) onOpen()
                        offset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
                    }
                )
                .clickable(onClickLabel = copy.start, role = Role.Button, onClick = onOpen)
        ) {
            Artwork(discoveryArtworkUrl(front), Modifier.fillMaxSize(), cornerRadius = 0.dp)
            Box(Modifier.fillMaxSize().background(StackScrim))
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(LevyraIcons.Sparkle, contentDescription = null, tint = Color.White.copy(alpha = 0.86f), modifier = Modifier.size(13.dp))
                        Text(
                            discoveryReasonLabel(front, copy, music),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(front.track.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(front.track.artist, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(action.first), contentAlignment = Alignment.Center) {
                    Icon(LevyraIcons.Play, contentDescription = null, tint = action.second, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

private val StackWidth = 400.dp
private val StackCompactWidth = 230.dp
private val StackCorner = 28.dp
private val StackPeek = 10.dp
private const val StackRatio = 1.22f
private const val StackOpenFraction = 0.32f
private const val StackTilt = 8f
private val StackScrim = Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))
