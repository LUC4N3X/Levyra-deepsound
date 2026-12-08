package com.luc4n3x.levyra.ui.i18n

data class LevyraDockMorphCopy(
    val title: String,
    val subtitle: String,
    val tide: String,
    val merge: String,
    val mergeSubtitle: String,
    val off: String
)

fun LevyraStrings.dockMorph(): LevyraDockMorphCopy =
    LevyraL10n.app(code).memo("dock_morph") { p ->
        LevyraDockMorphCopy(
            title = p["dock_morph_title"],
            subtitle = p["dock_morph_subtitle"],
            tide = p["dock_morph_tide"],
            merge = p["dock_morph_merge"],
            mergeSubtitle = p["dock_morph_merge_subtitle"],
            off = p["dock_morph_off"]
        )
    }
