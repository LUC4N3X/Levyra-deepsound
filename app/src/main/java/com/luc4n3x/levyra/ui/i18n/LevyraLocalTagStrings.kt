package com.luc4n3x.levyra.ui.i18n

internal val localTagKeys: Set<String> = linkedSetOf(
    "localFullTagSearchHint",
    "localEditTags",
    "localTagEditorTitle",
    "localTagEditorSubtitle",
    "localTagTitle",
    "localTagArtist",
    "localTagAlbum",
    "localTagAlbumArtist",
    "localTagGenre",
    "localTagYear",
    "localTagTrack",
    "localTagDisc",
    "localTagComposer",
    "localTagLyricist",
    "localTagComment",
    "localTagCopyright",
    "localTagCredits",
    "localTagSave",
    "localTagSaving",
    "localTagSaved",
    "localTagWriteFailed",
    "localTagUnsupported",
    "localTagTooLarge",
    "localTagPermissionDenied",
    "localTagArtwork",
    "localTagChangeArtwork",
    "localTagRemoveArtwork",
    "localTagLyrics",
    "localTagFileMissing",
    "localTagNoSpace",
    "localTagArtworkInvalid"
)

internal fun localTagLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, localTagKeys)

internal fun localTagLocalizationCodes(): Set<String> = supportedLocalizationCodes()
