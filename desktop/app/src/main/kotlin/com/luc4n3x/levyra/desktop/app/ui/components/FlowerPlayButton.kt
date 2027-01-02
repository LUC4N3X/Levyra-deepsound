package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraBrand

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FlowerPlayButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    enabled: Boolean = true,
    playing: Boolean = false,
    loading: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val bloom by animateFloatAsState(if (enabled && (hovered || playing)) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec())
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    val shape = remember(bloom) { MorphShape(FlowerMorph, bloom, bloom * BLOOM_DEGREES) }
    val content = if (enabled) LevyraBrand.onSoft else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (enabled) LevyraBrand.soft else MaterialTheme.colorScheme.surfaceContainerHighest)
            .hoverable(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = FlowerFocus, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(size * 0.31f), color = content, strokeWidth = 2.5.dp)
        } else {
            Icon(
                imageVector = if (playing) LevyraIcons.Pause else LevyraIcons.Play,
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(size * 0.36f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val FlowerMorph by lazy { Morph(MaterialShapes.Cookie9Sided.normalized(), MaterialShapes.Cookie12Sided.normalized()) }

internal class MorphShape(private val morph: Morph, private val progress: Float, private val degrees: Float) : Shape {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress.coerceIn(0f, 1f))
        path.transform(
            Matrix().apply {
                scale(size.width, size.height)
                translate(0.5f, 0.5f)
                rotateZ(degrees)
                translate(-0.5f, -0.5f)
            }
        )
        return Outline.Generic(path)
    }
}

private val FlowerFocus = LevyraShapedFocusIndication(MorphShape(FlowerMorph, 0f, 0f))
private const val BLOOM_DEGREES = 30f
private const val PRESSED_SCALE = 0.94f
