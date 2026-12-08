package com.luc4n3x.levyra.ui.i18n

internal data class PodcastCopy(
    val title: String,
    val searchHint: String,
    val subscriptions: String,
    val continueListening: String,
    val history: String,
    val discover: String,
    val subscribe: String,
    val subscribed: String,
    val episodes: String,
    val markPlayed: String,
    val markUnplayed: String,
    val removeFromHistory: String,
    val clearHistory: String,
    val noResults: String,
    val loadFailed: String,
    val loadMore: String,
    val played: String,
    val minutesLeft: String,
    val emptyLibrary: String
) {
    fun minutesLeft(minutes: Long): String = minutesLeft.replace("%d", minutes.toString())
    fun all(): List<String> = listOf(
        title, searchHint, subscriptions, continueListening, history, discover, subscribe, subscribed, episodes,
        markPlayed, markUnplayed, removeFromHistory, clearHistory, noResults, loadFailed, loadMore, played, minutesLeft, emptyLibrary
    )
}

internal fun podcastCopy(code: String): PodcastCopy =
    LevyraL10n.app(code).memo("podcast") { p ->
        PodcastCopy(
            title = p["podcast_title"],
            searchHint = p["podcast_search_hint"],
            subscriptions = p["podcast_subscriptions"],
            continueListening = p["podcast_continue_listening"],
            history = p["podcast_history"],
            discover = p["podcast_discover"],
            subscribe = p["podcast_subscribe"],
            subscribed = p["podcast_subscribed"],
            episodes = p["podcast_episodes"],
            markPlayed = p["podcast_mark_played"],
            markUnplayed = p["podcast_mark_unplayed"],
            removeFromHistory = p["podcast_remove_from_history"],
            clearHistory = p["podcast_clear_history"],
            noResults = p["podcast_no_results"],
            loadFailed = p["podcast_load_failed"],
            loadMore = p["podcast_load_more"],
            played = p["podcast_played"],
            minutesLeft = p["podcast_minutes_left"],
            emptyLibrary = p["podcast_empty_library"]
        )
    }

internal fun podcastLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
