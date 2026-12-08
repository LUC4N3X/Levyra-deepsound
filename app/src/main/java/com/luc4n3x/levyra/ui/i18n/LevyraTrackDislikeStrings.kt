package com.luc4n3x.levyra.ui.i18n

internal data class TrackDislikeCopy(
    val dislike: String,
    val removeDislike: String,
    val skipped: String,
    val undo: String
)

internal fun trackDislikeCopy(code: String): TrackDislikeCopy =
    LevyraL10n.app(code).memo("track_dislike") { p ->
        TrackDislikeCopy(
            dislike = p["track_dislike_dislike"],
            removeDislike = p["track_dislike_remove_dislike"],
            skipped = p["track_dislike_skipped"],
            undo = p["track_dislike_undo"]
        )
    }

internal fun trackDislikeLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
