package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.HomeCompositionMode

import com.luc4n3x.levyra.domain.HomeSectionId

internal data class HomeCompositionCopy(
    val stageHeading: String,
    val inUse: String,
    val originalName: String,
    val customName: String,
    val levyraName: String,
    val originalBody: String,
    val customBody: String,
    val levyraBody: String,
    val changesLabel: String,
    val staysLabel: String,
    val originalChanges: String,
    val customChanges: String,
    val levyraChanges: String,
    val staysText: String,
    val backToOriginal: String,
    val restoreBody: String,
    val restoreConfirm: String,
    val inYourHome: String,
    val toAdd: String,
    val dragHint: String,
    val remove: String,
    val add: String,
    val lastBlockHint: String,
    val resetOrder: String,
    val allAdded: String,
    val justAdded: String,
    val skinFeedName: String,
    val skinFeedBody: String,
    val genreChips: String,
    val speedDial: String,
    val spotlight: String,
    val discovery: String,
    val personalOrbit: String,
    val favoriteRadio: String,
    val editorialCollections: String,
    val quickPicks: String,
    val forgottenFavorites: String,
    val albumsForYou: String,
    val trendingArtists: String,
    val newReleases: String,
    val musicVideos: String,
    val releaseRadar: String,
    val similarArtists: String,
    val moreSections: String,
    val resonance: String,
    val charts: String
)

internal fun HomeCompositionCopy.modeName(mode: HomeCompositionMode): String = when (mode) {
    HomeCompositionMode.Original -> originalName
    HomeCompositionMode.Custom -> customName
    HomeCompositionMode.Levyra -> levyraName
}

internal fun HomeCompositionCopy.modeBody(mode: HomeCompositionMode): String = when (mode) {
    HomeCompositionMode.Original -> originalBody
    HomeCompositionMode.Custom -> customBody
    HomeCompositionMode.Levyra -> levyraBody
}

internal fun HomeCompositionCopy.modeChanges(mode: HomeCompositionMode): String = when (mode) {
    HomeCompositionMode.Original -> originalChanges
    HomeCompositionMode.Custom -> customChanges
    HomeCompositionMode.Levyra -> levyraChanges
}

internal fun HomeCompositionCopy.sectionMeaning(id: HomeSectionId): String = when (id) {
    HomeSectionId.GenreChips -> genreChips
    HomeSectionId.SpeedDial -> speedDial
    HomeSectionId.Spotlight -> spotlight
    HomeSectionId.Discovery -> discovery
    HomeSectionId.PersonalOrbit -> personalOrbit
    HomeSectionId.FavoriteRadio -> favoriteRadio
    HomeSectionId.EditorialCollections -> editorialCollections
    HomeSectionId.QuickPicks -> quickPicks
    HomeSectionId.ForgottenFavorites -> forgottenFavorites
    HomeSectionId.AlbumsForYou -> albumsForYou
    HomeSectionId.TrendingArtists -> trendingArtists
    HomeSectionId.NewReleases -> newReleases
    HomeSectionId.MusicVideos -> musicVideos
    HomeSectionId.ReleaseRadar -> releaseRadar
    HomeSectionId.SimilarArtists -> similarArtists
    HomeSectionId.MoreSections -> moreSections
    HomeSectionId.Resonance -> resonance
    HomeSectionId.Charts -> charts
}

internal object LevyraHomeCompositionStrings {
    fun forCode(code: String): HomeCompositionCopy =
        LevyraL10n.app(code).memo("home_composition") { p ->
            HomeCompositionCopy(
                stageHeading = p["home_composition_stage_heading"],
                inUse = p["home_composition_in_use"],
                originalName = p["home_composition_original_name"],
                customName = p["home_composition_custom_name"],
                levyraName = p["home_composition_levyra_name"],
                originalBody = p["home_composition_original_body"],
                customBody = p["home_composition_custom_body"],
                levyraBody = p["home_composition_levyra_body"],
                changesLabel = p["home_composition_changes_label"],
                staysLabel = p["home_composition_stays_label"],
                originalChanges = p["home_composition_original_changes"],
                customChanges = p["home_composition_custom_changes"],
                levyraChanges = p["home_composition_levyra_changes"],
                staysText = p["home_composition_stays_text"],
                backToOriginal = p["home_composition_back_to_original"],
                restoreBody = p["home_composition_restore_body"],
                restoreConfirm = p["home_composition_restore_confirm"],
                inYourHome = p["home_composition_in_your_home"],
                toAdd = p["home_composition_to_add"],
                dragHint = p["home_composition_drag_hint"],
                remove = p["home_composition_remove"],
                add = p["home_composition_add"],
                lastBlockHint = p["home_composition_last_block_hint"],
                resetOrder = p["home_composition_reset_order"],
                allAdded = p["home_composition_all_added"],
                justAdded = p["home_composition_just_added"],
                skinFeedName = p["home_composition_skin_feed_name"],
                skinFeedBody = p["home_composition_skin_feed_body"],
                genreChips = p["home_composition_genre_chips"],
                speedDial = p["home_composition_speed_dial"],
                spotlight = p["home_composition_spotlight"],
                discovery = p["home_composition_discovery"],
                personalOrbit = p["home_composition_personal_orbit"],
                favoriteRadio = p["home_composition_favorite_radio"],
                editorialCollections = p["home_composition_editorial_collections"],
                quickPicks = p["home_composition_quick_picks"],
                forgottenFavorites = p["home_composition_forgotten_favorites"],
                albumsForYou = p["home_composition_albums_for_you"],
                trendingArtists = p["home_composition_trending_artists"],
                newReleases = p["home_composition_new_releases"],
                musicVideos = p["home_composition_music_videos"],
                releaseRadar = p["home_composition_release_radar"],
                similarArtists = p["home_composition_similar_artists"],
                moreSections = p["home_composition_more_sections"],
                resonance = p["home_composition_resonance"],
                charts = p["home_composition_charts"]
            )
        }
}
