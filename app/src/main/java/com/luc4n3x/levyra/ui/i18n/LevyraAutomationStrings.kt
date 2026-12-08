package com.luc4n3x.levyra.ui.i18n

data class LevyraAutomationCopy(
    val spotifyCsvTitle: String,
    val spotifyCsvSubtitle: String,
    val chooseCsv: String,
    val playlistNameLabel: String,
    val importing: String,
    val matched: String,
    val unmatched: String,
    val importFailed: String,
    val fadeOut: String,
    val fadeOutSubtitle: String,
    val bedtime: String,
    val bedtimeSubtitle: String,
    val startTime: String,
    val duration: String,
    val repeat: String,
    val automation: String,
    val bluetoothResume: String,
    val bluetoothResumeSubtitle: String,
    val pauseOnMute: String,
    val pauseOnMuteSubtitle: String,
    val autoDownloadFavorites: String,
    val autoDownloadFavoritesSubtitle: String,
    val skipUnrecoverable: String,
    val skipUnrecoverableSubtitle: String
)

fun LevyraStrings.automationCopy(): LevyraAutomationCopy =
    LevyraL10n.app(code).memo("automation") { p ->
        LevyraAutomationCopy(
            spotifyCsvTitle = p["automation_spotify_csv_title"],
            spotifyCsvSubtitle = p["automation_spotify_csv_subtitle"],
            chooseCsv = p["automation_choose_csv"],
            playlistNameLabel = p["automation_playlist_name_label"],
            importing = p["automation_importing"],
            matched = p["automation_matched"],
            unmatched = p["automation_unmatched"],
            importFailed = p["automation_import_failed"],
            fadeOut = p["automation_fade_out"],
            fadeOutSubtitle = p["automation_fade_out_subtitle"],
            bedtime = p["automation_bedtime"],
            bedtimeSubtitle = p["automation_bedtime_subtitle"],
            startTime = p["automation_start_time"],
            duration = p["automation_duration"],
            repeat = p["automation_repeat"],
            automation = p["automation_automation"],
            bluetoothResume = p["automation_bluetooth_resume"],
            bluetoothResumeSubtitle = p["automation_bluetooth_resume_subtitle"],
            pauseOnMute = p["automation_pause_on_mute"],
            pauseOnMuteSubtitle = p["automation_pause_on_mute_subtitle"],
            autoDownloadFavorites = p["automation_auto_download_favorites"],
            autoDownloadFavoritesSubtitle = p["automation_auto_download_favorites_subtitle"],
            skipUnrecoverable = p["automation_skip_unrecoverable"],
            skipUnrecoverableSubtitle = p["automation_skip_unrecoverable_subtitle"]
        )
    }
