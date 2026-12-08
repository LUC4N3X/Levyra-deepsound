package com.luc4n3x.levyra.ui.i18n

internal fun LevyraStrings.updateReleaseHighlights(
    version: String,
    published: Map<String, List<String>> = emptyMap()
): List<String> {
    if ("en" in published) return localizedValueOrEnglish(published, code)
    val normalizedVersion = version.trim().removePrefix("v")
    return if (normalizedVersion == "2.5.12") {
        LevyraL10n.app(code).memo("update_release_highlights_2512") { p -> p.list("update_release_highlights_2512") }
    } else {
        listOf(updateDescription)
    }
}
