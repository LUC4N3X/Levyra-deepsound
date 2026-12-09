package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.domain.LevyraAppIconFamily

enum class IconStudioText {
    Title, Intro, Back, Preview, InUse, Apply, Applying, Applied, Failed, Selected,
    Signature, SignatureHint, Minimal, MinimalHint, Tones, TonesHint, LauncherNote, ThemedNote,
    NameAurora, NameMidnight, NameDaylight, NameOnyx, NamePorcelain, NameGraphite,
    NameOcean, NameForest, NameEmber, NameRose, NameViolet, NameGold
}

class IconStudioCopy internal constructor(private val texts: Map<IconStudioText, String>) {

    operator fun get(key: IconStudioText): String = texts.getValue(key)

    fun name(icon: LevyraAppIcon): String = get(
        when (icon) {
            LevyraAppIcon.Aurora -> IconStudioText.NameAurora
            LevyraAppIcon.Midnight -> IconStudioText.NameMidnight
            LevyraAppIcon.Daylight -> IconStudioText.NameDaylight
            LevyraAppIcon.Onyx -> IconStudioText.NameOnyx
            LevyraAppIcon.Porcelain -> IconStudioText.NamePorcelain
            LevyraAppIcon.Graphite -> IconStudioText.NameGraphite
            LevyraAppIcon.Ocean -> IconStudioText.NameOcean
            LevyraAppIcon.Forest -> IconStudioText.NameForest
            LevyraAppIcon.Ember -> IconStudioText.NameEmber
            LevyraAppIcon.Rose -> IconStudioText.NameRose
            LevyraAppIcon.Violet -> IconStudioText.NameViolet
            LevyraAppIcon.Gold -> IconStudioText.NameGold
        }
    )

    fun family(family: LevyraAppIconFamily): String = get(
        when (family) {
            LevyraAppIconFamily.Signature -> IconStudioText.Signature
            LevyraAppIconFamily.Minimal -> IconStudioText.Minimal
            LevyraAppIconFamily.Tones -> IconStudioText.Tones
        }
    )

    fun familyHint(family: LevyraAppIconFamily): String = get(
        when (family) {
            LevyraAppIconFamily.Signature -> IconStudioText.SignatureHint
            LevyraAppIconFamily.Minimal -> IconStudioText.MinimalHint
            LevyraAppIconFamily.Tones -> IconStudioText.TonesHint
        }
    )
}

internal val LevyraStrings.iconStudioCopy: IconStudioCopy
    get() = LevyraL10n.app(code).memo("icon_studio") { p ->
        IconStudioCopy(IconStudioText.entries.associateWith { p[LevyraL10n.camelToXmlKey("icon_studio", it.name)] })
    }
