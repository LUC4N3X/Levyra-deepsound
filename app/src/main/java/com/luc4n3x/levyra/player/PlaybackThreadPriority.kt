package com.luc4n3x.levyra.player

import android.os.Handler
import android.os.Process
import androidx.media3.exoplayer.ExoPlayer
import com.luc4n3x.levyra.ForegroundUiPriority

internal const val PLAYBACK_THREAD_PRIORITY = ForegroundUiPriority.FOREGROUND_UI_THREAD_PRIORITY

internal fun ExoPlayer.raisePlaybackThreadPriority(): ExoPlayer = apply {
    Handler(playbackLooper).post { runCatching { Process.setThreadPriority(PLAYBACK_THREAD_PRIORITY) } }
}
