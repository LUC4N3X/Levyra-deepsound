package com.luc4n3x.levyra.domain

/** Chooses between an existing offline copy and the online stream when both are possible. */
enum class PlaybackPriority(val storageKey: String) {
    DOWNLOADED("downloaded"),
    ONLINE_WHEN_CONNECTED("online_when_connected"),
    HIGHEST_QUALITY("highest_quality");

    companion object {
        val DEFAULT = DOWNLOADED

        fun fromStorage(value: String?): PlaybackPriority =
            entries.firstOrNull { it.storageKey == value?.trim()?.lowercase() } ?: DEFAULT

        /** Rough rank for quality labels stored on downloads and streaming settings. 0 = unknown. */
        fun qualityRank(label: String?): Int = when (label?.trim()?.lowercase()) {
            "lossless", "hi-res", "hires" -> 3
            "high", "auto", "high_bitrate", "hq" -> 2
            "standard", "low", "standard_bitrate" -> 1
            else -> 0
        }
    }
}

/** Pure decision logic so the rules stay testable without Android dependencies. */
object PlaybackPriorityPolicy {
    /**
     * True when playback should start from the offline copy.
     * [downloadQuality] is the label stored with the download ("Auto", "High", "Low", "Lossless", ...),
     * [onlineQuality] the configured streaming quality. Unknown ranks lose on HIGHEST_QUALITY so the
     * online stream wins and the download stays as fallback.
     */
    fun preferDownloadedFirst(
        priority: PlaybackPriority,
        onlineAvailable: Boolean,
        downloadQuality: String?,
        onlineQuality: String?
    ): Boolean {
        if (!onlineAvailable) return true
        return when (priority) {
            PlaybackPriority.DOWNLOADED -> true
            PlaybackPriority.ONLINE_WHEN_CONNECTED -> false
            PlaybackPriority.HIGHEST_QUALITY ->
                PlaybackPriority.qualityRank(downloadQuality) >= PlaybackPriority.qualityRank(onlineQuality)
        }
    }
}
