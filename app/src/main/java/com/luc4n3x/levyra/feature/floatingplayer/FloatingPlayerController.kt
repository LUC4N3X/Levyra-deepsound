package com.luc4n3x.levyra.feature.floatingplayer

import android.content.Context
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.luc4n3x.levyra.ui.floatingplayer.FloatingPlayerActions
import com.luc4n3x.levyra.ui.floatingplayer.FloatingPlayerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
internal class FloatingPlayerController(
    private val context: Context,
    private val player: Player
) : Player.Listener, DefaultLifecycleObserver {
    private val appLifecycle = ProcessLifecycleOwner.get().lifecycle
    private var enabled = false
    private var dismissed = false
    private var window: FloatingPlayerWindow? = null

    suspend fun follow(enabledSetting: Flow<Boolean>) = enabledSetting.collect { value ->
        if (value) withContext(Dispatchers.IO) { FloatingPlayerWindow.loadPlacement(context) }
        setEnabled(value)
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (value) {
            player.addListener(this)
            appLifecycle.addObserver(this)
        } else {
            player.removeListener(this)
            appLifecycle.removeObserver(this)
        }
        refresh()
    }

    override fun onStart(owner: LifecycleOwner) {
        dismissed = false
        refresh()
    }

    override fun onStop(owner: LifecycleOwner) = refresh()

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAYBACK_SUPPRESSION_REASON_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_MEDIA_METADATA_CHANGED,
                Player.EVENT_POSITION_DISCONTINUITY,
                Player.EVENT_TIMELINE_CHANGED
            )
        ) {
            refresh()
        }
    }

    private fun refresh() {
        val visible = floatingPlayerVisible(
            enabled = enabled,
            appVisible = appLifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
            dismissed = dismissed,
            hasTrack = player.mediaItemCount > 0
        )
        if (!visible) {
            window?.close()
            window = null
            return
        }
        val state = uiState()
        val current = window
        when {
            current != null -> current.update(state)
            Settings.canDrawOverlays(context) -> window = FloatingPlayerWindow.open(context, state, actions)
        }
    }

    private fun uiState(): FloatingPlayerUiState {
        val metadata = player.mediaMetadata
        return FloatingPlayerUiState(
            mediaId = player.currentMediaItem?.mediaId.orEmpty(),
            title = metadata.title?.toString().orEmpty(),
            artworkUrl = metadata.artworkUri?.toString().orEmpty(),
            playing = !Util.shouldShowPlayButton(player),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = if (player.isCurrentMediaItemSeekable) player.duration.coerceAtLeast(0L) else 0L
        )
    }

    private val actions = FloatingPlayerActions(
        positionMs = { player.currentPosition.coerceAtLeast(0L) },
        togglePlay = { Util.handlePlayPauseButtonAction(player) },
        seekTo = { player.seekTo(it) },
        close = {
            dismissed = true
            refresh()
        }
    )
}
