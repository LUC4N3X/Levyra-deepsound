package com.luc4n3x.levyra.player.automix

import com.luc4n3x.levyra.automix.analysis.BeatActivationModel

object AutoMixNativeRuntime {
    const val available: Boolean = false

    fun open(path: String): BeatActivationModel? = null

    fun close(model: BeatActivationModel) = Unit
}
