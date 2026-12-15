package com.luc4n3x.levyra.ui.contentfilter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.luc4n3x.levyra.data.ContentFilterState
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.contentTrackKeys
import com.luc4n3x.levyra.ui.SettingsButton
import com.luc4n3x.levyra.ui.SettingsGroupCollector
import com.luc4n3x.levyra.ui.SettingsInfoCard
import com.luc4n3x.levyra.ui.SettingsSectionLabel
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.i18n.AiMusicFilterCopy

@Immutable
internal class TrackContentFilterActions(
    val isBlocked: Boolean,
    val userLabel: AiTrackLabel?,
    val onToggleBlock: () -> Unit,
    val onLabel: (AiTrackLabel?) -> Unit
)

@Immutable
internal class AiMusicFilterActions(
    val onSettings: (AiMusicFilterSettings) -> Unit,
    val onUnblock: (String) -> Unit,
    val onRecordLabel: (AiTrackRecord, AiTrackLabel?) -> Unit
)

internal fun ContentFilterState.trackActions(
    track: Track,
    onToggleBlock: () -> Unit,
    onLabel: (AiTrackLabel?) -> Unit
): TrackContentFilterActions {
    val keys = contentTrackKeys(track)
    val blocked = rules.blockedTrackKeys
    return TrackContentFilterActions(
        isBlocked = blocked.isNotEmpty() && keys.any(blocked::contains),
        userLabel = classifier.labelFor(keys)?.label?.takeIf { it.isUserVerdict },
        onToggleBlock = onToggleBlock,
        onLabel = onLabel
    )
}

internal fun SettingsGroupCollector.aiMusicFilterSettingsItems(
    copy: AiMusicFilterCopy,
    state: ContentFilterState,
    actions: AiMusicFilterActions
) {
    val settings = state.settings
    standaloneItem { SettingsSectionLabel(copy.title, preserveCase = true) }
    item(key = "ai-filter-skip") {
        SettingsToggle(
            icon = Icons.Rounded.AutoAwesome,
            title = copy.skip,
            subtitle = copy.skipSubtitle,
            checked = settings.skipAiMusic,
            onCheckedChange = { actions.onSettings(settings.copy(skipAiMusic = it)) }
        )
    }
    if (settings.skipAiMusic) {
        item(key = "ai-filter-suspected") {
            SettingsToggle(
                icon = Icons.Rounded.Insights,
                title = copy.includeSuspected,
                subtitle = copy.includeSuspectedSubtitle,
                checked = settings.includeSuspected,
                onCheckedChange = { actions.onSettings(settings.copy(includeSuspected = it)) }
            )
        }
    }
    item(key = "ai-filter-manual") {
        SettingsToggle(
            icon = Icons.Rounded.TouchApp,
            title = copy.allowManual,
            subtitle = copy.allowManualSubtitle,
            checked = settings.allowManualPlayback,
            onCheckedChange = { actions.onSettings(settings.copy(allowManualPlayback = it)) }
        )
    }
    standaloneItem(key = "ai-filter-blocked-label") { SettingsSectionLabel(copy.blockedSongs) }
    if (state.blockedTracks.isEmpty()) {
        item(key = "ai-filter-blocked-empty") {
            SettingsInfoCard(icon = Icons.Rounded.Block, title = copy.blockedSongs, subtitle = copy.blockedSongsEmpty)
        }
    } else {
        items(state.blockedTracks, key = { "blocked-${it.trackKey}" }, contentType = { "ai-filter-blocked" }) { blocked ->
            SettingsButton(
                icon = Icons.Rounded.Block,
                title = blocked.title.ifBlank { blocked.trackKey },
                subtitle = listOf(blocked.artist, copy.unblock).filter(String::isNotBlank).joinToString(" · "),
                onClick = { actions.onUnblock(blocked.trackKey) }
            )
        }
    }
    standaloneItem(key = "ai-filter-records-label") { SettingsSectionLabel(copy.classifications, preserveCase = true) }
    val records = state.aiRecords.sortedByDescending(AiTrackRecord::updatedAt)
    if (records.isEmpty()) {
        item(key = "ai-filter-records-empty") {
            SettingsInfoCard(icon = Icons.Rounded.AutoAwesome, title = copy.classifications, subtitle = copy.classificationsEmpty)
        }
    } else {
        items(records, key = { "ai-record-${it.trackKey}" }, contentType = { "ai-filter-record" }) { record ->
            AiRecordRow(record = record, copy = copy, onLabel = actions.onRecordLabel)
        }
    }
}

@Composable
private fun AiRecordRow(
    record: AiTrackRecord,
    copy: AiMusicFilterCopy,
    onLabel: (AiTrackRecord, AiTrackLabel?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SettingsButton(
            icon = Icons.Rounded.AutoAwesome,
            title = record.title.ifBlank { record.trackKey },
            subtitle = listOf(record.artist, aiLabelDescription(record.label, copy)).filter(String::isNotBlank).joinToString(" · "),
            onClick = { expanded = true }
        )
        AiLabelMenu(
            expanded = expanded,
            copy = copy,
            current = record.label.takeIf { it.isUserVerdict },
            removable = record.label.isUserVerdict,
            onDismiss = { expanded = false },
            onSelect = { label ->
                expanded = false
                onLabel(record, label)
            }
        )
    }
}

@Composable
internal fun AiLabelMenu(
    expanded: Boolean,
    copy: AiMusicFilterCopy,
    current: AiTrackLabel?,
    removable: Boolean,
    onDismiss: () -> Unit,
    onSelect: (AiTrackLabel?) -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        USER_LABEL_CHOICES.forEach { label ->
            DropdownMenuItem(
                text = { Text(aiLabelName(label, copy)) },
                enabled = label != current,
                onClick = { onSelect(label) }
            )
        }
        if (removable) {
            DropdownMenuItem(text = { Text(copy.clearLabel) }, onClick = { onSelect(null) })
        }
    }
}

private val USER_LABEL_CHOICES = listOf(
    AiTrackLabel.USER_AI_MUSIC,
    AiTrackLabel.USER_SYNTHETIC_VOICE,
    AiTrackLabel.USER_NOT_AI
)

internal fun aiLabelName(label: AiTrackLabel, copy: AiMusicFilterCopy): String = when (label) {
    AiTrackLabel.USER_AI_MUSIC -> copy.markAiMusic
    AiTrackLabel.USER_SYNTHETIC_VOICE -> copy.markAiVoice
    AiTrackLabel.USER_NOT_AI -> copy.markNotAi
    AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE -> copy.sourceYoutube
    AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE -> copy.sourceYoutubeVideo
}

private fun aiLabelDescription(label: AiTrackLabel, copy: AiMusicFilterCopy): String =
    if (label.isUserVerdict) "${copy.sourceUser} · ${aiLabelName(label, copy)}" else aiLabelName(label, copy)
