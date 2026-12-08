package com.luc4n3x.levyra.ui.i18n

fun LevyraStrings.moreByArtist(artist: String): String = moreByArtist(code, artist)

fun moreByArtist(code: String, artist: String): String =
    LevyraL10n.app(code).withText("album_suggestion_more_by_artist", artist.trim())
