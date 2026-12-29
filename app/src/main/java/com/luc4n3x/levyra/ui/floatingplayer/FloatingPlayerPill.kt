package com.luc4n3x.levyra.ui.floatingplayer

import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.ui.components.LevyraSlider
import com.luc4n3x.levyra.ui.components.formatSeekbarMillis
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.delay

@Immutable
internal data class FloatingPlayerUiState(
    val mediaId: String,
    val title: String,
    val artworkUrl: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long
)

@Immutable
internal class FloatingPlayerActions(
    val positionMs: () -> Long,
    val togglePlay: () -> Unit,
    val seekTo: (Long) -> Unit,
    val close: () -> Unit
)

@Composable
internal fun FloatingPlayerPill(
    state: FloatingPlayerUiState,
    expanded: Boolean,
    actions: FloatingPlayerActions,
    onExpandedChange: (Boolean) -> Unit,
    onSeekArea: (Rect) -> Unit
) {
    val strings = LocalLevyraStrings.current
    Surface(
        modifier = Modifier.padding(8.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = if (expanded) Modifier.widthIn(max = 312.dp).fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingPlayerArtwork(
                state = state,
                actionLabel = if (expanded) strings.collapsePlayer else strings.expandPlayer,
                onClick = { onExpandedChange(!expanded) }
            )
            if (expanded) {
                if (state.durationMs > 0L) {
                    FloatingPlayerSeek(state, actions, onSeekArea, Modifier.weight(1f))
                } else {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                }
                FloatingPlayerButton(
                    icon = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    label = if (state.playing) strings.pause else strings.play,
                    onClick = actions.togglePlay
                )
                FloatingPlayerButton(Icons.Rounded.Close, strings.closePlayer, actions.close)
            }
        }
    }
}

@Composable
private fun FloatingPlayerArtwork(state: FloatingPlayerUiState, actionLabel: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(4.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = state.title },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        AsyncImage(
            model = state.artworkUrl.ifBlank { null },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
private fun FloatingPlayerSeek(
    state: FloatingPlayerUiState,
    actions: FloatingPlayerActions,
    onSeekArea: (Rect) -> Unit,
    modifier: Modifier
) {
    val strings = LocalLevyraStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var positionMs by remember(state) { mutableLongStateOf(state.positionMs) }
    val currentSong = remember(state.mediaId) { Any() }
    var draggedSong by remember { mutableStateOf<Any?>(null) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val shownDrag = dragFraction?.takeIf { draggedSong === currentSong }
    LaunchedEffect(state, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            positionMs = actions.positionMs()
            while (state.playing) {
                delay(POSITION_TICK_MS)
                positionMs = actions.positionMs()
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { onSeekArea(Rect()) }
    }
    val fraction = shownDrag ?: (positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    val time = formatSeekbarMillis(shownDrag?.let { (it * state.durationMs).toLong() } ?: positionMs)
    LevyraSlider(
        value = fraction,
        onValueChange = {
            if (draggedSong == null) draggedSong = currentSong
            dragFraction = it
        },
        onValueChangeFinished = {
            dragFraction?.takeIf { draggedSong === currentSong }?.let { target ->
                positionMs = (target * state.durationMs).toLong()
                actions.seekTo(positionMs)
            }
            draggedSong = null
            dragFraction = null
        },
        modifier = modifier
            .padding(start = 8.dp)
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot().roundToIntRect()
                onSeekArea(Rect(bounds.left, bounds.top, bounds.right, bounds.bottom))
            }
            .semantics {
                contentDescription = strings.gestureActionSeek
                stateDescription = time
            }
    )
    Text(
        text = time,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
        modifier = Modifier.padding(start = 8.dp)
    )
}

@Composable
private fun FloatingPlayerButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = label)
    }
}

private const val POSITION_TICK_MS = 1_000L
