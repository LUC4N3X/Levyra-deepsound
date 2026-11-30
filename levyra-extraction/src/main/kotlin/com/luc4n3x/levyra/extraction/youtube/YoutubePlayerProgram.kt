package com.luc4n3x.levyra.extraction.youtube

internal data class YoutubePlayerProgram(val prefix: String, val suffix: String, val discoverySource: String) {
    fun export(body: String): String = prefix + body + suffix
}

internal object YoutubePlayerProgramPreparer {
    private val wrapper = Regex("^\\s*var\\s+_yt_player\\s*=\\s*\\{\\s*};\\s*\\(function\\s*\\(\\s*[A-Za-z_$][A-Za-z0-9_$]*\\s*\\)\\s*\\{")
    private val helperName = Regex("^([A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)*)\\s*=\\s*function\\b")
    private val callName = Regex("^([A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)*)\\s*\\(")
    private val poolName = Regex("^(?:(?:var|let|const)\\s+)?([A-Za-z_$][A-Za-z0-9_$]*)\\s*=")
    private val constructorWithTrue = Regex("\\bnew\\s+[^;{}]{1,200},\\s*(?:true|!0)\\s*\\)")
    private val declarations = setOf("var", "let", "const", "function", "class", "if", "for", "while", "try", "switch", "throw")
    private val regexKeywords = setOf("return", "throw", "case", "delete", "void", "typeof", "new", "in", "of", "yield", "else")

    fun prepare(source: String): YoutubePlayerProgram {
        val opening = wrapper.find(source) ?: throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
        val end = source.lastIndexOf("})(_yt_player)")
        if (end < opening.range.last || source.substring(end + 14).any { !it.isWhitespace() && it != ';' }) {
            throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
        }
        val statements = split(source, opening.range.last + 1, end)
        val helpers = statements.mapNotNull { range ->
            val text = source.substring(range).trimStart()
            if (text.contains(".prototype")) helperName.find(text)?.groupValues?.get(1) else null
        }.toSet()
        val output = StringBuilder(source.length)
        output.append(source, 0, opening.range.last + 1)
        val kept = ArrayList<String>()
        statements.forEach { range ->
            val text = source.substring(range).trim()
            val word = text.takeWhile { it.isLetterOrDigit() || it == '_' || it == '$' }
            val keep = word in declarations || isAssignment(text) ||
                callName.find(text)?.groupValues?.get(1) in helpers ||
                text.firstOrNull() in listOf('\'', '"') || text.firstOrNull()?.isDigit() == true
            if (keep) {
                output.append(text).append('\n')
                kept += text
            }
        }
        return YoutubePlayerProgram(output.toString(), source.substring(end), discoverySource(kept))
    }

    private fun discoverySource(statements: List<String>): String {
        val pools = statements.take(30).filter { text ->
            text.length <= 32_000 && text.contains("set") && text.contains("alr") && text.contains("yes") &&
                poolName.containsMatchIn(text)
        }
        val names = pools.mapNotNull { poolName.find(it)?.groupValues?.get(1) }
        val literals = statements.filter { it.length <= 64_000 && it.contains("alr") && it.contains("yes") }.take(4)
        val computed = if (names.isEmpty()) emptyList() else statements.filter { text ->
            text.length <= 64_000 && names.any { text.contains("$it[") } && constructorWithTrue.containsMatchIn(text)
        }.take(4)
        val result = StringBuilder()
        (pools + literals + computed).distinct().forEach { text ->
            if (result.length + text.length + 1 <= 128_000) result.append(text).append('\n')
        }
        return result.toString()
    }

    private fun isAssignment(text: String): Boolean {
        var brackets = 0
        var cursor = 0
        while (cursor < minOf(text.length, 1024)) {
            val char = text[cursor]
            when {
                char == '[' -> brackets++
                char == ']' -> brackets--
                brackets > 0 && (char == '\'' || char == '"') -> {
                    cursor = quotedEnd(text, cursor, text.length, char)
                    continue
                }
                brackets == 0 && char == '=' -> return text.getOrNull(cursor + 1) != '=' && text.getOrNull(cursor + 1) != '>'
                brackets == 0 && !char.isLetterOrDigit() && !char.isWhitespace() && char != '_' && char != '$' && char != '.' -> return false
            }
            if (brackets < 0) return false
            cursor++
        }
        return false
    }

    private fun split(source: String, start: Int, end: Int): List<IntRange> = ProgramScanner(source, start, end).scan()

    private class ProgramScanner(private val source: String, start: Int, private val end: Int) {
        private val output = ArrayList<IntRange>()
        private var cursor = start
        private var statement = start
        private var braces = 0
        private var brackets = 0
        private var parentheses = 0
        private var regexAllowed = true
        private var firstWord = ""

        fun scan(): List<IntRange> {
            while (cursor < end) advance()
            if (braces != 0 || brackets != 0 || parentheses != 0) throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
            if (statement < end) output += statement until end
            return output
        }

        private fun advance() {
            val char = source[cursor]
            when {
                char.isWhitespace() -> cursor++
                source.startsWith("//", cursor) -> cursor = source.indexOf('\n', cursor + 2).takeIf { it in cursor until end } ?: end
                source.startsWith("/*", cursor) -> {
                    cursor = source.indexOf("*/", cursor + 2).takeIf { it >= 0 }?.plus(2)
                        ?: throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
                    if (firstWord.isEmpty()) statement = cursor
                }
                char == '\'' || char == '"' || char == '`' -> {
                    cursor = quotedEnd(source, cursor, end, char)
                    regexAllowed = false
                }
                char == '/' && regexAllowed -> {
                    cursor = regexEnd(source, cursor, end)
                    regexAllowed = false
                }
                char.isLetter() || char == '_' || char == '$' -> identifier()
                else -> symbol(char)
            }
        }

        private fun identifier() {
            val begin = cursor++
            while (cursor < end && (source[cursor].isLetterOrDigit() || source[cursor] == '_' || source[cursor] == '$')) cursor++
            val word = source.substring(begin, cursor)
            if (firstWord.isEmpty()) firstWord = word
            regexAllowed = word in regexKeywords
        }

        private fun symbol(char: Char) {
            when (char) {
                '{' -> braces++
                '}' -> braces--
                '(' -> parentheses++
                ')' -> parentheses--
                '[' -> brackets++
                ']' -> brackets--
            }
            if (braces < 0 || brackets < 0 || parentheses < 0) throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
            cursor++
            if (atBoundary(char)) {
                output += statement until cursor
                if (output.size > 30_000) throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
                statement = cursor
                firstWord = ""
            }
            regexAllowed = when (char) {
                ')', ']', '}', '.', '_' -> false
                else -> !char.isDigit()
            }
        }

        private fun atBoundary(char: Char): Boolean = braces == 0 && brackets == 0 && parentheses == 0 &&
            (char == ';' || char == '}' && (firstWord == "function" || firstWord == "class"))
    }

    private fun quotedEnd(source: String, start: Int, end: Int, quote: Char): Int {
        var cursor = start + 1
        while (cursor < end) {
            if (source[cursor] == '\\') cursor += 2
            else if (source[cursor++] == quote) return cursor
            else if (quote == '`' && source[cursor - 1] == '$' && source.getOrNull(cursor) == '{') {
                throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
            }
        }
        throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
    }

    private fun regexEnd(source: String, start: Int, end: Int): Int {
        var cursor = start + 1
        var inClass = false
        while (cursor < end) {
            when (source[cursor]) {
                '\\' -> cursor++
                '[' -> inClass = true
                ']' -> inClass = false
                '/' -> if (!inClass) {
                    cursor++
                    while (cursor < end && source[cursor].isLetter()) cursor++
                    return cursor
                }
                '\r', '\n' -> throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
            }
            cursor++
        }
        throw YoutubeChallengeException(YoutubeChallengeFailure.ANALYSIS)
    }
}
