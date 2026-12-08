package com.luc4n3x.levyra.ui.i18n

enum class MiniStudioText {
    Title, Subtitle, StyleSection, DefaultBadge, Selected,
    DescOriginal, DescSuperExpressive, DescFloating, DescLiquidGlass, DescUltraCompact, DescArtworkFocus,
    Customize, OriginalLocked,
    Size, Height, Corner, Margins, ArtworkSize, ArtworkShape,
    ShapeCookie, ShapeCircle, ShapeRounded, ShapeClover, ShapeSquare,
    Depth, Shadow, Glow, Opacity,
    Progress, ProgressRing, ProgressLine, ProgressWavy, ProgressFill, ProgressHidden,
    Controls, ButtonStyle, ButtonFilled, ButtonTonal, ButtonOutlined, ButtonPlain,
    ControlSize, ControlSet, SetEssential, SetStandard, SetFull, ShowClose,
    Appearance, Color, ColorArtwork, ColorTheme, ColorCustom, Hex,
    Typography, TypoStandard, TypoBold, TypoEditorial,
    Background, BgGradient, BgSolid, BgArtwork,
    ResetStyle, RestoreDefault, RestoreConfirm, DemoTitle, DemoArtist,
    DescYtMusic, DescConnected, DescLiquidCapsule
}

class MiniPlayerStudioCopy internal constructor(private val texts: Map<MiniStudioText, String>) {

    operator fun get(key: MiniStudioText): String = texts.getValue(key)
}

internal val LevyraStrings.miniPlayerStudioCopy: MiniPlayerStudioCopy
    get() = LevyraL10n.app(code).memo("mini_player_studio") { p ->
        MiniPlayerStudioCopy(MiniStudioText.entries.associateWith { p[LevyraL10n.camelToXmlKey("mini_player_studio", it.name)] })
    }

internal fun miniPlayerStudioLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun miniPlayerStudioCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
