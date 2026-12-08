package com.luc4n3x.levyra.ui.i18n

internal val smartOfflineLocalizationKeys: Set<String> = linkedSetOf(
    "smartOfflineSubtitle",
    "smartOfflineEnabled",
    "smartOfflineEnabledSubtitle",
    "smartOfflineStorageLimit",
    "smartOfflineStorageLimitSubtitle",
    "smartOfflineCustom",
    "smartOfflineCustomStorage",
    "smartOfflineCustomStorageSubtitle",
    "smartOfflinePreferFavorites",
    "smartOfflinePreferFavoritesSubtitle",
    "smartOfflineExcludedArtists",
    "smartOfflineExcludedArtistsSubtitle",
    "smartOfflineExcludedPlaylists",
    "smartOfflineExcludedPlaylistsSubtitle",
    "smartOfflineCommaSeparatedHint",
    "smartOfflineRefresh",
    "smartOfflineRefreshSubtitle",
    "smartOfflineNeverUpdated",
    "smartOfflineProtectedManual",
    "smartOfflineUpdatedDatePattern",
    "smartOfflineTitle",
    "smartOfflineMegabytes",
    "smartOfflineWifiOnly",
    "smartOfflineWifiOnlySubtitle",
    "smartOfflineChargingOnly",
    "smartOfflineChargingOnlySubtitle",
    "smartOfflineSave",
    "smartOfflineUpdatedToday",
    "smartOfflineSongCountPattern",
    "smartOfflineSongOne",
    "smartOfflineSongOther",
    "smartOfflineSongFew",
    "smartOfflineSongMany",
    "smartOfflineSongTwo",
    "smartOfflineSongZero"
)

internal fun smartOfflineLocalizationEntries(code: String, base: Map<String, String>): Map<String, String> =
    coreOverlayEntries(code, smartOfflineLocalizationKeys)
