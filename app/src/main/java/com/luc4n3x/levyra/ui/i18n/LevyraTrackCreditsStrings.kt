package com.luc4n3x.levyra.ui.i18n

internal data class TrackCreditsCopy(
    val title: String,
    val artists: String,
    val performance: String,
    val composition: String,
    val production: String,
    val otherCredits: String,
    val release: String,
    val mainArtist: String,
    val participatingArtist: String,
    val album: String,
    val releaseDate: String,
    val label: String,
    val phonographicCopyright: String,
    val copyright: String,
    val isrc: String,
    val upc: String,
    val sourcePrefix: String,
    val loading: String,
    val emptyTitle: String,
    val emptyBody: String,
    val unavailableTitle: String,
    val unavailableBody: String,
    val retry: String,
    val openArtist: String,
    val writtenBy: String
)

internal fun LevyraStrings.trackCreditsCopy(): TrackCreditsCopy =
    LevyraL10n.app(code).memo("track_credits") { p ->
        TrackCreditsCopy(
            title = p["track_credits_title"],
            artists = p["track_credits_artists"],
            performance = p["track_credits_performance"],
            composition = p["track_credits_composition"],
            production = p["track_credits_production"],
            otherCredits = p["track_credits_other_credits"],
            release = p["track_credits_release"],
            mainArtist = p["track_credits_main_artist"],
            participatingArtist = p["track_credits_participating_artist"],
            album = p["track_credits_album"],
            releaseDate = p["track_credits_release_date"],
            label = p["track_credits_label"],
            phonographicCopyright = p["track_credits_phonographic_copyright"],
            copyright = p["track_credits_copyright"],
            isrc = p["track_credits_isrc"],
            upc = p["track_credits_upc"],
            sourcePrefix = p["track_credits_source_prefix"],
            loading = p["track_credits_loading"],
            emptyTitle = p["track_credits_empty_title"],
            emptyBody = p["track_credits_empty_body"],
            unavailableTitle = p["track_credits_unavailable_title"],
            unavailableBody = p["track_credits_unavailable_body"],
            retry = p["track_credits_retry"],
            openArtist = p["track_credits_open_artist"],
            writtenBy = p["track_credits_written_by"]
        )
    }
