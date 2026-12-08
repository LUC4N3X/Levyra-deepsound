package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.data.editorial.EditorialPick

internal fun editorialPickTitle(pick: EditorialPick, code: String): String =
    LevyraL10n.app(code)["editorial_pick_title_${pick.key}"]

internal fun editorialPickLabel(pick: EditorialPick, code: String): String =
    LevyraL10n.app(code)["editorial_pick_label_${pick.key}"]
