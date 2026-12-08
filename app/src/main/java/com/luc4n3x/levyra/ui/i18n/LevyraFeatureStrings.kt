package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraAudioPresets

data class PlaylistImportCopy(
    val title: String,
    val subtitle: String,
    val action: String,
    val body: String,
    val placeholder: String,
    val note: String,
    val cancel: String
)

fun LevyraStrings.playlistImportCopy(): PlaylistImportCopy =
    LevyraL10n.app(code).memo("playlist_import_copy") { p ->
        PlaylistImportCopy(
            title = p["playlist_import_copy_title"],
            subtitle = p["playlist_import_copy_subtitle"],
            action = p["playlist_import_copy_action"],
            body = p["playlist_import_copy_body"],
            placeholder = p["playlist_import_copy_placeholder"],
            note = p["playlist_import_copy_note"],
            cancel = p["playlist_import_copy_cancel"]
        )
    }

fun LevyraStrings.localizedAudioPresetLabel(presetId: String, fallback: String): String {
    val labels = LevyraL10n.app(code)
    val deviceTune = { labels["audio_preset_device_tune"] }
    return when (presetId) {
        LevyraAudioPresets.ROCK -> labels["audio_preset_rock"]
        LevyraAudioPresets.POP -> labels["audio_preset_pop"]
        LevyraAudioPresets.ELECTRONIC -> labels["audio_preset_electronic"]
        LevyraAudioPresets.JAZZ -> labels["audio_preset_jazz"]
        LevyraAudioPresets.ACOUSTIC -> labels["audio_preset_acoustic"]
        LevyraAudioPresets.CLASSICAL -> labels["audio_preset_classical"]
        LevyraAudioPresets.AIRPODS_PRO -> "AirPods Pro · ${deviceTune()}"
        LevyraAudioPresets.SONY_XM4 -> "Sony WH-1000XM4 · ${deviceTune()}"
        LevyraAudioPresets.SONY_XM5 -> "Sony WH-1000XM5 · ${deviceTune()}"
        LevyraAudioPresets.SENNHEISER_HD600 -> "Sennheiser HD600 · ${deviceTune()}"
        else -> fallback
    }
}
