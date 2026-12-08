package com.luc4n3x.levyra.ui.i18n

import java.util.Locale

internal data class DownloadProgressCopy(
    private val downloadedOfPattern: String,
    private val queuedPattern: String,
    private val totalPattern: String,
    val openDownloads: String,
    val minimize: String,
    val showDetails: String,
    private val failedPattern: String
) {
    fun downloadedOf(done: Int, total: Int): String = String.format(Locale.ROOT, downloadedOfPattern, done, total)

    fun queued(count: Int): String = String.format(Locale.ROOT, queuedPattern, count)

    fun total(percent: Int): String = String.format(Locale.ROOT, totalPattern, percent)

    fun failed(count: Int): String = String.format(Locale.ROOT, failedPattern, count)
}

internal fun downloadProgressCopy(code: String): DownloadProgressCopy =
    LevyraL10n.app(code).memo("download_progress") { p ->
        DownloadProgressCopy(
            downloadedOfPattern = p["download_progress_downloaded_of_pattern"],
            queuedPattern = p["download_progress_queued_pattern"],
            totalPattern = p["download_progress_total_pattern"],
            openDownloads = p["download_progress_open_downloads"],
            minimize = p["download_progress_minimize"],
            showDetails = p["download_progress_show_details"],
            failedPattern = p["download_progress_failed_pattern"]
        )
    }

internal fun downloadProgressLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
