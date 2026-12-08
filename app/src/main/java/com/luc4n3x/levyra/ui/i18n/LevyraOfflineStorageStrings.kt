package com.luc4n3x.levyra.ui.i18n

internal val offlineStorageKeys: Set<String> = linkedSetOf(
    "offlineSavedForListening",
    "offlineStorageFull",
    "offlineRestoreFolderAccess",
    "offlineFolderAccessMismatch"
)

internal fun offlineStorageLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, offlineStorageKeys)

internal fun offlineStorageLocalizationCodes(): Set<String> = supportedLocalizationCodes()
