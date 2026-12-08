package com.luc4n3x.levyra.ui.i18n

internal data class LastFmCopy(
    val title: String,
    val subtitle: String,
    val refresh: String,
    val import: String,
    val empty: String,
    val loved: String,
    val topWeek: String,
    val topMonth: String,
    val topAllTime: String,
    val kindSite: String,
    val kindLoved: String,
    val kindTop: String,
    val nothingToImport: String
)

internal fun lastFmCopy(code: String): LastFmCopy =
    LevyraL10n.app(code).memo("last_fm") { p ->
        LastFmCopy(
            title = p["last_fm_title"],
            subtitle = p["last_fm_subtitle"],
            refresh = p["last_fm_refresh"],
            import = p["last_fm_import"],
            empty = p["last_fm_empty"],
            loved = p["last_fm_loved"],
            topWeek = p["last_fm_top_week"],
            topMonth = p["last_fm_top_month"],
            topAllTime = p["last_fm_top_all_time"],
            kindSite = p["last_fm_kind_site"],
            kindLoved = p["last_fm_kind_loved"],
            kindTop = p["last_fm_kind_top"],
            nothingToImport = p["last_fm_nothing_to_import"]
        )
    }
