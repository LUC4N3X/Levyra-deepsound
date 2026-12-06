package com.luc4n3x.levyra.diagnostics

private const val MAIN_SUMMARY_FRAMES = 24
private const val HOLDER_SUMMARY_FRAMES = 12
private const val MAX_LOCK_HOPS = 3
private val heldByPattern = Regex("""held by thread (\d+)""")

internal fun anrTraceWithSummary(trace: String): String? {
    val lines = trace.lines()
    val threads = anrThreadBlocks(lines)
    val main = threads.firstOrNull { it.first().startsWith("\"main\"") } ?: return null
    val subject = lines.takeWhile { !it.startsWith("\"") }.firstOrNull { it.startsWith("Subject:") }
    return buildString {
        subject?.let(::appendLine)
        appendLine("Main thread: ${main.first()}")
        summaryFrames(main).take(MAIN_SUMMARY_FRAMES).forEach(::appendLine)
        lockHolders(main, threads).forEach { holder ->
            appendLine("Lock held by: ${holder.first()}")
            summaryFrames(holder).take(HOLDER_SUMMARY_FRAMES).forEach(::appendLine)
        }
        appendLine()
        appendLine("Full Android trace:")
        append(trace)
    }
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
