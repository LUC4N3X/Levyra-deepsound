package com.luc4n3x.levyra.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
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
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign

private val QuickPickRowHeight = 64.dp
private val QuickPickThumbSize = 52.dp
private val QuickPickColumnPeek = 40.dp
private val QuickPickColumnMaxWidth = 420.dp
private const val QUICK_PICK_ROWS = 4

@Composable
internal fun DefaultQuickPickCards(
    tracks: List<Track>,
    currentId: String?,
    isPlaying: Boolean,
    isResolving: Boolean,
    onPlay: (Track) -> Unit,
    onTrackActions: ((Track) -> Unit)?
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val columnWidth = (screenWidth - LevyraHomeDesign.HorizontalInset * 2 - QuickPickColumnPeek).coerceAtMost(QuickPickColumnMaxWidth)
    val rows = tracks.size.coerceIn(1, QUICK_PICK_ROWS)
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        modifier = Modifier.fillMaxWidth().height(QuickPickRowHeight * rows),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = LevyraHomeDesign.HorizontalInset)
    ) {
        items(tracks, key = { "quick-pick-${LevyraPersonalOrbit.identityKey(it)}" }, contentType = { "home-quick-pick-row" }) { track ->
            val current = track.id == currentId
            DefaultQuickPickRow(
                track = track,
                isCurrent = current,
                isPlaying = isPlaying && current,
                isResolving = isResolving && current,
                onPlay = { onPlay(track) },
                onActions = onTrackActions?.let { actions -> { actions(track) } },
                modifier = Modifier.width(columnWidth)
            )
        }
    }
}

@Composable
private fun DefaultQuickPickRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isResolving: Boolean,
    onPlay: () -> Unit,
    onActions: (() -> Unit)?,
    modifier: Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val strings = LocalLevyraStrings.current
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(LevyraCardDesign.ThumbShape)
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
        Box(Modifier.size(QuickPickThumbSize).clip(LevyraCardDesign.ThumbShape)) {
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
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            LevyraMediaTitle(
                text = track.title,
                explicit = track.explicit,
                color = if (isCurrent) scheme.primary else scheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                marqueeEnabled = false
            )
            Text(
                text = track.artist,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onActions != null) {
            IconButton(onClick = onActions, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = strings.songOptions, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}
