package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.desktop.app.state.DiscoveryDeckState
import com.luc4n3x.levyra.desktop.app.state.DiscoveryFeedStatus
import com.luc4n3x.levyra.desktop.app.state.DiscoveryNoticeKind
import com.luc4n3x.levyra.desktop.app.state.DiscoveryPreviewStatus
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.CookieShape
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.ArtworkPalette
import com.luc4n3x.levyra.domain.ChartsCatalog
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.feature.discovery.BubbleLevel
import com.luc4n3x.levyra.feature.discovery.DiscoveryCard
import com.luc4n3x.levyra.feature.discovery.DiscoveryLens
import com.luc4n3x.levyra.feature.discovery.DiscoveryReasonKind
import com.luc4n3x.levyra.feature.discovery.DiscoveryRequest
import com.luc4n3x.levyra.ui.i18n.DiscoveryCopy
import com.luc4n3x.levyra.ui.i18n.SmartMusicCopy
import com.luc4n3x.levyra.ui.i18n.SmartMusicText
import com.luc4n3x.levyra.ui.i18n.discoveryCopy
import com.luc4n3x.levyra.ui.i18n.smartMusicCopy
import com.luc4n3x.levyra.viewmodel.playbackTitleKey
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun DiscoveryDeckScreen(
    deck: DiscoveryDeckState,
    savedThisWeek: Int,
    onBack: () -> Unit,
    onSwipe: (String, Boolean) -> Unit,
    onUndo: () -> Unit,
    onTogglePreview: () -> Unit,
    onPlayFull: () -> Unit,
    onOpenSaved: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLevel: (BubbleLevel) -> Unit,
    onLens: (DiscoveryLens) -> Unit,
    onLoadScenes: () -> Unit,
    onConsumeNotice: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val code = LocalStrings.current.languageCode
    val copy = remember(code) { discoveryCopy(code) }
    val music = remember(code) { smartMusicCopy(code) }
    val current = deck.current
    val focus = remember { FocusRequester() }
    var filtersOpen by remember { mutableStateOf(false) }
    val fling = remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val decide: (Boolean) -> Unit = { save ->
        val animated = fling.value
        val key = current?.key
        if (animated != null) animated(save) else if (key != null) onSwipe(key, save)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        modifier.fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when {
                    event.key == Key.Escape -> onBack()
                    event.key == Key.Z && event.isCtrlPressed || event.key == Key.Backspace -> if (deck.canUndo) onUndo()
                    current == null -> return@onKeyEvent false
                    event.key == Key.DirectionRight -> decide(true)
                    event.key == Key.DirectionLeft -> decide(false)
                    event.key == Key.Spacebar -> onTogglePreview()
                    event.key == Key.Enter -> onPlayFull()
                    else -> return@onKeyEvent false
                }
                true
            }
    ) {
        DiscoveryBackdrop(current)
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp)) {
            DiscoveryTopBar(copy, music, deck.canUndo, deck.request.lens != DiscoveryLens.Open, deck.refreshing, onBack, onUndo, onRefresh) { filtersOpen = true }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BubbleLevelSelector(deck.request.level, music, onLevel, Modifier.widthIn(max = 560.dp))
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    current != null -> DiscoveryStage(deck, current, copy, music, onSwipe, onPlayFull, fling)
                    deck.status == DiscoveryFeedStatus.Loading || deck.status == DiscoveryFeedStatus.Idle ->
                        DiscoveryStatePanel(copy.loading, null, null, loading = true)
                    deck.status == DiscoveryFeedStatus.Error -> DiscoveryStatePanel(copy.error, copy.retry, onRetry, loading = false)
                    else -> DiscoveryStatePanel(copy.empty, copy.refresh, onRefresh, loading = false)
                }
            }
            if (current != null) {
                DiscoveryControls(deck.previewStatusFor(current), copy, onTogglePreview, decide)
            }
            DiscoveryMixLine(savedThisWeek, copy, onOpenSaved)
        }
        DiscoveryNoticeHost(deck, copy, onOpenSaved, onConsumeNotice, Modifier.align(Alignment.TopCenter).padding(top = 84.dp))
    }
    if (filtersOpen) {
        DiscoveryFiltersDialog(deck.request, deck.scenes, music, copy.refresh, deck.refreshing, onLens, onLoadScenes, onRefresh) { filtersOpen = false }
    }
}

@Composable
private fun rememberDiscoveryTone(card: DiscoveryCard?): Color {
    val fallback = MaterialTheme.colorScheme.primary
    val url = card?.let(::discoveryArtworkUrl).orEmpty()
    val tone by produceState(fallback, url) {
        value = url.takeIf(String::isNotBlank)?.let { ArtworkPalette.accentFor(it) } ?: fallback
    }
    val animated by animateColorAsState(tone, tween(700))
    return animated
}

@Composable
private fun DiscoveryBackdrop(current: DiscoveryCard?) {
    val surface = MaterialTheme.colorScheme.surface
    val tone = rememberDiscoveryTone(current)
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to lerp(tone, surface, 0.42f),
                0.55f to lerp(tone, surface, 0.58f),
                1f to lerp(tone, surface, 0.9f)
            )
        )
    )
}

@Composable
private fun DiscoveryTopBar(
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    canUndo: Boolean,
    filtersActive: Boolean,
    refreshing: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRefresh: () -> Unit,
    onFilters: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val titleText = copy.title.trim()
    val firstLine = titleText.substringBefore(' ')
    val restLine = titleText.substringAfter(' ', "").trim()
    val titleStyle = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp, lineHeight = 40.sp)
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        GlassButton(LevyraIcons.ChevronLeft, copy.close, enabled = true, onClick = onBack)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(firstLine, style = titleStyle, color = colors.onSurface, maxLines = 1)
                if (restLine.isNotEmpty()) Text(restLine, style = titleStyle, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(copy.lead, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(LevyraIcons.Undo, copy.undo, enabled = canUndo, onClick = onUndo)
            if (refreshing) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.primary)
                }
            } else {
                GlassButton(LevyraIcons.Refresh, copy.refresh, enabled = true, onClick = onRefresh)
            }
            GlassButton(LevyraIcons.Tune, music[SmartMusicText.BubbleExplore], enabled = true, active = filtersActive, onClick = onFilters)
        }
    }
}

@Composable
private fun GlassButton(icon: ImageVector, label: String, enabled: Boolean, active: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = if (active) colors.primary else colors.surfaceContainerHigh.copy(alpha = 0.7f)
    val content = if (active) colors.onPrimary else colors.onSurface
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(container)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = content.copy(alpha = if (enabled) 1f else 0.38f), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun BubbleLevelSelector(selected: BubbleLevel, music: SmartMusicCopy, onLevel: (BubbleLevel) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.08f)).padding(4.dp).selectableGroup()
    ) {
        BubbleLevel.entries.forEach { level ->
            val checked = level == selected
            val container by animateColorAsState(if (checked) colors.primary else Color.Transparent, spring(stiffness = Spring.StiffnessMediumLow))
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(container)
                    .selectable(selected = checked, role = Role.RadioButton) { if (!checked) onLevel(level) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    music[bubbleLevelName(level)],
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium),
                    color = if (checked) colors.onPrimary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun bubbleLevelName(level: BubbleLevel): SmartMusicText = when (level) {
    BubbleLevel.Near -> SmartMusicText.BubbleNear
    BubbleLevel.Adventurous -> SmartMusicText.BubbleAdventurous
    BubbleLevel.OutOfOrbit -> SmartMusicText.BubbleOut
}

@Composable
private fun DiscoveryStage(
    deck: DiscoveryDeckState,
    current: DiscoveryCard,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    onSwipe: (String, Boolean) -> Unit,
    onPlayFull: () -> Unit,
    fling: MutableState<((Boolean) -> Unit)?>
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val artSide = minOf(maxWidth * 0.8f, maxHeight - CardPanel - CardPeek * 3, MaxArtSide).coerceAtLeast(120.dp)
        val threshold = with(LocalDensity.current) { (artSide * 0.6f).toPx() }
        val offset = remember(current.key) { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val key = current.key
        val flingOut: (Boolean) -> Unit = { save ->
            scope.launch {
                offset.animateTo(if (save) threshold * 3f else -threshold * 3f, tween(220))
                onSwipe(key, save)
            }
        }
        LaunchedEffect(key) { fling.value = flingOut }
        val progress = (abs(offset.value) / threshold).coerceIn(0f, 1f)
        val stack = deck.upcoming.take(2)
        stack.asReversed().forEachIndexed { reversedIndex, card ->
            val depth = stack.size - reversedIndex
            DiscoveryCardFace(
                card, copy, music, deck.request, artSide, previewing = false, onPlayFull = null,
                modifier = Modifier.graphicsLayer {
                    val step = depth - progress
                    val stackScale = 1f - 0.06f * step
                    scaleX = stackScale
                    scaleY = stackScale
                    translationY = -(size.height * (1f - stackScale) / 2f + CardPeek.toPx() * step)
                }
            )
        }
        DiscoveryCardFace(
            current, copy, music, deck.request, artSide,
            previewing = deck.previewStatusFor(current) == DiscoveryPreviewStatus.Playing,
            onPlayFull = onPlayFull,
            modifier = Modifier
                .graphicsLayer {
                    translationX = offset.value
                    rotationZ = offset.value / threshold * 6f
                }
                .semantics {
                    contentDescription = copy.cardDescription(current.track.title, current.track.artist) + ". " + discoveryReasonLabel(current, copy, music)
                    customActions = listOf(
                        CustomAccessibilityAction(copy.save) { flingOut(true); true },
                        CustomAccessibilityAction(copy.skip) { flingOut(false); true }
                    )
                }
                .pointerInput(key) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                offset.value > threshold -> flingOut(true)
                                offset.value < -threshold -> flingOut(false)
                                else -> scope.launch { offset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } }
                    ) { change, amount ->
                        change.consume()
                        scope.launch { offset.snapTo(offset.value + amount) }
                    }
                }
        )
        SwipeStamp(offset.value, threshold, copy, artSide)
    }
}

@Composable
private fun DiscoveryCardFace(
    card: DiscoveryCard,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    request: DiscoveryRequest,
    artSide: Dp,
    previewing: Boolean,
    onPlayFull: (() -> Unit)?,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val tone = rememberDiscoveryTone(card)
    val panel = lerp(colors.surfaceContainer, tone, 0.18f)
    val album = card.track.album.takeUnless { playbackTitleKey(it) == playbackTitleKey(card.track.title) }.orEmpty()
    val meta = listOf(card.track.year, album).filter(String::isNotBlank).joinToString(" · ")
    Column(
        modifier.width(artSide)
            .shadow(14.dp, CardShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.6f))
            .clip(CardShape)
            .background(panel)
    ) {
        Box(Modifier.size(artSide)) {
            Artwork(discoveryArtworkUrl(card), Modifier.fillMaxSize(), cornerRadius = 0.dp, iconSize = 56.dp)
            if (request.level != BubbleLevel.Near || request.lens != DiscoveryLens.Open) {
                DistanceBadge(card.distance, music, Modifier.align(Alignment.TopStart).padding(12.dp))
            }
        }
        Column(Modifier.fillMaxWidth().height(CardPanel).padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (previewing) Icon(LevyraIcons.VolumeHigh, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        Text(card.track.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(card.track.artist, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onPlayFull != null) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = copy.playFull, role = Role.Button, onClick = onPlayFull)
                            .semantics { contentDescription = copy.playFull },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LevyraIcons.Play, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(22.dp))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                listOf(meta, discoveryReasonLabel(card, copy, music)).filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    }
}

@Composable
private fun DistanceBadge(distance: Float, music: SmartMusicCopy, modifier: Modifier) {
    val percent = (distance.coerceIn(0f, 1f) * 100).roundToInt()
    val label = music[SmartMusicText.BubbleDistance].replace("{n}", percent.toString())
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 8.dp, vertical = 4.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(LevyraIcons.Globe, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun SwipeStamp(offset: Float, threshold: Float, copy: DiscoveryCopy, artSide: Dp) {
    val strength = (abs(offset) / threshold).coerceIn(0f, 1f)
    if (strength < 0.08f) return
    val saving = offset > 0f
    val tint = if (saving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Box(Modifier.width(artSide + 80.dp).fillMaxHeight().padding(top = 40.dp), contentAlignment = if (saving) Alignment.TopStart else Alignment.TopEnd) {
        Row(
            Modifier
                .graphicsLayer {
                    alpha = strength
                    rotationZ = if (saving) -16f else 16f
                    val grow = 0.8f + 0.25f * strength
                    scaleX = grow
                    scaleY = grow
                }
                .border(4.dp, tint, RoundedCornerShape(18.dp))
                .background(tint.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(if (saving) LevyraIcons.HeartFilled else LevyraIcons.Close, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Text(
                (if (saving) copy.save else copy.skip).uppercase(),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black, letterSpacing = 1.5.sp),
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DiscoveryControls(
    preview: DiscoveryPreviewStatus,
    copy: DiscoveryCopy,
    onTogglePreview: () -> Unit,
    decide: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val playing = preview == DiscoveryPreviewStatus.Playing
    val previewLabel = if (playing) copy.pausePreview else copy.playPreview
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top
    ) {
        DiscoveryAction(copy.skip) {
            RoundAction(LevyraIcons.Close, copy.skip, SideAction, colors.surfaceContainerHigh, colors.error, CircleShape) { decide(false) }
        }
        DiscoveryAction(previewLabel) {
            Box(
                Modifier.size(HeroAction).clip(if (playing) CookieShape else RoundedCornerShape(22.dp)).background(colors.inverseSurface)
                    .clickable(onClickLabel = previewLabel, role = Role.Button, onClick = onTogglePreview)
                    .semantics { contentDescription = previewLabel },
                contentAlignment = Alignment.Center
            ) {
                when (preview) {
                    DiscoveryPreviewStatus.Loading -> CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 3.dp, color = colors.inverseOnSurface)
                    DiscoveryPreviewStatus.Playing -> Icon(LevyraIcons.Pause, contentDescription = null, tint = colors.inverseOnSurface, modifier = Modifier.size(32.dp))
                    DiscoveryPreviewStatus.Idle -> Icon(LevyraIcons.Play, contentDescription = null, tint = colors.inverseOnSurface, modifier = Modifier.size(32.dp))
                }
            }
        }
        DiscoveryAction(copy.save) {
            RoundAction(LevyraIcons.HeartFilled, copy.save, SideAction, colors.surfaceContainerHigh, colors.primary, CircleShape) { decide(true) }
        }
    }
}

@Composable
private fun DiscoveryAction(label: String, button: @Composable () -> Unit) {
    Column(Modifier.widthIn(min = 96.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.height(HeroAction), contentAlignment = Alignment.Center) { button() }
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, size: Dp, container: Color, content: Color, shape: Shape, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(shape).background(container)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun DiscoveryMixLine(savedThisWeek: Int, copy: DiscoveryCopy, onOpenSaved: () -> Unit) {
    if (savedThisWeek <= 0) return
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(CircleShape).clickable(onClickLabel = copy.openSaved, role = Role.Button, onClick = onOpenSaved)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("${copy.savedThisWeek} · $savedThisWeek", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Icon(LevyraIcons.ArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DiscoveryStatePanel(message: String, action: String?, onAction: (() -> Unit)?, loading: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.widthIn(max = 420.dp)) {
        if (loading) CircularProgressIndicator(Modifier.size(40.dp), strokeWidth = 3.dp, color = MaterialTheme.colorScheme.primary)
        else Icon(LevyraIcons.Sparkle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
        if (action != null && onAction != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.heightIn(min = 44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(role = Role.Button, onClick = onAction).padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun DiscoveryNoticeHost(
    deck: DiscoveryDeckState,
    copy: DiscoveryCopy,
    onOpenSaved: () -> Unit,
    onConsume: (Long) -> Unit,
    modifier: Modifier
) {
    val notice = deck.notice ?: return
    LaunchedEffect(notice.id) {
        delay(NOTICE_MS)
        onConsume(notice.id)
    }
    val message = when (notice.kind) {
        DiscoveryNoticeKind.Saved -> copy.savedMessage
        DiscoveryNoticeKind.SaveFailed -> copy.saveFailed
        DiscoveryNoticeKind.PreviewUnavailable -> copy.previewUnavailable
    }
    Row(
        modifier.widthIn(max = 560.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.inverseSurface)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(message, color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
        if (notice.kind == DiscoveryNoticeKind.Saved) {
            Text(
                copy.openSaved,
                color = MaterialTheme.colorScheme.inversePrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onOpenSaved).padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun DiscoveryFiltersDialog(
    request: DiscoveryRequest,
    scenes: List<ExploreCategory>,
    music: SmartMusicCopy,
    refreshLabel: String,
    refreshing: Boolean,
    onLens: (DiscoveryLens) -> Unit,
    onLoadScenes: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(music[SmartMusicText.BubbleExplore], fontWeight = FontWeight.Bold) },
        text = { LensRow(request.lens, scenes, music, onLens, onLoadScenes) },
        confirmButton = {
            TextButton(onClick = { onRefresh(); onDismiss() }, enabled = !refreshing) {
                Icon(LevyraIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(refreshLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(music[SmartMusicText.MoodClose]) } }
    )
}

@Composable
private fun LensRow(lens: DiscoveryLens, scenes: List<ExploreCategory>, music: SmartMusicCopy, onLens: (DiscoveryLens) -> Unit, onLoadScenes: () -> Unit) {
    var countryOpen by remember { mutableStateOf(false) }
    var sceneOpen by remember { mutableStateOf(false) }
    var decadeOpen by remember { mutableStateOf(false) }
    var cityOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LensChip(LevyraIcons.Globe, music[SmartMusicText.BubbleAnywhere], lens == DiscoveryLens.Open, dropdown = false) { onLens(DiscoveryLens.Open) }
        Box {
            LensChip(LevyraIcons.Flag, (lens as? DiscoveryLens.Country)?.label ?: music[SmartMusicText.BubbleCountry], lens is DiscoveryLens.Country, dropdown = true) { countryOpen = true }
            DropdownMenu(expanded = countryOpen, onDismissRequest = { countryOpen = false }) {
                ChartsCatalog.regions.forEach { region ->
                    DropdownMenuItem(text = { Text("${region.emoji}  ${region.label}") }, onClick = {
                        countryOpen = false
                        onLens(DiscoveryLens.Country(region.id, region.label))
                    })
                }
            }
        }
        Box {
            LensChip(LevyraIcons.Category, (lens as? DiscoveryLens.Scene)?.title ?: music[SmartMusicText.BubbleScene], lens is DiscoveryLens.Scene, dropdown = true) {
                onLoadScenes()
                sceneOpen = true
            }
            DropdownMenu(expanded = sceneOpen && scenes.isNotEmpty(), onDismissRequest = { sceneOpen = false }) {
                scenes.forEach { scene ->
                    DropdownMenuItem(text = { Text(scene.title) }, onClick = {
                        sceneOpen = false
                        onLens(DiscoveryLens.Scene(scene.params, scene.title))
                    })
                }
            }
        }
        Box {
            LensChip(LevyraIcons.History, (lens as? DiscoveryLens.Decade)?.let { "${it.startYear}s" } ?: music[SmartMusicText.BubbleDecade], lens is DiscoveryLens.Decade, dropdown = true) { decadeOpen = true }
            DropdownMenu(expanded = decadeOpen, onDismissRequest = { decadeOpen = false }) {
                Decades.forEach { decade ->
                    DropdownMenuItem(text = { Text("${decade}s") }, onClick = {
                        decadeOpen = false
                        onLens(DiscoveryLens.Decade(decade))
                    })
                }
            }
        }
        LensChip(LevyraIcons.City, (lens as? DiscoveryLens.City)?.name ?: music[SmartMusicText.BubbleCity], lens is DiscoveryLens.City, dropdown = false) { cityOpen = true }
    }
    if (cityOpen) {
        CityDialog(music, onDismiss = { cityOpen = false }) { city ->
            cityOpen = false
            onLens(DiscoveryLens.City(city))
        }
    }
}

@Composable
private fun LensChip(icon: ImageVector, label: String, selected: Boolean, dropdown: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (selected) 22.dp else 12.dp)
    Row(
        Modifier.heightIn(min = 44.dp).clip(shape)
            .background(if (selected) colors.secondaryContainer else colors.surfaceContainerHigh)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(30.dp).clip(if (selected) CookieShape else CircleShape).background(if (selected) colors.secondary else colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) colors.onSecondary else colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.onSecondaryContainer else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp)
        )
        if (dropdown) Icon(LevyraIcons.ChevronDown, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun CityDialog(music: SmartMusicCopy, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var city by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(music[SmartMusicText.BubbleCity]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it.take(60) },
                    singleLine = true,
                    placeholder = { Text(music[SmartMusicText.BubbleCityHint]) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(music[SmartMusicText.BubbleAttribution], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(city.trim()) }, enabled = city.trim().length >= 2) { Text(music[SmartMusicText.BubbleCityGo]) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(music[SmartMusicText.MoodClose]) } }
    )
}

internal fun discoveryReasonLabel(card: DiscoveryCard, copy: DiscoveryCopy, music: SmartMusicCopy): String = when (card.reason.kind) {
    DiscoveryReasonKind.SimilarToTrack -> card.reason.seedTitle.takeIf(String::isNotBlank)?.let(copy::reasonBecause) ?: copy.reasonSimilarArtist
    DiscoveryReasonKind.FollowedArtist -> copy.reasonFollowedArtist
    DiscoveryReasonKind.NewRelease -> copy.reasonNewRelease
    DiscoveryReasonKind.SimilarArtist -> copy.reasonSimilarArtist
    DiscoveryReasonKind.Trending -> copy.reasonTrending
    DiscoveryReasonKind.Editorial -> copy.reasonEditorial
    DiscoveryReasonKind.SecondHop -> music[SmartMusicText.ReasonSecondHop]
    DiscoveryReasonKind.Scene -> music[SmartMusicText.ReasonScene].replace("{place}", card.reason.place)
    DiscoveryReasonKind.Country -> music[SmartMusicText.ReasonCountry].replace("{place}", card.reason.place)
    DiscoveryReasonKind.Decade -> music[SmartMusicText.ReasonDecade].replace("{place}", card.reason.place)
    DiscoveryReasonKind.City -> music[SmartMusicText.ReasonCity].replace("{place}", card.reason.place)
}

internal fun discoveryArtworkUrl(card: DiscoveryCard): String =
    card.track.largeThumbnailUrl.ifBlank { card.track.thumbnailUrl }

private val Decades = listOf(1950, 1960, 1970, 1980, 1990, 2000, 2010, 2020)
private val CardShape = RoundedCornerShape(24.dp)
private val CardPanel = 100.dp
private val CardPeek = 9.dp
private val MaxArtSide = 460.dp
private val SideAction = 58.dp
private val HeroAction = 66.dp
private const val NOTICE_MS = 3_500L
