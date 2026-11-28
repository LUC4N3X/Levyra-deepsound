package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.desktop.player.AudioPlayer
import com.luc4n3x.levyra.desktop.player.PlayerEvent
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.domain.LevyraContentLocales
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.feature.discovery.BubbleLevel
import com.luc4n3x.levyra.feature.discovery.DiscoveryCard
import com.luc4n3x.levyra.feature.discovery.DiscoveryDecision
import com.luc4n3x.levyra.feature.discovery.DiscoveryDeck
import com.luc4n3x.levyra.feature.discovery.DiscoveryEngine
import com.luc4n3x.levyra.feature.discovery.DiscoveryInteractionCodec
import com.luc4n3x.levyra.feature.discovery.DiscoveryInteractions
import com.luc4n3x.levyra.feature.discovery.DiscoveryLens
import com.luc4n3x.levyra.feature.discovery.DiscoveryRequest
import com.luc4n3x.levyra.feature.discovery.DiscoveryStep
import com.luc4n3x.levyra.feature.discovery.DiscoveryTasteProfile
import com.luc4n3x.levyra.feature.discovery.DiscoveryWeek
import com.luc4n3x.levyra.feature.discovery.bounded
import com.luc4n3x.levyra.feature.discovery.discoveryPrimaryArtistKey
import com.luc4n3x.levyra.feature.discovery.discoveryTrackKey
import com.luc4n3x.levyra.feature.discovery.recorded
import com.luc4n3x.levyra.feature.discovery.reverted
import com.luc4n3x.levyra.viewmodel.playbackTitleKey
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.luc4n3x.levyra.desktop.core.model.Track as DesktopTrack

enum class DiscoveryFeedStatus { Idle, Loading, Ready, Empty, Error }

enum class DiscoveryPreviewStatus { Idle, Loading, Playing }

enum class DiscoveryNoticeKind { Saved, SaveFailed, PreviewUnavailable }

data class DiscoveryNotice(val id: Long, val kind: DiscoveryNoticeKind)

data class DiscoveryDeckState(
    val status: DiscoveryFeedStatus = DiscoveryFeedStatus.Idle,
    val deck: DiscoveryDeck = DiscoveryDeck(),
    val request: DiscoveryRequest = DiscoveryRequest(),
    val scenes: List<ExploreCategory> = emptyList(),
    val refreshing: Boolean = false,
    val previewKey: String = "",
    val previewStatus: DiscoveryPreviewStatus = DiscoveryPreviewStatus.Idle,
    val notice: DiscoveryNotice? = null
) {
    val current: DiscoveryCard? get() = deck.current
    val upcoming: List<DiscoveryCard> get() = deck.upcoming
    val canUndo: Boolean get() = deck.canUndo
    val teaser: List<DiscoveryCard> get() = listOfNotNull(current) + upcoming

    fun previewStatusFor(card: DiscoveryCard?): DiscoveryPreviewStatus =
        if (card != null && card.key == previewKey) previewStatus else DiscoveryPreviewStatus.Idle
}

fun discoveryProfile(library: LibraryData, languageCode: String): DiscoveryTasteProfile {
    val language = LevyraLanguageCatalog.normalize(languageCode)
    return DiscoveryTasteProfile.from(
        languageCode = language,
        market = LevyraContentLocales.forLanguage(language).chartCountry,
        recentListens = library.history.map { it.track.toDiscoveryTrack() },
        favorites = library.favorites.map { it.toDiscoveryTrack() },
        playlistTracks = library.playlists.asSequence().flatMap { it.tracks.asSequence() }.take(PLAYLIST_SIGNAL_LIMIT).map { it.toDiscoveryTrack() }.toList(),
        followedArtists = library.followedArtists.map { it.title },
        excludedArtists = library.excludedArtists.values.toList(),
        similarArtists = emptyList()
    )
}

fun discoveryPreviewStartMs(durationMs: Long): Long =
    if (durationMs <= SHORT_TRACK_MS) 0L else (durationMs - PREVIEW_MS) * 35 / 100

class DiscoveryDeckController(
    private val scope: CoroutineScope,
    private val libraryStore: LibraryStore,
    private val engine: DiscoveryEngine,
    private val interactionStore: JsonFileStore<String>,
    private val levelStore: JsonFileStore<String>,
    private val legacyDismissed: () -> List<String> = { emptyList() },
    private val loadScenes: suspend () -> List<ExploreCategory>,
    private val previewUrl: suspend (DesktopTrack) -> String,
    private val playerFactory: () -> AudioPlayer,
    private val pauseMain: () -> Boolean,
    private val resumeMain: () -> Unit,
    private val playTracks: (List<DesktopTrack>, Int) -> Unit,
    private val language: () -> String,
    private val today: () -> LocalDate = LocalDate::now,
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val state = MutableStateFlow(DiscoveryDeckState(request = DiscoveryRequest(level = BubbleLevel.fromStorage(levelStore.read()))))
    val deck: StateFlow<DiscoveryDeckState> = state.asStateFlow()
    private var interactions: DiscoveryInteractions = interactionStore.read().let { raw ->
        if (raw.isNotBlank()) DiscoveryInteractionCodec.decode(raw) else legacyDiscoveryInteractions(legacyDismissed(), clock())
    }
    private val diskWork = serialQueue()
    private val playerWork = serialQueue()
    private var previewPlayer: AudioPlayer? = null
    private var previewJob: Job? = null
    @Volatile
    private var undoPending = false
    private var loadJob: Job? = null
    private var moreJob: Job? = null
    private var scenesJob: Job? = null
    private var previewArmed = false
    private var mainPausedByPreview = false
    private var sessionActive = false
    private var loadedLanguage = ""
    private var loadedAtMs = 0L
    private var rotation = 0L
    private val noticeIds = AtomicLong()

    val weeklyPlaylistId: String get() = DiscoveryWeek.of(today()).id

    fun warm() {
        if (loadJob?.isActive == true) return
        val code = languageCode()
        val current = state.value
        val stale = clock() - loadedAtMs > FEED_TTL_MS
        val needsLoad = current.status == DiscoveryFeedStatus.Idle || current.status == DiscoveryFeedStatus.Error ||
            code != loadedLanguage || (stale && !sessionActive)
        if (needsLoad) load(keepVisible = current.current != null && code == loadedLanguage)
    }

    fun openSession() {
        sessionActive = true
        warm()
    }

    fun refresh() {
        rotation++
        load(keepVisible = true)
    }

    fun retry() = load(keepVisible = false)

    fun setLevel(level: BubbleLevel) {
        if (state.value.request.level == level) return
        diskWork.trySend { runCatching { levelStore.write(level.storageValue) } }
        state.update { it.copy(request = it.request.copy(level = level)) }
        rotation++
        load(keepVisible = false)
    }

    fun setLens(lens: DiscoveryLens) {
        if (state.value.request.lens == lens) return
        state.update { it.copy(request = it.request.copy(lens = lens)) }
        rotation++
        load(keepVisible = false)
    }

    fun requestScenes() {
        if (state.value.scenes.isNotEmpty() || scenesJob?.isActive == true) return
        scenesJob = scope.launch {
            val scenes = quietly { withContext(io) { loadScenes() } }.orEmpty()
            state.update { it.copy(scenes = scenes) }
        }
    }

    fun open(cards: List<DiscoveryCard>) {
        stopPreview()
        val saved = savedKeys()
        val visible = cards.filterNot { interactions.seen(it.key) || it.key in saved }
        state.update {
            it.copy(
                deck = DiscoveryDeck(visible),
                status = if (visible.isEmpty()) DiscoveryFeedStatus.Empty else DiscoveryFeedStatus.Ready,
                refreshing = false
            )
        }
    }

    fun decide(key: String, save: Boolean) {
        if (state.value.current?.key != key) return
        if (save) save() else dismiss()
    }

    fun save() = decide(DiscoveryDecision.Saved)

    fun dismiss() = decide(DiscoveryDecision.Dismissed)

    fun undo() {
        if (undoPending) return
        val step = state.value.deck.history.lastOrNull() ?: return
        if (step.decision != DiscoveryDecision.Saved || step.playlistId.isBlank()) {
            applyUndo(step)
            return
        }
        undoPending = true
        val trackId = step.savedTrackId.ifBlank { step.card.track.id }
        diskWork.trySend {
            val removed = runCatching { libraryStore.removeFromPlaylist(step.playlistId, trackId) }.isSuccess
            scope.launch {
                undoPending = false
                if (removed) applyUndo(step) else notify(DiscoveryNoticeKind.SaveFailed)
            }
        }
    }

    private fun applyUndo(step: DiscoveryStep) {
        rememberInteractions(interactions.reverted(step))
        state.update { current ->
            if (current.deck.history.lastOrNull() != step) current
            else current.deck.undo()?.let { (restored, _) -> current.copy(deck = restored) } ?: current
        }
        onCardChanged()
    }

    fun togglePreview() {
        val card = state.value.current ?: return
        if (state.value.previewStatusFor(card) != DiscoveryPreviewStatus.Idle) {
            previewArmed = false
            stopPreview()
        } else {
            previewArmed = true
            startPreview(card)
        }
    }

    fun playFull() {
        val current = state.value
        val card = current.current ?: return
        previewArmed = false
        stopPreview()
        mainPausedByPreview = false
        playTracks((listOf(card) + current.upcoming).map { it.track.toDesktopTrack() }, 0)
    }

    fun close() {
        sessionActive = false
        previewArmed = false
        stopPreview()
        if (mainPausedByPreview) {
            mainPausedByPreview = false
            resumeMain()
        }
        playerWork.trySend {
            previewPlayer?.let { player -> runCatching { player.close() } }
            previewPlayer = null
        }
    }

    fun consumeNotice(id: Long) {
        state.update { if (it.notice?.id == id) it.copy(notice = null) else it }
    }

    fun onMainPlaybackStarted() {
        mainPausedByPreview = false
        previewArmed = false
        stopPreview()
    }

    private fun decide(decision: DiscoveryDecision) {
        if (undoPending) return
        val card = state.value.current ?: return
        val saving = decision == DiscoveryDecision.Saved
        val week = DiscoveryWeek.of(today())
        state.update { it.copy(deck = it.deck.decide(decision, if (saving) week.id else "", if (saving) card.track.id else "")) }
        rememberInteractions(interactions.recorded(card, decision, clock()))
        if (saving) {
            val name = weeklyPlaylistName(week)
            diskWork.trySend {
                val added = runCatching {
                    libraryStore.ensurePlaylist(week.id, name)
                    libraryStore.addToPlaylist(week.id, listOf(card.track.toDesktopTrack().asLibraryEntry()))
                }.isSuccess
                if (added) {
                    notify(DiscoveryNoticeKind.Saved)
                } else {
                    rememberInteractions(interactions.reverted(DiscoveryStep(card, decision)))
                    state.update { current ->
                        current.copy(deck = current.deck.copy(history = current.deck.history.map { step ->
                            if (step.card.key == card.key && step.decision == DiscoveryDecision.Saved) step.copy(playlistId = "") else step
                        }))
                    }
                    notify(DiscoveryNoticeKind.SaveFailed)
                }
            }
        }
        onCardChanged()
    }

    private fun onCardChanged() {
        val current = state.value
        val next = current.current
        when {
            next == null -> stopPreview()
            previewArmed && sessionActive -> startPreview(next)
            current.previewKey != next.key -> stopPreview()
        }
        if (current.deck.remaining <= REFILL_THRESHOLD) loadMore()
    }

    private fun load(keepVisible: Boolean) {
        loadJob?.cancel()
        moreJob?.cancel()
        val code = languageCode()
        if (!keepVisible || state.value.current == null) stopPreview()
        state.update { current ->
            if (keepVisible && current.current != null) current.copy(refreshing = true)
            else current.copy(status = DiscoveryFeedStatus.Loading, deck = DiscoveryDeck(), refreshing = false)
        }
        loadJob = scope.launch {
            try {
                val request = state.value.request
                val result = withContext(io) {
                    engine.build(discoveryProfile(libraryStore.current, code), interactions.withSaved(savedKeys()), FEED_SIZE, dayRotation(), request)
                }
                loadedLanguage = code
                loadedAtMs = clock()
                val saved = savedKeys()
                val cards = result.cards.filterNot { interactions.seen(it.key) || it.key in saved }
                state.update { current ->
                    when {
                        cards.isNotEmpty() -> current.copy(status = DiscoveryFeedStatus.Ready, deck = DiscoveryDeck(cards), refreshing = false)
                        keepVisible && current.current != null -> current.copy(refreshing = false)
                        result.allSourcesFailed -> current.copy(status = DiscoveryFeedStatus.Error, deck = DiscoveryDeck(), refreshing = false)
                        else -> current.copy(status = DiscoveryFeedStatus.Empty, deck = DiscoveryDeck(), refreshing = false)
                    }
                }
                onCardChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                state.update { current ->
                    if (keepVisible && current.current != null) current.copy(refreshing = false)
                    else current.copy(status = DiscoveryFeedStatus.Error, refreshing = false)
                }
            }
        }
    }

    private fun loadMore() {
        if (moreJob?.isActive == true || loadJob?.isActive == true) return
        moreJob = scope.launch {
            val known = state.value.deck.cards.associate { it.key to 0L }
            val request = state.value.request
            val code = languageCode()
            val result = quietly {
                withContext(io) {
                    val seen = interactions.withSaved(savedKeys())
                    engine.build(discoveryProfile(libraryStore.current, code), seen.copy(dismissed = seen.dismissed + known), FEED_SIZE, dayRotation() + 1, request)
                }
            } ?: return@launch
            if (result.cards.isNotEmpty()) {
                state.update { it.copy(deck = it.deck.appended(result.cards), status = DiscoveryFeedStatus.Ready) }
            } else if (state.value.current == null && state.value.status == DiscoveryFeedStatus.Ready) {
                state.update { it.copy(status = DiscoveryFeedStatus.Empty) }
            }
        }
    }

    private fun startPreview(card: DiscoveryCard) {
        previewJob?.cancel()
        if (state.value.previewStatus != DiscoveryPreviewStatus.Idle) stopPlayer()
        if (pauseMain()) mainPausedByPreview = true
        state.update { it.copy(previewKey = card.key, previewStatus = DiscoveryPreviewStatus.Loading) }
        val track = card.track.toDesktopTrack()
        previewJob = scope.launch {
            try {
                val url = withContext(io) { previewUrl(track) }
                check(url.isNotBlank())
                val player = onPlayer { previewPlayer ?: playerFactory().also { previewPlayer = it } }
                val started = coroutineScope {
                    val outcome = async(start = CoroutineStart.UNDISPATCHED) {
                        withTimeoutOrNull(PREVIEW_START_TIMEOUT_MS) {
                            player.events.first { it is PlayerEvent.Playing || it is PlayerEvent.Failed }
                        }
                    }
                    onPlayer { player.play(url, discoveryPreviewStartMs(track.durationMs)) }
                    outcome.await()
                }
                check(started is PlayerEvent.Playing)
                state.update { if (it.previewKey == card.key) it.copy(previewStatus = DiscoveryPreviewStatus.Playing) else it }
                delay(PREVIEW_MS)
                finishPreview(card.key)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                finishPreview(card.key)
                notify(DiscoveryNoticeKind.PreviewUnavailable)
            }
        }
    }

    private fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        if (state.value.previewStatus == DiscoveryPreviewStatus.Idle) return
        stopPlayer()
        state.update { it.copy(previewKey = "", previewStatus = DiscoveryPreviewStatus.Idle) }
    }

    private fun finishPreview(key: String) {
        var stopped = false
        state.update {
            stopped = it.previewKey == key
            if (stopped) it.copy(previewKey = "", previewStatus = DiscoveryPreviewStatus.Idle) else it
        }
        if (stopped) stopPlayer()
    }

    private fun stopPlayer() {
        playerWork.trySend { previewPlayer?.let { player -> runCatching { player.stop() } } }
    }

    private suspend fun <T> onPlayer(block: () -> T): T {
        val result = CompletableDeferred<T>()
        playerWork.send { result.completeWith(runCatching(block)) }
        return result.await()
    }

    private fun serialQueue(): Channel<suspend () -> Unit> = Channel<suspend () -> Unit>(Channel.UNLIMITED).also { queue ->
        scope.launch(io) { for (task in queue) task() }
    }

    private fun rememberInteractions(next: DiscoveryInteractions) {
        interactions = next
        val encoded = DiscoveryInteractionCodec.encode(next)
        diskWork.trySend { runCatching { interactionStore.write(encoded) } }
    }

    private fun savedKeys(): Set<String> =
        libraryStore.current.playlists.firstOrNull { it.id == weeklyPlaylistId }?.tracks.orEmpty()
            .mapTo(HashSet()) { discoveryTrackKey(it.toDiscoveryTrack()) }

    private fun DiscoveryInteractions.withSaved(keys: Set<String>): DiscoveryInteractions =
        if (keys.isEmpty()) this else copy(saved = keys.associateWith { 0L } + saved)

    private fun notify(kind: DiscoveryNoticeKind) {
        val id = noticeIds.incrementAndGet()
        state.update { it.copy(notice = DiscoveryNotice(id, kind)) }
    }

    private fun languageCode(): String = LevyraLanguageCatalog.normalize(language())

    private fun dayRotation(): Long = today().toEpochDay() * 7L + rotation

    private fun weeklyPlaylistName(week: DiscoveryWeek): String {
        val code = languageCode()
        val date = runCatching {
            week.monday.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(code)))
        }.getOrDefault(week.monday.toString())
        return "${com.luc4n3x.levyra.ui.i18n.discoveryCopy(code).weeklyPlaylist} · $date"
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val FEED_SIZE = 30
        const val REFILL_THRESHOLD = 5
        const val FEED_TTL_MS = 6L * 60L * 60L * 1000L
        const val PREVIEW_START_TIMEOUT_MS = 12_000L
    }
}

private const val PREVIEW_MS = 30_000L
private const val SHORT_TRACK_MS = 40_000L
private const val PLAYLIST_SIGNAL_LIMIT = 300

internal fun legacyDiscoveryInteractions(keys: List<String>, nowMs: Long): DiscoveryInteractions =
    DiscoveryInteractions(
        dismissed = keys.mapIndexedNotNull { index, key ->
            val title = playbackTitleKey(key.substringBeforeLast('|'))
            val artist = discoveryPrimaryArtistKey(key.substringAfterLast('|'))
            if (title.isBlank() || artist.isBlank() || '|' !in key) null else "$title|$artist" to nowMs - (keys.size - index)
        }.toMap()
    ).bounded()
