package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.ReplayGainMode

internal data class ReplayGainCopy(
    val track: String,
    val album: String,
    val smart: String,
    val clippingProtection: String,
    val peakAware: String
) {
    fun modeLabel(mode: ReplayGainMode): String = when (mode) {
        ReplayGainMode.TRACK -> track
        ReplayGainMode.ALBUM -> album
        ReplayGainMode.SMART -> smart
        ReplayGainMode.OFF -> ""
    }
}

internal fun LevyraStrings.replayGainCopy(): ReplayGainCopy =
    LevyraL10n.app(code).memo("replay_gain") { p ->
        ReplayGainCopy(
            track = p["replay_gain_track"],
            album = p["replay_gain_album"],
            smart = p["replay_gain_smart"],
            clippingProtection = p["replay_gain_clipping_protection"],
            peakAware = p["replay_gain_peak_aware"]
        )
    }
