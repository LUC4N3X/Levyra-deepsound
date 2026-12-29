package com.luc4n3x.levyra.ui.i18n

internal data class PreferLocalAudioCopy(
    val title: String,
    val subtitle: String,
    val permissionNeeded: String,
    val onlineTitle: String,
    val onlineSubtitle: String,
    val highestQualityTitle: String,
    val highestQualitySubtitle: String
)

internal fun preferLocalAudioCopy(code: String): PreferLocalAudioCopy =
    LevyraL10n.app(code).memo("prefer_local_audio") { p ->
        PreferLocalAudioCopy(
            title = p["prefer_local_audio_title"],
            subtitle = p["prefer_local_audio_subtitle"],
            permissionNeeded = p["prefer_local_audio_permission_needed"],
            onlineTitle = p["prefer_online_audio_title"],
            onlineSubtitle = p["prefer_online_audio_subtitle"],
            highestQualityTitle = p["highest_quality_audio_title"],
            highestQualitySubtitle = p["highest_quality_audio_subtitle"]
        )
    }

internal fun preferLocalAudioLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
