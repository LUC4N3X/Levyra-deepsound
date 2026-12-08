package com.luc4n3x.levyra.ui.i18n

internal data class CuratedCollectionsCopy(
    val decadesTitle: String,
    val decadesSubtitle: String,
    val everydayTitle: String,
    val everydaySubtitle: String,
    val browseTitle: String,
    val browseSubtitle: String
)

internal fun curatedCollectionsCopy(code: String): CuratedCollectionsCopy =
    LevyraL10n.app(code).memo("curated_collections") { p ->
        CuratedCollectionsCopy(
            decadesTitle = p["curated_collections_decades_title"],
            decadesSubtitle = p["curated_collections_decades_subtitle"],
            everydayTitle = p["curated_collections_everyday_title"],
            everydaySubtitle = p["curated_collections_everyday_subtitle"],
            browseTitle = p["curated_collections_browse_title"],
            browseSubtitle = p["curated_collections_browse_subtitle"]
        )
    }

internal fun curatedCollectionsLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
