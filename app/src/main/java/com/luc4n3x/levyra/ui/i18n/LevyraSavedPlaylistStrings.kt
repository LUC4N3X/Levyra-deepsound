package com.luc4n3x.levyra.ui.i18n

internal data class SavedPlaylistCopy(
    val save: String,
    val remove: String,
    val section: String
)

internal fun savedPlaylistCopy(code: String): SavedPlaylistCopy =
    LevyraL10n.app(code).memo("saved_playlist") { p ->
        SavedPlaylistCopy(
            save = p["saved_playlist_save"],
            remove = p["saved_playlist_remove"],
            section = p["saved_playlist_section"]
        )
    }

internal fun savedPlaylistLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
