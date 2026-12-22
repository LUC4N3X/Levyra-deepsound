package com.luc4n3x.levyra.feature.radio

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal data class RadioPlaylistEntry(val name: String, val streamUrl: String, val imageUrl: String)

internal data class RadioImportResult(val added: Int, val skipped: Int)

internal fun parseRadioPlaylist(text: String): List<RadioPlaylistEntry> {
    val lines = text.removePrefix("\uFEFF").lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    if (lines.any { it.startsWith("#EXT-X-", ignoreCase = true) }) return emptyList()
    val entries = mutableListOf<RadioPlaylistEntry>()
    var pendingName = ""
    var pendingImage = ""
    for (line in lines) {
        if (line.startsWith("#EXTINF", ignoreCase = true)) {
            val nameSeparator = extinfNameSeparator(line)
            pendingName = if (nameSeparator < 0) "" else line.substring(nameSeparator + 1).trim()
            val attributes = if (nameSeparator < 0) line else line.substring(0, nameSeparator)
            pendingImage = TvgLogoAttribute.find(attributes)?.groupValues?.get(1)?.trim().orEmpty()
            continue
        }
        if (line.startsWith("#")) continue
        val stream = canonicalRadioUrl(line)
        if (stream != null) {
            val image = pendingImage.takeIf(String::isNotBlank)?.let(::canonicalRadioUrl).orEmpty()
            entries += RadioPlaylistEntry(radioEntryName(pendingName, stream), stream, image)
        }
        pendingName = ""
        pendingImage = ""
    }
    return entries
}

private fun extinfNameSeparator(line: String): Int {
    var quoted = false
    line.forEachIndexed { index, char ->
        when {
            char == '"' -> quoted = !quoted
            char == ',' && !quoted -> return index
        }
    }
    return if (quoted) line.indexOf(',', line.lastIndexOf('"')) else -1
}

private val TvgLogoAttribute = Regex("""tvg-logo\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)

private fun radioEntryName(name: String, stream: String): String {
    val clean = name.filterNot(Char::isISOControl).trim().take(160)
    return clean.ifBlank { stream.toHttpUrlOrNull()?.host.orEmpty().ifBlank { stream.take(160) } }
}
