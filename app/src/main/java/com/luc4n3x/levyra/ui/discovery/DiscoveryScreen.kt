package com.luc4n3x.levyra.ui.discovery

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.HomeStyle
import com.luc4n3x.levyra.feature.discovery.BubbleLevel
import com.luc4n3x.levyra.feature.discovery.DiscoveryCard
import com.luc4n3x.levyra.feature.discovery.DiscoveryLens
import com.luc4n3x.levyra.ui.i18n.SmartMusicText
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luc4n3x.levyra.feature.discovery.DiscoveryRequest
import com.luc4n3x.levyra.feature.discovery.DiscoveryDecision
import com.luc4n3x.levyra.feature.discovery.DiscoveryPreviewStatus
import com.luc4n3x.levyra.ui.components.LevyraPlayingIndicator
import com.luc4n3x.levyra.ui.LevyraIsLight
import com.luc4n3x.levyra.ui.components.LevyraBackButton
import com.luc4n3x.levyra.ui.components.LevyraLoadingIndicator
import com.luc4n3x.levyra.ui.components.rememberLevyraPlayMorphShape
import com.luc4n3x.levyra.ui.homeCanvasColor
import com.luc4n3x.levyra.ui.i18n.DiscoveryCopy
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.SmartMusicCopy
import com.luc4n3x.levyra.ui.i18n.smartMusicCopy
import com.luc4n3x.levyra.ui.i18n.discoveryCopy
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.viewmodel.DiscoveryFeedStatus
import com.luc4n3x.levyra.viewmodel.DiscoveryMessageKind
import com.luc4n3x.levyra.viewmodel.DiscoveryUiState
import com.luc4n3x.levyra.viewmodel.DiscoveryViewModel
import kotlin.math.absoluteValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class DiscoveryBackdrop { Wash, Burst, Flat, Paper, Bleed, Tonal, Glacier, Atelier, Prism, Aurora }

private class DiscoveryLook(
    val cardShape: Shape,
    val artworkShape: Shape,
    val tilt: Float,
    val titleStyle: TextStyle,
    val headerStyle: TextStyle,
    val serif: Boolean,
    val backdrop: DiscoveryBackdrop,
    val artworkBleed: Boolean,
    val stackGap: Dp
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberDiscoveryLook(style: HomeStyle): DiscoveryLook {
    val type = MaterialTheme.typography
    val cookie = MaterialShapes.Cookie12Sided.toShape()
    val square = MaterialShapes.Cookie4Sided.toShape()
    val glacier = com.luc4n3x.levyra.ui.theme.LevyraIsMono
    val atelier = com.luc4n3x.levyra.ui.theme.LevyraIsAtelier
    val prism = com.luc4n3x.levyra.ui.theme.LevyraActivePalette.id == com.luc4n3x.levyra.ui.theme.PrismPaletteId
    val defaultSkin = com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
    return remember(style, type, cookie, square, glacier, atelier, prism, defaultSkin) {
        if (defaultSkin) return@remember DiscoveryLook(
            DefaultDiscoveryCardShape, DefaultDiscoveryCardShape, 12f,
            type.titleLarge.copy(fontWeight = FontWeight.Bold),
            type.displaySmallEmphasized.copy(fontWeight = FontWeight.Black),
            false, DiscoveryBackdrop.Aurora, true, 16.dp
        )
        if (prism) return@remember DiscoveryLook(
            com.luc4n3x.levyra.ui.theme.PrismDesign.cut(28.dp), com.luc4n3x.levyra.ui.theme.PrismDesign.cut(18.dp), 12f,
            type.headlineMedium.copy(fontWeight = FontWeight.Normal, letterSpacing = (-0.8).sp),
            type.displaySmall.copy(fontWeight = FontWeight.Normal, letterSpacing = (-1.2).sp),
            false, DiscoveryBackdrop.Prism, true, 14.dp
        )
        if (atelier) return@remember DiscoveryLook(
            androidx.compose.ui.graphics.RectangleShape, com.luc4n3x.levyra.ui.theme.AtelierDesign.sleeveShape, 9f,
            TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp),
            TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp),
            true, DiscoveryBackdrop.Atelier, false, 12.dp
        )
        if (glacier) return@remember DiscoveryLook(
            com.luc4n3x.levyra.ui.theme.MonoDesign.panelShape, com.luc4n3x.levyra.ui.theme.MonoDesign.cardShape, 12f,
            type.headlineMedium, type.headlineMedium, false, DiscoveryBackdrop.Glacier, true, 12.dp
        )
        when (style) {
            HomeStyle.Original -> DiscoveryLook(
                RoundedCornerShape(topStart = 36.dp, topEnd = 20.dp, bottomEnd = 36.dp, bottomStart = 20.dp),
                RoundedCornerShape(28.dp), 10f, type.titleLarge.copy(fontWeight = FontWeight.Bold), type.headlineSmall.copy(fontWeight = FontWeight.Bold),
                false, DiscoveryBackdrop.Wash, false, 14.dp
            )
            HomeStyle.ExpressiveMax -> DiscoveryLook(
                RoundedCornerShape(topStart = 48.dp, topEnd = 16.dp, bottomEnd = 48.dp, bottomStart = 16.dp),
                cookie, 14f, type.headlineSmallEmphasized.copy(fontWeight = FontWeight.Black), type.displaySmallEmphasized.copy(fontWeight = FontWeight.Black),
                false, DiscoveryBackdrop.Burst, false, 18.dp
            )
            HomeStyle.Flow -> DiscoveryLook(
                RoundedCornerShape(topStart = 28.dp, topEnd = 8.dp, bottomEnd = 28.dp, bottomStart = 8.dp),
                RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomEnd = 22.dp, bottomStart = 6.dp), 8f,
                type.titleLarge.copy(fontWeight = FontWeight.SemiBold), type.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                false, DiscoveryBackdrop.Flat, false, 10.dp
            )
            HomeStyle.Editorial -> DiscoveryLook(
                RoundedCornerShape(4.dp), RoundedCornerShape(topStart = 4.dp, topEnd = 32.dp, bottomEnd = 4.dp, bottomStart = 4.dp), 4f,
                type.headlineSmall.copy(fontFamily = FontFamily.Serif), type.headlineMedium.copy(fontFamily = FontFamily.Serif),
                true, DiscoveryBackdrop.Paper, false, 10.dp
            )
            HomeStyle.Minimal -> DiscoveryLook(
                RoundedCornerShape(8.dp), RoundedCornerShape(8.dp), 0f, type.titleLarge.copy(fontWeight = FontWeight.Medium),
                type.titleLarge.copy(fontWeight = FontWeight.Medium), false, DiscoveryBackdrop.Flat, false, 8.dp
            )
            HomeStyle.Immersive -> DiscoveryLook(
                RoundedCornerShape(32.dp), RoundedCornerShape(32.dp), 10f, type.headlineSmall.copy(fontWeight = FontWeight.Black),
                type.headlineSmall.copy(fontWeight = FontWeight.Black), false, DiscoveryBackdrop.Bleed, true, 14.dp
            )
            HomeStyle.MaterialExpressive -> DiscoveryLook(
                RoundedCornerShape(28.dp), square, 9f, type.titleLargeEmphasized, type.headlineMediumEmphasized,
                false, DiscoveryBackdrop.Tonal, false, 12.dp
            )
        }
    }
}

@Composable
internal fun DiscoveryScreen(
    viewModel: DiscoveryViewModel,
    style: HomeStyle,
    animationsEnabled: Boolean,
    bottomInset: Dp,
    backEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenSaved: () -> Unit
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { discoveryCopy(strings.code) }
    val music = remember(strings.code) { smartMusicCopy(strings.code) }
    val look = rememberDiscoveryLook(style)
    val activity = LocalActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    BackHandler(enabled = backEnabled, onBack = onDismiss)
    DisposableEffect(viewModel) {
        viewModel.openSession()
        onDispose { if (activity?.isChangingConfigurations != true) viewModel.closeSession() }
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) viewModel.onBackground() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val controller = remember { DiscoveryStackController() }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val decide: (DiscoveryDecision) -> Unit = { decision ->
        scope.launch {
            controller.flingOut(decision, animationsEnabled)
            if (decision == DiscoveryDecision.Saved) viewModel.save() else viewModel.dismiss()
            controller.reset()
        }
    }
    val undo: () -> Unit = {
        val last = ui.deck.history.lastOrNull()
        viewModel.undo()
        if (last != null) scope.launch { controller.enterFrom(last.decision, animationsEnabled) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .then(
                when (look.backdrop) {
                    DiscoveryBackdrop.Aurora -> Modifier
                    DiscoveryBackdrop.Atelier -> Modifier.background(com.luc4n3x.levyra.ui.theme.AtelierDesign.room)
                    else -> Modifier.background(homeCanvasColor(LevyraIsLight))
                }
            )
            .pointerInput(Unit) {}
    ) {
        DiscoveryBackdropLayer(look, ui.deck.current, animationsEnabled, ui.deck.upcoming.firstOrNull()) {
            (controller.offset.value.absoluteValue / (controller.width * DiscoverySwipeThreshold)).coerceIn(0f, 1f)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(bottom = bottomInset)) {
            DiscoveryTopBar(copy, look, ui, strings.back, onDismiss, viewModel::refresh, onOpenSaved, undo, music[SmartMusicText.BubbleExplore]) { filtersOpen = true }
            BubbleOrbitSelector(
                request = ui.request,
                scenes = ui.scenes,
                animated = animationsEnabled,
                copy = music,
                onLevel = viewModel::setLevel,
                onLens = viewModel::setLens,
                onLoadScenes = viewModel::loadScenes,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                when {
                    ui.deck.current != null -> DiscoveryCardStack(ui, look, copy, music, animationsEnabled, controller, decide, viewModel::togglePreview, viewModel::playFull)
                    ui.status == DiscoveryFeedStatus.Loading || ui.status == DiscoveryFeedStatus.Idle -> DiscoveryStatePanel(copy.loading, null, null, loading = true)
                    ui.status == DiscoveryFeedStatus.Error -> DiscoveryStatePanel(copy.error, copy.retry, viewModel::retry, loading = false)
                    else -> DiscoveryStatePanel(copy.empty, copy.refresh, viewModel::refresh, loading = false)
                }
            }
            if (ui.deck.current != null) {
                DiscoveryControls(ui, look, copy, animationsEnabled, decide, undo, viewModel::togglePreview, viewModel::playFull)
            }
            if (look.backdrop == DiscoveryBackdrop.Aurora) {
                DefaultDiscoveryMixLine(ui.savedThisWeek, copy, onOpenSaved)
            }
        }
        DiscoveryMessageHost(ui, copy, bottomInset, viewModel::consumeMessage)
    }
    if (filtersOpen) {
        DefaultDiscoveryFiltersSheet(
            ui.request, ui.scenes, animationsEnabled, music, copy.refresh, ui.refreshing,
            viewModel::setLens, viewModel::loadScenes, viewModel::refresh
        ) { filtersOpen = false }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoveryBackdropLayer(look: DiscoveryLook, card: DiscoveryCard?, animationsEnabled: Boolean, next: DiscoveryCard?, blend: () -> Float) {
    val scheme = MaterialTheme.colorScheme
    val accent = discoveryAccent(card)
    when (look.backdrop) {
        DiscoveryBackdrop.Wash -> Box(
            Modifier.fillMaxWidth().height(520.dp).background(
                Brush.verticalGradient(0f to accent.copy(alpha = if (LevyraIsLight) 0.28f else 0.42f), 0.6f to accent.copy(alpha = 0.08f), 1f to accent.copy(alpha = 0f))
            )
        )
        DiscoveryBackdrop.Burst -> {
            val spin = if (animationsEnabled) {
                rememberInfiniteTransition(label = "discovery-burst").animateFloat(
                    0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "discovery-burst-value"
                ).value
            } else 0f
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(accent.copy(alpha = 0.32f), accent.copy(alpha = 0f)), radius = 1400f)))
            Box(
                Modifier.offset(x = 180.dp, y = (-60).dp).size(420.dp).graphicsLayer { rotationZ = spin }
                    .clip(MaterialShapes.SoftBurst.toShape()).background(scheme.tertiaryContainer.copy(alpha = 0.35f))
            )
        }
        DiscoveryBackdrop.Flat -> Unit
        DiscoveryBackdrop.Glacier -> {
            if (card != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.5f }.blur(64.dp)) { DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = false) }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to com.luc4n3x.levyra.ui.theme.MonoDesign.accent.copy(alpha = 0.18f),
                        0.35f to com.luc4n3x.levyra.ui.theme.MonoDesign.base.copy(alpha = 0.55f),
                        1f to com.luc4n3x.levyra.ui.theme.MonoDesign.base
                    )
                )
            )
        }
        DiscoveryBackdrop.Atelier -> {
            if (card != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.4f }.blur(72.dp)) { DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = false) }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to com.luc4n3x.levyra.ui.theme.AtelierDesign.room.copy(alpha = 0.55f),
                        0.5f to com.luc4n3x.levyra.ui.theme.AtelierDesign.room.copy(alpha = 0.8f),
                        1f to com.luc4n3x.levyra.ui.theme.AtelierDesign.room
                    )
                )
            )
        }
        DiscoveryBackdrop.Prism -> {
            if (card != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f }.blur(80.dp)) { DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = false) }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        listOf(com.luc4n3x.levyra.ui.theme.LevyraPink.copy(alpha = 0.30f), com.luc4n3x.levyra.ui.theme.LevyraPink.copy(alpha = 0f)),
                        center = androidx.compose.ui.geometry.Offset(0f, 0f), radius = 1400f
                    )
                )
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        listOf(com.luc4n3x.levyra.ui.theme.LevyraViolet.copy(alpha = 0.22f), com.luc4n3x.levyra.ui.theme.LevyraViolet.copy(alpha = 0f)),
                        center = androidx.compose.ui.geometry.Offset(1400f, 2600f), radius = 1500f
                    )
                )
            )
            val veil = if (LevyraIsLight) Color.White else Color.Black
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(veil.copy(alpha = 0.45f), veil.copy(alpha = 0.92f)))))
        }
        DiscoveryBackdrop.Paper -> Box(Modifier.fillMaxSize().background(scheme.surface))
        DiscoveryBackdrop.Bleed -> if (card != null) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.32f }) { DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = false) }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.88f)))))
        }
        DiscoveryBackdrop.Aurora -> DefaultDiscoveryBackdrop(card, next, blend)
        DiscoveryBackdrop.Tonal -> Box(
            Modifier.fillMaxWidth().height(420.dp).background(
                Brush.verticalGradient(listOf(lerp(scheme.surfaceContainer, scheme.primaryContainer, 0.5f), lerp(scheme.surfaceContainer, scheme.primaryContainer, 0.5f).copy(alpha = 0f)))
            )
        )
    }
}

@Composable
private fun DiscoveryTopBar(
    copy: DiscoveryCopy,
    look: DiscoveryLook,
    ui: DiscoveryUiState,
    backLabel: String,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSaved: () -> Unit,
    onUndo: () -> Unit,
    filtersLabel: String,
    onFilters: () -> Unit
) {
    if (look.backdrop == DiscoveryBackdrop.Aurora) {
        DefaultDiscoveryTopBar(copy, ui.deck.canUndo, backLabel, filtersLabel, ui.request.lens != DiscoveryLens.Open, onDismiss, onUndo, onFilters)
        return
    }
    val ink = if (look.backdrop == DiscoveryBackdrop.Bleed || (look.backdrop == DiscoveryBackdrop.Prism && !LevyraIsLight)) Color.White else LevyraText
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LevyraBackButton(onClick = onDismiss, contentDescription = backLabel)
            Spacer(Modifier.weight(1f))
            if (ui.savedThisWeek > 0) {
                TextButton(onClick = onOpenSaved) {
                    Icon(Icons.Rounded.LibraryMusic, null, Modifier.size(18.dp), tint = ink)
                    Spacer(Modifier.width(6.dp))
                    Text("${copy.savedThisWeek} · ${ui.savedThisWeek}", color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onRefresh, enabled = !ui.refreshing) {
                if (ui.refreshing) LevyraLoadingIndicator(Modifier.size(22.dp))
                else Icon(Icons.Rounded.Refresh, copy.refresh, tint = ink)
            }
        }
        Text(
            copy.title,
            style = look.headerStyle,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp).semantics { heading() }
        )
        Text(copy.swipeHint, style = MaterialTheme.typography.bodySmall, color = if (look.backdrop == DiscoveryBackdrop.Bleed) Color.White.copy(alpha = 0.72f) else LevyraMuted, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
    }
}

private val DiscoveryCardChrome = 132.dp
private const val DiscoverySwipeThreshold = 0.3f
private val DiscoveryDistanceChrome = 36.dp

internal class DiscoveryStackController {
    val offset = Animatable(0f)
    var width = 1f
    var nudged = false

    suspend fun flingOut(decision: DiscoveryDecision, animated: Boolean) {
        val target = if (decision == DiscoveryDecision.Saved) width * 1.4f else -width * 1.4f
        if (animated) offset.animateTo(target, tween(220)) else offset.snapTo(target)
    }

    suspend fun reset() = offset.snapTo(0f)

    suspend fun nudge() {
        val reach = width * 0.24f
        offset.animateTo(reach, tween(420))
        offset.animateTo(-reach, tween(640))
        offset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    suspend fun enterFrom(decision: DiscoveryDecision, animated: Boolean) {
        if (!animated) {
            offset.snapTo(0f)
            return
        }
        offset.snapTo(if (decision == DiscoveryDecision.Saved) width * 1.2f else -width * 1.2f)
        offset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    }
}

@Suppress("ComplexMethod", "CognitiveComplexMethod")
@Composable
private fun DiscoveryCardStack(
    ui: DiscoveryUiState,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    animationsEnabled: Boolean,
    controller: DiscoveryStackController,
    onDecide: (DiscoveryDecision) -> Unit,
    onTogglePreview: () -> Unit,
    onPlayFull: () -> Unit
) {
    val current = ui.deck.current ?: return
    val upcoming = ui.deck.upcoming
    val decide by rememberUpdatedState(onDecide)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val stacked = look.backdrop == DiscoveryBackdrop.Aurora
    val panel = defaultDiscoveryPanelHeight()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val widthPx = with(density) { maxWidth.toPx() }
        val chrome = DiscoveryCardChrome + if (showsDistance(ui.request)) DiscoveryDistanceChrome else 0.dp
        val artSide = if (look.backdrop == DiscoveryBackdrop.Aurora) {
            minOf(maxWidth, maxHeight - panel - DefaultDiscoveryPeek * 3).coerceAtLeast(0.dp)
        } else if (look.backdrop == DiscoveryBackdrop.Glacier || look.backdrop == DiscoveryBackdrop.Atelier) {
            (maxHeight - DiscoveryCardChrome - GlacierDiscPeek - look.stackGap * 2).coerceAtLeast(96.dp)
        } else {
            minOf(maxWidth - 32.dp, maxHeight - chrome - look.stackGap * 2).coerceAtLeast(96.dp)
        }
        controller.width = widthPx
        val threshold = widthPx * DiscoverySwipeThreshold
        LaunchedEffect(controller, animationsEnabled) {
            if (animationsEnabled && !controller.nudged) {
                controller.nudged = true
                delay(650L)
                controller.nudge()
            }
        }
        val progress = (controller.offset.value.absoluteValue / threshold).coerceIn(0f, 1f)
        upcoming.take(2).asReversed().forEachIndexed { reversedIndex, card ->
            val depth = upcoming.take(2).size - reversedIndex
            val baseScale = 1f - 0.06f * depth
            val scale = baseScale + 0.06f * progress * if (depth == 1) 1f else 0.5f
            DiscoveryCardFace(
                card, look, copy, music, ui.request, artSide, preview = null,
                modifier = if (stacked) Modifier.graphicsLayer {
                    val step = depth - progress
                    val stackScale = 1f - 0.06f * step
                    scaleX = stackScale
                    scaleY = stackScale
                    translationY = size.height * (1f - stackScale) / 2f + DefaultDiscoveryPeek.toPx() * step
                } else Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationY = with(density) { (look.stackGap * depth * 1.6f).toPx() } * (1f - progress * 0.6f) * if (look.backdrop == DiscoveryBackdrop.Aurora) -1f else 1f
                        rotationZ = if (animationsEnabled && look.backdrop != DiscoveryBackdrop.Glacier) (if (depth == 1) 3f else -3f) * (1f - progress) else 0f
                        alpha = if (look.backdrop == DiscoveryBackdrop.Atelier) progress * (1f - 0.3f * depth) else 0.6f + 0.4f * (1f - depth * 0.25f) + 0.2f * progress
                    }
            )
        }
        val label = copy.cardDescription(current.track.title, current.track.artist)
        DiscoveryCardFace(
            current, look, copy, music, ui.request, artSide, preview = ui.preview.takeIf { it.isFor(current.key) }?.status,
            onTogglePreview = onTogglePreview,
            onPlayFull = onPlayFull,
            modifier = Modifier
                .graphicsLayer {
                    translationX = controller.offset.value
                    rotationZ = if (animationsEnabled) look.tilt * (controller.offset.value / widthPx) else 0f
                }
                .semantics {
                    contentDescription = label + ". " + discoveryReasonLabel(current, copy, music)
                    customActions = listOf(
                        CustomAccessibilityAction(copy.save) { decide(DiscoveryDecision.Saved); true },
                        CustomAccessibilityAction(copy.skip) { decide(DiscoveryDecision.Dismissed); true }
                    )
                }
                .pointerInput(current.key) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val value = controller.offset.value
                            when {
                                value > threshold -> decide(DiscoveryDecision.Saved)
                                value < -threshold -> decide(DiscoveryDecision.Dismissed)
                                else -> scope.launch { controller.offset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                            }
                        },
                        onDragCancel = { scope.launch { controller.offset.animateTo(0f) } }
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch { controller.offset.snapTo(controller.offset.value + dragAmount) }
                    }
                }
        )
        when (look.backdrop) {
            DiscoveryBackdrop.Atelier -> AtelierDiscoveryStamp(controller.offset.value, threshold, copy)
            DiscoveryBackdrop.Aurora -> DefaultDiscoverySwipeStamp(controller.offset.value, threshold, copy)
            else -> DiscoverySwipeStamp(controller.offset.value, threshold, copy)
        }
    }
}

@Composable
private fun DiscoverySwipeStamp(offset: Float, threshold: Float, copy: DiscoveryCopy) {
    val strength = (offset.absoluteValue / threshold).coerceIn(0f, 1f)
    if (strength < 0.15f) return
    val saving = offset > 0f
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = if (saving) Alignment.TopStart else Alignment.TopEnd) {
        Surface(
            color = if (saving) scheme.primary else scheme.errorContainer,
            contentColor = if (saving) scheme.onPrimary else scheme.onErrorContainer,
            shape = CircleShape,
            modifier = Modifier.padding(horizontal = 18.dp).graphicsLayer { alpha = strength; rotationZ = if (saving) -12f else 12f }
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(if (saving) Icons.Rounded.Favorite else Icons.Rounded.Close, null, Modifier.size(18.dp))
                Text(if (saving) copy.save else copy.skip, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun DiscoveryCardFace(
    card: DiscoveryCard,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    request: DiscoveryRequest,
    artSide: Dp,
    preview: DiscoveryPreviewStatus?,
    modifier: Modifier = Modifier,
    onTogglePreview: (() -> Unit)? = null,
    onPlayFull: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val accent = discoveryAccent(card)
    if (look.backdrop == DiscoveryBackdrop.Atelier) {
        Box(modifier.fillMaxWidth().height(artSide + DiscoveryCardChrome + GlacierDiscPeek)) {
            if (onTogglePreview != null) AtelierDiscoveryRecord(card, preview == DiscoveryPreviewStatus.Playing, Modifier.align(Alignment.TopCenter))
            AtelierDiscoveryPoster(card, look, copy, music, request, artSide, preview, onTogglePreview, Modifier.align(Alignment.BottomCenter))
        }
        return
    }
    if (look.backdrop == DiscoveryBackdrop.Glacier) {
        Box(modifier.fillMaxWidth().height(artSide + DiscoveryCardChrome + GlacierDiscPeek)) {
            if (onTogglePreview != null) GlacierRecord(card, preview == DiscoveryPreviewStatus.Playing, Modifier.align(Alignment.TopCenter))
            GlacierSleeve(card, look, copy, music, request, artSide, preview, onTogglePreview, Modifier.align(Alignment.BottomCenter))
        }
        return
    }
    if (look.backdrop == DiscoveryBackdrop.Aurora) {
        DefaultDiscoveryFace(card, look, copy, music, request, artSide, preview == DiscoveryPreviewStatus.Playing, modifier, onPlayFull)
        return
    }
    if (look.artworkBleed) {
        DiscoveryBleedFace(card, look, copy, music, request, artSide, preview, modifier, onTogglePreview)
        return
    }
    val container = when (look.backdrop) {
        DiscoveryBackdrop.Paper -> scheme.surfaceContainerLow
        DiscoveryBackdrop.Tonal -> lerp(scheme.surfaceContainerHigh, scheme.primaryContainer, 0.35f)
        DiscoveryBackdrop.Flat, DiscoveryBackdrop.Glacier -> scheme.surfaceContainer
        else -> lerp(scheme.surfaceContainer, accent, 0.14f)
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(look.cardShape)
            .background(container)
            .border(1.dp, scheme.outlineVariant.copy(alpha = if (look.backdrop == DiscoveryBackdrop.Paper) 0.7f else 0.35f), look.cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(artSide)) {
            DiscoveryArtwork(card, Modifier.fillMaxSize().clip(look.artworkShape), highRes = true)
            DiscoveryReasonChip(card, copy, music, Color.Black.copy(alpha = 0.5f), Color.White, Modifier.align(Alignment.TopStart).padding(12.dp))
        }
        Text(card.track.title, style = look.titleStyle, color = LevyraText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.track.artist, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = if (look.serif) FontFamily.Serif else null), color = LevyraMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val album = card.track.album.takeUnless { discoveryTitleKey(it) == discoveryTitleKey(card.track.title) }.orEmpty()
                val meta = listOf(album, card.track.year).filter(String::isNotBlank).joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = LevyraMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showsDistance(request)) {
                    BubbleDistanceBadge(
                        card.distance,
                        music,
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                        Modifier.padding(top = 4.dp)
                    )
                }
            }
            DiscoveryPreviewBadge(preview, copy, MaterialTheme.colorScheme.primary, onTogglePreview)
        }
    }
}

@Composable
private fun DiscoveryBleedFace(
    card: DiscoveryCard,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    request: DiscoveryRequest,
    artSide: Dp,
    preview: DiscoveryPreviewStatus?,
    modifier: Modifier,
    onTogglePreview: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().height(artSide + DiscoveryCardChrome).clip(look.cardShape).background(scheme.surfaceContainerHigh)) {
        DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = true)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.86f))))
        if (look.backdrop != DiscoveryBackdrop.Glacier) DiscoveryReasonChip(card, copy, music, Color.Black.copy(alpha = 0.45f), Color.White, Modifier.align(Alignment.TopStart).padding(16.dp))
        if (showsDistance(request)) BubbleDistanceBadge(card.distance, music, Color.Black.copy(alpha = 0.45f), Color.White, Modifier.align(Alignment.TopEnd).padding(16.dp))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (look.backdrop == DiscoveryBackdrop.Glacier) {
                com.luc4n3x.levyra.ui.MonoOverline(discoveryReasonLabel(card, copy, music), color = com.luc4n3x.levyra.ui.theme.MonoDesign.accent)
            }
            Text(card.track.title, style = look.titleStyle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(card.track.artist, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (look.backdrop != DiscoveryBackdrop.Aurora) DiscoveryPreviewBadge(preview, copy, Color.White, onTogglePreview)
        }
    }
}

@Composable
private fun DefaultDiscoveryFace(
    card: DiscoveryCard,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    request: DiscoveryRequest,
    artSide: Dp,
    previewing: Boolean,
    modifier: Modifier,
    onPlayFull: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    val (tone, _) = rememberDiscoveryPalette(card)
    val panel = lerp(scheme.surfaceContainer, tone, 0.18f)
    val album = card.track.album.takeUnless { discoveryTitleKey(it) == discoveryTitleKey(card.track.title) }.orEmpty()
    val meta = listOf(card.track.year, album).filter(String::isNotBlank).joinToString(" · ")
    Column(
        modifier
            .fillMaxWidth()
            .defaultDiscoveryCardShadow(look.cardShape)
            .clip(look.cardShape)
            .background(panel)
    ) {
        Box(Modifier.fillMaxWidth().height(artSide)) {
            DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = true)
            if (showsDistance(request)) {
                BubbleDistanceBadge(card.distance, music, Color.Black.copy(alpha = 0.5f), Color.White, Modifier.align(Alignment.TopStart).padding(12.dp))
            }
        }
        Column(Modifier.fillMaxWidth().height(defaultDiscoveryPanelHeight()).padding(start = 20.dp, end = 6.dp, top = 10.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (previewing) LevyraPlayingIndicator(playing = true, color = scheme.primary, size = 16.dp)
                        Text(card.track.title, style = look.titleStyle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(card.track.artist, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onPlayFull != null) {
                    IconButton(onClick = onPlayFull) { Icon(Icons.Rounded.PlayCircle, copy.playFull, tint = scheme.onSurface) }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                listOf(meta, discoveryReasonLabel(card, copy, music)).filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    }
}

@Composable
private fun showsDistance(request: DiscoveryRequest): Boolean = request.level != BubbleLevel.Near || request.lens != DiscoveryLens.Open

@Composable
private fun DiscoveryReasonChip(card: DiscoveryCard, copy: DiscoveryCopy, music: SmartMusicCopy, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(14.dp))
            Text(discoveryReasonLabel(card, copy, music), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DiscoveryPreviewBadge(status: DiscoveryPreviewStatus?, copy: DiscoveryCopy, tint: Color, onToggle: (() -> Unit)?) {
    if (onToggle == null) return
    val playing = status == DiscoveryPreviewStatus.Playing
    val loading = status == DiscoveryPreviewStatus.Loading
    IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
        when {
            loading -> LevyraLoadingIndicator(Modifier.size(24.dp).semantics { contentDescription = copy.previewLoading }, tint)
            playing -> Icon(Icons.Rounded.GraphicEq, copy.pausePreview, tint = tint)
            else -> Icon(Icons.Rounded.PlayCircle, copy.playPreview, tint = tint)
        }
    }
}

@Suppress("ComplexMethod", "CognitiveComplexMethod")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoveryControls(
    ui: DiscoveryUiState,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    animationsEnabled: Boolean,
    onDecide: (DiscoveryDecision) -> Unit,
    onUndo: () -> Unit,
    onTogglePreview: () -> Unit,
    onPlayFull: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val current = ui.deck.current ?: return
    val previewStatus = ui.preview.takeIf { it.isFor(current.key) }?.status
    val playing = previewStatus == DiscoveryPreviewStatus.Playing
    val loading = previewStatus == DiscoveryPreviewStatus.Loading
    val morph = rememberLevyraPlayMorphShape(playing = playing, animated = animationsEnabled)
    if (look.backdrop == DiscoveryBackdrop.Aurora) {
        DefaultDiscoveryControls(playing, loading, morph, copy, onDecide, onTogglePreview)
        return
    }
    if (look.backdrop == DiscoveryBackdrop.Prism) {
        PrismDiscoveryControls(ui.deck.canUndo, playing, loading, copy, onDecide, onUndo, onTogglePreview, onPlayFull)
        return
    }
    if (look.backdrop == DiscoveryBackdrop.Atelier) {
        AtelierDiscoveryControls(ui.deck.canUndo, playing, loading, copy, onDecide, onUndo, onTogglePreview, onPlayFull)
        return
    }
    if (look.backdrop == DiscoveryBackdrop.Glacier) {
        GlacierDiscoveryControls(ui.deck.canUndo, playing, loading, copy, morph, onDecide, onUndo, onTogglePreview, onPlayFull)
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DiscoverySwipeGuide(copy, look)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            val minimal = look.backdrop == DiscoveryBackdrop.Flat && look.tilt == 0f
            if (minimal || look.serif) {
                OutlinedIconButton(onClick = { onDecide(DiscoveryDecision.Dismissed) }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Close, copy.skip) }
                OutlinedIconButton(onClick = onUndo, enabled = ui.deck.canUndo, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Rounded.Undo, copy.undo) }
            } else {
                FilledTonalIconButton(onClick = { onDecide(DiscoveryDecision.Dismissed) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(60.dp)) {
                    Icon(Icons.Rounded.Close, copy.skip, Modifier.size(28.dp))
                }
                FilledTonalIconButton(onClick = onUndo, enabled = ui.deck.canUndo, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, copy.undo)
                }
            }
            Box(
                Modifier.size(76.dp).clip(if (minimal || look.serif) CircleShape else morph).background(scheme.primary),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onTogglePreview, modifier = Modifier.fillMaxSize()) {
                    when {
                        loading -> LevyraLoadingIndicator(Modifier.size(32.dp).semantics { contentDescription = copy.previewLoading }, scheme.onPrimary)
                        playing -> Icon(Icons.Rounded.Pause, copy.pausePreview, tint = scheme.onPrimary, modifier = Modifier.size(36.dp))
                        else -> Icon(Icons.Rounded.PlayArrow, copy.playPreview, tint = scheme.onPrimary, modifier = Modifier.size(36.dp))
                    }
                }
            }
            if (minimal || look.serif) {
                OutlinedIconButton(onClick = { onDecide(DiscoveryDecision.Saved) }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Favorite, copy.save) }
            } else {
                FilledIconButton(onClick = { onDecide(DiscoveryDecision.Saved) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(60.dp)) {
                    Icon(Icons.Rounded.Favorite, copy.save, Modifier.size(28.dp))
                }
            }
        }
        if (look.serif) {
            OutlinedButton(onClick = onPlayFull, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(copy.playFull, fontFamily = FontFamily.Serif)
            }
        } else {
            FilledTonalButton(onClick = onPlayFull, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.PlayCircle, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(copy.playFull)
            }
        }
    }
}

@Composable
private fun DiscoverySwipeGuide(copy: DiscoveryCopy, look: DiscoveryLook) {
    val tint = if (look.backdrop == DiscoveryBackdrop.Bleed) Color.White.copy(alpha = 0.8f) else LevyraMuted
    val style = MaterialTheme.typography.labelLarge.copy(fontFamily = if (look.serif) FontFamily.Serif else null)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).semantics { contentDescription = copy.swipeHint },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(18.dp), tint = tint)
        Spacer(Modifier.width(6.dp))
        Text(copy.skip, style = style, color = tint, maxLines = 1)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.Swipe, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.weight(1f))
        Text(copy.save, style = style, color = tint, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp), tint = tint)
    }
}

@Composable
private fun DiscoveryStatePanel(message: String, action: String?, onAction: (() -> Unit)?, loading: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(24.dp)) {
        if (loading) LevyraLoadingIndicator(Modifier.size(56.dp))
        else Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = LevyraText, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (action != null && onAction != null) {
            FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun DiscoveryMessageHost(ui: DiscoveryUiState, copy: DiscoveryCopy, bottomInset: Dp, onConsume: (Long) -> Unit) {
    val message = ui.message ?: return
    LaunchedEffect(message.id) {
        delay(2_400L)
        onConsume(message.id)
    }
    val text = when (message.kind) {
        DiscoveryMessageKind.Saved -> copy.savedMessage
        DiscoveryMessageKind.SaveFailed -> copy.saveFailed
        DiscoveryMessageKind.PreviewUnavailable -> copy.previewUnavailable
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 64.dp), contentAlignment = Alignment.TopCenter) {
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

private fun discoveryTitleKey(value: String): String = com.luc4n3x.levyra.viewmodel.playbackTitleKey(value)

@Composable
private fun GlacierDiscoveryControls(
    canUndo: Boolean,
    playing: Boolean,
    loading: Boolean,
    copy: DiscoveryCopy,
    morph: Shape,
    onDecide: (DiscoveryDecision) -> Unit,
    onUndo: () -> Unit,
    onTogglePreview: () -> Unit,
    onPlayFull: () -> Unit
) {
    val mono = com.luc4n3x.levyra.ui.theme.MonoDesign
    @Composable
    fun ring(size: Dp, label: String, onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
        Box(
            Modifier.size(size).clip(CircleShape).border(1.dp, if (enabled) mono.hairlineStrong else mono.hairline, CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { content() }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            ring(44.dp, copy.undo, onUndo, canUndo) { Icon(Icons.AutoMirrored.Rounded.Undo, copy.undo, tint = if (canUndo) mono.textSecondary else mono.textFaint, modifier = Modifier.size(18.dp)) }
            ring(62.dp, copy.skip, { onDecide(DiscoveryDecision.Dismissed) }) { Icon(Icons.Rounded.Close, copy.skip, tint = mono.text, modifier = Modifier.size(26.dp)) }
            Box(
                Modifier.size(72.dp).clip(morph).background(mono.accent).clickable(role = Role.Button, onClick = onTogglePreview),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loading -> LevyraLoadingIndicator(Modifier.size(28.dp).semantics { contentDescription = copy.previewLoading }, mono.onAccent)
                    playing -> Icon(Icons.Rounded.Pause, copy.pausePreview, tint = mono.onAccent, modifier = Modifier.size(32.dp))
                    else -> Icon(Icons.Rounded.PlayArrow, copy.playPreview, tint = mono.onAccent, modifier = Modifier.size(32.dp))
                }
            }
            ring(62.dp, copy.save, { onDecide(DiscoveryDecision.Saved) }) { Icon(Icons.Rounded.Favorite, copy.save, tint = mono.accent, modifier = Modifier.size(26.dp)) }
            Box(Modifier.size(44.dp))
        }
        Text(
            copy.playFull, style = MaterialTheme.typography.labelLarge, color = mono.textSecondary,
            modifier = Modifier.clip(mono.pillShape).clickable(role = Role.Button, onClick = onPlayFull).padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

private val GlacierDiscPeek = 64.dp

@Composable
private fun GlacierRecord(card: DiscoveryCard, spinning: Boolean, modifier: Modifier) {
    val animated = com.luc4n3x.levyra.ui.LocalAnimationsEnabled.current
    val angle = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(spinning && animated) {
        if (!(spinning && animated)) {
            angle.stop()
            return@LaunchedEffect
        }
        while (true) {
            angle.animateTo(angle.value + 360f, tween(3200, easing = LinearEasing))
            angle.snapTo(angle.value % 360f)
        }
    }
    val lift by androidx.compose.animation.core.animateDpAsState(if (spinning) 0.dp else 18.dp, label = "glacier-record-lift")
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val diameter = minOf(maxWidth * 0.78f, maxHeight)
        Box(
            Modifier.offset { IntOffset(0, lift.roundToPx()) }.size(diameter).graphicsLayer { rotationZ = angle.value }
                .drawBehind {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f
                    drawCircle(Color(0xFF0B0C0E), radius, center)
                    var groove = radius * 0.96f
                    while (groove > radius * 0.4f) {
                        drawCircle(Color.White.copy(alpha = 0.045f), groove, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
                        groove -= radius * 0.035f
                    }
                    drawArc(
                        Brush.sweepGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0f)), center),
                        0f, 360f, true
                    )
                    drawCircle(com.luc4n3x.levyra.ui.theme.MonoDesign.accent, radius * 0.36f, center)
                },
            contentAlignment = Alignment.Center
        ) {
            DiscoveryArtwork(card, Modifier.fillMaxSize(0.32f).clip(CircleShape), highRes = false)
            Box(Modifier.size(8.dp).clip(CircleShape).background(com.luc4n3x.levyra.ui.theme.MonoDesign.base))
        }
    }
}

@Composable
private fun GlacierSleeve(
    card: DiscoveryCard,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    request: DiscoveryRequest,
    artSide: Dp,
    preview: DiscoveryPreviewStatus?,
    onTogglePreview: (() -> Unit)?,
    modifier: Modifier
) {
    Box(
        modifier.fillMaxWidth().height(artSide + DiscoveryCardChrome).graphicsLayer { shadowElevation = 24.dp.toPx(); shape = look.cardShape; clip = true }
            .background(com.luc4n3x.levyra.ui.theme.MonoDesign.surface)
            .border(1.dp, com.luc4n3x.levyra.ui.theme.MonoDesign.hairlineStrong, look.cardShape)
    ) {
        DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = true)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f))))
        if (showsDistance(request)) BubbleDistanceBadge(card.distance, music, Color.Black.copy(alpha = 0.45f), Color.White, Modifier.align(Alignment.TopEnd).padding(16.dp))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            com.luc4n3x.levyra.ui.MonoOverline(discoveryReasonLabel(card, copy, music), color = com.luc4n3x.levyra.ui.theme.MonoDesign.accent)
            Text(card.track.title, style = look.titleStyle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(card.track.artist, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            DiscoveryPreviewBadge(preview, copy, Color.White, onTogglePreview)
        }
    }
}

@Composable
private fun AtelierDiscoveryRecord(card: DiscoveryCard, spinning: Boolean, modifier: Modifier) {
    val animated = com.luc4n3x.levyra.ui.LocalAnimationsEnabled.current
    val angle = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(spinning && animated) {
        if (!(spinning && animated)) {
            angle.stop()
            return@LaunchedEffect
        }
        while (true) {
            angle.animateTo(angle.value + 360f, tween(4200, easing = LinearEasing))
            angle.snapTo(angle.value % 360f)
        }
    }
    val lift by androidx.compose.animation.core.animateDpAsState(if (spinning) 0.dp else 22.dp, label = "atelier-discovery-lift")
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val diameter = minOf(maxWidth * 0.74f, maxHeight)
        com.luc4n3x.levyra.ui.AtelierVinyl(card.track, Modifier.offset { IntOffset(0, lift.roundToPx()) }.size(diameter).graphicsLayer { rotationZ = angle.value })
    }
}

@Composable
private fun AtelierDiscoveryPoster(
    card: DiscoveryCard,
    look: DiscoveryLook,
    copy: DiscoveryCopy,
    music: SmartMusicCopy,
    request: DiscoveryRequest,
    artSide: Dp,
    preview: DiscoveryPreviewStatus?,
    onTogglePreview: (() -> Unit)?,
    modifier: Modifier
) {
    val paper = com.luc4n3x.levyra.ui.AtelierPaper
    val ink = com.luc4n3x.levyra.ui.AtelierInk
    Box(
        modifier.fillMaxWidth().height(artSide + DiscoveryCardChrome)
            .graphicsLayer {
                shadowElevation = 28.dp.toPx()
                shape = look.cardShape
                clip = true
            }
            .background(paper)
            .padding(9.dp)
            .border(1.dp, ink.copy(alpha = 0.5f))
    ) {
        DiscoveryArtwork(card, Modifier.fillMaxSize(), highRes = true)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.42f to ink.copy(alpha = 0f), 1f to ink.copy(alpha = 0.94f))))
        com.luc4n3x.levyra.ui.AtelierPosterStamp(discoveryReasonLabel(card, copy, music), Modifier.align(Alignment.TopStart).padding(14.dp))
        if (showsDistance(request)) BubbleDistanceBadge(card.distance, music, Color.Black.copy(alpha = 0.5f), paper, Modifier.align(Alignment.TopEnd).padding(14.dp))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val album = card.track.album.takeUnless { discoveryTitleKey(it) == discoveryTitleKey(card.track.title) }.orEmpty()
            val meta = listOf(album, card.track.year).filter(String::isNotBlank).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(meta, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 13.sp, color = paper.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(card.track.title, style = look.titleStyle, color = paper, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(card.track.artist, style = MaterialTheme.typography.bodyLarge, color = paper.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DiscoveryPreviewBadge(preview, copy, paper, onTogglePreview)
            }
        }
    }
}

@Composable
private fun AtelierDiscoveryStamp(offset: Float, threshold: Float, copy: DiscoveryCopy) {
    val strength = (offset.absoluteValue / threshold).coerceIn(0f, 1f)
    if (strength < 0.12f) return
    val saving = offset > 0f
    val ink = if (saving) com.luc4n3x.levyra.ui.theme.AtelierDesign.accentBright else Color(0xFFD2452F)
    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = if (saving) Alignment.TopStart else Alignment.TopEnd) {
        Text(
            (if (saving) copy.save else copy.skip).uppercase(),
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = 4.sp, color = ink,
            modifier = Modifier.padding(horizontal = 28.dp)
                .graphicsLayer {
                    alpha = strength
                    rotationZ = if (saving) -14f else 14f
                    scaleX = 0.8f + 0.2f * strength
                    scaleY = 0.8f + 0.2f * strength
                }
                .border(4.dp, ink, RoundedCornerShape(6.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AtelierDiscoveryControls(
    canUndo: Boolean,
    playing: Boolean,
    loading: Boolean,
    copy: DiscoveryCopy,
    onDecide: (DiscoveryDecision) -> Unit,
    onUndo: () -> Unit,
    onTogglePreview: () -> Unit,
    onPlayFull: () -> Unit
) {
    val design = com.luc4n3x.levyra.ui.theme.AtelierDesign
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            com.luc4n3x.levyra.ui.AtelierHardwareKey(copy.undo, lit = false, onClick = onUndo, modifier = Modifier.weight(0.8f).height(52.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = if (canUndo) design.textSecondary else design.textFaint, modifier = Modifier.size(20.dp))
            }
            com.luc4n3x.levyra.ui.AtelierHardwareKey(copy.skip, lit = false, onClick = { onDecide(DiscoveryDecision.Dismissed) }, modifier = Modifier.weight(1f).height(60.dp)) {
                Icon(Icons.Rounded.Close, null, tint = design.text, modifier = Modifier.size(26.dp))
            }
            com.luc4n3x.levyra.ui.AtelierHardwareKey(
                if (playing) copy.pausePreview else copy.playPreview, lit = playing, busy = loading, onClick = onTogglePreview,
                modifier = Modifier.weight(1.3f).height(68.dp)
            ) { com.luc4n3x.levyra.ui.AtelierPlayGlyph(playing, 30.dp) }
            com.luc4n3x.levyra.ui.AtelierHardwareKey(copy.save, lit = false, onClick = { onDecide(DiscoveryDecision.Saved) }, modifier = Modifier.weight(1f).height(60.dp)) {
                Icon(Icons.Rounded.Favorite, null, tint = design.accentBright, modifier = Modifier.size(26.dp))
            }
        }
        com.luc4n3x.levyra.ui.AtelierTextAction(copy.playFull, onPlayFull)
    }
}

@Composable
private fun PrismDiscoveryControls(
    canUndo: Boolean,
    playing: Boolean,
    loading: Boolean,
    copy: DiscoveryCopy,
    onDecide: (DiscoveryDecision) -> Unit,
    onUndo: () -> Unit,
    onTogglePreview: () -> Unit,
    onPlayFull: () -> Unit
) {
    val edge = Brush.linearGradient(
        listOf(com.luc4n3x.levyra.ui.theme.LevyraPink.copy(alpha = 0.8f), com.luc4n3x.levyra.ui.theme.LevyraViolet.copy(alpha = 0.5f))
    )
    val glyph = if (LevyraIsLight) LevyraText else Color.White
    @Composable
    fun key(size: Dp, label: String, onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
        val shape = com.luc4n3x.levyra.ui.theme.PrismDesign.cut(14.dp)
        Box(
            Modifier.size(size).clip(shape).background(glyph.copy(alpha = 0.06f)).border(1.dp, edge, shape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { content() }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            key(46.dp, copy.undo, onUndo, canUndo) {
                Icon(Icons.AutoMirrored.Rounded.Undo, copy.undo, tint = glyph.copy(alpha = if (canUndo) 0.8f else 0.3f), modifier = Modifier.size(20.dp))
            }
            key(64.dp, copy.skip, { onDecide(DiscoveryDecision.Dismissed) }) {
                Icon(Icons.Rounded.Close, copy.skip, tint = glyph, modifier = Modifier.size(28.dp))
            }
            Box(
                Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = if (playing) copy.pausePreview else copy.playPreview, onClick = onTogglePreview)
            ) {
                com.luc4n3x.levyra.ui.PrismPlayDisc(playing, loading, 78.dp)
            }
            key(64.dp, copy.save, { onDecide(DiscoveryDecision.Saved) }) {
                Icon(Icons.Rounded.Favorite, copy.save, tint = com.luc4n3x.levyra.ui.theme.LevyraPink, modifier = Modifier.size(28.dp))
            }
            Box(Modifier.size(46.dp))
        }
        Text(
            copy.playFull, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = glyph.copy(alpha = 0.85f),
            modifier = Modifier.clip(CircleShape).border(1.dp, edge, CircleShape).clickable(role = Role.Button, onClick = onPlayFull)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}
