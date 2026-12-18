package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.player.offline.DownloadQualityTier

internal data class DownloadQualityCopy(
    val title: String,
    val checking: String,
    val checkingMore: String,
    val hiResLossless: String,
    val lossless: String,
    val high: String,
    val standard: String,
    val compact: String,
    val compressed: String,
    val best: String,
    val unavailableTitle: String,
    val unavailableBody: String,
    val errorTitle: String,
    val errorBody: String,
    val retry: String,
    val qualityLost: String
) {
    fun tierTitle(tier: DownloadQualityTier): String = when (tier) {
        DownloadQualityTier.HiResLossless -> hiResLossless
        DownloadQualityTier.Lossless -> lossless
        DownloadQualityTier.High -> high
        DownloadQualityTier.Standard -> standard
        DownloadQualityTier.Compact -> compact
    }

    fun deliveredQuality(tier: DownloadQualityTier, codec: String, kbps: Int): String =
        listOfNotNull(tierTitle(tier), codec.takeIf { it.isNotBlank() }, kbps.takeIf { it > 0 }?.let { "$it kbps" })
            .joinToString(" · ")
}

internal object LevyraDownloadQualityStrings {
    fun forCode(code: String): DownloadQualityCopy =
        LevyraL10n.app(code).memo("download_quality") { p ->
            DownloadQualityCopy(
                title = p["download_quality_title"],
                checking = p["download_quality_checking"],
                checkingMore = p["download_quality_checking_more"],
                hiResLossless = p["download_quality_hi_res_lossless"],
                lossless = p["download_quality_lossless"],
                high = p["download_quality_high"],
                standard = p["download_quality_standard"],
                compact = p["download_quality_compact"],
                compressed = p["download_quality_compressed"],
                best = p["download_quality_best"],
                unavailableTitle = p["download_quality_unavailable_title"],
                unavailableBody = p["download_quality_unavailable_body"],
                errorTitle = p["download_quality_error_title"],
                errorBody = p["download_quality_error_body"],
                retry = p["download_quality_retry"],
                qualityLost = p["download_quality_quality_lost"]
            )
        }
}
