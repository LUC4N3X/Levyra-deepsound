package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luc4n3x.levyra.desktop.app.ui.components.Artwork
import com.luc4n3x.levyra.desktop.app.ui.components.scallopShape
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.icons.OfflineIcons
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.LocalPlaylist
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings

@Composable
internal fun AddToPlaylistDialog(
    track: Track,
    playlists: List<LocalPlaylist>,
    onAdd: (String) -> Unit,
    onCreate: (String) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalStrings.current
    val shared = remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 24.dp) {
            Column(
                Modifier.width(520.dp).heightIn(max = 680.dp).padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PickerHeader(track)
                CreatePlaylistRow(onCreate)
                if (playlists.isNotEmpty()) {
                    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        itemsIndexed(playlists, key = { _, playlist -> playlist.id }) { index, playlist ->
                            PlaylistPickerRow(
                                playlist = playlist,
                                songCount = shared.formatTrackCount(playlist.tracks.size),
                                present = remember(playlist, track) { playlist.tracks.any { it.id == track.id } },
                                shape = LibraryShapes.grouped(index, 0, playlists.size, 1),
                                onAdd = { onAdd(playlist.id) }
                            )
                        }
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text(strings.close) }
            }
        }
    }
}

@Composable
private fun PickerHeader(track: Track) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Artwork(url = track.artworkUrl, modifier = Modifier.size(72.dp), cornerRadius = 16.dp, iconSize = 28.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                LocalStrings.current.addToPlaylist,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
            Text(track.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CreatePlaylistRow(onCreate: (String) -> Unit) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf("") }
    val create = {
        if (name.isNotBlank()) {
            onCreate(name)
            name = ""
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text(strings.playlistName) },
            singleLine = true,
            shape = LibraryShapes.Editorial,
            keyboardActions = KeyboardActions(onDone = { create() }),
            modifier = Modifier.weight(1f).tracksTextInputFocus()
        )
        Button(onClick = create, enabled = name.isNotBlank(), modifier = Modifier.heightIn(min = 56.dp)) {
            Text(strings.playlistCreate)
        }
    }
}

@Composable
private fun PlaylistPickerRow(playlist: LocalPlaylist, songCount: String, present: Boolean, shape: Shape, onAdd: () -> Unit) {
    val presence by animateFloatAsState(if (present) 1f else 0f, tween(260), label = "playlist-presence")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(lerp(librarySurface(), LibraryTones.Sky.accent, 0.12f * presence))
            .selectable(selected = present, enabled = !present, onClick = onAdd)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Artwork(url = playlist.artworkUrl, modifier = Modifier.size(52.dp), cornerRadius = 12.dp, iconSize = 22.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(playlist.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(songCount, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PresenceMark(presence)
    }
}

@Composable
private fun PresenceMark(presence: Float) {
    val tone = LibraryTones.Sky
    Box(
        Modifier.size(36.dp).background(
            lerp(MaterialTheme.colorScheme.surfaceContainerHighest, tone.accent, presence),
            scallopShape(lobes = 9, depth = 0.07f * presence)
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            LevyraIcons.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp).graphicsLayer {
                alpha = 1f - presence
                rotationZ = 90f * presence
            }
        )
        Icon(
            OfflineIcons.Check,
            contentDescription = null,
            tint = tone.onAccent,
            modifier = Modifier.size(18.dp).graphicsLayer { alpha = presence }
        )
    }
}
