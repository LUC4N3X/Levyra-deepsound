package com.luc4n3x.levyra.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.domain.LevyraCanvasQuality
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.feature.motion.MotionArtwork
import com.luc4n3x.levyra.ui.InstantArtworkPlaceholder
import com.luc4n3x.levyra.ui.MotionArtworkLayer
import com.luc4n3x.levyra.ui.MotionArtworkPresentation
import com.luc4n3x.levyra.ui.MotionBackdropPalette
import com.luc4n3x.levyra.ui.artwork.LivingArtworkColors
import com.luc4n3x.levyra.ui.artwork.SeamlessArtworkImage
import com.luc4n3x.levyra.ui.theme.LevyraMotion
import com.luc4n3x.levyra.ui.theme.LevyraPlayerDesign
import com.luc4n3x.levyra.ui.theme.nonNegativeCornerRadius

private const val ArtworkGlowPlaying = 0.42f
private const val ArtworkGlowPaused = 0.18f
private const val ArtworkGlowReach = 0.86f
private const val ArtworkGlowDrop = 0.10f
private const val ArtworkLandingMs = 260

@Composable
internal fun PlayerArtworkHero(
    track: Track,
    artworkUrl: String,
    motionArtwork: MotionArtwork?,
    livingArtwork: LivingArtworkColors?,
    animationsEnabled: Boolean,
    motionEnabled: Boolean,
    isPlaying: Boolean,
    cornerRadius: Dp,
    canvasQuality: LevyraCanvasQuality,
    morphAnchors: PlayerMorphAnchors,
    morphActive: () -> Boolean,
    swipeOffset: () -> Float,
    artScale: Float,
    artOffset: Dp,
    glowColor: Color,
    modifier: Modifier = Modifier,
    dynamicBackdropEnabled: Boolean = false,
    onDynamicBackdropPalette: (MotionBackdropPalette?) -> Unit = {},
    staticPresentation: Boolean = false,
    staticArtworkMotion: Boolean = true
) {
    val artworkShadow = animateDpAsState(
        targetValue = if (isPlaying && !staticPresentation) 28.dp else 12.dp,
        animationSpec = LevyraPlayerDesign.motion(animationsEnabled, LevyraPlayerDesign.emphasizedTween(420)),
        label = "player-artwork-hero-shadow"
    )
    val glowAlpha = animateFloatAsState(
        targetValue = if (isPlaying) ArtworkGlowPlaying else ArtworkGlowPaused,
        animationSpec = LevyraPlayerDesign.motion(animationsEnabled, LevyraPlayerDesign.emphasizedTween(520)),
        label = "player-artwork-hero-glow"
    )
    val landing = rememberArtworkLanding(morphActive(), animationsEnabled)
    val trackChangeScale = rememberTrackChangeScale(track.id, animationsEnabled, staticPresentation)
    val artworkShape = RoundedCornerShape(nonNegativeCornerRadius(cornerRadius))

    Box(
        modifier = modifier
            .playerMorphAnchor(morphAnchors, PlayerMorphSlot.Full)
            .graphicsLayer {
                val scale = artScale * trackChangeScale.value
                scaleX = scale
                scaleY = scale
                translationX = swipeOffset()
                translationY = artOffset.toPx()
                alpha = if (morphActive()) 0f else 1f
            }
            .artworkGlow(staticPresentation, glowColor) { glowAlpha.value * landing.value },
        contentAlignment = Alignment.Center
    ) {
        PlayerArtworkHeroSurface(
            track = track,
            artworkUrl = artworkUrl,
            motionArtwork = motionArtwork,
            livingArtwork = livingArtwork,
            motionEnabled = motionEnabled,
            isPlaying = isPlaying,
            cornerRadius = cornerRadius,
            canvasQuality = canvasQuality,
            artworkShape = artworkShape,
            elevation = { lerp(PlayerMorphFlightShadow, artworkShadow.value, landing.value) },
            glowColor = glowColor,
            dynamicBackdropEnabled = dynamicBackdropEnabled,
            onDynamicBackdropPalette = onDynamicBackdropPalette,
            staticPresentation = staticPresentation,
            staticArtworkMotion = staticArtworkMotion
        )
    }
}

@Composable
private fun rememberTrackChangeScale(trackId: String, animationsEnabled: Boolean, staticPresentation: Boolean): Animatable<Float, AnimationVector1D> {
    val trackChangeScale = remember { Animatable(1f) }
    var settledTrackId by remember { mutableStateOf(trackId) }
    LaunchedEffect(trackId, animationsEnabled, staticPresentation) {
        val trackChanged = settledTrackId != trackId
        settledTrackId = trackId
        if (!trackChanged || !animationsEnabled || staticPresentation) {
            trackChangeScale.snapTo(1f)
            return@LaunchedEffect
        }
        trackChangeScale.animateTo(
            LevyraPlayerDesign.ArtworkTrackChangeScale,
            tween(LevyraMotion.Durations.Quick, easing = LevyraMotion.Easings.Accelerate)
        )
        trackChangeScale.animateTo(1f, LevyraMotion.spatial.spec())
    }
    return trackChangeScale
}

private fun Modifier.artworkGlow(staticPresentation: Boolean, glowColor: Color, strength: () -> Float): Modifier =
    drawWithCache {
        val disabled = staticPresentation || glowColor.alpha <= 0f
        val radius = size.minDimension * ArtworkGlowReach
        val dropCenter = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f + size.height * ArtworkGlowDrop)
        val brush = if (disabled) {
            null
        } else {
            Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = 1f), glowColor.copy(alpha = 0.32f), glowColor.copy(alpha = 0f)),
                center = dropCenter,
                radius = radius
            )
        }
        onDrawBehind {
            if (brush == null) return@onDrawBehind
            val alpha = strength().coerceIn(0f, 1f)
            if (alpha <= 0.001f) return@onDrawBehind
            drawCircle(brush = brush, radius = radius, center = dropCenter, alpha = alpha)
        }
    }

@Composable
private fun PlayerArtworkHeroSurface(
    track: Track,
    artworkUrl: String,
    motionArtwork: MotionArtwork?,
    livingArtwork: LivingArtworkColors?,
    motionEnabled: Boolean,
    isPlaying: Boolean,
    cornerRadius: Dp,
    canvasQuality: LevyraCanvasQuality,
    artworkShape: RoundedCornerShape,
    elevation: () -> Dp,
    glowColor: Color,
    dynamicBackdropEnabled: Boolean,
    onDynamicBackdropPalette: (MotionBackdropPalette?) -> Unit,
    staticPresentation: Boolean,
    staticArtworkMotion: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                shadowElevation = elevation().toPx()
                shape = artworkShape
                clip = false
                ambientShadowColor = glowColor.copy(alpha = 0.42f)
                spotShadowColor = Color.Black.copy(alpha = 0.80f)
            }
            .clip(artworkShape)
            .background(Color.Black.copy(alpha = 0.24f), artworkShape)
    ) {
        val songArtwork by com.luc4n3x.levyra.player.PlaybackService.liveRadioSongArtworkFlow.collectAsState()
        val songCover = songArtwork?.takeIf { track.isLiveRadio() && it.first == track.id }?.second
        if (songCover != null) {
            SeamlessArtworkImage(url = songCover, modifier = Modifier.fillMaxSize()) {
                LiveRadioLogoArtwork(track = track, artworkUrl = artworkUrl)
            }
        } else if (track.isLiveRadio()) {
            LiveRadioLogoArtwork(track = track, artworkUrl = artworkUrl)
        } else {
            MotionArtworkLayer(
                artwork = motionArtwork,
                enabled = motionEnabled && !staticPresentation,
                isPlaying = isPlaying,
                cornerRadius = cornerRadius,
                presentation = MotionArtworkPresentation.Card,
                quality = canvasQuality,
                staticArtworkMotionEnabled = staticArtworkMotion,
                livingArtwork = livingArtwork.takeUnless { staticPresentation },
                dynamicBackdropEnabled = dynamicBackdropEnabled,
                onDynamicBackdropPalette = onDynamicBackdropPalette,
                modifier = Modifier.fillMaxSize()
            ) {
                SeamlessArtworkImage(
                    url = artworkUrl,
                    modifier = Modifier.fillMaxSize(),
                    highResolution = true
                ) {
                    InstantArtworkPlaceholder(modifier = Modifier.fillMaxSize())
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = LevyraPlayerDesign.Hairline,
                    color = Color.White.copy(alpha = 0.10f),
                    shape = artworkShape
                )
        )
    }
}

@Composable
private fun rememberArtworkLanding(morphing: Boolean, animationsEnabled: Boolean): State<Float> =
    animateFloatAsState(
        targetValue = if (morphing) 0f else 1f,
        animationSpec = if (animationsEnabled && !morphing) {
            LevyraPlayerDesign.emphasizedTween(ArtworkLandingMs)
        } else {
            snap()
        },
        label = "player-artwork-hero-landing"
    )

@Composable
private fun LiveRadioLogoArtwork(track: Track, artworkUrl: String) {
    var failed by remember(artworkUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(track.accentStart).copy(alpha = 0.30f), Color(0xFF10242E), Color(0xFF070B10))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (artworkUrl.isBlank() || failed) {
            InstantArtworkPlaceholder(modifier = Modifier.fillMaxSize())
        } else {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                onError = { failed = true },
                modifier = Modifier
                    .fillMaxSize(LIVE_RADIO_LOGO_FRACTION)
                    .clip(RoundedCornerShape(LevyraPlayerDesign.CornerMd))
            )
        }
    }
}

private const val LIVE_RADIO_LOGO_FRACTION = 0.6f
