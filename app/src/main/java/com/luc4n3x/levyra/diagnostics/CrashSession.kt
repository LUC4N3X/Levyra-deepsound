package com.luc4n3x.levyra.diagnostics

import java.io.File

internal data class CrashSession(
    val writtenAtMs: Long,
    val screen: String,
    val skin: String,
    val trail: String,
    val playback: String
) {
    fun encode(): String = buildString {
        appendLine(SESSION_FORMAT)
        appendLine(writtenAtMs)
        appendLine(screen.replace('\n', ' '))
        appendLine(skin.replace('\n', ' '))
        appendLine(TRAIL_MARKER)
        appendLine(trail)
        appendLine(PLAYBACK_MARKER)
        append(playback)
    }

    fun toContext(exitTimestampMs: Long, presentation: CrashPresentation, runtime: String): CrashContext {
        val age = formatCrashAge(exitTimestampMs - writtenAtMs)
        return CrashContext(
            screen = screen,
            skin = skin,
            playback = "Playback state recorded $age before the exit:\n$playback",
            presentation = presentation,
            trail = "Recorded $age before the exit:\n$trail",
            runtime = runtime
        )
    }

    companion object {
        private const val SESSION_FORMAT = "levyra-crash-session-v1"
        private const val TRAIL_MARKER = "--- trail ---"
        private const val PLAYBACK_MARKER = "--- playback ---"
        private const val CLOCK_SLACK_MS = 60_000L

        fun decode(text: String): CrashSession? {
            val lines = text.lines()
            if (lines.size < 6 || lines[0] != SESSION_FORMAT || lines[4] != TRAIL_MARKER) return null
            val writtenAt = lines[1].toLongOrNull() ?: return null
            val playbackIndex = lines.indexOf(PLAYBACK_MARKER).takeIf { it > 4 } ?: return null
            return CrashSession(
                writtenAtMs = writtenAt,
                screen = lines[2],
                skin = lines[3],
                trail = lines.subList(5, playbackIndex).joinToString("\n"),
                playback = lines.drop(playbackIndex + 1).joinToString("\n")
            )
        }

        fun file(directory: File, pid: Int): File = File(directory, "session-$pid.txt")

        fun readFor(directory: File, pid: Int, exitTimestampMs: Long): CrashSession? =
            runCatching { decode(file(directory, pid).readText()) }.getOrNull()
                ?.takeIf { it.writtenAtMs <= exitTimestampMs + CLOCK_SLACK_MS }

        fun write(directory: File, pid: Int, session: CrashSession, keep: Int = 4) {
            directory.mkdirs()
            val target = file(directory, pid)
            val temporary = File(directory, "${target.name}.tmp")
            temporary.writeText(session.encode())
            if (!temporary.renameTo(target)) {
                target.delete()
                temporary.renameTo(target)
            }
            directory.listFiles { candidate -> candidate.name.startsWith("session-") && candidate.name.endsWith(".txt") }
                ?.map { it to it.lastModified() }
                ?.sortedByDescending { it.second }
                ?.map { it.first }
                ?.drop(keep)
                ?.forEach { it.delete() }
        }
    }
}
