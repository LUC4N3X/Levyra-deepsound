package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.luc4n3x.levyra.ui.motion.rememberCollectionHeaderProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.luc4n3x.levyra.desktop.app.ui.components.ShelfRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.state.CollectionUiState
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.CollectionCard
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.ErrorBanner
import com.luc4n3x.levyra.desktop.app.ui.components.LoadingRow
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.core.model.CollectionRef

@Composable
fun CollectionScreen(
    state: CollectionUiState,
    actions: TrackActions,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onEnqueueAll: () -> Unit,
    onOpenCollection: (CollectionRef) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val tracks = state.page.tracks
    val listState = remember(state.ref?.id) { LazyListState() }
    val collapseDistance = with(LocalDensity.current) { 200.dp.toPx() }
    val headerProgress = rememberCollectionHeaderProgress(listState, collapseDistance)
    val titleVisible by remember(headerProgress) { derivedStateOf { headerProgress() > 0.5f } }

    Box(modifier.fillMaxSize()) {
        ScrollableColumn(
            modifier = Modifier.fillMaxSize().padding(top = 68.dp),
            state = listState,
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (state.error.isNotBlank()) {
                item {
                    ErrorBanner(
                        message = state.error,
                        actionLabel = strings.close,
                        onAction = onBack
                    )
                }
            }

            state.ref?.let { ref ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Artwork(
                            url = ref.artworkUrl,
                            modifier = Modifier.size(160.dp).graphicsLayer {
                                val progress = headerProgress()
                                scaleX = 1f - 0.12f * progress
                                scaleY = scaleX
                                alpha = 1f - 0.65f * progress
                                compositingStrategy = CompositingStrategy.Auto
                            },
                            cornerRadius = 16.dp,
                            iconSize = 40.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = ref.title,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ref.subtitle.isNotBlank()) {
                                Text(
                                    text = ref.subtitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${tracks.size} ${strings.playlistTracks}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = onPlayAll, enabled = tracks.isNotEmpty()) {
                                    Text(strings.playAll)
                                }
                                OutlinedButton(onClick = onShuffleAll, enabled = tracks.isNotEmpty()) {
                                    Text(strings.shufflePlay)
                                }
                                OutlinedButton(onClick = onEnqueueAll, enabled = tracks.isNotEmpty()) {
                                    Text(strings.addToQueue)
                                }
                            }
                        }
                    }
                }
            }

            if (state.page.collections.isNotEmpty()) {
                item {
                    ShelfRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.page.collections, key = { it.id }) { ref ->
                            CollectionCard(
                                ref = ref,
                                onClick = { onOpenCollection(ref) },
                                modifier = Modifier.width(168.dp)
                            )
                        }
                    }
                }
            }

            when {
                state.loading -> item { LoadingRow(label = strings.loading) }
                tracks.isEmpty() && state.error.isBlank() -> item {
                    EmptyState(icon = LevyraIcons.Disc, title = strings.playlistEmpty)
                }
            }

            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == actions.currentTrackId,
                    isFavorite = actions.isFavorite(track),
                    onPlay = { actions.onPlay(tracks, index) },
                    onPlayNext = { actions.onPlayNext(track) },
                    onEnqueue = { actions.onEnqueue(track) },
                    onToggleFavorite = { actions.onToggleFavorite(track) },
                    onAddToPlaylist = { actions.onAddToPlaylist(track) },
                    position = index + 1
                )
            }

            if (state.canLoadMore) {
                item {
                    TextButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.loadMore)
                    }
                }
            }

            if (state.loadingMore) {
                item { LoadingRow(label = strings.loading) }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = 28.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(LevyraIcons.ChevronLeft, contentDescription = strings.close)
            }
            Artwork(
                url = state.ref?.artworkUrl.orEmpty(),
                modifier = Modifier.size(36.dp).graphicsLayer {
                    val progress = headerProgress()
                    alpha = progress
                    scaleX = 0.75f + progress * 0.25f
                    scaleY = scaleX
                    compositingStrategy = CompositingStrategy.Auto
                },
                cornerRadius = 8.dp
            )
            Text(
                text = state.ref?.title.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).graphicsLayer {
                    alpha = headerProgress()
                    compositingStrategy = CompositingStrategy.Auto
                }.then(if (titleVisible) Modifier else Modifier.clearAndSetSemantics {})
            )
        }
    }
}
