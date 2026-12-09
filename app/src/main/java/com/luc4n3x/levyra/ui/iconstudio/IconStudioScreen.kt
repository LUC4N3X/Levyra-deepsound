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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.ui.components.LevyraStudioSectionHeader
import com.luc4n3x.levyra.ui.components.LevyraUtilityBackdrop
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.luc4n3x.levyra.ui.theme.LevyraIsPureBlack
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val StageShape = RoundedCornerShape(36.dp)
private val HeroShape = RoundedCornerShape(28.dp)
private val WallpaperShape = RoundedCornerShape(20.dp)
private val TileCorner = 20.dp
private val TileSelectedCorner = 32.dp
private val HeroHeight = 236.dp
private val HeroIconSize = 120.dp
private val HeroBackdropSize = 188.dp
private const val HeroTurnDegrees = 45f
private const val StageColorMillis = 420
private const val BackdropStrength = 1.4f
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
    val listState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize().background(LevyraInk)) {
        if (!LevyraIsPureBlack) {
            LevyraUtilityBackdrop(accent = LevyraUtilitySeed, strength = BackdropStrength, listState = listState)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    state = listState,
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
                            LevyraStudioSectionHeader(
                                title = copy.family(family),
                                subtitle = copy.familyHint(family),
                                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 2.dp)
                            )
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
}

@Composable
private fun IconStage(copy: IconStudioCopy, state: IconStudioUiState, onApply: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val preview = state.preview
    val accent by animateColorAsState(preview?.studioAccent() ?: scheme.primary, tween(StageColorMillis), label = "icon-studio-accent")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StageShape)
            .background(scheme.surfaceContainerHigh)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconHero(icon = preview, accent = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WallpaperPreview(icon = preview, colors = DarkWallpaper, labelColor = Color.White, modifier = Modifier.weight(1f))
            WallpaperPreview(icon = preview, colors = LightWallpaper, labelColor = Color(0xFF1B1B22), modifier = Modifier.weight(1f))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp)
        ) {
            Text(
                text = preview?.family?.let(copy::family).orEmpty().uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp),
                color = lerp(accent, Color.White, 0.35f),
                maxLines = 1
            )
            Text(
                text = preview?.let(copy::name).orEmpty(),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = LevyraText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            StageStatus(copy = copy, state = state)
        }
        ApplyButton(copy = copy, state = state, onApply = onApply)
        state.outcome?.let { outcome ->
            Text(
                text = copy[if (outcome == IconStudioOutcome.Applied) IconStudioText.Applied else IconStudioText.Failed],
                style = MaterialTheme.typography.bodyMedium,
                color = if (outcome == IconStudioOutcome.Applied) scheme.primary else scheme.error,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IconHero(icon: LevyraAppIcon?, accent: Color) {
    val turn = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(icon) }
    LaunchedEffect(icon) {
        val previous = shown
        shown = icon
        if (previous == null || icon == null || previous == icon) return@LaunchedEffect
        launch { turn.animateTo(turn.value + HeroTurnDegrees, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow)) }
        pop.snapTo(0.86f)
        pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }
    val backdrop = MaterialShapes.Cookie12Sided.toShape()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroHeight)
            .clip(HeroShape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.32f), accent.copy(alpha = 0.06f))))
    ) {
        Box(
            modifier = Modifier
                .size(HeroBackdropSize)
                .graphicsLayer { rotationZ = turn.value }
                .clip(backdrop)
                .background(accent.copy(alpha = 0.18f))
        )
        Box(modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
            Crossfade(targetState = icon, label = "icon-studio-hero") { current ->
                if (current != null) LauncherIconArt(icon = current, size = HeroIconSize) else Spacer(modifier = Modifier.size(HeroIconSize))
            }
        }
    }
}

@Composable
private fun StageStatus(copy: IconStudioCopy, state: IconStudioUiState) {
    val preview = state.preview ?: return
    val inUse = preview == state.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (inUse) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }
        Text(
            text = copy[if (inUse) IconStudioText.InUse else IconStudioText.Preview],
            style = MaterialTheme.typography.bodyMedium,
            color = if (inUse) MaterialTheme.colorScheme.primary else LevyraMuted
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ApplyButton(copy: IconStudioCopy, state: IconStudioUiState, onApply: () -> Unit) {
    val inUse = state.preview != null && state.preview == state.current
    Button(
        onClick = onApply,
        shapes = ButtonDefaults.shapes(),
        enabled = state.canApply,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        when {
            state.applying -> {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(10.dp))
                Text(copy[IconStudioText.Applying], style = MaterialTheme.typography.titleMedium)
            }
            inUse -> {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.size(10.dp))
                Text(copy[IconStudioText.InUse], style = MaterialTheme.typography.titleMedium)
            }
            else -> Text(copy[IconStudioText.Apply], style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun WallpaperPreview(icon: LevyraAppIcon?, colors: List<Color>, labelColor: Color, modifier: Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .clip(WallpaperShape)
            .background(Brush.linearGradient(colors))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Crossfade(targetState = icon, label = "icon-studio-wallpaper") { shown ->
            if (shown != null) LauncherIconArt(icon = shown, size = 40.dp) else Spacer(modifier = Modifier.size(40.dp))
        }
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelLarge,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    val accent = icon.studioAccent()
    val background by animateColorAsState(
        if (selected) lerp(scheme.surfaceContainerHigh, accent, 0.2f) else scheme.surfaceContainerHigh,
        label = "icon-studio-tile"
    )
    val corner by animateDpAsState(if (selected) TileSelectedCorner else TileCorner, spring(stiffness = Spring.StiffnessMediumLow), label = "icon-studio-corner")
    val iconScale by animateFloatAsState(if (selected) 1.08f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), label = "icon-studio-scale")
    val shape = RoundedCornerShape(corner)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) lerp(accent, Color.White, 0.3f) else scheme.outlineVariant.copy(alpha = 0.4f),
                shape = shape
            )
            .levyraPressable(onClick = onClick, role = Role.RadioButton, onClickLabel = name)
            .semantics {
                this.selected = selected
                listOfNotNull(selectedLabel.takeIf { selected }, inUseLabel.takeIf { inUse })
                    .takeIf { it.isNotEmpty() }
                    ?.let { stateDescription = it.joinToString(", ") }
            }
            .padding(horizontal = 6.dp, vertical = 14.dp)
    ) {
        Box(modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }) {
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
                        .border(2.dp, background, CircleShape)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
            color = if (selected) Color.White else LevyraText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun LevyraAppIcon.studioAccent(): Color =
    tint?.logoColors(darkSurface = true)?.let { (start, _) -> Color(start) } ?: when (this) {
        LevyraAppIcon.Midnight -> Color(0xFF0A8CF6)
        LevyraAppIcon.Daylight -> Color(0xFFB9A8FF)
        else -> Color(0xFF7A2BEF)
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
