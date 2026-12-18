@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.luc4n3x.levyra.ui.automix

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.automix.analysis.SectionKind
import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import com.luc4n3x.levyra.automix.analysis.WindowAnalysis
import com.luc4n3x.levyra.automix.plan.TransitionPlan
import com.luc4n3x.levyra.automix.plan.TransitionStyle
import com.luc4n3x.levyra.player.automix.AutoMixDeckInfo
import com.luc4n3x.levyra.player.automix.AutoMixLiveState
import com.luc4n3x.levyra.player.automix.AutoMixMonitor
import com.luc4n3x.levyra.player.automix.AutoMixPhase
import com.luc4n3x.levyra.ui.StableRemoteArtwork
import com.luc4n3x.levyra.ui.components.LevyraStudioTheme
import com.luc4n3x.levyra.ui.components.LevyraWavyProgress
import com.luc4n3x.levyra.ui.i18n.AutoMixCopy
import com.luc4n3x.levyra.ui.i18n.AutoMixLabel
import com.luc4n3x.levyra.ui.i18n.AutoMixStudioLabel
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.autoMixCopy
import com.luc4n3x.levyra.ui.tv.LevyraOverlayVisibility
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private class LaneMarker(val seconds: Double, val color: Color)

@Composable
internal fun AutoMixStudioHost(viewModel: LevyraViewModel, enter: EnterTransition, exit: ExitTransition, zIndex: Float) {
    val open by viewModel.showAutoMixStudio.collectAsStateWithLifecycle()
    LevyraOverlayVisibility(visible = open, zIndex = zIndex, enter = enter, exit = exit) {
        val uiState = viewModel.state.collectAsStateWithLifecycle()
        AutoMixStudioScreen(
            autoMixEnabled = uiState.value.audioSettings.autoMixEnabled,
            positionMs = { uiState.value.positionMs },
            onClose = viewModel::closeAutoMixStudio
        )
    }
}

@Composable
internal fun AutoMixStudioScreen(
    autoMixEnabled: Boolean,
    positionMs: () -> Long,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    LevyraStudioTheme {
        AutoMixStudioContent(autoMixEnabled = autoMixEnabled, positionMs = positionMs, onClose = onClose)
    }
}

@Composable
private fun AutoMixStudioContent(
    autoMixEnabled: Boolean,
    positionMs: () -> Long,
    onClose: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { autoMixCopy(strings.code) }
    val scheme = MaterialTheme.colorScheme
    val look = autoMixStudioLook()
    val live = AutoMixMonitor.state.collectAsStateWithLifecycle()
    val frame by remember { derivedStateOf { live.value.copy(heardMixSeconds = 0.0, peakLevel = 0f) } }
    val mixing = frame.phase == AutoMixPhase.MIXING || frame.phase == AutoMixPhase.HANDOVER
    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                AutoMixStudioHeader(AutoMixStudioLabel, copy.studioDetail, strings.back, onClose)
            }
            item(key = "status") {
                StudioStatusCard(frame = frame, enabled = autoMixEnabled, copy = copy, live = live, look = look, modifier = Modifier.animateItem())
            }
            frame.outgoing?.let { deck ->
                item(key = "outgoing") {
                    val plan = frame.plan
                    StudioDeckCard(
                        label = copy.nowPlaying,
                        accent = scheme.primary,
                        look = look,
                        modifier = Modifier.animateItem(),
                        deck = deck,
                        window = deck.analysis?.tail,
                        copy = copy,
                        markers = listOfNotNull(plan?.let { LaneMarker(it.outCueSeconds, scheme.primary) }),
                        loop = plan?.loop?.let { it.startSeconds..it.endSeconds },
                        playhead = {
                            val state = live.value
                            val active = state.plan
                            if (active != null && (state.phase == AutoMixPhase.MIXING || state.phase == AutoMixPhase.HANDOVER)) {
                                val unwrapped = active.outMapping.trackTime(state.heardMixSeconds)
                                active.loop?.wrap(unwrapped) ?: unwrapped
                            } else {
                                positionMs() / 1000.0
                            }
                        }
                    )
                }
            }
            frame.incoming?.let { deck ->
                item(key = "incoming") {
                    val plan = frame.plan
                    StudioDeckCard(
                        label = copy.upNext,
                        accent = scheme.tertiary,
                        look = look,
                        modifier = Modifier.animateItem(),
                        deck = deck,
                        window = deck.analysis?.head,
                        copy = copy,
                        markers = listOfNotNull(
                            plan?.let { LaneMarker(it.incomingEntrySeconds, scheme.tertiary) },
                            plan?.let { LaneMarker(it.incomingHandoverSeconds, scheme.primary) }
                        ),
                        loop = null,
                        playhead = {
                            val state = live.value
                            val active = state.plan
                            val activeMix = state.phase == AutoMixPhase.MIXING || state.phase == AutoMixPhase.HANDOVER
                            if (active != null && activeMix && state.heardMixSeconds >= active.inStartMixSeconds) {
                                active.inMapping.trackTime(state.heardMixSeconds)
                            } else {
                                Double.NaN
                            }
                        }
                    )
                }
            }
            frame.plan?.let { plan ->
                item(key = "plan") {
                    StudioPlanCard(plan = plan, copy = copy, live = live, mixing = mixing, look = look, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun StudioStatusCard(
    frame: AutoMixLiveState,
    enabled: Boolean,
    copy: AutoMixCopy,
    live: State<AutoMixLiveState>,
    look: AutoMixStudioLook,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val phase = if (enabled) frame.phase else AutoMixPhase.OFF
    val bpm by remember { derivedStateOf { live.value.currentBpm?.takeIf { it.isFinite() && it > 0 }?.roundToInt() } }
    val container = if (look.expressive) scheme.primaryContainer else scheme.surfaceContainer
    val content = if (look.expressive) scheme.onPrimaryContainer else scheme.onSurface
    val accent = if (look.expressive) scheme.onPrimaryContainer else scheme.primary
    Surface(color = container, contentColor = content, shape = look.card, modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.size(52.dp).clip(look.badge).background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    BeatPulse(live = live, color = accent, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(AutoMixLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent)
                    AnimatedContent(
                        targetState = phaseLabel(phase, copy),
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                        label = "automixPhase"
                    ) { label ->
                        Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = content)
                    }
                }
            }
            bpm?.let { value ->
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$value", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = accent)
                    Text(
                        "BPM",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = content.copy(alpha = 0.72f),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroMetric(frame.analysisStatus.completed.toString(), copy.analysedTracks, content, look, Modifier.weight(1f).fillMaxHeight())
                HeroMetric(frame.analysisStatus.neuralRuns.toString(), copy.neural, content, look, Modifier.weight(1f).fillMaxHeight())
            }
            val analyzing = frame.analysisStatus.analyzing.size
            if (analyzing > 0 && phase != AutoMixPhase.ANALYZING) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = accent, strokeWidth = 2.dp)
                    Text("${copy.phaseAnalyzing} · $analyzing", style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.8f))
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(value: String, label: String, content: Color, look: AutoMixStudioLook, modifier: Modifier) {
    Surface(color = content.copy(alpha = 0.08f), contentColor = content, shape = look.tile, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun BeatPulse(live: State<AutoMixLiveState>, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val state = live.value
        val plan = state.plan
        val mixing = plan != null && (state.phase == AutoMixPhase.MIXING || state.phase == AutoMixPhase.HANDOVER)
        val pulse = if (plan != null && mixing) beatPulse(plan.beatTimes, state.heardMixSeconds) else 0f
        val radius = size.minDimension / 2f
        drawCircle(color = color.copy(alpha = 0.22f), radius = radius)
        drawCircle(color = color, radius = radius * (0.45f + 0.55f * pulse))
    }
}

private fun beatPulse(beats: DoubleArray, time: Double): Float {
    if (beats.isEmpty()) return 0f
    var index = 0
    while (index < beats.size - 1 && beats[index + 1] <= time) index++
    val since = time - beats[index]
    if (since < 0) return 0f
    val period = if (index < beats.size - 1) beats[index + 1] - beats[index] else 0.5
    return (1.0 - since / period.coerceAtLeast(0.05)).coerceIn(0.0, 1.0).toFloat()
}

@Composable
private fun StudioDeckCard(
    label: String,
    accent: Color,
    look: AutoMixStudioLook,
    modifier: Modifier,
    deck: AutoMixDeckInfo,
    window: WindowAnalysis?,
    copy: AutoMixCopy,
    markers: List<LaneMarker>,
    loop: ClosedFloatingPointRange<Double>?,
    playhead: () -> Double
) {
    val scheme = MaterialTheme.colorScheme
    val locale = rememberStudioLocale()
    val analysis = deck.analysis
    Surface(color = scheme.surfaceContainer, shape = look.card, modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.size(64.dp).clip(look.artwork).background(scheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (deck.artworkUrl.isNotBlank()) {
                        StableRemoteArtwork(
                            url = deck.artworkUrl,
                            contentDescription = deck.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = scheme.onSurfaceVariant)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AutoMixStudioTag(label, accent, look.pill)
                        analysis?.let { result ->
                            val engine = if (result.neural) copy.neural else copy.signal
                            val confidence = window?.grid?.let { " · ${(it.confidence * 100).roundToInt()}%" } ?: ""
                            AutoMixStudioTag(engine + confidence, scheme.onSurfaceVariant, look.pill)
                        }
                    }
                    Text(deck.title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(deck.artist, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (analysis != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoMixStudioTile(
                        label = "BPM",
                        value = analysis.bpm.takeIf { it > 0 }?.let { String.format(locale, "%.1f", it) } ?: "–",
                        shape = look.tile,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        valueColor = accent
                    )
                    AutoMixStudioTile(
                        label = copy.key,
                        value = analysis.key?.camelot ?: "–",
                        shape = look.tile,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        detail = analysis.key?.label ?: ""
                    )
                }
            }
            if (window != null && window.waveform.isNotEmpty()) {
                WaveformLane(window = window, markers = markers, loop = loop, playhead = playhead, analysis = analysis, accent = accent, shape = look.lane)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = accent, strokeWidth = 2.dp)
                    Text(copy.phaseAnalyzing, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun WaveformLane(
    window: WindowAnalysis,
    markers: List<LaneMarker>,
    loop: ClosedFloatingPointRange<Double>?,
    playhead: () -> Double,
    analysis: TrackAnalysis?,
    accent: Color,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    val waveColor = scheme.onSurfaceVariant.copy(alpha = 0.6f)
    val beatColor = scheme.outline
    val downbeatColor = accent
    val loopColor = scheme.tertiary
    val sectionColor = accent
    val laneColor = scheme.surfaceContainerHigh
    val playheadColor = scheme.onSurface
    val locale = rememberStudioLocale()
    val description = analysis?.let { String.format(locale, "%.1f BPM", it.bpm) } ?: ""
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(shape)
            .semantics { contentDescription = description }
            .drawWithCache {
                val start = window.startSeconds
                val end = window.endSeconds
                val span = (end - start).coerceAtLeast(0.001)
                fun x(seconds: Double): Float = ((seconds - start) / span * size.width).toFloat()
                val sectionHeight = 6.dp.toPx()
                val waveHeight = size.height - sectionHeight
                val centre = waveHeight / 2f
                val barWidth = 2.dp.toPx()
                val step = barWidth + 1.dp.toPx()
                val columns = max(1, (size.width / step).toInt())
                val wave = Path()
                val samples = window.waveform
                for (column in 0 until columns) {
                    val from = (column.toLong() * samples.size / columns).toInt()
                    val to = max(from + 1, ((column + 1).toLong() * samples.size / columns).toInt()).coerceAtMost(samples.size)
                    var peak = 0
                    for (index in from until to) peak = max(peak, samples[index].toInt() and 0xFF)
                    val half = (peak / 255f * (centre - 2f)).coerceAtLeast(0.5f)
                    val left = column * step
                    wave.addRect(Rect(left, centre - half, left + barWidth, centre + half))
                }
                val beatPath = Path()
                val downbeatPath = Path()
                window.grid?.let { grid ->
                    var downbeat = 0
                    grid.beats.forEach { beat ->
                        if (beat < start || beat > end) return@forEach
                        while (downbeat < grid.downbeats.size && grid.downbeats[downbeat] < beat - 0.02) downbeat++
                        val isDownbeat = downbeat < grid.downbeats.size && abs(grid.downbeats[downbeat] - beat) <= 0.02
                        val target = if (isDownbeat) downbeatPath else beatPath
                        val position = x(beat)
                        target.moveTo(position, 0f)
                        target.lineTo(position, waveHeight)
                    }
                }
                val sectionRects = window.sections.map { section ->
                    val alpha = when (section.kind) {
                        SectionKind.INTRO, SectionKind.OUTRO -> 0.35f
                        SectionKind.CHORUS -> 0.9f
                        SectionKind.INSTRUMENTAL -> 0.55f
                        SectionKind.VOCAL -> 0.7f
                    }
                    Triple(x(section.startSeconds).coerceAtLeast(0f), x(section.endSeconds).coerceAtMost(size.width), alpha)
                }
                val thin = Stroke(width = 1.dp.toPx())
                val strong = Stroke(width = 1.5.dp.toPx())
                val markerWidth = 2.5.dp.toPx()
                onDrawBehind {
                    drawRect(laneColor)
                    loop?.let { region ->
                        val left = x(region.start).coerceIn(0f, size.width)
                        val right = x(region.endInclusive).coerceIn(0f, size.width)
                        drawRect(loopColor.copy(alpha = 0.22f), topLeft = Offset(left, 0f), size = Size(right - left, waveHeight))
                    }
                    drawPath(beatPath, beatColor.copy(alpha = 0.35f), style = thin)
                    drawPath(downbeatPath, downbeatColor.copy(alpha = 0.55f), style = strong)
                    drawPath(wave, waveColor)
                    sectionRects.forEach { (left, right, alpha) ->
                        if (right > left) drawRect(sectionColor.copy(alpha = alpha), topLeft = Offset(left, waveHeight), size = Size(right - left, sectionHeight))
                    }
                    markers.forEach { marker ->
                        if (marker.seconds in start..end) {
                            val position = x(marker.seconds)
                            drawLine(marker.color, Offset(position, 0f), Offset(position, waveHeight), strokeWidth = markerWidth)
                        }
                    }
                    val head = playhead()
                    if (!head.isNaN() && head in start..end) {
                        val position = x(head)
                        drawLine(playheadColor, Offset(position, 0f), Offset(position, size.height), strokeWidth = markerWidth)
                    }
                }
            }
    )
}

@Composable
private fun StudioPlanCard(
    plan: TransitionPlan,
    copy: AutoMixCopy,
    live: State<AutoMixLiveState>,
    mixing: Boolean,
    look: AutoMixStudioLook,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val locale = rememberStudioLocale()
    val progress by remember { derivedStateOf { live.value.mixProgress } }
    Surface(color = scheme.surfaceContainer, shape = look.card, modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.size(48.dp).clip(look.badge).background(scheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SwapHoriz, null, tint = scheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(copy.transition, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Text(styleLabel(plan.style, copy), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = scheme.primary)
                }
            }
            FlowRow(
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutoMixStudioTile(copy.length, String.format(locale, "%.1f s", plan.durationSeconds), look.tile, Modifier.weight(1f))
                AutoMixStudioTile(copy.transitionPoint, clock(plan.outCueSeconds), look.tile, Modifier.weight(1f))
                AutoMixStudioTile(copy.beats.replaceFirstChar { it.titlecase(locale) }, plan.beats.toString(), look.tile, Modifier.weight(1f))
                AutoMixStudioTile(copy.loop, plan.loop?.let { "${it.beats} ${copy.beats}" } ?: "–", look.tile, Modifier.weight(1f))
            }
            if (plan.style.beatSynced) {
                AutoMixStudioTile(
                    label = copy.tempoChange,
                    value = String.format(locale, "%+.1f%%", plan.tempoChangePercent),
                    shape = look.tile,
                    modifier = Modifier.fillMaxWidth(),
                    detail = String.format(locale, "%.1f – %.1f BPM", plan.startBpm, plan.endBpm)
                )
            }
            if (mixing) {
                if (look.expressive) {
                    LevyraWavyProgress(
                        progress = progress,
                        color = scheme.primary,
                        trackColor = scheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = scheme.primary,
                        trackColor = scheme.surfaceContainerHighest
                    )
                }
                PeakMeter(live = live, color = scheme.primary, track = scheme.surfaceContainerHighest, shape = look.pill)
            }
        }
    }
}

@Composable
private fun PeakMeter(live: State<AutoMixLiveState>, color: Color, track: Color, shape: Shape) {
    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp).clip(shape)) {
        drawRect(track)
        val level = live.value.peakLevel.coerceIn(0f, 1f)
        drawRect(color, size = Size(size.width * level, size.height))
    }
}

private fun clock(seconds: Double): String {
    val total = seconds.roundToInt().coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
}

private fun phaseLabel(phase: AutoMixPhase, copy: AutoMixCopy): String = when (phase) {
    AutoMixPhase.OFF -> copy.phaseOff
    AutoMixPhase.IDLE -> copy.phaseIdle
    AutoMixPhase.ANALYZING -> copy.phaseAnalyzing
    AutoMixPhase.READY -> copy.phaseReady
    AutoMixPhase.MIXING, AutoMixPhase.HANDOVER -> copy.phaseMixing
    AutoMixPhase.FALLBACK -> copy.phaseFallback
    AutoMixPhase.UNAVAILABLE -> copy.phaseUnavailable
}

internal fun styleLabel(style: TransitionStyle, copy: AutoMixCopy): String = when (style) {
    TransitionStyle.BEAT_MIX -> "Beat Mix"
    TransitionStyle.LOOP_MIX -> "Loop Mix"
    TransitionStyle.BASS_SWAP -> "Bass Swap"
    TransitionStyle.FILTER_SWEEP -> "Filter Sweep"
    TransitionStyle.PHRASE_MIX -> "Phrase Mix"
    TransitionStyle.HARMONIC_MIX -> "Harmonic Mix"
    TransitionStyle.SMART_FADE -> "Smart Fade"
    TransitionStyle.GAPLESS -> copy.gapless
    TransitionStyle.CROSSFADE -> copy.crossfade
}

@Composable
internal fun AutoMixPlayerIndicator(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val live = AutoMixMonitor.state.collectAsStateWithLifecycle()
    val style by remember {
        derivedStateOf {
            live.value.takeIf { it.phase == AutoMixPhase.MIXING || it.phase == AutoMixPhase.HANDOVER }?.plan?.style
        }
    }
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { autoMixCopy(strings.code) }
    val lastStyle = remember { arrayOfNulls<TransitionStyle>(1) }
    style?.let { lastStyle[0] = it }
    AnimatedVisibility(
        visible = style != null,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(160)),
        exit = fadeOut(animationSpec = tween(240))
    ) {
        val shown = style ?: lastStyle[0]
        Surface(
            onClick = onOpen,
            color = Color.Black.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            shape = CircleShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BeatPulse(live = live, color = Color.White, modifier = Modifier.size(8.dp))
                Text(
                    shown?.let { "$AutoMixLabel · ${styleLabel(it, copy)}" } ?: AutoMixLabel,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
