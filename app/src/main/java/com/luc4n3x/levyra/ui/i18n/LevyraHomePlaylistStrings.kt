package com.luc4n3x.levyra.ui.i18n

internal data class HomePlaylistCopy(val hide: String, val hidden: String, val show: String)

internal fun homePlaylistCopy(code: String): HomePlaylistCopy =
    LevyraL10n.app(code).memo("home_playlist") { p ->
        HomePlaylistCopy(hide = p["home_playlist_hide"], hidden = p["home_playlist_hidden"], show = p["home_playlist_show"])
    }
