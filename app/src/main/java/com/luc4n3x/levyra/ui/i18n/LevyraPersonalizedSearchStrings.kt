package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.feature.search.PersonalizedSearchPrompt

import com.luc4n3x.levyra.feature.search.PersonalizedSearchPromptKind

internal data class PersonalizedSearchCopy(
    val artistsForYou: String,
    val searchArtist: String,
    val findMoreLike: String,
    val backToAlbum: String
)

internal fun personalizedSearchCopy(code: String): PersonalizedSearchCopy =
    LevyraL10n.app(code).memo("personalized_search") { p ->
        PersonalizedSearchCopy(
            artistsForYou = p["personalized_search_artists_for_you"],
            searchArtist = p["personalized_search_search_artist"],
            findMoreLike = p["personalized_search_find_more_like"],
            backToAlbum = p["personalized_search_back_to_album"]
        )
    }

internal fun personalizedSearchPromptText(code: String, prompt: PersonalizedSearchPrompt?): String? {
    prompt ?: return null
    val copy = personalizedSearchCopy(code)
    return when (prompt.kind) {
        PersonalizedSearchPromptKind.ARTIST -> copy.searchArtist.formatQuoted(prompt.value)
        PersonalizedSearchPromptKind.SIMILAR_TRACK -> copy.findMoreLike.formatQuoted(prompt.value)
        PersonalizedSearchPromptKind.ALBUM -> copy.backToAlbum.formatQuoted(prompt.value)
    }
}

private val SearchPromptDecorations = Regex(
    """\s*[(\[]\s*(feat\.?|ft\.?|featuring|with|prod\.?|from|remix|remaster(ed)?|live|version|edit|radio edit|bonus|official)\b[^)\]]*[)\]]|\s+[-\u2013]\s+(Single|EP|Remix|Remastered.*)$""",
    RegexOption.IGNORE_CASE
)

private const val SEARCH_PROMPT_VALUE_LIMIT = 22

internal fun searchPromptDisplayValue(value: String): String {
    val cleaned = value.replace(SearchPromptDecorations, "").trim().ifBlank { value.trim() }
    return if (cleaned.length <= SEARCH_PROMPT_VALUE_LIMIT) {
        cleaned
    } else {
        cleaned.take(SEARCH_PROMPT_VALUE_LIMIT - 1).trimEnd() + "\u2026"
    }
}

private fun String.formatQuoted(value: String): String =
    replace("%s", "\u201c${searchPromptDisplayValue(value)}\u201d")

internal fun personalizedSearchLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
