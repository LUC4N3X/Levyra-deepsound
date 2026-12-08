package com.luc4n3x.levyra.ui.i18n

internal data class TasteCardCopy(
    val yourSound: String,
    val nightOwl: String,
    val earlyRiser: String,
    val daytime: String,
    val evening: String,
    val explorer: String,
    val loyal: String
)

internal fun tasteCardCopy(code: String): TasteCardCopy =
    LevyraL10n.app(code).memo("taste_card") { p ->
        TasteCardCopy(
            yourSound = p["taste_card_your_sound"],
            nightOwl = p["taste_card_night_owl"],
            earlyRiser = p["taste_card_early_riser"],
            daytime = p["taste_card_daytime"],
            evening = p["taste_card_evening"],
            explorer = p["taste_card_explorer"],
            loyal = p["taste_card_loyal"]
        )
    }

internal fun tasteCardLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
