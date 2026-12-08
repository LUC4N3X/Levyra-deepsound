package com.luc4n3x.levyra.ui.i18n

internal val profileKeys: Set<String> = linkedSetOf(
    "profilePhoto",
    "profilePhotoAddSubtitle",
    "profilePhotoChangeSubtitle",
    "profilePhotoRemove",
    "profilePhotoFailed"
)

internal fun profileLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, profileKeys)
