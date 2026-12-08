package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import java.text.NumberFormat
import java.util.Locale

internal fun LevyraStrings.formatLibraryDuration(durationMs: Long): String {
    val totalMinutes = durationMs.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val number = NumberFormat.getIntegerInstance(Locale.forLanguageTag(code))
    val (hourUnit, minuteUnit) = durationUnits(code)
    val compactUnits = code in setOf("zh", "ja", "ko")

    fun part(value: Long, unit: String): String =
        if (compactUnits) "${number.format(value)}$unit" else "${number.format(value)} $unit"

    val formatted = when {
        hours == 0L -> part(minutes, minuteUnit)
        minutes == 0L -> part(hours, hourUnit)
        else -> "${part(hours, hourUnit)} ${part(minutes, minuteUnit)}"
    }
    return formatted.isolateForRtl(code)
}

internal fun LevyraStrings.formatLibraryBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L).toDouble()
    val (value, unit, fractionDigits) = when {
        safe >= GIBIBYTE -> Triple(safe / GIBIBYTE, "GB", 1)
        safe >= MEBIBYTE -> Triple(safe / MEBIBYTE, "MB", 0)
        safe >= KIBIBYTE -> Triple(safe / KIBIBYTE, "KB", 0)
        else -> Triple(safe, "B", 0)
    }
    val number = NumberFormat.getNumberInstance(Locale.forLanguageTag(code)).apply {
        minimumFractionDigits = fractionDigits
        maximumFractionDigits = fractionDigits
        isGroupingUsed = false
    }
    return "${number.format(value)} $unit".isolateForRtl(code)
}

private fun durationUnits(code: String): Pair<String, String> {
    val pack = LevyraL10n.app(code)
    return pack["library_duration_hour_unit"] to pack["library_duration_minute_unit"]
}

private fun String.isolateForRtl(code: String): String =
    if (LevyraLanguageCatalog.isRtl(code)) "\u2068$this\u2069" else this

private const val KIBIBYTE = 1024.0
private const val MEBIBYTE = KIBIBYTE * 1024.0
private const val GIBIBYTE = MEBIBYTE * 1024.0
