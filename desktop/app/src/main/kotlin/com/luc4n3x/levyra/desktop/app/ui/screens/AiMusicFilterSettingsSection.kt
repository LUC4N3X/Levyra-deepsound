package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.ui.components.USER_AI_LABEL_CHOICES
import com.luc4n3x.levyra.desktop.app.ui.components.desktopAiLabelName
import com.luc4n3x.levyra.desktop.core.storage.ContentFilterStore
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.ui.i18n.AiMusicFilterCopy
import com.luc4n3x.levyra.ui.i18n.aiMusicFilterCopy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
internal fun AiMusicFilterSettingsSection(store: ContentFilterStore, languageCode: String) {
    val copy = remember(languageCode) { aiMusicFilterCopy(languageCode) }
    val scope = rememberCoroutineScope()
    val data by store.data.collectAsState()
    val settings = data.settings
    val records = remember(data) {
        val (user, platform) = data.records.sortedByDescending(AiTrackRecord::updatedAt).partition { it.label.isUserVerdict }
        user + platform.take(MAX_VISIBLE_RECORDS)
    }
    SettingsSection(title = copy.title) {
        SettingsToggle(
            title = copy.skip,
            body = copy.skipSubtitle,
            checked = settings.skipAiMusic,
            onCheckedChange = { scope.persist { store.updateSettings { current -> current.copy(skipAiMusic = it) } } }
        )
        if (settings.skipAiMusic) {
            SettingsToggle(
                title = copy.includeSuspected,
                body = copy.includeSuspectedSubtitle,
                checked = settings.includeSuspected,
                onCheckedChange = { scope.persist { store.updateSettings { current -> current.copy(includeSuspected = it) } } }
            )
        }
        SettingsToggle(
            title = copy.allowManual,
            body = copy.allowManualSubtitle,
            checked = settings.allowManualPlayback,
            onCheckedChange = { scope.persist { store.updateSettings { current -> current.copy(allowManualPlayback = it) } } }
        )
        SettingsRow(title = copy.blockedSongs) {
            if (data.blockedTracks.isEmpty()) {
                SecondaryText(copy.blockedSongsEmpty)
            }
            data.blockedTracks.forEach { blocked ->
                FilterEntryRow(
                    title = blocked.title.ifBlank { blocked.trackKey },
                    subtitle = blocked.artist
                ) {
                    OutlinedButton(onClick = { scope.persist { store.unblock(blocked.trackKey) } }) { Text(copy.unblock) }
                }
            }
        }
        SettingsRow(title = copy.classifications) {
            if (records.isEmpty()) {
                SecondaryText(copy.classificationsEmpty)
            }
            records.forEach { record ->
                AiRecordEntry(record, copy) { label -> scope.persist { store.setRecordLabel(record, label) } }
            }
        }
    }
}

@Composable
private fun AiRecordEntry(record: AiTrackRecord, copy: AiMusicFilterCopy, onLabel: (AiTrackLabel?) -> Unit) {
    var expanded by remember(record.trackKey) { mutableStateOf(false) }
    val source = if (record.label.isUserVerdict) {
        "${copy.sourceUser} · ${desktopAiLabelName(record.label, copy)}"
    } else {
        desktopAiLabelName(record.label, copy)
    }
    FilterEntryRow(
        title = record.title.ifBlank { record.trackKey },
        subtitle = listOf(record.artist, source).filter(String::isNotBlank).joinToString(" · ")
    ) {
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text(copy.label) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                USER_AI_LABEL_CHOICES.forEach { label ->
                    DropdownMenuItem(
                        text = { Text(desktopAiLabelName(label, copy)) },
                        enabled = label != record.label,
                        onClick = {
                            expanded = false
                            onLabel(label)
                        }
                    )
                }
                if (record.label.isUserVerdict) {
                    DropdownMenuItem(
                        text = { Text(copy.clearLabel) },
                        onClick = {
                            expanded = false
                            onLabel(null)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterEntryRow(title: String, subtitle: String, action: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) SecondaryText(subtitle)
        }
        action()
    }
}

@Composable
private fun SecondaryText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

private fun CoroutineScope.persist(write: () -> Unit) {
    launch(Dispatchers.IO) { write() }
}

private const val MAX_VISIBLE_RECORDS = 100
