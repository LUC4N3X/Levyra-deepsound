package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.domain.ListEntranceStyle
import com.luc4n3x.levyra.ui.i18n.VisualCraftCopy
import com.luc4n3x.levyra.ui.i18n.VisualCraftText

internal fun listEntranceLabel(style: ListEntranceStyle, craft: VisualCraftCopy): String = craft[
    when (style) {
        ListEntranceStyle.Default -> VisualCraftText.ListAnimationDefault
        ListEntranceStyle.None -> VisualCraftText.ListAnimationNone
        ListEntranceStyle.Scale -> VisualCraftText.ListAnimationScale
        ListEntranceStyle.Fade -> VisualCraftText.ListAnimationFade
        ListEntranceStyle.Rise -> VisualCraftText.ListAnimationRise
        ListEntranceStyle.FromLeft -> VisualCraftText.ListAnimationFromLeft
        ListEntranceStyle.FromRight -> VisualCraftText.ListAnimationFromRight
        ListEntranceStyle.ReverseScale -> VisualCraftText.ListAnimationReverseScale
    }
]
