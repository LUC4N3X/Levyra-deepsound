package com.luc4n3x.levyra.ui.i18n

data class ParametricEqCopy(
    val graphicEq: String,
    val parametricEq: String,
    val parametricSubtitle: String,
    val activeProfile: String,
    val bands: String,
    val addBand: String,
    val removeBand: String,
    val frequency: String,
    val gain: String,
    val qFactor: String,
    val saveProfile: String,
    val reset: String,
    val peak: String,
    val lowShelf: String,
    val highShelf: String,
    val importHint: String,
    val invalidDetail: String
)

internal fun parametricEqLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

fun LevyraStrings.parametricEqCopy(): ParametricEqCopy =
    LevyraL10n.app(code).memo("parametric_eq") { p ->
        ParametricEqCopy(
            graphicEq = p["parametric_eq_graphic_eq"],
            parametricEq = p["parametric_eq_parametric_eq"],
            parametricSubtitle = p["parametric_eq_parametric_subtitle"],
            activeProfile = p["parametric_eq_active_profile"],
            bands = p["parametric_eq_bands"],
            addBand = p["parametric_eq_add_band"],
            removeBand = p["parametric_eq_remove_band"],
            frequency = p["parametric_eq_frequency"],
            gain = p["parametric_eq_gain"],
            qFactor = p["parametric_eq_q_factor"],
            saveProfile = p["parametric_eq_save_profile"],
            reset = p["parametric_eq_reset"],
            peak = p["parametric_eq_peak"],
            lowShelf = p["parametric_eq_low_shelf"],
            highShelf = p["parametric_eq_high_shelf"],
            importHint = p["parametric_eq_import_hint"],
            invalidDetail = p["parametric_eq_invalid_detail"]
        )
    }
