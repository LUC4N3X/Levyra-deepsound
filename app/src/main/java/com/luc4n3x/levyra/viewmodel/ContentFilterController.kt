package com.luc4n3x.levyra.viewmodel

import android.app.Application
import android.os.SystemClock
import android.widget.Toast
import com.luc4n3x.levyra.data.ContentFilterState
import com.luc4n3x.levyra.data.PlaybackContentFilterRepository
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.domain.ContentFilterRules
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.contentTrackKeys
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.ui.i18n.aiMusicFilterCopy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal class ContentFilterController(
    private val scope: CoroutineScope,
    private val application: Application,
    private val queueEngine: PersistentQueueEngine,
    private val repository: PlaybackContentFilterRepository,
    private val currentTrack: () -> Track?,
    private val languageCode: () -> String,
    private val skipCurrentTrack: () -> Unit
) {
    private var lastNoticeAtMs = Long.MIN_VALUE

    val state: StateFlow<ContentFilterState> = repository.state

    fun start() {
        scope.launch {
            var previous: ContentFilterRules? = null
            repository.state.collect { filter ->
                if (!filter.loaded) return@collect
                val before = previous
                previous = filter.rules
                if (before == null) return@collect
                val track = currentTrack() ?: return@collect
                val wasFiltered = queueEngine.contentFilterReason(track, before) != null
                val isFiltered = queueEngine.contentFilterReason(track, filter.rules) != null
                if (!wasFiltered && isFiltered) {
                    notifySkipped()
                    skipCurrentTrack()
                }
            }
        }
        scope.launch {
            var seen = queueEngine.contentFilterSkips.value
            queueEngine.contentFilterSkips.collect { count ->
                if (count > seen) notifySkipped()
                seen = count
            }
        }
    }

    fun notifySkipped() {
        val now = SystemClock.elapsedRealtime()
        if (lastNoticeAtMs != Long.MIN_VALUE && now - lastNoticeAtMs < NOTICE_INTERVAL_MS) return
        lastNoticeAtMs = now
        Toast.makeText(application, aiMusicFilterCopy(languageCode()).skipped, Toast.LENGTH_SHORT).show()
    }

    fun isBlocked(track: Track): Boolean {
        val blocked = state.value.rules.blockedTrackKeys
        return blocked.isNotEmpty() && contentTrackKeys(track).any(blocked::contains)
    }

    fun userLabel(track: Track): AiTrackLabel? =
        state.value.classifier.labelFor(contentTrackKeys(track))?.label?.takeIf { it.isUserVerdict }

    fun setSettings(settings: AiMusicFilterSettings) {
        scope.launch { repository.setSettings(settings) }
    }

    fun toggleBlock(track: Track) {
        val blocked = isBlocked(track)
        if (!blocked) queueEngine.forgetManualPick(track)
        scope.launch {
            if (blocked) repository.unblockTrack(track) else repository.blockTrack(track)
        }
    }

    fun unblock(trackKey: String) {
        scope.launch { repository.unblockKeys(listOf(trackKey)) }
    }

    fun setUserLabel(track: Track, label: AiTrackLabel?) {
        if (label?.confirmsAi == true) queueEngine.forgetManualPick(track)
        scope.launch {
            if (label == null) repository.clearUserAiLabel(track) else repository.setUserAiLabel(track, label)
        }
    }

    fun setRecordLabel(record: AiTrackRecord, label: AiTrackLabel?) {
        scope.launch {
            if (label == null) repository.clearAiLabels(listOf(record.trackKey)) else repository.setUserAiLabel(record, label)
        }
    }

    private companion object {
        const val NOTICE_INTERVAL_MS = 20_000L
    }
}
