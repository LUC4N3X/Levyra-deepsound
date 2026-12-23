package com.luc4n3x.levyra.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.data.locallibrary.LocalFolderNode
import com.luc4n3x.levyra.data.locallibrary.LocalFolderTree
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryCatalog
import com.luc4n3x.levyra.data.locallibrary.localFolderTree
import com.luc4n3x.levyra.data.locallibrary.visibleRows
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.PrismDesign

private const val MAX_FOLDER_INDENT_LEVELS = 3

internal fun LocalLibraryCatalog.folderTreeFor(
    filter: LocalLibraryQualityFilter,
    nowMs: Long
): LocalFolderTree {
    if (filter == LocalLibraryQualityFilter.All) return folderTree
    val matching = folders.mapNotNull { it.filteredByLocalQuality(filter, mediaByUri, nowMs) }
    return if (matching.isEmpty()) folderTree else localFolderTree(matching)
}

internal fun LazyListScope.localFolderTreeItems(
    tree: LocalFolderTree,
    catalog: LocalLibraryCatalog,
    expandedKey: String?,
    onExpand: (String?) -> Unit,
    currentTrack: Track?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    unavailableUris: Set<String>,
    callbacks: LocalLibraryCallbacks
) {
    tree.visibleRows(expandedKey).forEach { row ->
        val indent = folderIndent(row.depth)
        val folder = row.group
        if (row.tracksOnly) {
            items(
                row.ownTracks,
                key = { "local-folder-track-${it.streamUrl}" },
                contentType = { "local-track" }
            ) { track ->
                LocalGroupTrackRow(
                    track = track,
                    context = row.ownTracks,
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    favoriteIds = favoriteIds,
                    unavailableUris = unavailableUris,
                    mediaByUri = catalog.mediaByUri,
                    callbacks = callbacks,
                    modifier = Modifier.padding(start = indent)
                )
            }
        } else {
            item(key = "local-folder-${folder.key}", contentType = "local-group") {
                LocalGroupHeader(
                    title = folder.name.ifBlank { folder.volumeName },
                    subtitle = localGroupSubtitle(folder.path, folder.tracks.size, ""),
                    artworkModel = "",
                    icon = Icons.Rounded.Folder,
                    expanded = row.expanded,
                    onToggle = { onExpand(if (row.expanded) row.parentKey else folder.key) },
                    onPlay = { folder.tracks.firstOrNull()?.let { callbacks.onPlay(folder.tracks, it) } },
                    modifier = Modifier.padding(start = indent),
                    accent = true
                ) {
                    LocalFolderHideButton(
                        node = catalog.folderTree.nodes[folder.key],
                        onHide = { callbacks.onToggleFolderHidden(it, true) },
                        modifier = Modifier.size(34.dp),
                        iconSize = 18.dp
                    )
                }
            }
        }
    }
}

private fun folderIndent(depth: Int): Dp = (depth.coerceAtMost(MAX_FOLDER_INDENT_LEVELS) * 16).dp

@Composable
internal fun LocalFolderHideButton(
    node: LocalFolderNode?,
    onHide: (String) -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp
) {
    if (node == null) return
    val strings = LocalLevyraStrings.current
    val folder = node.group
    var confirming by rememberSaveable(folder.key) { mutableStateOf(false) }
    IconButton(
        onClick = { if (node.childKeys.isEmpty()) onHide(folder.key) else confirming = true },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = strings.localHideFolder,
            tint = LevyraMuted,
            modifier = Modifier.size(iconSize)
        )
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(strings.localHideFolder) },
            text = { Text("${folder.path} · ${strings.formatTrackCount(folder.tracks.size)}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onHide(folder.key)
                    }
                ) { Text(strings.localHideFolder) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
internal fun LocalLibraryHiddenFoldersCard(excludedFolders: Collection<String>, onRestore: (String) -> Unit) {
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(PrismDesign.tileCorner),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = copy.formatHiddenFolders(excludedFolders.size),
                color = LevyraText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { excludedFolders.forEach(onRestore) }) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(copy.restoreFolders, color = LevyraCyan, fontWeight = FontWeight.Bold)
            }
        }
    }
}
