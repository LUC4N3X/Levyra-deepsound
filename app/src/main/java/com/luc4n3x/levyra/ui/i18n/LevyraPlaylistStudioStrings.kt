package com.luc4n3x.levyra.ui.i18n

internal val playlistStudioKeys: Set<String> = linkedSetOf(
    "playlistStudio",
    "playlistStudioNew",
    "playlistStudioEdit",
    "playlistStudioOpen",
    "playlistStudioNameHint",
    "playlistStudioNameRequired",
    "playlistStudioCover",
    "playlistStudioCoverCurrent",
    "playlistStudioCoverAutomatic",
    "playlistStudioCoverArtwork",
    "playlistStudioCoverMosaic",
    "playlistStudioCoverSpotlight",
    "playlistStudioCoverSignal",
    "playlistStudioCoverPhoto",
    "playlistStudioChooseArtwork",
    "playlistStudioAddSongs",
    "playlistStudioSearchLibrary",
    "playlistStudioInPlaylist",
    "playlistStudioStateSaved",
    "playlistStudioStateUnsaved",
    "playlistStudioStateSaving",
    "playlistStudioStateFailed",
    "playlistStudioRetry",
    "playlistStudioRemoved",
    "playlistStudioMoved",
    "playlistStudioUndo",
    "playlistStudioEmptyTitle",
    "playlistStudioEmptyBody",
    "playlistStudioLibraryEmpty",
    "playlistStudioLoading",
    "playlistStudioDiscardTitle",
    "playlistStudioDiscardBody",
    "playlistStudioDiscard",
    "playlistStudioKeepEditing"
)

internal fun playlistStudioLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playlistStudioKeys)

internal fun playlistStudioLocalizationCodes(): Set<String> = supportedLocalizationCodes()
