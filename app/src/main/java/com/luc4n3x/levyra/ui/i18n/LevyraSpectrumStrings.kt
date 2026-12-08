package com.luc4n3x.levyra.ui.i18n

enum class SpectrumText {
    Title, Subtitle, Off, OffDesc,
    Bars, BarsDesc, Mirror, MirrorDesc, Led, LedDesc, Curve, CurveDesc,
    Analyzer, AnalyzerDesc, Spectrogram, SpectrogramDesc, Oscilloscope, OscilloscopeDesc,
    Latency, LatencyDesc, Earlier, Later, Reset, Accessibility,
    ExportTitle, ExportSubtitle, ExportGraphic, ExportGraphicDesc, ExportParametric, ExportParametricDesc,
    Exported, ExportFailed
}

class SpectrumCopy internal constructor(private val texts: Map<SpectrumText, String>) {
    operator fun get(key: SpectrumText): String = texts.getValue(key)
}

internal val LevyraStrings.spectrumCopy: SpectrumCopy
    get() = LevyraL10n.app(code).memo("spectrum") { p ->
        SpectrumCopy(SpectrumText.entries.associateWith { p[LevyraL10n.camelToXmlKey("spectrum", it.name)] })
    }

internal fun spectrumLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun spectrumCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
