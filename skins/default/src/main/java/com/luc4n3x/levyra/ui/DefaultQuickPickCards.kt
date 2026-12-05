package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.components.LevyraNowPlayingBadge
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign

private val QuickPickPillHeight = 64.dp
private val QuickPickPillWidth = 264.dp
private val QuickPickPillGap = 8.dp
private val QuickPickPillShape = RoundedCornerShape(16.dp)
private const val QUICK_PICK_ROWS = 2

@Composable
internal fun DefaultQuickPickCards(
    tracks: List<Track>,
    currentId: String?,
    isPlaying: Boolean,
    isResolving: Boolean,
    onPlay: (Track) -> Unit,
    onTrackActions: ((Track) -> Unit)?
) {
    LazyHorizontalGrid(
        rows = GridCells.Fixed(QUICK_PICK_ROWS),
        modifier = Modifier.fillMaxWidth().height(QuickPickPillHeight * QUICK_PICK_ROWS + QuickPickPillGap),
        horizontalArrangement = Arrangement.spacedBy(QuickPickPillGap),
        verticalArrangement = Arrangement.spacedBy(QuickPickPillGap),
        contentPadding = PaddingValues(horizontal = LevyraHomeDesign.HorizontalInset)
    ) {
        items(tracks, key = { "quick-pick-${LevyraPersonalOrbit.identityKey(it)}" }, contentType = { "home-quick-pick-pill" }) { track ->
            val current = track.id == currentId
            DefaultQuickPickPill(
                track = track,
                isCurrent = current,
                isPlaying = isPlaying && current,
                isResolving = isResolving && current,
                onPlay = { onPlay(track) },
                onActions = onTrackActions?.let { actions -> { actions(track) } }
            )
        }
    }
}

@Composable
private fun DefaultQuickPickPill(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isResolving: Boolean,
    onPlay: () -> Unit,
    onActions: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    val strings = LocalLevyraStrings.current
    Row(
        modifier = Modifier
            .width(QuickPickPillWidth)
            .fillMaxHeight()
            .clip(QuickPickPillShape)
            .background(if (isCurrent) scheme.secondaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.6f))
            .levyraPressable(
                onClick = onPlay,
                pressedScale = LevyraPressScale.Row,
                role = Role.Button,
                onLongClick = onActions,
                onLongClickLabel = strings.songOptions
            )
            .semantics(mergeDescendants = true) { contentDescription = "${track.title}, ${track.artist}" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(QuickPickPillHeight)) {
            CoverImage(track = track, modifier = Modifier.fillMaxSize(), highRes = false)
            if (isCurrent) {
                LevyraNowPlayingBadge(
                    isPlaying = isPlaying,
                    isResolving = isResolving,
                    size = 22.dp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            LevyraMediaTitle(
                text = track.title,
                explicit = track.explicit,
                color = if (isCurrent) scheme.onSecondaryContainer else scheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                marqueeEnabled = false
            )
            Text(
                text = track.artist,
                color = if (isCurrent) scheme.onSecondaryContainer.copy(alpha = 0.75f) else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
