package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.desktop.app.state.CollectionUiState
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.CollectionCard
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.ErrorBanner
import com.luc4n3x.levyra.desktop.app.ui.components.LoadingRow
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.ShelfRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.components.rememberArtworkRequest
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
    val gutter = Modifier.padding(horizontal = CollectionGutter)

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
                CollectionHero(
                    modifier = Modifier.heroScrollAway(listState, COLLECTION_HERO_KEY),
                    ref = ref,
                    metadata = state.metadata.ifBlank { "${tracks.size} ${strings.playlistTracks}" },
                    enabled = tracks.isNotEmpty(),
                    onBack = onBack,
                    onPlayAll = onPlayAll,
                    onShuffleAll = onShuffleAll,
                    onEnqueueAll = onEnqueueAll,
                    onDownloadAll = onDownloadAll
                )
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
private fun CollectionHero(
    ref: CollectionRef,
    metadata: String,
    enabled: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onEnqueueAll: () -> Unit,
    onDownloadAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val canvas = MaterialTheme.colorScheme.surfaceContainerLowest
    val request = rememberArtworkRequest(ref.artworkUrl)
    BoxWithConstraints(modifier = modifier.fillMaxWidth().clipToBounds().background(canvas)) {
        val coverSize = (maxWidth * CoverShare).coerceIn(CoverMinSize, CoverMaxSize)
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = BackdropZoom
                        scaleY = BackdropZoom
                        alpha = BackdropAlpha
                    }
                    .blur(BackdropBlur)
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.30f),
                        0.35f to canvas.copy(alpha = 0.18f),
                        0.75f to canvas.copy(alpha = 0.62f),
                        1f to canvas
                    )
                )
        )
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier.padding(start = 20.dp, top = 20.dp).size(44.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.28f),
                contentColor = Color.White
            )
        ) {
            Icon(LevyraIcons.ChevronLeft, contentDescription = strings.close, modifier = Modifier.size(22.dp))
        }
        val heroPadding = Modifier
            .fillMaxWidth()
            .padding(start = CollectionGutter, end = CollectionGutter, top = 84.dp, bottom = 28.dp)
        val cover = @Composable { size: Dp ->
            Artwork(
                url = ref.artworkUrl,
                modifier = Modifier.size(size).shadow(28.dp, RoundedCornerShape(20.dp)),
                cornerRadius = 20.dp,
                iconSize = 56.dp
            )
        }
        val actions = HeroActions(enabled, onPlayAll, onShuffleAll, onEnqueueAll, onDownloadAll)
        if (maxWidth < StackedHeroWidth) {
            Column(modifier = heroPadding, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                cover(coverSize.coerceAtMost(this@BoxWithConstraints.maxWidth - CollectionGutter * 2))
                CollectionHeroDetails(ref, metadata, actions, canvas, Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = heroPadding,
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                cover(coverSize)
                CollectionHeroDetails(ref, metadata, actions, canvas, Modifier.weight(1f))
            }
        }
    }
}

private class HeroActions(
    val enabled: Boolean,
    val onPlay: () -> Unit,
    val onShuffle: () -> Unit,
    val onEnqueue: () -> Unit,
    val onDownload: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionHeroDetails(
    ref: CollectionRef,
    metadata: String,
    actions: HeroActions,
    canvas: Color,
    modifier: Modifier
) {
    val strings = LocalStrings.current
    val content = MaterialTheme.colorScheme.onSurface
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = ref.title,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (ref.subtitle.isNotBlank()) {
            Text(text = ref.subtitle, style = MaterialTheme.typography.titleMedium, color = content.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(text = metadata, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = actions.onPlay,
                enabled = actions.enabled,
                modifier = Modifier.height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = content.copy(alpha = 0.94f), contentColor = canvas),
                contentPadding = PaddingValues(start = 20.dp, end = 26.dp)
            ) {
                Icon(LevyraIcons.Play, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.playAll, style = MaterialTheme.typography.titleSmall)
            }
            HeroIconButton(LevyraIcons.Shuffle, strings.shufflePlay, actions.enabled, actions.onShuffle)
            HeroIconButton(LevyraIcons.Queue, strings.addToQueue, actions.enabled, actions.onEnqueue)
            HeroIconButton(OfflineIcons.Download, strings.downloadAction, actions.enabled, actions.onDownload)
        }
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

@Composable
private fun HeroIconButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
    }
}

private val CollectionGutter = 28.dp
private val StackedHeroWidth = 720.dp
private const val COLLECTION_HERO_KEY = "collection-hero"
private val CoverMinSize = 184.dp
private val CoverMaxSize = 264.dp
private val BackdropBlur = 90.dp
private const val CoverShare = 0.2f
private const val BackdropZoom = 1.25f
private const val BackdropAlpha = 0.85f
