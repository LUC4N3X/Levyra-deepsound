package com.luc4n3x.levyra.domain

import java.util.Locale

internal object GoogleArtworkUrl {
    private const val HTTPS_SCHEME = "https://"

    private val artworkWidthHeightPattern = Regex("=w(\\d+)-h(\\d+)")
    private val artworkSizePattern = Regex("=s(\\d+)")
    private val googleArtworkHosts = listOf("googleusercontent.com", "ggpht.com")

    fun isGoogleArtworkUrl(url: String): Boolean {
        if (!url.startsWith(HTTPS_SCHEME, ignoreCase = true)) return false
        val authorityEnd = url.indexOf('/', HTTPS_SCHEME.length)
        if (authorityEnd < 0) return false
        val authority = url.substring(HTTPS_SCHEME.length, authorityEnd)
        if (authority.contains('@') || authority.contains(':')) return false
        val host = authority.lowercase(Locale.ROOT)
        return googleArtworkHosts.any { allowed -> host == allowed || host.endsWith(".$allowed") }
    }

    fun resize(url: String, size: Int): String {
        val clean = url.trim()
        if (clean.isEmpty()) return clean
        if (!isGoogleArtworkUrl(clean)) return clean
        if (clean.indexOf('?') >= 0) return clean
        val path = clean
        val target = size.coerceIn(64, 4096)
        val resized = artworkWidthHeightPattern.find(path)?.let { match ->
            val width = match.groupValues[1].toIntOrNull() ?: return@let null
            val height = match.groupValues[2].toIntOrNull() ?: return@let null
            if (width <= 0 || height <= 0) return@let null
            val scaledWidth: Int
            val scaledHeight: Int
            if (width >= height) {
                scaledWidth = target
                scaledHeight = ((target.toLong() * height) / width).toInt().coerceAtLeast(1)
            } else {
                scaledHeight = target
                scaledWidth = ((target.toLong() * width) / height).toInt().coerceAtLeast(1)
            }
            path.replaceRange(match.range, "=w$scaledWidth-h$scaledHeight")
        } ?: artworkSizePattern.find(path)?.let { match ->
            path.replaceRange(match.range, "=s$target")
        } ?: path
        return resized
    }
}
