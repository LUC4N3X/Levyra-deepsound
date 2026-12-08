package com.luc4n3x.levyra.ui.i18n

internal data class PlaybackBufferCopy(
    val title: String,
    val description: String,
    val automatic: String,
    val custom: String,
    val automaticDetail: String,
    val customDetail: String,
    val minimum: String,
    val maximum: String,
    val start: String,
    val afterInterruption: String,
    val presets: String,
    val reduced: String,
    val balanced: String,
    val high: String,
    val restoreAutomatic: String
)

internal fun playbackBufferCopy(code: String): PlaybackBufferCopy =
    LevyraL10n.app(code).memo("playback_buffer") { p ->
        PlaybackBufferCopy(
            title = p["playback_buffer_title"],
            description = p["playback_buffer_description"],
            automatic = p["playback_buffer_automatic"],
            custom = p["playback_buffer_custom"],
            automaticDetail = p["playback_buffer_automatic_detail"],
            customDetail = p["playback_buffer_custom_detail"],
            minimum = p["playback_buffer_minimum"],
            maximum = p["playback_buffer_maximum"],
            start = p["playback_buffer_start"],
            afterInterruption = p["playback_buffer_after_interruption"],
            presets = p["playback_buffer_presets"],
            reduced = p["playback_buffer_reduced"],
            balanced = p["playback_buffer_balanced"],
            high = p["playback_buffer_high"],
            restoreAutomatic = p["playback_buffer_restore_automatic"]
        )
    }

internal fun playbackBufferLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
