package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.animation.animateColorAsState
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraBrand
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.desktop.app.DesktopPlatform
import com.luc4n3x.levyra.desktop.app.WindowsCaption
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraMotion

private val TitleBarHeight = 40.dp
private val CaptionButtonWidth = 46.dp
private val CloseHover = Color(0xFFC42B1C)

@Composable
internal fun LevyraTitleBar(
    caption: WindowsCaption?,
    leadingInset: Dp,
    searchLabel: String,
    miniPlayerLabel: String?,
    miniPlayerActive: Boolean,
    maximized: Boolean,
    minimizeLabel: String,
    maximizeLabel: String,
    restoreLabel: String,
    closeLabel: String,
    onSearch: () -> Unit,
    onToggleMiniPlayer: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TitleBarHeight)
            .onGloballyPositioned { caption?.captionHeight = it.size.height }
            .drawBehind {
                drawRect(colors.surfaceContainerLowest)
                drawLine(
                    color = colors.onBackground.copy(alpha = 0.05f),
                    start = Offset(0f, 0.5f),
                    end = Offset(size.width, 0.5f),
                    strokeWidth = 1f
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.2f to LevyraBrand.cyan.copy(alpha = 0.35f),
                        0.5f to LevyraBrand.violet.copy(alpha = 0.4f),
                        0.8f to LevyraBrand.pink.copy(alpha = 0.3f),
                        1f to Color.Transparent
                    ),
                    start = Offset(0f, size.height - 0.5f),
                    end = Offset(size.width, size.height - 0.5f),
                    strokeWidth = 1f
                )
            }
    ) {
        Brand(modifier = Modifier.align(Alignment.CenterStart).padding(start = leadingInset))
        SearchPill(
            caption = caption,
            label = searchLabel,
            onClick = onSearch,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.34f).widthIn(max = 400.dp)
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (miniPlayerLabel != null) {
                MiniPlayerButton(caption, miniPlayerLabel, miniPlayerActive, colors.primary, onToggleMiniPlayer)
            }
            if (caption == null) {
                Spacer(Modifier.width(12.dp))
            } else {
                if (miniPlayerLabel != null) {
                    Box(
                        Modifier
                            .padding(horizontal = 10.dp)
                            .width(1.dp)
                            .height(18.dp)
                            .background(colors.outlineVariant)
                    )
                }
                CaptionButton(caption, "minimize", minimizeLabel, onMinimize) { color -> drawMinimize(color) }
                CaptionButton(caption, "maximize", if (maximized) restoreLabel else maximizeLabel, onToggleMaximize) { color ->
                    if (maximized) drawRestore(color) else drawMaximize(color)
                }
                CaptionButton(caption, "close", closeLabel, onClose, hoverColor = CloseHover) { color -> drawClose(color) }
            }
        }
    }
}

@Composable
private fun Brand(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painter = levyraMarkPainter(), contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy((-1).dp)) {
            Text(
                text = "LEVYRA",
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 15.sp),
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.6.sp,
                color = colors.onBackground.copy(alpha = 0.95f)
            )
            Text(
                text = "DEEPSOUND",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 10.sp),
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.2.sp,
                color = colors.onBackground.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun SearchPill(
    caption: WindowsCaption?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredOrFocusedAsState()
    val emphasis by animateFloatAsState(if (hovered) 1f else 0f, tween(220))
    val shape = RoundedCornerShape(10.dp)
    val edge = Brush.horizontalGradient(
        listOf(
            LevyraBrand.cyan.copy(alpha = 0.28f + 0.5f * emphasis),
            LevyraBrand.violet.copy(alpha = 0.28f + 0.5f * emphasis),
            LevyraBrand.pink.copy(alpha = 0.22f + 0.45f * emphasis)
        )
    )
    Row(
        modifier = modifier
            .captionControl(caption, "search")
            .height(30.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh.copy(alpha = 0.55f + 0.25f * emphasis))
            .border(1.dp, edge, shape)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = LevyraFocusIndication, role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = LevyraIcons.Search,
            contentDescription = null,
            tint = lerp(colors.onSurfaceVariant, colors.onBackground, emphasis),
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = lerp(colors.onSurfaceVariant, colors.onBackground, emphasis * 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Keycap(if (DesktopPlatform.isMac) "⌘" else "Ctrl")
        Spacer(Modifier.width(4.dp))
        Keycap("K")
    }
}

@Composable
private fun Keycap(label: String) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(5.dp)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
        fontWeight = FontWeight.SemiBold,
        color = colors.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(colors.onBackground.copy(alpha = 0.07f))
            .border(1.dp, colors.onBackground.copy(alpha = 0.12f), shape)
            .drawBehind {
                drawLine(
                    color = Color.Black.copy(alpha = 0.35f),
                    start = Offset(2.dp.toPx(), size.height - 0.5f),
                    end = Offset(size.width - 2.dp.toPx(), size.height - 0.5f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun MiniPlayerButton(
    caption: WindowsCaption?,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredOrFocusedAsState()
    val glyph = if (active) accent else colors.onBackground.copy(alpha = 0.86f)
    Box(
        modifier = Modifier
            .captionControl(caption, "mini-player")
            .size(width = 34.dp, height = 28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.onBackground.copy(alpha = if (hovered) LevyraMotion.SELECTED_ALPHA else 0f))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = LevyraFocusIndication, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(width = 14.dp, height = 11.dp)) { drawMiniPlayer(glyph) }
    }
}

@Composable
private fun CaptionButton(
    caption: WindowsCaption,
    key: String,
    label: String,
    onClick: () -> Unit,
    hoverColor: Color? = null,
    glyph: DrawScope.(Color) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredOrFocusedAsState()
    val background = when {
        !hovered -> Color.Transparent
        hoverColor != null -> hoverColor
        else -> colors.onBackground.copy(alpha = LevyraMotion.SELECTED_ALPHA)
    }
    val glyphColor = if (hovered && hoverColor != null) Color.White else colors.onBackground.copy(alpha = 0.86f)
    Box(
        modifier = Modifier
            .captionControl(caption, key)
            .width(CaptionButtonWidth)
            .fillMaxHeight()
            .background(background)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = LevyraFocusIndication, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(10.dp)) { glyph(glyphColor) }
    }
}

@Composable
private fun Modifier.captionControl(caption: WindowsCaption?, key: String): Modifier {
    if (caption == null) return this
    DisposableEffect(caption, key) {
        onDispose { caption.setControl(key, null) }
    }
    return onGloballyPositioned { caption.setControl(key, it.boundsInWindow()) }
}

private fun DrawScope.glyphStroke() = Stroke(width = 1.dp.toPx())

private fun DrawScope.drawMiniPlayer(color: Color) {
    val inset = 0.5.dp.toPx()
    drawRoundRect(
        color,
        Offset(inset, inset),
        Size(size.width - inset * 2, size.height - inset * 2),
        CornerRadius(2.dp.toPx()),
        style = glyphStroke()
    )
    val inner = Size(size.width * 0.46f, size.height * 0.46f)
    drawRoundRect(
        color,
        Offset(size.width - inner.width - 2.5.dp.toPx(), size.height - inner.height - 2.5.dp.toPx()),
        inner,
        CornerRadius(1.dp.toPx())
    )
}

private fun DrawScope.drawMinimize(color: Color) {
    val y = size.height / 2f
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
}

private fun DrawScope.drawMaximize(color: Color) {
    val inset = 0.5.dp.toPx()
    drawRect(color, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = glyphStroke())
}

private fun DrawScope.drawRestore(color: Color) {
    val offset = 2.dp.toPx()
    val inset = 0.5.dp.toPx()
    val box = size.width - offset - inset * 2
    drawRect(color, Offset(inset, offset + inset), Size(box, box), style = glyphStroke())
    drawLine(color, Offset(offset + inset, inset), Offset(size.width - inset, inset), 1.dp.toPx())
    drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset, box + inset), 1.dp.toPx())
}

private fun DrawScope.drawClose(color: Color) {
    drawLine(color, Offset.Zero, Offset(size.width, size.height), 1.dp.toPx())
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), 1.dp.toPx())
}
