package com.luc4n3x.levyra.ui.i18n

internal val queueSpaceKeys: Set<String> = linkedSetOf(
    "queueSpaces",
    "queueSpacesSubtitle",
    "queueSpaceDefaultName",
    "queueSpaceNew",
    "queueSpaceNameHint",
    "queueSpaceRename",
    "queueSpaceDuplicate",
    "queueSpaceClear",
    "queueSpaceDelete",
    "queueSpaceDeleteConfirm",
    "queueSpaceDeleteLast",
    "queueSpaceAddTo",
    "queueSpaceSwitched",
    "queueSpaceEmpty"
)

internal fun queueSpaceLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, queueSpaceKeys)

internal fun queueSpaceLocalizationCodes(): Set<String> = supportedLocalizationCodes()
