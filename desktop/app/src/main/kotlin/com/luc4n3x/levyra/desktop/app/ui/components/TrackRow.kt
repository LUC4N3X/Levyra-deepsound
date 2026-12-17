package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraMotion
import com.luc4n3x.levyra.desktop.app.ui.theme.LocalAccentColor
import com.luc4n3x.levyra.desktop.app.util.Format
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.DownloadStatus
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class TrackRowAction(val label: String, val onClick: () -> Unit)

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onEnqueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    extraAction: TrackRowAction? = null,
    position: Int? = null,
    subtitle: String = track.displaySubtitle,
    showDuration: Boolean = true
) {
    val strings = LocalStrings.current
    val accent = LocalAccentColor.current
    val downloadActions = LocalDownloadActions.current
    val recordFlow = remember(downloadActions, track.id) {
        downloadActions?.stateFlow?.map { data -> data.records.firstOrNull { it.id == track.id } }
            ?.distinctUntilChanged() ?: flowOf(null)
    }
    val downloadRecord by recordFlow.collectAsState(
        initial = downloadActions?.stateFlow?.value?.records?.firstOrNull { it.id == track.id }
    )
    val interactionSource = remember(track.id) { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    var menuExpanded by remember(track.id) { mutableStateOf(false) }

    val targetBackground = when {
        isCurrent -> accent.copy(alpha = LevyraMotion.SELECTED_ALPHA)
        hovered || focused -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> Color.Transparent
    }
    val shape = RoundedCornerShape(9.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(targetBackground)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LevyraFocusIndication,
                onClick = onPlay
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (isCurrent) accent else Color.Transparent)
        )

        if (position != null) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(24.dp)
            )
        }

        Artwork(url = track.artworkUrl, modifier = Modifier.size(42.dp), cornerRadius = 7.dp, iconSize = 18.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        downloadRecord?.let { record ->
            when (record.status) {
                DownloadStatus.QUEUED,
                DownloadStatus.RESOLVING,
                DownloadStatus.DOWNLOADING -> CircularProgressIndicator(
                    progress = { record.progress },
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )

                DownloadStatus.COMPLETED -> Icon(
                    imageVector = OfflineIcons.Check,
                    contentDescription = strings.downloadOfflineBadge,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )

                else -> Unit
            }
        }

        if (showDuration) {
            Text(
                text = Format.duration(track.durationMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (isFavorite) LevyraIcons.HeartFilled else LevyraIcons.Heart,
                contentDescription = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                tint = if (isFavorite) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = LevyraIcons.More,
                    contentDescription = strings.moreOptions,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(strings.playNext) },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text(strings.addToQueue) },
                    onClick = {
                        menuExpanded = false
                        onEnqueue()
                    }
                )
                DropdownMenuItem(
                    text = { Text(strings.addToPlaylist) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                TrackContentFilterMenuItems(track, strings.languageCode) { menuExpanded = false }
                if (downloadActions != null && !track.isLocalFile) {
                    val record = downloadRecord
                    when (record?.status) {
                        DownloadStatus.QUEUED,
                        DownloadStatus.RESOLVING,
                        DownloadStatus.DOWNLOADING -> DropdownMenuItem(
                            text = { Text(strings.downloadCancel) },
                            leadingIcon = {
                                Icon(
                                    imageVector = LevyraIcons.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                downloadActions.onCancel(record.id)
                            }
                        )

                        DownloadStatus.COMPLETED -> DropdownMenuItem(
                            text = { Text(strings.downloadRemove) },
                            leadingIcon = {
                                Icon(
                                    imageVector = LevyraIcons.Trash,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                downloadActions.onDelete(record.id)
                            }
                        )

                        DownloadStatus.FAILED,
                        DownloadStatus.CANCELLED -> DropdownMenuItem(
                            text = { Text(strings.downloadRetry) },
                            leadingIcon = {
                                Icon(
                                    imageVector = LevyraIcons.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                downloadActions.onRetry(record.id)
                            }
                        )

                        null -> DropdownMenuItem(
                            text = { Text(strings.downloadAction) },
                            leadingIcon = {
                                Icon(
                                    imageVector = OfflineIcons.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                downloadActions.onDownload(track)
                            }
                        )
                    }
                }
                if (extraAction != null) {
                    DropdownMenuItem(
                        text = { Text(extraAction.label) },
                        onClick = {
                            menuExpanded = false
                            extraAction.onClick()
                        }
                    )
                }
            }
        }
    }
}
