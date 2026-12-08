package com.luc4n3x.levyra.player

import android.os.Handler
import android.os.Process
import androidx.media3.exoplayer.ExoPlayer
import com.luc4n3x.levyra.ForegroundUiPriority
import timber.log.Timber

internal const val PLAYBACK_THREAD_PRIORITY = ForegroundUiPriority.FOREGROUND_UI_THREAD_PRIORITY

internal fun ExoPlayer.raisePlaybackThreadPriority(): ExoPlayer = apply {
    Handler(playbackLooper).post { raiseCurrentThreadToPlaybackPriority() }
}

internal fun raiseCurrentThreadToPlaybackPriority(
    setPriority: (Int) -> Unit = Process::setThreadPriority
): Boolean = runCatching { setPriority(PLAYBACK_THREAD_PRIORITY) }
    .onFailure { Timber.w(it, "Playback thread priority boost failed") }
    .isSuccess
