package com.luc4n3x.levyra.ui.i18n

internal data class AudioTabsCopy(
    val sound: String,
    val playback: String,
    val smart: String
)

internal fun audioTabsCopy(code: String): AudioTabsCopy =
    LevyraL10n.app(code).memo("audio_tabs") { p ->
        AudioTabsCopy(
            sound = p["audio_tabs_sound"],
            playback = p["audio_tabs_playback"],
            smart = p["audio_tabs_smart"]
        )
    }

internal fun audioTabsLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
