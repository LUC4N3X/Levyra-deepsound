package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.ContentFilterStore
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.ui.i18n.AiMusicFilterCopy
import com.luc4n3x.levyra.ui.i18n.aiMusicFilterCopy

@Immutable
class DesktopContentFilterActions(
    val store: ContentFilterStore,
    val onToggleBlock: (Track) -> Unit,
    val onLabel: (Track, AiTrackLabel?) -> Unit
)

val LocalContentFilterActions = staticCompositionLocalOf<DesktopContentFilterActions?> { null }

internal val USER_AI_LABEL_CHOICES = listOf(
    AiTrackLabel.USER_AI_MUSIC,
    AiTrackLabel.USER_SYNTHETIC_VOICE,
    AiTrackLabel.USER_NOT_AI
)

internal fun desktopAiLabelName(label: AiTrackLabel, copy: AiMusicFilterCopy): String = when (label) {
    AiTrackLabel.USER_AI_MUSIC -> copy.markAiMusic
    AiTrackLabel.USER_SYNTHETIC_VOICE -> copy.markAiVoice
    AiTrackLabel.USER_NOT_AI -> copy.markNotAi
    AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE -> copy.sourceYoutube
    AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE -> copy.sourceYoutubeVideo
}

@Composable
internal fun TrackContentFilterMenuItems(
    track: Track,
    languageCode: String,
    onDismiss: () -> Unit
) {
    val actions = LocalContentFilterActions.current ?: return
    val copy = remember(languageCode) { aiMusicFilterCopy(languageCode) }
    val data by actions.store.data.collectAsState()
    val blocked = remember(data, track) { actions.store.isBlocked(track) }
    val userLabel = remember(data, track) { actions.store.userLabel(track) }
    var labelMenuVisible by remember(track.id) { mutableStateOf(false) }
    DropdownMenuItem(
        text = { Text(if (blocked) copy.unblockSong else copy.blockSong) },
        onClick = {
            onDismiss()
            actions.onToggleBlock(track)
        }
    )
    Box {
        DropdownMenuItem(
            text = { Text(userLabel?.let { "${copy.label} · ${desktopAiLabelName(it, copy)}" } ?: copy.label) },
            onClick = { labelMenuVisible = true }
        )
        DropdownMenu(expanded = labelMenuVisible, onDismissRequest = { labelMenuVisible = false }) {
            USER_AI_LABEL_CHOICES.forEach { label ->
                DropdownMenuItem(
                    text = { Text(desktopAiLabelName(label, copy)) },
                    enabled = label != userLabel,
                    onClick = {
                        labelMenuVisible = false
                        onDismiss()
                        actions.onLabel(track, label)
                    }
                )
            }
            if (userLabel != null) {
                DropdownMenuItem(
                    text = { Text(copy.clearLabel) },
                    onClick = {
                        labelMenuVisible = false
                        onDismiss()
                        actions.onLabel(track, null)
                    }
                )
            }
        }
    }
}
