package com.luc4n3x.levyra.ui.i18n

internal data class LanguagePickerCopy(
    val search: String,
    val clearSearch: String,
    val suggested: String,
    val allLanguages: String,
    val noResults: String
)

internal object LevyraLanguagePickerStrings {
    fun greeting(code: String): String = LevyraL10n.app(code)["language_picker_greeting"]

    fun forCode(code: String): LanguagePickerCopy = LevyraL10n.app(code).memo("language_picker") { p ->
        LanguagePickerCopy(
            search = p["language_picker_search"],
            clearSearch = p["language_picker_clear_search"],
            suggested = p["language_picker_suggested"],
            allLanguages = p["language_picker_all_languages"],
            noResults = p["language_picker_no_results"]
        )
    }
}
