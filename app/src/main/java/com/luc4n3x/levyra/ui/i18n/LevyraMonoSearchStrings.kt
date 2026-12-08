package com.luc4n3x.levyra.ui.i18n

internal data class MonoSearchCopy(
    val voiceSearch: String,
    val lyricsSearch: String,
    val lastPlayed: String,
    val lastPlayedOverline: String,
    val recentOverline: String,
    val similarToTaste: String,
    val similarOverline: String,
    val suggestionsOverline: String,
    val resultsOverline: String,
    val topResultOverline: String,
    val artistOverline: String,
    val popular: String,
    val popularOverline: String,
    val discographyOverline: String,
    val videosOverline: String,
    val fansAlsoLike: String,
    val fansOverline: String,
    val about: String,
    val aboutOverline: String,
    val explicit: String
)

internal object LevyraMonoSearchStrings {
    fun forCode(code: String): MonoSearchCopy =
        LevyraL10n.app(code).memo("mono_search") { p ->
            MonoSearchCopy(
                voiceSearch = p["mono_search_voice_search"],
                lyricsSearch = p["mono_search_lyrics_search"],
                lastPlayed = p["mono_search_last_played"],
                lastPlayedOverline = p["mono_search_last_played_overline"],
                recentOverline = p["mono_search_recent_overline"],
                similarToTaste = p["mono_search_similar_to_taste"],
                similarOverline = p["mono_search_similar_overline"],
                suggestionsOverline = p["mono_search_suggestions_overline"],
                resultsOverline = p["mono_search_results_overline"],
                topResultOverline = p["mono_search_top_result_overline"],
                artistOverline = p["mono_search_artist_overline"],
                popular = p["mono_search_popular"],
                popularOverline = p["mono_search_popular_overline"],
                discographyOverline = p["mono_search_discography_overline"],
                videosOverline = p["mono_search_videos_overline"],
                fansAlsoLike = p["mono_search_fans_also_like"],
                fansOverline = p["mono_search_fans_overline"],
                about = p["mono_search_about"],
                aboutOverline = p["mono_search_about_overline"],
                explicit = p["mono_search_explicit"]
            )
        }
}
