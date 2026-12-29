package com.luc4n3x.levyra.domain

enum class AudioQualityTier { LOW, STANDARD, HIGH_BITRATE, MAX_BITRATE, LOSSLESS }

fun expectedStreamTier(dataSaver: Boolean, mode: HighQualityAudioMode): AudioQualityTier = when {
    dataSaver -> AudioQualityTier.LOW
    mode.lossless -> AudioQualityTier.LOSSLESS
    mode.enabled -> AudioQualityTier.MAX_BITRATE
    else -> AudioQualityTier.STANDARD
}

fun audioQualityTier(format: String, measuredKbps: Long = 0L): AudioQualityTier? {
    val kbps = STATED_KBPS.find(format)?.groupValues?.get(1)?.toLongOrNull() ?: measuredKbps
    return when {
        LOSSLESS_FORMATS.any { format.contains(it, ignoreCase = true) } || kbps >= MIN_LOSSLESS_KBPS ->
            AudioQualityTier.LOSSLESS
        kbps >= MIN_MAX_BITRATE_KBPS -> AudioQualityTier.MAX_BITRATE
        kbps >= MIN_HIGH_BITRATE_KBPS -> AudioQualityTier.HIGH_BITRATE
        kbps >= MIN_STANDARD_KBPS -> AudioQualityTier.STANDARD
        kbps > 0L -> AudioQualityTier.LOW
        else -> null
    }
}

fun savedCopyTier(format: String, sizeBytes: Long, durationMs: Long): AudioQualityTier {
    val averageKbps = if (durationMs > 0L) sizeBytes * 8L / durationMs else 0L
    return audioQualityTier(format, averageKbps) ?: AudioQualityTier.LOW
}

private val STATED_KBPS = Regex("(\\d+)\\s*kbps", RegexOption.IGNORE_CASE)
private val LOSSLESS_FORMATS = listOf("flac", "alac", "pcm")
private const val MIN_LOSSLESS_KBPS = 520L
private const val MIN_MAX_BITRATE_KBPS = 288L
private const val MIN_HIGH_BITRATE_KBPS = 224L
private const val MIN_STANDARD_KBPS = 100L
