package com.luc4n3x.levyra.ui.i18n

data class PlaylistProCopy(
    val changeCover: String,
    val resetAutomaticCover: String,
    val adjustCover: String,
    val coverPreview: String,
    val cropHint: String,
    val confirmCover: String,
    val zoomOut: String,
    val zoomIn: String,
    val resetCrop: String,
    val moveCoverLeft: String,
    val moveCoverRight: String,
    val moveCoverUp: String,
    val moveCoverDown: String,
    val coverUpdateFailed: String,
    val noSearchResults: String
)

fun LevyraStrings.playlistProCopy(): PlaylistProCopy =
    LevyraL10n.app(code).memo("playlist_pro") { p ->
        PlaylistProCopy(
            changeCover = p["playlist_pro_change_cover"],
            resetAutomaticCover = p["playlist_pro_reset_automatic_cover"],
            adjustCover = p["playlist_pro_adjust_cover"],
            coverPreview = p["playlist_pro_cover_preview"],
            cropHint = p["playlist_pro_crop_hint"],
            confirmCover = p["playlist_pro_confirm_cover"],
            zoomOut = p["playlist_pro_zoom_out"],
            zoomIn = p["playlist_pro_zoom_in"],
            resetCrop = p["playlist_pro_reset_crop"],
            moveCoverLeft = p["playlist_pro_move_cover_left"],
            moveCoverRight = p["playlist_pro_move_cover_right"],
            moveCoverUp = p["playlist_pro_move_cover_up"],
            moveCoverDown = p["playlist_pro_move_cover_down"],
            coverUpdateFailed = p["playlist_pro_cover_update_failed"],
            noSearchResults = p["playlist_pro_no_search_results"]
        )
    }
