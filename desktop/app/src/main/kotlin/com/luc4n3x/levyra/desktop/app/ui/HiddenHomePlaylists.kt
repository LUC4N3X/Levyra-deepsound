package com.luc4n3x.levyra.desktop.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.screens.SettingsSection
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.moods.MoodShelf
import com.luc4n3x.levyra.ui.i18n.homePlaylistCopy
import com.luc4n3x.levyra.ui.i18n.trackDislikeCopy

internal fun List<MoodShelf>.withoutPlaylists(hiddenIds: Set<String>): List<MoodShelf> {
    if (hiddenIds.isEmpty()) return this
    return map { shelf -> shelf.copy(playlists = shelf.playlists.filterNot { it.id in hiddenIds }) }
        .filter { it.playlists.isNotEmpty() }
}

@Composable
internal fun HomePlaylistMenu(revealed: Boolean, onHide: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    Box(modifier.alpha(if (revealed || expanded || focused) 1f else 0f)) {
        FilledTonalIconButton(
            onClick = { expanded = true },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.size(36.dp).onFocusChanged { focused = it.isFocused }
        ) {
            Icon(LevyraIcons.More, contentDescription = strings.moreOptions, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(homePlaylistCopy(strings.languageCode).hide) },
                leadingIcon = { Icon(LevyraIcons.EyeOff, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = {
                    expanded = false
                    onHide()
                }
            )
        }
    }
}

internal suspend fun SnackbarHostState.offerHomePlaylistUndo(playlist: CollectionRef, languageCode: String, onUndo: () -> Unit) {
    currentSnackbarData?.dismiss()
    val choice = showSnackbar(
        message = "${homePlaylistCopy(languageCode).hidden} · ${playlist.title}",
        actionLabel = trackDislikeCopy(languageCode).undo,
        duration = SnackbarDuration.Short
    )
    if (choice == SnackbarResult.ActionPerformed) onUndo()
}

@Composable
internal fun HiddenHomePlaylistsSettings(playlists: List<CollectionRef>, languageCode: String, onShow: (CollectionRef) -> Unit) {
    val copy = homePlaylistCopy(languageCode)
    SettingsSection(title = copy.hidden) {
        playlists.forEach { playlist ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Artwork(playlist.artworkUrl, Modifier.size(48.dp))
                Text(
                    playlist.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp)
                )
                OutlinedButton(onClick = { onShow(playlist) }) { Text(copy.show) }
            }
        }
    }
}
