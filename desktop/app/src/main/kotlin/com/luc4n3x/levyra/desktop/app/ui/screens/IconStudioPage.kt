package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.components.levyraAppIconPainter
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.domain.LevyraAppIconFamily
import com.luc4n3x.levyra.ui.i18n.IconStudioCopy
import com.luc4n3x.levyra.ui.i18n.IconStudioText
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.iconStudioCopy
import androidx.compose.material3.Icon

private val StageShape = RoundedCornerShape(28.dp)
private val WallpaperShape = RoundedCornerShape(20.dp)
private val TileShape = RoundedCornerShape(20.dp)
private val StageSideBySideMinWidth = 560.dp
private val DarkWallpaper = listOf(Color(0xFF262633), Color(0xFF0C0C12))
private val LightWallpaper = listOf(Color(0xFFF6F4FA), Color(0xFFDAD6E6))

internal fun iconStudioCopy(languageTag: String): IconStudioCopy = LevyraStrings.forCode(languageTag).iconStudioCopy

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IconStudioPage(languageTag: String, appName: String, selected: LevyraAppIcon, onApply: (LevyraAppIcon) -> Unit) {
    val copy = remember(languageTag) { iconStudioCopy(languageTag) }
    val note = remember(languageTag) { LevyraL10n.desktop(languageTag)["desktop_icon_studio_note"] }
    var preview by remember(selected) { mutableStateOf(selected) }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        Text(copy[IconStudioText.Intro], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconStage(copy = copy, appName = appName, note = note, preview = preview, selected = selected, onApply = { onApply(preview) })
        LevyraAppIconFamily.entries.forEach { family ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(
                        copy.family(family),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(copy.familyHint(family), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.selectableGroup()
                ) {
                    LevyraAppIcon.entries.filter { it.family == family }.forEach { icon ->
                        IconTile(
                            copy = copy,
                            icon = icon,
                            selected = icon == preview,
                            inUse = icon == selected,
                            onClick = { preview = icon }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IconStage(
    copy: IconStudioCopy,
    appName: String,
    note: String,
    preview: LevyraAppIcon,
    selected: LevyraAppIcon,
    onApply: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StageShape)
            .background(scheme.surfaceContainer.copy(alpha = 0.74f))
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), StageShape)
            .padding(20.dp)
    ) {
        if (maxWidth >= StageSideBySideMinWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                WallpaperMock(preview, appName, DarkWallpaper, Color.White, Modifier.size(width = 150.dp, height = 136.dp))
                WallpaperMock(preview, appName, LightWallpaper, Color(0xFF1B1B22), Modifier.size(width = 150.dp, height = 136.dp))
                StageControls(copy, note, preview, selected, onApply, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WallpaperMock(preview, appName, DarkWallpaper, Color.White, Modifier.weight(1f).height(136.dp))
                    WallpaperMock(preview, appName, LightWallpaper, Color(0xFF1B1B22), Modifier.weight(1f).height(136.dp))
                }
                StageControls(copy, note, preview, selected, onApply, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StageControls(
    copy: IconStudioCopy,
    note: String,
    preview: LevyraAppIcon,
    selected: LevyraAppIcon,
    onApply: () -> Unit,
    modifier: Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val inUse = preview == selected
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Text(
            copy.name(preview),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "${copy.family(preview.family)} · ${copy[if (inUse) IconStudioText.InUse else IconStudioText.Preview]}",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant
        )
        Button(onClick = onApply, enabled = !inUse, modifier = Modifier.heightIn(min = 40.dp)) {
            if (inUse) {
                Icon(OfflineIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(copy[if (inUse) IconStudioText.InUse else IconStudioText.Apply])
        }
        Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun WallpaperMock(icon: LevyraAppIcon, appName: String, colors: List<Color>, labelColor: Color, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(WallpaperShape)
            .background(Brush.verticalGradient(colors))
    ) {
        Image(levyraAppIconPainter(icon), contentDescription = null, modifier = Modifier.size(72.dp))
        Text(appName, style = MaterialTheme.typography.labelMedium, color = labelColor, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun IconTile(copy: IconStudioCopy, icon: LevyraAppIcon, selected: Boolean, inUse: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val states = listOfNotNull(copy[IconStudioText.Selected].takeIf { selected }, copy[IconStudioText.InUse].takeIf { inUse })
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(116.dp)
            .clip(TileShape)
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainer.copy(alpha = 0.74f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
                shape = TileShape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { if (states.isNotEmpty()) stateDescription = states.joinToString(", ") }
            .padding(vertical = 14.dp, horizontal = 8.dp)
    ) {
        Box {
            Image(levyraAppIconPainter(icon), contentDescription = null, modifier = Modifier.size(64.dp))
            if (inUse) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-4).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(scheme.primary)
                ) {
                    Icon(OfflineIcons.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(
            copy.name(icon),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
