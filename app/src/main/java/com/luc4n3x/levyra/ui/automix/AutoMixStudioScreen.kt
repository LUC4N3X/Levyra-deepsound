@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.luc4n3x.levyra.ui.automix

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.luc4n3x.levyra.ui.i18n.AutoMixCopy
import com.luc4n3x.levyra.ui.i18n.AutoMixLabel
import com.luc4n3x.levyra.ui.i18n.AutoMixStudioLabel
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.autoMixCopy
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val StudioCardShape = RoundedCornerShape(24.dp)
private val LaneShape = RoundedCornerShape(16.dp)

private class LaneMarker(val seconds: Double, val color: Color)

@Composable
internal fun AutoMixStudioHost(viewModel: LevyraViewModel, enter: EnterTransition, exit: ExitTransition) {
    val open by viewModel.showAutoMixStudio.collectAsStateWithLifecycle()
    AnimatedVisibility(visible = open, enter = enter, exit = exit) {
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
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { autoMixCopy(strings.code) }
    val scheme = MaterialTheme.colorScheme
    val live = AutoMixMonitor.state.collectAsStateWithLifecycle()
    val frame by remember { derivedStateOf { live.value.copy(heardMixSeconds = 0.0, peakLevel = 0f) } }
    val mixing = frame.phase == AutoMixPhase.MIXING || frame.phase == AutoMixPhase.HANDOVER
    Surface(color = scheme.surface, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, strings.close, tint = scheme.onSurface)
                    }
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(AutoMixStudioLabel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = scheme.onSurface)
                        Text(copy.studioDetail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
            }
            item(key = "status") {
                StudioStatusCard(frame = frame, enabled = autoMixEnabled, copy = copy, live = live)
            }
            frame.outgoing?.let { deck ->
                item(key = "outgoing") {
                    val plan = frame.plan
                    StudioDeckCard(
                        label = copy.nowPlaying,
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
                item(key = "plan") { StudioPlanCard(plan = plan, copy = copy, live = live, mixing = mixing) }
            }
        }
    }
}

@Composable
private fun StudioStatusCard(frame: AutoMixLiveState, enabled: Boolean, copy: AutoMixCopy, live: State<AutoMixLiveState>) {
    val scheme = MaterialTheme.colorScheme
    val phase = if (enabled) frame.phase else AutoMixPhase.OFF
    val bpm by remember { derivedStateOf { live.value.currentBpm?.takeIf { it.isFinite() && it > 0 }?.roundToInt() } }
    Surface(color = scheme.surfaceContainer, shape = StudioCardShape) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BeatPulse(live = live, color = scheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    phaseLabel(phase, copy),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                bpm?.let {
                    Text("$it BPM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = scheme.primary)
                }
            }
            val analyzing = frame.analysisStatus.analyzing.size
            if (analyzing > 0) {
                Text("${copy.phaseAnalyzing} · $analyzing", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Text(
                "${copy.analysedTracks}: ${frame.analysisStatus.completed} · ${copy.neural}: ${frame.analysisStatus.neuralRuns}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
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
    deck: AutoMixDeckInfo,
    window: WindowAnalysis?,
    copy: AutoMixCopy,
    markers: List<LaneMarker>,
    loop: ClosedFloatingPointRange<Double>?,
    playhead: () -> Double
) {
    val scheme = MaterialTheme.colorScheme
    val analysis = deck.analysis
    Surface(color = scheme.surfaceContainer, shape = StudioCardShape) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))) {
                    if (deck.artworkUrl.isNotBlank()) {
                        StableRemoteArtwork(
                            url = deck.artworkUrl,
                            contentDescription = deck.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.Bold)
                    Text(deck.title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(deck.artist, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analysis?.bpm?.takeIf { it > 0 }?.let { StudioChip(String.format(Locale.US, "%.1f BPM", it)) }
                analysis?.key?.let { StudioChip("${copy.key} ${it.camelot} · ${it.label}") }
                analysis?.let { StudioChip(if (it.neural) copy.neural else copy.signal) }
                window?.grid?.let { StudioChip("${(it.confidence * 100).roundToInt()}%") }
            }
            if (window != null && window.waveform.isNotEmpty()) {
                WaveformLane(window = window, markers = markers, loop = loop, playhead = playhead, analysis = analysis)
            } else {
                Text(copy.phaseAnalyzing, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StudioChip(text: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSecondaryContainer,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun WaveformLane(
    window: WindowAnalysis,
    markers: List<LaneMarker>,
    loop: ClosedFloatingPointRange<Double>?,
    playhead: () -> Double,
    analysis: TrackAnalysis?
) {
    val scheme = MaterialTheme.colorScheme
    val waveColor = scheme.onSurfaceVariant
    val beatColor = scheme.outline
    val downbeatColor = scheme.primary
    val loopColor = scheme.tertiary
    val sectionColor = scheme.secondary
    val laneColor = scheme.surfaceContainerHighest
    val playheadColor = scheme.onSurface
    val description = analysis?.let { String.format(Locale.US, "%.1f BPM", it.bpm) } ?: ""
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(LaneShape)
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
                    val half = ((peak / 255f) * (centre - 2f)).coerceAtLeast(0.5f)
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
private fun StudioPlanCard(plan: TransitionPlan, copy: AutoMixCopy, live: State<AutoMixLiveState>, mixing: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val progress by remember { derivedStateOf { live.value.mixProgress } }
    Surface(color = scheme.surfaceContainer, shape = StudioCardShape) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(copy.transition, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioStat(copy.transition, styleLabel(plan.style, copy))
                StudioStat(copy.length, String.format(Locale.US, "%.1f s", plan.durationSeconds))
                StudioStat(copy.transitionPoint, clock(plan.outCueSeconds))
                StudioStat(
                    copy.tempoChange,
                    if (plan.style.beatSynced) {
                        String.format(Locale.US, "%+.1f%% · %.1f – %.1f BPM", plan.tempoChangePercent, plan.startBpm, plan.endBpm)
                    } else {
                        "–"
                    }
                )
                StudioStat(copy.loop, plan.loop?.let { "${it.beats} ${copy.beats}" } ?: "–")
                StudioStat(copy.beats.replaceFirstChar { it.titlecase(Locale.getDefault()) }, plan.beats.toString())
            }
            if (mixing) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                PeakMeter(live = live, color = scheme.primary, track = scheme.surfaceContainerHighest)
            }
        }
    }
}

@Composable
private fun StudioStat(title: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.widthIn(min = 132.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PeakMeter(live: State<AutoMixLiveState>, color: Color, track: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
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
