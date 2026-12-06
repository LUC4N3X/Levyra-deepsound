package com.luc4n3x.levyra.diagnostics

internal const val MAX_CONDENSED_ANR_CHARS = 48_000

private const val APP_FRAME_MARKER = "com.luc4n3x"
private const val MAIN_SUMMARY_FRAMES = 24
private const val HOLDER_SUMMARY_FRAMES = 12
private const val MAX_LOCK_HOPS = 3
private val anrHeaderPrefixes = listOf("Subject:", "RssHwmKb:", "RssKb:", "Cmd line:", "Build fingerprint:", "ABI:", "Build type:")
private val heldByPattern = Regex("""held by thread (\d+)""")

internal fun condenseAnrTrace(trace: String, limit: Int = MAX_CONDENSED_ANR_CHARS): String? {
    val lines = trace.lines()
    val threads = anrThreadBlocks(lines)
    val main = threads.firstOrNull { it.first().startsWith("\"main\"") } ?: return null
    val holders = lockHolders(main, threads)
    val header = lines.takeWhile { !it.startsWith("\"") }.filter { line -> anrHeaderPrefixes.any(line::startsWith) }
    val subject = header.firstOrNull { it.startsWith("Subject:") }
    val appThreads = threads.filter { block ->
        block !== main && holders.none { it === block } && block.any { it.contains(APP_FRAME_MARKER) }
    }
    val text = buildString {
        subject?.let(::appendLine)
        appendLine("Main thread: ${main.first()}")
        summaryFrames(main).take(MAIN_SUMMARY_FRAMES).forEach(::appendLine)
        holders.forEach { holder ->
            appendLine("Lock held by: ${holder.first()}")
            summaryFrames(holder).take(HOLDER_SUMMARY_FRAMES).forEach(::appendLine)
        }
        appendLine()
        header.filter { it != subject }.forEach(::appendLine)
        appendLine()
        (listOf(main) + holders).forEach { block ->
            appendLine(block.joinToString("\n"))
            appendLine()
        }
        appThreads.forEach { block ->
            val section = block.joinToString("\n")
            if (length + section.length < limit) {
                appendLine(section)
                appendLine()
            }
        }
        append("[Condensed from ${threads.size} threads and ${trace.length} characters: main thread, lock holders and Levyra threads kept.]")
    }
    return text.take(limit)
}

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

private fun summaryFrames(block: List<String>): List<String> =
    block.drop(1).map { it.trim() }.filter { it.startsWith("at ") || it.startsWith("- ") }.map { "  $it" }
