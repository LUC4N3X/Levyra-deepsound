package com.luc4n3x.levyra.ui.playlistimport

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.luc4n3x.levyra.data.playlistimport.PlaylistImportBatch
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.ui.i18n.playlistImportHubCopy
import com.luc4n3x.levyra.ui.i18n.playlistImportFailureMessage

@Composable
fun SpotifyLibraryButton(code: String, batch: () -> PlaylistImportBatch, choose: () -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    val pack = remember(code) { LevyraL10n.app(code) }
    OutlinedButton(onClick = { visible = true }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text("Spotify · " + pack["core_library"])
    }
    if (!visible) return
    val controller = remember { batch() }
    Dialog(onDismissRequest = { visible = false }) {
        SpotifyLibraryContent(code, controller, choose) { visible = false }
    }
}

@Composable
internal fun SpotifyLibraryContent(code: String, controller: PlaylistImportBatch, choose: () -> Unit, close: () -> Unit) {
    val pack = remember(code) { LevyraL10n.app(code) }
    val state by controller.state.collectAsState()
    val copy = remember(code) { playlistImportHubCopy(code) }
    val likedName = "Spotify · " + pack["core_favorites"]
    val query = state.query
    val selected = state.selected
    var favorites by rememberSaveable { mutableStateOf(true) }
    val filtered = remember(state.choices, query, likedName) {
        state.choices.filter { (if (it.liked) likedName else it.name).contains(query.trim(), ignoreCase = true) }
    }
    val count = remember(state.choices, selected) { state.choices.sumOf { if (it.key in selected) it.playlist.tracks.size else 0 } }
    Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp, modifier = Modifier.widthIn(max = 540.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Spotify · " + pack["core_library"], style = MaterialTheme.typography.titleLarge)
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.failure?.let { failure -> item {
                    Text(playlistImportFailureMessage(code, failure),
                        color = MaterialTheme.colorScheme.error)
                } }
                if (state.busy) item {
                    if (state.total == 0) {
                        Text(copy.format("reading", "source" to "Spotify"))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        Text(state.current, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(copy.format("matching", "done" to state.done, "total" to state.total))
                        LinearProgressIndicator(progress = { state.done.toFloat() / state.total }, modifier = Modifier.fillMaxWidth())
                    }
                }
                if (state.total > 0) {
                    item {
                        Text(copy.format("summaryImported", "count" to state.imported), style = MaterialTheme.typography.titleMedium)
                        if (state.skipped > 0) Text(copy.format("summarySkipped", "count" to state.skipped))
                        if (state.errors > 0) Text(copy["statusError"] + " · " + state.errors)
                        if (state.missing.isNotEmpty()) Text(copy.format("summaryUnresolved", "count" to state.missing.size))
                    }
                    items(state.missing) { Text(it, style = MaterialTheme.typography.bodyMedium) }
                } else if (!state.busy && state.choices.isEmpty()) {
                    item { Text(pack["spotify_library_export_hint"]) }
                } else if (!state.busy) {
                    item {
                        OutlinedTextField(query, controller::filter, singleLine = true, label = { Text(pack["core_search"]) },
                            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large)
                        val keys = filtered.mapTo(hashSetOf()) { it.key }
                        val all = selected.containsAll(keys)
                        TextButton(onClick = { controller.select(if (all) selected - keys else selected + keys) }, enabled = keys.isNotEmpty()) {
                            Text((if (all) pack["core_clear"] else pack["core_select_all"]) + " · " + selected.size)
                        }
                        if (keys.isEmpty()) Text(copy["noResults"])
                    }
                    items(filtered, key = { it.key }) { choice ->
                        val checked = choice.key in selected
                        Surface(shape = MaterialTheme.shapes.large, color = if (checked) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer) {
                            Column {
                                Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) {
                                    controller.select(if (it) selected + choice.key else selected - choice.key)
                                }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(if (choice.liked) likedName else choice.name, style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(pack.plural("core_track_count", choice.playlist.tracks.size), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Checkbox(checked, onCheckedChange = null)
                                }
                                if (choice.liked && checked) {
                                    Column(Modifier.padding(horizontal = 12.dp)) {
                                        FilterChip(favorites, { favorites = true }, label = { Text(pack["core_favorites"]) })
                                        FilterChip(!favorites, { favorites = false }, label = { Text(pack["core_mix_lab_save_as_playlist"]) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!state.busy && state.total == 0 && state.choices.isNotEmpty()) {
                Button({ controller.start(selected, favorites, likedName) }, enabled = count > 0, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.format("importAction", "count" to count))
                }
            }
            if (!state.busy && (state.paused || state.failure != null || state.missing.isNotEmpty()) && state.total > 0) {
                Button({ controller.retry() }, modifier = Modifier.fillMaxWidth()) { Text(copy[if (state.paused) "resume" else "retryUnresolved"]) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({
                    if (!state.busy && !state.paused) controller.clear()
                    close()
                }) { Text(copy[if (state.busy) "hide" else "done"]) }
                when {
                    state.busy -> TextButton({ controller.cancel() }) { Text(copy["cancel"]) }
                    state.total == 0 && state.choices.isEmpty() -> Button(choose) { Text(copy["chooseFile"]) }
                    else -> TextButton({ controller.clear() }) { Text(copy["importAnother"]) }
                }
            }
        }
    }
}
