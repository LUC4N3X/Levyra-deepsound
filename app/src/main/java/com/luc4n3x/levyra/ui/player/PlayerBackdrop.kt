package com.luc4n3x.levyra.ui.player

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.domain.PlayerBackgroundMode
import com.luc4n3x.levyra.ui.PlayerAmbience
import com.luc4n3x.levyra.ui.createPlayerAmbientColorMatrix
import com.luc4n3x.levyra.ui.createPlayerTintedMistMatrix
import com.luc4n3x.levyra.ui.theme.LevyraPlayerDesign
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val MistDecodePx = 96
private const val LegacyMistDecodePx = 512
private const val HardwareBlurMinSdk = 31

internal fun mistDecodePxForApi(sdkInt: Int): Int =
    if (sdkInt >= HardwareBlurMinSdk) MistDecodePx else LegacyMistDecodePx
private const val MistScale = 1.32f
private const val MistAlphaPlaying = 0.64f
private const val MistAlphaPaused = 0.48f
private const val BackdropColorMillis = 900
private const val AuroraDriftMillis = 24_000
private const val MistFadeInMillis = 480
private const val MistFadeOutMillis = 320
private val DarkBackdropTop = Color(0xFF15161C)
private val DarkBackdropMiddle = Color(0xFF0C0D11)
private val DarkBackdropBottom = Color(0xFF050608)
private val DarkBackdropBrush = Brush.verticalGradient(listOf(DarkBackdropTop, DarkBackdropMiddle, DarkBackdropBottom))
private val AuroraScrimBrush = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.10f),
    0.55f to Color.Black.copy(alpha = 0.22f),
    1f to Color.Black.copy(alpha = 0.62f)
)
private val DuotoneHighlightColors = listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0f))

@Composable
internal fun PlayerBackdrop(
    mode: PlayerBackgroundMode,
    artworkUrl: String,
    ambience: PlayerAmbience,
    isPlaying: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
    fixedColors: Boolean = false,
    focusY: Float = 0.34f,
    reactiveAura: ReactiveAuraStyle = ReactiveAuraStyle.Default,
    motionSuspended: Boolean = false
) {
    if (LocalAppleMusicPlayerPalette.current != null) {
        Box(modifier.background(Color.Black))
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsPrism) {
        com.luc4n3x.levyra.ui.theme.PrismPlayerAtmosphere(modifier)
        return
    }
    if (com.luc4n3x.levyra.ui.theme.LevyraIsNocturne) {
        Box(modifier.background(Color.Black))
        return
    }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val motionAllowed = !motionSuspended && lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val effectiveAnimations = animationsEnabled && motionAllowed
    val colorSpec = LevyraPlayerDesign.motion(
        animationsEnabled,
        tween<Color>(BackdropColorMillis, easing = LevyraPlayerDesign.Decelerate)
    )
    val primary = animateColorAsState(ambience.primary, colorSpec, label = "player-backdrop-primary")
    val secondary = animateColorAsState(ambience.secondary, colorSpec, label = "player-backdrop-secondary")
    val glowStrength = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.7f,
        animationSpec = LevyraPlayerDesign.motion(animationsEnabled, LevyraPlayerDesign.emphasizedTween(600)),
        label = "player-backdrop-glow"
    )

    when (mode) {
        PlayerBackgroundMode.PureBlack -> {
            Box(
                modifier = modifier
                    .background(Color.Black)
                    .drawBehind {
                        drawAmbientGlow(primary.value, 0.16f * glowStrength.value, focusY, 0.62f)
                    }
            )
        }
        PlayerBackgroundMode.Dark -> {
            Box(
                modifier = modifier
                    .background(DarkBackdropBrush)
                    .drawBehind {
                        drawAmbientGlow(primary.value, 0.14f * glowStrength.value, focusY, 0.72f)
                    }
            )
        }
        PlayerBackgroundMode.Blur -> {
            Box(modifier = modifier.background(Color.Black)) {
                PlayerArtworkMist(
                    artworkUrl = artworkUrl,
                    colorFilter = null,
                    isPlaying = isPlaying,
                    animationsEnabled = animationsEnabled
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind { drawLegibilityScrim(Color.Black, 0.62f) }
                )
            }
        }
        PlayerBackgroundMode.Aurora -> {
            val base = animateColorAsState(ambience.base, colorSpec, label = "player-backdrop-aurora-base")
            val drifting = isPlaying && effectiveAnimations && LocalLevyraVisualCapabilities.current.decorativeMotion
            val drift = if (drifting) {
                rememberInfiniteTransition(label = "player-backdrop-aurora").animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(AuroraDriftMillis, easing = LinearEasing), RepeatMode.Restart),
                    label = "player-backdrop-aurora-phase"
                )
            } else {
                null
            }
            val palette = remember { Array(4) { Color.Unspecified } }
            val lastColors = remember { Array(2) { Color.Unspecified } }
            Box(
                modifier = modifier.drawBehind {
                    val p = primary.value
                    val s = secondary.value
                    if (lastColors[0] != p || lastColors[1] != s) {
                        val c0 = vividBackdropColor(p)
                        palette[0] = c0
                        palette[1] = vividBackdropColor(p, 48f)
                        palette[2] = vividBackdropColor(s, -56f)
                        palette[3] = c0
                        lastColors[0] = p
                        lastColors[1] = s
                    }
                    drawAuroraBackdrop(
                        base = base.value,
                        palette = palette,
                        phase = drift?.value ?: 0f
                    )
                }
            )
        }
        PlayerBackgroundMode.Gradient -> {
            val base = animateColorAsState(ambience.base, colorSpec, label = "player-backdrop-gradient-base")
            Box(
                modifier = modifier.drawBehind {
                    drawDuotoneBackdrop(
                        base = base.value,
                        first = vividBackdropColor(primary.value),
                        second = vividBackdropColor(secondary.value)
                    )
                }
            )
        }
        PlayerBackgroundMode.Dynamic -> {
            val base = animateColorAsState(ambience.base, colorSpec, label = "player-backdrop-base")
            val ambientColorFilter = if (fixedColors) {
                val tint = ambience.primary
                remember(tint) { ColorFilter.colorMatrix(createPlayerTintedMistMatrix(tint)) }
            } else {
                remember { ColorFilter.colorMatrix(createPlayerAmbientColorMatrix()) }
            }
            Box(modifier = modifier.drawBehind { drawRect(base.value) }) {
                PlayerArtworkMist(
                    artworkUrl = artworkUrl,
                    colorFilter = ambientColorFilter,
                    isPlaying = isPlaying,
                    animationsEnabled = animationsEnabled
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind { drawAura(primary, secondary, base, glowStrength.value, focusY) }
                )
            }
        }
        PlayerBackgroundMode.ReactiveAura -> {
            val base = animateColorAsState(ambience.base, colorSpec, label = "player-backdrop-aura-base")
            ReactiveAuraBackdrop(
                primary = primary,
                secondary = secondary,
                base = base,
                isPlaying = isPlaying,
                animationsEnabled = effectiveAnimations,
                style = reactiveAura,
                focusY = focusY,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun PlayerArtworkMist(
    artworkUrl: String,
    colorFilter: ColorFilter?,
    isPlaying: Boolean,
    animationsEnabled: Boolean
) {
    if (artworkUrl.isBlank()) return
    val context = LocalContext.current
    val mistDecodePx = mistDecodePxForApi(Build.VERSION.SDK_INT)
    val mistAlpha by animateFloatAsState(
        targetValue = if (isPlaying) MistAlphaPlaying else MistAlphaPaused,
        animationSpec = LevyraPlayerDesign.motion(animationsEnabled, LevyraPlayerDesign.emphasizedTween(600)),
        label = "player-backdrop-mist-alpha"
    )
    AnimatedContent(
        targetState = artworkUrl,
        transitionSpec = {
            if (animationsEnabled) {
                fadeIn(tween(MistFadeInMillis, easing = LevyraPlayerDesign.Decelerate)) togetherWith
                    fadeOut(tween(MistFadeOutMillis, easing = LevyraPlayerDesign.Standard))
            } else {
                EnterTransition.None togetherWith ExitTransition.None
            }
        },
        label = "player-backdrop-mist"
    ) { url ->
        val request = remember(context, url, mistDecodePx) {
            ImageRequest.Builder(context)
                .data(LevyraArtworkCache.large(url))
                .size(mistDecodePx, mistDecodePx)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            filterQuality = FilterQuality.High,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = MistScale
                    scaleY = MistScale
                    alpha = mistAlpha
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .blur(48.dp)
        )
    }
}

private fun DrawScope.drawAmbientGlow(color: Color, alpha: Float, focusY: Float, reach: Float) {
    if (alpha <= 0f) return
    drawRect(
        Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), color.copy(alpha = 0f)),
            center = Offset(size.width * 0.5f, size.height * focusY),
            radius = size.maxDimension * reach
        )
    )
}

private fun DrawScope.drawLegibilityScrim(ink: Color, strength: Float) {
    drawRect(
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to ink.copy(alpha = strength * 0.78f),
                0.16f to ink.copy(alpha = strength * 0.34f),
                0.48f to ink.copy(alpha = strength * 0.30f),
                0.70f to ink.copy(alpha = strength * 0.72f),
                1.00f to ink.copy(alpha = (strength * 1.3f).coerceAtMost(1f))
            )
        )
    )
}

private fun DrawScope.drawAura(
    primary: State<Color>,
    secondary: State<Color>,
    base: State<Color>,
    strength: Float,
    focusY: Float
) {
    val lead = primary.value
    val trail = secondary.value
    drawAmbientGlow(lead, 0.30f * strength, focusY, 0.68f)
    drawRect(
        Brush.radialGradient(
            colors = listOf(trail.copy(alpha = 0.22f * strength), trail.copy(alpha = 0f)),
            center = Offset(size.width * 0.08f, size.height * 0.86f),
            radius = size.maxDimension * 0.58f
        )
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(lead.copy(alpha = 0.12f * strength), lead.copy(alpha = 0f)),
            center = Offset(size.width * 0.96f, size.height * 0.58f),
            radius = size.maxDimension * 0.46f
        )
    )
    drawRect(
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to base.value.copy(alpha = 0.70f),
                0.14f to base.value.copy(alpha = 0f),
                0.50f to Color.Transparent,
                0.72f to Color.Black.copy(alpha = 0.40f),
                1.00f to Color.Black.copy(alpha = 0.86f)
            )
        )
    )
}

private fun DrawScope.drawAuroraBackdrop(base: Color, palette: Array<Color>, phase: Float) {
    drawRect(lerp(base, Color.Black, 0.35f))
    val angle = phase * 2f * PI.toFloat()
    val radius = size.maxDimension * 0.52f
    drawAuroraLobe(palette[0], Offset(size.width * (0.15f + 0.22f * cos(angle)), size.height * (0.12f + 0.12f * sin(angle))), radius)
    drawAuroraLobe(palette[1], Offset(size.width * (0.88f + 0.12f * cos(angle + 2.1f)), size.height * (0.30f + 0.16f * sin(angle + 2.1f))), radius)
    drawAuroraLobe(palette[2], Offset(size.width * (0.30f + 0.24f * cos(angle + 4.2f)), size.height * (0.62f + 0.10f * sin(angle + 4.2f))), radius)
    drawAuroraLobe(palette[3], Offset(size.width * (0.80f + 0.14f * sin(angle + 1.3f)), size.height * (0.86f + 0.08f * cos(angle + 1.3f))), radius)
    drawRect(AuroraScrimBrush)
}

private fun DrawScope.drawAuroraLobe(color: Color, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.9f), color.copy(alpha = 0.35f), color.copy(alpha = 0f)),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawDuotoneBackdrop(base: Color, first: Color, second: Color) {
    drawRect(
        Brush.linearGradient(
            colors = listOf(first, lerp(first, second, 0.5f), second),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = DuotoneHighlightColors,
            center = Offset(size.width * 0.2f, size.height * 0.08f),
            radius = size.maxDimension * 0.5f
        ),
        radius = size.maxDimension * 0.5f,
        center = Offset(size.width * 0.2f, size.height * 0.08f)
    )
    drawRect(
        Brush.verticalGradient(
            0f to lerp(base, Color.Black, 0.2f).copy(alpha = 0f),
            0.5f to lerp(base, Color.Black, 0.2f).copy(alpha = 0.35f),
            1f to lerp(base, Color.Black, 0.5f).copy(alpha = 0.92f)
        )
    )
}

private fun vividBackdropColor(color: Color, hueShift: Float = 0f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[0] = (hsv[0] + hueShift + 360f) % 360f
    hsv[1] = (hsv[1] * 1.8f).coerceIn(0.45f, 0.9f)
    hsv[2] = hsv[2].coerceIn(0.42f, 0.72f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
