package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.data.apple.AppleArtistPage
import com.luc4n3x.levyra.data.apple.AppleArtistPageParser
import com.luc4n3x.levyra.data.lore.ArtistLoreRepository
import com.luc4n3x.levyra.domain.ArtistBiography
import java.util.Locale

internal fun normalizeInlineArtistBiography(value: String): ArtistBiography? {
    val normalized = value
        .replace("\u00a0", " ")
        .replace(Regex("\\s*\\n+\\s*"), " ")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
    if (normalized.length < 24) return null
    val sourceMatch = Regex("https?://[a-z0-9.-]+\\.wikipedia\\.org/wiki/[^\\s)]+", RegexOption.IGNORE_CASE)
        .find(normalized)
        ?: return null
    val sourceUrl = sourceMatch.value.trimEnd('.', ',', ';', ':')
    val lower = normalized.lowercase(Locale.ROOT)
    val attributionMarkers = listOf(
        "da wikipedia",
        "from wikipedia",
        "de wikipedia",
        "aus wikipedia",
        "fonte wikipedia",
        "source wikipedia",
        "wikipedia, the free encyclopedia",
        "wikipedia, l'enciclopedia libera"
    )
    val markerIndex = attributionMarkers
        .map { lower.indexOf(it) }
        .filter { it >= 0 }
        .minOrNull()
    val hasLicenseTail = lower.contains("creative commons") ||
        lower.contains("cc-by-sa") ||
        lower.contains("cc by-sa") ||
        lower.contains("creativecommons.org/licenses")
    val attributionStart = when {
        markerIndex != null -> markerIndex
        hasLicenseTail -> normalized.lastIndexOf('\n', sourceMatch.range.first).takeIf { it >= 0 } ?: sourceMatch.range.first
        else -> sourceMatch.range.first
    }
    val biographyText = normalized
        .substring(0, attributionStart.coerceAtLeast(0))
        .replace(Regex("\\s{2,}"), " ")
        .trim()
    if (biographyText.length < 24) return null
    val sourceLanguage = Regex("https?://([a-z-]+)\\.wikipedia\\.org", RegexOption.IGNORE_CASE)
        .find(sourceUrl)
        ?.groupValues
        ?.getOrNull(1)
        .orEmpty()
    return ArtistBiography(
        text = biographyText,
        sourceLabel = "Wikipedia",
        sourceUrl = sourceUrl,
        languageCode = sourceLanguage,
        confidence = 96
    )
}

internal fun shouldReplaceArtistBiography(
    current: ArtistBiography?,
    candidate: ArtistBiography,
    requestedLanguageCode: String
): Boolean {
    val candidateRank = candidate.preferenceRank(requestedLanguageCode)
    if (candidate.text.isBlank() || candidateRank == 0) return false
    if (current == null || current.text.isBlank()) return true
    val currentRank = current.preferenceRank(requestedLanguageCode)
    if (candidateRank != currentRank) return candidateRank > currentRank
    return when {
        candidate.confidence > current.confidence -> true
        candidate.confidence == current.confidence && candidate.text.length > current.text.length -> true
        else -> false
    }
}

internal const val APPLE_MUSIC_BIOGRAPHY_SOURCE = "Apple Music"

internal fun appleArtistBiography(page: AppleArtistPage, storefront: String, languageCode: String): ArtistBiography? {
    val text = AppleArtistPageParser.styledText(page.info?.bio.orEmpty())
        .joinToString("") { it.first }
        .replace(Regex("[ \\t]{2,}"), " ")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
    if (text.length < 24) return null
    return ArtistBiography(
        text = text,
        sourceLabel = APPLE_MUSIC_BIOGRAPHY_SOURCE,
        sourceUrl = page.id.takeIf { it.isNotBlank() }?.let { "https://music.apple.com/$storefront/artist/$it" }.orEmpty(),
        languageCode = languageCode,
        confidence = 100
    )
}

private fun ArtistBiography.preferenceRank(requestedLanguageCode: String): Int {
    val matchesRequested = languageCode.isBlank() ||
        ArtistLoreRepository.preferredLanguage(languageCode) == ArtistLoreRepository.preferredLanguage(requestedLanguageCode)
    return when {
        isAppleMusicBiography() && matchesRequested -> 4
        isWikipediaBiography() && matchesRequested -> 3
        isAppleMusicBiography() -> 2
        isWikipediaBiography() -> 1
        else -> 0
    }
}

private fun ArtistBiography.isAppleMusicBiography(): Boolean =
    sourceLabel.equals(APPLE_MUSIC_BIOGRAPHY_SOURCE, ignoreCase = true)

private fun ArtistBiography.isWikipediaBiography(): Boolean {
    return sourceLabel.equals("Wikipedia", ignoreCase = true) ||
        sourceUrl.contains("wikipedia.org", ignoreCase = true)
}
