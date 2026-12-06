package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.desktop.core.storage.DownloadData
import com.luc4n3x.levyra.desktop.core.storage.DownloadRecord
import com.luc4n3x.levyra.desktop.core.storage.DownloadStatus
import com.luc4n3x.levyra.ui.i18n.downloadProgressCopy
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal data class DesktopDownloadSummary(
    val completed: Int,
    val failed: Int,
    val total: Int,
    val overallPercent: Int
)

internal fun extendDesktopDownloadSession(session: Set<String>, records: List<DownloadRecord>): Set<String> {
    val active = records.filter { it.isActive }.mapTo(HashSet()) { it.id }
    return if (active.isEmpty()) emptySet() else session + active
}

internal fun desktopDownloadSummary(records: List<DownloadRecord>, session: Set<String>): DesktopDownloadSummary? {
    val byId = records.associateBy { it.id }
    val active = session.mapNotNull { byId[it] }.filter { it.isActive }
    if (active.isEmpty()) return null
    val finished = session.count { id -> byId[id]?.isActive != true }
    val activeProgress = active.sumOf { (it.progress * 100).roundToInt().coerceIn(0, 100) }
    return DesktopDownloadSummary(
        completed = session.count { byId[it]?.status == DownloadStatus.COMPLETED },
        failed = session.count { byId[it]?.status == DownloadStatus.FAILED },
        total = session.size,
        overallPercent = ((finished * 100 + activeProgress) / session.size).coerceIn(0, 99)
    )
}

@Composable
fun BoxScope.DownloadProgressCapsule(
    downloads: DownloadData,
    bottomPadding: Dp,
    onOpenDownloads: () -> Unit
) {
    var session by remember { mutableStateOf(emptySet<String>()) }
    val nextSession = remember(downloads.records, session) { extendDesktopDownloadSession(session, downloads.records) }
    LaunchedEffect(nextSession) { session = nextSession }
    val summary = remember(downloads.records, nextSession) { desktopDownloadSummary(downloads.records, nextSession) }
    val lastSummary = remember { arrayOfNulls<DesktopDownloadSummary>(1) }
    if (summary != null) lastSummary[0] = summary
    val shown = summary ?: lastSummary[0]

    val strings = LocalStrings.current
    val copy = remember(strings.languageCode) { downloadProgressCopy(strings.languageCode) }
    val colors = MaterialTheme.colorScheme
    val margin = with(LocalDensity.current) { 18.dp.roundToPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var anchorLeft by remember { mutableStateOf(rtl) }
    var containerWidth by remember { mutableIntStateOf(0) }
    var capsuleWidth by remember { mutableIntStateOf(0) }
    val x = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var settleRequest by remember { mutableIntStateOf(0) }
    val targetX = if (anchorLeft) margin.toFloat() else (containerWidth - capsuleWidth - margin).toFloat()
    LaunchedEffect(targetX, settleRequest) {
        if (dragging || containerWidth == 0 || capsuleWidth == 0) return@LaunchedEffect
        if (placed) {
            x.animateTo(targetX, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
        } else {
            x.snapTo(targetX)
            placed = true
        }
    }
    val scope = rememberCoroutineScope()
    val overall by animateFloatAsState((shown?.overallPercent ?: 0) / 100f, tween(300), label = "desktopDownloadCapsule")

    Box(
        Modifier
            .matchParentSize()
            .onSizeChanged { containerWidth = it.width }
    ) {
        AnimatedVisibility(
            visible = summary != null,
            modifier = Modifier
                .align(AbsoluteAlignment.BottomLeft)
                .padding(bottom = bottomPadding)
                .absoluteOffset { IntOffset(x.value.roundToInt(), 0) }
                .graphicsLayer { alpha = if (placed) 1f else 0f },
            enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.7f),
            exit = fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.7f)
        ) {
            val current = shown ?: return@AnimatedVisibility
            val description = buildList {
                add(copy.total(current.overallPercent))
                add(copy.downloadedOf(current.completed, current.total))
                if (current.failed > 0) add(copy.failed(current.failed))
            }.joinToString(", ")
            Surface(
                onClick = onOpenDownloads,
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .onSizeChanged { capsuleWidth = it.width }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(containerWidth, capsuleWidth) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                anchorLeft = (x.value + capsuleWidth / 2f) * 2 < containerWidth
                                settleRequest++
                            },
                            onDragCancel = {
                                dragging = false
                                settleRequest++
                            }
                        ) { change, amount ->
                            change.consume()
                            val next = (x.value + amount).coerceIn(0f, (containerWidth - capsuleWidth).coerceAtLeast(0).toFloat())
                            scope.launch { x.snapTo(next) }
                        }
                    }
                    .semantics {
                        contentDescription = description
                        onClick(label = copy.openDownloads) { onOpenDownloads(); true }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .padding(start = 6.dp, end = 14.dp)
                        .clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { overall },
                            modifier = Modifier.size(30.dp),
                            color = colors.primary,
                            trackColor = colors.primary.copy(alpha = 0.18f),
                            strokeWidth = 3.dp
                        )
                        Icon(OfflineIcons.Download, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                        if (current.failed > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .background(colors.error, CircleShape)
                            )
                        }
                    }
                    Text("${current.overallPercent}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (current.total > 1) {
                        Text(
                            "${current.completed}/${current.total}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
