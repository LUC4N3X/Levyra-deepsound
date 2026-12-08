package com.luc4n3x.levyra.ui.i18n

internal data class YouTubeMusicSkinCopy(
    val playAll: String,
    val more: String,
    val search: String,
    val settings: String,
    val homeUnavailable: String,
    val retry: String,
    val explicit: String,
    val upNext: String,
    val lyrics: String,
    val related: String,
    val song: String,
    val video: String,
    val playingFrom: String,
    val save: String,
    val share: String,
    val subscribe: String,
    val radio: String,
    val shuffle: String,
    val download: String,
    val music: String,
    val latestRelease: String,
    val fromYourLibrary: String,
    val fansMightLike: String,
    val about: String,
    val dailyDiscovery: String,
    val playlistsBy: (String) -> String,
    val songs: (Int) -> String
)

internal object LevyraYouTubeMusicSkinStrings {
    fun forCode(code: String): YouTubeMusicSkinCopy =
        LevyraL10n.app(code).memo("you_tube_music_skin") { p ->
            YouTubeMusicSkinCopy(
                playAll = p["you_tube_music_skin_play_all"],
                more = p["you_tube_music_skin_more"],
                search = p["you_tube_music_skin_search"],
                settings = p["you_tube_music_skin_settings"],
                homeUnavailable = p["you_tube_music_skin_home_unavailable"],
                retry = p["you_tube_music_skin_retry"],
                explicit = p["you_tube_music_skin_explicit"],
                upNext = p["you_tube_music_skin_up_next"],
                lyrics = p["you_tube_music_skin_lyrics"],
                related = p["you_tube_music_skin_related"],
                song = p["you_tube_music_skin_song"],
                video = p["you_tube_music_skin_video"],
                playingFrom = p["you_tube_music_skin_playing_from"],
                save = p["you_tube_music_skin_save"],
                share = p["you_tube_music_skin_share"],
                subscribe = p["you_tube_music_skin_subscribe"],
                radio = p["you_tube_music_skin_radio"],
                shuffle = p["you_tube_music_skin_shuffle"],
                download = p["you_tube_music_skin_download"],
                music = p["you_tube_music_skin_music"],
                latestRelease = p["you_tube_music_skin_latest_release"],
                fromYourLibrary = p["you_tube_music_skin_from_your_library"],
                fansMightLike = p["you_tube_music_skin_fans_might_like"],
                about = p["you_tube_music_skin_about"],
                dailyDiscovery = p["you_tube_music_skin_daily_discovery"],
                playlistsBy = { s -> p.withText("you_tube_music_skin_playlists_by", s) },
                songs = { n -> p.withCountOneOther("you_tube_music_skin_songs", n) }
            )
        }
}
