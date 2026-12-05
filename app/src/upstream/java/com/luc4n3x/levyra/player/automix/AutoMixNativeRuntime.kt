package com.luc4n3x.levyra.player.automix

import com.luc4n3x.levyra.automix.analysis.BeatActivationModel
import timber.log.Timber

object AutoMixNativeRuntime {
    val available: Boolean by lazy {
        runCatching { System.loadLibrary("levyra_beat") }
            .onFailure { Timber.i(it, "AutoMix neural runtime unavailable on this ABI") }
            .isSuccess
    }

    private class NativeModel(val handle: Long) : BeatActivationModel {
        override fun infer(logMel: FloatArray, frames: Int, beatLogits: FloatArray, downbeatLogits: FloatArray): Boolean =
            nativeInfer(handle, logMel, frames, beatLogits, downbeatLogits)
    }

    fun open(path: String): BeatActivationModel? {
        if (!available) return null
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 2)
        val handle = nativeOpen(path, threads)
        return if (handle == 0L) null else NativeModel(handle)
    }

    fun close(model: BeatActivationModel) {
        (model as? NativeModel)?.let { nativeClose(it.handle) }
    }

    private external fun nativeOpen(path: String, threads: Int): Long
    private external fun nativeInfer(handle: Long, logMel: FloatArray, frames: Int, beat: FloatArray, downbeat: FloatArray): Boolean
    private external fun nativeClose(handle: Long)
}
