package com.luc4n3x.levyra.desktop.app.ui

import com.luc4n3x.levyra.desktop.app.ui.components.DesktopContentFilterActions
import com.luc4n3x.levyra.desktop.app.ui.components.LocalContentFilterActions
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.AppInfo
import com.luc4n3x.levyra.desktop.app.state.Destination
import com.luc4n3x.levyra.desktop.app.state.LevyraAppModel
import com.luc4n3x.levyra.desktop.app.state.QueueStart
import com.luc4n3x.levyra.desktop.app.state.PlaybackUiState
import com.luc4n3x.levyra.desktop.app.ui.components.DesktopListEntrance
import com.luc4n3x.levyra.desktop.app.ui.components.LocalDesktopListEntrance
import com.luc4n3x.levyra.desktop.app.ui.components.DownloadActions
import com.luc4n3x.levyra.desktop.app.ui.components.DownloadProgressCapsule
import com.luc4n3x.levyra.desktop.app.ui.components.LocalDownloadActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.navigation.LevyraSidebar
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.screens.LegalTermsScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.AddToPlaylistDialog
import com.luc4n3x.levyra.ui.i18n.LEGAL_TERMS_VERSION
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.ui.i18n.legalTermsRequired
import com.luc4n3x.levyra.desktop.app.ui.i18n.rememberDesktopStrings
import com.luc4n3x.levyra.desktop.app.ui.player.AudioVersionsButton
import com.luc4n3x.levyra.desktop.app.ui.player.RelayButton
import com.luc4n3x.levyra.desktop.app.ui.player.relayNoticeText
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings
import com.luc4n3x.levyra.ui.i18n.rememberLevyraStrings
import com.luc4n3x.levyra.ui.i18n.relayAllow
import com.luc4n3x.levyra.ui.i18n.relayDeny
import com.luc4n3x.levyra.ui.i18n.relayPairingBody
import com.luc4n3x.levyra.ui.i18n.relayPairingCode
import com.luc4n3x.levyra.ui.i18n.relayPairingTitle
import com.luc4n3x.levyra.ui.i18n.relayPlayingOn
import com.luc4n3x.levyra.ui.i18n.relayText
import com.luc4n3x.levyra.desktop.app.ui.player.PlayerBar
import com.luc4n3x.levyra.desktop.app.ui.player.QueuePanel
import com.luc4n3x.levyra.desktop.app.ui.screens.ArtistScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.CollectionScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.CuratedPlaylistsScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.DiscoveryDeckScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.DesktopDonationUpdatePrompt
import com.luc4n3x.levyra.desktop.app.ui.screens.ExploreScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.HomeScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.LibraryScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.LocalMusicScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.MoodsScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.RadioScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.PodcastScreen
import com.luc4n3x.levyra.desktop.core.podcast.PodcastLocale
import com.luc4n3x.levyra.desktop.app.ui.screens.LyricsPanel
import com.luc4n3x.levyra.desktop.app.ui.screens.NowPlayingScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.OnboardingScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.PlaylistScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.sortedPlaylistTracks
import com.luc4n3x.levyra.desktop.app.ui.screens.PlaylistSyncDialog
import com.luc4n3x.levyra.desktop.app.ui.screens.BrowseTile
import com.luc4n3x.levyra.desktop.app.ui.screens.SearchScreen
import com.luc4n3x.levyra.desktop.app.ui.screens.SettingsScreen
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraMotion
import com.luc4n3x.levyra.desktop.app.ui.theme.LevyraTheme
import com.luc4n3x.levyra.desktop.app.ui.theme.LocalAccentColor
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.model.SidebarMode
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.PlaylistTrackSort
import com.luc4n3x.levyra.domain.withPlaylistTrackSort
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.player.VlcNativeLocator
import com.luc4n3x.levyra.desktop.player.PlayerQueue
import java.awt.Desktop
import java.io.File
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext

@Composable
fun LevyraRoot(model: LevyraAppModel, onExit: () -> Unit) {
    val settings by model.settings.collectAsState()
    val localMusic by model.localMusicController.state.collectAsState()
    val audioOutputDevices by model.playbackController.audioOutputDevices.collectAsState()
    val audioOutputDeviceMissing by model.playbackController.audioOutputDeviceMissing.collectAsState()
    val library by model.library.collectAsState()
    val destination by model.destination.collectAsState()
    val queueVisible by model.queueVisible.collectAsState()
    val openPlaylistId by model.openPlaylistId.collectAsState()
    val search by model.catalogController.search.collectAsState()
    val collection by model.catalogController.collection.collectAsState()
    val discover by model.discoverController.discover.collectAsState()
    val soundtrack by model.soundtrackController.soundtrack.collectAsState()
    val artistReferences by model.soundtrackController.artistReferences.collectAsState()
    val artistPortraits = remember(artistReferences) { artistReferences.mapValues { it.value.artworkUrl } }
    val artistListeners by model.catalogController.artistListeners.collectAsState()
    val homeFeed by model.homeFeedController.feed.collectAsState()
    var localSearchResults by remember { mutableStateOf<List<Track>>(emptyList()) }

    LaunchedEffect(localMusic.index, search.query) {
        val query = search.query
        if (query.length < 2) {
            localSearchResults = emptyList()
        } else {
            delay(LOCAL_SEARCH_DEBOUNCE_MS)
            localSearchResults = withContext(Dispatchers.Default) {
                localMusic.index.search(query, limit = LOCAL_SEARCH_PREVIEW_LIMIT)
                    .map { it.toTrack() }
            }
        }
    }

    val chromePlaybackFlow = remember(model) {
        model.relayController.playerState
            .map(PlaybackUiState::withoutTransientUiTicks)
            .distinctUntilChanged()
    }
    val playback by chromePlaybackFlow.collectAsState(
        initial = model.relayController.playerState.value.withoutTransientUiTicks()
    )

    val strings = rememberDesktopStrings(settings.language, settings.displayName) ?: return
    val layoutDirection = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val snackbarState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var pendingFileImport by remember { mutableStateOf<PendingFileImport?>(null) }
    var importAddDuplicates by remember { mutableStateOf(false) }
    var importPlaylistName by remember { mutableStateOf("") }
    var vlcStatus by remember { mutableStateOf("") }

    val relay by model.relayController.state.collectAsState()
    val relayStrings = rememberLevyraStrings(settings.language.tag) ?: return
    val playerVisible = !playback.queue.isEmpty || relay.activeDeviceId != null
    val favoriteIds = remember(library.favorites) {
        library.favorites.mapTo(HashSet<String>()) { it.id }
    }

    val hidePlaylist: (CollectionRef) -> Unit = { playlist ->
        val saved = model.setHomePlaylistHidden(playlist, hidden = true)
        scope.launch {
            saved.join()
            snackbarState.offerHomePlaylistUndo(playlist, settings.language.tag) { model.setHomePlaylistHidden(playlist, hidden = false) }
        }
    }

    LaunchedEffect(model) {
        model.notices.collect { message -> snackbarState.showSnackbar(message) }
    }

    val relayNotice = relay.notice
    LaunchedEffect(relayNotice?.id) {
        if (relayNotice != null) {
            model.relayController.dismissNotice(relayNotice.id)
            snackbarState.showSnackbar(relayNoticeText(relayNotice, relayStrings))
        }
    }

    LaunchedEffect(playback.current?.id, destination) {
        if (destination == Destination.NOW_PLAYING) {
            model.lyricsController.requestFor(playback.current)
        }
    }

    val actions = remember(model, playback.current?.id, favoriteIds) {
        TrackActions(
            currentTrackId = playback.current?.id.orEmpty(),
            isFavorite = { track -> track.id in favoriteIds },
            onPlay = { tracks, index ->
                model.playbackController.playTracks(
                    tracks.map { model.downloadController.playbackTrack(it) },
                    index
                )
            },
            onPlayNext = { track ->
                model.playbackController.enqueueNext(
                    listOf(model.downloadController.playbackTrack(track))
                )
            },
            onEnqueue = { track ->
                model.playbackController.enqueueLast(
                    listOf(model.downloadController.playbackTrack(track))
                )
            },
            onToggleFavorite = { track ->
                model.toggleFavorite(track.asLibraryEntry())
            },
            onAddToPlaylist = { track ->
                pendingPlaylistTrack = track.asLibraryEntry()
            }
        )
    }

    val downloadActions = remember(model) {
        DownloadActions(
            stateFlow = model.downloadController.downloads,
            onDownload = model.downloadController::enqueue,
            onCancel = model.downloadController::cancel,
            onRetry = model.downloadController::retry,
            onDelete = model.downloadController::delete
        )
    }

    val contentFilterActions = remember(model) {
        DesktopContentFilterActions(
            store = model.contentFilterStore,
            onToggleBlock = model::toggleBlockTrack,
            onLabel = model::setTrackAiLabel
        )
    }
    LevyraTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(
            LocalStrings provides strings,
            LocalAccentColor provides MaterialTheme.colorScheme.primary,
            LocalLayoutDirection provides layoutDirection,
            LocalDownloadActions provides downloadActions,
            LocalContentFilterActions provides contentFilterActions,
            LocalDesktopListEntrance provides DesktopListEntrance(
                com.luc4n3x.levyra.domain.ListEntranceStyle.fromStorage(settings.listEntrance),
                settings.listEntranceOnlyFirst
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                if (legalTermsRequired(settings.termsAcceptedVersion)) {
                    LegalTermsScreen(
                        language = settings.language,
                        onAccept = { model.updateSettings { it.copy(termsAcceptedVersion = LEGAL_TERMS_VERSION) } },
                        onDecline = onExit
                    )
                } else if (!settings.onboardingCompleted) {
                    OnboardingScreen(
                        initialSettings = settings,
                        onLanguagePreview = { language ->
                            model.updateSettings { it.copy(language = language) }
                        },
                        onThemePreview = { mode -> model.updateSettings { it.copy(themeMode = mode) } },
                        onProgress = model::updateSettingsInBackground,
                        onComplete = { displayName, language, tastes, country ->
                            model.updateSettings {
                                it.copy(
                                    displayName = displayName,
                                    language = language,
                                    selectedTasteIds = tastes,
                                    contentCountry = country,
                                    onboardingCompleted = true,
                                    onboardingStep = "",
                                    donationPromptVersion = AppInfo.version()
                                )
                            }
                            model.navigate(Destination.HOME)
                        }
                    )
                } else {
                    DesktopDonationUpdatePrompt(
                        languageTag = strings.languageCode,
                        repository = model.donationGoal,
                        seenVersion = settings.donationPromptVersion,
                        newYearSeen = settings.newYearDonationSeen,
                        animated = settings.animationsEnabled,
                        onSeen = { version, newYearAnswered ->
                            model.updateSettings {
                                it.copy(
                                    donationPromptVersion = version,
                                    newYearDonationSeen = it.newYearDonationSeen || newYearAnswered
                                )
                            }
                        }
                    )
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        val compactNavigation = when (settings.sidebarMode) {
                            SidebarMode.COMPACT -> true
                            SidebarMode.EXPANDED -> false
                            SidebarMode.FOLLOW_WINDOW -> maxWidth < SidebarExpandedFrom
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                LevyraSidebar(
                                    destination = destination,
                                    hasActiveTrack = playback.current != null,
                                    isPlaying = playback.isPlaying,
                                    onNavigate = model::navigate,
                                    compact = compactNavigation,
                                    onToggleCompact = {
                                        val mode = if (compactNavigation) SidebarMode.EXPANDED else SidebarMode.COMPACT
                                        scope.launch { model.updateSettingsInBackground { it.copy(sidebarMode = mode) } }
                                    },
                                    favoritesLabel = strings.homeFavorites,
                                    favoritesCount = library.favorites.size,
                                    playlists = library.playlists,
                                    openPlaylistId = openPlaylistId.takeIf { destination == Destination.PLAYLIST },
                                    onOpenPlaylist = model::openPlaylist
                                )

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(end = LayerGap, bottom = LayerGap),
                                    shape = ContentLayerShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        val discoveryDeck by model.discoveryDeckController.deck.collectAsState()
                                        LaunchedEffect(destination, settings.language) {
                                            if (destination == Destination.HOME) {
                                                model.discoveryDeckController.warm()
                                                model.homeFeedController.refreshEditorialPicks()
                                            }
                                        }
                                        AnimatedContent(
                                            targetState = destination,
                                            modifier = Modifier.fillMaxSize(),
                                            transitionSpec = {
                                                when {
                                                    targetState == Destination.NOW_PLAYING -> LevyraMotion.sheetRise()
                                                    initialState == Destination.NOW_PLAYING -> LevyraMotion.sheetFall()
                                                    targetState in PushDestinations -> LevyraMotion.push(forward = true, rtl = layoutDirection == LayoutDirection.Rtl)
                                                    initialState in PushDestinations -> LevyraMotion.push(forward = false, rtl = layoutDirection == LayoutDirection.Rtl)
                                                    else -> LevyraMotion.destinationSwap()
                                                }
                                            },
                                            label = "desktop-destination"
                                        ) { shown ->
                                            when (shown) {
                                                Destination.HOME -> HomeScreen(
                                                    library = library,
                                                    blockedTracks = model.contentFilterStore.rules.collectAsState().value.blockedTrackKeys,
                                                    discover = discover,
                                                    soundtrack = soundtrack,
                                                    artistPortraits = artistPortraits,
                                                    artistListeners = artistListeners,
                                                    onRequestListeners = model.catalogController::requestArtistListeners,
                                                    feed = homeFeed,
                                                    onOpenCollection = model::openCollection,
                                                    onHidePlaylist = hidePlaylist,
                                                    onOpenTracks = model::openTrackList,
                                                    currentTrack = playback.current,
                                                    isPlaying = playback.isPlaying,
                                                    displayName = settings.displayName,
                                                    onTogglePlayback = model.playbackController::togglePlayPause,
                                                    actions = actions,
                                                    onRequestPortraits = model.soundtrackController::requestPortraits,
                                                    onOpenArtist = model::openArtist,
                                                    onOpenDiscover = { model.navigate(Destination.DISCOVER) },
                                                    onOpenMoods = {
                                                        model.moodsController.close()
                                                        model.navigate(Destination.MOODS)
                                                    },
                                                    onOpenCuratedAll = { model.navigate(Destination.CURATED) },
                                                    onOpenPodcast = { model.navigate(Destination.PODCAST) },
                                                    onOpenNewReleases = {
                                                        model.catalogController.clearSearch()
                                                        model.catalogController.setFilter(SearchFilter.ALBUMS)
                                                        model.catalogController.onQueryChange(strings.homeNewReleasesQuery)
                                                        model.catalogController.submit(strings.homeNewReleasesQuery)
                                                        model.navigate(Destination.SEARCH)
                                                    },
                                                    discoveryDeck = discoveryDeck,
                                                    onOpenForYou = model::openDiscoveryDeck
                                                )

                                                Destination.FOR_YOU -> {
                                                    val deck by model.discoveryDeckController.deck.collectAsState()
                                                    val weeklyId = model.discoveryDeckController.weeklyPlaylistId
                                                    DiscoveryDeckScreen(
                                                        deck = deck,
                                                        savedThisWeek = library.playlists.firstOrNull { it.id == weeklyId }?.tracks?.size ?: 0,
                                                        onBack = model::back,
                                                        onSwipe = model.discoveryDeckController::decide,
                                                        onUndo = model.discoveryDeckController::undo,
                                                        onTogglePreview = model.discoveryDeckController::togglePreview,
                                                        onPlayFull = model.discoveryDeckController::playFull,
                                                        onOpenSaved = { model.openPlaylist(weeklyId) },
                                                        onRefresh = model.discoveryDeckController::refresh,
                                                        onRetry = model.discoveryDeckController::retry,
                                                        onLevel = model.discoveryDeckController::setLevel,
                                                        onLens = model.discoveryDeckController::setLens,
                                                        onLoadScenes = model.discoveryDeckController::requestScenes,
                                                        onConsumeNotice = model.discoveryDeckController::consumeNotice
                                                    )
                                                }

                                                Destination.CURATED -> {
                                                    val curatedPage by model.homeFeedController.curatedPage.collectAsState()
                                                    LaunchedEffect(settings.language, settings.contentCountry) {
                                                        model.homeFeedController.loadCuratedCollections(settings.language.tag, settings.contentCountry)
                                                    }
                                                    CuratedPlaylistsScreen(
                                                        shelves = homeFeed.curatedShelves,
                                                        page = curatedPage,
                                                        hiddenIds = remember(library.hiddenHomePlaylists) { library.hiddenHomePlaylists.mapTo(HashSet()) { it.id } },
                                                        onSelectCategory = model.homeFeedController::selectCuratedCategory,
                                                        onOpen = model::openCollection,
                                                        onHide = hidePlaylist,
                                                        onBack = model::back
                                                    )
                                                }

                                                Destination.RADIO -> RadioHost(model, settings.contentCountry, playback.current?.id)

                                                Destination.MOODS -> MoodsHost(model, settings.contentCountry, discover, strings.homeNewReleasesQuery)

                                                Destination.PODCAST -> PodcastScreen(
                                                    controller = model.podcastController,
                                                    locale = PodcastLocale(hl = settings.language.tag, gl = settings.contentCountry),
                                                    currentTrackId = playback.current?.id,
                                                    isPlaying = playback.isPlaying,
                                                    onBack = model::back
                                                )

                                                Destination.DISCOVER -> ExploreHost(model, settings.contentCountry, actions)

                                                Destination.SEARCH -> {
                                                    val moods by model.moodsController.moods.collectAsState()
                                                    LaunchedEffect(strings.languageCode, settings.contentCountry) {
                                                        model.moodsController.load(strings.languageCode, settings.contentCountry, false)
                                                    }
                                                    val moodTiles = remember(moods.categories, moods.artwork) {
                                                        moods.categories.map { BrowseTile(it.params, it.title, moods.artwork[it.params].orEmpty(), it) }
                                                    }
                                                    SearchScreen(
                                                        state = search,
                                                        recentSearches = library.recentSearches,
                                                        contentCountry = settings.contentCountry,
                                                        actions = actions,
                                                        onQueryChange = model.catalogController::onQueryChange,
                                                        onSubmit = model.catalogController::submit,
                                                        onFilterChange = model.catalogController::setFilter,
                                                        onLoadMore = model.catalogController::loadMoreSearch,
                                                        onOpenCollection = model::openCollection,
                                                        onClearRecent = model.libraryStore::clearRecentSearches,
                                                        localResults = localSearchResults,
                                                        artistPortraits = artistPortraits,
                                                        onRequestPortraits = model.soundtrackController::requestPortraits,
                                                        onOpenArtist = model::openArtist,
                                                        artistListeners = artistListeners,
                                                        onRequestListeners = model.catalogController::requestArtistListeners,
                                                        moodTiles = moodTiles,
                                                        onRequestMoodArtwork = model.moodsController::requestArtwork,
                                                        onOpenMoodTile = { tile ->
                                                            tile.category?.let { category ->
                                                                model.moodsController.open(category)
                                                                model.navigate(Destination.MOODS)
                                                            }
                                                        }
                                                    )
                                                }

                                                Destination.COLLECTION -> {
                                                    val activeId = collection.ref?.id
                                                    androidx.compose.runtime.key(activeId) {
                                                        if (collection.ref?.kind == CollectionKind.ARTIST) {
                                                            ArtistScreen(
                                                                state = collection,
                                                                library = library,
                                                                contentCountry = settings.contentCountry,
                                                                vlcDirectory = settings.vlcDirectory,
                                                                motionEnabled = playback.current?.musicVideo != true,
                                                                actions = actions,
                                                                onBack = model::back,
                                                                onPlay = { artist, index -> model.queueArtist(artist, QueueStart.PLAY, index) },
                                                                onShuffle = { artist -> model.queueArtist(artist, QueueStart.SHUFFLE, artist.tracks.indices.random()) },
                                                                onEnqueue = { artist -> model.queueArtist(artist, QueueStart.ENQUEUE) },
                                                                onDownload = model::downloadArtist,
                                                                onToggleFollow = model::toggleFollowArtist,
                                                                onTogglePin = model::togglePinnedArtist,
                                                                onToggleExclude = model::toggleExcludedArtist,
                                                                onOpen = model::openCollection
                                                            )
                                                        } else {
                                                            CollectionScreen(
                                                                state = collection,
                                                                actions = actions,
                                                                onBack = model::back,
                                                                onLoadMore = model.catalogController::loadMoreCollection,
                                                                onPlayAll = { actions.onPlay(collection.page.tracks, 0) },
                                                                onShuffleAll = {
                                                                    model.playbackController.playShuffled(
                                                                        collection.page.tracks.map {
                                                                            model.downloadController.playbackTrack(it)
                                                                        }
                                                                    )
                                                                },
                                                                onEnqueueAll = {
                                                                    model.playbackController.enqueueLast(
                                                                        collection.page.tracks.map {
                                                                            model.downloadController.playbackTrack(it)
                                                                        }
                                                                    )
                                                                },
                                                                onDownloadAll = { model.catalogController.loadAllCollectionTracks { model.downloadController.enqueueAll(it) } },
                                                                onOpenCollection = model::openCollection
                                                            )
                                                        }
                                                    }
                                                }

                                                Destination.LIBRARY -> LibraryHost(
                                                    model = model,
                                                    library = library,
                                                    actions = actions,
                                                    onImportPlaylistFile = {
                                                        scope.launch {
                                                            val selected = choosePlaylistFile(save = false, suggestedName = "")
                                                            if (selected.isBlank()) return@launch
                                                            val file = Path.of(selected)
                                                            val (tracks, result) = model.localMusicController.readPlaylistFile(file)
                                                            if (tracks.isEmpty()) {
                                                                model.notify(strings.searchNoResults)
                                                                return@launch
                                                            }
                                                            importPlaylistName = ""
                                                            importAddDuplicates = false
                                                            pendingFileImport = PendingFileImport(
                                                                tracks = tracks,
                                                                suggestedName = file.fileName.toString().substringBeforeLast('.'),
                                                                skipped = result.skipped
                                                            )
                                                        }
                                                    }
                                                )

                                                Destination.LOCAL_MUSIC -> LocalMusicScreen(
                                                    state = localMusic,
                                                    actions = actions,
                                                    onAddFolder = {
                                                        scope.launch {
                                                            val selected = chooseDirectory()
                                                            if (selected.isNotBlank()) {
                                                                model.localMusicController.addFolder(selected)
                                                            }
                                                        }
                                                    },
                                                    onRemoveFolder = model.localMusicController::removeFolder,
                                                    onRescan = model.localMusicController::rescan,
                                                    onForgetMissing = model.localMusicController::forgetUnavailable
                                                )

                                                Destination.PLAYLIST -> {
                                                    val playlist = library.playlists.firstOrNull { it.id == openPlaylistId }
                                                    val syncLink = library.playlistSyncs.firstOrNull { it.playlistId == openPlaylistId }
                                                    val syncingPlaylists by model.playlistSync.syncing.collectAsState()
                                                    val youtubeMusicSignedIn by model.youtubeMusicAccounts.accounts.collectAsState()
                                                    var syncDialogOpen by remember(openPlaylistId) { mutableStateOf(false) }
                                                    val playlistSort = PlaylistTrackSort.fromStorage(settings.playlistTrackSorts[openPlaylistId])
                                                    if (syncDialogOpen && playlist != null) {
                                                        PlaylistSyncDialog(
                                                            sync = model.playlistSync,
                                                            playlist = playlist,
                                                            link = syncLink,
                                                            syncing = playlist.id in syncingPlaylists,
                                                            accountName = youtubeMusicSignedIn.firstOrNull { it.active }?.name,
                                                            languageCode = strings.languageCode,
                                                            onSignIn = {
                                                                syncDialogOpen = false
                                                                model.navigate(Destination.SETTINGS)
                                                            },
                                                            onDismiss = { syncDialogOpen = false }
                                                        )
                                                    }
                                                    PlaylistScreen(
                                                        playlist = playlist,
                                                        actions = actions,
                                                        onBack = model::back,
                                                        onPlayAll = {
                                                            playlist?.let { actions.onPlay(sortedPlaylistTracks(it.tracks, playlistSort), 0) }
                                                        },
                                                        onShuffleAll = {
                                                            playlist?.let {
                                                                model.playbackController.playShuffled(
                                                                    it.tracks.map { track ->
                                                                        model.downloadController.playbackTrack(track)
                                                                    }
                                                                )
                                                            }
                                                        },
                                                        onRename = { name ->
                                                            playlist?.let { model.libraryStore.renamePlaylist(it.id, name) }
                                                        },
                                                        onDelete = {
                                                            playlist?.let { model.libraryStore.deletePlaylist(it.id) }
                                                            model.navigate(Destination.LIBRARY)
                                                        },
                                                        onRemoveTrack = { trackId, occurrence ->
                                                            playlist?.let {
                                                                model.libraryStore.removeFromPlaylist(it.id, trackId, occurrence)
                                                            }
                                                        },
                                                        onDownloadAll = { playlist?.let { model.downloadController.enqueueAll(it.tracks) } },
                                                        onExport = {
                                                            val target = playlist ?: return@PlaylistScreen
                                                            scope.launch {
                                                                val selected = choosePlaylistFile(
                                                                    save = true,
                                                                    suggestedName = target.name,
                                                                    overwriteTitle = strings.playlistOverwriteTitle,
                                                                    overwriteMessage = strings::formatPlaylistOverwriteConfirm
                                                                )
                                                                if (selected.isBlank()) return@launch
                                                                val written = model.localMusicController
                                                                    .writePlaylistFile(
                                                                        Path.of(selected),
                                                                        target.name,
                                                                        target.tracks
                                                                    )
                                                                model.notify(
                                                                    if (written) {
                                                                        strings.playlistExportSuccess
                                                                    } else {
                                                                        strings.playlistExportFailed
                                                                    }
                                                                )
                                                            }
                                                        },
                                                        syncLink = syncLink,
                                                        syncing = playlist?.id in syncingPlaylists,
                                                        onOpenSync = { syncDialogOpen = true },
                                                        sort = playlistSort,
                                                        onSort = { sort ->
                                                            playlist?.let { target ->
                                                                model.updateSettings {
                                                                    it.copy(
                                                                        playlistTrackSorts = it.playlistTrackSorts
                                                                            .withPlaylistTrackSort(target.id, sort.storageValue)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    )
                                                }

                                                Destination.NOW_PLAYING -> NowPlayingHost(
                                                    model = model,
                                                    actions = actions
                                                )

                                                Destination.SETTINGS -> SettingsScreen(
                                                    spotifyLibrary = { DesktopSpotifyLibraryButton(model) },
                                                    relayController = model.relayController,
                                                    donationGoal = model.donationGoal,
                                                    contentFilter = model.contentFilterStore,
                                                    hiddenHomePlaylists = library.hiddenHomePlaylists,
                                                    onShowHomePlaylist = { model.setHomePlaylistHidden(it, hidden = false) },
                                                    settings = settings,
                                                    dataDirectory = model.paths.root.toString(),
                                                    vlcStatus = vlcStatus,
                                                    appVersion = AppInfo.version(),
                                                    audioOutputDevices = audioOutputDevices,
                                                    audioOutputDeviceMissing = audioOutputDeviceMissing,
                                                    onUpdate = model::updateSettings,
                                                    onBrowseVlc = {
                                                        scope.launch {
                                                            val selected = chooseDirectory()
                                                            if (selected.isNotBlank()) {
                                                                model.updateSettings { it.copy(vlcDirectory = selected) }
                                                            }
                                                        }
                                                    },
                                                    onVerifyVlc = {
                                                        scope.launch {
                                                            vlcStatus = verifyVlc(
                                                                settings.vlcDirectory,
                                                                strings.settingsVlcDetected,
                                                                strings.settingsVlcMissing
                                                            )
                                                        }
                                                    },
                                                    onOpenDataFolder = {
                                                        scope.launch {
                                                            openDirectory(model.paths.root.toString())
                                                        }
                                                    },
                                                    onRefreshAudioOutputDevices = { createEngine ->
                                                        model.playbackController.refreshAudioOutputDevices(createEngine)
                                                    },
                                                    youtubeMusicAccounts = model.youtubeMusicAccounts,
                                                    browserCookieImport = model.browserCookieImport,
                                                    playlistSync = model.playlistSync,
                                                    onImportPhoneBackup = {
                                                        scope.launch {
                                                            val selected = chooseBackupFile()
                                                            if (selected.isBlank()) return@launch
                                                            val restore = com.luc4n3x.levyra.ui.i18n.LevyraStrings.forCode(strings.languageCode).restoreBackup
                                                            val outcome = withContext(Dispatchers.IO) {
                                                                runCatching {
                                                                    val phone = java.nio.file.Files.newInputStream(Path.of(selected)).use {
                                                                        com.luc4n3x.levyra.desktop.core.storage.PhoneLibraryImport.read(it)
                                                                    }
                                                                    model.libraryStore.importPhoneLibrary(phone)
                                                                }
                                                            }
                                                            model.notify(
                                                                outcome.fold(
                                                                    { result -> "$restore · ${result.favorites} ${strings.homeFavorites} · ${result.playlists} ${strings.homePlaylists}" },
                                                                    { "$restore · ${strings.searchNoResults}" }
                                                                )
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (queueVisible) {
                                    QueuePanelHost(
                                        model = model,
                                        queue = playback.queue,
                                        modifier = Modifier.padding(end = LayerGap, bottom = LayerGap)
                                    )
                                }
                            }

                            if (playerVisible) {
                                PlayerBarHost(
                                    model = model,
                                    library = library,
                                    queueVisible = queueVisible,
                                    destination = destination
                                )
                            }
                        }

                        val activeDownloads by model.downloadController.downloads.collectAsState()
                        DownloadProgressCapsule(
                            downloads = activeDownloads,
                            bottomPadding = if (playerVisible) 104.dp else 18.dp,
                            onOpenDownloads = { model.navigate(Destination.LIBRARY) }
                        )

                        SnackbarHost(
                            hostState = snackbarState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (playerVisible) 104.dp else 18.dp)
                        )

                        val pairing = relay.incomingPairing
                        if (pairing != null) {
                            AlertDialog(
                                onDismissRequest = {},
                                title = { Text(relayText(relayStrings.relayPairingTitle, device = pairing.peer.name)) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(relayText(relayStrings.relayPairingBody, device = pairing.peer.name))
                                        Text(relayStrings.relayPairingCode, style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            pairing.code.chunked(3).joinToString(" "),
                                            style = MaterialTheme.typography.displaySmall
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(onClick = { model.relayController.decidePairing(pairing.requestId, approved = true) }) {
                                        Text(relayStrings.relayAllow)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { model.relayController.decidePairing(pairing.requestId, approved = false) }) {
                                        Text(relayStrings.relayDeny)
                                    }
                                }
                            )
                        }

                        val pending = pendingPlaylistTrack
                        if (pending != null) {
                            AddToPlaylistDialog(
                                track = pending,
                                playlists = library.playlists,
                                onAdd = { playlistId -> model.libraryStore.addToPlaylist(playlistId, listOf(pending)) },
                                onCreate = { name ->
                                    model.libraryStore.addToPlaylist(model.libraryStore.createPlaylist(name), listOf(pending))
                                },
                                onClose = { pendingPlaylistTrack = null }
                            )
                        }

                        val fileImport = pendingFileImport
                        if (fileImport != null) {
                            AlertDialog(
                                onDismissRequest = { pendingFileImport = null },
                                title = { Text(strings.playlistImport) },
                                text = {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.verticalScroll(rememberScrollState())
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable { importAddDuplicates = !importAddDuplicates }
                                                .padding(horizontal = 4.dp)
                                        ) {
                                            Checkbox(
                                                checked = importAddDuplicates,
                                                onCheckedChange = { importAddDuplicates = it }
                                            )
                                            Text(
                                                text = strings.playlistImportDuplicates,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                        library.playlists.forEach { playlist ->
                                            Text(
                                                text = "${playlist.name} · ${playlist.tracks.size}",
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .clickable {
                                                        val skipDuplicates = !importAddDuplicates
                                                        pendingFileImport = null
                                                        scope.launch {
                                                            val added = withContext(Dispatchers.IO) {
                                                                runCatching { model.libraryStore.addToPlaylist(playlist.id, fileImport.tracks, skipDuplicates) }
                                                            }
                                                            added.onSuccess { model.notify(fileImportNotice(fileImport, it, strings)) }
                                                                .onFailure {
                                                                    model.notify(LevyraL10n.app(strings.languageCode)["playlist_import_hub_failure_title"])
                                                                    if (pendingFileImport == null) pendingFileImport = fileImport
                                                                }
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = importPlaylistName,
                                            onValueChange = { importPlaylistName = it },
                                            label = { Text(strings.playlistName) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().tracksTextInputFocus()
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val name = importPlaylistName.ifBlank { fileImport.suggestedName }
                                            val skipDuplicates = !importAddDuplicates
                                            importPlaylistName = ""
                                            pendingFileImport = null
                                            scope.launch {
                                                val added = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        val playlistId = model.libraryStore.createPlaylist(name)
                                                        model.libraryStore.addToPlaylist(playlistId, fileImport.tracks, skipDuplicates)
                                                    }
                                                }
                                                added.onSuccess { model.notify(fileImportNotice(fileImport, it, strings)) }
                                                    .onFailure {
                                                        model.notify(LevyraL10n.app(strings.languageCode)["playlist_import_hub_failure_title"])
                                                        if (pendingFileImport == null) {
                                                            importPlaylistName = name
                                                            pendingFileImport = fileImport
                                                        }
                                                    }
                                            }
                                        },
                                        enabled = true
                                    ) {
                                        Text(strings.playlistCreate)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingFileImport = null }) {
                                        Text(strings.cancel)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreHost(model: LevyraAppModel, contentCountry: String, actions: com.luc4n3x.levyra.desktop.app.ui.components.TrackActions) {
    val explore by model.exploreController.explore.collectAsState()
    val scope = rememberCoroutineScope()
    ExploreScreen(
        state = explore,
        contentCountry = contentCountry,
        onLoad = model.exploreController::load,
        onPlay = { tracks, index ->
            model.playbackController.playTracks(tracks.map { model.downloadController.playbackTrack(it) }, index)
        },
        onOpenStory = { url -> scope.launch { openLink(url) } },
        actions = actions,
        onOpenChart = model.exploreController::open,
        onCloseChart = model.exploreController::close
    )
}

private suspend fun openLink(url: String) = withContext(Dispatchers.IO) {
    if (!url.startsWith("https://", ignoreCase = true)) return@withContext
    runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(java.net.URI(url))
        }
    }
    Unit
}

@Composable
private fun RadioHost(model: LevyraAppModel, contentCountry: String, currentTrackId: String?) {
    val radio by model.radioController.radio.collectAsState()
    RadioScreen(
        state = radio,
        contentCountry = contentCountry,
        currentTrackId = currentTrackId,
        onOpen = model.radioController::open,
        onCategory = model.radioController::selectCategory,
        onSearch = model.radioController::search,
        onToggleFavorite = model.radioController::toggleFavorite,
        onFavoriteSort = model.radioController::setFavoriteSort,
        onFavoriteOrder = model.radioController::setFavoriteOrder,
        onPlay = { tracks, index -> model.playbackController.playTracks(tracks, index) }
    )
}

@Composable
private fun MoodsHost(
    model: LevyraAppModel,
    contentCountry: String,
    discover: com.luc4n3x.levyra.desktop.app.state.DiscoverUiState,
    newReleasesQuery: String
) {
    val moods by model.moodsController.moods.collectAsState()
    MoodsScreen(
        state = moods,
        contentCountry = contentCountry,
        newReleasesArtwork = discover.freshCurrents.firstOrNull()?.artworkUrl.orEmpty(),
        localWaveArtwork = discover.tracks.firstOrNull()?.artworkUrl.orEmpty(),
        onLoad = model.moodsController::load,
        onRequestArtwork = model.moodsController::requestArtwork,
        onOpenCategory = model.moodsController::open,
        onCloseCategory = model.moodsController::close,
        onOpenNewReleases = {
            model.catalogController.clearSearch()
            model.catalogController.setFilter(SearchFilter.ALBUMS)
            model.catalogController.onQueryChange(newReleasesQuery)
            model.catalogController.submit(newReleasesQuery)
            model.navigate(Destination.SEARCH)
        },
        onOpenLocalWave = { model.navigate(Destination.DISCOVER) },
        onOpenCollection = model::openCollection
    )
}

@Composable
private fun LibraryHost(
    model: LevyraAppModel,
    library: LibraryData,
    actions: TrackActions,
    onImportPlaylistFile: () -> Unit
) {
    val downloads by model.downloadController.downloads.collectAsState()
    val scope = rememberCoroutineScope()
    val strings = LocalStrings.current
    LibraryScreen(
        library = library,
        downloads = downloads,
        actions = actions,
        onOpenPlaylist = model::openPlaylist,
        onOpenArtist = model::openCollection,
        onCreatePlaylist = { name -> model.libraryStore.createPlaylist(name) },
        spotifyLibrary = { DesktopSpotifyLibraryButton(model) },
        onImportUrl = model::openCollectionFromUrl,
        onImportPlaylist = onImportPlaylistFile,
        onClearHistory = model.libraryStore::clearHistory,
        onOpenDownloadsFolder = {
            scope.launch { openDirectory(model.paths.downloadsDirectory.toString()) }
        },
        onCancelDownload = model.downloadController::cancel,
        onCancelDownloads = { model.changeDownloads { cancelAll() } },
        onResumeCancelledDownloads = { model.changeDownloads { retryCancelled() } },
        onDeleteCancelledDownloads = { model.changeDownloads { deleteCancelled() } },
        onRetryDownload = model.downloadController::retry,
        onDeleteDownload = model.downloadController::delete
    )
}

@Composable
private fun NowPlayingHost(
    model: LevyraAppModel,
    actions: TrackActions
) {
    val playbackFlow = model.relayController.playerState
    val playback by remember(playbackFlow) {
        playbackFlow.map(PlaybackUiState::withoutTransientUiTicks).distinctUntilChanged()
    }.collectAsState(initial = playbackFlow.value.withoutTransientUiTicks())
    val lyrics by model.lyricsController.lyrics.collectAsState()
    val settings by model.settings.collectAsState()
    val controlsRemote by remember(model) {
        model.relayController.state.map { it.controllingRemote }.distinctUntilChanged()
    }.collectAsState(initial = model.relayController.state.value.controllingRemote)
    NowPlayingScreen(
        state = playback,
        playbackStateFlow = playbackFlow,
        lyricsState = lyrics,
        actions = actions,
        onBack = model::back,
        onJumpTo = model.playbackController::jumpTo,
        outputLatencyOffsetMs = settings.outputLatencyOffsetMs,
        onOpenArtist = model::openArtist,
        resolveArtists = model.catalogController::creditedArtists,
        trackTools = { track -> if (!controlsRemote) AudioVersionsButton(model.audioVersionController, track) }
    )
}

@Composable
private fun QueuePanelHost(model: LevyraAppModel, queue: PlayerQueue, modifier: Modifier = Modifier) {
    val settings by model.settings.collectAsState()
    QueuePanel(
        queue = queue,
        onJumpTo = model.playbackController::jumpTo,
        onRemove = model.playbackController::removeFromQueue,
        onClear = model.playbackController::clearQueue,
        onClose = model::closeQueue,
        onOpenNowPlaying = { model.navigate(Destination.NOW_PLAYING) },
        modifier = modifier
    ) {
        val lyrics by model.lyricsController.lyrics.collectAsState()
        LaunchedEffect(queue.current?.id) { model.lyricsController.requestFor(queue.current) }
        LyricsPanel(
            lyricsState = lyrics,
            playbackStateFlow = model.relayController.playerState,
            outputLatencyOffsetMs = settings.outputLatencyOffsetMs,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun PlayerBarHost(
    model: LevyraAppModel,
    library: LibraryData,
    queueVisible: Boolean,
    destination: Destination,
    modifier: Modifier = Modifier
) {
    val barFlow = model.relayController.playerState
    val barState by remember(model) {
        barFlow
            .map(com.luc4n3x.levyra.desktop.app.state.PlaybackUiState::withoutTransientUiTicks)
            .distinctUntilChanged()
    }.collectAsState(initial = barFlow.value.withoutTransientUiTicks())
    val settings by model.settings.collectAsState()
    val relay by model.relayController.state.collectAsState()
    val relayStrings = SharedStrings.forCode(settings.language.tag)
    val remoteDevice = relay.activeDevice?.takeIf { relay.controllingRemote }
    val playback = if (remoteDevice == null) barState else barState.copy(
        streamLabel = relayText(relayStrings.relayPlayingOn, device = remoteDevice.name),
        unavailableReason = ""
    )

    PlayerBar(
        state = playback,
        playbackStateFlow = barFlow,
        isFavorite = playback.current?.let { current ->
            library.favorites.any { it.id == current.id }
        } ?: false,
        queueVisible = queueVisible,
        onPlayPause = model.playbackController::togglePlayPause,
        onNext = { model.playbackController.next(automatic = false) },
        onPrevious = model.playbackController::previous,
        onSeek = model.playbackController::seekTo,
        onVolumeChange = model.playbackController::setVolume,
        onToggleMute = model.playbackController::toggleMuted,
        onToggleShuffle = model.playbackController::toggleShuffle,
        onCycleRepeat = model.playbackController::cycleRepeat,
        onToggleQueue = model::toggleQueue,
        onToggleFavorite = {
            playback.current?.let { track ->
                model.toggleFavorite(track.asLibraryEntry())
            }
        },
        onSpeedChange = model.playbackController::setSpeed,
        onSleepTimerMinutes = model.playbackController::startSleepTimer,
        onSleepAtEndOfTrack = model.playbackController::sleepAtEndOfTrack,
        onCancelSleepTimer = model.playbackController::cancelSleepTimer,
        onClose = {
            if (remoteDevice != null) {
                model.relayController.disconnect()
            } else {
                model.closeQueue()
                model.playbackController.clearQueue()
                if (destination == Destination.NOW_PLAYING) {
                    model.navigate(Destination.HOME)
                }
            }
        },
        onOpenNowPlaying = { model.navigate(Destination.NOW_PLAYING) },
        settings = settings,
        onUpdateSettings = model::updateSettings,
        modifier = modifier,
        relaySlot = {
            RelayButton(
                controller = model.relayController,
                strings = relayStrings,
                localHasQueue = !model.playbackController.state.value.queue.isEmpty
            )
        },
        onOpenArtist = model::openArtist,
        resolveArtists = model.catalogController::creditedArtists
    )
}

private fun PlaybackUiState.withoutTransientUiTicks(): PlaybackUiState = copy(
    positionMs = 0L,
    sleepRemainingMs = 0L
)

internal class OverwriteConfirmingFileChooser(
    private val resolveTarget: (File) -> File,
    private val overwriteTitle: String,
    private val overwriteMessage: ((String) -> String)?
) : JFileChooser() {
    override fun approveSelection() {
        if (dialogType == SAVE_DIALOG) {
            val selected = selectedFile ?: return
            val target = resolveTarget(selected)
            selectedFile = target
            if (target.exists()) {
                val result = JOptionPane.showConfirmDialog(
                    this,
                    overwriteMessage?.invoke(target.name)
                        ?: "${approveButtonText.orEmpty()} ${target.name}?",
                    overwriteTitle.ifBlank { dialogTitle.orEmpty() },
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
                )
                if (result != JOptionPane.YES_OPTION) return
            }
        }
        super.approveSelection()
    }
}

@Composable
private fun DesktopSpotifyLibraryButton(model: LevyraAppModel) {
    val scope = rememberCoroutineScope()
    com.luc4n3x.levyra.ui.playlistimport.SpotifyLibraryButton(LocalStrings.current.languageCode, { model.spotifyLibrary }) {
        scope.launch {
            val file = withContext(Dispatchers.Swing) {
                val picker = JFileChooser()
                picker.fileFilter = FileNameExtensionFilter("Spotify (ZIP, JSON)", "zip", "json")
                if (picker.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) picker.selectedFile else null
            }
            if (file != null) model.spotifyLibrary.load { file.inputStream() }
        }
    }
}

private suspend fun choosePlaylistFile(
    save: Boolean,
    suggestedName: String,
    overwriteTitle: String = "",
    overwriteMessage: ((String) -> String)? = null
): String = withContext(Dispatchers.Swing) {
    val chooser = OverwriteConfirmingFileChooser(::playlistTarget, overwriteTitle, overwriteMessage)
    chooser.fileSelectionMode = JFileChooser.FILES_ONLY
    chooser.isMultiSelectionEnabled = false
    chooser.fileFilter = FileNameExtensionFilter("M3U", "m3u", "m3u8")
    if (suggestedName.isNotBlank()) {
        chooser.selectedFile = File(suggestedName)
    }
    val result = if (save) chooser.showSaveDialog(null) else chooser.showOpenDialog(null)
    if (result == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath.orEmpty()
    } else {
        ""
    }
}

private fun playlistTarget(file: File): File =
    if (file.extension.isBlank()) File(file.parentFile, "${file.name}.m3u8") else file

private suspend fun chooseBackupFile(): String = withContext(Dispatchers.Swing) {
    val chooser = JFileChooser()
    chooser.fileSelectionMode = JFileChooser.FILES_ONLY
    chooser.isMultiSelectionEnabled = false
    chooser.fileFilter = FileNameExtensionFilter("Levyra backup", "zip", "levyra")
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.absolutePath.orEmpty() else ""
}

private suspend fun chooseDirectory(): String = withContext(Dispatchers.Swing) {
    val chooser = JFileChooser()
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    chooser.isMultiSelectionEnabled = false
    val result = chooser.showOpenDialog(null)
    if (result == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath.orEmpty()
    } else {
        ""
    }
}

private suspend fun verifyVlc(
    directory: String,
    detectedLabel: String,
    missingLabel: String
): String = withContext(Dispatchers.Default) {
    val discovery = VlcNativeLocator.discover(directory)
    if (discovery.available) {
        "$detectedLabel: ${discovery.path}"
    } else {
        "$missingLabel: ${discovery.searchedDirectories.joinToString(", ")}"
    }
}

private suspend fun openDirectory(path: String) = withContext(Dispatchers.IO) {
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(File(path))
        }
    }
    Unit
}

internal val ContentLayerShape = RoundedCornerShape(12.dp)
private val LayerGap = 8.dp
private val SidebarExpandedFrom = 1040.dp
private const val LOCAL_SEARCH_PREVIEW_LIMIT = 6
private const val LOCAL_SEARCH_DEBOUNCE_MS = 140L

private val PushDestinations = setOf(Destination.COLLECTION, Destination.PLAYLIST, Destination.CURATED)

private data class PendingFileImport(
    val tracks: List<Track>,
    val suggestedName: String,
    val skipped: Int
)

private fun fileImportNotice(import: PendingFileImport, added: Int, strings: LevyraStrings): String =
    buildString {
        append(strings.playlistImport).append(": ").append(added)
        if (import.skipped > 0) {
            append(" · ").append(strings.playlistSkippedEntries).append(": ").append(import.skipped)
        }
    }
