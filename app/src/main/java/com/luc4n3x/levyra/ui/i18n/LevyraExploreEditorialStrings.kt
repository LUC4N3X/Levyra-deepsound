package com.luc4n3x.levyra.ui.i18n

internal data class ExploreEditorialCopy(
    val newsTitle: String,
    val newsMore: String,
    val releasesTitle: String,
    val justNow: String,
    val minutesAgo: String,
    val hoursAgo: String,
    val daysAgo: String,
    val readStory: String
)

internal fun exploreEditorialCopy(code: String): ExploreEditorialCopy =
    LevyraL10n.app(code).memo("explore_editorial") { p ->
        ExploreEditorialCopy(
            newsTitle = p["explore_editorial_news_title"],
            newsMore = p["explore_editorial_news_more"],
            releasesTitle = p["explore_editorial_releases_title"],
            justNow = p["explore_editorial_just_now"],
            minutesAgo = p["explore_editorial_minutes_ago"],
            hoursAgo = p["explore_editorial_hours_ago"],
            daysAgo = p["explore_editorial_days_ago"],
            readStory = p["explore_editorial_read_story"]
        )
    }

internal fun exploreEditorialLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
