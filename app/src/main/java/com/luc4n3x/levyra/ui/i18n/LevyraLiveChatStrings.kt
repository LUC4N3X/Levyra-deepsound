package com.luc4n3x.levyra.ui.i18n

internal val liveChatKeys: Set<String> = linkedSetOf(
    "liveChat"
)

internal fun liveChatLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, liveChatKeys)

internal fun liveChatLocalizationCodes(): Set<String> = supportedLocalizationCodes()
