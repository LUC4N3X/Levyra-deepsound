package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.state.LocalMusicUiState
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons

@Composable
internal fun LocalMusicSources(
    state: LocalMusicUiState,
    onRemoveFolder: (String) -> Unit,
    onRescan: (Boolean) -> Unit,
    onForgetMissing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val hasMissing = state.unavailableCount > 0
    val rows = 1 + state.folders.size + if (hasMissing) 1 else 0
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        LocalSourceRow(LibraryShapes.grouped(0, 0, rows, 1)) {
            if (state.scanning) {
                LocalScanStatus(state, Modifier.weight(1f))
            } else {
                Text(
                    text = strings.filterFolders,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            TextButton(onClick = { onRescan(false) }, enabled = !state.scanning) { Text(strings.localMusicScan) }
            TextButton(onClick = { onRescan(true) }, enabled = !state.scanning) { Text(strings.localMusicDeepScan) }
        }
        state.folders.forEachIndexed { index, folder ->
            LocalSourceRow(LibraryShapes.grouped(index + 1, 0, rows, 1)) {
                Icon(
                    imageVector = OfflineIcons.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onRemoveFolder(folder.id) }) {
                    Icon(
                        imageVector = LevyraIcons.Trash,
                        contentDescription = "${strings.localMusicRemoveFolder}: ${folder.path}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (hasMissing) {
            LocalSourceRow(LibraryShapes.grouped(rows - 1, 0, rows, 1)) {
                Text(
                    text = "${strings.localMusicMissingFiles}: ${state.unavailableCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onForgetMissing) { Text(strings.localMusicForgetMissing) }
            }
        }
    }
}

@Composable
private fun LocalSourceRow(shape: Shape, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(librarySurface())
            .heightIn(min = 60.dp)
            .padding(start = 20.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable
private fun LocalScanStatus(state: LocalMusicUiState, modifier: Modifier) {
    val progress = state.progress
    val total = progress.total
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = listOf(
                LocalStrings.current.localMusicScanning,
                if (total > 0) "${progress.processed} / $total" else "",
                progress.currentDirectory
            ).filter(String::isNotBlank).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { if (total > 0) (progress.processed.toFloat() / total).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
        )
    }
}
