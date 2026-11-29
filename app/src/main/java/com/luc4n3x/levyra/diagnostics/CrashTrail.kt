package com.luc4n3x.levyra.diagnostics

internal class CrashTrail(private val capacity: Int, private val clock: () -> Long) {
    private val events = ArrayDeque<Pair<Long, String>>(capacity)

    @Synchronized
    fun record(event: String) {
        if (events.size == capacity) events.removeFirst()
        events.addLast(clock() to event)
    }

    @Synchronized
    fun format(): String {
        if (events.isEmpty()) return "None recorded"
        val now = clock()
        return events.joinToString("\n") { (at, event) -> "-${formatCrashAge(now - at)} $event" }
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
