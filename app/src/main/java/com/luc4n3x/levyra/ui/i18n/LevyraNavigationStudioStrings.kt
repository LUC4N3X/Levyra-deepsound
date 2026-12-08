package com.luc4n3x.levyra.ui.i18n

enum class NavStudioText {
    Title, Subtitle, StyleSection, DefaultBadge, Selected, DescOriginal,
    DescSuperExpressive, DescFloating, DescMinimal, DescCompact, OriginalLocked, Destinations,
    DestinationsHint, Show, DragHandle, Labels, LabelsAlways, LabelsActive,
    LabelsNever, Indicator, IndicatorPill, IndicatorMorph, IndicatorDot, IndicatorLine,
    Size, IconSize, Height, Background, BgSolid, BgGradient,
    BgTranslucent, Intensity, ResetStyle, RestoreDefault, RestoreConfirm, Preview,
    DescLiquidGlass, LabelsCompact, IndicatorCircle, IndicatorFloating, IndicatorSize, IndicatorColor,
    ToneTonal, ToneVivid, ToneNeutral, IconsLabels, Colors, ColorSource,
    ColorTheme, ColorDynamic, ColorCustom, Surface, SurfaceAuto, SurfaceLight,
    SurfaceDark, SurfaceAmoled, Opacity, InactiveIcons, Corners, Spacing,
    Padding, Motion, MotionStandard, MotionExpressive, MotionSpring, MotionMinimal,
    MotionOff, Advanced, Haptics, DynamicUnavailable, ContrastHint,
    DescYtMusic, IndicatorNone, DescSplitDock, DescConnectedDock, LabelsExpanding, ColorArtwork,
    ArtworkHint, DescLiquidCapsule
}

class NavigationStudioCopy internal constructor(private val texts: Map<NavStudioText, String>) {

    operator fun get(key: NavStudioText): String = texts.getValue(key)
}

internal val LevyraStrings.navigationStudioCopy: NavigationStudioCopy
    get() = LevyraL10n.app(code).memo("navigation_studio") { p ->
        NavigationStudioCopy(NavStudioText.entries.associateWith { p[LevyraL10n.camelToXmlKey("navigation_studio", it.name)] })
    }

internal fun navigationStudioLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun navigationStudioCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
