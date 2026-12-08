package com.luc4n3x.levyra.ui.i18n

internal data class ExploreForYouCopy(val title: String, val subtitle: String)

internal fun exploreForYouCopy(code: String): ExploreForYouCopy =
    LevyraL10n.app(code).memo("explore_for_you") { p ->
        ExploreForYouCopy(
            title = p["explore_for_you_title"],
            subtitle = p["explore_for_you_subtitle"]
        )
    }

internal fun exploreForYouLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
