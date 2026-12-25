package com.luc4n3x.levyra.domain

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

data class ListeningSessionSpan(
    val startedAt: Long,
    val listenedMs: Long
)

data class ListeningSessionSummary(
    val sessionCount: Int = 0,
    val longestSessionMs: Long = 0L,
    val longestSessionDayEpochMs: Long = 0L,
    val averageSessionMs: Long = 0L,
    val trendPercent: Int? = null
) {
    val hasSignal: Boolean get() = sessionCount > 0
}

data class ListeningGenreSample(
    val genre: String,
    val listenedMs: Long,
    val plays: Int
)

data class ListeningInsightsGenre(
    val name: String,
    val listenedMs: Long = 0L,
    val plays: Int = 0,
    val sharePercent: Int = 0
)

data class ListeningGenreBreakdown(
    val genres: List<ListeningInsightsGenre> = emptyList(),
    val coveredMs: Long = 0L,
    val totalMs: Long = 0L,
    val coveredPlays: Int = 0,
    val totalPlays: Int = 0
) {
    val hasSignal: Boolean get() = genres.isNotEmpty()

    val coveragePercent: Int
        get() = when {
            totalMs > 0L -> (coveredMs * 100L / totalMs).toInt().coerceIn(0, 100)
            totalPlays > 0 -> (coveredPlays * 100L / totalPlays).toInt().coerceIn(0, 100)
            else -> 0
        }
}

const val MIN_LISTEN_EVENT_MS = 5_000L

private val GENRE_WHITESPACE = Regex("\\s+")
private val IGNORED_GENRE_KEYS = setOf("unknown", "other", "none", "n/a", "na", "misc", "music", "audio")

fun normalizeListeningGenre(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val collapsed = GENRE_WHITESPACE.replace(trimmed, " ")
    if (collapsed.lowercase(Locale.ROOT) in IGNORED_GENRE_KEYS) return ""
    return collapsed
}

fun formatListeningShare(percent: Int, listenedMs: Long, percentFormat: NumberFormat): String =
    if (percent == 0 && listenedMs > 0L) "<${percentFormat.format(0.01)}" else percentFormat.format(percent / 100.0)

fun listeningTrendPercent(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    val percent = (current - previous) * 100.0 / previous.toDouble()
    val truncated = percent.toInt()
    val adjusted = if (current < previous && truncated == 0) -1 else truncated
    return adjusted.coerceIn(-999, 999)
}

object ListeningSessionStats {
    const val DEFAULT_GAP_MS = 30L * 60L * 1000L

    fun summarize(
        events: List<ListeningSessionSpan>,
        previousSessionCount: Int? = null,
        gapMs: Long = DEFAULT_GAP_MS,
        zone: ZoneId = ZoneId.systemDefault()
    ): ListeningSessionSummary {
        val valid = events
            .filter { it.startedAt > 0L && it.listenedMs > 0L }
            .sortedBy { it.startedAt }
        if (valid.isEmpty()) return ListeningSessionSummary()

        var sessionCount = 0
        var totalSessionMs = 0L
        var longestMs = -1L
        var longestStart = 0L

        var currentStart = valid.first().startedAt
        var currentEnd = currentStart + valid.first().listenedMs
        var currentDuration = valid.first().listenedMs

        fun finishSession() {
            sessionCount += 1
            totalSessionMs += currentDuration
            if (currentDuration > longestMs) {
                longestMs = currentDuration
                longestStart = currentStart
            }
        }

        for (index in 1 until valid.size) {
            val event = valid[index]
            val eventEnd = event.startedAt + event.listenedMs
            if (event.startedAt - currentEnd > gapMs) {
                finishSession()
                currentStart = event.startedAt
                currentEnd = eventEnd
                currentDuration = event.listenedMs
            } else {
                currentEnd = maxOf(currentEnd, eventEnd)
                currentDuration += event.listenedMs
            }
        }
        finishSession()

        val longestDayEpochMs = Instant.ofEpochMilli(longestStart)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val trend = previousSessionCount?.takeIf { it > 0 }?.let { prev ->
            listeningTrendPercent(sessionCount.toLong(), prev.toLong())
        }

        return ListeningSessionSummary(
            sessionCount = sessionCount,
            longestSessionMs = longestMs.coerceAtLeast(0L),
            longestSessionDayEpochMs = longestDayEpochMs,
            averageSessionMs = totalSessionMs / sessionCount,
            trendPercent = trend
        )
    }
}

object ListeningGenreStats {
    const val MAX_GENRES = 8

    private class Accumulator {
        var listenedMs: Long = 0L
        var plays: Int = 0
        val labelWeights = LinkedHashMap<String, Long>()
    }

    fun build(
        samples: List<ListeningGenreSample>,
        totalListenedMs: Long,
        totalPlays: Int,
        limit: Int = MAX_GENRES
    ): ListeningGenreBreakdown {
        val grouped = LinkedHashMap<String, Accumulator>()
        var coveredMs = 0L
        var coveredPlays = 0

        for (sample in samples) {
            if (sample.listenedMs <= 0L && sample.plays <= 0) continue
            val clean = normalizeListeningGenre(sample.genre)
            if (clean.isEmpty()) continue
            val key = clean.lowercase(Locale.ROOT)
            val weight = sample.listenedMs.coerceAtLeast(0L)
            val plays = sample.plays.coerceAtLeast(0)
            coveredMs += weight
            coveredPlays += plays
            val acc = grouped.getOrPut(key) { Accumulator() }
            acc.listenedMs += weight
            acc.plays += plays
            acc.labelWeights[clean] = (acc.labelWeights[clean] ?: 0L) + weight.coerceAtLeast(1L)
        }

        if (grouped.isEmpty()) {
            return ListeningGenreBreakdown(
                totalMs = totalListenedMs.coerceAtLeast(0L),
                totalPlays = totalPlays.coerceAtLeast(0)
            )
        }

        val effectiveTotalMs = maxOf(totalListenedMs.coerceAtLeast(0L), coveredMs)
        val effectiveTotalPlays = maxOf(totalPlays.coerceAtLeast(0), coveredPlays)

        val ranked = grouped.values
            .map { acc ->
                val label = acc.labelWeights.entries
                    .maxWith(
                        compareBy<Map.Entry<String, Long>> { it.value }
                            .thenBy { entry -> entry.key.any(Char::isUpperCase) }
                    ).key
                val share = when {
                    coveredMs > 0L -> (acc.listenedMs * 100L / coveredMs).toInt().coerceIn(0, 100)
                    coveredPlays > 0 -> (acc.plays * 100L / coveredPlays).toInt().coerceIn(0, 100)
                    else -> 0
                }
                ListeningInsightsGenre(
                    name = label,
                    listenedMs = acc.listenedMs,
                    plays = acc.plays,
                    sharePercent = share
                )
            }
            .sortedWith(
                compareByDescending<ListeningInsightsGenre> { it.listenedMs }
                    .thenByDescending { it.plays }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
            .take(limit.coerceAtLeast(1))

        return ListeningGenreBreakdown(
            genres = ranked,
            coveredMs = coveredMs,
            totalMs = effectiveTotalMs,
            coveredPlays = coveredPlays,
            totalPlays = effectiveTotalPlays
        )
    }
}
