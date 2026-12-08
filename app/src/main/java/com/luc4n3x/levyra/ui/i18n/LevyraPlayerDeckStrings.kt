package com.luc4n3x.levyra.ui.i18n

internal val playerDeckKeys = setOf(
    "playerDeck",
    "playerGoogleCast",
    "playerDeckSubtitle",
    "playerDeckExpressive",
    "playerDeckPulse",
    "playerDeckImmersiveHint",
    "playerDeckCardHint",
    "playerDeckArtworkHint",
    "playerDeckExpressiveHint",
    "playerDeckPulseHint",
    "playerDeckStack",
    "playerDeckStackHint",
    "playerDeckFolio",
    "playerDeckFolioHint",
    "playerDeckFlow",
    "playerDeckFlowHint",
    "playerDeckEmber",
    "playerDeckEmberHint",
    "playerDeckDefaultBadge",
    "playerDeckLandscapeNote"
)

internal data class PlayerDeckShortLabels(
    val immersive: String,
    val cinema: String,
    val artwork: String,
    val expressive: String,
    val pulse: String,
    val stack: String = "Stack",
    val folio: String = "Material",
    val flow: String = "Levyra Flow",
    val ember: String = "Ember"
)

internal fun playerDeckShortLabels(code: String): PlayerDeckShortLabels {
    val pack = LevyraL10n.app(code)
    return PlayerDeckShortLabels(
        immersive = pack["player_deck_short_immersive"],
        cinema = pack["player_deck_short_cinema"],
        artwork = pack["player_deck_short_artwork"],
        expressive = pack["player_deck_short_expressive"],
        pulse = pack["player_deck_short_pulse"],
        stack = pack["player_deck_short_stack"],
        folio = pack["player_deck_short_folio"],
        flow = pack["player_deck_short_flow"],
        ember = pack["player_deck_short_ember"]
    )
}

internal fun playerDeckLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playerDeckKeys)

internal fun playerDeckLocalizationCodes(): Set<String> = supportedLocalizationCodes()
