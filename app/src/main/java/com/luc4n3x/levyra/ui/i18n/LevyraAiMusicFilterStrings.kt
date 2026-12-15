package com.luc4n3x.levyra.ui.i18n

internal data class AiMusicFilterCopy(
    val title: String,
    val skip: String,
    val skipSubtitle: String,
    val includeSuspected: String,
    val includeSuspectedSubtitle: String,
    val allowManual: String,
    val allowManualSubtitle: String,
    val blockedSongs: String,
    val blockedSongsEmpty: String,
    val unblock: String,
    val classifications: String,
    val classificationsEmpty: String,
    val blockSong: String,
    val unblockSong: String,
    val label: String,
    val markAiMusic: String,
    val markAiVoice: String,
    val markNotAi: String,
    val clearLabel: String,
    val sourceYoutube: String,
    val sourceYoutubeVideo: String,
    val sourceUser: String,
    val skipped: String
)

internal fun aiMusicFilterCopy(code: String): AiMusicFilterCopy =
    LevyraL10n.app(code).memo("ai_filter") { p ->
        AiMusicFilterCopy(
            title = p["ai_filter_title"],
            skip = p["ai_filter_skip"],
            skipSubtitle = p["ai_filter_skip_subtitle"],
            includeSuspected = p["ai_filter_include_suspected"],
            includeSuspectedSubtitle = p["ai_filter_include_suspected_subtitle"],
            allowManual = p["ai_filter_allow_manual"],
            allowManualSubtitle = p["ai_filter_allow_manual_subtitle"],
            blockedSongs = p["ai_filter_blocked_songs"],
            blockedSongsEmpty = p["ai_filter_blocked_songs_empty"],
            unblock = p["ai_filter_unblock"],
            classifications = p["ai_filter_classifications"],
            classificationsEmpty = p["ai_filter_classifications_empty"],
            blockSong = p["ai_filter_block_song"],
            unblockSong = p["ai_filter_unblock_song"],
            label = p["ai_filter_label"],
            markAiMusic = p["ai_filter_mark_ai_music"],
            markAiVoice = p["ai_filter_mark_ai_voice"],
            markNotAi = p["ai_filter_mark_not_ai"],
            clearLabel = p["ai_filter_clear_label"],
            sourceYoutube = p["ai_filter_source_youtube"],
            sourceYoutubeVideo = p["ai_filter_source_youtube_video"],
            sourceUser = p["ai_filter_source_user"],
            skipped = p["ai_filter_skipped"]
        )
    }

internal fun aiMusicFilterLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
