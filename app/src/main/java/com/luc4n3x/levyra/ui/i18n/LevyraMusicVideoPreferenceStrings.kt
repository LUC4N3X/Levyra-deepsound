package com.luc4n3x.levyra.ui.i18n

internal val musicVideoPreferenceKeys: Set<String> = linkedSetOf(
    "musicVideoPreference",
    "musicVideoPreferenceSubtitle",
    "musicVideoAutomatic",
    "musicVideoPreferAudio",
    "musicVideoPreferVideo",
    "musicVideoRememberLast"
)

internal fun musicVideoPreferenceLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, musicVideoPreferenceKeys)

internal fun musicVideoPreferenceLocalizationCodes(): Set<String> = supportedLocalizationCodes()
