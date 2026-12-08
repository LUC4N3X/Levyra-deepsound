package com.luc4n3x.levyra.ui.i18n

data class OrbitEqCopy(
    val title: String,
    val subtitle: String,
    val warm: String,
    val bright: String,
    val forward: String,
    val open: String,
    val headroom: String,
    val center: String,
    val compare: String,
    val save: String,
    val padDescription: String,
    val resetPoles: String
)

internal fun orbitEqLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

fun LevyraStrings.orbitEqCopy(): OrbitEqCopy =
    LevyraL10n.app(code).memo("orbit_eq") { p ->
        OrbitEqCopy(
            title = p["orbit_eq_title"],
            subtitle = p["orbit_eq_subtitle"],
            warm = p["orbit_eq_warm"],
            bright = p["orbit_eq_bright"],
            forward = p["orbit_eq_forward"],
            open = p["orbit_eq_open"],
            headroom = p["orbit_eq_headroom"],
            center = p["orbit_eq_center"],
            compare = p["orbit_eq_compare"],
            save = p["orbit_eq_save"],
            padDescription = p["orbit_eq_pad_description"],
            resetPoles = p["orbit_eq_reset_poles"]
        )
    }
