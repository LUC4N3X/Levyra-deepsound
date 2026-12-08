package com.luc4n3x.levyra.ui.i18n

enum class ColorPickerText {
    OpenPicker,
    Title,
    Subtitle,
    PaletteLabel,
    HueLabel,
    SaturationLabel,
    BrightnessLabel,
    PresetsLabel,
    HexLabel,
    HexInvalid,
    SavedColor,
    SelectedColor,
    FineTune,
    Apply,
    Cancel
}

class ColorPickerCopy internal constructor(private val texts: Map<ColorPickerText, String>) {
    operator fun get(key: ColorPickerText): String = texts.getValue(key)
}

internal val LevyraStrings.colorPickerCopy: ColorPickerCopy
    get() = LevyraL10n.app(code).memo("color_picker") { p ->
        ColorPickerCopy(ColorPickerText.entries.associateWith { p[LevyraL10n.camelToXmlKey("color_picker", it.name)] })
    }

internal fun colorPickerLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun colorPickerCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
