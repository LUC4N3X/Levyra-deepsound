package com.luc4n3x.levyra.ui.i18n

internal data class MonoHomeCopy(
    val all: String,
    val mood: String,
    val startHere: String,
    val trendingOverline: String,
    val rotationOverline: String,
    val rotation: String,
    val mixedForYou: String,
    val newVideos: String,
    val againOverline: String,
    val listenAgain: String,
    val freshOverline: String,
    val newAlbums: String,
    val forYouOverline: String,
    val tracksCount: String,
    val emptyBody: String,
    val retry: String,
    val momentsOverline: String,
    val moodsTitle: String,
    val genresOverline: String,
    val genresTitle: String,
    val chartsOverline: String,
    val searchPrompt: String
)

internal object LevyraMonoHomeStrings {
    fun forCode(code: String): MonoHomeCopy =
        LevyraL10n.app(code).memo("mono_home") { p ->
            MonoHomeCopy(
                all = p["mono_home_all"],
                mood = p["mono_home_mood"],
                startHere = p["mono_home_start_here"],
                trendingOverline = p["mono_home_trending_overline"],
                rotationOverline = p["mono_home_rotation_overline"],
                rotation = p["mono_home_rotation"],
                mixedForYou = p["mono_home_mixed_for_you"],
                newVideos = p["mono_home_new_videos"],
                againOverline = p["mono_home_again_overline"],
                listenAgain = p["mono_home_listen_again"],
                freshOverline = p["mono_home_fresh_overline"],
                newAlbums = p["mono_home_new_albums"],
                forYouOverline = p["mono_home_for_you_overline"],
                tracksCount = p["mono_home_tracks_count"],
                emptyBody = p["mono_home_empty_body"],
                retry = p["mono_home_retry"],
                momentsOverline = p["mono_home_moments_overline"],
                moodsTitle = p["mono_home_moods_title"],
                genresOverline = p["mono_home_genres_overline"],
                genresTitle = p["mono_home_genres_title"],
                chartsOverline = p["mono_home_charts_overline"],
                searchPrompt = p["mono_home_search_prompt"]
            )
        }
}
