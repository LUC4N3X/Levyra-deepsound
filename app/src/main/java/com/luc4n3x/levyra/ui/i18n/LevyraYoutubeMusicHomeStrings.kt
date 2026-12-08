package com.luc4n3x.levyra.ui.i18n

internal data class YoutubeMusicHomeCopy(
    val title: String,
    val source: String,
    val createdByYou: String,
    val refresh: String,
    val loadFailed: String,
    val retry: String,
    val sessionExpired: String,
    val reconnect: String
)

internal fun youtubeMusicHomeCopy(code: String): YoutubeMusicHomeCopy =
    LevyraL10n.app(code).memo("youtube_music_home") { p ->
        YoutubeMusicHomeCopy(
            title = p["youtube_music_home_title"],
            source = p["youtube_music_home_source"],
            createdByYou = p["youtube_music_home_created_by_you"],
            refresh = p["youtube_music_home_refresh"],
            loadFailed = p["youtube_music_home_load_failed"],
            retry = p["youtube_music_home_retry"],
            sessionExpired = p["youtube_music_home_session_expired"],
            reconnect = p["youtube_music_home_reconnect"]
        )
    }

internal fun youtubeMusicHomeLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
