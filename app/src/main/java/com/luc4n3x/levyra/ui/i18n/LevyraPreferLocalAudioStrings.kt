package com.luc4n3x.levyra.ui.i18n

internal data class PreferLocalAudioCopy(
    val title: String,
    val subtitle: String,
    val permissionNeeded: String
)

internal fun preferLocalAudioCopy(code: String): PreferLocalAudioCopy =
    LevyraL10n.app(code).memo("prefer_local_audio") { p ->
        PreferLocalAudioCopy(
            title = p["prefer_local_audio_title"],
            subtitle = p["prefer_local_audio_subtitle"],
            permissionNeeded = p["prefer_local_audio_permission_needed"]
        )
    }

internal fun preferLocalAudioLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
