package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons

@Composable
internal fun MediaHero(
    artworkUrl: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    details: @Composable ColumnScope.() -> Unit
) {
    val strings = LocalStrings.current
    val canvas = MaterialTheme.colorScheme.surfaceContainerLowest
    val request = rememberArtworkRequest(artworkUrl)
    BoxWithConstraints(modifier = modifier.fillMaxWidth().clipToBounds().background(canvas)) {
        val movableDetails = remember {
            movableContentOf<ColumnScope, @Composable ColumnScope.() -> Unit> { scope, content -> scope.content() }
        }
        val coverSize = (maxWidth * CoverShare).coerceIn(CoverMinSize, CoverMaxSize)
        if (request != null) {
            BlurredArtwork(
                request = request,
                radius = BackdropBlur,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = BackdropZoom
                        scaleY = BackdropZoom
                        alpha = BackdropAlpha
                    }
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    if (canvas.luminance() < 0.5f) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.30f),
                            0.35f to canvas.copy(alpha = 0.18f),
                            0.75f to canvas.copy(alpha = 0.62f),
                            1f to canvas
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to canvas.copy(alpha = 0.55f),
                            0.35f to canvas.copy(alpha = 0.72f),
                            0.75f to canvas.copy(alpha = 0.84f),
                            1f to canvas
                        )
                    }
                )
        )
        HeroIconButton(
            icon = LevyraIcons.ChevronLeft,
            label = strings.navBack,
            onClick = onBack,
            modifier = Modifier.padding(start = 20.dp, top = 20.dp),
            containerColor = canvas.copy(alpha = 0.5f),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
        val heroPadding = Modifier
            .fillMaxWidth()
            .padding(start = MediaGutter, end = MediaGutter, top = 84.dp, bottom = 28.dp)
        val cover = @Composable { size: Dp ->
            Artwork(
                url = artworkUrl,
                modifier = Modifier.size(size).shadow(28.dp, RoundedCornerShape(CoverCorner)),
                cornerRadius = CoverCorner,
                iconSize = 56.dp
            )
        }
        if (maxWidth < StackedHeroWidth) {
            Column(modifier = heroPadding, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                cover(coverSize.coerceAtMost(this@BoxWithConstraints.maxWidth - MediaGutter * 2))
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { movableDetails(this, details) }
            }
        } else {
            Row(
                modifier = heroPadding,
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                cover(coverSize)
                Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) { movableDetails(this, details) }
            }
        }
    }
}

@Composable
internal fun MediaHeroTitle(title: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold)
    Text(
        text = title,
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 26.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
        modifier = modifier.semantics { heading() }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HeroIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(pressedShape = RoundedCornerShape(14.dp)),
        modifier = modifier.size(48.dp),
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
    }
}

internal val MediaGutter = 28.dp
private val StackedHeroWidth = 720.dp
private val CoverMinSize = 184.dp
private val CoverMaxSize = 264.dp
private val CoverCorner = 20.dp
private val BackdropBlur = 90.dp
private const val CoverShare = 0.2f
private const val BackdropZoom = 1.25f
private const val BackdropAlpha = 0.85f
