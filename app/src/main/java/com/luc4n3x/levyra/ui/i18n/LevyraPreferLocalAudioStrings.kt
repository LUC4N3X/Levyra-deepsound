package com.luc4n3x.levyra.ui.i18n

internal data class PreferLocalAudioCopy(
    val title: String,
    val subtitle: String,
    val permissionNeeded: String,
    val playbackPriorityTitle: String,
    val playbackPrioritySubtitle: String,
    val playbackPriorityDownloaded: String,
    val playbackPriorityOnline: String,
    val playbackPriorityHighest: String
)

internal fun preferLocalAudioCopy(code: String): PreferLocalAudioCopy =
    LevyraL10n.app(code).memo("prefer_local_audio") { p ->
        PreferLocalAudioCopy(
            title = p["prefer_local_audio_title"],
            subtitle = p["prefer_local_audio_subtitle"],
            permissionNeeded = p["prefer_local_audio_permission_needed"],
            playbackPriorityTitle = p["playback_priority_title"],
            playbackPrioritySubtitle = p["playback_priority_subtitle"],
            playbackPriorityDownloaded = p["playback_priority_downloaded"],
            playbackPriorityOnline = p["playback_priority_online"],
            playbackPriorityHighest = p["playback_priority_highest"]
        )
    }

internal fun preferLocalAudioLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
