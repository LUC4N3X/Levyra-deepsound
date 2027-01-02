package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.state.CollectionUiState
import com.luc4n3x.levyra.desktop.app.ui.components.CollectionCard
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.ErrorBanner
import com.luc4n3x.levyra.desktop.app.ui.components.FlowerPlayButton
import com.luc4n3x.levyra.desktop.app.ui.components.HeroIconButton
import com.luc4n3x.levyra.desktop.app.ui.components.LoadingRow
import com.luc4n3x.levyra.desktop.app.ui.components.MediaGutter
import com.luc4n3x.levyra.desktop.app.ui.components.MediaHero
import com.luc4n3x.levyra.desktop.app.ui.components.MediaHeroTitle
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.ShelfRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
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
    onDownloadAll: () -> Unit,
    onOpenCollection: (CollectionRef) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val tracks = state.page.tracks
    val gutter = Modifier.padding(horizontal = MediaGutter)

    val listState = rememberLazyListState()
    ScrollableColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        state = listState
    ) {
        val ref = state.ref
        if (ref == null) {
            item {
                Row(modifier = gutter.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = LevyraIcons.ChevronLeft, contentDescription = strings.navBack, modifier = Modifier.size(20.dp))
                    }
                }
            }
        } else {
            item(key = COLLECTION_HERO_KEY) {
                MediaHero(ref.artworkUrl, onBack, Modifier.heroScrollAway(listState, COLLECTION_HERO_KEY)) {
                    CollectionHeroDetails(
                        ref = ref,
                        metadata = state.metadata.ifBlank { "${tracks.size} ${strings.playlistTracks}" },
                        enabled = tracks.isNotEmpty(),
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                        onEnqueueAll = onEnqueueAll,
                        onDownloadAll = onDownloadAll
                    )
                }
            }
            if (state.description.isNotBlank()) {
                item { CollectionDescription(state.description, ref.id, gutter) }
            }
        }

        if (state.error.isNotBlank()) {
            item {
                ErrorBanner(
                    message = state.error,
                    actionLabel = strings.close,
                    onAction = onBack,
                    modifier = gutter
                )
            }
        }

        if (state.page.collections.isNotEmpty()) {
            item {
                ShelfRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = gutter) {
                    items(state.page.collections, key = { it.id }) { collection ->
                        CollectionCard(
                            ref = collection,
                            onClick = { onOpenCollection(collection) },
                            modifier = Modifier.width(168.dp)
                        )
                    }
                }
            }
        }

        when {
            state.loading -> item { LoadingRow(label = strings.loading, modifier = gutter) }
            tracks.isEmpty() && state.error.isBlank() -> item {
                EmptyState(icon = LevyraIcons.Disc, title = strings.playlistEmpty, modifier = gutter)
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
                position = index + 1,
                modifier = gutter
            )
        }

        if (state.canLoadMore) {
            item {
                TextButton(onClick = onLoadMore, modifier = gutter.fillMaxWidth()) {
                    Text(strings.loadMore)
                }
            }
        }

        if (state.loadingMore) {
            item { LoadingRow(label = strings.loading, modifier = gutter) }
        }
    }
}

@Composable
private fun ColumnScope.CollectionHeroDetails(
    ref: CollectionRef,
    metadata: String,
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onEnqueueAll: () -> Unit,
    onDownloadAll: () -> Unit
) {
    val strings = LocalStrings.current
    MediaHeroTitle(ref.title)
    if (ref.subtitle.isNotBlank()) {
        Text(
            text = ref.subtitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    Text(text = metadata, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(
        modifier = Modifier.padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        FlowerPlayButton(strings.playAll, onPlayAll, enabled = enabled)
        HeroIconButton(LevyraIcons.Shuffle, strings.shufflePlay, onShuffleAll, enabled = enabled)
        HeroIconButton(LevyraIcons.Queue, strings.addToQueue, onEnqueueAll, enabled = enabled)
        HeroIconButton(OfflineIcons.Download, strings.downloadAction, onDownloadAll, enabled = enabled)
    }
}

@Composable
private fun CollectionDescription(description: String, key: String, modifier: Modifier) {
    var expanded by remember(key) { mutableStateOf(false) }
    Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (expanded) Int.MAX_VALUE else 3,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(bottom = 10.dp)
            .widthIn(max = 820.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable { expanded = !expanded }
    )
}

private const val COLLECTION_HERO_KEY = "collection-hero"
