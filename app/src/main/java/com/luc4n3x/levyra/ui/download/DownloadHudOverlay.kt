package com.luc4n3x.levyra.ui.download

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.OfflineDownloadTask
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.downloadProgressCopy
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val PLAYER_CAPSULE_BAND = 0.4f

internal enum class DownloadCapsuleSide { Unset, Left, Right }

internal fun downloadCapsuleSideAfterDrag(capsuleCenterX: Int, containerWidth: Int): DownloadCapsuleSide =
    if (capsuleCenterX * 2 < containerWidth) DownloadCapsuleSide.Left else DownloadCapsuleSide.Right

internal fun downloadCapsuleFraction(y: Int, top: Int, range: Int, fallback: Float): Float =
    if (range <= 0) fallback else ((y - top).toFloat() / range).coerceIn(0f, 1f)

internal fun downloadCapsuleOffset(
    side: DownloadCapsuleSide,
    fraction: Float,
    container: IntSize,
    capsule: IntSize,
    margin: Int,
    top: Int,
    bottomLimit: Int
): IntOffset {
    val x = if (side == DownloadCapsuleSide.Left) margin else container.width - capsule.width - margin
    val range = (bottomLimit - capsule.height - top).coerceAtLeast(0)
    return IntOffset(x.coerceAtLeast(0), top + (range * fraction.coerceIn(0f, 1f)).roundToInt())
}

@Composable
internal fun DownloadHudOverlay(
    visible: Boolean,
    overPlayer: Boolean,
    playerTopReserve: Dp,
    bottomReserve: Dp,
    animationsEnabled: Boolean,
    queue: List<OfflineDownloadTask>,
    savedTrackIds: Set<String>,
    onOpenDownloads: () -> Unit,
    onCancelAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = remember(queue) { activeHudTasks(queue) }
    val failedKeys = remember(queue) { failedHudTaskKeys(queue) }
    var sessionPairs by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val session = remember(sessionPairs, active) {
        extendDownloadSession(sessionPairs.chunked(2).associate { it[0] to it[1] }, active)
    }
    LaunchedEffect(session) { sessionPairs = session.flatMap { (key, trackId) -> listOf(key, trackId) } }
    val snapshot = remember(active, session, savedTrackIds, failedKeys) {
        downloadHudSnapshot(active, session, savedTrackIds, failedKeys)
    }
    val lastSnapshot = remember { arrayOfNulls<DownloadHudSnapshot>(1) }
    if (snapshot != null) lastSnapshot[0] = snapshot
    val shown = snapshot ?: lastSnapshot[0]
    val show = visible && snapshot != null

    var minimized by rememberSaveable { mutableStateOf(false) }
    var expandedOverPlayer by rememberSaveable { mutableStateOf(false) }
    var side by rememberSaveable { mutableStateOf(DownloadCapsuleSide.Unset) }
    var fraction by rememberSaveable { mutableFloatStateOf(1f) }
    LaunchedEffect(overPlayer) { if (!overPlayer) expandedOverPlayer = false }
    val compact = minimized || (overPlayer && !expandedOverPlayer)
    var container by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .onSizeChanged { container = it }
    ) {
        AnimatedVisibility(
            visible = show && !compact,
            modifier = Modifier
                .align(if (overPlayer) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(top = if (overPlayer) playerTopReserve else 0.dp, bottom = if (overPlayer) 0.dp else bottomReserve)
                .widthIn(max = 560.dp),
            enter = if (animationsEnabled) {
                fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.9f, transformOrigin = TransformOrigin(0.5f, if (overPlayer) 0f else 1f))
            } else {
                EnterTransition.None
            },
            exit = if (animationsEnabled) {
                fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.9f, transformOrigin = TransformOrigin(0.5f, if (overPlayer) 0f else 1f))
            } else {
                ExitTransition.None
            }
        ) {
            shown?.let {
                DownloadProgressHud(
                    snapshot = it,
                    onOpenDownloads = onOpenDownloads,
                    onCancelAll = onCancelAll,
                    onMinimize = {
                        minimized = true
                        expandedOverPlayer = false
                    }
                )
            }
        }
        val density = LocalDensity.current
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        DownloadHudCapsule(
            visible = show && compact,
            snapshot = shown,
            container = container,
            side = if (side != DownloadCapsuleSide.Unset) side else if (rtl) DownloadCapsuleSide.Left else DownloadCapsuleSide.Right,
            fraction = fraction,
            top = with(density) { (if (overPlayer) playerTopReserve else 8.dp).roundToPx() },
            bottomLimit = if (overPlayer) {
                (container.height * PLAYER_CAPSULE_BAND).roundToInt()
            } else {
                container.height - with(density) { bottomReserve.roundToPx() }
            },
            animationsEnabled = animationsEnabled,
            onMoved = { movedSide, movedFraction ->
                side = movedSide
                fraction = movedFraction
            },
            onExpand = {
                minimized = false
                if (overPlayer) expandedOverPlayer = true
            },
            onOpenDownloads = onOpenDownloads,
            modifier = Modifier.align(AbsoluteAlignment.TopLeft)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadHudCapsule(
    visible: Boolean,
    snapshot: DownloadHudSnapshot?,
    container: IntSize,
    side: DownloadCapsuleSide,
    fraction: Float,
    top: Int,
    bottomLimit: Int,
    animationsEnabled: Boolean,
    onMoved: (DownloadCapsuleSide, Float) -> Unit,
    onExpand: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { downloadProgressCopy(strings.code) }
    val colors = MaterialTheme.colorScheme
    val margin = with(LocalDensity.current) { 12.dp.roundToPx() }
    var capsule by remember { mutableStateOf(IntSize.Zero) }
    val position = remember { Animatable(IntOffset.Zero, IntOffset.VectorConverter) }
    var placed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var settleRequest by remember { mutableIntStateOf(0) }
    val target = downloadCapsuleOffset(side, fraction, container, capsule, margin, top, bottomLimit)
    LaunchedEffect(target, settleRequest) {
        if (dragging || capsule == IntSize.Zero || container == IntSize.Zero) return@LaunchedEffect
        if (placed && animationsEnabled) {
            position.animateTo(target, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
        } else {
            position.snapTo(target)
            placed = true
        }
    }
    val scope = rememberCoroutineScope()
    val latestFraction by rememberUpdatedState(fraction)
    val latestOnMoved by rememberUpdatedState(onMoved)
    val range = (bottomLimit - capsule.height - top).coerceAtLeast(0)
    val settle: () -> Unit = {
        dragging = false
        val released = position.value
        latestOnMoved(
            downloadCapsuleSideAfterDrag(released.x + capsule.width / 2, container.width),
            downloadCapsuleFraction(released.y, top, range, latestFraction)
        )
        settleRequest++
    }
    val overall by animateFloatAsState(
        targetValue = (snapshot?.overallProgress ?: 0) / 100f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "downloadCapsuleOverall"
    )
    AnimatedVisibility(
        visible = visible && snapshot != null,
        modifier = modifier
            .absoluteOffset { position.value }
            .graphicsLayer { alpha = if (placed) 1f else 0f },
        enter = if (animationsEnabled) fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.6f) else EnterTransition.None,
        exit = if (animationsEnabled) fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.6f) else ExitTransition.None
    ) {
        val current = snapshot ?: return@AnimatedVisibility
        val summary = buildList {
            add(copy.total(current.overallProgress))
            add(copy.downloadedOf(current.completed, current.total))
            if (current.failed > 0) add(copy.failed(current.failed))
        }.joinToString(", ")
        Surface(
            onClick = onExpand,
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .onSizeChanged { capsule = it }
                .pointerInput(container, top, bottomLimit, capsule.height) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = settle,
                        onDragCancel = settle
                    ) { change, amount ->
                        change.consume()
                        val next = IntOffset(
                            (position.value.x + amount.x).roundToInt().coerceIn(0, (container.width - capsule.width).coerceAtLeast(0)),
                            (position.value.y + amount.y).roundToInt().coerceIn(top, top + range)
                        )
                        scope.launch { position.snapTo(next) }
                    }
                }
                .semantics {
                    contentDescription = summary
                    onClick(label = copy.showDetails) { onExpand(); true }
                    customActions = listOf(CustomAccessibilityAction(copy.openDownloads) { onOpenDownloads(); true })
                }
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(start = 6.dp, end = 14.dp)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator(
                        progress = { overall },
                        modifier = Modifier.size(36.dp),
                        color = colors.primary,
                        trackColor = colors.primary.copy(alpha = 0.18f)
                    )
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    if (current.failed > 0) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .background(colors.error, CircleShape)
                        )
                    }
                }
                Text(
                    text = "${current.overallProgress}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (current.total > 1) {
                    Text(
                        text = "${current.completed}/${current.total}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
