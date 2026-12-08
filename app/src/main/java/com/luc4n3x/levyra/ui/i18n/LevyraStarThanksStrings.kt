package com.luc4n3x.levyra.ui.i18n

internal data class StarThanksCopy(
    val title: String,
    val body: String,
    val star: String,
    val done: String,
    val logoDescription: String,
    val later: String
)

internal fun starThanksCopy(code: String): StarThanksCopy =
    LevyraL10n.app(code).memo("star_thanks") { p ->
        StarThanksCopy(
            title = p["star_thanks_title"],
            body = p["star_thanks_body"],
            star = p["star_thanks_star"],
            done = p["star_thanks_done"],
            logoDescription = p["star_thanks_logo_description"],
            later = p["star_thanks_later"]
        )
    }

internal fun starThanksLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
