package com.luc4n3x.levyra.ui.i18n

internal data class SectionLoopCopy(
    val action: String,
    val setEnd: String
)

internal fun LevyraStrings.sectionLoopCopy(): SectionLoopCopy =
    LevyraL10n.app(code).memo("section_loop") { p ->
        SectionLoopCopy(
            action = p["section_loop_action"],
            setEnd = p["section_loop_set_end"]
        )
    }
