package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.PlaylistImportFailureKind

fun playlistImportStartedMessage(code: String): String = LevyraL10n.app(code)["playlist_import_started"]

fun playlistImportAlreadyRunningMessage(code: String): String = LevyraL10n.app(code)["playlist_import_already_running"]

fun playlistImportSuccessMessage(code: String, count: Int, playlistName: String): String =
    LevyraL10n.app(code).fill("playlist_import_success_tpl", count, playlistName)

fun playlistImportSuccessMessage(
    code: String,
    importedCount: Int,
    requestedCount: Int,
    playlistName: String
): String {
    if (requestedCount <= importedCount) return playlistImportSuccessMessage(code, importedCount, playlistName)
    return LevyraL10n.app(code).fill("playlist_import_success_partial_tpl", importedCount, requestedCount, playlistName)
}

fun playlistImportFailureMessage(code: String): String = LevyraL10n.app(code)["playlist_import_failure"]

fun playlistImportFailureMessage(
    code: String,
    kind: PlaylistImportFailureKind,
    limit: Int? = null
): String {
    val pack = LevyraL10n.app(code)
    val raw = when (kind) {
        PlaylistImportFailureKind.INVALID_INPUT -> pack["playlist_import_failure_invalid_input"]
        PlaylistImportFailureKind.NOT_AVAILABLE -> pack["playlist_import_failure_not_available"]
        PlaylistImportFailureKind.TOO_LARGE -> pack["playlist_import_failure_too_large"]
        PlaylistImportFailureKind.NO_MATCHES -> pack["playlist_import_failure_no_matches"]
        PlaylistImportFailureKind.NETWORK -> pack["playlist_import_failure_network"]
        PlaylistImportFailureKind.PROVIDER_CHANGED -> pack["playlist_import_failure_provider_changed"]
        PlaylistImportFailureKind.STORAGE -> pack["playlist_import_failure_storage"]
        PlaylistImportFailureKind.UNSUPPORTED_SOURCE,
        PlaylistImportFailureKind.AUTH_REQUIRED -> playlistImportHubCopy(code)["fUnsupported"]
        PlaylistImportFailureKind.NOT_A_PLAYLIST -> playlistImportHubCopy(code)["fNotPlaylist"]
        PlaylistImportFailureKind.RATE_LIMITED -> playlistImportHubCopy(code)["fRateLimited"]
        PlaylistImportFailureKind.FILE_MALFORMED -> playlistImportHubCopy(code)["fMalformed"]
        PlaylistImportFailureKind.NO_USABLE_TRACKS -> playlistImportHubCopy(code)["fNoTracks"]
    }
    val limitText = limit?.let { pack.fill("playlist_import_limit_suffix", it) }.orEmpty()
    return raw.replace("{limit}", limitText)
}

fun playlistImportDismissMessage(code: String): String = LevyraL10n.app(code)["playlist_import_dismiss"]
