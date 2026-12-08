package com.luc4n3x.levyra.ui.i18n

internal data class CrossfadeLabCopy(
    val title: String,
    val outgoing: String,
    val incoming: String,
    val equalPower: String,
    val off: String,
    val fixedDuration: String,
    val adaptiveDuration: String,
    val gaplessRequired: String,
    val sameReleasePolicy: String
)

internal fun crossfadeLabCopy(code: String): CrossfadeLabCopy =
    LevyraL10n.app(code).memo("crossfade_lab") { p ->
        CrossfadeLabCopy(
            title = p["crossfade_lab_title"],
            outgoing = p["crossfade_lab_outgoing"],
            incoming = p["crossfade_lab_incoming"],
            equalPower = p["crossfade_lab_equal_power"],
            off = p["crossfade_lab_off"],
            fixedDuration = p["crossfade_lab_fixed_duration"],
            adaptiveDuration = p["crossfade_lab_adaptive_duration"],
            gaplessRequired = p["crossfade_lab_gapless_required"],
            sameReleasePolicy = p["crossfade_lab_same_release_policy"]
        )
    }
