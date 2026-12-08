package com.luc4n3x.levyra.ui.i18n

internal data class RegionalCopy(
    val appLanguageTitle: String,
    val appLanguageBody: String,
    val contentCountryTitle: String,
    val contentCountryBody: String,
    val audioLanguageTitle: String,
    val audioLanguageBody: String,
    val automatic: String,
    val automaticBody: String,
    val fallbackNote: String
)

internal object LevyraRegionalStrings {
    val localizedCodes: Set<String> get() = LevyraL10n.appLocales().toSet()

    fun forCode(code: String): RegionalCopy = LevyraL10n.app(code).memo("regional") { p ->
        RegionalCopy(
            appLanguageTitle = p["regional_app_language_title"],
            appLanguageBody = p["regional_app_language_body"],
            contentCountryTitle = p["regional_content_country_title"],
            contentCountryBody = p["regional_content_country_body"],
            audioLanguageTitle = p["regional_audio_language_title"],
            audioLanguageBody = p["regional_audio_language_body"],
            automatic = p["regional_automatic"],
            automaticBody = p["regional_automatic_body"],
            fallbackNote = p["regional_fallback_note"]
        )
    }
}
