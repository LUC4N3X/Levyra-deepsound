package com.luc4n3x.levyra.domain

private const val HI_RES_KBPS = 2_304
private const val LOSSLESS_KBPS = 1_411

fun audioQualityRank(label: String?): Int {
    val key = label?.trim()?.lowercase() ?: return 0
    return when {
        key == "losslesshires" -> HI_RES_KBPS
        key == "lossless" -> LOSSLESS_KBPS
        key.startsWith("hq") && key.length > 2 && key.drop(2).all { it.isDigit() } ->
            key.drop(2).toInt().coerceIn(0, HI_RES_KBPS)
        key == "high" -> 320
        key == "standard" -> 160
        key == "low" -> 96
        key == "auto" -> HI_RES_KBPS
        else -> 0
    }
}

fun highestQualityCopyWins(downloadQuality: String?, streamingQuality: String?): Boolean =
    audioQualityRank(downloadQuality) >= audioQualityRank(streamingQuality)
