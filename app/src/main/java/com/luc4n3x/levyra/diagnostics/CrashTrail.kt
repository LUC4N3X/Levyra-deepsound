package com.luc4n3x.levyra.diagnostics

internal class CrashTrail(
    private val capacity: Int,
    private val memory: () -> String? = { null },
    private val clock: () -> Long
) {
    private class Entry(var at: Long, val event: String, var memory: String?, var repeats: Int = 1)

    private val events = ArrayDeque<Entry>(capacity)

    fun record(event: String) = append(event, memory())

    @Synchronized
    private fun append(event: String, sample: String?) {
        val now = clock()
        val last = events.lastOrNull()
        if (last?.event == event) {
            last.at = now
            last.memory = sample
            last.repeats++
            return
        }
        if (events.size == capacity) events.removeFirst()
        events.addLast(Entry(now, event, sample))
    }

    @Synchronized
    fun format(): String {
        if (events.isEmpty()) return "None recorded"
        val now = clock()
        return events.joinToString("\n") { entry ->
            buildString {
                append("-${formatCrashAge(now - entry.at)} ${entry.event}")
                if (entry.repeats > 1) append(" (x${entry.repeats})")
                entry.memory?.let { append(" [$it]") }
            }
        }
    }
}

internal class MemoryTimeline(private val capacity: Int, private val intervalMs: Long, private val clock: () -> Long) {
    private val samples = ArrayDeque<Pair<Long, String>>(capacity)

    @Synchronized
    fun offer(sample: String) {
        val now = clock()
        val last = samples.lastOrNull()
        if (last != null && now - last.first < intervalMs) return
        if (samples.size == capacity) samples.removeAt(1)
        samples.addLast(now to sample)
    }

    @Synchronized
    fun format(): String? {
        if (samples.isEmpty()) return null
        val now = clock()
        return samples.joinToString("\n") { (at, sample) -> "  -${formatCrashAge(now - at)} $sample" }
    }
}

internal fun formatCrashAge(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1_000
    return when {
        seconds < 60 -> "${seconds}s"
        seconds < 3_600 -> "${seconds / 60}m${seconds % 60}s"
        else -> "${seconds / 3_600}h${seconds % 3_600 / 60}m"
    }
}
