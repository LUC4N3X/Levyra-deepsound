package com.luc4n3x.levyra.ui.i18n

internal val organizationKeys: Set<String> = linkedSetOf(
    "ambientMode",
    "ambientModeSubtitle",
    "ambientOpen",
    "ambientExit",
    "ambientSettingsTitle",
    "ambientBrightness",
    "ambientAutoDim",
    "ambientPixelShift",
    "ambientProximityBlackout",
    "ambientShowLyrics",
    "ambientShowCanvas",
    "ambientNothingPlaying",
    "forgottenFavorites",
    "forgottenFavoritesSubtitle",
    "excludeArtist",
    "includeArtist",
    "excludedArtists",
    "excludedArtistsEmpty",
    "playlistTags",
    "newPlaylistTag",
    "playlistTagName",
    "editPlaylistTags",
    "filterByTag",
    "playlistTagLimitReached",
    "hidePlaylist",
    "unhidePlaylist",
    "hiddenPlaylists",
    "hiddenPlaylistsEmpty"
)

internal fun organizationLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, organizationKeys)

internal fun organizationLocalizationCodes(): Set<String> = supportedLocalizationCodes()
