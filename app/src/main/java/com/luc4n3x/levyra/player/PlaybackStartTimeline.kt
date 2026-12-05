package com.luc4n3x.levyra.player

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import com.luc4n3x.levyra.BuildConfig

internal class PlaybackStartTimeline(
    private val clockNs: () -> Long,
    private val enabled: () -> Boolean = { true },
    private val sink: (String) -> Unit
) {
    data class Stage(val name: String, val atMs: Long)

    data class Snapshot(
        val trackId: String,
        val origin: String,
        val outcome: String,
        val totalMs: Long,
        val stages: List<Stage>
    ) {
        fun stageMs(name: String): Long? = stages.firstOrNull { it.name == name }?.atMs

        fun line(): String = buildString {
            append("id=").append(trackId)
            append(" origin=").append(origin)
            append(" outcome=").append(outcome)
            append(" totalMs=").append(totalMs)
            append(" |")
            stages.forEach { append(' ').append(it.name).append('+').append(it.atMs) }
        }
    }

    private val lock = Any()
    private var trackId = ""
    private var origin = ""
    private var startedAtNs = 0L
    private val stages = ArrayList<Stage>()

    @Volatile
    private var active = false

    @Volatile
    var last: Snapshot? = null
        private set

    fun begin(trackId: String, origin: String) {
        if (!enabled()) return
        synchronized(lock) {
            if (active) publishLocked("superseded")
            this.trackId = trackId
            this.origin = origin
            startedAtNs = clockNs()
            stages.clear()
            active = true
        }
    }

    fun mark(stage: String) {
        if (!active) return
        synchronized(lock) { addLocked(stage) }
    }

    fun markOnce(stage: String) {
        if (!active) return
        synchronized(lock) {
            if (stages.none { it.name == stage }) addLocked(stage)
        }
    }

    private fun addLocked(stage: String) {
        if (!active) return
        val elapsed = elapsedMsLocked()
        if (elapsed > MAX_SESSION_MS) {
            publishLocked("expired")
            return
        }
        if (stages.size < MAX_STAGES) stages += Stage(stage, elapsed)
    }

    fun finish(outcome: String) {
        if (!active) return
        synchronized(lock) {
            if (active) publishLocked(outcome)
        }
    }

    private fun elapsedMsLocked(): Long = ((clockNs() - startedAtNs) / 1_000_000L).coerceAtLeast(0L)

    private fun publishLocked(outcome: String) {
        val snapshot = Snapshot(trackId, origin, outcome, elapsedMsLocked(), stages.toList())
        active = false
        stages.clear()
        last = snapshot
        sink(snapshot.line())
    }

    companion object {
        const val TAG = "LevyraPlayStart"
        private const val MAX_STAGES = 96
        private const val MAX_SESSION_MS = 30_000L

        val shared = PlaybackStartTimeline(
            clockNs = SystemClock::elapsedRealtimeNanos,
            enabled = { BuildConfig.DEBUG || Log.isLoggable(TAG, Log.DEBUG) }
        ) { line -> Log.i(TAG, line) }
    }
}

@UnstableApi
internal class PlaybackStartTimelineListener(
    private val timeline: PlaybackStartTimeline = PlaybackStartTimeline.shared
) : AnalyticsListener {
    override fun onMediaItemTransition(eventTime: AnalyticsListener.EventTime, mediaItem: MediaItem?, reason: Int) {
        timeline.markOnce("player.item")
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long
    ) {
        timeline.markOnce("player.decoder.${initializationDurationMs}ms")
    }

    override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
        if (state == Player.STATE_BUFFERING) timeline.markOnce("player.buffering")
        if (state == Player.STATE_READY) timeline.markOnce("player.ready")
    }

    override fun onLoadStarted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        retryCount: Int
    ) {
        timeline.mark("player.load@${loadEventInfo.dataSpec.position / 1024}k")
    }

    override fun onIsPlayingChanged(eventTime: AnalyticsListener.EventTime, isPlaying: Boolean) {
        if (isPlaying) timeline.markOnce("player.playing")
    }

    override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
        timeline.finish("audio")
    }

    override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: PlaybackException) {
        timeline.finish("error:${error.errorCodeName}")
    }
}
