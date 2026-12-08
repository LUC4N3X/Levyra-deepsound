package com.luc4n3x.levyra.ui.i18n

import androidx.compose.runtime.Composable

import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin

internal enum class HomeSubtitle {
    OfflineDownloads,
    OfflinePlaylists,
    OfflineFavorites,
    OfflineRecent,
    Orbit,
    QuickPicks,
    ForgottenFavorites,
    AlbumsForYou,
    NewAlbums,
    TrendingArtists,
    NewReleases,
    TrendingVideos,
    NewVideos,
    ReleaseRadar,
    SimilarArtists,
    MoreMusic,
    CuratedPlaylists,
    Collections,
    DailyDiscover,
    FavoriteRadio,
    ChartMarket
}

internal data class HomeSectionSubtitles(
    val offlineDownloads: String,
    val offlinePlaylists: String,
    val offlineFavorites: String,
    val offlineRecent: String,
    val orbit: String,
    val quickPicks: String,
    val forgottenFavorites: String,
    val albumsForYou: String,
    val newAlbums: String,
    val trendingArtists: String,
    val newReleases: String,
    val trendingVideos: String,
    val newVideos: String,
    val releaseRadar: String,
    val similarArtists: String,
    val moreMusic: String,
    val curatedPlaylists: String,
    val collections: String,
    val dailyDiscover: String,
    val favoriteRadio: String,
    val chartMarket: String
) {
    operator fun get(subtitle: HomeSubtitle): String = when (subtitle) {
        HomeSubtitle.OfflineDownloads -> offlineDownloads
        HomeSubtitle.OfflinePlaylists -> offlinePlaylists
        HomeSubtitle.OfflineFavorites -> offlineFavorites
        HomeSubtitle.OfflineRecent -> offlineRecent
        HomeSubtitle.Orbit -> orbit
        HomeSubtitle.QuickPicks -> quickPicks
        HomeSubtitle.ForgottenFavorites -> forgottenFavorites
        HomeSubtitle.AlbumsForYou -> albumsForYou
        HomeSubtitle.NewAlbums -> newAlbums
        HomeSubtitle.TrendingArtists -> trendingArtists
        HomeSubtitle.NewReleases -> newReleases
        HomeSubtitle.TrendingVideos -> trendingVideos
        HomeSubtitle.NewVideos -> newVideos
        HomeSubtitle.ReleaseRadar -> releaseRadar
        HomeSubtitle.SimilarArtists -> similarArtists
        HomeSubtitle.MoreMusic -> moreMusic
        HomeSubtitle.CuratedPlaylists -> curatedPlaylists
        HomeSubtitle.Collections -> collections
        HomeSubtitle.DailyDiscover -> dailyDiscover
        HomeSubtitle.FavoriteRadio -> favoriteRadio
        HomeSubtitle.ChartMarket -> chartMarket
    }
}

internal fun homeSectionSubtitles(code: String): HomeSectionSubtitles =
    LevyraL10n.app(code).memo("home_subtitle") { p ->
        HomeSectionSubtitles(
            offlineDownloads = p["home_subtitle_offline_downloads"],
            offlinePlaylists = p["home_subtitle_offline_playlists"],
            offlineFavorites = p["home_subtitle_offline_favorites"],
            offlineRecent = p["home_subtitle_offline_recent"],
            orbit = p["home_subtitle_orbit"],
            quickPicks = p["home_subtitle_quick_picks"],
            forgottenFavorites = p["home_subtitle_forgotten_favorites"],
            albumsForYou = p["home_subtitle_albums_for_you"],
            newAlbums = p["home_subtitle_new_albums"],
            trendingArtists = p["home_subtitle_trending_artists"],
            newReleases = p["home_subtitle_new_releases"],
            trendingVideos = p["home_subtitle_trending_videos"],
            newVideos = p["home_subtitle_new_videos"],
            releaseRadar = p["home_subtitle_release_radar"],
            similarArtists = p["home_subtitle_similar_artists"],
            moreMusic = p["home_subtitle_more_music"],
            curatedPlaylists = p["home_subtitle_curated_playlists"],
            collections = p["home_subtitle_collections"],
            dailyDiscover = p["home_subtitle_daily_discover"],
            favoriteRadio = p["home_subtitle_favorite_radio"],
            chartMarket = p["home_subtitle_chart_market"]
        )
    }

internal fun homeSectionSubtitleLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal const val HOME_SUBTITLE_OFFLINE_DOWNLOADS = 0

internal const val HOME_SUBTITLE_OFFLINE_PLAYLISTS = 1

internal const val HOME_SUBTITLE_OFFLINE_FAVORITES = 2

internal const val HOME_SUBTITLE_OFFLINE_RECENT = 3

internal const val HOME_SUBTITLE_ORBIT = 4

internal const val HOME_SUBTITLE_QUICK_PICKS = 5

internal const val HOME_SUBTITLE_FORGOTTEN_FAVORITES = 6

internal const val HOME_SUBTITLE_ALBUMS = 7

internal const val HOME_SUBTITLE_TRENDING_ARTISTS = 8

internal const val HOME_SUBTITLE_NEW_RELEASES = 9

internal const val HOME_SUBTITLE_VIDEOS = 10

internal const val HOME_SUBTITLE_RELEASE_RADAR = 11

internal const val HOME_SUBTITLE_SIMILAR_ARTISTS = 12

internal const val HOME_SUBTITLE_MORE_MUSIC = 13

internal const val HOME_SUBTITLE_CURATED_PLAYLISTS = 14

internal const val HOME_SUBTITLE_COLLECTIONS = 15

internal const val HOME_SUBTITLE_DAILY_DISCOVER = 16

internal const val HOME_SUBTITLE_FAVORITE_RADIO = 17

internal const val HOME_SUBTITLE_CHART_MARKET = 18

internal const val HOME_SUBTITLE_YOUR_MUSIC = 19

internal fun homeSubtitleFor(key: Int, title: String, strings: LevyraStrings): String? {
    val subtitle = when (key) {
        HOME_SUBTITLE_OFFLINE_DOWNLOADS -> HomeSubtitle.OfflineDownloads
        HOME_SUBTITLE_OFFLINE_PLAYLISTS -> HomeSubtitle.OfflinePlaylists
        HOME_SUBTITLE_OFFLINE_FAVORITES -> HomeSubtitle.OfflineFavorites
        HOME_SUBTITLE_OFFLINE_RECENT -> HomeSubtitle.OfflineRecent
        HOME_SUBTITLE_ORBIT -> HomeSubtitle.Orbit
        HOME_SUBTITLE_QUICK_PICKS -> HomeSubtitle.QuickPicks
        HOME_SUBTITLE_FORGOTTEN_FAVORITES -> HomeSubtitle.ForgottenFavorites
        HOME_SUBTITLE_ALBUMS -> if (title == strings.albumsForYou) HomeSubtitle.AlbumsForYou else HomeSubtitle.NewAlbums
        HOME_SUBTITLE_TRENDING_ARTISTS -> HomeSubtitle.TrendingArtists
        HOME_SUBTITLE_NEW_RELEASES -> HomeSubtitle.NewReleases
        HOME_SUBTITLE_VIDEOS -> if (title == strings.homeTrendingVideoShelfTitle) HomeSubtitle.TrendingVideos else HomeSubtitle.NewVideos
        HOME_SUBTITLE_RELEASE_RADAR -> HomeSubtitle.ReleaseRadar
        HOME_SUBTITLE_SIMILAR_ARTISTS -> HomeSubtitle.SimilarArtists
        HOME_SUBTITLE_MORE_MUSIC -> HomeSubtitle.MoreMusic
        HOME_SUBTITLE_CURATED_PLAYLISTS -> HomeSubtitle.CuratedPlaylists
        HOME_SUBTITLE_COLLECTIONS -> HomeSubtitle.Collections
        HOME_SUBTITLE_DAILY_DISCOVER -> HomeSubtitle.DailyDiscover
        HOME_SUBTITLE_FAVORITE_RADIO -> HomeSubtitle.FavoriteRadio
        HOME_SUBTITLE_CHART_MARKET -> HomeSubtitle.ChartMarket
        HOME_SUBTITLE_YOUR_MUSIC -> return youtubeMusicHomeCopy(strings.code).source
        else -> return null
    }
    return homeSectionSubtitles(strings.code)[subtitle]
}

@Composable

internal fun defaultHomeSubtitle(key: Int, title: String): String? =
    if (LevyraIsDefaultSkin) homeSubtitleFor(key, title, LocalLevyraStrings.current) else null
