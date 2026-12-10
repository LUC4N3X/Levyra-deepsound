package com.luc4n3x.levyra.diagnostics

private const val MAIN_SUMMARY_FRAMES = 16
private const val NATIVE_MAIN_SUMMARY_FRAMES = 32
private const val HOLDER_SUMMARY_FRAMES = 12
private const val RENDER_SUMMARY_FRAMES = 12
private const val MAX_SUBJECT_CHARS = 240
private const val MAX_LOCK_HOPS = 3
internal const val ANR_FULL_TRACE_HEADER = "Full Android trace:"
private val heldByPattern = Regex("""held by thread (\d+)""")
private val renderWaitFrames = listOf("nSyncAndDrawFrame", "DrawFrameTask", "nFence", "nDestroyHardwareResources")
private val nativeFramePrefix = Regex("""^native: #\d+ pc [0-9a-f]+\s+""")
private val backtraceFramePrefix = Regex("""^#\d+ pc [0-9a-f]+\s+""")
private val dumpedPidPattern = Regex("""^----- (?:dumping pid: |pid |Waiting Channels: pid )(\d+)""")
private val whitespace = Regex("""\s+""")
private val buildIdSuffix = Regex("""\s*\(BuildId: [0-9a-f]+\)""")
private val installedAppPath = Regex("""/data/app/(?:~~[^/\s]+/)?([A-Za-z][\w.]*)-[^/\s]+/(\S+)""")
private val appDataPath = Regex("""/data/(?:data|user/\d+)/[^/\s]+/\S*?([^/\s]+\.(?:so|apk|odex|vdex|oat|dex|jar))(?=[\s)!]|$)""")

internal fun compactAppPaths(trace: String): String = trace
    .replace(installedAppPath) { "${it.groupValues[1]}/${it.groupValues[2]}" }
    .replace(appDataPath) { it.groupValues[1] }

internal fun anrTraceWithSummary(trace: String): String? {
    val lines = trace.lines()
    val threads = anrThreadBlocks(lines)
    val main = threads.firstOrNull { it.first().startsWith("\"main\" prio=") }
        ?: return nativeAnrTraceWithSummary(trace, lines, threads)
    return buildString {
        anrSubject(lines)?.let { appendLine(it.take(MAX_SUBJECT_CHARS)) }
        appendLine("Main thread: ${main.first()}")
        stateLine(main)?.let(::appendLine)
        summaryFrames(main).take(MAIN_SUMMARY_FRAMES).forEach(::appendLine)
        renderThreadFor(main, threads)?.let { render ->
            appendLine("Main thread waits for: ${render.first()}")
            stateLine(render)?.let(::appendLine)
            renderFrames(render).take(RENDER_SUMMARY_FRAMES).forEach(::appendLine)
        }
        lockHolders(main, threads).forEach { holder ->
            appendLine("Lock held by: ${holder.first()}")
            summaryFrames(holder).take(HOLDER_SUMMARY_FRAMES).forEach(::appendLine)
        }
        appendLine()
        appendLine(ANR_FULL_TRACE_HEADER)
        append(trace)
    }
}

private fun nativeAnrTraceWithSummary(trace: String, lines: List<String>, threads: List<List<String>>): String? {
    val pid = lines.firstNotNullOfOrNull { dumpedPidPattern.find(it)?.groupValues?.get(1) } ?: return null
    val mainTid = "sysTid=$pid"
    val main = threads.firstOrNull { mainTid in it.first().split(' ') }
    val channel = lines.map { it.trim().split(whitespace) }
        .firstOrNull { it.size == 2 && it[0] == mainTid }
        ?.get(1)
    if (main == null && channel == null) return null
    return buildString {
        anrSubject(lines)?.let { appendLine(it.take(MAX_SUBJECT_CHARS)) }
        appendLine("Main thread: ${main?.first() ?: mainTid}")
        channel?.let { appendLine("  waiting channel: $it") }
        main?.let { backtraceFrames(it).take(NATIVE_MAIN_SUMMARY_FRAMES).forEach(::appendLine) }
        appendLine()
        appendLine(ANR_FULL_TRACE_HEADER)
        append(trace)
    }
}

private fun anrSubject(lines: List<String>): String? =
    lines.takeWhile { !it.startsWith("\"") }.firstOrNull { it.startsWith("Subject:") }

private fun anrThreadBlocks(lines: List<String>): List<List<String>> {
    val blocks = mutableListOf<List<String>>()
    var current: MutableList<String>? = null
    for (line in lines) {
        when {
            line.startsWith("\"") -> {
                current?.let(blocks::add)
                current = mutableListOf(line)
            }
            line.isBlank() || line.startsWith("-----") -> {
                current?.let(blocks::add)
                current = null
            }
            else -> current?.add(line)
        }
    }
    current?.let(blocks::add)
    return blocks
}

private fun lockHolders(main: List<String>, threads: List<List<String>>): List<List<String>> {
    val holders = mutableListOf<List<String>>()
    var waiting = main
    repeat(MAX_LOCK_HOPS) {
        val tid = waiting.firstNotNullOfOrNull { heldByPattern.find(it)?.groupValues?.get(1) } ?: return holders
        val holder = threads.firstOrNull { " tid=$tid " in it.first() } ?: return holders
        if (holder === main || holders.any { it === holder }) return holders
        holders += holder
        waiting = holder
    }
    return holders
}

private fun renderThreadFor(main: List<String>, threads: List<List<String>>): List<String>? {
    if (main.none { line -> renderWaitFrames.any(line::contains) }) return null
    return threads.firstOrNull { it.first().startsWith("\"RenderThread\"") }
}

private fun stateLine(block: List<String>): String? =
    block.firstOrNull { "| state=" in it }?.trim()?.let { "  $it" }

private fun renderFrames(block: List<String>): List<String> =
    block.drop(1).map { it.trim() }.mapNotNull { line ->
        when {
            line.startsWith("native: ") -> "  " + line.replace(nativeFramePrefix, "native ").replace(buildIdSuffix, "")
            line.startsWith("at ") -> "  $line"
            else -> null
        }
    }

private fun backtraceFrames(block: List<String>): List<String> =
    block.drop(1).map { it.trim() }.filter { backtraceFramePrefix.containsMatchIn(it) }.map { line ->
        "  native " + line.replace(backtraceFramePrefix, "").replace(buildIdSuffix, "")
    }

private fun summaryFrames(block: List<String>): List<String> =
    block.drop(1).map { it.trim() }.filter { it.startsWith("at ") || it.startsWith("- ") }.map { "  $it" }
