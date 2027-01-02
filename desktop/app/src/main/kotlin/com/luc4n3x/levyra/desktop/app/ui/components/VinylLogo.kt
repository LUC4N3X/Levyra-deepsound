package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun VinylLogo(size: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val spin by animateFloatAsState(if (hovered) 1f else 0f, MaterialTheme.motionScheme.slowSpatialSpec())
    val shape = remember(spin) { MorphShape(LogoMorph, spin, spin * SPIN_DEGREES) }
    Box(
        modifier
            .size(size)
            .hoverable(interaction)
            .clip(shape)
            .vinylDisc(scheme.surfaceContainerLowest, scheme.secondary)
            .border(1.dp, scheme.secondary.copy(alpha = 0.28f), shape)
    ) {
        Image(
            painter = levyraLogoPainter(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = MARK_SCALE
                scaleY = MARK_SCALE
                rotationZ = spin * SPIN_DEGREES
            }
        )
    }
}

private fun Modifier.vinylDisc(base: Color, tint: Color): Modifier = drawWithCache {
    val radius = size.minDimension / 2f
    val groove = Stroke(0.6.dp.toPx())
    val disc = lerp(base, tint, 0.07f)
    val sheen = Brush.sweepGradient(
        0f to Color.Transparent,
        0.08f to Color.White.copy(alpha = 0.16f),
        0.18f to Color.Transparent,
        0.58f to Color.Transparent,
        0.66f to Color.White.copy(alpha = 0.07f),
        0.74f to Color.Transparent,
        1f to Color.Transparent
    )
    onDrawWithContent {
        drawRect(disc)
        Grooves.forEachIndexed { index, share ->
            drawCircle(tint.copy(alpha = if (index % 2 == 0) 0.24f else 0.12f), radius * share, style = groove)
        }
        drawContent()
        drawCircle(sheen, radius)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val LogoMorph by lazy { Morph(MaterialShapes.Cookie12Sided.normalized(), MaterialShapes.Circle.normalized()) }
private val Grooves = floatArrayOf(0.86f, 0.78f, 0.70f, 0.62f)
private const val MARK_SCALE = 1.18f
private const val SPIN_DEGREES = 360f
