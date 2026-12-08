package com.luc4n3x.levyra.ui.i18n

internal val localLibraryKeys = setOf(
    "localOnDevice",
    "localOnDeviceSubtitle",
    "localFolders",
    "localScanQuick",
    "localScanFull",
    "localRebuildLevyra",
    "localScanning",
    "localScanUpToDate",
    "localScanSummary",
    "localEmpty",
    "localPermissionRequired",
    "localGrantPermission",
    "localUnknownArtist",
    "localUnknownAlbum",
    "localHideFolder",
    "localShowFolder",
    "localFileUnavailable",
    "localDuplicatesHidden"
)

internal fun localScanFailedLocalization(code: String): String =
    LevyraL10n.app(code)["core_local_scan_failed"]

internal fun localLibraryLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, localLibraryKeys)

internal fun localLibraryLocalizationCodes(): Set<String> = supportedLocalizationCodes()
