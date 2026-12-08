package com.luc4n3x.levyra.ui.i18n

internal const val SHARE_MOMENT_TIME_TOKEN = "{time}"

internal data class ShareMomentCopy(
    val action: String,
    val fromTemplate: String
)

internal fun LevyraStrings.shareMomentCopy(): ShareMomentCopy =
    LevyraL10n.app(code).memo("share_moment") { p ->
        ShareMomentCopy(
            action = p["share_moment_action"],
            fromTemplate = p["share_moment_from_template"]
        )
    }
