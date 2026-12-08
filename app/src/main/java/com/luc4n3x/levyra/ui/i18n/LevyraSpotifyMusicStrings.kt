package com.luc4n3x.levyra.ui.i18n

internal fun spotifyNewReleasesForYou(code: String): String = LevyraL10n.app(code)["spotify_new_releases_for_you"]

internal fun spotifyNewReleasesLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
