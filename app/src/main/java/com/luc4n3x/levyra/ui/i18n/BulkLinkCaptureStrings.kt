package com.luc4n3x.levyra.ui.i18n

internal data class BulkLinkCaptureCopy(
    val title: String,
    val detected: String,
    val found: String,
    val duplicates: String,
    val unrecognized: String,
    val resolving: String,
    val noTracks: String,
    val savePlaylist: String,
    val playlistName: String
) {
    fun detected(count: Int): String = detected.withCount(count)
    fun found(count: Int): String = found.withCount(count)
    fun duplicates(count: Int): String = duplicates.withCount(count)
    fun unrecognized(count: Int): String = unrecognized.withCount(count)
    fun resolving(count: Int): String = resolving.withCount(count)

    private fun String.withCount(count: Int): String = replace("{n}", count.toString())
}

internal fun bulkLinkCaptureCopy(code: String): BulkLinkCaptureCopy =
    LevyraL10n.app(code).memo("bulk_link_capture") { p ->
        BulkLinkCaptureCopy(
            title = p["bulk_link_capture_title"],
            detected = p["bulk_link_capture_detected"],
            found = p["bulk_link_capture_found"],
            duplicates = p["bulk_link_capture_duplicates"],
            unrecognized = p["bulk_link_capture_unrecognized"],
            resolving = p["bulk_link_capture_resolving"],
            noTracks = p["bulk_link_capture_no_tracks"],
            savePlaylist = p["bulk_link_capture_save_playlist"],
            playlistName = p["bulk_link_capture_playlist_name"]
        )
    }

internal fun bulkLinkCaptureLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
