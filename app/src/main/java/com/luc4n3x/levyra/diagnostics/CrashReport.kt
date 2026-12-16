package com.luc4n3x.levyra.diagnostics

import android.os.Build
import com.luc4n3x.levyra.ui.i18n.supportCopy
import java.io.PrintWriter
import java.io.Writer
import java.net.URLEncoder
import java.time.Instant

internal data class CrashEnvironment(
    val version: String,
    val build: String,
    val androidVersion: String,
    val apiLevel: Int,
    val manufacturer: String,
    val model: String
)

internal data class CrashContext(
    val screen: String = "Unavailable",
    val skin: String = "Unavailable",
    val playback: String = "Unavailable",
    val presentation: CrashPresentation = CrashPresentation(),
    val trail: String = "None recorded",
    val runtime: String = "Unavailable"
)

internal data class CompactTrace(val text: String, val r8MapId: String?)

private val r8MapIdPattern = Regex("""r8-map-id-([0-9a-f]{64})""")

internal fun compactR8MapId(trace: String): CompactTrace {
    val mapId = r8MapIdPattern.find(trace)?.groupValues?.get(1) ?: return CompactTrace(trace, null)
    return CompactTrace(trace.replace("r8-map-id-$mapId", "SourceFile"), mapId)
}

internal data class CrashReport(val id: String, val title: String, val body: String, val presentation: CrashPresentation = CrashPresentation())

internal fun createCrashReport(
    id: String,
    timestampMs: Long,
    thread: Thread,
    error: Throwable,
    environment: CrashEnvironment,
    context: CrashContext,
    redact: (String) -> String
): CrashReport {
    val trace = LimitedTraceWriter()
    error.printStackTrace(PrintWriter(trace))
    val kind = error.javaClass.simpleName.ifBlank { error.javaClass.name }
    return buildCrashReport(
        id = id,
        timestampMs = timestampMs,
        kind = kind,
        problem = "Levyra closed unexpectedly because of an uncaught $kind.",
        origin = "Thread: ${thread.name} (id=${thread.stableId()})" + rootCauseLine(error).orEmpty(),
        trace = trace.toString(),
        truncated = trace.truncated,
        footer = "This report captures an uncaught Java/Kotlin exception. ANRs and native crashes are rebuilt from the Android exit record on the next launch; system kills are not captured.",
        environment = environment,
        context = context,
        redact = redact
    )
}

internal fun createSystemExitReport(
    id: String,
    timestampMs: Long,
    kind: String,
    description: String?,
    trace: String,
    environment: CrashEnvironment,
    context: CrashContext,
    redact: (String) -> String
): CrashReport {
    val compacted = compactAppPaths(trace)
    val reported = (if (kind == "ANR") anrTraceWithSummary(compacted) else null) ?: compacted
    val limited = reported.take(MAX_TRACE_CHARS)
    val detail = description?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()
    return buildCrashReport(
        id = id,
        timestampMs = timestampMs,
        kind = kind,
        problem = "Android recorded that Levyra stopped: $kind$detail.",
        origin = "Source: Android process exit record",
        trace = limited.ifBlank { "Android did not keep a trace for this exit." },
        truncated = reported.length > MAX_TRACE_CHARS,
        footer = "This report was rebuilt from the Android exit record on the next launch.",
        environment = environment,
        context = context,
        redact = redact
    )
}

private const val MAX_TRACE_CHARS = 262_144
private const val MIN_EXCERPT_TAIL_CHARS = 700
private const val MAX_CAUSE_DEPTH = 16
private const val MAX_CAUSE_MESSAGE_CHARS = 300

internal fun formatMemorySnapshot(
    javaUsedBytes: Long,
    javaMaxBytes: Long,
    nativeBytes: Long,
    deviceAvailBytes: Long,
    deviceTotalBytes: Long,
    deviceLow: Boolean,
    memoryClassMb: Int,
    lowRamDevice: Boolean
): String {
    fun mb(bytes: Long) = bytes / (1024L * 1024L)
    return buildString {
        append("java heap ${mb(javaUsedBytes)}/${mb(javaMaxBytes)} MB, native heap ${mb(nativeBytes)} MB, ")
        append("device available ${mb(deviceAvailBytes)}/${mb(deviceTotalBytes)} MB")
        if (deviceLow) append(" (low)")
        append(", memory class $memoryClassMb MB")
        if (lowRamDevice) append(", low-RAM device")
    }
}

internal fun formatMemorySample(javaUsedBytes: Long, nativeBytes: Long): String =
    "java ${javaUsedBytes / (1024L * 1024L)} MB, native ${nativeBytes / (1024L * 1024L)} MB"

internal data class MemoryOwners(
    val pssKb: List<Pair<String, Long>>,
    val threads: Int?,
    val imageCacheBytes: Long?,
    val imageCacheMaxBytes: Long?,
    val liveActivities: Int,
    val destroyedActivities: Int
)

internal fun formatMemoryOwners(owners: MemoryOwners): String = buildList {
    owners.pssKb.takeIf { it.isNotEmpty() }?.let { pss ->
        add("pss " + pss.joinToString(", ") { (name, kb) -> "$name ${kb / 1024L} MB" })
    }
    owners.threads?.let { add("threads $it") }
    if (owners.imageCacheBytes != null && owners.imageCacheMaxBytes != null) {
        add("image cache ${owners.imageCacheBytes / (1024L * 1024L)}/${owners.imageCacheMaxBytes / (1024L * 1024L)} MB")
    }
    add("main activity ${owners.liveActivities} live, ${owners.destroyedActivities} destroyed still referenced")
}.joinToString("; ")

internal fun formatExitMemory(pssKb: Long, rssKb: Long): String {
    fun mb(kb: Long) = if (kb > 0) "${kb / 1024L} MB" else "not recorded"
    return "PSS ${mb(pssKb)}, RSS ${mb(rssKb)} at exit (heap breakdown and device memory not recorded)"
}

internal fun rootCauseLine(error: Throwable): String? {
    var root = error
    repeat(MAX_CAUSE_DEPTH) { root = root.cause?.takeIf { it !== root } ?: return@repeat }
    if (root === error) return null
    val message = root.message?.trim()?.take(MAX_CAUSE_MESSAGE_CHARS)?.takeIf { it.isNotEmpty() }?.let { ": $it" }.orEmpty()
    val frame = root.stackTrace.firstOrNull()?.let { " at $it" }.orEmpty()
    return "\nRoot cause: ${root.javaClass.name}$message$frame"
}

private fun buildCrashReport(
    id: String,
    timestampMs: Long,
    kind: String,
    problem: String,
    origin: String,
    trace: String,
    truncated: Boolean,
    footer: String,
    environment: CrashEnvironment,
    context: CrashContext,
    redact: (String) -> String
): CrashReport {
    val compactTrace = compactR8MapId(trace)
    val title = redact("[Crash] $kind on Android ${environment.androidVersion} - Levyra ${environment.version}")
        .replace('\n', ' ').take(240)
    val body = buildString {
        appendLine("## Problem description")
        appendLine(problem)
        appendLine()
        appendLine("## Platform")
        appendLine("Android")
        appendLine()
        appendLine("## Affected area")
        appendLine("App startup or crash")
        appendLine()
        appendLine("## Steps to reproduce")
        appendLine("Please describe what you were doing immediately before the crash.")
        appendLine("1. ")
        appendLine("2. ")
        appendLine()
        appendLine("## Actual behavior")
        appendLine("The application terminated unexpectedly.")
        appendLine()
        appendLine("## Expected behavior")
        appendLine("Please describe what you expected to happen.")
        appendLine()
        appendLine("## Reproduction frequency")
        appendLine("Please select how often this happens.")
        appendLine()
        appendLine("## Levyra version")
        appendLine("${environment.version} (${environment.build})")
        appendLine()
        appendLine("## Installation source")
        appendLine("Please select where you installed Levyra.")
        appendLine()
        appendLine("## System information")
        appendLine("${environment.manufacturer} ${environment.model}")
        appendLine("Android ${environment.androidVersion}, API ${environment.apiLevel}")
        appendLine()
        appendLine("## Logs or error details")
        appendLine("Crash time (UTC): ${Instant.ofEpochMilli(timestampMs)}")
        appendLine(compactTrace.r8MapId?.let { origin.replace("r8-map-id-$it", "SourceFile") } ?: origin)
        appendLine("Last screen: ${context.screen}")
        appendLine("Skin: ${context.skin}")
        compactTrace.r8MapId?.let { appendLine("R8 map id: $it") }
        appendLine()
        appendLine("````text")
        appendLine(compactTrace.text.replace("````", "[code fence]"))
        if (truncated) appendLine("[Stack trace exceeded the 262144-character safety limit.]")
        appendLine("````")
        appendLine()
        appendLine("## Additional context")
        appendLine("Recent activity:")
        appendLine(context.trail)
        appendLine()
        appendLine("Runtime:")
        appendLine(context.runtime)
        appendLine()
        appendLine(context.playback)
        appendLine()
        appendLine(footer)
        appendLine("Sensitive patterns have been removed. Please review the report before publishing it.")
    }
    return CrashReport(id, title, redact(body), context.presentation)
}

internal data class CrashIssueDraft(val url: String, val clipboard: String, val needsPaste: Boolean)

internal fun crashIssueDraft(report: CrashReport): CrashIssueDraft {
    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    val words = supportCopy(report.presentation.language)
    val warning = "**${words.keepLogs}**\n\n"
    val body = warning + report.body
    val base = "https://github.com/LUC4N3X/Levyra-deepsound/issues/new?template=&title=${encode(report.title.take(240))}&body="
    val complete = base + encode(body)
    if (complete.length <= 6_000) return CrashIssueDraft(complete, body, false)
    val diagnostics = report.body.substringAfter("## Logs or error details\n", report.body)
        .replace("````", "[code fence]")
    val prefix = warning + words.pasteOnGithub + "\n\n## Logs or error details\n````text\n"
    val suffix = "\n````\n"
    val summaryEnd = diagnostics.indexOf(ANR_FULL_TRACE_HEADER)
    fun excerpt(length: Int): String {
        if (length >= diagnostics.length) return diagnostics
        val half = (length + 1) / 2
        var headEnd = if (summaryEnd > half) minOf(summaryEnd, length - MIN_EXCERPT_TAIL_CHARS).coerceAtLeast(half) else half
        if (headEnd > 0 && diagnostics[headEnd - 1].isHighSurrogate() && diagnostics[headEnd].isLowSurrogate()) headEnd--
        var tailStart = diagnostics.length - (length - headEnd)
        if (tailStart < diagnostics.length && diagnostics[tailStart - 1].isHighSurrogate() && diagnostics[tailStart].isLowSurrogate()) tailStart++
        return diagnostics.substring(0, headEnd) + "\n[... truncated; full report copied ...]\n" + diagnostics.substring(tailStart)
    }
    var low = 0
    var high = minOf(diagnostics.length, 6_000)
    while (low < high) {
        val middle = (low + high + 1) / 2
        if ((base + encode(prefix + excerpt(middle) + suffix)).length <= 6_000) low = middle else high = middle - 1
    }
    return CrashIssueDraft(base + encode(prefix + excerpt(low) + suffix), body, true)
}

private class LimitedTraceWriter : Writer() {
    private val text = StringBuilder()
    var truncated = false
        private set

    override fun write(buffer: CharArray, offset: Int, count: Int) {
        val remaining = (262_144 - text.length).coerceAtLeast(0)
        text.append(buffer, offset, minOf(count, remaining))
        if (count > remaining) truncated = true
    }

    override fun flush() = Unit
    override fun close() = Unit
    override fun toString(): String = text.toString()
}

private fun Thread.stableId(): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) threadId() else legacyThreadId()

@Suppress("DEPRECATION")
private fun Thread.legacyThreadId(): Long = id
