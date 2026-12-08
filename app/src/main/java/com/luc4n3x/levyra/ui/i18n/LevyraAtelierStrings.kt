package com.luc4n3x.levyra.ui.i18n

internal data class AtelierCopy(
    val skinBody: String,
    val shelf: String,
    val shelfEmptyTitle: String,
    val shelfEmptyBody: String,
    val playCollection: String,
    val openDetails: String,
    val previousSleeve: String,
    val nextSleeve: String,
    val shelfPosition: String,
    val tracksCount: String,
    val sideA: String,
    val goToShelf: String,
    val artistLabel: String = "Artist",
    val explicit: String = "Explicit",
    val queueUpNext: String = "Up next",
    val queueMoveUp: String = "Move up",
    val queueMoveDown: String = "Move down",
    val featureTitle: String = "Selections",
    val recentAlbums: String = "Recent albums",
    val crateTitle: String = "From the crate",
    val crateReroll: String = "Dig again",
    val openCollection: String = "Collection",
    val allTools: String = "All tools",
    val queueHistoryEmpty: String = "Nothing played yet",
    val retry: String = "Try again",
    val homeEmptyBody: String = "Play something and your collection starts here."
)

internal object LevyraAtelierStrings {
    fun forCode(code: String): AtelierCopy =
        LevyraL10n.app(code).memo("atelier") { p ->
            AtelierCopy(
                skinBody = p["atelier_skin_body"],
                shelf = p["atelier_shelf"],
                shelfEmptyTitle = p["atelier_shelf_empty_title"],
                shelfEmptyBody = p["atelier_shelf_empty_body"],
                playCollection = p["atelier_play_collection"],
                openDetails = p["atelier_open_details"],
                previousSleeve = p["atelier_previous_sleeve"],
                nextSleeve = p["atelier_next_sleeve"],
                shelfPosition = p["atelier_shelf_position"],
                tracksCount = p["atelier_tracks_count"],
                sideA = p["atelier_side_a"],
                goToShelf = p["atelier_go_to_shelf"],
                artistLabel = p["atelier_artist_label"],
                explicit = p["atelier_explicit"],
                queueUpNext = p["atelier_queue_up_next"],
                queueMoveUp = p["atelier_queue_move_up"],
                queueMoveDown = p["atelier_queue_move_down"],
                featureTitle = p["atelier_feature_title"],
                recentAlbums = p["atelier_recent_albums"],
                crateTitle = p["atelier_crate_title"],
                crateReroll = p["atelier_crate_reroll"],
                openCollection = p["atelier_open_collection"],
                allTools = p["atelier_all_tools"],
                queueHistoryEmpty = p["atelier_queue_history_empty"],
                retry = p["atelier_retry"],
                homeEmptyBody = p["atelier_home_empty_body"]
            )
        }
}
