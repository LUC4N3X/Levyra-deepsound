package com.luc4n3x.levyra.ui.i18n

internal data class AudioVersionCopy(
    val title: String,
    val explanation: String,
    val official: String,
    val uncensored: String,
    val empty: String
)

internal fun audioVersionCopy(code: String): AudioVersionCopy =
    LevyraL10n.app(code).memo("audio_versions") { p ->
        AudioVersionCopy(
            title = p["audio_versions_title"],
            explanation = p["audio_versions_explanation"],
            official = p["audio_versions_official"],
            uncensored = p["audio_versions_uncensored"],
            empty = p["audio_versions_empty"]
        )
    }
