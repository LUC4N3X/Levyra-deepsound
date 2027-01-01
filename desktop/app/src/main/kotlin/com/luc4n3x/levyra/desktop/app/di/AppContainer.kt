package com.luc4n3x.levyra.desktop.app.di

import com.luc4n3x.levyra.desktop.app.DesktopPlatform
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import com.luc4n3x.levyra.desktop.core.storage.ContentFilterStore
import com.luc4n3x.levyra.desktop.core.storage.desktopDisclosureOnAudioTrack
import com.luc4n3x.levyra.desktop.core.account.BrowserCookieImport
import com.luc4n3x.levyra.desktop.core.account.DesktopPlaylistSync
import com.luc4n3x.levyra.desktop.core.account.DesktopYoutubeMusicAccounts
import com.luc4n3x.levyra.desktop.core.account.deleteAbandonedSignInProfiles
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.luc4n3x.levyra.desktop.app.state.AudioVersionController
import com.luc4n3x.levyra.desktop.app.state.CatalogController
import com.luc4n3x.levyra.desktop.app.state.DesktopUpdateController
import com.luc4n3x.levyra.desktop.app.state.DiscoverController
import com.luc4n3x.levyra.desktop.app.state.EditorialPicksService
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorHttp
import com.luc4n3x.levyra.desktop.app.state.DiscoveryDeckController
import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import kotlinx.serialization.builtins.serializer
import com.luc4n3x.levyra.desktop.app.state.LevyraAppModel
import com.luc4n3x.levyra.desktop.app.state.LocalMusicController
import com.luc4n3x.levyra.desktop.app.state.LyricsController
import com.luc4n3x.levyra.desktop.app.state.OfflineDownloadController
import com.luc4n3x.levyra.desktop.app.state.PlaybackController
import com.luc4n3x.levyra.desktop.app.state.RelayController
import com.luc4n3x.levyra.desktop.app.state.resolveLocalSource
import com.luc4n3x.levyra.desktop.app.state.SoundtrackController
import com.luc4n3x.levyra.desktop.app.state.MoodsController
import com.luc4n3x.levyra.desktop.app.state.HomeFeedController
import com.luc4n3x.levyra.desktop.app.state.RadioController
import com.luc4n3x.levyra.desktop.app.state.ExploreController
import com.luc4n3x.levyra.desktop.app.state.PodcastController
import com.luc4n3x.levyra.desktop.core.moods.MoodsRepository
import com.luc4n3x.levyra.desktop.core.podcast.PodcastRepository
import com.luc4n3x.levyra.desktop.core.podcast.PodcastLibraryStore
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.stream.DirectStreamResolver
import com.luc4n3x.levyra.desktop.core.charts.ChartsRepository
import com.luc4n3x.levyra.desktop.core.charts.EditorialCatalog
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRuntime
import com.luc4n3x.levyra.desktop.core.extractor.LocalStreamDecoder
import com.luc4n3x.levyra.desktop.core.localmusic.LocalLibraryStore
import com.luc4n3x.levyra.desktop.core.lyrics.LyricsRepository
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorBlockRepository
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.DownloadStore
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.desktop.core.storage.SessionStore
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import com.luc4n3x.levyra.desktop.core.storage.WindowPlacementStore
import com.luc4n3x.levyra.desktop.core.storage.downloadId
import com.luc4n3x.levyra.desktop.core.stream.ChosenVersionResolver
import com.luc4n3x.levyra.desktop.core.stream.YoutubeStreamResolver
import com.luc4n3x.levyra.desktop.core.stream.DesktopHighQualityResolver
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.desktop.player.AudioPlayer
import com.luc4n3x.levyra.desktop.player.VlcAudioPlayer
import com.luc4n3x.levyra.desktop.player.VlcMp3Transcoder
import java.nio.file.Path
import java.nio.file.Paths
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext

class AppContainer {
    val paths: AppPaths = AppPaths.default()
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsStore: SettingsStore = SettingsStore.create(paths)
    val libraryStore: LibraryStore = LibraryStore.create(paths)
    val sessionStore: SessionStore = SessionStore.create(paths)
    val downloadStore: DownloadStore = DownloadStore.create(paths)
    val windowPlacementStore: WindowPlacementStore = WindowPlacementStore.create(paths)
    val localLibraryStore: LocalLibraryStore = LocalLibraryStore.create(paths)

    private val initialSettings = settingsStore.current.also { settings ->
        ExtractorRuntime.ensureInitialized(settings.language, settings.contentCountry)
    }
    val youtubeMusicAccounts = DesktopYoutubeMusicAccounts(paths.root) {
        MoodsRepository.innerTubeLanguage(settingsStore.current.language.tag)
    }
    val browserCookieImport = BrowserCookieImport()
    private val playlistSync = DesktopPlaylistSync(youtubeMusicAccounts, libraryStore, {
        MoodsRepository.innerTubeLanguage(settingsStore.current.language.tag)
    })
    val contentFilterStore: ContentFilterStore = ContentFilterStore.create(paths)
    private val recordSyntheticDisclosure: (Track, String, String) -> Unit = { track, videoId, uploaderName ->
        try {
            contentFilterStore.recordPlatformDisclosure(track, videoId, desktopDisclosureOnAudioTrack(track, uploaderName))
        } catch (error: Exception) {
            System.getLogger("Levyra.Desktop").log(System.Logger.Level.WARNING, "AI disclosure write failed", error)
        }
    }
    private val catalogRepository = CatalogRepository(
        personalBrowse = youtubeMusicAccounts::browse,
        personalAccount = { youtubeMusicAccounts.activeAccountId },
        onSyntheticDisclosure = recordSyntheticDisclosure
    )
    private val youtubeResolver = YoutubeStreamResolver(onSyntheticDisclosure = recordSyntheticDisclosure)
    private val audioVersionStore = AudioVersionStore.create(paths)
    private val streamResolver = DirectStreamResolver(ChosenVersionResolver(youtubeResolver,
        DesktopHighQualityResolver.create(scope, youtubeResolver, paths.root.resolve("cache"),
            { HighQualityAudioMode.fromStorage(settingsStore.current.highQualityAudioMode) }), audioVersionStore))
    private val youtubeDownloadResolver = YoutubeStreamResolver()
    private val downloadResolver = DirectStreamResolver(ChosenVersionResolver(youtubeDownloadResolver,
        DesktopHighQualityResolver.create(scope, youtubeDownloadResolver, paths.root.resolve("cache"),
            { HighQualityAudioMode.fromStorage(settingsStore.current.highQualityAudioMode) }, forDownload = true), audioVersionStore))
    private val chartsRepository = ChartsRepository(editorial = EditorialCatalog(paths.root.resolve("cache/editorial.json")))
    private val lyricsRepository = LyricsRepository(completedDownload = downloadStore::completedTrack)
    private val sponsorBlockRepository = SponsorBlockRepository()

    internal val updateController: DesktopUpdateController = DesktopUpdateController(
        scope = scope,
        paths = paths
    )

    val playbackController: PlaybackController = PlaybackController(
        scope = scope,
        resolver = streamResolver,
        catalog = catalogRepository,
        settingsStore = settingsStore,
        libraryStore = libraryStore,
        sessionStore = sessionStore,
        sponsorBlock = sponsorBlockRepository,
        playerFactory = ::createAudioPlayer,
        findLibraryFile = { track ->
            if (!settingsStore.current.preferLocalAudio) null
            else withContext(Dispatchers.IO) { localLibraryStore.current.index.playableMatch(track) }
                ?.let { it.copy(onlyAsFallback = audioVersionStore.choiceFor(track) != null || audioVersionStore.outdates(track, it.savedAtMs)) }
        },
        findDownload = { track ->
            withContext(Dispatchers.IO) { downloadStore.completedTrack(track)?.let(::resolveLocalSource) }
                ?.copy(onlyAsFallback = audioVersionStore.outdates(track, downloadStore.record(downloadId(track))?.updatedAt ?: 0L))
        },
        contentFilter = contentFilterStore,
        audioVersions = audioVersionStore
    )

    val downloadController: OfflineDownloadController = OfflineDownloadController(
        scope = scope,
        paths = paths,
        resolver = downloadResolver,
        catalog = catalogRepository,
        settingsStore = settingsStore,
        store = downloadStore,
        sponsorBlock = sponsorBlockRepository,
        saveLyrics = { lyricsRepository.lyricsFor(it) },
        transcodeToMp3 = { source, target ->
            VlcMp3Transcoder.transcode(
                source = source,
                target = target,
                preferredDirectory = settingsStore.current.vlcDirectory,
                bundledDirectory = bundledVlcDirectory()
            )
        },
        audioVersions = audioVersionStore
    )

    private val audioVersionController = AudioVersionController(
        scope = scope,
        searchUploads = catalogRepository::searchUploads,
        choices = audioVersionStore,
        restart = playbackController::restartCurrent
    )

    private val localMusicController = LocalMusicController(
        scope = scope,
        store = localLibraryStore,
        paths = paths
    )

    private val editorialPicks = EditorialPicksService(ExtractorHttp.client, paths.root.resolve("editorial-covers"))

    private val desktopUserAgent = "Levyra/${com.luc4n3x.levyra.desktop.app.AppInfo.version()} Desktop"
    private val appleTokenProvider = com.luc4n3x.levyra.data.apple.AppleDeveloperTokenProvider(ExtractorHttp.client)
    val appleCatalog = com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository(
        baseClient = ExtractorHttp.client,
        cacheRoot = paths.artworkCache.parent.toFile(),
        tokenProvider = appleTokenProvider,
        userAgent = desktopUserAgent
    )
    private val artistBiographies = com.luc4n3x.levyra.desktop.app.state.ArtistBiographyService(
        lore = com.luc4n3x.levyra.data.lore.ArtistLoreRepository(null, ExtractorHttp.client, desktopUserAgent),
        apple = appleCatalog
    )

    private val catalogController = CatalogController(
        scope = scope,
        catalog = catalogRepository,
        libraryStore = libraryStore,
        editorialPicks = editorialPicks,
        artistBiography = { name, browseId, releases ->
            artistBiographies.biography(name, browseId, settingsStore.current.language.tag, releases)
        }
    )

    private val discoverController = DiscoverController(
        scope = scope,
        charts = chartsRepository
    )

    private val soundtrackController = SoundtrackController(
        scope = scope,
        catalog = catalogRepository
    )

    private val lyricsController = LyricsController(
        scope = scope,
        repository = lyricsRepository
    )

    private val moodsRepository = MoodsRepository(personalBrowse = { browseId, language -> youtubeMusicAccounts.browse(browseId, language) })

    private val moodsController = MoodsController(scope, moodsRepository)

    private val discoverySources = com.luc4n3x.levyra.desktop.app.state.DesktopDiscoverySources(
        catalog = catalogRepository,
        charts = chartsRepository,
        moods = moodsRepository,
        apple = appleCatalog,
        client = ExtractorHttp.client,
        userAgent = desktopUserAgent,
        language = { MoodsRepository.innerTubeLanguage(settingsStore.current.language.tag) },
        contentCountry = { settingsStore.current.contentCountry }
    )

    private val homeFeedController = HomeFeedController(scope, catalogRepository, libraryStore, moodsRepository, editorialPicks = editorialPicks)

    private val radioController = RadioController(scope, paths)

    private val exploreController = ExploreController(scope, chartsRepository)

    private val relayController = RelayController(
        scope = scope,
        paths = paths,
        settingsStore = settingsStore,
        playback = playbackController,
        localLibrary = localLibraryStore,
        library = libraryStore
    )

    private val podcastController = PodcastController(scope, PodcastRepository(), PodcastLibraryStore.create(paths), playbackController)

    val appModel: LevyraAppModel = LevyraAppModel(
        scope = scope,
        paths = paths,
        settingsStore = settingsStore,
        libraryStore = libraryStore,
        spotifyLibrary = com.luc4n3x.levyra.desktop.app.state.spotifyLibraryBatch(scope, paths.root, catalogRepository, libraryStore),
        catalogController = catalogController,
        discoverController = discoverController,
        soundtrackController = soundtrackController,
        moodsController = moodsController,
        homeFeedController = homeFeedController,
        radioController = radioController,
        exploreController = exploreController,
        podcastController = podcastController,
        lyricsController = lyricsController,
        playbackController = playbackController,
        downloadController = downloadController,
        audioVersionController = audioVersionController,
        localMusicController = localMusicController,
        discoveryDeckController = DiscoveryDeckController(
            scope = scope,
            libraryStore = libraryStore,
            engine = com.luc4n3x.levyra.feature.discovery.DiscoveryEngine(discoverySources.sources()),
            interactionStore = JsonFileStore(
                file = paths.root.resolve("discovery-interactions.json"),
                serializer = String.serializer(),
                defaultValue = { "" }
            ),
            levelStore = JsonFileStore(
                file = paths.root.resolve("discovery-level.json"),
                serializer = String.serializer(),
                defaultValue = { "" }
            ),
            legacyDismissed = JsonFileStore(
                file = paths.root.resolve("discovery-dismissed.json"),
                serializer = kotlinx.serialization.builtins.ListSerializer(String.serializer()),
                defaultValue = { emptyList() }
            )::read,
            loadScenes = discoverySources::scenes,
            previewUrl = { track ->
                val settings = settingsStore.current
                val playable = if (track.videoUrl.isBlank()) catalogRepository.findPlayable(track) ?: track else track
                streamResolver.resolve(playable, settings.audioQuality, settings.preferredCodec).url
            },
            playerFactory = ::createAudioPlayer,
            pauseMain = {
                if (playbackController.state.value.isPlaying) {
                    playbackController.togglePlayPause()
                    true
                } else {
                    false
                }
            },
            resumeMain = { if (!playbackController.state.value.isPlaying) playbackController.togglePlayPause() },
            playTracks = { tracks, start -> playbackController.playTracks(tracks.map { downloadController.playbackTrack(it) }, start) },
            language = { settingsStore.current.language.tag }
        ),
        youtubeMusicAccounts = youtubeMusicAccounts,
        browserCookieImport = browserCookieImport,
        playlistSync = playlistSync,
        relayController = relayController,
        donationGoal = com.luc4n3x.levyra.data.donation.DonationGoalRepository(
            client = ExtractorHttp.client,
            url = com.luc4n3x.levyra.data.donation.DONATION_GOAL_URL,
            userAgent = desktopUserAgent,
            scope = scope
        ),
        contentFilterStore = contentFilterStore
    )

    init {
        scope.launch { youtubeMusicAccounts.load() }
        if (DesktopPlatform.isWindows) scope.launch(Dispatchers.IO) { deleteAbandonedSignInProfiles() }
        scope.launch(Dispatchers.IO) {
            LocalStreamDecoder.run(scope, paths.root.resolve("cache/player"), bundledResource(System.mapLibraryName("levyrajs")))
        }
        relayController.start()
        val playlistSyncRequests = Channel<Unit>(Channel.CONFLATED)
        scope.launch {
            for (request in playlistSyncRequests) {
                try {
                    playlistSync.syncDue()
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (_: Exception) {
                }
            }
        }
        scope.launch {
            libraryStore.library
                .map { data -> data.playlistSyncs.map { it.playlistId to it.autoSync } to data.playlists.associate { it.id to it.updatedAt } }
                .distinctUntilChanged()
                .collectLatest { (links, _) ->
                    if (links.none { it.second }) return@collectLatest
                    delay(PLAYLIST_SYNC_DEBOUNCE_MS)
                    playlistSyncRequests.trySend(Unit)
                }
        }
        scope.launch {
            while (true) {
                delay(PLAYLIST_SYNC_REFRESH_MS)
                playlistSyncRequests.trySend(Unit)
            }
        }
        scope.launch {
            youtubeMusicAccounts.accounts
                .map { accounts -> accounts.firstOrNull { it.active }?.id }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    catalogRepository.forgetGeneratedMixes()
                    homeFeedController.reloadCurated()
                }
        }
        if (initialSettings.resumeOnStartup) {
            playbackController.restoreSession()
        }
    }

    fun shutdown() {
        relayController.shutdown()
        localMusicController.shutdown()
        updateController.shutdown()
        downloadController.shutdown()
        playbackController.shutdown()
        com.luc4n3x.levyra.desktop.core.stream.DesktopJumoStream.shared.close()
        com.luc4n3x.levyra.desktop.core.stream.DesktopDashRelay.shared.close()
        scope.cancel()
    }

    private fun createAudioPlayer(): AudioPlayer = VlcAudioPlayer.create(
        preferredDirectory = settingsStore.current.vlcDirectory,
        bundledDirectory = bundledVlcDirectory()
    )

    companion object {
        private const val PLAYLIST_SYNC_DEBOUNCE_MS = 2_000L
        private const val PLAYLIST_SYNC_REFRESH_MS = 15 * 60_000L
        fun bundledVlcDirectory(): Path? = bundledResource("vlc")

        private fun bundledResource(name: String): Path? {
            val resources = System.getProperty("compose.application.resources.dir").orEmpty()
            if (resources.isBlank()) return null
            return Paths.get(resources, name)
        }
    }
}
