package com.luc4n3x.levyra.ui.iconstudio

import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.R
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.domain.LevyraAppIconFamily
import com.luc4n3x.levyra.launcher.LauncherIconSwitcher
import com.luc4n3x.levyra.ui.components.LevyraStudioTopBar
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.i18n.IconStudioCopy
import com.luc4n3x.levyra.ui.i18n.IconStudioText
import com.luc4n3x.levyra.ui.theme.LevyraInk
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val StageShape = RoundedCornerShape(32.dp)
private val WallpaperShape = RoundedCornerShape(24.dp)
private val TileShape = RoundedCornerShape(24.dp)
private val NoteShape = RoundedCornerShape(24.dp)
private val TileMinWidth = 88.dp
private val TileGap = 10.dp
private val ScreenGutter = 16.dp
private val DarkWallpaper = listOf(Color(0xFF262633), Color(0xFF0C0C12))
private val LightWallpaper = listOf(Color(0xFFF6F4FA), Color(0xFFDAD6E6))

@Composable
internal fun IconStudioScreen(copy: IconStudioCopy, viewModel: IconStudioViewModel, onExit: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    IconStudioContent(copy = copy, state = state, onPreview = viewModel::preview, onApply = viewModel::apply, onExit = onExit)
}

@Composable
private fun IconStudioContent(
    copy: IconStudioCopy,
    state: IconStudioUiState,
    onPreview: (LevyraAppIcon) -> Unit,
    onApply: () -> Unit,
    onExit: () -> Unit
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LevyraInk)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
        LevyraStudioTopBar(
            title = copy[IconStudioText.Title],
            onBack = onExit,
            backDescription = copy[IconStudioText.Back],
            modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)
        )
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = ((maxWidth - ScreenGutter * 2 + TileGap) / (TileMinWidth + TileGap)).toInt().coerceIn(3, 6)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = ScreenGutter, end = ScreenGutter, top = 4.dp, bottom = bottomInset + 32.dp),
                verticalArrangement = Arrangement.spacedBy(TileGap)
            ) {
                item(key = "intro", contentType = "intro") {
                    Text(
                        text = copy[IconStudioText.Intro],
                        style = MaterialTheme.typography.bodyLarge,
                        color = LevyraMuted,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
                    )
                }
                item(key = "stage", contentType = "stage") {
                    IconStage(copy = copy, state = state, onApply = onApply)
                }
                LevyraAppIconFamily.entries.forEach { family ->
                    item(key = "header-${family.name}", contentType = "header") {
                        FamilyHeader(title = copy.family(family), hint = copy.familyHint(family))
                    }
                    val rows = LevyraAppIcon.entries.filter { it.family == family }.chunked(columns)
                    items(rows, key = { row -> "row-${row.first().id}" }, contentType = { "tiles" }) { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(TileGap),
                            modifier = Modifier.selectableGroup()
                        ) {
                            row.forEach { icon ->
                                IconTile(
                                    icon = icon,
                                    name = copy.name(icon),
                                    selected = icon == state.preview,
                                    inUse = icon == state.current,
                                    selectedLabel = copy[IconStudioText.Selected],
                                    inUseLabel = copy[IconStudioText.InUse],
                                    onClick = { onPreview(icon) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                }
                item(key = "note", contentType = "note") {
                    LauncherNote(copy)
                }
            }
        }
    }
}

@Composable
private fun IconStage(copy: IconStudioCopy, state: IconStudioUiState, onApply: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val preview = state.preview
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StageShape)
            .background(scheme.surfaceContainerHigh)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), StageShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeScreenMock(icon = preview, colors = DarkWallpaper, labelColor = Color.White, modifier = Modifier.weight(1f))
            HomeScreenMock(icon = preview, colors = LightWallpaper, labelColor = Color(0xFF1B1B22), modifier = Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preview?.let(copy::name).orEmpty(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = LevyraText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        preview?.family?.let(copy::family),
                        when {
                            preview == null -> null
                            preview == state.current -> copy[IconStudioText.InUse]
                            else -> copy[IconStudioText.Preview]
                        }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LevyraMuted
                )
            }
            ApplyButton(copy = copy, state = state, onApply = onApply)
        }
        state.outcome?.let { outcome ->
            Text(
                text = copy[if (outcome == IconStudioOutcome.Applied) IconStudioText.Applied else IconStudioText.Failed],
                style = MaterialTheme.typography.bodyMedium,
                color = if (outcome == IconStudioOutcome.Applied) scheme.primary else scheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun ApplyButton(copy: IconStudioCopy, state: IconStudioUiState, onApply: () -> Unit) {
    val inUse = state.preview != null && state.preview == state.current
    Button(
        onClick = onApply,
        enabled = state.canApply,
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        when {
            state.applying -> {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(copy[IconStudioText.Applying])
            }
            inUse -> {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(copy[IconStudioText.InUse])
            }
            else -> Text(copy[IconStudioText.Apply])
        }
    }
}

@Composable
private fun HomeScreenMock(icon: LevyraAppIcon?, colors: List<Color>, labelColor: Color, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .aspectRatio(1.1f)
            .clip(WallpaperShape)
            .background(Brush.verticalGradient(colors))
            .padding(12.dp)
    ) {
        Crossfade(targetState = icon, label = "icon-studio-stage") { shown ->
            if (shown != null) LauncherIconArt(icon = shown, size = 64.dp) else Spacer(modifier = Modifier.size(64.dp))
        }
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun IconTile(
    icon: LevyraAppIcon,
    name: String,
    selected: Boolean,
    inUse: Boolean,
    selectedLabel: String,
    inUseLabel: String,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        label = "icon-studio-tile"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(TileShape)
            .background(background)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
                shape = TileShape
            )
            .levyraPressable(onClick = onClick, role = Role.RadioButton, onClickLabel = name)
            .semantics {
                this.selected = selected
                listOfNotNull(selectedLabel.takeIf { selected }, inUseLabel.takeIf { inUse })
                    .takeIf { it.isNotEmpty() }
                    ?.let { stateDescription = it.joinToString(", ") }
            }
            .padding(horizontal = 6.dp, vertical = 12.dp)
    ) {
        Box {
            LauncherIconArt(icon = icon, size = 56.dp)
            if (inUse) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-4).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(scheme.primary)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(15.dp))
                }
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
            color = if (selected) scheme.onSecondaryContainer else LevyraText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LauncherIconArt(icon: LevyraAppIcon, size: Dp) {
    val context = LocalContext.current
    val drawable by produceState<Drawable?>(initialValue = null, icon) {
        value = withContext(Dispatchers.IO) { ContextCompat.getDrawable(context, LauncherIconSwitcher.iconRes(icon)) }
    }
    Canvas(modifier = Modifier.size(size)) {
        val art = drawable ?: return@Canvas
        art.setBounds(0, 0, this.size.width.roundToInt(), this.size.height.roundToInt())
        drawIntoCanvas { canvas -> art.draw(canvas.nativeCanvas) }
    }
}

@Composable
private fun FamilyHeader(title: String, hint: String) {
    Column(modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Text(text = hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LauncherNote(copy: IconStudioCopy) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(NoteShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp)
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = LevyraMuted, modifier = Modifier.size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(copy[IconStudioText.LauncherNote], style = MaterialTheme.typography.bodyMedium, color = LevyraText)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text(copy[IconStudioText.ThemedNote], style = MaterialTheme.typography.bodyMedium, color = LevyraMuted)
            }
        }
    }
}
