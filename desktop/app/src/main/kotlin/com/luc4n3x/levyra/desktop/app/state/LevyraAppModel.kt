@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.app.DesktopDiagnostics
import com.luc4n3x.levyra.desktop.core.storage.ContentFilterStore
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.desktop.core.account.BrowserCookieImport
import com.luc4n3x.levyra.desktop.core.account.DesktopPlaylistSync
import com.luc4n3x.levyra.desktop.core.account.DesktopYoutubeMusicAccounts
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRuntime
import com.luc4n3x.levyra.desktop.core.model.ArtistDetail
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.ui.i18n.discoveryCopy
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Destination {
    HOME,
    DISCOVER,
    SEARCH,
    COLLECTION,
    LIBRARY,
    LOCAL_MUSIC,
    PLAYLIST,
    SETTINGS,
    NOW_PLAYING,
    MOODS,
    PODCAST,
    RADIO,
    CURATED,
    FOR_YOU
}

class LevyraAppModel internal constructor(
    private val scope: CoroutineScope,
    val paths: AppPaths,
    private val settingsStore: SettingsStore,
    val libraryStore: LibraryStore,
    val spotifyLibrary: com.luc4n3x.levyra.data.playlistimport.PlaylistImportBatch,
    val catalogController: CatalogController,
    val discoverController: DiscoverController,
    val soundtrackController: SoundtrackController,
    val moodsController: MoodsController,
    val homeFeedController: HomeFeedController,
    internal val radioController: RadioController,
    val exploreController: ExploreController,
    val podcastController: PodcastController,
    val lyricsController: LyricsController,
    val playbackController: PlaybackController,
    val downloadController: OfflineDownloadController,
    val audioVersionController: AudioVersionController,
    val localMusicController: LocalMusicController,
    val discoveryDeckController: DiscoveryDeckController,
    val youtubeMusicAccounts: DesktopYoutubeMusicAccounts,
    val browserCookieImport: BrowserCookieImport,
    val playlistSync: DesktopPlaylistSync,
    val relayController: RelayController,
    val donationGoal: com.luc4n3x.levyra.data.donation.DonationGoalRepository,
    val contentFilterStore: ContentFilterStore
) {
    private val destinationState = DestinationTrail()
    private val queueVisibleState = MutableStateFlow(false)
    private val openPlaylistState = MutableStateFlow("")
    private val noticeFlow = MutableSharedFlow<String>(extraBufferCapacity = 16)

    val destination: StateFlow<Destination> = destinationState.flow
    val queueVisible: StateFlow<Boolean> = queueVisibleState.asStateFlow()
    val openPlaylistId: StateFlow<String> = openPlaylistState.asStateFlow()
    val notices: SharedFlow<String> = noticeFlow.asSharedFlow()

    val settings: StateFlow<DesktopSettings> = settingsStore.settings
    val library: StateFlow<LibraryData> = libraryStore.library

    init {
        scope.launch {
            settingsStore.settings.collect { value ->
                if (value.onboardingCompleted) {
                    ExtractorRuntime.ensureInitialized(value.language, value.contentCountry)
                    discoverController.load(value.effectiveChartCountry, value.contentCountry)
                    soundtrackController.load(value.language.tag)
                    homeFeedController.load(value.contentCountry, value.language.tag)
                }
            }
        }
        scope.launch {
            libraryStore.library
                .map { library -> library.favorites.size to library.history.firstOrNull()?.track?.id }
                .distinctUntilChanged()
                .debounce(DAILY_SEED_DEBOUNCE_MS)
                .collect {
                    val value = settingsStore.settings.value
                    if (value.onboardingCompleted) homeFeedController.load(value.contentCountry, value.language.tag)
                }
        }
        scope.launch {
            playbackController.messages.collect { message -> noticeFlow.tryEmit(message) }
        }
        scope.launch {
            audioVersionController.saveFailures.collect { noticeFlow.tryEmit(discoveryCopy(settingsStore.current.language.tag).saveFailed) }
        }
        scope.launch {
            playbackController.state.map { it.isPlaying }.distinctUntilChanged().collect { playing ->
                if (playing) discoveryDeckController.onMainPlaybackStarted()
            }
        }
    }

    fun navigate(destination: Destination) {
        if (destinationState.value == destination) return
        if (destinationState.value == Destination.FOR_YOU) discoveryDeckController.close()
        if (destinationState.value == Destination.COLLECTION) {
            catalogController.clearCollectionHistory()
        }
        com.luc4n3x.levyra.desktop.app.DesktopCrashHandler.record("screen ${destinationState.value} -> $destination")
        destinationState.navigate(destination)
    }

    fun back() {
        if (destinationState.value == Destination.COLLECTION) {
            if (catalogController.back()) {
                return
            }
        }
        if (destinationState.value == Destination.FOR_YOU) discoveryDeckController.close()
        com.luc4n3x.levyra.desktop.app.DesktopCrashHandler.record("back ${destinationState.value} -> ${destinationState.previous}")
        val leaving = destinationState.value
        destinationState.back()
        if (leaving == Destination.COLLECTION && destinationState.value == Destination.NOW_PLAYING) {
            catalogController.unparkCollection()
        }
    }

    private fun keepCollectionForReturn() {
        when (destinationState.value) {
            Destination.COLLECTION -> catalogController.pushCollectionHistory()
            Destination.NOW_PLAYING -> catalogController.parkCollection()
            else -> catalogController.clearCollectionHistory()
        }
    }

    fun openDiscoveryDeck() {
        navigate(Destination.FOR_YOU)
        discoveryDeckController.openSession()
    }

    fun toggleQueue() {
        queueVisibleState.value = !queueVisibleState.value
    }

    fun closeQueue() {
        queueVisibleState.value = false
    }

    fun openCollection(ref: CollectionRef) {
        keepCollectionForReturn()
        catalogController.openCollection(ref)
        navigate(Destination.COLLECTION)
    }

    fun openTrackList(ref: CollectionRef, tracks: List<Track>) {
        keepCollectionForReturn()
        catalogController.showTracks(ref, tracks)
        navigate(Destination.COLLECTION)
    }

    fun openArtist(artist: CollectionRef) {
        if (artist.url.isBlank()) openArtist(artist.title) else openCollection(artist)
    }

    fun openArtist(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val cached = soundtrackController.artistReferences.value[clean.lowercase()]
        if (cached != null) {
            openCollection(cached)
            return
        }
        keepCollectionForReturn()
        catalogController.openArtist(clean)
        navigate(Destination.COLLECTION)
    }

    fun openCollectionFromUrl(url: String) {
        keepCollectionForReturn()
        catalogController.openCollectionFromUrl(url) { navigate(Destination.COLLECTION) }
    }

    fun toggleFollowArtist(artist: CollectionRef) {
        scope.launch { libraryStore.toggleFollowArtist(artist) }
    }

    fun togglePinnedArtist(artist: CollectionRef) {
        scope.launch { libraryStore.togglePinnedArtist(artist) }
    }

    fun toggleBlockTrack(track: Track) {
        if (!contentFilterStore.isBlocked(track)) playbackController.forgetManualPick(track)
        scope.launch(Dispatchers.IO) { contentFilterStore.toggleBlock(track) }
    }

    fun setTrackAiLabel(track: Track, label: AiTrackLabel?) {
        if (label?.confirmsAi == true) playbackController.forgetManualPick(track)
        scope.launch(Dispatchers.IO) { contentFilterStore.setUserLabel(track, label) }
    }

    fun setHomePlaylistHidden(playlist: CollectionRef, hidden: Boolean): Job =
        scope.launch { libraryStore.setHomePlaylistHidden(playlist, hidden) }

    fun toggleExcludedArtist(artist: CollectionRef) {
        scope.launch { libraryStore.toggleExcludedArtist(artist) }
    }

    fun changeDownloads(change: OfflineDownloadController.() -> Unit) {
        scope.launch(Dispatchers.IO) { downloadController.change() }
    }

    fun downloadArtist(artist: ArtistDetail) {
        downloadController.enqueueAll(artist.tracks) { catalogController.remainingArtistTracks(artist) }
    }

    fun queueArtist(artist: ArtistDetail, start: QueueStart, index: Int = 0) {
        val started = artist.tracks.map { downloadController.playbackTrack(it) }
        playbackController.startQueue(started, start, index) {
            catalogController.remainingArtistTracks(artist).map { downloadController.playbackTrack(it) }
        }
    }

    fun refreshDiscover() {
        if (settingsStore.current.onboardingCompleted) {
            val settings = settingsStore.current
            discoverController.load(settings.effectiveChartCountry, settings.contentCountry, force = true)
        }
    }

    fun openPlaylist(playlistId: String) {
        openPlaylistState.value = playlistId
        navigate(Destination.PLAYLIST)
    }

    fun updateSettings(transform: (DesktopSettings) -> DesktopSettings) {
        settingsStore.update(transform)
    }

    suspend fun updateSettingsInBackground(transform: (DesktopSettings) -> DesktopSettings) {
        try {
            withContext(Dispatchers.IO) { settingsStore.update(transform) }
        } catch (error: IOException) {
            DesktopDiagnostics.background("settings save", error)
            notify(LevyraL10n.app(settingsStore.current.language.tag)["radio_library_values_10"])
        }
    }

    fun toggleFavorite(track: Track) {
        libraryStore.toggleFavorite(track)
    }

    fun notify(message: String) {
        noticeFlow.tryEmit(message)
    }
}

private const val DAILY_SEED_DEBOUNCE_MS = 20_000L
