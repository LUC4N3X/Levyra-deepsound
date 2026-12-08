package com.luc4n3x.levyra.ui.i18n

internal data class ListenBrainzCopy(
    val title: String,
    val subtitle: String,
    val refresh: String,
    val import: String,
    val empty: String,
    val topWeek: String,
    val topMonth: String,
    val kindTop: String,
    val kindCreatedFor: String,
    val kindOwn: String,
    val nothingToImport: String
)

internal fun listenBrainzCopy(code: String): ListenBrainzCopy =
    LevyraL10n.app(code).memo("listen_brainz") { p ->
        ListenBrainzCopy(
            title = p["listen_brainz_title"],
            subtitle = p["listen_brainz_subtitle"],
            refresh = p["listen_brainz_refresh"],
            import = p["listen_brainz_import"],
            empty = p["listen_brainz_empty"],
            topWeek = p["listen_brainz_top_week"],
            topMonth = p["listen_brainz_top_month"],
            kindTop = p["listen_brainz_kind_top"],
            kindCreatedFor = p["listen_brainz_kind_created_for"],
            kindOwn = p["listen_brainz_kind_own"],
            nothingToImport = p["listen_brainz_nothing_to_import"]
        )
    }
