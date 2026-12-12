package com.luc4n3x.levyra.ui.i18n

internal data class GlassStudioCopy(
    val title: String,
    val subtitle: String,
    val blur: String,
    val transparency: String,
    val tint: String,
    val look: String,
    val lookClear: String,
    val lookTinted: String,
    val refraction: String,
    val refractionSubtitle: String,
    val performanceNote: String,
    val disabledNote: String,
    val reset: String
)

internal fun LevyraStrings.glassStudioCopy(): GlassStudioCopy =
    LevyraL10n.app(code).memo("glass_studio") { p ->
        GlassStudioCopy(
            title = p["glass_studio_title"],
            subtitle = p["glass_studio_subtitle"],
            blur = p["glass_studio_blur"],
            transparency = p["glass_studio_transparency"],
            tint = p["glass_studio_tint"],
            look = p["glass_studio_look"],
            lookClear = p["glass_studio_look_clear"],
            lookTinted = p["glass_studio_look_tinted"],
            refraction = p["glass_studio_refraction"],
            refractionSubtitle = p["glass_studio_refraction_subtitle"],
            performanceNote = p["glass_studio_performance_note"],
            disabledNote = p["glass_studio_disabled_note"],
            reset = p["glass_studio_reset"]
        )
    }
