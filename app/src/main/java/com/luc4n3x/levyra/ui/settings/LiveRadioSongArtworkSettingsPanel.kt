package com.luc4n3x.levyra.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.liveRadioSongArtworkCopy

@Composable
internal fun LiveRadioSongArtworkSettingsPanel() {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { liveRadioSongArtworkCopy(strings.code) }
    val preferences = remember(context) { LevyraPreferences(context.applicationContext) }
    var enabled by remember { mutableStateOf(preferences.liveRadioSongArtwork()) }
    SettingsToggle(
        icon = Icons.Rounded.Radio,
        title = copy.title,
        subtitle = copy.subtitle,
        checked = enabled,
        onCheckedChange = { checked ->
            preferences.setLiveRadioSongArtwork(checked)
            com.luc4n3x.levyra.player.PlaybackService.setLiveRadioSongArtworkEnabled(checked)
            enabled = checked
        }
    )
}
