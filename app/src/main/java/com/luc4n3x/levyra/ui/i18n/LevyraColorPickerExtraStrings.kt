package com.luc4n3x.levyra.ui.i18n

data class ColorPickerExtraCopy(
    val lightness: String,
    val red: String,
    val green: String,
    val blue: String,
    val recent: String,
    val restoreOriginal: String,
    val contrast: String,
    val lowContrast: String,
    val models: String
)

fun LevyraStrings.colorPickerExtraCopy(): ColorPickerExtraCopy = colorPickerExtraCopy(code)

fun colorPickerExtraCopy(code: String): ColorPickerExtraCopy =
    LevyraL10n.app(code).memo("color_picker_extra") { p ->
        ColorPickerExtraCopy(
            lightness = p["color_picker_extra_lightness"],
            red = p["color_picker_extra_red"],
            green = p["color_picker_extra_green"],
            blue = p["color_picker_extra_blue"],
            recent = p["color_picker_extra_recent"],
            restoreOriginal = p["color_picker_extra_restore_original"],
            contrast = p["color_picker_extra_contrast"],
            lowContrast = p["color_picker_extra_low_contrast"],
            models = p["color_picker_extra_models"]
        )
    }
