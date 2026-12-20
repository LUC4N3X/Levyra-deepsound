package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.PrismPlayerLayout
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.PrismPlayDisc
import com.luc4n3x.levyra.ui.components.PlayerControlLabels
import com.luc4n3x.levyra.ui.components.formatSeekbarMillis
import com.luc4n3x.levyra.ui.components.levyraSliderFocus
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.*
import com.luc4n3x.levyra.viewmodel.PlayerPlaybackTick
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun PrismPlayerScene(
    track: Track, slots: PlayerDeckSlots, artworkCap: Dp,
    metadata: @Composable () -> Unit, transport: @Composable () -> Unit, modifier: Modifier = Modifier,
    playbackTick: StateFlow<PlayerPlaybackTick>, durationMs: Long, playing: Boolean = true, hasCanvas: Boolean = false,
    motionSuspended: Boolean = false
) {
    if (LevyraIsAtelier) {
        AtelierPlayerScene(track, slots, playing, playbackTick, durationMs, hasCanvas, metadata, transport, modifier, motionSuspended = motionSuspended)
        return
    }
    if (LevyraIsQobuz) {
        QobuzPlayerScene(track, slots, artworkCap, metadata, transport, modifier)
        return
    }
    if (LevyraIsYouTubeMusic) {
        YouTubeMusicPlayerScene(track, slots, artworkCap, playing, metadata, transport, modifier)
        return
    }
    if (LevyraIsAppleMusic) {
        AppleMusicPlayerScene(track, slots, artworkCap, playing, metadata, transport, modifier)
        return
    }
    if (LevyraIsTorque) {
        TorquePlayerScene(track, slots, metadata, transport, modifier)
        return
    }
    if (LevyraIsSpotify) {
        SpotifyPlayerScene(track, slots, artworkCap, metadata, transport, modifier)
        return
    }
    if (LevyraIsIvory) {
        IvoryPlayerScene(track, slots, artworkCap, metadata, transport, modifier)
        return
    }
    val focus = activePrismSettings.playerLayout == PrismPlayerLayout.Focus
    BoxWithConstraints(modifier.statusBarsPadding().navigationBarsPadding()) {
        val artSize = minOf(maxWidth - PrismDesign.gutter * 2, maxHeight * if (focus) 0.5f else 0.44f, artworkCap)
        val viewport = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = PrismDesign.gutter)) {
            Column(Modifier.fillMaxWidth().heightIn(min = viewport), verticalArrangement = Arrangement.SpaceBetween) {
                slots.header()
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    slots.stage(track, Modifier.size(artSize), PrismDesign.artworkCorner)
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (focus) 14.dp else 6.dp)) {
                    if (focus) {
                        slots.progress(PlayerProgressStyle.Classic)
                        metadata()
                    } else {
                        metadata()
                        slots.engagement(track)
                        slots.progress(PlayerProgressStyle.Classic)
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { transport() }
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    slots.dock(track)
                    if (focus) slots.engagement(track)
                }
            }
        }
    }
}

@Composable
internal fun PrismTransport(
    playing: Boolean, resolving: Boolean, shuffle: Boolean, repeat: RepeatMode,
    labels: PlayerControlLabels, onShuffle: () -> Unit, onPrevious: () -> Unit,
    onToggle: () -> Unit, onNext: () -> Unit, onRepeat: () -> Unit, modifier: Modifier = Modifier
) {
    if (LevyraIsAtelier) {
        AtelierTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (LevyraIsMono) {
        MonoTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (LevyraIsTorque) {
        TorqueTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (LevyraIsQobuz) {
        QobuzTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (LevyraIsYouTubeMusic) {
        YouTubeMusicTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (PlayerAppleMusicStyle) {
        AppleMusicTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (LevyraIsSpotify) {
        SpotifyTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    if (LevyraIsIvory) {
        IvoryTransport(playing, resolving, shuffle, repeat, labels, onShuffle, onPrevious, onToggle, onNext, onRepeat, modifier)
        return
    }
    Row(modifier.fillMaxWidth().heightIn(min = 88.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        PrismModeButton(Icons.Rounded.Shuffle, labels.shuffle, shuffle, onShuffle)
        IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipPrevious, labels.previous, tint = LevyraText, modifier = Modifier.size(38.dp))
        }
        PrismPlayDisc(
            playing, resolving, 76.dp,
            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onToggle)
                .semantics { contentDescription = if (playing) labels.pause else labels.play }
        )
        IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipNext, labels.next, tint = LevyraText, modifier = Modifier.size(38.dp))
        }
        PrismModeButton(if (repeat == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, labels.repeat, repeat != RepeatMode.Off, onRepeat)
    }
}

@Composable
private fun PrismModeButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).toggleable(value = active, role = Role.Switch, onValueChange = { onClick() }),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = if (active) LevyraCyan else LevyraMuted, modifier = Modifier.size(24.dp))
        if (active) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(4.dp).clip(CircleShape).background(LevyraCyan))
    }
}

@Composable
internal fun PrismSeekbar(positionMs: Long, bufferedMs: Long, durationMs: Long, onSeek: (Float) -> Unit, modifier: Modifier = Modifier, playing: Boolean = true, motionActive: Boolean = true) {
    if (LevyraIsAtelier) {
        AtelierSeekbar(positionMs, durationMs, onSeek, modifier, playing, motionActive)
        return
    }
    if (LevyraIsMono) {
        MonoSeekbar(positionMs, durationMs, onSeek, modifier, playing && motionActive)
        return
    }
    if (LevyraIsTorque) {
        TorqueStrip(positionMs, durationMs, onSeek, modifier)
        return
    }
    if (LevyraIsQobuz) {
        QobuzSeekbar(positionMs, durationMs, onSeek, modifier)
        return
    }
    if (LevyraIsYouTubeMusic) {
        YouTubeMusicSeekbar(positionMs, bufferedMs, durationMs, onSeek, modifier)
        return
    }
    if (PlayerAppleMusicStyle) {
        AppleMusicSeekbar(positionMs, bufferedMs, durationMs, onSeek, modifier)
        return
    }
    if (LevyraIsSpotify) {
        SpotifySeekbar(positionMs, bufferedMs, durationMs, onSeek, modifier)
        return
    }
    if (LevyraIsIvory) {
        IvorySeekbar(positionMs, bufferedMs, durationMs, onSeek, modifier)
        return
    }
    PrismDefaultSeekbar(positionMs, bufferedMs, durationMs, onSeek, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrismDefaultSeekbar(positionMs: Long, bufferedMs: Long, durationMs: Long, onSeek: (Float) -> Unit, modifier: Modifier) {
    var dragging by remember(durationMs) { mutableStateOf<Float?>(null) }
    val fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val sliderState = rememberSliderState(value = dragging ?: fraction, trackRange = 0f..1f)
    val seekLabel = LocalLevyraStrings.current.gestureActionSeek
    val trackShape = RoundedCornerShape(PrismDesign.seekbarHeight)
    SideEffect { sliderState.value = dragging ?: fraction }
    Column(modifier.fillMaxWidth()) {
        Slider(
            state = sliderState, onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let(onSeek); dragging = null },
            enabled = durationMs > 0L, modifier = Modifier.levyraSliderFocus().fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = seekLabel },
            thumb = { Box(Modifier.size(if (dragging != null) 18.dp else 12.dp).clip(CircleShape).background(LevyraText)) },
            track = { state ->
                Box(Modifier.fillMaxWidth().height(PrismDesign.seekbarHeight).clip(trackShape).background(PrismAccent.Hairline)) {
                    val buffered = if (durationMs > 0L) (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(buffered).fillMaxHeight().background(LevyraText.copy(alpha = 0.10f)))
                    Box(Modifier.fillMaxWidth(state.value.coerceIn(0f, 1f)).fillMaxHeight().clip(trackShape).background(PrismAccent.gradient()))
                }
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatSeekbarMillis(dragging?.let { (durationMs * it).toLong() } ?: positionMs), style = MaterialTheme.typography.labelMedium, color = LevyraMuted)
            Text(formatSeekbarMillis(durationMs), style = MaterialTheme.typography.labelMedium, color = LevyraMuted)
        }
    }
}
