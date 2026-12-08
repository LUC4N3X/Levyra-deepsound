package com.luc4n3x.levyra.ui.i18n

internal data class SpotifySkinCopy(
    val all: String,
    val popular: String,
    val popularReleases: String,
    val latestRelease: String,
    val showDiscography: String,
    val about: String,
    val fansAlsoLike: String,
    val music: String,
    val following: String,
    val radio: String,
    val lyricsPreview: String,
    val showLyrics: String,
    val aboutArtist: String,
    val explore: String,
    val songsBy: String,
    val similarTo: String,
    val credits: String,
    val mainArtist: String,
    val searchPrompt: String,
    val discoverNew: String,
    val swipeHint: String
)

internal object LevyraSpotifySkinStrings {
    fun forCode(code: String): SpotifySkinCopy =
        LevyraL10n.app(code).memo("spotify_skin") { p ->
            SpotifySkinCopy(
                all = p["spotify_skin_all"],
                popular = p["spotify_skin_popular"],
                popularReleases = p["spotify_skin_popular_releases"],
                latestRelease = p["spotify_skin_latest_release"],
                showDiscography = p["spotify_skin_show_discography"],
                about = p["spotify_skin_about"],
                fansAlsoLike = p["spotify_skin_fans_also_like"],
                music = p["spotify_skin_music"],
                following = p["spotify_skin_following"],
                radio = p["spotify_skin_radio"],
                lyricsPreview = p["spotify_skin_lyrics_preview"],
                showLyrics = p["spotify_skin_show_lyrics"],
                aboutArtist = p["spotify_skin_about_artist"],
                explore = p["spotify_skin_explore"],
                songsBy = p["spotify_skin_songs_by"],
                similarTo = p["spotify_skin_similar_to"],
                credits = p["spotify_skin_credits"],
                mainArtist = p["spotify_skin_main_artist"],
                searchPrompt = p["spotify_skin_search_prompt"],
                discoverNew = p["spotify_skin_discover_new"],
                swipeHint = p["spotify_skin_swipe_hint"]
            )
        }
}
