package com.luc4n3x.levyra.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.luc4n3x.levyra.ui.components.levyraSliderFocus
import com.luc4n3x.levyra.ui.glassBackdropSource
import com.luc4n3x.levyra.ui.glassSurface
import com.luc4n3x.levyra.ui.rememberGlassBackdropState
import com.luc4n3x.levyra.ui.rememberGlassBlurAllowed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.ui.LevyraGlassLook
import com.luc4n3x.levyra.ui.LevyraGlassStyle
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.luc4n3x.levyra.ui.components.levyraUtilityColors
import com.luc4n3x.levyra.ui.i18n.GlassStudioCopy
import kotlin.math.roundToInt

private val GlassTileGap = 3.dp
private val GlassTileOuterCorner = 28.dp
private val GlassTileInnerCorner = 8.dp
private val GlassTileFirstShape = RoundedCornerShape(
    topStart = GlassTileOuterCorner,
    topEnd = GlassTileOuterCorner,
    bottomStart = GlassTileInnerCorner,
    bottomEnd = GlassTileInnerCorner
)
private val GlassTileMiddleShape = RoundedCornerShape(GlassTileInnerCorner)
private val GlassTileLastShape = RoundedCornerShape(
    topStart = GlassTileInnerCorner,
    topEnd = GlassTileInnerCorner,
    bottomStart = GlassTileOuterCorner,
    bottomEnd = GlassTileOuterCorner
)
private val GlassSliderTrackHeight = 16.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ThemeStudioGlassSection(
    copy: GlassStudioCopy,
    enabled: Boolean,
    style: LevyraGlassStyle,
    onStyleChange: (LevyraGlassStyle) -> Unit,
    look: Int,
    onLookChange: (Int) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(LevyraPlayerDesign.SpaceMd)) {
        com.luc4n3x.levyra.ui.components.LevyraStudioSectionHeader(title = copy.title, subtitle = copy.subtitle) {
            FilledTonalButton(
                onClick = onReset,
                enabled = enabled && (style != LevyraGlassStyle() || look != LevyraGlassLook.DEFAULT),
                shapes = ButtonDefaults.shapes()
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.reset, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(GlassTileGap)) {
            GlassLookTile(
                copy = copy,
                stored = look,
                enabled = enabled,
                shape = GlassTileFirstShape,
                onCommit = onLookChange
            )
            GlassLevelTile(
                label = copy.blur,
                icon = Icons.Rounded.BlurOn,
                value = style.blur,
                enabled = enabled,
                shape = GlassTileMiddleShape
            ) { onStyleChange(style.copy(blur = it)) }
            GlassLevelTile(
                label = copy.transparency,
                icon = Icons.Rounded.Opacity,
                value = style.transparency,
                enabled = enabled,
                shape = GlassTileMiddleShape
            ) { onStyleChange(style.copy(transparency = it)) }
            GlassLevelTile(
                label = copy.tint,
                icon = Icons.Rounded.InvertColors,
                value = style.tint,
                enabled = enabled,
                shape = GlassTileMiddleShape
            ) { onStyleChange(style.copy(tint = it)) }
            GlassRefractionTile(
                title = copy.refraction,
                subtitle = copy.refractionSubtitle,
                checked = style.refraction,
                enabled = enabled,
                onCheckedChange = { onStyleChange(style.copy(refraction = it)) }
            )
        }
        Text(
            if (enabled) copy.performanceNote else copy.disabledNote,
            color = LevyraMuted,
            fontSize = 12.sp,
            lineHeight = LevyraTypeRhythm.lineHeight(12f),
            modifier = Modifier.padding(horizontal = LevyraPlayerDesign.SpaceXs)
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun GlassTileIcon(icon: ImageVector, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val tone = levyraUtilityColors(LevyraUtilitySeed)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(if (enabled) tone.softContainer else scheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tone.accent else scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassLevelTile(
    label: String,
    icon: ImageVector,
    value: Int,
    enabled: Boolean,
    shape: Shape,
    onCommit: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tone = levyraUtilityColors(LevyraUtilitySeed)
    val sliderColors = SliderDefaults.colors(
        thumbColor = tone.accent,
        activeTrackColor = tone.accent,
        inactiveTrackColor = tone.softContainer,
        activeTickColor = tone.onAccent,
        inactiveTickColor = tone.accent
    )
    var draft by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val percent = "${draft.roundToInt()}%"
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassTileIcon(icon = icon, enabled = enabled)
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = if (enabled) tone.softContainer else scheme.surfaceContainerHighest,
                    contentColor = if (enabled) tone.accent else scheme.onSurfaceVariant
                ) {
                    Text(
                        percent,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            val sliderState = remember { SliderState(draft, 0, 0f..100f) }
            sliderState.value = draft
            Slider(
                state = sliderState,
                onValueChange = { draft = it },
                onValueChangeFinished = {
                    val committed = draft.roundToInt().coerceIn(0, 100)
                    if (committed != value) onCommit(committed)
                },
                enabled = enabled,
                interactionSource = interactionSource,
                thumb = {
                    SliderDefaults.Thumb(interactionSource = interactionSource, colors = sliderColors, enabled = enabled)
                },
                track = { sliderState: SliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        colors = sliderColors,
                        enabled = enabled,
                        modifier = Modifier.height(GlassSliderTrackHeight)
                    )
                },
                modifier = Modifier.levyraSliderFocus().semantics {
                    contentDescription = label
                    stateDescription = percent
                }
            )
        }
    }
}

@Composable
private fun GlassRefractionTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = GlassTileLastShape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassTileIcon(icon = Icons.Rounded.AutoAwesome, enabled = enabled)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = levyraUtilityColors(LevyraUtilitySeed).accent,
                    checkedThumbColor = levyraUtilityColors(LevyraUtilitySeed).onAccent,
                    checkedIconColor = levyraUtilityColors(LevyraUtilitySeed).accent
                ),
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassLookTile(
    copy: GlassStudioCopy,
    stored: Int,
    enabled: Boolean,
    shape: Shape,
    onCommit: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tone = levyraUtilityColors(LevyraUtilitySeed)
    val sliderColors = SliderDefaults.colors(
        thumbColor = tone.accent,
        activeTrackColor = tone.accent,
        inactiveTrackColor = tone.softContainer
    )
    var draft by remember(stored) { mutableFloatStateOf(stored.toFloat()) }
    DisposableEffect(Unit) {
        onDispose { LevyraGlassLook.preview(LevyraGlassLook.committed) }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val positionLabel = "${draft.roundToInt()}%"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassTileIcon(icon = Icons.Rounded.Gradient, enabled = enabled)
                Text(
                    copy.look,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
            }
            GlassLookPreview(enabled = enabled)
            val sliderState = remember { SliderState(draft, 0, 0f..100f) }
            sliderState.value = draft
            Slider(
                state = sliderState,
                onValueChange = { raw ->
                    val snapped = if (kotlin.math.abs(raw - LevyraGlassLook.DEFAULT) < GlassLookSnap) LevyraGlassLook.DEFAULT.toFloat() else raw
                    draft = snapped
                    LevyraGlassLook.preview(snapped.roundToInt())
                },
                onValueChangeFinished = {
                    val committed = draft.roundToInt().coerceIn(0, 100)
                    if (committed != stored) onCommit(committed)
                },
                enabled = enabled,
                interactionSource = interactionSource,
                thumb = {
                    SliderDefaults.Thumb(interactionSource = interactionSource, colors = sliderColors, enabled = enabled)
                },
                track = { trackState: SliderState ->
                    SliderDefaults.Track(
                        sliderState = trackState,
                        colors = sliderColors,
                        enabled = enabled,
                        modifier = Modifier.height(GlassSliderTrackHeight)
                    )
                },
                modifier = Modifier.levyraSliderFocus().semantics {
                    contentDescription = copy.look
                    stateDescription = positionLabel
                }
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(copy.lookClear, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Text(copy.lookTinted, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GlassLookPreview(enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val tone = levyraUtilityColors(LevyraUtilitySeed)
    val glass = rememberGlassBackdropState(enabled && rememberGlassBlurAllowed())
    val pattern = remember(tone.accent, scheme.tertiary, scheme.primary) {
        listOf(tone.accent, scheme.tertiary, scheme.primary, tone.accent.copy(alpha = 0.6f))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(GlassLookPreviewHeight)
            .clip(RoundedCornerShape(GlassTileInnerCorner * 2))
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .glassBackdropSource(glass)
                .drawBehind {
                    drawRect(Brush.linearGradient(pattern))
                    val stripe = size.width / GlassLookStripes
                    for (index in 0 until GlassLookStripes step 2) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.28f),
                            topLeft = Offset(index * stripe, 0f),
                            size = Size(stripe, size.height)
                        )
                    }
                }
        )
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .glassSurface(
                    state = glass,
                    shape = CircleShape,
                    tint = scheme.surface.copy(alpha = 0.22f),
                    fallbackColor = scheme.surfaceContainerHighest.copy(alpha = 0.92f),
                    borderColor = Color.White.copy(alpha = 0.32f),
                    blurRadius = 24.dp,
                    highlightAlpha = 0.07f,
                    refraction = true,
                    followsLook = true
                )
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
        }
    }
}

private const val GlassLookSnap = 3f
private const val GlassLookStripes = 12
private val GlassLookPreviewHeight = 72.dp
