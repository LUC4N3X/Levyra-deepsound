package com.luc4n3x.levyra.ui.i18n

internal data class OfflineQueueCopy(
    val prefetchCustomTitle: String,
    private val prefetchCustomSubtitleTemplate: String,
    val preloading: String,
    val offlineMixes: String,
    val recentlyDownloaded: String,
    val mostPlayed: String
) {
    fun prefetchCustomSubtitle(max: Int): String = prefetchCustomSubtitleTemplate.replace("{max}", max.toString())
}

internal fun offlineQueueCopy(code: String): OfflineQueueCopy =
    LevyraL10n.app(code).memo("offline_queue") { p ->
        OfflineQueueCopy(
            prefetchCustomTitle = p["offline_queue_prefetch_custom_title"],
            prefetchCustomSubtitleTemplate = p["offline_queue_prefetch_custom_subtitle_template"],
            preloading = p["offline_queue_preloading"],
            offlineMixes = p["offline_queue_offline_mixes"],
            recentlyDownloaded = p["offline_queue_recently_downloaded"],
            mostPlayed = p["offline_queue_most_played"]
        )
    }

internal fun offlineQueueLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
