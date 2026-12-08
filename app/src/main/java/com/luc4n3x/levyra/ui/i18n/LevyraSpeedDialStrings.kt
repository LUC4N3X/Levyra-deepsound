package com.luc4n3x.levyra.ui.i18n

data class SpeedDialCopy(
    val title: String,
    val addToHome: String,
    val removeFromHome: String,
    val moveEarlier: String,
    val moveLater: String,
    val song: String,
    val album: String,
    val artist: String,
    val playlist: String,
    val reorderHint: String
)

internal fun speedDialLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

fun LevyraStrings.speedDialCopy(): SpeedDialCopy =
    LevyraL10n.app(code).memo("speed_dial") { p ->
        SpeedDialCopy(
            title = p["speed_dial_title"],
            addToHome = p["speed_dial_add_to_home"],
            removeFromHome = p["speed_dial_remove_from_home"],
            moveEarlier = p["speed_dial_move_earlier"],
            moveLater = p["speed_dial_move_later"],
            song = p["speed_dial_song"],
            album = p["speed_dial_album"],
            artist = p["speed_dial_artist"],
            playlist = p["speed_dial_playlist"],
            reorderHint = p["speed_dial_reorder_hint"]
        )
    }
