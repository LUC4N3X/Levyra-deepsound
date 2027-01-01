package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.automix.plan.MixIntensity
import com.luc4n3x.levyra.data.apple.get
import com.luc4n3x.levyra.domain.PlaybackTransitionMode
import com.luc4n3x.levyra.isMemoryConstrainedDevice
import com.luc4n3x.levyra.player.PlaybackStartTimeline
import com.luc4n3x.levyra.player.SECTION_LOOP_POLL_MS
import com.luc4n3x.levyra.player.SectionLoopState
import com.luc4n3x.levyra.player.advance
import com.luc4n3x.levyra.player.automix.AutoMixAnalysisStore
import com.luc4n3x.levyra.player.automix.AutoMixNeural
import com.luc4n3x.levyra.player.belongsTo
import com.luc4n3x.levyra.player.sectionLoopPollDelayMs
import com.luc4n3x.levyra.player.sectionLoopRestartTarget
import com.luc4n3x.levyra.player.sectionLoopSeekTarget
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import java.util.Locale
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.luc4n3x.levyra.data.AppUpdateRepository
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.ArtistRepository
import com.luc4n3x.levyra.data.ChartsRepository
import com.luc4n3x.levyra.data.isChartArtworkPlaceholder
import com.luc4n3x.levyra.data.isPodcastEpisode
import com.luc4n3x.levyra.feature.podcast.stablePodcastEpisode
import com.luc4n3x.levyra.data.EditorialChartsRepository
import com.luc4n3x.levyra.data.FavoriteMembership
import com.luc4n3x.levyra.data.FavoritesStore
import com.luc4n3x.levyra.data.FollowedArtistsStore
import com.luc4n3x.levyra.data.ReleaseRadarWorker
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.data.LevyraBackupManager
import com.luc4n3x.levyra.data.PlaylistCoverCrop
import com.luc4n3x.levyra.data.SmartOfflineScheduler
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.ProfilePhotoStore
import com.luc4n3x.levyra.data.LyricsLatencyProfiles
import com.luc4n3x.levyra.domain.LevyraCustomTheme
import com.luc4n3x.levyra.domain.LevyraHomeStudioSettings
import com.luc4n3x.levyra.domain.LevyraMiniPlayerStudioSettings
import com.luc4n3x.levyra.domain.LevyraMusicRegion
import com.luc4n3x.levyra.domain.LevyraNavigationStudioSettings
import com.luc4n3x.levyra.domain.LevyraLyricsStudioSettings
import com.luc4n3x.levyra.data.LevyraHomeSnapshotCache
import com.luc4n3x.levyra.data.LevyraStartupCatalog
import com.luc4n3x.levyra.data.HomeOfflinePolicy
import com.luc4n3x.levyra.data.HomeStartupWorkPlan
import com.luc4n3x.levyra.data.StartupPlaybackWarmPolicy
import com.luc4n3x.levyra.data.LevyraSmartMusicProfileStore
import com.luc4n3x.levyra.data.SmartOrbitStore
import com.luc4n3x.levyra.data.ArtworkPaletteCache
import com.luc4n3x.levyra.data.ListeningPulseStore
import com.luc4n3x.levyra.data.OfficialArtworkRepository
import com.luc4n3x.levyra.data.credits.TrackCredits
import com.luc4n3x.levyra.data.credits.TrackCreditsRepository
import com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository
import com.luc4n3x.levyra.data.LyricsRepository
import com.luc4n3x.levyra.data.MixChaptersRepository
import com.luc4n3x.levyra.domain.MixChapter
import com.luc4n3x.levyra.domain.MixChapterList
import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.domain.MotionControlSettings
import com.luc4n3x.levyra.domain.NightListeningPreset
import com.luc4n3x.levyra.domain.PlaybackSleepTimerMode
import com.luc4n3x.levyra.domain.SleepWithMusicSettings
import com.luc4n3x.levyra.feature.radio.RadioStore
import com.luc4n3x.levyra.player.GentleWakeScheduler
import com.luc4n3x.levyra.player.MotionGestureController
import com.luc4n3x.levyra.domain.SmartAudioProfile
import com.luc4n3x.levyra.data.PlaybackContentFilterRepository
import com.luc4n3x.levyra.data.AudioVersionChoices
import com.luc4n3x.levyra.data.isOutagePlaybackFailure
import com.luc4n3x.levyra.data.PlaybackResolver
import com.luc4n3x.levyra.data.classifyPlaybackFailureReason
import com.luc4n3x.levyra.data.NewPipeRuntime
import com.luc4n3x.levyra.data.PlaybackSourceIdentity
import com.luc4n3x.levyra.data.SPOTIFY_CLIP_ID_PREFIX
import com.luc4n3x.levyra.data.SpotifyClipCanvasRegistry
import com.luc4n3x.levyra.data.withSpotifySampleAudio
import com.luc4n3x.levyra.data.preserveEditorialArtwork
import com.luc4n3x.levyra.data.ReturnYoutubeDislikeRepository
import com.luc4n3x.levyra.data.ReturnYoutubeDislikeResult
import com.luc4n3x.levyra.data.YoutubeCommentsRepository
import com.luc4n3x.levyra.data.SponsorBlockRepository
import com.luc4n3x.levyra.data.decodeOfflineSponsorSegments
import com.luc4n3x.levyra.data.SpeedDialStore
import com.luc4n3x.levyra.data.TrackPayloadCodec
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.data.YoutubeShortsRepository
import com.luc4n3x.levyra.data.YoutubeShortsCache
import com.luc4n3x.levyra.data.isYoutubeShortTrack
import com.luc4n3x.levyra.data.preserveNativeSampleClip
import com.luc4n3x.levyra.data.LEVYRA_REJECTED_ALBUM_RECOMMENDATION_SCORE
import com.luc4n3x.levyra.data.levyraAlbumRecommendationMatchScore
import com.luc4n3x.levyra.data.albumRecommendationDeduplicationKey
import com.luc4n3x.levyra.data.albumRecommendationSeedDeduplicationKey
import com.luc4n3x.levyra.data.albumRecommendationTextKey
import com.luc4n3x.levyra.data.isPlausibleYoutubeMusicAlbumTitle
import com.luc4n3x.levyra.data.homeAlbumHitFromTrack
import com.luc4n3x.levyra.data.homeAlbumArtistFromTrack
import com.luc4n3x.levyra.data.isCanonicalHomeAlbumHit
import com.luc4n3x.levyra.data.VideoSourceChoice
import com.luc4n3x.levyra.data.VideoSourceChoiceStore
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.toTrack
import com.luc4n3x.levyra.domain.HiddenHomePlaylist
import com.luc4n3x.levyra.domain.HiddenHomePlaylists
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.domain.ArtistProfile
import com.luc4n3x.levyra.domain.EXPLORE_SAMPLES_REQUEST
import com.luc4n3x.levyra.domain.ArtistRelease
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.AlbumRecommendationSeed
import com.luc4n3x.levyra.domain.AlbumDetail
import com.luc4n3x.levyra.data.lookupWithin
import com.luc4n3x.levyra.data.runCatchingPreservingCancellation
import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.BatchDownload
import com.luc4n3x.levyra.domain.BatchDownloadKind
import com.luc4n3x.levyra.domain.PlaylistHit
import com.luc4n3x.levyra.domain.PlaylistHitPreview
import com.luc4n3x.levyra.domain.nextInCycle
import com.luc4n3x.levyra.player.VideoFrameDropMonitor
import com.luc4n3x.levyra.domain.artistCredits
import com.luc4n3x.levyra.domain.artistIdentityKey
import com.luc4n3x.levyra.domain.isNavigableArtistName
import com.luc4n3x.levyra.domain.artistIdentityMatches
import com.luc4n3x.levyra.domain.ChartsCatalog
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.ExploreCatalog
import com.luc4n3x.levyra.domain.ExploreCategory
import com.luc4n3x.levyra.ui.i18n.LEGAL_TERMS_VERSION
import com.luc4n3x.levyra.ui.i18n.legalTermsRequired
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LevyraLiveRadioCatalog
import com.luc4n3x.levyra.ui.i18n.playlistImportFailureMessage
import com.luc4n3x.levyra.ui.i18n.playlistImportSuccessMessage
import com.luc4n3x.levyra.ui.i18n.bulkLinkCaptureCopy
import com.luc4n3x.levyra.domain.ExploreZone
import com.luc4n3x.levyra.domain.ArtistExclusions
import com.luc4n3x.levyra.domain.ExcludedArtist
import com.luc4n3x.levyra.domain.RecommendationFeedback
import com.luc4n3x.levyra.domain.RecommendationFeedbackKind
import com.luc4n3x.levyra.domain.FollowedArtist
import com.luc4n3x.levyra.domain.FreshDiscovery
import com.luc4n3x.levyra.domain.LevyraAmbientSettings
import com.luc4n3x.levyra.domain.ReleaseRadarEntry
import com.luc4n3x.levyra.domain.SearchFilter
import com.luc4n3x.levyra.domain.SearchResults
import com.luc4n3x.levyra.domain.SimilarSongsSelector
import com.luc4n3x.levyra.domain.SmartMusicProfile
import com.luc4n3x.levyra.domain.SponsorSegment
import com.luc4n3x.levyra.domain.SpeedDial
import com.luc4n3x.levyra.domain.SpeedDialKind
import com.luc4n3x.levyra.domain.SpeedDialPin
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.domain.queuePrefetchAllowed
import com.luc4n3x.levyra.domain.ReplayGainMode
import com.luc4n3x.levyra.domain.AudioVersionUiState
import com.luc4n3x.levyra.domain.AutoEqCatalogEntry
import com.luc4n3x.levyra.domain.AutoEqImporter
import com.luc4n3x.levyra.domain.OrbitLayout
import com.luc4n3x.levyra.domain.ParametricEqProfile
import com.luc4n3x.levyra.domain.ParametricEqualizer
import com.luc4n3x.levyra.domain.ParametricProfiles
import com.luc4n3x.levyra.domain.LevyraAutomationSettings
import com.luc4n3x.levyra.domain.LevyraBackupSettings
import com.luc4n3x.levyra.domain.VaultSyncFileState
import com.luc4n3x.levyra.domain.LevyraDownloadSettings
import com.luc4n3x.levyra.domain.LevyraSmartOfflineSettings
import com.luc4n3x.levyra.domain.OfflineTransferState
import com.luc4n3x.levyra.domain.PreloadQueueItem
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraLocalIntelligence
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.ListenPlayPolicy
import com.luc4n3x.levyra.domain.ListeningSignalProfile
import com.luc4n3x.levyra.domain.ListeningSignalRanker
import com.luc4n3x.levyra.domain.SmartOrbitEngine
import com.luc4n3x.levyra.domain.SmartOrbitPool
import com.luc4n3x.levyra.domain.ListeningDnaPeriod
import com.luc4n3x.levyra.domain.LevyraMixDefaults
import com.luc4n3x.levyra.domain.LevyraMixKind
import com.luc4n3x.levyra.domain.PulseTrack
import com.luc4n3x.levyra.domain.ListeningPulseEngine
import com.luc4n3x.levyra.domain.recap.ListeningRecapPeriod
import com.luc4n3x.levyra.domain.recap.TopTrackStat
import com.luc4n3x.levyra.domain.ListeningInsightsTrack
import com.luc4n3x.levyra.data.recap.ListeningRecapRepository
import com.luc4n3x.levyra.domain.LyricsEngine
import com.luc4n3x.levyra.domain.LyricsTranslationState
import com.luc4n3x.levyra.domain.Mood
import com.luc4n3x.levyra.domain.MoodEngine
import com.luc4n3x.levyra.domain.OnboardingArtist
import com.luc4n3x.levyra.domain.OnboardingArtists
import com.luc4n3x.levyra.domain.OnboardingDraft
import com.luc4n3x.levyra.domain.MixLabCandidate
import com.luc4n3x.levyra.domain.MusicVideoPlaybackPreference
import com.luc4n3x.levyra.domain.withPairedArtTrackAudio
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.items
import com.luc4n3x.levyra.domain.playableTracks
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.YoutubeMusicVideoType
import com.luc4n3x.levyra.domain.VideoQualityTarget
import com.luc4n3x.levyra.domain.LyricsProviderOrdering
import com.luc4n3x.levyra.domain.ResumePlaybackPolicy
import com.luc4n3x.levyra.domain.YoutubeEngagementState
import com.luc4n3x.levyra.feature.motion.MotionArtworkEngine
import com.luc4n3x.levyra.feature.motion.MotionArtworkIdentityKey
import com.luc4n3x.levyra.feature.providers.CachedPlaybackProvider
import com.luc4n3x.levyra.feature.providers.LevyraNativePlaybackProvider
import com.luc4n3x.levyra.feature.providers.LevyraProviderRouter
import com.luc4n3x.levyra.feature.providers.YoutubeMusicCatalogProvider
import com.luc4n3x.levyra.feature.search.SearchFailure
import com.luc4n3x.levyra.feature.search.SearchSessionSnapshot
import com.luc4n3x.levyra.feature.search.isSearchableQuery
import com.luc4n3x.levyra.domain.PlaylistImportFailureKind
import com.luc4n3x.levyra.feature.dearrow.VideoSectionMetadataController
import com.luc4n3x.levyra.feature.recognition.LevyraRecognitionCenter
import com.luc4n3x.levyra.data.network.LevyraNetworkController
import com.luc4n3x.levyra.data.network.LevyraNetworkIntelligence
import com.luc4n3x.levyra.data.network.LevyraNetworkStore
import com.luc4n3x.levyra.data.network.LevyraNetworkTester
import com.luc4n3x.levyra.domain.LevyraNetworkSettings
import com.luc4n3x.levyra.domain.LevyraNetworkSettingsValidator
import com.luc4n3x.levyra.domain.LevyraNetworkTestOutcome
import com.luc4n3x.levyra.feature.jam.JamAction
import com.luc4n3x.levyra.feature.jam.JamController
import com.luc4n3x.levyra.feature.jam.JamGuestPermission
import com.luc4n3x.levyra.feature.jam.JamPlaybackSnapshot
import com.luc4n3x.levyra.feature.jam.JamPlaybackSync
import com.luc4n3x.levyra.feature.jam.JamPlayerBridge
import com.luc4n3x.levyra.feature.jam.JamRole
import com.luc4n3x.levyra.feature.jam.JamSessionState
import com.luc4n3x.levyra.feature.jam.JamTrack
import com.luc4n3x.levyra.feature.jam.JamUiState
import com.luc4n3x.levyra.feature.recognition.RecognitionHistoryEntry
import com.luc4n3x.levyra.feature.recognition.RecognitionResult
import com.luc4n3x.levyra.feature.recognition.RecognitionSearchQuery
import com.luc4n3x.levyra.feature.sharedmedia.LevyraPlaylistShareCodec
import com.luc4n3x.levyra.feature.sharedmedia.SharedMediaKind
import com.luc4n3x.levyra.feature.sharedmedia.SharedMediaPreview
import com.luc4n3x.levyra.feature.sharedmedia.SharedMediaRequest
import com.luc4n3x.levyra.feature.sharedmedia.SharedMediaResolver
import com.luc4n3x.levyra.feature.radio.RadioRepository
import com.luc4n3x.levyra.feature.radio.RadioStation
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.feature.radio.liveRadioNowPlaying
import com.luc4n3x.levyra.ui.theme.LevyraTypographyController
import com.luc4n3x.levyra.widget.LevyraWidgetBridge
import com.luc4n3x.levyra.widget.LevyraWidgetCenter
import com.luc4n3x.levyra.player.AdaptivePlaybackPolicy
import com.luc4n3x.levyra.player.ADVANCED_PREFETCH_START_DELAY_MS
import com.luc4n3x.levyra.player.ADVANCED_PREFETCH_TRACK_GAP_MS
import com.luc4n3x.levyra.player.AdvancedPrefetchConditions
import com.luc4n3x.levyra.player.ConsecutivePlaybackFailureGuard
import com.luc4n3x.levyra.player.LevyraMediaCache
import com.luc4n3x.levyra.player.LevyraPlayer
import com.luc4n3x.levyra.player.advancedPrefetchAllowed
import com.luc4n3x.levyra.player.advancedPrefetchNetworkAllowed
import com.luc4n3x.levyra.player.advancedPrefetchBudgetBytes
import com.luc4n3x.levyra.player.advancedPrefetchTrackLimit
import com.luc4n3x.levyra.player.PlaybackService
import com.luc4n3x.levyra.player.PlaybackSleepTimerState
import com.luc4n3x.levyra.player.PlaybackWarmup
import com.luc4n3x.levyra.player.SponsorBlockSkipOnceTracker
import com.luc4n3x.levyra.player.queuePrefetchPrimeBytes
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.data.locallibrary.confirmedLocalTrackIds
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayLibraryPage
import com.luc4n3x.levyra.feature.relay.RelayPlayerState
import com.luc4n3x.levyra.feature.relay.RelayRepeat
import com.luc4n3x.levyra.feature.relay.RelaySession
import com.luc4n3x.levyra.feature.relay.RelayState
import com.luc4n3x.levyra.feature.relay.RelayTrack
import com.luc4n3x.levyra.data.storypost.StoryPost
import com.luc4n3x.levyra.data.storypost.StoryPostKind
import com.luc4n3x.levyra.data.storypost.isStoryPost
import com.luc4n3x.levyra.data.storypost.toTrack
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryStatus
import com.luc4n3x.levyra.data.locallibrary.LocalScanMode
import com.luc4n3x.levyra.data.locallibrary.PreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.buildLocalLibraryCatalog
import com.luc4n3x.levyra.data.locallibrary.isPreferredLocalSubstitute
import com.luc4n3x.levyra.data.locallibrary.isRejectedPreferredLocalStream
import com.luc4n3x.levyra.data.locallibrary.rejectPreferredLocalStream
import com.luc4n3x.levyra.data.locallibrary.sponsorVideoId
import com.luc4n3x.levyra.data.locallibrary.toLocalTrack
import com.luc4n3x.levyra.data.locallibrary.withoutPreferredLocalStream
import com.luc4n3x.levyra.player.queue.shouldPromptForQueueDestination
import com.luc4n3x.levyra.player.queue.mergePendingQueueDestinationTracks
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.player.queue.QueuePlaylistExport
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import com.luc4n3x.levyra.player.queue.prepareQueuePlaylistExport
import com.luc4n3x.levyra.player.queue.queueTracksAfterAddLast
import com.luc4n3x.levyra.player.offline.OfflineAudioExporter
import com.luc4n3x.levyra.player.offline.DownloadQualityProbe
import com.luc4n3x.levyra.domain.DownloadQualityChoice
import com.luc4n3x.levyra.player.offline.work.OfflineTransferPriority
import com.luc4n3x.levyra.player.offline.work.PRELOAD_PRIORITY_TRACKS
import com.luc4n3x.levyra.player.isTransientNetworkFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.plus
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private const val APPLE_NEW_THIS_WEEK_LIMIT = 60

private const val FRESH_DISCOVERY_LOG_TAG = "FreshDiscovery"
private const val ONBOARDING_ARTWORK_PARALLELISM = 4
private const val ONBOARDING_ARTWORK_TIMEOUT_MS = 10_000L
private const val HOME_PULL_REFRESH_TIMEOUT_MS = 12_000L
private const val QUEUE_PREFETCH_START_DEFER_MS = 4_000L
private const val SIMILAR_SONGS_DEBOUNCE_MS = 400L
private const val RELATED_CANDIDATE_CACHE_SEEDS = 6

private const val MOOD_JOURNEY_EDITORIAL_LANGUAGE = "en"
private const val MOOD_JOURNEY_APPLE_STOREFRONT = "us"
private const val MOOD_JOURNEY_PLAYLIST_LIMIT = 400
private const val MOOD_JOURNEY_PREFERENCES = "levyra_mood_journey"

private const val REMOTE_PLAYLIST_TRACK_LIMIT = 150


private data class SamplesPlaybackSession(
    val queue: PlaybackQueueSnapshot,
    val currentTrack: Track?,
    val videoMode: Boolean,
    val loopOnCompletion: Boolean,
    val wasPlaying: Boolean,
    val positionMs: Long
)


internal fun distinctOnboardingPortraits(
    candidates: List<String>,
    otherTastes: Map<String, List<String>>
): List<String> {
    val shown = otherTastes.values.flatten().toSet()
    return candidates.filterNot { it in shown }.ifEmpty { candidates }
}


private const val STORY_POST_END_SLACK_MS = 1_000L


private const val MIX_CHAPTERS_LOAD_DELAY_MS = 1_500L


internal fun shouldReuseFreshCurrentsRequest(
    activeRequestLanguage: String,
    requestedLanguage: String,
    force: Boolean
): Boolean = !force && activeRequestLanguage == requestedLanguage


internal fun monotonicDownloadProgress(current: Int?, incoming: Int): Int {
    val safeIncoming = incoming.coerceIn(1, 99)
    val safeCurrent = current?.coerceIn(1, 99) ?: 1
    return maxOf(safeCurrent, safeIncoming)
}


class LevyraViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = YoutubeMusicRepository(application.applicationContext)
    private val shortsRepository = YoutubeShortsRepository(application.applicationContext)
    private val shortsCache = YoutubeShortsCache(application.applicationContext)
    private val artistRepository = ArtistRepository(repository, application.applicationContext)
    private val chartsRepository = ChartsRepository(application.applicationContext)
    private val editorialChartsRepository = EditorialChartsRepository.get(application.applicationContext)
    private val officialArtworkRepository = OfficialArtworkRepository(application.applicationContext)
    private val trackCreditsRepository by lazy { TrackCreditsRepository.get(application.applicationContext) }
    private val motionArtworkEngine = MotionArtworkEngine(application.applicationContext)
    private val database = LevyraDatabase.get(application.applicationContext)
    private val downloadedTracksDao = database.downloadedTracksDao()
    private val offlineDownloadTasksDao = database.offlineDownloadTasksDao()
    private val appUpdateRepository = AppUpdateRepository(application.applicationContext)
    private val lyricsRepository = LyricsRepository(application.applicationContext)
    private val sponsorBlockRepository = SponsorBlockRepository()
    private val resolver = PlaybackResolver.getInstance(application.applicationContext)
    private val generatedMixes = com.luc4n3x.levyra.data.youtubemusic.YoutubeMusicMixes(application.applicationContext, repository)
    private val providerRouter = LevyraProviderRouter(
        catalogProviders = listOf(YoutubeMusicCatalogProvider(repository, generatedMixes::playlist)),
        playbackProviders = listOf(
            CachedPlaybackProvider(resolver),
            LevyraNativePlaybackProvider(resolver)
        )
    )
    private val playlistImporter by lazy {
        com.luc4n3x.levyra.data.UniversalPlaylistImporter(
            context = getApplication<Application>().applicationContext,
            playlistStore = playlistStore,
            youtubeRepository = repository
        )
    }
    private val playlistImportHost = object : PlaylistImportHost {
        override fun languageCode(): String = _state.value.languageCode

        override fun playlistsChanged() = loadPlaylists()

        override fun openPlaylist(playlistId: String) = this@LevyraViewModel.openPlaylist(playlistId)
    }
    private val playlistImportEngineDelegate: Lazy<PlaylistImportEngine> = lazy {
        PlaylistImportEngine.get(getApplication<Application>()).also { it.attach(playlistImportHost) }
    }
    private val playlistImportEngine by playlistImportEngineDelegate
    val playlistImport: PlaylistImportController get() = playlistImportEngine.controller
    val playlistExport: PlaylistExportController by lazy {
        PlaylistExportController(viewModelScope, getApplication<Application>().applicationContext, listenBrainzLibrary)
    }
    internal val playlistSync: PlaylistSyncController by lazy {
        PlaylistSyncController(viewModelScope, getApplication<Application>().applicationContext, playlistStore, { _state.value.languageCode }) { playlistId ->
            loadPlaylists()
            viewModelScope.launch { refreshOpenPlaylist(playlistId) }
        }
    }
    private val videoSectionMetadata = VideoSectionMetadataController(viewModelScope, application)
    private val levyraContext: Context get() = getApplication<Application>().applicationContext
    private val networkStore by lazy { LevyraNetworkStore(levyraContext) }
    val autoEqCatalog: StateFlow<AutoEqCatalogUiState> get() = equalizer.autoEqCatalog
    private val mixChaptersRepository = MixChaptersRepository()
    private val _sectionLoop = MutableStateFlow<SectionLoopState>(SectionLoopState.Off)
    val sectionLoop: StateFlow<SectionLoopState> = _sectionLoop.asStateFlow()
    private val _mixChapters = MutableStateFlow<MixChapterList?>(null)
    val mixChapters: StateFlow<MixChapterList?> = _mixChapters.asStateFlow()
    private val _showMixChapters = MutableStateFlow(false)
    val showMixChapters: StateFlow<Boolean> = _showMixChapters.asStateFlow()
    private val _showSmartAudioProfiles = MutableStateFlow(false)
    val showSmartAudioProfiles: StateFlow<Boolean> = _showSmartAudioProfiles.asStateFlow()
    private val _showAutoMixStudio = MutableStateFlow(false)
    val showAutoMixStudio: StateFlow<Boolean> = _showAutoMixStudio.asStateFlow()
    private val jamBridge = object : JamPlayerBridge {
        override fun snapshot(): JamPlaybackSnapshot = jamPlaybackSnapshot()

        override suspend fun applyRemoteState(state: JamSessionState) = applyJamRemoteState(state)

        override suspend fun applyAction(action: JamAction) = applyJamAction(action)
    }
    private val jamController: JamController get() = jamSession.jamController
    private val relayBridge = object : RelayPlayerBridge {
        override fun snapshot(): RelayPlayerState = relayPlaybackSnapshot()

        override fun execute(command: RelayCommand) = applyRelayCommand(command)

        override fun adopt(tracks: List<Track>, session: RelaySession) = adoptRelaySession(tracks, session)

        override fun release(maxQueue: Int): RelaySession? = releaseRelaySession(maxQueue)

        override fun resume() {
            if (!_state.value.isPlaying && _state.value.currentTrack != null) togglePlayLocal()
        }

        override fun libraryTracks(): List<Track> = _state.value.localLibrary.catalog.songs

        override fun acceptsRemoteControl(): Boolean = _state.value.jam.role != JamRole.Guest
    }
    private var relayQueueSource: List<Track>? = null
    private var relayQueueSnapshot: List<RelayTrack> = emptyList()
    private val sharedMediaResolver = SharedMediaResolver(
        providerRouter = providerRouter,
        sharedPlaylistTracks = { playlist, languageCode ->
            playlistImporter.resolveSharedPlaylistTracks(playlist, languageCode)
        }
    )
    private val returnYoutubeDislikeRepository = ReturnYoutubeDislikeRepository()
    private val youtubeCommentsRepository = YoutubeCommentsRepository()
    private val moodEngine = MoodEngine()
    private val lyricsEngine = LyricsEngine()
    private val localIntelligence = LevyraLocalIntelligence()
    private val backupManager = LevyraBackupManager(application.applicationContext)
    private val player = LevyraPlayer(application.applicationContext)
    private val playbackWarmup = PlaybackWarmup(application.applicationContext)
    private val adaptivePlaybackPolicy = AdaptivePlaybackPolicy(application.applicationContext)
    private val chartWarmupCompact: Boolean by lazy {
        val manager = application.getSystemService(android.app.ActivityManager::class.java)
        manager == null || application.isMemoryConstrainedDevice() || manager.memoryClass <= CHART_WARMUP_COMPACT_HEAP_MB
    }
    private val queueEngine = PersistentQueueEngine.get(application.applicationContext)
    private val localLibrary = LocalLibraryRepository.get(application.applicationContext)
    private val preferredLocalAudio = PreferredLocalAudio.get(application.applicationContext)
    private val offlineExporter = OfflineAudioExporter(application.applicationContext, resolver)
    private val downloadQualityProbe = DownloadQualityProbe(resolver)
    private val _downloadsFolderRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val downloadsFolderRequests: SharedFlow<Unit> = _downloadsFolderRequests.asSharedFlow()
    private val favoritesStore = FavoritesStore(application.applicationContext)
    private val favoriteMutationMutex = Mutex()
    private val smartOfflineSettingsMutationMutex = Mutex()
    private val smartOfflineSettingsMutationId = AtomicLong()
    @Volatile private var pendingSmartOfflineSettings: LevyraSmartOfflineSettings? = null
    private val recommendationFeedbackMutationMutex = Mutex()
    private val followedArtistsStore = FollowedArtistsStore(application.applicationContext)
    private val speedDialStore = SpeedDialStore(application.applicationContext)
    private val speedDialLoaded = CompletableDeferred<Unit>()
    private val speedDialArtworkAttempted = HashSet<String>()
    private var speedDialArtworkJob: Job? = null
    private val excludedArtistsStore = com.luc4n3x.levyra.data.ExcludedArtistsStore(application.applicationContext)
    private val recommendationFeedbackStore =
        com.luc4n3x.levyra.data.RecommendationFeedbackStore(application.applicationContext)
    private val playlistStore = com.luc4n3x.levyra.data.PlaylistStore(application.applicationContext)
    private val savedPlaylistsStore = com.luc4n3x.levyra.data.SavedPlaylistsStore(database.savedPlaylistsDao())
    val savedPlaylists: StateFlow<List<com.luc4n3x.levyra.domain.SavedPlaylist>> = savedPlaylistsStore.observe()
        .catch { error -> Timber.w(error, "Saved playlists load failed"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val personalCollections = PersonalCollectionsController(application.applicationContext, viewModelScope)
    val storyPosts = StoryPostsController(application.applicationContext, viewModelScope)
    val playlistStudio = PlaylistStudioController(
        scope = viewModelScope,
        gateway = PlaylistStudioStoreGateway(application.applicationContext, playlistStore) { playlistId ->
            loadPlaylists()
            viewModelScope.launch { refreshOpenPlaylist(playlistId) }
        }
    )
    val mixLab = MixLabController(
        scope = viewModelScope,
        gateway = object : MixLabGateway {
            override suspend fun candidatePool(): List<MixLabCandidate> {
                val current = _state.value
                return MixLabCandidateSource.assemble(
                    favorites = current.favorites,
                    homeSections = current.homeSections,
                    charts = current.charts,
                    followedArtistsStore = followedArtistsStore,
                    listeningPulseStore = listeningPulseStore
                )
            }

            override suspend fun exclusions(): ArtistExclusions = _state.value.artistExclusions

            override suspend fun canonicalSources(): List<Track> = _state.value.favorites + _state.value.charts

            override suspend fun saveAsPlaylist(name: String, tracks: List<Track>): String {
                val playlist = playlistStore.createForStudio(name, tracks)
                createPlaylistTag(MIX_LAB_PLAYLIST_TAG, assignToPlaylistId = playlist.id)
                return playlist.id
            }

            override fun onSaved(playlistId: String) {
                loadPlaylists()
                viewModelScope.launch { refreshOpenPlaylist(playlistId) }
            }
        }
    )
    private val moodEvidenceSource = com.luc4n3x.levyra.feature.moodjourney.MoodEvidenceSource(
        com.luc4n3x.levyra.feature.moodjourney.MoodEditorialGateway(
            categories = { repository.moodCategories(MOOD_JOURNEY_EDITORIAL_LANGUAGE) },
            playlists = { params ->
                repository.moodPlaylists(params, MOOD_JOURNEY_EDITORIAL_LANGUAGE, 6)
                    .map { com.luc4n3x.levyra.feature.moodjourney.EditorialPlaylistRef(it.playlistId, it.title) }
            },
            tracks = { playlistId -> repository.playlist(playlistId, _state.value.languageCode, 60)?.tracks.orEmpty() }
        )
    )

    private val moodStyleSource = com.luc4n3x.levyra.feature.moodjourney.MoodStyleSource(
        com.luc4n3x.levyra.feature.moodjourney.MoodStyleGateway(
            applePlaylists = { genre ->
                com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository.get(getApplication<Application>())
                    .genre(genre, "", MOOD_JOURNEY_APPLE_STOREFRONT, MOOD_JOURNEY_EDITORIAL_LANGUAGE)
                    ?.shelves.orEmpty().flatMap { it.items }
                    .filter { it.kind == com.luc4n3x.levyra.data.apple.AppleCatalogItemKind.Playlist }
                    .map { com.luc4n3x.levyra.feature.moodjourney.EditorialPlaylistRef(it.id, it.title) }
            },
            appleTracks = { playlistId ->
                com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository.get(getApplication<Application>())
                    .playlist(MOOD_JOURNEY_APPLE_STOREFRONT, playlistId, MOOD_JOURNEY_EDITORIAL_LANGUAGE)?.tracks.orEmpty()
            },
            categories = { repository.moodCategories(MOOD_JOURNEY_EDITORIAL_LANGUAGE) },
            playlists = { params ->
                repository.moodPlaylists(params, MOOD_JOURNEY_EDITORIAL_LANGUAGE, 60)
                    .map { com.luc4n3x.levyra.feature.moodjourney.EditorialPlaylistRef(it.playlistId, it.title) }
            },
            searchPlaylists = { query ->
                repository.searchPlaylistsPage(query, MOOD_JOURNEY_EDITORIAL_LANGUAGE).items
                    .map { com.luc4n3x.levyra.feature.moodjourney.EditorialPlaylistRef(it.playlistId.ifBlank { it.browseId.removePrefix("VL") }, it.title) }
            },
            tracks = { playlistId -> repository.playlist(playlistId, _state.value.languageCode, 60)?.tracks.orEmpty() }
        )
    )

    val moodJourney = MoodJourneyController(
        scope = viewModelScope,
        gateway = object : MoodJourneyGateway {
            override suspend fun libraryTracks(): List<MoodJourneyLibraryTrack> {
                val current = _state.value
                val favorites = current.favorites.map { MoodJourneyLibraryTrack(it, 1f) }
                val recent = current.recentListens.map { MoodJourneyLibraryTrack(it, 0.6f) }
                val playlists = current.playlists.asSequence().flatMap { it.tracks.asSequence() }
                    .take(MOOD_JOURNEY_PLAYLIST_LIMIT).map { MoodJourneyLibraryTrack(it, 0.4f) }.toList()
                val home = current.homeSections.flatMap { it.tracks }.map { MoodJourneyLibraryTrack(it, 0.1f) }
                return favorites + recent + playlists + home
            }

            override suspend fun editorialEvidence(): com.luc4n3x.levyra.feature.moodjourney.MoodEditorialEvidence = moodEvidenceSource.load()

            override suspend fun styleShelf(style: com.luc4n3x.levyra.domain.MoodStyle): com.luc4n3x.levyra.feature.moodjourney.MoodStyleShelf =
                moodStyleSource.load(style)

            override suspend fun exclusions(): ArtistExclusions = _state.value.artistExclusions

            override suspend fun saveAsPlaylist(name: String, tracks: List<Track>): String =
                playlistStore.createForStudio(name, tracks).id

            override fun onSaved(playlistId: String) {
                loadPlaylists()
                viewModelScope.launch { refreshOpenPlaylist(playlistId) }
            }
        },
        store = MoodJourneyCurveStore(application.applicationContext.getSharedPreferences(MOOD_JOURNEY_PREFERENCES, android.content.Context.MODE_PRIVATE))
    )

    private val preferences = LevyraPreferences(application.applicationContext)
    private val _qobuzEnabled = MutableStateFlow(preferences.qobuzEnabled())
    val qobuzEnabled: StateFlow<Boolean> = _qobuzEnabled.asStateFlow()
    val playlistTrackSorts: StateFlow<Map<String, String>> = preferences.playlistTrackSortsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    private val profilePhotoStore = ProfilePhotoStore(application.applicationContext)
    private val audioSettingsPersistence = AudioSettingsPersistenceCoordinator(preferences::setAudioSettings)
    private val homeSnapshotCache = LevyraHomeSnapshotCache(application.applicationContext)
    private val smartMusicProfileStore = LevyraSmartMusicProfileStore(application.applicationContext)
    private val smartOrbitStore = SmartOrbitStore(application.applicationContext)
    private val listeningPulseStore = ListeningPulseStore(application.applicationContext)
    private val externalCredentialStore = com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore(application.applicationContext)
    private val lastFmScrobbling = com.luc4n3x.levyra.feature.scrobbling.LastFmScrobbleProvider(externalCredentialStore)
    private val listenBrainzScrobbling = com.luc4n3x.levyra.feature.scrobbling.ListenBrainzScrobbleProvider(externalCredentialStore)
    private val listenBrainzLibrary by lazy { com.luc4n3x.levyra.feature.scrobbling.ListenBrainzLibrary(listenBrainzScrobbling::token) }
    private val _lastFmPlaylists = MutableStateFlow(LastFmPlaylistsState())
    private var lastFmRefreshJob: Job? = null
    private var lastFmImportJob: Job? = null
    val lastFmPlaylists: StateFlow<LastFmPlaylistsState> = _lastFmPlaylists.asStateFlow()
    private val lastFmSitePlaylists by lazy { com.luc4n3x.levyra.feature.scrobbling.LastFmSitePlaylists(application) }
    private val _listenBrainzPlaylists = MutableStateFlow(ListenBrainzPlaylistsState())
    private var listenBrainzRefreshJob: Job? = null
    val listenBrainzPlaylists: StateFlow<ListenBrainzPlaylistsState> = _listenBrainzPlaylists.asStateFlow()
    private val youtubeMusicHistory = com.luc4n3x.levyra.data.youtubemusic.YoutubeMusicHistoryProvider(
        application.applicationContext,
        videoId = { track -> youtubePlayableTrack(track)?.videoUrl?.let(::youtubeVideoId) }
    )
    private val scrobbling = com.luc4n3x.levyra.feature.scrobbling.ScrobblingCoordinator(
        providers = listOf(lastFmScrobbling, listenBrainzScrobbling, youtubeMusicHistory),
        queue = com.luc4n3x.levyra.feature.scrobbling.OfflineScrobbleQueue(
            database.pendingScrobblesDao(),
            listOf(lastFmScrobbling, listenBrainzScrobbling)
        ),
        scheduleRetry = { com.luc4n3x.levyra.feature.scrobbling.ScrobbleQueueScheduler.schedule(application) }
    )
    private val listeningPulseEngine = ListeningPulseEngine()
    private val listeningRecapRepository = ListeningRecapRepository(listeningPulseStore)
    private val startupSmartProfile = smartMusicProfileStore.load()
    private val startupSettings = preferences.snapshot()
    private val startupExploreDiscovery = preferences.loadExploreDiscovery(startupSettings.languageCode)
    private val startupChartRegion = ChartsCatalog.startupRegion(
        storedRegionId = preferences.chartRegionId(),
        deviceCountry = Locale.getDefault().country,
        languageCode = startupSettings.languageCode
    )
    private val vaultRuntimeState = preferences.vaultRuntimeState()
    private val startupMoods = moodEngine.moodsForLanguage(startupSettings.languageCode)
    private val _integrationAuthorizationUrls = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val integrationAuthorizationUrls = _integrationAuthorizationUrls.asSharedFlow()
    private val _state = MutableStateFlow(
        LevyraUiState(
            moods = startupMoods,
            tastes = moodEngine.tastesForLanguage(startupSettings.languageCode),
            quickPickSeeds = LevyraStartupCatalog.quickPickSeeds(startupSettings.languageCode),
            chartRegions = ChartsCatalog.regions,
            selectedChartId = startupChartRegion.id,
            selectedMood = startupMoods.firstOrNull(),
            isSearching = false,
            embeddedMetadataWriterReady = offlineExporter.embeddedMetadataWriterReady,
            smartProfile = startupSmartProfile,
            audioNormalization = startupSettings.audioNormalization,
            audioSettings = startupSettings.audioSettings,
            lyricsTranslationEnabled = startupSettings.lyricsTranslationEnabled,
            lyricsStudioSettings = startupSettings.lyricsStudioSettings,
            homeStudioSettings = startupSettings.homeStudioSettings,
            interfaceSettings = startupSettings.interfaceSettings,
            downloadSettings = startupSettings.downloadSettings,
            smartOfflineSettings = startupSettings.smartOfflineSettings,
            backupSettings = startupSettings.backupSettings,
            automationSettings = startupSettings.automationSettings,
            lastBackupAtMs = vaultRuntimeState.first,
            backupLocationUri = vaultRuntimeState.second.takeIf { it.isNotBlank() },
            playbackDiagnostics = resolver.playbackDiagnostics(),
            recognitionAvailable = LevyraRecognitionCenter.isAvailable,
            exploreCategories = startupExploreDiscovery?.categories.orEmpty(),
            exploreCategoryArtwork = startupExploreDiscovery?.artwork.orEmpty().withDistinctArtwork()
        )
    )
    private val equalizer = EqualizerController(viewModelScope, levyraContext, _state) { updateAudioSettings(it) }
    private val _smartListening = MutableStateFlow(
        SmartListeningUiState(
            motionControlSettings = startupSettings.motionControlSettings,
            motionSensorCapability = MotionGestureController.inspectCapability(application),
            gentleWakeSettings = startupSettings.gentleWakeSettings,
            gentleWakeReliability = GentleWakeScheduler.reliabilityStatus(application),
            sleepWithMusicSettings = startupSettings.sleepWithMusicSettings,
            morningResumeSnapshot = startupSettings.morningResumeSnapshot
        )
    )
    val smartListening: StateFlow<SmartListeningUiState> = _smartListening.asStateFlow()
    private val searchController = SearchController(
        scope = viewModelScope,
        uiState = _state,
        application = application,
        preferences = preferences,
        repository = repository,
        artistRepository = artistRepository,
        providerRouter = providerRouter,
        editorialChartsRepository = editorialChartsRepository,
        moodEngine = moodEngine,
        adaptivePlaybackPolicy = adaptivePlaybackPolicy,
        calculateSmartScore = ::calculateSmartScore,
        mergeTracks = ::mergeTracks,
        prefetchTop = { tracks, count -> prefetchTop(tracks, count) }
    )
    private val automationMutationMutex = kotlinx.coroutines.sync.Mutex()
    private var sharedMediaJob: Job? = null
    private val musicRecognition = MusicRecognitionUiController(
        viewModelScope,
        _state,
        levyraContext,
        repository
    )
    private val jamSession = JamSessionController(viewModelScope, _state, preferences, jamBridge)
    private val relaySession = RelaySessionController(viewModelScope, application, preferences, relayBridge)
    val relayState: StateFlow<RelayState> = relaySession.state
    private var networkTestJob: Job? = null
    private var playJob: Job? = null
    private var resolvingToPlay = false
    private var liveRadioSkipJob: Job? = null
    private var modeSwitchJob: Job? = null
    private var audioModeOrigin: Track? = null
    private var streamRecoveryJob: Job? = null
    private var alternateModePrefetchJob: Job? = null
    private val videoController = VideoModeController(
        viewModelScope,
        _state,
        player,
        preferences,
        resolver,
        providerRouter,
        repository,
        queueEngine,
        VideoSourceChoiceStore(
            application.applicationContext.getSharedPreferences(VideoSourceChoiceStore.PREFERENCES, android.content.Context.MODE_PRIVATE)
        ),
        isLocalPlaybackTrack = { track -> isLocalPlaybackTrack(track) },
        audioModeOrigin = { audioModeOrigin }
    )
    val videoSources: StateFlow<VideoSourceUiState> = videoController.videoSources
    private val audioVersionController = AudioVersionController(viewModelScope) { query ->
        repository.searchYoutubeVideoEvidence(query, AUDIO_VERSION_SEARCH_LIMIT, languageCode = "en")
    }
    val audioVersions: StateFlow<AudioVersionUiState> = audioVersionController.state
    private var youtubeEngagementJob: Job? = null
    private var youtubeDislikeJob: Job? = null
    private val youtubeEngagementGeneration = AtomicLong(0L)
    private val youtubeComments = YoutubeCommentsController(
        viewModelScope,
        _state,
        youtubeEngagementGeneration,
        youtubeCommentsRepository
    )
    private var prefetchJob: Job? = null
    private var videoPrefetchTarget = AtomicReference<String?>(null)
    private var advancedPrefetchJob: Job? = null
    private val _offlineTransfers = MutableStateFlow(OfflineTransferState())
    val offlineTransfers: StateFlow<OfflineTransferState> = _offlineTransfers.asStateFlow()
    private var advancedPrefetchKey: AdvancedPrefetchKey? = null
    private var chartEnrichJob: Job? = null
    private var chartArtworkJob: Job? = null
    private var sleepTimerCollectorJob: Job? = null
    private var similarSongsSeedJob: Job? = null
    private var similarSongsJob: Job? = null
    private var similarSongsSeedIdentity: String = ""
    private val similarSongsGeneration = AtomicLong(0L)
    private var sponsorJob: Job? = null
    private var sectionLoopJob: Job? = null
    private var listPrefetchJob: Job? = null
    private val appUpdates = AppUpdateController(viewModelScope, _state, appUpdateRepository)
    private val artistProfiles = ArtistProfileController(
        viewModelScope,
        _state,
        levyraContext,
        artistRepository,
        queueEngine,
        followedArtistsStore,
        refreshArtistMotion = { profile, keepCurrent -> refreshArtistMotionArtwork(profile, keepCurrent) },
        refreshQueuePrefetch = { refreshQueuePrefetch() },
        applyFollowedArtists = { artists -> applyFollowedArtists(artists) },
        loadReleaseRadar = { loadReleaseRadar() }
    )
    private val albumDetailController = AlbumDetailController(
        scope = viewModelScope,
        uiState = _state,
        application = application,
        repository = repository,
        artistRepository = artistRepository,
        favoritesStore = favoritesStore,
        favoriteMutationMutex = favoriteMutationMutex,
        hasInternetCapableNetwork = ::hasInternetCapableNetwork,
        mergeTracks = ::mergeTracks,
        refreshAlbumMotionArtwork = ::refreshAlbumMotionArtwork,
        recordSmartAlbumOpen = ::recordSmartAlbumOpen,
        refreshOfficialMetadataBatch = { tracks, limit -> refreshOfficialMetadataBatch(tracks, limit) },
        clearTrackDislikes = { tracks -> favoritesController.clearTrackDislikes(tracks) },
        refreshForgottenFavorites = { favoritesController.refreshForgottenFavorites() }
    )
    private val playlistLibrary = PlaylistLibraryController(
        scope = viewModelScope,
        context = levyraContext,
        uiState = _state,
        playlistStore = playlistStore,
        savedPlaylistsStore = savedPlaylistsStore,
        savedPlaylists = savedPlaylists,
        providerRouter = providerRouter,
        importEngine = playlistImportEngineDelegate,
        playlistSyncProvider = { playlistSync },
        carryFavorite = { original, replacement -> favoritesController.carryFavorite(original, replacement) },
        removeSpeedDialPin = { key -> removeSpeedDialPin(key) },
        mutateSpeedDial = { transform -> mutateSpeedDial(transform) },
        clearPlayerReturnDetail = { playerReturnDetail = null }
    )
    private var chartsJob: Job? = null
    private var chartPrefetchJob: Job? = null
    private var chartMemoryWarmJob: Job? = null
    private var chartCatalogPrimeJob: Job? = null
    private var radarJob: Job? = null
    private var releaseNotificationSettingsJob: Job? = null
    private val radioHost = object : RadioHost {
        override val smartOrbitPool: SmartOrbitPool get() = this@LevyraViewModel.smartOrbitPool

        override fun isLocalPlaybackTrack(track: Track): Boolean = this@LevyraViewModel.isLocalPlaybackTrack(track)

        override fun lyricsNetworkProfile(): LyricsNetworkProfile = this@LevyraViewModel.lyricsNetworkProfile()

        override fun rememberRelatedCandidates(seed: Track, related: List<Track>) =
            this@LevyraViewModel.rememberRelatedCandidates(seed, related)

        override suspend fun freshDiscoveryCandidates(
            candidates: List<Track>,
            minimumFresh: Int,
            unavailableIds: () -> Set<String>
        ): List<Track> = this@LevyraViewModel.freshDiscoveryCandidates(candidates, minimumFresh, unavailableIds)

        override fun smartRankingProfile(bonusScores: Map<String, Int>): ListeningSignalProfile? =
            this@LevyraViewModel.smartRankingProfile(bonusScores)

        override fun syncAdvancedQueuePrefetch() = this@LevyraViewModel.syncAdvancedQueuePrefetch()

        override fun startResolve(track: Track) = this@LevyraViewModel.startResolve(track)

        override fun rejectGuestLocalMutation(): Boolean = jamController.rejectGuestLocalMutation()

        override fun playFrom(list: List<Track>, track: Track, loopOnCompletion: Boolean) =
            this@LevyraViewModel.playFrom(list, track, loopOnCompletion = loopOnCompletion)
    }
    private val radio = RadioController(viewModelScope, _state, queueEngine, repository, listeningPulseStore, radioHost)
    private var sponsorSegments: List<SponsorSegment> = emptyList()
    private var offlineSponsorPlayback: Pair<PlaybackTicket, String>? = null
    private val sponsorSkipTracker = SponsorBlockSkipOnceTracker()
    private val tabBackStack = TabBackStack()

    private sealed interface DetailPage {
        data class AlbumPage(val detail: AlbumDetail) : DetailPage
        data class ArtistPage(val profile: ArtistProfile, val listStateKey: String) : DetailPage
        data class PlaylistPage(val playlistId: String) : DetailPage
    }

    private val detailBackStack = ArrayDeque<DetailPage>()

    private class DetailFlags(
        val showAlbum: Boolean,
        val showArtist: Boolean,
        val albumLoading: Boolean,
        val artistLoading: Boolean
    )

    private class PlayerReturnDetail(
        val flags: DetailFlags,
        val openPlaylistId: String?,
        val playlistHitPreview: PlaylistHitPreview?,
        val detailReturnTarget: DetailReturnTarget,
        val backStack: List<DetailPage>
    )

    private var playerReturnDetail: PlayerReturnDetail? = null

    private fun pushDetailPage(page: DetailPage) {
        detailBackStack.addLast(page)
        while (detailBackStack.size > 12) {
            detailBackStack.removeFirst()
        }
    }

    private fun nextArtistListStateKey(browseId: String): String {
        val stableBrowseId = browseId.trim()
        return if (stableBrowseId.isNotBlank()) {
            "browse:$stableBrowseId"
        } else {
            "fallback:${artistListStateGeneration.incrementAndGet()}"
        }
    }

    private fun restoreDetailPage(): Boolean {
        val page = detailBackStack.removeLastOrNull() ?: return false
        when (page) {
            is DetailPage.AlbumPage -> {
                _state.update {
                    it.copy(
                        showAlbum = true,
                        albumLoading = false,
                        albumError = null,
                        albumDetail = page.detail,
                        albumMotionArtwork = null,
                        showArtist = false,
                        artistLoading = false,
                        artistError = null,
                        artistMotionArtwork = null,
                        detailReturnTarget = DetailReturnTarget.None
                    )
                }
                refreshAlbumMotionArtwork(page.detail)
            }
            is DetailPage.ArtistPage -> {
                _state.update {
                    it.copy(
                        showArtist = true,
                        artistLoading = false,
                        artistError = null,
                        artistProfile = page.profile,
                        artistMotionArtwork = null,
                        artistListStateKey = page.listStateKey,
                        artistRequestName = page.profile.name,
                        showAlbum = false,
                        albumLoading = false,
                        albumError = null,
                        albumMotionArtwork = null,
                        detailReturnTarget = DetailReturnTarget.None
                    )
                }
                refreshArtistMotionArtwork(page.profile)
                artistProfiles.startArtistLore(page.profile)
            }
            is DetailPage.PlaylistPage -> {
                val cached = _state.value.playlists.firstOrNull { it.id == page.playlistId }
                _state.update {
                    it.copy(
                        openPlaylist = cached,
                        showAlbum = false,
                        albumLoading = false,
                        albumError = null,
                        albumMotionArtwork = null,
                        showArtist = false,
                        artistLoading = false,
                        artistError = null,
                        artistMotionArtwork = null,
                        detailReturnTarget = DetailReturnTarget.None
                    )
                }
                viewModelScope.launch {
                    val fresh = playlistStore.load(page.playlistId)
                    _state.update { current ->
                        if (current.openPlaylist?.id == page.playlistId || (cached == null && !current.showAlbum && !current.showArtist)) {
                            current.copy(openPlaylist = fresh)
                        } else {
                            current
                        }
                    }
                }
            }
        }
        return true
    }
    private val playbackGeneration = PlaybackGenerationGuard()
    private val lyricsController = LyricsController(
        scope = viewModelScope,
        uiState = _state,
        context = application,
        repository = repository,
        lyricsRepository = lyricsRepository,
        playbackGeneration = playbackGeneration,
        queueEngine = queueEngine,
        adaptivePlaybackPolicy = adaptivePlaybackPolicy,
        localIntelligence = localIntelligence,
        lyricsNetworkProfile = ::lyricsNetworkProfile
    )
    val lyricsPhraseSearch: StateFlow<LyricsPhraseSearchUiState> = lyricsController.phraseSearch
    private val motionArtwork = MotionArtworkController(
        scope = viewModelScope,
        uiState = _state,
        context = application,
        motionArtworkEngine = motionArtworkEngine,
        playbackGeneration = playbackGeneration,
        queueEngine = queueEngine,
        isLocalPlaybackTrack = ::isLocalPlaybackTrack,
        samePlayableTrack = ::samePlayableTrack
    )
    private val playRequestId: Long
        get() = playbackGeneration.currentGeneration
    private var streamTransitionId: Long = 0L
    private var pendingSeekMs: Long = 0L
    private var queueIndex: Int = -1
    private var loopCurrentQueueOnCompletion: Boolean = false
    private var queueSpaceJob: Job? = null
    private var queuePlaylistExportJob: Job? = null
    private var queuePlaylistExportGeneration: Long = 0L
    private var consecutiveUnavailableLocalSkips: Int = 0
    private val playbackFailureGuard = ConsecutivePlaybackFailureGuard()
    private val collectionSkipTimestamps = ArrayDeque<Long>()
    private val localLibrarySortFlow = MutableStateFlow(
        startupSettings.interfaceSettings.librarySort to startupSettings.interfaceSettings.librarySortDirection
    )
    private var samplesPlaybackSession: SamplesPlaybackSession? = null
    private val samplesFeedHost = object : SamplesFeedHost {
        override fun samplesSessionTrack(): Track? = samplesPlaybackSession?.currentTrack

        override fun enhanceVideoSection(
            videos: List<Track>,
            languageCode: String,
            requestGeneration: Long,
            publish: (List<Track>) -> Unit
        ) = videoSectionMetadata.enhance(videos, isCurrent = {
            val current = _state.value
            musicVideosRequestGeneration == requestGeneration &&
                current.languageCode == languageCode && current.interfaceSettings.enhanceVideoMetadata
        }, publish = publish)
    }
    private val samples = SamplesController(viewModelScope, _state, preferences, shortsRepository, shortsCache, samplesFeedHost)
    private val liveRadioHost = object : LiveRadioHost {
        override var streamRecoveryJob: Job?
            get() = this@LevyraViewModel.streamRecoveryJob
            set(value) {
                this@LevyraViewModel.streamRecoveryJob = value
            }

        override fun hasInternetCapableNetwork(): Boolean = this@LevyraViewModel.hasInternetCapableNetwork()

        override fun updateWidget() = this@LevyraViewModel.updateWidget()
    }
    private val liveRadio = LiveRadioController(viewModelScope, application, _state, player, queueEngine, liveRadioHost)
    private val liveRadioRepository: RadioRepository get() = liveRadio.liveRadioRepository
    internal val favoriteRadioStations get() = liveRadio.favoriteRadioStations
    private var deferredPlaybackStartSideEffectsKey: String? = null
    private var resumeShortcutJob: Job? = null
    private var pendingResumeJob: Job? = null
    private var exitingApplication = false
    private val queueRestored = CompletableDeferred<Unit>()
    private val personalOrbit = PersonalOrbitController(
        viewModelScope,
        _state,
        queueEngine,
        smartOrbitStore,
        freshDiscoveryCandidates = { candidates, minimumFresh -> freshDiscoveryCandidates(candidates, minimumFresh) }
    )
    private val listeningSignals: com.luc4n3x.levyra.domain.ListeningSignalProfile? get() = personalOrbit.listeningSignals
    private val smartOrbitPool: SmartOrbitPool get() = personalOrbit.smartOrbitPool
    private val smartOrbitDiscoveries: List<Track> get() = personalOrbit.smartOrbitDiscoveries
    private val relatedCandidateCache = LinkedHashMap<String, List<Track>>(RELATED_CANDIDATE_CACHE_SEEDS * 2, 0.75f, true)
    @Volatile private var freshDiscoveryFavorites: Pair<List<Track>, FavoriteMembership>? = null
    private val listeningSession = ListeningSessionController(
        viewModelScope,
        _state,
        scrobbling,
        listeningPulseStore,
        listeningRecapRepository,
        artistRepository,
        repository,
        database,
        lookupGenre = { track -> officialMetadata.appleGenre(track) },
        refreshListeningPulse = { refreshListeningPulse() },
        playFrom = { tracks, track -> playFrom(tracks, track) },
        playDownloaded = { download -> playDownloaded(download) }
    )
    private val lastFmAuthorizationLock = Mutex()
    private var listeningPulseRefreshJob: Job? = null
    private var lastPlaybackSaveJob: Job? = null
    private var podcastProgressSaveJob: Job? = null
    private var lastListeningPulseRefreshMs = 0L
    private val offlineDownloads = OfflineDownloadsController(
        viewModelScope,
        levyraContext,
        _state,
        _offlineTransfers,
        downloadedTracksDao,
        offlineDownloadTasksDao,
        offlineExporter,
        downloadQualityProbe,
        object : OfflineDownloadsHost {
            override fun cleanUserError(error: Throwable): String = this@LevyraViewModel.cleanUserError(error)

            override fun cleanUserError(message: String?): String = this@LevyraViewModel.cleanUserError(message)

            override fun recordSmartDownload(track: Track) = this@LevyraViewModel.recordSmartDownload(track)

            override fun playOfflineQueue(tracks: List<Track>, startIndex: Int) =
                this@LevyraViewModel.playOfflineQueue(tracks, startIndex)
        }
    )
    val downloadQualityPicker: StateFlow<DownloadQualityPickerState?> = offlineDownloads.downloadQualityPicker
    val pendingBatchCancel: StateFlow<BatchDownload?> = offlineDownloads.pendingBatchCancel
    private val favoritesController = FavoritesController(
        scope = viewModelScope,
        uiState = _state,
        application = application,
        favoritesStore = favoritesStore,
        favoriteMutationMutex = favoriteMutationMutex,
        recommendationFeedbackMutationMutex = recommendationFeedbackMutationMutex,
        recommendationFeedbackStore = recommendationFeedbackStore,
        excludedArtistsStore = excludedArtistsStore,
        queueEngine = queueEngine,
        listeningPulseStore = listeningPulseStore,
        offlineDownloads = offlineDownloads,
        skipCurrentTrackIfNewlyAvoided = ::skipCurrentTrackIfNewlyAvoided,
        recordSmartFavorite = ::recordSmartFavorite
    )
    private val contentFilter = ContentFilterController(
        scope = viewModelScope,
        application = application,
        queueEngine = queueEngine,
        repository = PlaybackContentFilterRepository.get(application),
        currentTrack = { _state.value.currentTrack },
        languageCode = { _state.value.languageCode },
        skipCurrentTrack = ::skipCurrentFilteredTrack
    )
    val contentFilterState = contentFilter.state
    private val officialMetadata = OfficialMetadataController(
        viewModelScope,
        application,
        _state,
        officialArtworkRepository,
        repository,
        queueEngine,
        favoritesStore,
        playlistStore,
        preferences,
        searchController.engine,
        object : OfficialMetadataHost {
            override val smartOrbitDiscoveries: List<Track> get() = this@LevyraViewModel.smartOrbitDiscoveries
            override val exploreCache: ConcurrentHashMap<String, List<Track>> get() = this@LevyraViewModel.exploreCache

            override fun homeStartupWorkPlan(): HomeStartupWorkPlan = this@LevyraViewModel.homeStartupWorkPlan()

            override suspend fun awaitHomeUiIdle(plan: HomeStartupWorkPlan) =
                this@LevyraViewModel.awaitHomeUiIdle(plan)

            override fun smartOrbitExclusion(): (Track) -> Boolean = this@LevyraViewModel.smartOrbitExclusion()

            override fun searchAlbumDeduplicationKey(album: AlbumHit): String =
                this@LevyraViewModel.searchAlbumDeduplicationKey(album)

            override fun persistHomeSnapshot() = this@LevyraViewModel.persistHomeSnapshot()
        }
    )

    private val chartsRequestGeneration = AtomicLong(0L)
    private val artistListStateGeneration = AtomicLong(0L)
    private val chartsByRegion = java.util.concurrent.ConcurrentHashMap<String, List<Track>>()
    private val chartsFreshAt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun chartsCacheKey(languageCode: String, regionId: String): String = "$languageCode/$regionId"

    private fun isChartCacheFresh(cacheKey: String, now: Long = System.currentTimeMillis()): Boolean {
        val cachedAt = chartsFreshAt[cacheKey] ?: return false
        return chartsByRegion[cacheKey].orEmpty().isNotEmpty() && now - cachedAt < CHART_CACHE_FRESH_MS
    }
    private val homeFeed = HomeFeedController(
        viewModelScope,
        application,
        _state,
        preferences,
        repository,
        artistRepository,
        listeningPulseStore,
        youtubeCommentsRepository,
        homeSnapshotCache,
        moodEngine,
        adaptivePlaybackPolicy,
        object : HomeFeedHost {
            override fun applyDeviceOfflineState(offline: Boolean) = this@LevyraViewModel.applyDeviceOfflineState(offline)

            override fun ensureMusicVideosLoaded() = this@LevyraViewModel.ensureMusicVideosLoaded()

            override fun ensureExploreVideosLoaded() = this@LevyraViewModel.ensureExploreVideosLoaded()

            override fun loadCharts(regionId: String) = this@LevyraViewModel.loadCharts(regionId)

            override fun prefetchTop(tracks: List<Track>, count: Int, respectHomeScroll: Boolean) =
                this@LevyraViewModel.prefetchTop(tracks, count, respectHomeScroll = respectHomeScroll)

            override fun refreshOfficialMetadataBatch(tracks: List<Track>, limit: Int, deferUntilHomeIdle: Boolean) =
                this@LevyraViewModel.refreshOfficialMetadataBatch(tracks, limit, deferUntilHomeIdle)

            override fun albumRecommendationSeeds(state: LevyraUiState): List<AlbumRecommendationSeed> =
                this@LevyraViewModel.albumRecommendationSeeds(state)

            override fun instantAlbumRecommendations(state: LevyraUiState): List<AlbumHit> =
                this@LevyraViewModel.instantAlbumRecommendations(state)

            override fun instantAlbumRecommendationsFromTracks(
                primary: List<Track>,
                secondary: List<Track>,
                limit: Int,
                profile: SmartMusicProfile
            ): List<AlbumHit> = this@LevyraViewModel.instantAlbumRecommendationsFromTracks(
                primary = primary,
                secondary = secondary,
                limit = limit,
                profile = profile
            )

            override fun rankAlbumRecommendations(
                remote: List<AlbumHit>,
                instant: List<AlbumHit>,
                state: LevyraUiState,
                limit: Int
            ): List<AlbumHit> = this@LevyraViewModel.rankAlbumRecommendations(
                remote = remote,
                instant = instant,
                state = state,
                limit = limit
            )

            override fun calculateSmartScore(queue: List<Track>): Int = this@LevyraViewModel.calculateSmartScore(queue)
        }
    )

    private fun homeStartupWorkPlan(): HomeStartupWorkPlan = homeFeed.homeStartupWorkPlan()

    fun setHomeViewport(scrollInProgress: Boolean, atTop: Boolean) = homeFeed.setHomeViewport(scrollInProgress, atTop)

    fun onHomeEntered(atTop: Boolean) = homeFeed.onHomeEntered(atTop)

    fun onHomeLeft() = homeFeed.onHomeLeft()

    private suspend fun awaitHomeUiIdle(plan: HomeStartupWorkPlan = homeStartupWorkPlan()) = homeFeed.awaitHomeUiIdle(plan)

    val state: StateFlow<LevyraUiState> = _state.asStateFlow()
    val localModeEnabled: StateFlow<Boolean> = com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.enabled
    val customLyricsDraft: StateFlow<CustomLyricsDraft?> = lyricsController.customDraft
    private val backupVault = BackupVaultController(
        viewModelScope,
        levyraContext,
        preferences,
        backupManager,
        _state,
        cleanUserError = { error -> cleanUserError(error) },
        afterRestore = { refreshAfterRestore() }
    )
    val vaultSyncFile: StateFlow<VaultSyncFileState> = backupVault.syncFile
    private val appearance = AppearanceSettingsController(viewModelScope, _state, preferences, startupSettings)
    val miniPlayerStudio: StateFlow<MiniPlayerStudioState> = appearance.miniPlayerStudio
    val navigationStudio: StateFlow<NavigationStudioState> = appearance.navigationStudio
    val customThemes: StateFlow<List<LevyraCustomTheme>> = appearance.customThemes
    private val _termsRequired = MutableStateFlow(legalTermsRequired(preferences.termsAcceptedVersion()))
    val termsRequired: StateFlow<Boolean> = _termsRequired.asStateFlow()
    private val _onboardingArtwork = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val onboardingArtwork: StateFlow<Map<String, List<String>>> = _onboardingArtwork.asStateFlow()
    private val onboardingArtworkJobs = mutableMapOf<String, Job>()
    private val onboardingArtworkGate = Semaphore(ONBOARDING_ARTWORK_PARALLELISM)
    private var onboardingArtworkLanguage: String? = null
    val playerController get() = player.controller

    init {
        val startupLocalMode = com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.initialize(application)
        observeMixChapters()
        viewModelScope.launch {
            searchController.engine.state.collect(::applySearchSnapshot)
        }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { profilePhotoStore.current() }
            if (stored != null) {
                _state.update {
                    it.copy(profilePhotoPath = stored.absolutePath, profilePhotoVersion = stored.lastModified())
                }
            }
        }
        viewModelScope.launch {
            preferences.lyricsLatencyProfilesFlow.collect { profiles ->
                _state.update { state -> state.copy(lyricsLatencyProfiles = profiles) }
            }
        }
        appearance.observePreferences()
        viewModelScope.launch {
            preferences.lyricsProviderOrderingFlow.collect { ordering ->
                _state.update { state -> state.copy(lyricsProviderOrdering = ordering) }
            }
        }
        viewModelScope.launch {
            preferences.videoQualityTargetFlow.collect { target ->
                _state.update { state -> state.copy(videoQualityTarget = target) }
            }
        }
        com.luc4n3x.levyra.feature.motion.MotionArtworkNetworkPolicy.updateWifiOnly(
            startupSettings.interfaceSettings.motionArtworkWifiOnly
        )
        viewModelScope.launch(Dispatchers.IO) {
            applyAutomationSettings(startupSettings.automationSettings, persist = false)
            GentleWakeScheduler.apply(application, startupSettings.gentleWakeSettings)
            GentleWakeScheduler.scheduleMorningResumePrompt(application, startupSettings.morningResumeSnapshot)
        }
        viewModelScope.launch(Dispatchers.IO) {
            com.luc4n3x.levyra.feature.recognition.LevyraRecognitionCenter.restoreAudD(
                getApplication<Application>().applicationContext
            )
            musicRecognition.resetCollector()
            val audDConfigured = LevyraRecognitionCenter.isFallbackConfigured
            val storedNetwork = networkStore.settings()
            val hasProxyPassword = networkStore.hasProxyPassword()
            val storedJamName = preferences.jamDisplayName()
            _state.update {
                it.copy(
                    lastFmAccount = lastFmScrobbling.accountName(),
                    lastFmAuthorizationPending = !lastFmScrobbling.isConfigured() && lastFmScrobbling.pendingToken() != null,
                    listenBrainzConfigured = listenBrainzScrobbling.isConfigured(),
                    audDConfigured = audDConfigured,
                    recognitionAvailable = LevyraRecognitionCenter.isAvailable,
                    recognitionDeviceCaptureSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    networkSettings = storedNetwork,
                    networkProxyPasswordSet = hasProxyPassword,
                    jamDisplayName = storedJamName
                )
            }
        }
        musicRecognition.observeHistory()
        favoritesController.observeFavoriteStore()
        jamSession.observeJamState()
        if (!startupLocalMode) {
            relaySession.startIfActivated()
        }
        observeSimilarSongsSeed()
        observeConnectivity()
        val startupFavorites = viewModelScope.async {
            val favorites = favoriteMutationMutex.withLock {
                try {
                    val stored = favoritesStore.loadSuspending()
                    val storedTimestamps = favoritesStore.loadTimestampsSuspending()
                    _state.update {
                        it.copy(
                            favorites = stored,
                            favoriteIds = stored.map { fav -> fav.id }.toSet(),
                            favoriteTimestamps = storedTimestamps
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Timber.w(error, "Startup favorites load failed")
                }
                _state.value.favorites
            }
            favoritesController.refreshForgottenFavorites()
            favorites
        }
        val settings = startupSettings
        val repairedRecentSearches = LevyraPersonalOrbit.repairStoredHistory(settings.recentSearches)
        val instantSnapshot = homeSnapshotCache.load(settings.languageCode)
        val cachedHomeSections = instantSnapshot?.homeSections?.takeIf { it.isNotEmpty() } ?: preferences.loadHomeSections(settings.languageCode)
        val startupHomeSections = LevyraStartupCatalog.repairHomeSections(
            cachedHomeSections.ifEmpty { LevyraStartupCatalog.homeSections(settings.languageCode) },
            settings.languageCode
        )
        val startupHomeTracks = startupHomeSections.flatMap { it.tracks }.distinctBy { it.id }
        val startupHomeArtists = instantSnapshot?.homeArtists
            .orEmpty()
            .filter { artist ->
                artist.name.isNotBlank() &&
                    artist.browseId.isNotBlank() &&
                    artist.thumbnailUrl.isNotBlank() &&
                    artist.officialArtwork
            }
            .distinctBy { it.browseId.lowercase() }
            .take(HOME_ARTIST_SHELF_SIZE)
        val snapshotCharts = instantSnapshot
            ?.takeIf { it.chartRegionId == startupChartRegion.id }
            ?.charts
            .orEmpty()
        val cachedCharts = snapshotCharts.ifEmpty {
            preferences.loadChartTracks(settings.languageCode, startupChartRegion.id)
        }
        val startupCharts = LevyraStartupCatalog.repairTracks(cachedCharts, settings.languageCode)
        if (startupCharts.isNotEmpty()) {
            chartsByRegion[chartsCacheKey(settings.languageCode, startupChartRegion.id)] = startupCharts
        }
        val startupResonanceTracks = instantSnapshot?.resonanceTracks.orEmpty()
        val startupResonanceUpdatedAt = instantSnapshot?.resonanceUpdatedAt ?: 0L
        val startupResonanceComments = instantSnapshot?.resonanceComments.orEmpty()
        val rawCachedOrbitTracks = LevyraStartupCatalog.repairTracks(
            settings.personalOrbitTracks
                .ifEmpty { instantSnapshot?.personalOrbit.orEmpty() }
                .ifEmpty { preferences.loadPersonalOrbitTracks(settings.languageCode) },
            settings.languageCode
        )
        val cachedOrbitTracks = rawCachedOrbitTracks.take(LevyraPersonalOrbit.DISPLAY_LIMIT)
        val initialTracks = mergeTracks(cachedOrbitTracks + repairedRecentSearches, startupHomeTracks + startupCharts)
        val startupAlbums = preferences.loadHomeAlbums(settings.languageCode)
        val initialQueue = moodEngine.buildQueue(startupMoods.firstOrNull(), initialTracks)
        val restoredTrack = settings.lastTrack
            ?.copy(streamUrl = "", videoStreamUrl = "")
            ?.let(LevyraPersonalOrbit::withoutVideoArtwork)
            ?.takeUnless { startupLocalMode && !com.luc4n3x.levyra.data.locallibrary.isLocalModePlayableTrack(it) }
        pendingSeekMs = settings.lastPositionMs.coerceAtLeast(0L)
        resolver.setAudioQuality(settings.audioQuality)
        _state.update {
            it.copy(
                recentSearches = repairedRecentSearches,
                personalOrbitTracks = cachedOrbitTracks,
                homeSections = startupHomeSections,
                homeAlbums = startupAlbums,
                homeArtists = startupHomeArtists,
                homeResonanceTracks = startupResonanceTracks,
                homeResonanceUpdatedAt = startupResonanceUpdatedAt,
                homeResonanceComments = startupResonanceComments,
                homeArtistsLoading = startupHomeArtists.isEmpty(),
                homeAlbumsLoading = startupAlbums.isEmpty(),
                tracks = initialTracks,
                queue = initialQueue,
                searchResults = initialTracks.take(12),
                charts = startupCharts,
                selectedChartId = startupChartRegion.id,
                isSearching = false,
                isLoadingCharts = startupCharts.isEmpty(),
                cacheReport = repository.cacheReport(),
                userName = settings.userName,
                languageCode = settings.languageCode,
                animationsEnabled = settings.animationsEnabled && !adaptivePlaybackPolicy.current(videoMode = false).lowRam,
                motionArtworkEnabled = settings.motionArtworkEnabled,
                dynamicColor = settings.dynamicColor,
                sponsorBlockEnabled = settings.sponsorBlock,
                skipSilence = settings.skipSilence,
                audioQuality = settings.audioQuality,
                highQualityAudioMode = preferences.highQualityAudioMode(),
                audioNormalization = settings.audioNormalization,
                audioSettings = settings.audioSettings,
                lyricsTranslationEnabled = settings.lyricsTranslationEnabled,
                playbackSpeed = settings.audioSettings.playbackSpeed,
                themePreset = settings.themePreset,
                themeAccent = settings.themeAccent,
                showOnboarding = !settings.onboarded,
                youtubeMusicIntroPending = settings.onboarded && !preferences.youtubeMusicIntroSeen(),
                currentTrack = restoredTrack,
                positionMs = pendingSeekMs,
                durationMs = restoredTrack?.durationMs ?: 0L,
                lyrics = emptyList()
            )
        }
        val startupTrackRanking = viewModelScope.async(Dispatchers.Default) {
            val favorites = startupFavorites.await()
            val startupOrbitSeed = mergeTracks(rawCachedOrbitTracks + repairedRecentSearches + favorites, startupHomeTracks + startupCharts)
            val rankedOrbit = LevyraPersonalOrbit.build(
                currentTrack = null,
                recentSearches = repairedRecentSearches,
                favorites = favorites,
                tracks = startupOrbitSeed,
                homeSections = startupHomeSections,
                charts = startupCharts,
                cachedOrbit = rawCachedOrbitTracks,
                limit = LevyraPersonalOrbit.DISPLAY_LIMIT,
                languageCode = settings.languageCode
            )
            val rankedTracks = mergeTracks(rankedOrbit + repairedRecentSearches + favorites, startupHomeTracks + startupCharts)
            _state.update { current ->
                if (current.recentSearches !== repairedRecentSearches || current.favorites !== favorites) return@update current
                current.copy(
                    personalOrbitTracks = if (current.personalOrbitTracks === cachedOrbitTracks) rankedOrbit else current.personalOrbitTracks,
                    tracks = if (current.tracks === initialTracks) rankedTracks else current.tracks
                )
            }
            rankedOrbit to rankedTracks
        }
        viewModelScope.launch(Dispatchers.Default) {
            val (rankedOrbit, rankedTracks) = startupTrackRanking.await()
            val favorites = startupFavorites.await()
            val instantAlbums = instantAlbumRecommendationsFromTracks(
                primary = repairedRecentSearches + favorites,
                secondary = rankedOrbit + rankedTracks,
                limit = HOME_ALBUM_RECOMMENDATION_LIMIT,
                profile = startupSmartProfile
            )
            val rankedAlbums = rankAlbumRecommendations(
                remote = startupAlbums,
                instant = instantAlbums,
                state = LevyraUiState(
                    languageCode = settings.languageCode,
                    recentSearches = repairedRecentSearches,
                    personalOrbitTracks = rankedOrbit,
                    favorites = favorites,
                    homeSections = startupHomeSections,
                    charts = startupCharts,
                    tracks = rankedTracks,
                    smartProfile = startupSmartProfile
                ),
                limit = HOME_ALBUM_RECOMMENDATION_LIMIT
            ).ifEmpty { instantAlbums }
            _state.update { current ->
                if (current.recentSearches !== repairedRecentSearches || current.favorites !== favorites) return@update current
                current.copy(
                    homeAlbums = if (current.homeAlbums === startupAlbums) rankedAlbums else current.homeAlbums,
                    homeAlbumsLoading = if (current.homeAlbums === startupAlbums) rankedAlbums.isEmpty() else current.homeAlbumsLoading
                )
            }
        }
        if (repairedRecentSearches != settings.recentSearches) {
            viewModelScope.launch(Dispatchers.IO) {
                preferences.saveRecentSearches(repairedRecentSearches)
            }
        }
        viewModelScope.launch {
            val restoreTransitionId = streamTransitionId
            val fallbackQueue = restoredTrack
                ?.let { track -> (listOf(track) + initialQueue).distinctBy { playbackIdentity(it) } }
                .orEmpty()
            val fallbackIndex = restoredTrack
                ?.let { target -> fallbackQueue.indexOfFirst { samePlayableTrack(it, target) } }
                ?.takeIf { it >= 0 }
                ?: -1
            val restoredStation = withContext(Dispatchers.IO) {
                queueEngine.restore(
                    fallbackTracks = fallbackQueue,
                    fallbackIndex = fallbackIndex,
                    fallbackPositionMs = pendingSeekMs,
                    fallbackRepeatMode = RepeatMode.Off,
                    fallbackShuffleEnabled = false,
                    fallbackRadioEnabled = true
                )
                liveRadioRepository.playbackStation()
            }
            if (restoredStation != null && !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() && streamTransitionId == restoreTransitionId && !player.isPlaying) {
                selectLiveRadioStation(restoredStation, playWhenReady = false)
            }
            launch {
                queueEngine.state
                    .map { it.tracks }
                    .distinctUntilChanged()
                    .collectLatest { tracks -> refreshLocalQueueAvailability(tracks) }
            }
            queueEngine.state.collect { queueSnapshot ->
                val previousIndex = queueIndex
                queueIndex = queueSnapshot.currentIndex
                val currentPersisted = queueSnapshot.currentTrack
                val externalSelectionChanged = previousIndex != queueSnapshot.currentIndex
                if ((!_state.value.isPlaying || externalSelectionChanged) && !_state.value.isResolving && currentPersisted != null) {
                    pendingSeekMs = queueSnapshot.positionMs
                }
                val previousTrack = _state.value.currentTrack
                _state.update { current ->
                    val synchronizeCurrent = !current.isResolving && (!current.isPlaying || externalSelectionChanged)
                    val syncedCurrent = if (synchronizeCurrent) playbackTrackAfterQueueSync(current.currentTrack, currentPersisted) else current.currentTrack
                    val effectiveCurrent = if (
                        com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() &&
                        syncedCurrent != null &&
                        !isTrackAllowedInLocalMode(syncedCurrent, current)
                    ) {
                        null
                    } else {
                        syncedCurrent
                    }
                    current.copy(
                        queue = queueSnapshot.tracks,
                        activeQueueSpaceId = queueSnapshot.spaceId,
                        queueCurrentIndex = queueSnapshot.currentIndex,
                        queueUndoAvailable = queueSnapshot.undoAvailable,
                        queueHistoryCount = queueSnapshot.history.size,
                        repeatMode = queueSnapshot.repeatMode,
                        shuffleEnabled = queueSnapshot.shuffleEnabled,
                        radioEnabled = queueSnapshot.radioEnabled,
                        currentTrack = effectiveCurrent,
                        positionMs = if (effectiveCurrent == null) 0L else if (synchronizeCurrent) queueSnapshot.positionMs else current.positionMs,
                        durationMs = if (effectiveCurrent == null) 0L else if (synchronizeCurrent) currentPersisted?.durationMs ?: current.durationMs else current.durationMs
                    )
                }
                val syncedTrack = _state.value.currentTrack
                if (syncedTrack != null && queueSyncReplacedTrack(previousTrack, syncedTrack)) {
                    lyricsController.fetch(syncedTrack)
                    if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
                        _state.update {
                            it.copy(motionArtwork = null, motionArtworkLoading = it.animationsEnabled && !it.isVideoMode)
                        }
                        refreshMotionArtworkAround(syncedTrack)
                    }
                }
                queueRestored.complete(Unit)
            }
        }
        sleepTimerCollectorJob?.cancel()
        viewModelScope.launch {
            PlaybackService.gentleWakeRuntimeStateFlow.collect { runtimeState ->
                _smartListening.update { it.copy(gentleWakeRuntimeState = runtimeState) }
            }
        }
        viewModelScope.launch {
            preferences.morningResumeSnapshotFlow.collect { snapshot ->
                _smartListening.update { it.copy(morningResumeSnapshot = snapshot) }
            }
        }
        viewModelScope.launch {
            val radioStore = RadioStore(application)
            combine(
                radioStore.observeFavorites(),
                radioStore.observeCustomStations(),
                radioStore.observeRecent()
            ) { favorites, custom, recent ->
                (favorites + custom.filter(RadioStation::isCustom) + recent.sortedByDescending(RadioStation::lastPlayedAt))
                    .distinctBy { it.uuid }
            }.collect { stations ->
                _smartListening.update { it.copy(availableRadioStations = stations) }
            }
        }
        sleepTimerCollectorJob = viewModelScope.launch {
            PlaybackService.sleepTimerStateFlow.collect { timerState ->
                val countdown = timerState as? PlaybackSleepTimerState.Countdown
                _smartListening.update {
                    it.copy(
                        sleepTimerMode = countdown?.mode ?: PlaybackSleepTimerMode.CLASSIC,
                        sleepTimerTimbreSoftening = countdown?.timbreSoftening ?: false
                    )
                }
                _state.update { current ->
                    when (timerState) {
                        is PlaybackSleepTimerState.Disabled -> current.copy(
                            sleepTimerMinutes = 0,
                            sleepTimerEndOfTrack = false,
                            sleepTimerDeadlineElapsedRealtimeMs = 0L,
                            sleepTimerTotalMs = 0L,
                            sleepTimerFadeMs = 0L
                        )
                        is PlaybackSleepTimerState.Countdown -> current.copy(
                            sleepTimerMinutes = ((timerState.totalMs + 59_999L) / 60_000L).toInt(),
                            sleepTimerEndOfTrack = false,
                            sleepTimerDeadlineElapsedRealtimeMs = timerState.deadlineElapsedRealtimeMs,
                            sleepTimerTotalMs = timerState.totalMs,
                            sleepTimerFadeMs = timerState.fadeMs
                        )
                        is PlaybackSleepTimerState.EndOfTrack -> current.copy(
                            sleepTimerMinutes = 0,
                            sleepTimerEndOfTrack = true,
                            sleepTimerDeadlineElapsedRealtimeMs = 0L,
                            sleepTimerTotalMs = 0L,
                            sleepTimerFadeMs = 0L
                        )
                    }
                }
            }
        }
        player.setSkipSilence(settings.skipSilence)
        player.setPremiumAudioSettings(settings.audioSettings, settings.audioNormalization)
        player.setPlayback(settings.audioSettings.playbackSpeed, settings.audioSettings.pitch)
        player.onCompletion = { onTrackCompleted() }
        player.onRecoverableStreamError = { track, positionMs, videoMode, playWhenReady, errorMessage ->
            when {
                PlaybackService.gentleWakeRuntimeStateFlow.value.active -> Unit
                track.isLiveRadio() -> liveRadio.recoverLiveRadioStream(track, playWhenReady, errorMessage)
                else -> recoverPlaybackStream(track, positionMs, videoMode, playWhenReady, errorMessage)
            }
        }
        player.onVideoStall = { videoController.onVideoMidPlayStall() }
        VideoFrameDropMonitor.Shared.onSustainedFrameDrops = videoController.videoFrameDropHandler
        player.onUnavailableRemoteTrack = { track -> skipUnavailableCollectionTrack(track) }
        player.onPersonalCollectionError = { denial ->
            if (denial != null) {
                val message = com.luc4n3x.levyra.ui.i18n.LevyraPersonalCollectionCatalog.forCode(_state.value.languageCode)
                    .error(com.luc4n3x.levyra.data.collections.CollectionSyncError.from(denial))
                _state.update { it.copy(playerError = message) }
            }
        }
        player.onError = { errorMsg ->
            Timber.w("Player error: %s", errorMsg)
            val current = _state.value.currentTrack
            val liveRadioStation = _state.value.liveRadioStation
            if (current != null && current.isPreferredLocalSubstitute()) {
                val playbackIntended = _state.value.isPlaying || _state.value.isResolving
                restartFromOtherSource(current, _state.value.positionMs, playWhenReady = playbackIntended)
            } else if (current?.isLiveRadio() == true && liveRadioStation != null) {
                val playbackIntended = _state.value.isPlaying || _state.value.isResolving
                liveRadio.tryLiveRadioSiblingStream(liveRadioStation, playWhenReady = playbackIntended, errorMessage = errorMsg)
            } else if (current != null && streamCanFallBackToCopy(current, _state.value.isVideoMode)) {
                val playbackIntended = _state.value.isPlaying || _state.value.isResolving
                val requestId = playRequestId
                viewModelScope.launch {
                    val copyReady = preferredLocalAudio.fallsBackToCopy(current)
                    if (requestId != playRequestId) return@launch
                    if (copyReady || leavesUnplayableVersion(current, errorMsg)) {
                        restartFromOtherSource(current, _state.value.positionMs, playbackIntended)
                    } else {
                        publishPlayerError(current, errorMsg)
                    }
                }
            } else {
                publishPlayerError(current, errorMsg)
            }
        }
        liveRadio.observeNowPlaying()
        liveRadio.observeServiceStationChanges()
        viewModelScope.launch {
            try {
                val pins = speedDialStore.load()
                _state.update { it.copy(speedDialPins = pins) }
            } finally {
                speedDialLoaded.complete(Unit)
            }
            if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
                backfillSpeedDialArtistArtwork()
            }
        }
        val followedLoadGeneration = artistProfiles.followedArtistsGeneration
        viewModelScope.launch(Dispatchers.IO) {
            val followed = followedArtistsStore.load()
            withContext(Dispatchers.Main) {
                if (artistProfiles.followedArtistsGeneration == followedLoadGeneration) applyFollowedArtists(followed)
            }
        }
        startTicker()
        observeQueueSpaces()
        observeLocalLibrary()
        offlineDownloads.observeDownloads()
        observeSmartOfflineSettings()
        offlineDownloads.observeDownloadTasks()
        offlineDownloads.observeDownloadBatches()
        loadPlaylists()
        favoritesController.loadExcludedArtists()
        favoritesController.loadRecommendationFeedback()
        contentFilter.start()
        loadAmbientSettings()
        favoritesController.refreshForgottenFavorites()
        viewModelScope.launch(Dispatchers.Default) { officialMetadata.consumeOfficialMetadataQueue() }
        viewModelScope.launch(Dispatchers.IO) {
            val backfilled = listeningPulseStore.ensureLifetimeBackfill()
            if (backfilled) {
                listeningRecapRepository.invalidateCache()
                if (_state.value.showListeningRecap) {
                    withContext(Dispatchers.Main) {
                        refreshListeningRecap(force = true)
                    }
                }
                if (_state.value.listeningDnaPeriod == ListeningDnaPeriod.AllTime) {
                    listeningSession.refreshListeningDna(ListeningDnaPeriod.AllTime)
                }
            }
        }
        viewModelScope.launch {
            startupFavorites.await()
            while (listeningPulseRefreshJob?.isActive == true) listeningPulseRefreshJob?.join()
            refreshListeningPulse(force = true)
        }
        viewModelScope.launch {
            _state.first { !it.showOnboarding }
            if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
                localLibrary.startMediaStoreObserver()
                refreshLocalLibraryAccess()
            } else {
                scheduleColdStartRefresh(initialTracks)
            }
        }
        LevyraWidgetBridge.onToggle = { togglePlay() }
        LevyraWidgetBridge.onNext = { next() }
        LevyraWidgetBridge.onPrevious = { previous() }
        LevyraWidgetBridge.onTrackCompleted = { if (player.claimCompletion()) onTrackCompleted() }
        updateWidget()
        if (!startupLocalMode) {
            refreshHomeResonanceComments(startupResonanceTracks)
        }
    }

    private fun applyFollowedArtists(artists: List<FollowedArtist>) {
        val keys = buildSet {
            artists.forEach { artist ->
                if (artist.browseId.isNotBlank()) add(artist.browseId)
                add(artist.name.trim().lowercase())
            }
        }
        _state.update { it.copy(followedArtists = artists, followedArtistKeys = keys) }
    }

    fun toggleSpeedDialTrack(track: Track) {
        SpeedDial.song(track, System.currentTimeMillis())?.let(::toggleSpeedDialPin)
    }

    fun toggleSpeedDialAlbum(album: AlbumHit) {
        SpeedDial.album(album, System.currentTimeMillis())?.let(::toggleSpeedDialPin)
    }

    fun toggleSpeedDialArtist(name: String, browseId: String, artworkUrl: String) {
        SpeedDial.artist(name, browseId, artworkUrl, System.currentTimeMillis())?.let(::toggleSpeedDialPin)
    }

    fun toggleSpeedDialPlaylist(playlist: com.luc4n3x.levyra.domain.Playlist) {
        SpeedDial.playlist(playlist, System.currentTimeMillis())?.let(::toggleSpeedDialPin)
    }

    fun removeSpeedDialPin(key: String) = mutateSpeedDial { pins -> SpeedDial.remove(pins, key) }

    fun reorderSpeedDial(orderedKeys: List<String>) = mutateSpeedDial { pins -> SpeedDial.reorder(pins, orderedKeys) }

    fun openSpeedDialPin(pin: SpeedDialPin) {
        when (pin.kind) {
            SpeedDialKind.SONG -> pin.track?.let { track ->
                val current = _state.value
                if (!current.isVideoMode && current.currentTrack?.id == track.id) togglePlay() else playAudioFrom(listOf(track), track)
            }
            SpeedDialKind.ALBUM -> pin.album?.let(::openAlbum)
            SpeedDialKind.ARTIST -> openArtistReference(
                name = pin.title,
                browseId = SpeedDial.artistBrowseId(pin),
                artworkHint = pin.artworkUrl
            )
            SpeedDialKind.PLAYLIST -> openPlaylist(pin.targetId)
        }
    }

    private fun toggleSpeedDialPin(pin: SpeedDialPin) {
        mutateSpeedDial { pins -> SpeedDial.toggle(pins, pin) }
        if (pin.kind == SpeedDialKind.ARTIST && pin.artworkUrl.isBlank()) backfillSpeedDialArtistArtwork()
    }

    private fun backfillSpeedDialArtistArtwork() {
        if (speedDialArtworkJob?.isActive == true) return
        speedDialArtworkJob = viewModelScope.launch {
            speedDialLoaded.await()
            while (true) {
                val missing = SpeedDial.artistsMissingArtwork(_state.value.speedDialPins)
                    .filter { speedDialArtworkAttempted.add(it.key) }
                if (missing.isEmpty()) return@launch
                val found = LinkedHashMap<String, String>()
                missing.forEach { pin ->
                    val hits = runCatchingPreservingCancellation {
                        repository.searchArtistsPage(pin.title, _state.value.languageCode).items
                    }.getOrNull().orEmpty()
                    SpeedDial.matchingArtistArtwork(pin, hits)?.let { found[pin.key] = it }
                }
                if (found.isNotEmpty()) mutateSpeedDial { pins -> SpeedDial.withArtwork(pins, found) }
            }
        }
    }

    private fun pruneMissingLocalSpeedDialPins(localIds: Set<String>) {
        mutateSpeedDial { pins -> SpeedDial.withoutMissingLocalTracks(pins, localIds) }
    }

    private fun mutateSpeedDial(transform: (List<SpeedDialPin>) -> List<SpeedDialPin>) {
        viewModelScope.launch {
            speedDialLoaded.await()
            val before = _state.value.speedDialPins
            val after = SpeedDial.sanitize(transform(before))
            if (after == before) return@launch
            _state.update { it.copy(speedDialPins = after) }
            speedDialStore.save { _state.value.speedDialPins }
        }
    }

    fun toggleFollowArtist() {
        val profile = _state.value.artistProfile ?: return
        artistProfiles.toggleFollowArtist(profile.browseId, profile.name, profile.thumbnailUrl)
    }

    fun toggleFollowArtist(artist: ArtistHit) = artistProfiles.toggleFollowArtist(artist.browseId, artist.name, artist.thumbnailUrl)

    private var coldStartRefreshJob: Job? = null

    private fun scheduleColdStartRefresh(initialTracks: List<Track>) {
        val appContext = getApplication<Application>().applicationContext
        val orbitSeed = _state.value.personalOrbitTracks.take(LevyraPersonalOrbit.DISPLAY_LIMIT)
        val playbackPlan = adaptivePlaybackPolicy.current(videoMode = false)
        val playbackWarmPlan = StartupPlaybackWarmPolicy.create(
            lowRam = playbackPlan.lowRam,
            powerConstrained = playbackPlan.powerConstrained,
            preferredConcurrency = playbackPlan.concurrency
        )
        val startupPlan = homeStartupWorkPlan()
        val coldStartJob = SupervisorJob(viewModelScope.coroutineContext[Job])
        coldStartRefreshJob = coldStartJob
        val coldStartScope = viewModelScope + coldStartJob

        coldStartScope.launch(Dispatchers.IO) {
            delay(playbackWarmPlan.delayMs)
            awaitHomeUiIdle(startupPlan)
            resolver.warmNetwork()
            if (!playbackPlan.lowRam && !playbackPlan.powerConstrained) {
                resolver.warmPlaybackSecurity()
            }
            val hot = (orbitSeed.take(1) + initialTracks.take(playbackWarmPlan.trackCount))
                .filter { it.id.isNotBlank() || it.videoUrl.isNotBlank() || it.title.isNotBlank() }
                .distinctBy { playbackIdentity(it) }
                .take(playbackWarmPlan.trackCount)
            warmTracks(
                tracks = hot,
                concurrency = playbackWarmPlan.concurrency,
                delayStepMs = playbackPlan.staggerMs,
                prime = true,
                respectHomeScroll = true
            )
        }

        if (orbitSeed.isNotEmpty()) {
            coldStartScope.launch {
                delay(startupPlan.secondaryStartDelayMs)
                awaitHomeUiIdle(startupPlan)
                LevyraArtworkCache.preloadPriority(appContext, orbitSeed, LevyraPersonalOrbit.DISPLAY_LIMIT)
                warmPersistentOrbit(orbitSeed, LevyraPersonalOrbit.DISPLAY_LIMIT, persist = false)
            }
        }
        refreshMissingOfficialOrbitArtwork(orbitSeed, deferUntilHomeIdle = true)

        coldStartScope.launch {
            delay(startupPlan.homeFeedStartDelayMs)
            homeFeed.loadHomeFeed(deferUntilHomeIdle = true)
            homeFeed.homeFeedJob?.join()
            homeFeed.refreshHomeResonanceIfStale()
            homeFeed.refreshAppleTrendingQuickPicks()
        }
        coldStartScope.launch {
            delay(450L)
            prefetchChartRegions(_state.value.selectedChartId)
        }
        coldStartScope.launch {
            delay(1_200L)
            awaitHomeUiIdle(startupPlan)
            warmChartRegionMemoryCache()
        }
        coldStartScope.launch {
            if (_state.value.charts.isNotEmpty()) delay(350L)
            loadCharts(deferUntilHomeIdle = false)
        }
        coldStartScope.launch {
            delay(3_200L)
            awaitHomeUiIdle(startupPlan)
            checkForUpdates(silent = true)
            loadReleaseRadar(deferUntilHomeIdle = true)
        }
    }

    private fun warmPersistentOrbit(tracks: List<Track>, limit: Int, persist: Boolean = false) {
        val limited = tracks.take(limit.coerceAtLeast(1))
        val appContext = getApplication<Application>().applicationContext
        val languageCode = _state.value.languageCode
        viewModelScope.launch(Dispatchers.IO) {
            if (persist) preferences.savePersonalOrbitTracks(limited, languageCode)
            if (limited.isNotEmpty()) LevyraArtworkCache.cachePersistent(appContext, limited, limited.size)
        }
    }

    private fun persistHomeSnapshot() = homeFeed.persistHomeSnapshot()

    fun refreshHomeResonanceComments(tracks: List<Track> = _state.value.homeResonanceTracks) =
        homeFeed.refreshHomeResonanceComments(tracks)

    fun refreshHomeArtists() = homeFeed.refreshHomeArtists()

    private fun loadReleaseRadar(deferUntilHomeIdle: Boolean = false) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            radarJob?.cancel()
            return
        }
        radarJob?.cancel()
        val followed = _state.value.followedArtists
        if (followed.isEmpty()) {
            _state.update { it.copy(releaseRadar = emptyList(), similarArtists = emptyList()) }
            return
        }
        radarJob = viewModelScope.launch {
            val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val entries = mutableListOf<ReleaseRadarEntry>()
            val similar = LinkedHashMap<String, com.luc4n3x.levyra.domain.ArtistHit>()
            val startupPlan = homeStartupWorkPlan()
            val artistLimit = if (deferUntilHomeIdle) startupPlan.releaseRadarArtistCount else 8
            val releaseLimit = if (deferUntilHomeIdle) startupPlan.releasesPerArtist else 8
            followed.take(artistLimit).forEach { artist ->
                if (deferUntilHomeIdle) awaitHomeUiIdle(startupPlan)
                val profile = runCatching { artistRepository.profile(artist.browseId, artist.name) }.getOrNull() ?: return@forEach
                if (!isActive) return@launch
                (profile.albums + profile.singles).take(releaseLimit).forEach { release ->
                    val year = release.year.toIntOrNull()
                    entries += ReleaseRadarEntry(
                        artistName = profile.name,
                        artistBrowseId = profile.browseId,
                        release = release,
                        isFresh = year != null && year >= currentYear - 1
                    )
                }
                profile.relatedArtists.forEach { hit ->
                    val key = hit.name.trim().lowercase()
                    if (key !in _state.value.followedArtistKeys && !similar.containsKey(key)) {
                        similar[key] = hit
                    }
                }
            }
            if (deferUntilHomeIdle) awaitHomeUiIdle()
            val sorted = entries
                .distinctBy { it.release.browseId.ifBlank { "${it.artistName}|${it.release.title}" } }
                .sortedByDescending { it.release.year.toIntOrNull() ?: 0 }
                .take(20)
            val similarArtists = similar.values.take(12).toList()
            _state.update { current ->
                val nextRadar = sorted.ifEmpty { current.releaseRadar }
                val nextSimilarArtists = similarArtists.ifEmpty { current.similarArtists }
                if (current.releaseRadar == nextRadar && current.similarArtists == nextSimilarArtists) current
                else current.copy(releaseRadar = nextRadar, similarArtists = nextSimilarArtists)
            }
        }
    }

    fun playDailyFlow() {
        val snapshot = _state.value
        val pool = (snapshot.favorites + snapshot.recentSearches + snapshot.tracks)
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
        if (pool.isEmpty()) return
        val seed = System.currentTimeMillis() / 86_400_000L
        val flow = pool.shuffled(kotlin.random.Random(seed)).take(30)
        playFrom(flow, flow.first(), loopOnCompletion = true)
    }

    fun setThemePreset(value: String) = appearance.setThemePreset(value)

    fun setThemeAccent(value: Int) = appearance.setThemeAccent(value)

    fun saveCustomTheme(theme: LevyraCustomTheme, apply: Boolean) = appearance.saveCustomTheme(theme, apply)

    fun duplicateCustomTheme(id: String, suffix: String) = appearance.duplicateCustomTheme(id, suffix)

    fun deleteCustomTheme(id: String) = appearance.deleteCustomTheme(id)

    fun restoreDefaultTheme() = appearance.restoreDefaultTheme()

    fun openThemeStudio() = appearance.openThemeStudio()

    fun closeThemeStudio() = appearance.closeThemeStudio()

    fun openLyricsStudio() = appearance.openLyricsStudio()

    fun closeLyricsStudio() = appearance.closeLyricsStudio()

    fun setLyricsStudioSettings(settings: LevyraLyricsStudioSettings) = appearance.setLyricsStudioSettings(settings)

    fun resetLyricsStudioSettings() = appearance.resetLyricsStudioSettings()

    fun openHomeStudio() = appearance.openHomeStudio()

    fun closeHomeStudio() = appearance.closeHomeStudio()

    private val _homeComposition = MutableStateFlow(preferences.homeCompositionSettings())
    val homeComposition: StateFlow<com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings> = _homeComposition.asStateFlow()

    private val _hiddenHomePlaylists = MutableStateFlow(preferences.hiddenHomePlaylists())
    val hiddenHomePlaylists: StateFlow<List<HiddenHomePlaylist>> = _hiddenHomePlaylists.asStateFlow()

    private val _preferredAudioLanguage = MutableStateFlow(preferences.preferredAudioLanguage())
    val preferredAudioLanguage: StateFlow<String> = _preferredAudioLanguage.asStateFlow()
    private val playbackPreferences = PlaybackPreferencesController(
        scope = viewModelScope,
        uiState = _state,
        application = application,
        preferences = preferences,
        resolver = resolver,
        player = player,
        audioSettingsPersistence = audioSettingsPersistence,
        offlineDownloads = offlineDownloads,
        qobuzEnabled = _qobuzEnabled,
        preferredAudioLanguage = _preferredAudioLanguage,
        smartListening = _smartListening
    )

    fun setHomeCompositionSettings(settings: com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings) {
        val normalized = settings.normalized()
        if (normalized == _homeComposition.value) return
        _homeComposition.value = normalized
        preferences.setHomeCompositionSettings(normalized)
    }

    fun hideHomePlaylist(playlist: PlaylistHit) =
        saveHiddenHomePlaylists(HiddenHomePlaylists.add(_hiddenHomePlaylists.value, playlist))

    fun showHomePlaylist(id: String) = saveHiddenHomePlaylists(_hiddenHomePlaylists.value.filterNot { it.id == id })

    private fun saveHiddenHomePlaylists(hidden: List<HiddenHomePlaylist>) {
        _hiddenHomePlaylists.value = hidden
        preferences.setHiddenHomePlaylists(hidden)
    }

    fun setPreferredAudioLanguage(language: String) = playbackPreferences.setPreferredAudioLanguage(language)

    fun setHomeStudioSettings(settings: LevyraHomeStudioSettings) = appearance.setHomeStudioSettings(settings)

    fun openMiniPlayerStudio() = appearance.openMiniPlayerStudio()

    fun closeMiniPlayerStudio() = appearance.closeMiniPlayerStudio()

    fun setMiniPlayerStudioSettings(settings: LevyraMiniPlayerStudioSettings) = appearance.setMiniPlayerStudioSettings(settings)

    fun openNavigationStudio() = appearance.openNavigationStudio()

    fun closeNavigationStudio() = appearance.closeNavigationStudio()

    fun setNavigationStudioSettings(settings: LevyraNavigationStudioSettings) = appearance.setNavigationStudioSettings(settings)

    private fun widgetAccentColor(track: Track?): Int {
        if (track == null) return WIDGET_DEFAULT_ACCENT
        val cached = ArtworkPaletteCache.peek(
            ArtworkPaletteCache.key(
                trackId = track.id,
                thumbnailUrl = track.thumbnailUrl,
                largeThumbnailUrl = track.largeThumbnailUrl
            )
        )
        val start = cached?.start ?: track.accentStart
        return if (start == 0) WIDGET_DEFAULT_ACCENT else start
    }
    private fun updateWidget() {
        val snapshot = _state.value
        val track = snapshot.currentTrack
        LevyraWidgetCenter.update(
            getApplication<Application>().applicationContext,
            track?.title,
            track?.artist,
            track?.largeThumbnailUrl?.ifBlank { track.thumbnailUrl },
            snapshot.isPlaying,
            widgetAccentColor(track)
        )
    }


    private fun loadPlaylists() = playlistLibrary.loadPlaylists()

    fun setTrackFeedback(track: Track, kind: RecommendationFeedbackKind) =
        favoritesController.setTrackFeedback(track, kind)

    fun dislikeTracks(tracks: List<Track>) = favoritesController.dislikeTracks(tracks)

    private fun skipCurrentTrackIfNewlyAvoided(before: RecommendationFeedback, after: RecommendationFeedback) {
        val current = _state.value.currentTrack ?: return
        if (before.isExplicitlyAvoided(current) || !after.isExplicitlyAvoided(current)) return
        if (_state.value.jam.role == JamRole.Guest) return
        if (queueEngine.upcoming(1).isEmpty() && !queueEngine.state.value.radioEnabled) {
            pause()
            return
        }
        next()
    }

    private fun skipCurrentFilteredTrack() {
        if (_state.value.jam.isActive) return
        if (queueEngine.upcoming(1).isEmpty() && !queueEngine.state.value.radioEnabled) {
            pause()
            return
        }
        next()
    }

    fun setAiMusicFilterSettings(settings: AiMusicFilterSettings) = contentFilter.setSettings(settings)

    fun toggleBlockTrack(track: Track) = contentFilter.toggleBlock(track)

    fun unblockContentTrack(trackKey: String) = contentFilter.unblock(trackKey)

    fun setTrackAiLabel(track: Track, label: AiTrackLabel?) = contentFilter.setUserLabel(track, label)

    fun setAiRecordLabel(record: AiTrackRecord, label: AiTrackLabel?) = contentFilter.setRecordLabel(record, label)

    private fun contentFilterBlocksStart(track: Track): Boolean {
        if (_state.value.jam.isActive) return false
        if (queueEngine.contentFilterReason(track) == null) return false
        val engineCurrent = queueEngine.state.value.currentTrack ?: return false
        return playbackQueueIdentity(engineCurrent) == playbackQueueIdentity(track)
    }

    private fun loadAmbientSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = preferences.ambientSettings()
            withContext(Dispatchers.Main) {
                _state.update { it.copy(ambientSettings = settings) }
            }
        }
    }

    fun toggleExcludeArtist(browseId: String, name: String) = favoritesController.toggleExcludeArtist(browseId, name)

    fun includeArtist(artist: ExcludedArtist) = favoritesController.includeArtist(artist)

    fun setPlaylistHidden(playlistId: String, hidden: Boolean) = playlistLibrary.setPlaylistHidden(playlistId, hidden)

    fun createPlaylistTag(name: String, assignToPlaylistId: String? = null) =
        playlistLibrary.createPlaylistTag(name, assignToPlaylistId)

    fun renamePlaylistTag(tagId: String, name: String) = playlistLibrary.renamePlaylistTag(tagId, name)

    fun deletePlaylistTag(tagId: String) = playlistLibrary.deletePlaylistTag(tagId)

    fun setPlaylistTags(playlistId: String, tagIds: List<String>) = playlistLibrary.setPlaylistTags(playlistId, tagIds)

    fun openAmbient() {
        if (_state.value.showAmbient) return
        val position = livePlaybackPositionMs()
        _state.update {
            it.copy(
                showAmbient = true,
                activeLyric = lyricsEngine.currentLine(position, it.lyrics)
            )
        }
    }

    fun closeAmbient() {
        if (!_state.value.showAmbient) return
        _state.update { it.copy(showAmbient = false) }
    }

    fun updateAmbientSettings(settings: LevyraAmbientSettings) {
        val normalized = settings.normalized()
        _state.update { it.copy(ambientSettings = normalized) }
        viewModelScope.launch(Dispatchers.IO) { preferences.setAmbientSettings(normalized) }
    }

    fun createPlaylist(name: String, firstTrack: Track? = null) = playlistLibrary.createPlaylist(name, firstTrack)

    fun refreshYoutubeMusicImports() {
        loadPlaylists()
    }

    fun createPlaylistWithTracks(name: String, tracks: List<Track>) = playlistLibrary.createPlaylistWithTracks(name, tracks)

    fun openPlaylistImport(prefill: String? = null) = playlistImport.open(prefill)

    fun importPlaylistFile(uri: android.net.Uri) = playlistLibrary.importPlaylistFile(uri)

    fun replacePlaylistTrack(playlistId: String, original: Track, replacement: Track) =
        playlistLibrary.replacePlaylistTrack(playlistId, original, replacement)

    fun searchPlaylistReplacements(
        reference: Track,
        query: String,
        origin: com.luc4n3x.levyra.nexus.playlistimport.CandidateOrigin,
        onResult: (Result<List<Pair<com.luc4n3x.levyra.nexus.playlistimport.MatchEvaluation, Track>>>) -> Unit
    ) = playlistLibrary.searchPlaylistReplacements(reference, query, origin, onResult)

    fun cancelPlaylistReplacementSearch() = playlistLibrary.cancelReplacementSearch()

    fun playlistShareLink(playlist: com.luc4n3x.levyra.domain.Playlist): String? = playlistLibrary.playlistShareLink(playlist)

    fun importSharedPlaylist() {
        val preview = _state.value.sharedMediaPreview ?: return
        if (preview.request.kind != SharedMediaKind.LevyraPlaylist) return
        val payload = preview.request.sharedPlaylistPayload
        dismissSharedMedia()
        playlistImport.open("levyra://playlist?v=${LevyraPlaylistShareCodec.SCHEMA_VERSION}&d=$payload")
    }

    fun startMusicRecognition() = musicRecognition.startMicrophone()

    fun startDeviceRecognition() = musicRecognition.startDevice()

    fun openRecognition() = musicRecognition.open()

    fun closeRecognition() = musicRecognition.close()

    fun deleteRecognitionEntry(id: String) = musicRecognition.deleteEntry(id)

    fun clearRecognitionHistory() = musicRecognition.clearHistory()

    fun openRecognitionResult(entry: RecognitionHistoryEntry) = musicRecognition.openResult(entry)

    fun playRecognitionMatch() {
        val track = _state.value.recognitionMatch ?: return
        _state.update { it.copy(showRecognition = false) }
        play(track)
    }

    fun searchRecognitionResult(result: RecognitionResult) {
        val query = RecognitionSearchQuery.from(result)
        if (query.isBlank()) return
        _state.update { it.copy(showRecognition = false) }
        setQuery(query)
        searchNow(query)
    }

    fun cancelMusicRecognition() = musicRecognition.cancel()

    fun openJam() = jamSession.openJam()

    fun closeJam() = jamSession.closeJam()

    fun setJamDisplayName(value: String) = jamSession.setJamDisplayName(value)

    fun createJam(permission: JamGuestPermission, approvalRequired: Boolean = true) =
        jamSession.createJam(permission, approvalRequired)

    fun joinJam(code: String) = jamSession.joinJam(code)

    fun leaveJam() = jamSession.leaveJam()

    fun endJam() = jamSession.endJam()

    fun setJamPermission(permission: JamGuestPermission) = jamSession.setJamPermission(permission)

    fun removeJamParticipant(participantId: String, ban: Boolean = false) =
        jamSession.removeJamParticipant(participantId, ban)

    fun approveJamParticipant(participantId: String) = jamSession.approveJamParticipant(participantId)

    fun rejectJamParticipant(participantId: String) = jamSession.rejectJamParticipant(participantId)

    fun setJamSessionLocked(locked: Boolean) = jamSession.setJamSessionLocked(locked)

    fun setJamApprovalRequired(required: Boolean) = jamSession.setJamApprovalRequired(required)

    fun clearJamBans() = jamSession.clearJamBans()

    fun clearJamFailure() = jamSession.clearJamFailure()

    private fun jamPlaybackSnapshot(): JamPlaybackSnapshot {
        val current = _state.value
        return JamPlaybackSnapshot(
            queue = current.queue.take(JamSessionState.MAX_QUEUE_SIZE).map(::toJamTrack),
            currentIndex = current.queueCurrentIndex,
            currentMediaId = current.currentTrack?.id.orEmpty(),
            positionMs = player.positionMs.coerceAtLeast(0L),
            playWhenReady = current.isPlaying,
            shuffle = current.shuffleEnabled,
            repeatMode = current.repeatMode.ordinal
        )
    }

    private fun applyJamAction(action: JamAction) {
        when (action) {
            is JamAction.AddTrack -> addToQueueLocal(fromJamTrack(action.track))
            is JamAction.AddTracks -> {
                val tracks = action.tracks.map(::fromJamTrack)
                queueEngine.addLast(tracks)
                refreshQueuePrefetch()
                val strings = LevyraStrings.forCode(_state.value.languageCode)
                _state.update {
                    it.copy(offlineExportMessage = "${strings.addToQueue}: ${strings.formatTrackCount(tracks.size)}")
                }
            }
            is JamAction.PlayNextTracks -> {
                val tracks = action.tracks.map(::fromJamTrack)
                queueEngine.playNext(tracks)
                refreshQueuePrefetch()
                val strings = LevyraStrings.forCode(_state.value.languageCode)
                _state.update {
                    val message = if (tracks.size == 1) {
                        "${strings.playNext}: ${tracks.first().title}"
                    } else {
                        "${strings.playNext}: ${strings.formatTrackCount(tracks.size)}"
                    }
                    it.copy(offlineExportMessage = message)
                }
            }
            is JamAction.RemoveTrack -> {
                val index = _state.value.queue.indexOfFirst { it.id == action.trackId }
                if (index >= 0) removeFromQueueLocal(index)
            }
            is JamAction.SelectIndex -> queueEngine.select(action.index)?.let(::startResolve)
            is JamAction.SetPlayWhenReady -> if (_state.value.isPlaying != action.playWhenReady) togglePlayLocal()
            is JamAction.Seek -> seekToPositionMs(action.positionMs)
            JamAction.Next -> nextLocal()
            JamAction.Previous -> previousLocal()
        }
    }

    private fun applyJamRemoteState(state: JamSessionState) {
        if (_state.value.jam.isHost) return
        val desiredIds = state.queue.map(JamTrack::id)
        if (desiredIds.isEmpty()) {
            queueEngine.replace(emptyList(), -1, keepPlaybackModes = true, radioEnabled = false)
            closePlayer()
            return
        }
        val localIds = _state.value.queue.map(Track::id)
        val targetIndex = state.currentIndex.coerceIn(0, desiredIds.lastIndex)
        val predicted = JamPlaybackSync.predictedPositionMs(
            state = state,
            receivedAtElapsedMs = state.updatedAtElapsedMs,
            nowElapsedMs = SystemClock.elapsedRealtime()
        )
        queueEngine.setShuffle(state.shuffle)
        val repeatMode = RepeatMode.entries.getOrElse(state.repeatMode) { RepeatMode.Off }
        queueEngine.setRepeatMode(repeatMode)
        if (desiredIds != localIds) {
            val tracks = state.queue.map(::fromJamTrack)
            queueEngine.replace(
                tracks,
                targetIndex,
                positionMs = predicted,
                keepPlaybackModes = true,
                radioEnabled = false
            )
            pendingSeekMs = predicted
            startResolve(tracks[targetIndex], startPaused = !state.playWhenReady)
            return
        }
        if (targetIndex != _state.value.queueCurrentIndex) {
            queueEngine.select(targetIndex, positionMs = predicted)?.let { track ->
                pendingSeekMs = predicted
                startResolve(track, startPaused = !state.playWhenReady)
            }
            return
        }
        if (_state.value.isPlaying != state.playWhenReady) togglePlayLocal()
        if (JamPlaybackSync.shouldSeek(player.positionMs, predicted, state.playWhenReady)) {
            seekToPositionMs(predicted)
        }
    }

    private fun seekToPositionMs(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        queueEngine.updatePosition(target)
        _state.update { it.copy(positionMs = target) }
    }

    private fun routeJamAction(action: JamAction): Boolean = jamSession.routeJamAction(action)

    private fun relayPlaybackSnapshot(): RelayPlayerState {
        val current = _state.value
        if (relayQueueSource !== current.queue) {
            relayQueueSource = current.queue
            relayQueueSnapshot = current.queue.take(RelayPlayerState.MAX_QUEUE).map(::relayTrackOf)
        }
        return RelayPlayerState(
            track = current.currentTrack?.let(::relayTrackOf),
            playing = current.isPlaying,
            buffering = current.isResolving,
            positionMs = player.positionMs.coerceAtLeast(0L),
            durationMs = current.durationMs,
            shuffle = current.shuffleEnabled,
            repeat = RelayRepeat.fromOrdinal(current.repeatMode.ordinal),
            queue = relayQueueSnapshot,
            queueIndex = current.queueCurrentIndex
        )
    }

    private fun applyRelayCommand(command: RelayCommand) {
        val current = _state.value
        when (command) {
            RelayCommand.Play -> if (!current.isPlaying) togglePlayLocal()
            RelayCommand.Pause -> if (current.isPlaying) togglePlayLocal()
            RelayCommand.Next -> nextLocal()
            RelayCommand.Previous -> previousLocal()
            RelayCommand.ClearQueue -> closePlayer()
            is RelayCommand.Seek -> if (current.currentTrack?.isLiveRadio() != true) seekToPositionMs(command.positionMs)
            is RelayCommand.Shuffle -> if (current.shuffleEnabled != command.enabled) {
                queueEngine.setShuffle(command.enabled)
                refreshQueuePrefetch()
            }
            is RelayCommand.Repeat -> {
                val mode = RepeatMode.entries.getOrElse(command.mode.ordinal) { RepeatMode.Off }
                queueEngine.setRepeatMode(mode)
                refreshQueuePrefetch()
            }
            is RelayCommand.Jump -> if (command.index in current.queue.indices) queueEngine.select(command.index)?.let(::startResolve)
            is RelayCommand.Remove -> if (command.index in current.queue.indices) removeFromQueueLocal(command.index)
            is RelayCommand.Enqueue -> {
                val tracks = command.tracksFor(current.queue.map(::relayTrackOf)).map(::trackFromRelay)
                if (tracks.isNotEmpty()) {
                    if (command.next) queueEngine.playNext(tracks) else queueEngine.addLast(tracks)
                    refreshQueuePrefetch()
                }
            }
            is RelayCommand.Volume, is RelayCommand.PlayTracks, is RelayCommand.PlayLibrary -> Unit
        }
    }

    private fun adoptRelaySession(tracks: List<Track>, session: RelaySession) {
        if (tracks.isEmpty()) return
        val index = session.index.coerceIn(0, tracks.lastIndex)
        val position = session.positionMs.coerceAtLeast(0L)
        val repeatMode = RepeatMode.entries.getOrElse(session.repeat.ordinal) { RepeatMode.Off }
        queueEngine.setShuffle(session.shuffle)
        queueEngine.setRepeatMode(repeatMode)
        queueEngine.replace(tracks, index, positionMs = position, keepPlaybackModes = true, radioEnabled = false)
        pendingSeekMs = position
        startResolve(tracks[index], startPaused = !session.playing)
    }

    private fun releaseRelaySession(maxQueue: Int): RelaySession? {
        val current = _state.value
        val track = current.currentTrack ?: return null
        if (track.isLiveRadio() || current.isResolving || current.queue.isEmpty() ||
            current.queue.size > maxQueue || current.queueCurrentIndex !in current.queue.indices
        ) return null
        val playing = player.playWhenReady || current.isPlaying
        val session = RelaySession(
            tracks = current.queue.map(::relayTrackOf),
            index = current.queueCurrentIndex,
            positionMs = player.positionMs.coerceAtLeast(0L),
            playing = playing,
            shuffle = current.shuffleEnabled,
            repeat = RelayRepeat.fromOrdinal(current.repeatMode.ordinal)
        )
        if (playing) {
            pause()
            _state.update { it.copy(isPlaying = false) }
        }
        return session
    }

    fun activateRelay() = relaySession.activate()

    fun setRelayBrowsing(browsing: Boolean) = relaySession.setBrowsing(browsing)

    fun connectRelay(deviceId: String) = relaySession.connect(deviceId)

    fun disconnectRelay() = relaySession.disconnect()

    fun transferPlaybackTo(deviceId: String) = relaySession.transferTo(deviceId)

    fun takeRelayPlaybackHere() = relaySession.takeHere()

    fun sendRelayCommand(command: RelayCommand) = relaySession.command(command)

    fun decideRelayPairing(requestId: Long, approved: Boolean) = relaySession.decidePairing(requestId, approved)

    fun revokeRelayDevice(deviceId: String) = relaySession.revoke(deviceId)

    fun dismissRelayNotice(id: Long) = relaySession.dismissNotice(id)

    suspend fun relayLibrary(query: String, offset: Int, limit: Int): RelayLibraryPage? = relaySession.library(query, offset, limit)

    suspend fun relayArtwork(trackId: String): ByteArray? = relaySession.artwork(trackId)

    fun setRelayVisible(visible: Boolean) = relaySession.setVisible(visible)

    fun setRelayDeviceName(name: String) = relaySession.setDeviceName(name)

    fun updateNetworkSettings(settings: LevyraNetworkSettings, proxyPassword: String?) {
        val willHavePassword = when {
            proxyPassword == null -> _state.value.networkProxyPasswordSet
            proxyPassword.isEmpty() -> false
            else -> true
        }
        val errors = LevyraNetworkSettingsValidator.validate(settings, willHavePassword)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(networkErrors = errors) }
            return
        }
        val normalized = settings.normalized()
        _state.update { it.copy(networkErrors = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) {
            LevyraNetworkController.apply(levyraContext, normalized, proxyPassword)
            val stored = networkStore.settings()
            val hasPassword = networkStore.hasProxyPassword()
            _state.update {
                it.copy(
                    networkSettings = stored,
                    networkProxyPasswordSet = hasPassword,
                    networkTestOutcome = null
                )
            }
        }
    }

    fun testNetworkConfiguration(settings: LevyraNetworkSettings, proxyPassword: String?) {
        networkTestJob?.cancel()
        _state.update { it.copy(networkTesting = true, networkTestOutcome = null) }
        networkTestJob = viewModelScope.launch {
            val resolvedProxyPassword: String =
                proxyPassword ?: withContext(Dispatchers.IO) { networkStore.proxyPassword() }
            val outcome = runCatching { LevyraNetworkTester.test(settings, resolvedProxyPassword) }
                .getOrDefault(LevyraNetworkTestOutcome.UnknownError)
            _state.update { it.copy(networkTesting = false, networkTestOutcome = outcome) }
        }
    }

    fun clearNetworkTestOutcome() {
        _state.update { it.copy(networkTestOutcome = null, networkErrors = emptyList()) }
    }

    fun renamePlaylist(playlistId: String, name: String) = playlistLibrary.renamePlaylist(playlistId, name)

    fun deletePlaylist(playlistId: String) = playlistLibrary.deletePlaylist(playlistId)

    fun deletePlaylists(playlistIds: Collection<String>) = playlistLibrary.deletePlaylists(playlistIds)

    fun setPlaylistTrackSort(playlistId: String, sort: String?) {
        viewModelScope.launch { preferences.setPlaylistTrackSort(playlistId, sort) }
    }

    fun addToPlaylist(playlistId: String, track: Track) = playlistLibrary.addToPlaylist(playlistId, track)

    fun addTracksToPlaylist(playlistId: String, tracks: List<Track>) = playlistLibrary.addTracksToPlaylist(playlistId, tracks)

    fun addAlbumToPlaylist(playlistId: String, album: AlbumHit, tracks: List<Track>) =
        playlistLibrary.addAlbumToPlaylist(playlistId, album, tracks)

    fun createPlaylistWithAlbum(name: String, album: AlbumHit, tracks: List<Track>) =
        playlistLibrary.createPlaylistWithAlbum(name, album, tracks)

    fun removePlaylistItems(playlistId: String, items: List<com.luc4n3x.levyra.domain.PlaylistItem>) =
        playlistLibrary.removePlaylistItems(playlistId, items)

    fun reorderPlaylistItems(playlistId: String, orderedItems: List<com.luc4n3x.levyra.domain.PlaylistItem>) =
        playlistLibrary.reorderPlaylistItems(playlistId, orderedItems)

    fun openPlaylistAlbum(entry: com.luc4n3x.levyra.domain.PlaylistAlbumEntry) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        val playlistId = _state.value.openPlaylist?.id
        if (playlistId != null) pushDetailPage(DetailPage.PlaylistPage(playlistId))
        openAlbumInternal(entry.album, DetailReturnTarget.None)
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) = playlistLibrary.removeFromPlaylist(playlistId, trackId)

    fun removeTracksFromPlaylist(playlistId: String, tracks: List<Track>) = playlistLibrary.removeTracksFromPlaylist(playlistId, tracks)

    fun reorderPlaylist(playlistId: String, orderedTracks: List<Track>) = playlistLibrary.reorderPlaylist(playlistId, orderedTracks)

    fun openPlaylist(playlistId: String) = playlistLibrary.openPlaylist(playlistId)

    fun closePlaylist() = playlistLibrary.closePlaylist()

    fun openPlaylistStudio(playlistId: String? = null) {
        val snapshot = _state.value
        val draft = if (playlistId == null) {
            com.luc4n3x.levyra.domain.PlaylistStudioEdits.startNew()
        } else {
            val playlist = snapshot.openPlaylist?.takeIf { it.id == playlistId }
                ?: snapshot.playlists.firstOrNull { it.id == playlistId }
                ?: return
            com.luc4n3x.levyra.domain.PlaylistStudioEdits.startFrom(playlist)
        }
        playlistStudio.open(draft) {
            listOf(
                snapshot.favorites,
                snapshot.recentListens,
                snapshot.queue,
                snapshot.playlists.flatMap { it.tracks },
                snapshot.recentSearches
            )
        }
    }

    fun closePlaylistStudio() = playlistStudio.close()

    fun openMixLab(initialParams: com.luc4n3x.levyra.domain.MixLabParams = com.luc4n3x.levyra.domain.MixLabParams()) {
        mixLab.open(initialParams)
    }

    fun closeMixLab() = mixLab.close()

    fun openMoodJourney() = moodJourney.open()

    fun openMoodJourney(preset: com.luc4n3x.levyra.domain.MoodCurvePreset) {
        moodJourney.open()
        moodJourney.applyPreset(preset)
    }

    fun closeMoodJourney() = moodJourney.close()

    fun playMoodJourney() {
        val steps = moodJourney.session.value?.result?.steps.orEmpty()
        steps.firstOrNull()?.let { playMoodJourneyFrom(it.key) }
    }

    fun playMoodJourneyFrom(key: String) {
        val steps = moodJourney.session.value?.result?.steps.orEmpty()
        val start = steps.firstOrNull { it.key == key } ?: return
        playAudioFrom(steps.map { it.track }, start.track)
        openPlayerScreen()
    }

    fun addMoodJourneyToQueue() {
        val tracks = moodJourney.session.value?.result?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        addTracksToQueue(tracks)
    }

    fun playMixLabResult(shuffled: Boolean = false) {
        val tracks = mixLab.session.value?.result?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        val ordered = if (shuffled) tracks.shuffled() else tracks
        playFrom(ordered, ordered.first())
    }

    fun addMixLabResultToQueue() {
        val tracks = mixLab.session.value?.result?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        addTracksToQueue(tracks)
    }

    fun playPlaylist(
        playlistId: String,
        startTrackId: String? = null,
        arrange: (List<Track>) -> List<Track> = { it }
    ) {
        viewModelScope.launch {
            val pl = playlistStore.load(playlistId) ?: return@launch
            if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
                val snapshot = _state.value
                val localIds = localTrackIdSet(snapshot)
                val localTracks = arrange(
                    com.luc4n3x.levyra.data.locallibrary.localModePlaylistItems(pl.items()) { track ->
                        isTrackAllowedInLocalMode(track, snapshot, localIds)
                    }.flatMap { item ->
                        when (item) {
                            is com.luc4n3x.levyra.domain.PlaylistItem.Song -> listOf(item.track)
                            is com.luc4n3x.levyra.domain.PlaylistItem.Album -> item.entry.tracks
                        }
                    }
                )
                if (localTracks.isEmpty()) return@launch
                val start = startTrackId?.let { id -> localTracks.firstOrNull { it.id == id } } ?: localTracks.first()
                playLocalTracks(localTracks, start)
                return@launch
            }
            if (pl.albums.isEmpty()) {
                val tracks = arrange(pl.tracks)
                if (tracks.isEmpty()) return@launch
                val start = startTrackId?.let { id -> tracks.firstOrNull { it.id == id } } ?: autoplayStartTrack(tracks)
                playFrom(tracks, start, loopOnCompletion = true)
                return@launch
            }
            val items = withPlayableAlbums(pl).items()
            val startKey = startTrackId?.let { id ->
                items.firstOrNull { it is com.luc4n3x.levyra.domain.PlaylistItem.Song && it.track.id == id }?.key
            }
            playPlaylistPlan(items, startKey, shuffle = false)
        }
    }

    fun playPlaylistItems(
        playlistId: String,
        startItemKey: String? = null,
        shuffle: Boolean = false,
        arrangeItems: (List<com.luc4n3x.levyra.domain.PlaylistItem>) -> List<com.luc4n3x.levyra.domain.PlaylistItem> = { it }
    ) {
        viewModelScope.launch {
            val pl = playlistStore.load(playlistId) ?: return@launch
            val items = if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
                val snapshot = _state.value
                val localIds = localTrackIdSet(snapshot)
                com.luc4n3x.levyra.data.locallibrary.localModePlaylistItems(pl.items()) { track ->
                    isTrackAllowedInLocalMode(track, snapshot, localIds)
                }
            } else {
                withPlayableAlbums(pl).items()
            }
            playPlaylistPlan(arrangeItems(items), startItemKey, shuffle)
        }
    }

    private fun playPlaylistPlan(
        items: List<com.luc4n3x.levyra.domain.PlaylistItem>,
        startKey: String?,
        shuffle: Boolean
    ) {
        val plan = com.luc4n3x.levyra.domain.expandPlaylistQueue(
            items,
            startKey,
            { track -> com.luc4n3x.levyra.player.queue.playbackQueueIdentity(track) }
        )
        if (plan.tracks.isEmpty()) {
            _state.update {
                it.copy(offlineExportMessage = com.luc4n3x.levyra.ui.i18n.playlistAlbumCopy(it.languageCode).albumUnavailable)
            }
            return
        }
        if (shuffle) {
            val shuffled = plan.tracks.shuffled()
            playFrom(shuffled, shuffled.first())
            return
        }
        val start = if (startKey == null) autoplayStartTrack(plan.tracks) else plan.tracks[plan.startIndex]
        playFrom(plan.tracks, start, loopOnCompletion = true)
    }

    private suspend fun withPlayableAlbums(playlist: Playlist): Playlist = playlistLibrary.withPlayableAlbums(playlist)

    private suspend fun refreshOpenPlaylist(playlistId: String) = playlistLibrary.refreshOpenPlaylist(playlistId)

    fun refreshDownloads() = offlineDownloads.refreshDownloads()

    private fun observeSmartOfflineSettings() {
        viewModelScope.launch {
            preferences.smartOfflineSettingsFlow.collectLatest { settings ->
                val pending = pendingSmartOfflineSettings
                if (pending == null || pending == settings) {
                    _state.update { current ->
                        val latestPending = pendingSmartOfflineSettings
                        if (latestPending != null && latestPending != settings) current
                        else current.copy(smartOfflineSettings = settings)
                    }
                    if (pendingSmartOfflineSettings == settings) {
                        pendingSmartOfflineSettings = null
                    }
                }
            }
        }
    }

    private fun onTrackCompleted() {
        val snapshot = _state.value
        val current = snapshot.currentTrack ?: return
        if (PlaybackService.isQueueTransitionInProgress) return
        if (snapshot.isResolving || playJob?.isActive == true) return
        if (current.isLiveRadio()) {
            liveRadio.recoverLiveRadioStream(
                current,
                playWhenReady = true,
                errorMessage = LevyraLiveRadioCatalog.streamUnavailable(snapshot.languageCode)
            )
            return
        }
        if (restartSectionLoopOnCompletion(current, snapshot.jam)) return
        val duration = effectiveDuration(current)
        if (duration > 0L && player.positionMs < (duration - 1_500L).coerceAtLeast(0L)) return
        listeningSession.listenSessionCompleted = true
        if (samplesPlaybackSession == null) recordSmartCompletion(current)
        val nextTrack = nextPlayableQueueTrack(respectRepeatOne = true)
        when {
            nextTrack != null -> startResolve(nextTrack, autoRetryWhenOffline = !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled())
            !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() && queueEngine.state.value.radioEnabled -> radio.ensureRadioTail(force = true, playWhenReady = true)
            loopCurrentQueueOnCompletion && queueEngine.firstPlayableIndex() != null -> {
                val first = queueEngine.firstPlayableIndex()?.let { queueEngine.select(it, rememberCurrent = true) }
                if (first != null && (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() || isTrackAllowedInLocalMode(first, _state.value))) {
                    startResolve(first)
                }
            }
            else -> {
                player.pause()
                queueEngine.updatePosition(0L)
                _state.update { it.copy(isPlaying = false, positionMs = 0L) }
            }
        }
    }

    fun toggleRepeat() {
        if (jamController.rejectGuestLocalMutation()) return
        val mode = queueEngine.state.value.repeatMode.nextInCycle()
        queueEngine.setRepeatMode(mode)
        refreshQueuePrefetch()
    }

    fun toggleVideoMode() {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        val snapshot = _state.value
        val track = snapshot.currentTrack ?: return
        if (track.isLiveRadio()) return
        if (snapshot.isResolving) return
        val sourceMode = snapshot.isVideoMode
        val targetMode = !sourceMode
        if (targetMode) audioModeOrigin = track
        val transitionId = ++streamTransitionId
        streamRecoveryJob?.cancel()
        modeSwitchJob?.cancel()
        player.selectVideoSubtitle(null)
        _state.update {
            it.copy(
                pendingVideoMode = targetMode,
                selectedVideoSubtitleId = null,
                isResolving = true,
                playerError = null
            )
        }
        modeSwitchJob = viewModelScope.launch {
            try {
                val resolved = if (targetMode) {
                    videoController.resolveVideoModeSource(track)
                } else {
                    val baseTrack = audioModeSource(track)?.forModeResolution()
                        ?: throw IllegalStateException("Nessuna sorgente YouTube riproducibile per ${track.title}")
                    preserveNativeSampleClip(track, withContext(Dispatchers.IO) {
                        resolver.cached(baseTrack, false) ?: providerRouter.resolve(baseTrack, false)
                    })
                }
                if (!isActive || transitionId != streamTransitionId) return@launch
                val switchPositionMs = modeSwitchPositionMs(player.positionMs, resolved.durationMs)
                val shouldPlay = player.playWhenReady
                val currentIndex = queueEngine.state.value.currentIndex
                if (currentIndex >= 0) queueEngine.updateTrackAt(currentIndex, resolved)
                repository.replace(resolved)
                player.replaceSource(
                    track = resolved,
                    positionMs = switchPositionMs,
                    videoMode = targetMode,
                    playWhenReady = shouldPlay
                )
                queueEngine.updatePosition(switchPositionMs)
                _state.update {
                    it.copy(
                        currentTrack = resolved,
                        isVideoMode = targetMode,
                        pendingVideoMode = null,
                        selectedVideoSubtitleId = null,
                        isResolving = false,
                        isPlaying = shouldPlay,
                        positionMs = switchPositionMs,
                        bufferedPositionMs = switchPositionMs,
                        durationMs = resolved.durationMs.takeIf { duration -> duration > 0L } ?: it.durationMs,
                        motionArtwork = if (targetMode) null else it.motionArtwork,
                        motionArtworkLoading = if (targetMode) false else it.motionArtworkLoading,
                        playerError = null
                    )
                }
                if (targetMode) {
                    motionArtwork.cancelRequests()
                } else {
                    refreshMotionArtworkAround(resolved)
                }
                rememberMusicVideoMode(targetMode)
                refreshSponsorSegments(track, resolved)
                videoController.refreshVideoQualityState(resolved)
                prefetchAlternateMode(resolved, targetMode)
                refreshQueuePrefetch()
                if (_state.value.selectedTab == LevyraTab.Player) {
                    refreshYoutubeEngagement(resolved)
                }
                updateWidget()
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                if (transitionId != streamTransitionId) return@launch
                _state.update {
                    it.copy(
                        isVideoMode = sourceMode,
                        pendingVideoMode = null,
                        isResolving = false,
                        isPlaying = player.isPlaying || snapshot.isPlaying,
                        motionArtwork = if (sourceMode) null else it.motionArtwork,
                        motionArtworkLoading = if (sourceMode) false else it.motionArtworkLoading,
                        playerError = cleanPlaybackError(error)
                    )
                }
                if (sourceMode) {
                    motionArtwork.cancelRequests()
                } else {
                    refreshMotionArtworkAround(track)
                }
            }
        }
    }

    fun selectVideoSubtitle(trackId: String?) = videoController.selectVideoSubtitle(trackId)

    fun setDefaultVideoQuality(target: VideoQualityTarget) = videoController.setDefaultVideoQuality(target)

    fun selectVideoQuality(targetLabel: String?) = videoController.selectVideoQuality(targetLabel)

    fun resumePlaybackFromShortcut() {
        resumeShortcutJob?.cancel()
        resumeShortcutJob = viewModelScope.launch {
            if (queueRestored.isActive) {
                val restored = withTimeoutOrNull(RESUME_SHORTCUT_RESTORE_TIMEOUT_MS) {
                    queueRestored.await()
                    true
                } == true
                if (!restored) return@launch
            }
            val snapshot = _state.value
            val current = snapshot.currentTrack
            val decision = ResumePlaybackPolicy.decide(
                playing = player.isPlaying || snapshot.isPlaying,
                hasRemotePlayback = PlaybackService.remotePlaybackStateFlow.value.connected || snapshot.jam.isActive,
                currentTrackIsLiveRadio = current?.isLiveRadio() == true,
                restoredTrackAvailable = current != null
            )
            if (decision == ResumePlaybackPolicy.Decision.RESUME) togglePlay()
        }
    }

    private fun publishPlayerError(current: Track?, errorMsg: String) {
        if (current?.isLiveRadio() != true) {
            current?.takeUnless(::isLocalPlaybackTrack)?.let { resolver.invalidate(it, _state.value.isVideoMode) }
        }
        val message = if (current?.isPersonalCollectionTrack() == true) {
            personalCollectionPlaybackError()
        } else if (current?.isLiveRadio() == true) {
            liveRadio.liveRadioUnavailableMessage()
        } else {
            cleanPlaybackError(errorMsg)
        }
        _state.update {
            it.copy(
                playerError = message,
                isPlaying = false,
                isResolving = false,
                liveRadioReconnectAttempt = 0
            )
        }
    }

    private fun streamCanFallBackToCopy(track: Track, videoMode: Boolean): Boolean =
        !videoMode && preferredLocalAudio.streamMayReplaceCopy(track) && !track.isLiveRadio() && !isLocalPlaybackTrack(track)

    private fun leavesUnplayableVersion(track: Track, errorMessage: String): Boolean =
        !isOutagePlaybackFailure(classifyPlaybackFailureReason(errorMessage)) && AudioVersionChoices.setAsideUnplayable(track)

    private fun recoverPlaybackStream(
        failedTrack: Track,
        positionMs: Long,
        videoMode: Boolean,
        playWhenReady: Boolean,
        errorMessage: String
    ) {
        if (failedTrack.isPreferredLocalSubstitute()) {
            restartFromOtherSource(failedTrack, positionMs, playWhenReady)
            return
        }
        if (isLocalPlaybackTrack(failedTrack) || isReplacedByPendingSelection(failedTrack)) return
        val transitionId = ++streamTransitionId
        modeSwitchJob?.cancel()
        streamRecoveryJob?.cancel()
        val leavesVideo = _state.value.isVideoMode && !videoMode
        if (!leavesVideo) resolver.reportPlaybackFailure(failedTrack, videoMode, errorMessage)
        _state.update {
            it.withExplicitPlaybackMode(videoMode).copy(isResolving = true, isPlaying = playWhenReady, playerError = null)
        }
        PlaybackService.announceScreenRecovery(videoMode)
        streamRecoveryJob = viewModelScope.launch {
            try {
                if (!leavesVideo && streamCanFallBackToCopy(failedTrack, videoMode) && preferredLocalAudio.fallsBackToCopy(failedTrack)) {
                    if (transitionId == streamTransitionId) restartFromOtherSource(failedTrack, positionMs, player.recoveryPlayIntent)
                    return@launch
                }
                val resolved = resolveRecoveryTrack(failedTrack, videoMode, leavesVideo, errorMessage)
                if (!isActive || transitionId != streamTransitionId) return@launch
                applyRecoveredStream(failedTrack, resolved, positionMs, videoMode, leavesVideo, player.recoveryPlayIntent)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                if (transitionId != streamTransitionId) return@launch
                handleStreamRecoveryFailure(error, failedTrack, positionMs, videoMode, playWhenReady, errorMessage)
            }
        }
    }

    private fun isReplacedByPendingSelection(track: Track): Boolean {
        val selected = _state.value.currentTrack ?: return false
        return playJob?.isActive == true && playbackQueueIdentity(selected) != playbackQueueIdentity(track)
    }

    private fun applyRecoveredStream(
        failedTrack: Track,
        resolved: Track,
        positionMs: Long,
        videoMode: Boolean,
        leavesVideo: Boolean,
        playWhenReady: Boolean
    ) {
        val switchedUpload = videoMode && youtubeVideoId(failedTrack.videoUrl) != youtubeVideoId(resolved.videoUrl)
        val startPositionMs = if (switchedUpload || leavesVideo) modeSwitchPositionMs(positionMs, resolved.durationMs) else positionMs
        val currentIndex = queueEngine.state.value.currentIndex
        if (currentIndex >= 0) queueEngine.updateTrackAt(currentIndex, resolved)
        repository.replace(resolved)
        player.replaceSource(
            track = resolved,
            positionMs = startPositionMs,
            videoMode = videoMode,
            playWhenReady = playWhenReady
        )
        queueEngine.updatePosition(startPositionMs)
        _state.update {
            it.copy(
                currentTrack = resolved,
                isVideoMode = videoMode,
                selectedVideoSubtitleId = null,
                isResolving = false,
                isPlaying = playWhenReady,
                positionMs = startPositionMs,
                bufferedPositionMs = startPositionMs,
                durationMs = resolved.durationMs.takeIf { duration -> duration > 0L } ?: it.durationMs,
                motionArtwork = if (videoMode) null else it.motionArtwork,
                motionArtworkLoading = if (videoMode) false else it.motionArtworkLoading,
                playerError = null
            )
        }
        if (videoMode) {
            motionArtwork.cancelRequests()
            val sourceKey = videoController.videoSourceKey(videoController.videoSourceSeed(failedTrack))
            val recoveredVideoId = youtubeVideoId(resolved.videoUrl)
            videoController.videoSourcesState.update { if (it.trackKey == sourceKey) it.copy(activeVideoId = recoveredVideoId) else it }
        } else {
            refreshMotionArtworkAround(resolved)
        }
        refreshSponsorSegments(failedTrack, resolved)
        videoController.refreshVideoQualityState(resolved)
        prefetchAlternateMode(resolved, videoMode)
        updateWidget()
    }

    private fun handleStreamRecoveryFailure(
        error: Throwable,
        failedTrack: Track,
        positionMs: Long,
        videoMode: Boolean,
        playWhenReady: Boolean,
        errorMessage: String
    ) {
        if (playWhenReady && isTransientNetworkFailure(error)) {
            val playsVideo = player.deferRecoveryToService(videoMode)
            _state.update {
                it.withExplicitPlaybackMode(playsVideo).copy(isResolving = false, isPlaying = player.isPlaying, playerError = null)
            }
            return
        }
        if (videoMode) {
            Timber.w(error, "Video recovery failed; continuing as audio")
            recoverPlaybackStream(failedTrack, positionMs, videoMode = false, player.recoveryPlayIntent, errorMessage)
            return
        }
        val message = cleanPlaybackError(error)
        val playIntended = player.recoveryPlayIntent
        _state.update { it.copy(isResolving = false, isPlaying = playIntended) }
        player.failRecovery(message)
        _state.update { it.copy(isResolving = false, isPlaying = false, playerError = message) }
        if (playIntended) skipAfterUnrecoverableError(failedTrack)
    }

    private suspend fun resolveRecoveryTrack(
        failedTrack: Track,
        videoMode: Boolean,
        leavesVideo: Boolean,
        errorMessage: String
    ): Track {
        if (_state.value.isSamplesOpen && failedTrack.id.startsWith(SPOTIFY_CLIP_ID_PREFIX)) {
            return originalSpotifySample(failedTrack)
        }
        val source = when {
            videoMode -> videoController.recoveryVideoSource(failedTrack, errorMessage)
            leavesVideo -> audioModeSource(failedTrack)
            else -> youtubePlayableTrack(failedTrack)
        } ?: failedTrack
        return preserveNativeSampleClip(
            failedTrack,
            withContext(Dispatchers.IO) { providerRouter.resolve(source.forModeResolution(), videoMode) }
        )
    }

    private fun audioModeSource(track: Track): Track? =
        audioPlaybackTrack(audioModeOrigin?.takeIf { it.id == track.id } ?: track)

    private fun audioPlaybackTrack(track: Track): Track? {
        val preference = _state.value.interfaceSettings.musicVideoPreference
        return youtubePlayableTrack(if (preference.pairsArtTrackAudio) track.withPairedArtTrackAudio() else track)
    }

    private suspend fun withCatalogArtTrack(track: Track): Track {
        if (_state.value.interfaceSettings.musicVideoPreference != MusicVideoPlaybackPreference.PreferAudio) return track
        if (!YoutubeMusicVideoType.isVideo(track.videoType)) return track
        if (track.audioVideoId.isNotBlank() || track.counterpartVideoId.isNotBlank()) return track
        val ownId = track.id.trim()
        val playlist = lookupWithin(CATALOG_ART_TRACK_LOOKUP_TIMEOUT_MS) {
            repository.getWatchPlaylist(track, _state.value.languageCode, limit = 3)
        }
        val artTrackId = catalogArtTrackId(ownId, playlist) ?: return track
        return track.copy(counterpartVideoId = artTrackId)
    }

    private fun playsMusicVideo(track: Track, videoMode: Boolean): Boolean =
        videoMode && !isYoutubeShortTrack(track) && !track.isStoryPost() && !track.isPersonalCollectionTrack()

    private suspend fun playbackSourceTrack(track: Track, videoMode: Boolean): Track? =
        if (playsMusicVideo(track, videoMode)) {
            videoController.preferredVideoPlaybackTrack(track)
        } else {
            audioPlaybackTrack(withCatalogArtTrack(track))
        }

    private fun musicVideoStartMode(track: Track, requestedVideoMode: Boolean): Boolean {
        val settings = _state.value.interfaceSettings
        return settings.musicVideoPreference.startsInVideo(track, requestedVideoMode, settings.lastMusicVideoMode)
    }

    private fun rememberMusicVideoMode(videoMode: Boolean) {
        val settings = _state.value.interfaceSettings
        if (settings.musicVideoPreference != MusicVideoPlaybackPreference.RememberLast) return
        if (settings.lastMusicVideoMode == videoMode) return
        setInterfaceSettings(settings.copy(lastMusicVideoMode = videoMode))
    }

    private fun prefetchAlternateMode(track: Track, activeVideoMode: Boolean) {
        alternateModePrefetchJob?.cancel()
        if (track.source.equals("Offline", true)) return
        alternateModePrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val targetVideoMode = !activeVideoMode
            val selectedSource = if (targetVideoMode) videoController.preferredVideoPlaybackTrack(track) else audioModeSource(track)
            val cleanTrack = selectedSource?.forModeResolution()
                ?: return@launch
            val resolved = resolver.prefetch(cleanTrack, targetVideoMode) ?: return@launch
            if (targetVideoMode) {
                runCatching { playbackWarmup.primeVideo(resolved) }
                    .onFailure { Timber.d(it, "alternate video warmup skipped") }
            } else {
                runCatching { playbackWarmup.prime(resolved) }
                    .onFailure { Timber.d(it, "alternate audio warmup skipped") }
            }
        }
    }

    fun toggleAudioNormalization() = playbackPreferences.toggleAudioNormalization()

    fun toggleShuffle() {
        if (jamController.rejectGuestLocalMutation()) return
        queueEngine.setShuffle(!queueEngine.state.value.shuffleEnabled)
        refreshQueuePrefetch()
    }

    fun advanceSectionLoop() {
        if (jamController.rejectGuestLocalMutation()) return
        val track = _state.value.currentTrack ?: return
        if (track.isLiveRadio()) return
        val positionMs = player.positionForTrack(track) ?: return
        val next = _sectionLoop.value.advance(track.id, positionMs)
        publishSectionLoop(next)
        sectionLoopJob?.cancel()
        sectionLoopJob = if (next is SectionLoopState.Off) null else viewModelScope.launch {
            while (isActive) {
                val current = _state.value
                val loop = _sectionLoop.value
                if (loop is SectionLoopState.Off) break
                if (!sectionLoopStillValid(loop, current)) {
                    publishSectionLoop(SectionLoopState.Off)
                    break
                }
                if (!current.isPlaying) {
                    _state.first { it.isPlaying || !sectionLoopStillValid(loop, it) }
                    continue
                }
                val playing = current.currentTrack
                val position = playing?.let(player::positionForTrack)
                if (playing == null || position == null || current.isResolving) {
                    delay(SECTION_LOOP_POLL_MS)
                    continue
                }
                sectionLoopSeekTarget(loop, playing.id, position)?.let(::seekSectionLoop)
                delay(sectionLoopPollDelayMs(loop, position, current.playbackSpeed))
            }
        }
    }

    private fun sectionLoopStillValid(loop: SectionLoopState, state: LevyraUiState): Boolean =
        loop.belongsTo(state.currentTrack?.id) && state.jam.role != JamRole.Guest

    private fun publishSectionLoop(loop: SectionLoopState) {
        _sectionLoop.value = loop
        PlaybackService.isSectionLoopActive = loop is SectionLoopState.Active
    }

    private fun seekSectionLoop(targetMs: Long) {
        if (routeJamAction(JamAction.Seek(targetMs))) return
        seekToPositionMs(targetMs)
    }

    private fun restartSectionLoopOnCompletion(current: Track, jam: JamUiState): Boolean {
        if (jam.role == JamRole.Guest) return false
        val targetMs = sectionLoopRestartTarget(_sectionLoop.value, current.id) ?: return false
        seekSectionLoop(targetMs)
        return true
    }

    fun cycleSpeed() {
        val steps = listOf(1f, 1.25f, 1.5f, 2f, 0.75f)
        val current = _state.value.audioSettings.playbackSpeed
        val next = steps[(steps.indexOf(current).coerceAtLeast(0) + 1) % steps.size]
        updateAudioSettings(_state.value.audioSettings.copy(playbackSpeed = next))
    }

    fun setEqualizerEnabled(value: Boolean) = equalizer.setEqualizerEnabled(value)

    fun setEqualizerPreset(presetId: String) = equalizer.setEqualizerPreset(presetId)

    fun applyAutoEqImport(profile: AutoEqImporter.ImportedProfile) = equalizer.applyAutoEqImport(profile)

    fun openAutoEqCatalog() = equalizer.openAutoEqCatalog()

    fun updateAutoEqCatalogQuery(query: String) = equalizer.updateAutoEqCatalogQuery(query)

    fun selectAutoEqCatalogEntry(entry: AutoEqCatalogEntry) = equalizer.selectAutoEqCatalogEntry(entry)

    fun dismissAutoEqCatalogProfile() = equalizer.dismissAutoEqCatalogProfile()

    fun closeAutoEqCatalog() = equalizer.closeAutoEqCatalog()

    fun saveAutoEqCustomPreset(name: String, profile: AutoEqImporter.ImportedProfile): Boolean =
        equalizer.saveAutoEqCustomPreset(name, profile)

    fun setParametricEqualizerEnabled(value: Boolean) = equalizer.setParametricEqualizerEnabled(value)

    fun applyParametricAutoEq(profile: ParametricEqProfile) = equalizer.applyParametricAutoEq(profile)

    fun applyOrbitEqualizer(profile: ParametricEqProfile, layout: OrbitLayout) = equalizer.applyOrbitEqualizer(profile, layout)

    fun selectParametricProfile(profileId: String) {
        val profile = _state.value.audioSettings.customParametricProfiles.firstOrNull { it.id == profileId } ?: return
        val layout = profile.orbitLayout ?: return applyParametricAutoEq(profile)
        applyOrbitEqualizer(profile, layout)
    }

    fun saveParametricProfile(name: String, profile: ParametricEqProfile): Boolean {
        val cleanName = name.trim().take(ParametricEqualizer.MAX_NAME_CHARS)
        if (cleanName.isEmpty()) return false
        val normalized = profile.copy(
            id = ParametricEqualizer.profileId(
                prefix = ParametricEqualizer.CUSTOM_PROFILE_PREFIX,
                name = cleanName,
                preampDb = profile.preampDb,
                bands = profile.bands
            ),
            name = cleanName
        ).normalized() ?: return false
        val existing = _state.value.audioSettings.customParametricProfiles
        if (existing.none { it.id == normalized.id } && existing.size >= ParametricEqualizer.MAX_CUSTOM_PROFILES) return false
        val profiles = existing.filterNot { it.id == normalized.id } + normalized
        updateAudioSettings(
            _state.value.audioSettings.copy(
                equalizerEnabled = false,
                parametricEqualizerEnabled = true,
                activeParametricProfile = normalized,
                customParametricProfiles = profiles
            )
        )
        return true
    }

    fun saveParametricProfileDraft(draft: ParametricEqProfile): Boolean {
        val normalized = draft.copy(name = ParametricProfiles.cleanName(draft.name)).normalized() ?: return false
        if (!ParametricProfiles.isCustom(normalized)) return false
        val settings = _state.value.audioSettings
        if (ParametricProfiles.nameTaken(normalized.name, normalized.id, settings.customParametricProfiles)) return false
        val isNew = settings.customParametricProfiles.none { it.id == normalized.id }
        if (isNew && settings.customParametricProfiles.size >= ParametricEqualizer.MAX_CUSTOM_PROFILES) return false
        val editingActive = settings.activeParametricProfile?.id == normalized.id
        updateAudioSettings(
            settings.copy(
                customParametricProfiles = ParametricProfiles.upsert(settings.customParametricProfiles, normalized),
                activeParametricProfile = if (editingActive) normalized else settings.activeParametricProfile
            )
        )
        return true
    }

    fun duplicateParametricProfile(source: ParametricEqProfile, name: String): ParametricEqProfile? {
        val settings = _state.value.audioSettings
        if (settings.customParametricProfiles.size >= ParametricEqualizer.MAX_CUSTOM_PROFILES) return null
        val copy = ParametricProfiles.duplicate(source, name).normalized() ?: return null
        if (ParametricProfiles.nameTaken(copy.name, copy.id, settings.customParametricProfiles)) return null
        updateAudioSettings(settings.copy(customParametricProfiles = settings.customParametricProfiles + copy))
        return copy
    }

    fun renameParametricProfile(profileId: String, name: String): Boolean {
        val settings = _state.value.audioSettings
        val existing = settings.customParametricProfiles.firstOrNull { it.id == profileId } ?: return false
        val cleanName = ParametricProfiles.cleanName(name)
        if (cleanName.isEmpty() || ParametricProfiles.nameTaken(cleanName, profileId, settings.customParametricProfiles)) return false
        val renamed = existing.copy(name = cleanName)
        updateAudioSettings(
            settings.copy(
                customParametricProfiles = ParametricProfiles.upsert(settings.customParametricProfiles, renamed),
                activeParametricProfile = settings.activeParametricProfile?.let { active ->
                    if (active.id == profileId) active.copy(name = cleanName) else active
                }
            )
        )
        return true
    }

    fun deleteParametricProfile(profileId: String) {
        val settings = _state.value.audioSettings
        if (settings.customParametricProfiles.none { it.id == profileId }) return
        val deletingActive = settings.activeParametricProfile?.id == profileId
        updateAudioSettings(
            settings.copy(
                customParametricProfiles = settings.customParametricProfiles.filterNot { it.id == profileId },
                parametricEqualizerEnabled = settings.parametricEqualizerEnabled && !deletingActive,
                activeParametricProfile = if (deletingActive) null else settings.activeParametricProfile
            )
        )
    }

    fun auditionParametricProfile(draft: ParametricEqProfile?) {
        val settings = _state.value.audioSettings
        val preview = draft?.normalized()
        val effective = if (preview == null) {
            settings
        } else {
            settings.copy(equalizerEnabled = false, parametricEqualizerEnabled = true, activeParametricProfile = preview)
        }
        player.setPremiumAudioSettings(effective, _state.value.audioNormalization)
    }

    fun resetParametricEqualizer() = equalizer.resetParametricEqualizer()

    fun setBassBoost(value: Int) = playbackPreferences.setBassBoost(value)

    fun setEqualizerBand(index: Int, value: Int) = equalizer.setEqualizerBand(index, value)

    fun resetEqualizer() = equalizer.resetEqualizer()

    fun setPreampDb(value: Float) = playbackPreferences.setPreampDb(value)

    fun setLimiterEnabled(value: Boolean) = playbackPreferences.setLimiterEnabled(value)

    fun setEnhancedAudioEnabled(value: Boolean) = playbackPreferences.setEnhancedAudioEnabled(value)

    fun setAudioOffloadPreference(value: com.luc4n3x.levyra.domain.AudioOffloadPreference) =
        playbackPreferences.setAudioOffloadPreference(value)

    fun setSpectrumVisualizerStyle(value: com.luc4n3x.levyra.domain.SpectrumVisualizerStyle) =
        playbackPreferences.setSpectrumVisualizerStyle(value)

    fun setPlaybackBuffer(value: PlaybackBufferSettings) = playbackPreferences.setPlaybackBuffer(value)

    fun setVirtualizer(value: Int) = playbackPreferences.setVirtualizer(value)
    fun setHeadphoneSpatializationEnabled(value: Boolean) = playbackPreferences.setHeadphoneSpatializationEnabled(value)

    fun setCrossfadeSeconds(seconds: Int) = playbackPreferences.setCrossfadeSeconds(seconds)

    fun setDjSoftMode(value: Boolean) = playbackPreferences.setDjSoftMode(value)

    fun setReplayGainEnabled(value: Boolean) = playbackPreferences.setReplayGainEnabled(value)

    fun setReplayGainMode(mode: ReplayGainMode) = playbackPreferences.setReplayGainMode(mode)

    fun setReplayGainPreampDb(value: Float) = playbackPreferences.setReplayGainPreampDb(value)

    fun setReplayGainPreventClipping(value: Boolean) = playbackPreferences.setReplayGainPreventClipping(value)

    fun setPlaybackSpeed(value: Float) = playbackPreferences.setPlaybackSpeed(value)

    fun setTemporaryPlaybackSpeed(value: Float) = playbackPreferences.setTemporaryPlaybackSpeed(value)

    fun setPitch(value: Float) = playbackPreferences.setPitch(value)

    fun setGaplessEnabled(value: Boolean) = playbackPreferences.setGaplessEnabled(value)

    fun setTransitionMode(mode: PlaybackTransitionMode) = playbackPreferences.setTransitionMode(mode)

    fun setAutoMixAutomatic(value: Boolean) = playbackPreferences.setAutoMixAutomatic(value)

    fun setAutoMixIntensity(value: MixIntensity) = playbackPreferences.setAutoMixIntensity(value)

    fun setAutoMixSmartLoop(value: Boolean) = playbackPreferences.setAutoMixSmartLoop(value)

    fun setAutoMixHarmonic(value: Boolean) = playbackPreferences.setAutoMixHarmonic(value)

    private var autoMixModelJob: Job? = null

    fun refreshAutoMixModel() {
        viewModelScope.launch(Dispatchers.IO) { AutoMixNeural.refresh(getApplication()) }
    }

    fun downloadAutoMixModel() {
        if (autoMixModelJob?.isActive == true) return
        autoMixModelJob = viewModelScope.launch { AutoMixNeural.download(getApplication()) }
    }

    fun cancelAutoMixModelDownload() {
        autoMixModelJob?.cancel()
    }

    fun deleteAutoMixModel() {
        autoMixModelJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) { AutoMixNeural.delete(getApplication()) }
    }

    fun openAutoMixStudio() {
        _showAutoMixStudio.value = true
    }

    fun closeAutoMixStudio() {
        _showAutoMixStudio.value = false
    }

    fun clearAutoMixAnalysis(onCleared: () -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { AutoMixAnalysisStore.clear(getApplication()) }
            onCleared()
        }
    }

    fun setPreloadNextTrack(value: Boolean) {
        updateAudioSettings(_state.value.audioSettings.copy(preloadNextTrack = value))
        if (value) {
            refreshQueuePrefetch()
        } else {
            prefetchJob?.cancel()
            PlaybackService.clearPreparedQueueNext()
        }
    }

    fun setAdvancedQueuePrefetchTracks(value: Int) {
        updateAudioSettings(_state.value.audioSettings.copy(advancedQueuePrefetchTracks = value))
        if (_state.value.isPlaying) syncAdvancedQueuePrefetch() else cancelAdvancedQueuePrefetch()
    }

    fun setAdvancedQueuePrefetchOnMobileData(enabled: Boolean) {
        updateAudioSettings(_state.value.audioSettings.copy(advancedQueuePrefetchOnMobileData = enabled))
        if (_state.value.isPlaying) syncAdvancedQueuePrefetch() else cancelAdvancedQueuePrefetch()
    }

    fun setAaudioOutputEnabled(value: Boolean) = playbackPreferences.setAaudioOutputEnabled(value)

    private fun updateAudioSettings(next: LevyraAudioSettings, audioNormalization: Boolean = _state.value.audioNormalization) =
        playbackPreferences.updateAudioSettings(next, audioNormalization)

    fun setNightListeningEnabled(value: Boolean) = playbackPreferences.setNightListeningEnabled(value)

    fun setNightListeningPreset(value: NightListeningPreset) = playbackPreferences.setNightListeningPreset(value)

    fun setNightListeningTrim(value: Float) = playbackPreferences.setNightListeningTrim(value)

    fun setSmartResumeEnabled(value: Boolean) = playbackPreferences.setSmartResumeEnabled(value)

    fun setSmartResumeProfile(value: com.luc4n3x.levyra.domain.SmartResumeProfile) =
        playbackPreferences.setSmartResumeProfile(value)

    fun setSmartResumeMinPause(seconds: Int) = playbackPreferences.setSmartResumeMinPause(seconds)

    fun setAdaptiveListeningEnabled(value: Boolean) = playbackPreferences.setAdaptiveListeningEnabled(value)

    fun setAdaptiveListeningSensitivity(value: com.luc4n3x.levyra.domain.AdaptiveSensitivity) =
        playbackPreferences.setAdaptiveListeningSensitivity(value)

    fun setAdaptiveListeningMaxBoost(value: Float) = playbackPreferences.setAdaptiveListeningMaxBoost(value)

    fun setSmartAudioProfilesEnabled(value: Boolean) = playbackPreferences.setSmartAudioProfilesEnabled(value)

    fun saveSmartAudioProfile(profile: SmartAudioProfile) = playbackPreferences.saveSmartAudioProfile(profile)

    fun removeSmartAudioProfile(deviceKey: String) = playbackPreferences.removeSmartAudioProfile(deviceKey)

    fun openSmartAudioProfiles() {
        _showSmartAudioProfiles.value = true
    }

    fun closeSmartAudioProfiles() {
        closeAutoEqCatalog()
        _showSmartAudioProfiles.value = false
    }

    fun openMixChapters() {
        _showMixChapters.value = true
    }

    fun closeMixChapters() {
        _showMixChapters.value = false
    }

    fun seekToMixChapter(chapter: MixChapter) {
        if (_state.value.currentTrack?.isLiveRadio() == true) return
        if (routeJamAction(JamAction.Seek(chapter.startMs))) return
        seekToPositionMs(chapter.startMs)
    }

    fun openLyricsPhraseSearch() = lyricsController.openPhraseSearch()

    fun closeLyricsPhraseSearch() = lyricsController.closePhraseSearch()

    fun searchLyricsPhrase(phrase: String) = lyricsController.searchPhrase(phrase)

    private fun observeMixChapters() {
        viewModelScope.launch {
            _state
                .map { it.currentTrack?.takeIf(mixChaptersRepository::isEligible) }
                .distinctUntilChangedBy { it?.id }
                .collectLatest { track ->
                    _mixChapters.value = null
                    _showMixChapters.value = false
                    if (track == null) return@collectLatest
                    delay(MIX_CHAPTERS_LOAD_DELAY_MS)
                    _mixChapters.value = mixChaptersRepository.load(track)
                }
        }
    }

    fun openAudioQualityPanel() {
        _state.update { it.copy(showAudioQualityPanel = true) }
    }

    fun closeAudioQualityPanel() {
        closeAutoEqCatalog()
        _state.update { it.copy(showAudioQualityPanel = false) }
    }

    fun setAudioQuality(value: String) = playbackPreferences.setAudioQuality(value)

    fun setHighQualityAudioMode(mode: HighQualityAudioMode) = playbackPreferences.setHighQualityAudioMode(mode)

    fun setQobuzEnabled(enabled: Boolean) = playbackPreferences.setQobuzEnabled(enabled)

    fun openSleepTimer() {
        _state.update { it.copy(showSleepTimer = true) }
    }

    fun closeSleepTimer() {
        _state.update { it.copy(showSleepTimer = false) }
    }

    fun setSleepTimerMinutes(minutes: Int) = playbackPreferences.setSleepTimerMinutes(minutes)

    fun setSleepTimerEndOfTrack() = playbackPreferences.setSleepTimerEndOfTrack()

    fun setSleepWithMusicTimerMinutes(minutes: Int, timbreSoftening: Boolean) =
        playbackPreferences.setSleepWithMusicTimerMinutes(minutes, timbreSoftening)

    fun setMotionControlSettings(value: MotionControlSettings) = playbackPreferences.setMotionControlSettings(value)

    fun setGentleWakeSettings(value: GentleWakeSettings) = playbackPreferences.setGentleWakeSettings(value)

    fun refreshGentleWakeReliability() {
        val app = getApplication<Application>()
        val reliability = GentleWakeScheduler.reliabilityStatus(app)
        val capability = MotionGestureController.inspectCapability(app)
        _smartListening.update {
            it.copy(
                gentleWakeReliability = reliability,
                motionSensorCapability = capability
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val radioStore = RadioStore(app)
            val stations = (radioStore.favorites() + radioStore.customStations() + radioStore.recent())
                .distinctBy { it.uuid }
            _smartListening.update { it.copy(availableRadioStations = stations) }
        }
    }

    fun toggleGentleWakePreview() {
        val runtime = _smartListening.value.gentleWakeRuntimeState
        if (runtime.active && runtime.previewActive) {
            PlaybackService.stopGentleWakePreview()
        } else {
            PlaybackService.startGentleWakePreview(_smartListening.value.gentleWakeSettings)
        }
    }

    fun snoozeGentleWake(customDelayMs: Long? = null) {
        PlaybackService.snoozeGentleWakeAlarm(getApplication(), customDelayMs)
    }

    fun stopGentleWakeForToday() {
        val todayIso = java.time.LocalDate.now().toString()
        val updated = _smartListening.value.gentleWakeSettings.copy(dismissedDateIso = todayIso)
        _smartListening.update { it.copy(gentleWakeSettings = updated) }
        PlaybackService.stopGentleWakeAlarmForToday(getApplication())
    }

    fun setSleepWithMusicSettings(value: SleepWithMusicSettings) = playbackPreferences.setSleepWithMusicSettings(value)

    fun resumeMorningPlayback() {
        val snapshot = _smartListening.value.morningResumeSnapshot ?: preferences.morningResumeSnapshot() ?: return
        if (snapshot.dismissed) return
        val app = getApplication<Application>()
        GentleWakeScheduler.cancelMorningResumeNotification(app)
        val dismissed = snapshot.copy(dismissed = true)
        _smartListening.update { it.copy(morningResumeSnapshot = dismissed) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setMorningResumeSnapshot(dismissed)
        }
        val tracks = snapshot.queue
            .takeIf { queue -> queue.any { samePlayableTrack(it, snapshot.track) } }
            ?: listOf(snapshot.track)
        queueEngine.setShuffle(snapshot.shuffleEnabled)
        queueEngine.setRepeatMode(snapshot.repeatMode)
        playAudioFrom(
            tracks,
            snapshot.track,
            startPositionMs = if (snapshot.canRestoreExactPosition) snapshot.positionMs else 0L
        )
    }

    fun dismissMorningResumePrompt() {
        val snapshot = _smartListening.value.morningResumeSnapshot ?: preferences.morningResumeSnapshot() ?: return
        val app = getApplication<Application>()
        GentleWakeScheduler.cancelMorningResumeNotification(app)
        val dismissed = snapshot.copy(dismissed = true)
        _smartListening.update { it.copy(morningResumeSnapshot = dismissed) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setMorningResumeSnapshot(dismissed)
        }
    }

    fun cancelSleepTimer() {
        PlaybackService.cancelSleepTimer()
    }

    fun setProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { profilePhotoStore.save(uri) }
                    .onFailure { Timber.w(it, "Profile photo import failed") }
                    .getOrNull()
            }
            if (saved == null) {
                Toast.makeText(
                    getApplication<Application>(),
                    LevyraStrings.forCode(_state.value.languageCode).profilePhotoFailed,
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            _state.update {
                it.copy(profilePhotoPath = saved.absolutePath, profilePhotoVersion = System.currentTimeMillis())
            }
        }
    }

    fun clearProfilePhoto() {
        viewModelScope.launch {
            val cleared = withContext(Dispatchers.IO) { profilePhotoStore.clear() }
            if (cleared) {
                _state.update { it.copy(profilePhotoPath = "", profilePhotoVersion = 0L) }
            }
        }
    }

    fun loadOnboardingArtwork(languageCode: String, artistIds: Set<String>) {
        val code = LevyraLanguageCatalog.normalize(languageCode)
        if (onboardingArtworkLanguage != code) {
            onboardingArtworkJobs.values.forEach(Job::cancel)
            onboardingArtworkJobs.clear()
            onboardingArtworkLanguage = code
            _onboardingArtwork.value = emptyMap()
        }
        val artists = OnboardingArtists.selectedNames(artistIds).map(::OnboardingArtist)
            .filter { _onboardingArtwork.value[it.id].isNullOrEmpty() && onboardingArtworkJobs[it.id]?.isActive != true }
        artists.forEach { artist ->
            _onboardingArtwork.update { it - artist.id }
            onboardingArtworkJobs[artist.id] = viewModelScope.launch {
                val portrait = onboardingArtworkGate.withPermit { onboardingPortraitFor(artist.name) }
                if (currentCoroutineContext().isActive && onboardingArtworkLanguage == code) {
                    _onboardingArtwork.update { it + (artist.id to listOfNotNull(portrait)) }
                }
            }
        }
    }

    private suspend fun onboardingPortraitFor(name: String): String? = withContext(Dispatchers.IO) {
        val context = getApplication<Application>()
        val sources: List<suspend () -> String> = listOf(
            { com.luc4n3x.levyra.data.AppleArtistArtworkRepository.get(context).resolveArtistPortrait(name) },
            { com.luc4n3x.levyra.data.SpotifyArtistArtworkRepository.get(context).resolveArtistPortrait(name) },
            { artistRepository.artistHitFor(name)?.thumbnailUrl.orEmpty() }
        )
        for (source in sources) {
            val loaded = withTimeoutOrNull(ONBOARDING_ARTWORK_TIMEOUT_MS) {
                runCatchingPreservingCancellation {
                    val url = source().takeIf(String::isNotBlank) ?: return@runCatchingPreservingCancellation null
                    val request = coil3.request.ImageRequest.Builder(context).data(url).size(320).build()
                    val result = coil3.SingletonImageLoader.get(context).execute(request)
                    url.takeIf { result is coil3.request.SuccessResult }
                }.getOrNull()
            }
            if (loaded != null) return@withContext loaded
        }
        null
    }

    fun dismissYoutubeMusicIntro() {
        if (!_state.value.youtubeMusicIntroPending) return
        preferences.setYoutubeMusicIntroSeen()
        _state.update { it.copy(youtubeMusicIntroPending = false) }
    }

    fun updateUserName(name: String) {
        val trimmed = limitUserName(name.trim())
        if (trimmed == _state.value.userName) return
        preferences.setUserName(trimmed)
        _state.update { it.copy(userName = trimmed) }
    }

    fun acceptTerms() {
        preferences.setTermsAcceptedVersion(LEGAL_TERMS_VERSION)
        _termsRequired.value = false
    }

    fun onboardingDraft(): OnboardingDraft = preferences.onboardingDraft()

    fun saveOnboardingDraft(draft: OnboardingDraft) = preferences.setOnboardingDraft(draft)

    fun completeOnboarding(name: String, tasteIds: Set<String>, languageCode: String) {
        onboardingArtworkJobs.values.forEach(Job::cancel)
        onboardingArtworkJobs.clear()
        onboardingArtworkLanguage = null
        _onboardingArtwork.value = emptyMap()
        val normalizedLanguage = LevyraLanguageCatalog.normalize(languageCode)
        preferences.setLanguageCode(normalizedLanguage)
        preferences.setUserName(name.trim())
        preferences.setOnboarded(tasteIds)
        preferences.setOnboardingDraft(OnboardingDraft())
        preferences.setYoutubeMusicIntroSeen()
        _state.update { it.copy(showOnboarding = false, youtubeMusicIntroPending = false, userName = name.trim()) }
        applyLanguageContent(normalizedLanguage, refreshRemote = true)
    }

    private fun observeConnectivity() {
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LevyraNetworkIntelligence.initialize(appContext) }
            LevyraNetworkIntelligence.internetAvailable
                .map { available -> !available }
                .distinctUntilChanged()
                .collect(::applyDeviceOfflineState)
        }
    }

    private fun applyDeviceOfflineState(offline: Boolean) {
        val previouslyOffline = _state.value.isDeviceOffline
        if (previouslyOffline == offline) return
        if (offline) {
            homeFeed.homeFeedJob?.cancel()
            chartsJob?.cancel()
            homeFeed.homeAlbumsJob?.cancel()
            homeFeed.homeArtistsJob?.cancel()
        }
        _state.update { current ->
            if (current.isDeviceOffline == offline) {
                current
            } else if (offline) {
                current.copy(
                    isDeviceOffline = true,
                    isLoadingHome = false,
                    isLoadingCharts = false,
                    homeAlbumsLoading = false,
                    homeArtistsLoading = false,
                    homeError = null
                )
            } else {
                current.copy(isDeviceOffline = false)
            }
        }
        if (HomeOfflinePolicy.shouldRecoverOnReconnect(previouslyOffline, offline) && !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            homeFeed.refreshRemoteHomeContent()
        }
    }

    suspend fun refreshHomeAndAwait() {
        retryHomeContent()
        withTimeoutOrNull(HOME_PULL_REFRESH_TIMEOUT_MS) {
            listOfNotNull(homeFeed.homeFeedJob, chartsJob).joinAll()
        }
    }

    fun retryHomeContent() = homeFeed.retryHomeContent()

    private fun albumRecommendationSeeds(state: LevyraUiState): List<AlbumRecommendationSeed> {
        val seeds = LinkedHashMap<String, AlbumRecommendationSeed>()
        fun put(seed: AlbumRecommendationSeed) {
            val cleanQuery = seed.query.trim()
            val normalized = seed.copy(
                query = cleanQuery,
                artist = seed.artist.trim(),
                album = seed.album.trim(),
                browseId = seed.browseId.trim(),
                moodTags = seed.moodTags.map { it.trim() }.filter { it.length >= 2 }.toSet(),
                weight = seed.weight.coerceIn(0, 2_000)
            )
            if (normalized.query.length < 2 && normalized.browseId.isBlank()) return
            val key = albumRecommendationSeedDeduplicationKey(normalized)
            if (key.isBlank()) return
            val existing = seeds[key]
            if (existing == null || normalized.weight > existing.weight) seeds[key] = normalized
        }
        fun putTrack(track: Track, baseWeight: Int) {
            val canonicalAlbum = homeAlbumHitFromTrack(track)
            if (canonicalAlbum != null && isUsefulRecommendationArtist(canonicalAlbum.artist)) {
                put(
                    AlbumRecommendationSeed(
                        query = canonicalAlbum.query,
                        artist = canonicalAlbum.artist,
                        album = canonicalAlbum.title,
                        browseId = canonicalAlbum.browseId,
                        weight = baseWeight + 60
                    )
                )
            } else {
                val album = track.album.trim()
                if (
                    track.albumBrowseId.isNotBlank() &&
                    isUsefulRecommendationAlbum(album, track.title)
                ) {
                    val verifiedFallbackArtist = homeAlbumArtistFromTrack(track).orEmpty()
                    put(
                        AlbumRecommendationSeed(
                            query = listOf(album, verifiedFallbackArtist, "album")
                                .filter(String::isNotBlank)
                                .joinToString(" "),
                            artist = verifiedFallbackArtist,
                            album = album,
                            browseId = track.albumBrowseId.trim(),
                            weight = baseWeight + 45
                        )
                    )
                }
            }

            val artist = track.artist.trim()
            if (!isUsefulRecommendationArtist(artist)) return
            put(
                AlbumRecommendationSeed(
                    query = "$artist album",
                    artist = artist,
                    weight = baseWeight
                )
            )
        }

        state.smartProfile.topAlbums.take(6).forEachIndexed { index, profileSeed ->
            val parts = profileSeed.label.split(" • ", limit = 2)
            val album = parts.getOrNull(0).orEmpty().trim()
            val artist = parts.getOrNull(1).orEmpty().trim()
            if (isUsefulRecommendationAlbum(album, "") && isUsefulRecommendationArtist(artist)) {
                put(
                    AlbumRecommendationSeed(
                        query = profileSeed.query.ifBlank { "$album $artist album" },
                        artist = artist,
                        album = album,
                        weight = 520 + profileSeed.weight.coerceIn(0, 1_000) / 4 - index * 8
                    )
                )
            }
        }
        state.smartProfile.topArtists.take(8).forEachIndexed { index, profileSeed ->
            val artist = profileSeed.label.trim()
            if (isUsefulRecommendationArtist(artist)) {
                put(
                    AlbumRecommendationSeed(
                        query = profileSeed.query.ifBlank { "$artist album" },
                        artist = artist,
                        weight = 440 + profileSeed.weight.coerceIn(0, 1_000) / 5 - index * 8
                    )
                )
            }
        }
        state.currentTrack?.let { putTrack(it, 420) }
        state.recentListens.take(12).forEachIndexed { index, track -> putTrack(track, 390 - index * 9) }
        state.favorites.take(12).forEachIndexed { index, track -> putTrack(track, 340 - index * 7) }
        state.recentSearches.take(8).forEachIndexed { index, track -> putTrack(track, 210 - index * 6) }

        var directSeeds = seeds.values.count { it.artist.isNotBlank() || it.album.isNotBlank() }
        if (directSeeds in 1..5) {
            state.personalOrbitTracks.take(8).forEachIndexed { index, track -> putTrack(track, 170 - index * 6) }
            directSeeds = seeds.values.count { it.artist.isNotBlank() || it.album.isNotBlank() }
        }
        if (directSeeds < 4) {
            state.smartProfile.topMoods.take(2).forEachIndexed { index, profileSeed ->
                val mood = profileSeed.label.trim()
                if (mood.length >= 2) {
                    put(
                        AlbumRecommendationSeed(
                            query = "$mood album",
                            moodTags = setOf(mood),
                            weight = 120 + profileSeed.weight.coerceIn(0, 600) / 8 - index * 8
                        )
                    )
                }
            }
        }
        val values = seeds.values.toList()
        val albumSeeds = values.filter { it.album.isNotBlank() }.sortedByDescending { it.weight }
        val artistSeeds = values.filter { it.album.isBlank() && it.artist.isNotBlank() }.sortedByDescending { it.weight }
        val moodSeeds = values.filter { it.artist.isBlank() && it.album.isBlank() }.sortedByDescending { it.weight }
        val selected = LinkedHashSet<AlbumRecommendationSeed>()
        selected.addAll(albumSeeds.take(5))
        selected.addAll(artistSeeds.take(6))
        selected.addAll(moodSeeds.take(1))
        values.sortedByDescending { it.weight }.forEach { seed ->
            if (selected.size < HOME_ALBUM_SEED_LIMIT) selected += seed
        }
        return selected.take(HOME_ALBUM_SEED_LIMIT)
    }

    private fun rankAlbumRecommendations(
        remote: List<AlbumHit>,
        instant: List<AlbumHit>,
        state: LevyraUiState,
        limit: Int
    ): List<AlbumHit> {
        val candidates = mergeAlbums(remote, instant)
            .filter(::isCanonicalHomeAlbumHit)
            .filter { isPlausibleYoutubeMusicAlbumTitle(it.title) }
        if (candidates.isEmpty()) return emptyList()
        val allSeeds = albumRecommendationSeeds(state)
        val directSeeds = allSeeds.filter { it.artist.isNotBlank() || it.album.isNotBlank() }
        val scoringSeeds = directSeeds.ifEmpty { allSeeds }
        if (scoringSeeds.isEmpty()) return candidates.take(limit)

        val ranked: List<Pair<AlbumHit, Int>> = candidates.mapNotNull { album: AlbumHit ->
            val score: Int = scoringSeeds.maxOfOrNull { seed: AlbumRecommendationSeed ->
                val match = levyraAlbumRecommendationMatchScore(album, seed)
                if (match == LEVYRA_REJECTED_ALBUM_RECOMMENDATION_SCORE) LEVYRA_REJECTED_ALBUM_RECOMMENDATION_SCORE
                else seed.weight + match
            } ?: LEVYRA_REJECTED_ALBUM_RECOMMENDATION_SCORE
            if (score == LEVYRA_REJECTED_ALBUM_RECOMMENDATION_SCORE) null else Pair(album, score)
        }.sortedWith(
            compareByDescending<Pair<AlbumHit, Int>> { scored -> scored.second }
                .thenByDescending { scored -> scored.first.metadataConfidence }
                .thenBy { scored -> albumRecommendationTextKey(scored.first.artist) }
                .thenBy { scored -> albumRecommendationTextKey(scored.first.title) }
        )
        if (ranked.isEmpty()) return candidates.take(limit)

        val distinctSeedArtists = directSeeds
            .map { albumRecommendationTextKey(it.artist) }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val maxPerArtist = if (distinctSeedArtists <= 2) 4 else 2
        val artistCounts = HashMap<String, Int>()
        val selected = ArrayList<AlbumHit>(limit)
        ranked.forEach { scored: Pair<AlbumHit, Int> ->
            if (selected.size >= limit) return@forEach
            val album: AlbumHit = scored.first
            val artistKey = albumRecommendationTextKey(album.artist)
            val count = artistCounts[artistKey] ?: 0
            if (count < maxPerArtist) {
                selected.add(album)
                artistCounts[artistKey] = count + 1
            }
        }
        if (selected.size < limit) {
            candidates.asSequence()
                .filterNot { candidate: AlbumHit ->
                    selected.any { selectedAlbum: AlbumHit ->
                        albumRecommendationDeduplicationKey(selectedAlbum) == albumRecommendationDeduplicationKey(candidate)
                    }
                }
                .take(limit - selected.size)
                .forEach { candidate: AlbumHit -> selected.add(candidate) }
        }
        return selected
    }

    private fun isUsefulRecommendationArtist(value: String): Boolean {
        val key = albumRecommendationTextKey(value)
        if (key.length < 2) return false
        return key !in setOf("youtube", "youtube music", "various artists", "artisti vari", "unknown artist")
    }

    private fun isUsefulRecommendationAlbum(album: String, trackTitle: String): Boolean {
        if (!isPlausibleYoutubeMusicAlbumTitle(album)) return false
        val key = albumRecommendationTextKey(album)
        if (key.length < 2) return false
        if (key == albumRecommendationTextKey(trackTitle) && trackTitle.isNotBlank()) return false
        if (key in setOf("youtube", "youtube music", "single", "singolo", "ep")) return false
        return !key.endsWith(" single") && !key.endsWith(" singolo") && !key.endsWith(" ep")
    }

    fun openSettings() {
        _state.update { it.copy(showSettings = true) }
    }

    fun closeSettings() {
        _state.update { it.copy(showSettings = false) }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (silent && com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        appUpdates.checkForUpdates(silent)
    }

    fun dismissUpdatePrompt() = appUpdates.dismissUpdatePrompt()

    fun clearUpdateMessage() = appUpdates.clearUpdateMessage()

    fun setAnimationsEnabled(value: Boolean) {
        preferences.setAnimationsEnabled(value)
        val motionEnabled = value && _state.value.motionArtworkEnabled
        _state.update {
            it.copy(
                animationsEnabled = value,
                motionArtwork = if (motionEnabled) it.motionArtwork else null,
                motionArtworkLoading = if (motionEnabled) it.motionArtworkLoading else false,
                artistMotionArtwork = if (motionEnabled) it.artistMotionArtwork else null,
                albumMotionArtwork = if (motionEnabled) it.albumMotionArtwork else null
            )
        }
        if (motionEnabled) {
            _state.value.currentTrack?.let(::refreshMotionArtworkAround)
            refreshPageMotionArtwork()
        } else {
            motionArtwork.cancelResolution()
            cancelPageMotion()
        }
    }

    fun setMotionArtworkEnabled(value: Boolean) {
        _state.update {
            it.copy(
                motionArtworkEnabled = value,
                motionArtwork = if (value) it.motionArtwork else null,
                motionArtworkLoading = if (value) it.motionArtworkLoading else false,
                artistMotionArtwork = if (value) it.artistMotionArtwork else null,
                albumMotionArtwork = if (value) it.albumMotionArtwork else null
            )
        }
        viewModelScope.launch { preferences.setMotionArtworkEnabled(value) }
        if (value && _state.value.animationsEnabled) {
            _state.value.currentTrack?.let(::refreshMotionArtworkAround)
            refreshPageMotionArtwork()
        } else {
            motionArtwork.cancelResolution()
            cancelPageMotion()
        }
    }

    fun setDynamicColor(value: Boolean) {
        preferences.setDynamicColor(value)
        _state.update { it.copy(dynamicColor = value) }
    }

    fun setInterfaceSettings(value: LevyraInterfaceSettings) {
        val normalized = value.normalized()
        val previous = _state.value.interfaceSettings
        preferences.setInterfaceSettings(normalized)
        com.luc4n3x.levyra.feature.motion.MotionArtworkNetworkPolicy.updateWifiOnly(
            normalized.motionArtworkWifiOnly
        )
        LevyraTypographyController.apply(normalized.fontPreset)
        _state.update { it.copy(interfaceSettings = normalized) }
        localLibrarySortFlow.value = normalized.librarySort to normalized.librarySortDirection
        syncReleaseNotificationSetting(previous, normalized)
        if (previous.showResonance && !normalized.showResonance) {
            homeFeed.cancelResonanceComments()
        }
        if (shouldRefreshMotionArtworkOwnership(previous, normalized)) {
            motionArtwork.cancelResolution()
            cancelPageMotion()
            _state.update {
                it.copy(
                    motionArtwork = null,
                    motionArtworkLoading = false,
                    artistMotionArtwork = null,
                    albumMotionArtwork = null
                )
            }
            _state.value.currentTrack?.let(::refreshMotionArtworkAround)
            refreshPageMotionArtwork()
        }
        if (previous.enhanceVideoMetadata != normalized.enhanceVideoMetadata) {
            videoSectionMetadata.cancel()
            if (_state.value.exploreSamples.isNotEmpty()) {
                ensureMusicVideosLoaded(force = true)
            }
        }
    }

    private fun syncReleaseNotificationSetting(
        previous: LevyraInterfaceSettings,
        current: LevyraInterfaceSettings
    ) {
        if (previous.releaseNotificationsEnabled == current.releaseNotificationsEnabled) return
        releaseNotificationSettingsJob?.cancel()
        releaseNotificationSettingsJob = viewModelScope.launch(Dispatchers.IO) {
            val followed = followedArtistsStore.loadOrNull() ?: return@launch
            if (_state.value.interfaceSettings.releaseNotificationsEnabled != current.releaseNotificationsEnabled) {
                return@launch
            }
            if (!current.releaseNotificationsEnabled || followed.isEmpty()) {
                ReleaseRadarWorker.cancel(levyraContext)
                return@launch
            }
            followed.forEach { artist ->
                if (!_state.value.interfaceSettings.releaseNotificationsEnabled) return@launch
                followedArtistsStore.clearKnownReleases(artist.key)
            }
            if (_state.value.interfaceSettings.releaseNotificationsEnabled) {
                ReleaseRadarWorker.schedule(levyraContext)
            }
        }
    }

    fun setDownloadSettings(value: LevyraDownloadSettings) {
        val normalized = value.normalized()
        preferences.setDownloadSettings(normalized)
        offlineDownloads.lastDownloadQualityProbe = null
        _state.update { it.copy(downloadSettings = normalized) }
    }

    fun setSmartOfflineSettings(value: LevyraSmartOfflineSettings) {
        val normalized = value.normalized()
        val mutationId = smartOfflineSettingsMutationId.incrementAndGet()
        pendingSmartOfflineSettings = normalized
        _state.update { it.copy(smartOfflineSettings = normalized) }
        viewModelScope.launch(Dispatchers.IO) {
            smartOfflineSettingsMutationMutex.withLock {
                if (mutationId != smartOfflineSettingsMutationId.get()) return@withLock
                val saved = preferences.setSmartOfflineSettings(normalized)
                if (mutationId != smartOfflineSettingsMutationId.get()) return@withLock
                if (!saved) {
                    pendingSmartOfflineSettings = null
                    val persisted = preferences.smartOfflineSettings()
                    _state.update { it.copy(smartOfflineSettings = persisted) }
                    return@withLock
                }
                SmartOfflineScheduler.schedule(levyraContext, normalized)
                if (!normalized.enabled) SmartOfflineScheduler.cancelSmartDownloads(levyraContext)
            }
        }
    }

    fun refreshSmartOffline() {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        SmartOfflineScheduler.refresh(levyraContext, _state.value.smartOfflineSettings)
    }

    fun setBackupSettings(value: LevyraBackupSettings) = backupVault.setBackupSettings(value)

    fun pauseDownload(taskKey: String) = offlineDownloads.pauseDownload(taskKey)

    fun resumeDownload(taskKey: String) = offlineDownloads.resumeDownload(taskKey)

    fun cancelDownload(taskKey: String) = offlineDownloads.cancelDownload(taskKey)

    fun createBackup(uri: Uri) = backupVault.createBackup(uri)

    fun backupNow() = backupVault.backupNow()

    fun previewRestore(uri: Uri) = backupVault.previewRestore(uri)

    fun dismissRestorePreview() = backupVault.dismissRestorePreview()

    fun confirmRestore() = backupVault.confirmRestore()

    fun clearBackupMessage() = backupVault.clearBackupMessage()

    fun setBackupLocation(uri: Uri) = backupVault.setBackupLocation(uri)

    fun clearBackupLocation() = backupVault.clearBackupLocation()

    fun loadVaultSyncFile() = backupVault.loadSyncFile()

    fun createVaultSyncFile(uri: Uri) = backupVault.createSyncFile(uri)

    fun useExistingVaultSyncFile(uri: Uri) = backupVault.useExistingSyncFile(uri)

    fun updateVaultSyncFile() = backupVault.updateSyncFile()

    fun restoreVaultSyncFile() = backupVault.restoreSyncFile()

    fun unlinkVaultSyncFile() = backupVault.unlinkSyncFile()

    fun setPreUpdateBackupFailed(value: Boolean) = backupVault.setPreUpdateBackupFailed(value)

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private var playbackDiagnosticsReader: com.luc4n3x.levyra.player.PlaybackDiagnosticsReader? = null

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    internal suspend fun capturePlaybackDiagnostics(): com.luc4n3x.levyra.player.PlaybackDiagnosticSnapshot {
        val reader = playbackDiagnosticsReader
            ?: com.luc4n3x.levyra.player.PlaybackDiagnosticsReader(getApplication<Application>().applicationContext)
                .also { playbackDiagnosticsReader = it }
        val snapshot = _state.value
        val track = snapshot.currentTrack
        val activeStrategy = track?.let { resolver.activeStrategyFor(it, snapshot.isVideoMode) }.orEmpty()
        val activeResolution = track?.let { resolver.activeResolutionFor(it, snapshot.isVideoMode) }.orEmpty()
        return reader.capture(track, snapshot.isVideoMode, activeStrategy, activeResolution, resolver.recentResolutions())
    }

    fun refreshPlaybackDiagnostics(): String {
        val diagnostics = listOf(
            resolver.playbackDiagnostics(),
            providerRouter.diagnostics()
        ).filter { it.isNotBlank() }.joinToString("\n")
        _state.update { it.copy(playbackDiagnostics = diagnostics) }
        return diagnostics
    }

    private suspend fun refreshAfterRestore() {
        val snapshot = withContext(Dispatchers.IO) { preferences.snapshot() }
        val localModeChanged = com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() != snapshot.localModeEnabled
        com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.publish(snapshot.localModeEnabled)
        val favorites = withContext(Dispatchers.IO) { favoritesStore.load() }
        val favoriteTimestamps = withContext(Dispatchers.IO) { favoritesStore.loadTimestampsSuspending() }
        val playlists = playlistStore.loadAll()
        val playlistTags = playlistStore.allTags()
        val followed = followedArtistsStore.load()
        applyFollowedArtists(followed)
        favoritesController.applyExcludedArtists(excludedArtistsStore.load())
        pendingSeekMs = snapshot.lastPositionMs.coerceAtLeast(0L)
        val restoredTrack = snapshot.lastTrack?.copy(streamUrl = "", videoStreamUrl = "")
        val restoredAnimationsEnabled = snapshot.animationsEnabled &&
            !adaptivePlaybackPolicy.current(videoMode = false).lowRam
        motionArtwork.cancelResolution()
        com.luc4n3x.levyra.feature.motion.MotionArtworkNetworkPolicy.updateWifiOnly(
            snapshot.interfaceSettings.motionArtworkWifiOnly
        )
        _state.update {
            it.copy(
                favorites = favorites,
                favoriteIds = favorites.map { track -> track.id }.toSet(),
                favoriteTimestamps = favoriteTimestamps,
                playlists = playlists,
                playlistTags = playlistTags,
                recentSearches = LevyraPersonalOrbit.repairStoredHistory(snapshot.recentSearches),
                personalOrbitTracks = snapshot.personalOrbitTracks,
                userName = snapshot.userName,
                languageCode = snapshot.languageCode,
                animationsEnabled = restoredAnimationsEnabled,
                motionArtworkEnabled = snapshot.motionArtworkEnabled,
                motionArtwork = null,
                motionArtworkLoading = false,
                dynamicColor = snapshot.dynamicColor,
                sponsorBlockEnabled = snapshot.sponsorBlock,
                skipSilence = snapshot.skipSilence,
                audioQuality = snapshot.audioQuality,
                highQualityAudioMode = snapshot.highQualityAudioMode,
                audioNormalization = snapshot.audioNormalization,
                audioSettings = snapshot.audioSettings,
                playbackSpeed = snapshot.audioSettings.playbackSpeed,
                lyricsTranslationEnabled = snapshot.lyricsTranslationEnabled,
                themePreset = snapshot.themePreset,
                themeAccent = snapshot.themeAccent,
                interfaceSettings = snapshot.interfaceSettings,
                downloadSettings = snapshot.downloadSettings,
                backupSettings = snapshot.backupSettings,
                showOnboarding = !snapshot.onboarded,
                currentTrack = restoredTrack ?: it.currentTrack,
                positionMs = if (restoredTrack != null) pendingSeekMs else it.positionMs,
                durationMs = restoredTrack?.durationMs ?: it.durationMs,
                playbackDiagnostics = resolver.playbackDiagnostics()
            )
        }
        localLibrarySortFlow.value =
            snapshot.interfaceSettings.librarySort to snapshot.interfaceSettings.librarySortDirection
        LevyraTypographyController.apply(snapshot.interfaceSettings.fontPreset)
        LevyraMusicRegion.apply(snapshot.musicRegionId)
        resolver.setPreferredAudioLanguage(snapshot.preferredAudioLanguage)
        _preferredAudioLanguage.value = snapshot.preferredAudioLanguage
        _homeComposition.value = snapshot.homeCompositionSettings
        _hiddenHomePlaylists.value = snapshot.hiddenHomePlaylists
        if (_musicRegionId.value != snapshot.musicRegionId) {
            _musicRegionId.value = snapshot.musicRegionId
            freshCurrentsJob?.cancel()
            freshCurrentsLoadedLanguage = ""
            freshCurrentsRequestLanguage = ""
        }
        NewPipeRuntime.onConfigurationChanged()
        applyLanguageContent(snapshot.languageCode, refreshRemote = true)
        player.setSkipSilence(snapshot.skipSilence)
        player.setPremiumAudioSettings(snapshot.audioSettings, snapshot.audioNormalization)
        player.setPlayback(snapshot.audioSettings.playbackSpeed, snapshot.audioSettings.pitch)
        resolver.setAudioQuality(snapshot.audioQuality)
        resolver.setHighQualityAudioMode(snapshot.highQualityAudioMode)
        resolver.setQobuzEnabled(snapshot.qobuzEnabled)
        _qobuzEnabled.value = snapshot.qobuzEnabled
        PlaybackService.clearPreparedQueueNext()
        withContext(Dispatchers.IO) {
            queueEngine.restore(
                fallbackTracks = emptyList(),
                fallbackIndex = -1,
                fallbackPositionMs = 0L
            )
        }
        if (snapshot.motionArtworkEnabled && restoredAnimationsEnabled) {
            _state.value.currentTrack?.let(::refreshMotionArtworkAround)
        }
        withContext(Dispatchers.IO) {
            if (snapshot.interfaceSettings.releaseNotificationsEnabled && followed.isNotEmpty()) {
                followed.forEach { followedArtistsStore.clearKnownReleases(it.key) }
                ReleaseRadarWorker.schedule(levyraContext)
            } else {
                ReleaseRadarWorker.cancel(levyraContext)
            }
        }
        favoritesController.refreshForgottenFavorites()
        if (localModeChanged) {
            if (snapshot.localModeEnabled) enterLocalMode() else exitLocalMode()
        }
    }

    private var languageSwitchJob: Job? = null

    fun setLanguage(code: String) {
        val normalizedLanguage = LevyraLanguageCatalog.normalize(code)
        if (normalizedLanguage == _state.value.languageCode) return
        languageSwitchJob?.cancel()
        if (LevyraStrings.isLoaded(normalizedLanguage)) {
            commitLanguageChange(normalizedLanguage)
            return
        }
        languageSwitchJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                LevyraStrings.preload(normalizedLanguage)
            }
            if (normalizedLanguage != _state.value.languageCode) {
                commitLanguageChange(normalizedLanguage)
            }
        }
    }

    private fun commitLanguageChange(normalizedLanguage: String) {
        preferences.setLanguageCode(normalizedLanguage)
        applyLanguageContent(normalizedLanguage, refreshRemote = true, followNewLanguage = true)
        _state.value.artistProfile?.takeIf { _state.value.showArtist }?.let(artistProfiles::startArtistLore)
        _state.value.currentTrack?.let { track ->
            lyricsController.fetch(track)
            lyricsController.prefetchAround(track)
        }
    }

    private val _musicRegionId = MutableStateFlow(preferences.musicRegionId())
    val musicRegionId: StateFlow<String> = _musicRegionId.asStateFlow()

    fun setMusicRegion(regionId: String) {
        val normalizedRegion = LevyraMusicRegion.normalize(regionId)
        if (normalizedRegion == _musicRegionId.value) return
        _musicRegionId.value = normalizedRegion
        preferences.setMusicRegionId(normalizedRegion)
        preferences.setChartRegionId(normalizedRegion)
        NewPipeRuntime.onConfigurationChanged()
        freshCurrentsJob?.cancel()
        freshCurrentsLoadedLanguage = ""
        freshCurrentsRequestLanguage = ""
        val languageCode = _state.value.languageCode
        val chartRegion = ChartsCatalog.startupRegion(normalizedRegion, Locale.getDefault().country, languageCode)
        _state.update {
            it.copy(
                selectedChartId = chartRegion.id,
                exploreFreshTracks = emptyList(),
                exploreWorldFreshTracks = emptyList()
            )
        }
        applyLanguageContent(languageCode, refreshRemote = true)
    }

    private fun applyLanguageContent(languageCode: String, refreshRemote: Boolean, followNewLanguage: Boolean = false) {
        NewPipeRuntime.setLanguage(languageCode)
        searchController.engine.reset()
        homeFeed.resetForLanguageChange()
        val selectedChartRegion = ChartsCatalog.regionAfterLanguageChange(
            storedRegionId = preferences.chartRegionId(),
            currentRegionId = _state.value.selectedChartId,
            previousLanguageCode = _state.value.languageCode,
            languageCode = languageCode,
            followNewLanguage = followNewLanguage
        )
        if (followNewLanguage) preferences.setChartRegionId(selectedChartRegion.id)
        val localizedMoods = moodEngine.moodsForLanguage(languageCode)
        val selectedMood = localizedMoods.firstOrNull { it.id == _state.value.selectedMood?.id } ?: localizedMoods.firstOrNull()
        val homeSections = LevyraStartupCatalog.repairHomeSections(
            preferences.loadHomeSections(languageCode).ifEmpty { LevyraStartupCatalog.homeSections(languageCode) },
            languageCode
        )
        val homeTracks = homeSections.flatMap { it.tracks }.distinctBy { it.id }
        val chartTracks = LevyraStartupCatalog.repairTracks(
            preferences.loadChartTracks(languageCode, selectedChartRegion.id),
            languageCode
        )
        val chartCacheKey = chartsCacheKey(languageCode, selectedChartRegion.id)
        if (chartTracks.isEmpty()) {
            chartsByRegion.remove(chartCacheKey)
            chartsFreshAt.remove(chartCacheKey)
        } else {
            chartsByRegion[chartCacheKey] = chartTracks
        }
        val cachedOrbit = LevyraStartupCatalog.repairTracks(preferences.loadPersonalOrbitTracks(languageCode), languageCode)
        val seed = mergeTracks(cachedOrbit + _state.value.recentSearches + _state.value.favorites, homeTracks + chartTracks)
        val orbit = LevyraPersonalOrbit.build(
            currentTrack = _state.value.currentTrack,
            recentSearches = _state.value.recentSearches,
            favorites = _state.value.favorites,
            tracks = seed,
            homeSections = homeSections,
            charts = chartTracks,
            cachedOrbit = cachedOrbit,
            limit = LevyraPersonalOrbit.DISPLAY_LIMIT,
            languageCode = languageCode,
            discoveries = smartOrbitDiscoveries,
            excluded = smartOrbitExclusion()
        )
        val allTracks = mergeTracks(orbit + _state.value.recentSearches + _state.value.favorites, homeTracks + chartTracks)
        val recommendationState = _state.value.copy(
            languageCode = languageCode,
            selectedMood = selectedMood,
            homeSections = homeSections,
            charts = chartTracks,
            personalOrbitTracks = orbit,
            tracks = allTracks
        )
        val localizedSnapshot = homeSnapshotCache.load(languageCode)
        val localizedCachedArtists = localizedSnapshot?.homeArtists
            .orEmpty()
            .filter { artist ->
                artist.name.isNotBlank() &&
                    artist.browseId.isNotBlank() &&
                    artist.thumbnailUrl.isNotBlank() &&
                    artist.officialArtwork
            }
            .distinctBy { it.browseId.lowercase() }
            .take(HOME_ARTIST_SHELF_SIZE)
        val localAlbums = instantAlbumRecommendations(recommendationState, HOME_ALBUM_RECOMMENDATION_LIMIT)
        val instantAlbums = rankAlbumRecommendations(
            remote = preferences.loadHomeAlbums(languageCode),
            instant = localAlbums,
            state = recommendationState,
            limit = HOME_ALBUM_RECOMMENDATION_LIMIT
        ).ifEmpty { localAlbums }
        val exploreSnapshot = explore.resetForLanguage(languageCode)
        samples.resetLanguage()
        _state.update {
            it.copy(
                languageCode = languageCode,
                quickPickSeeds = LevyraStartupCatalog.quickPickSeeds(languageCode),
                moods = localizedMoods,
                tastes = moodEngine.tastesForLanguage(languageCode),
                selectedMood = selectedMood,
                selectedChartId = selectedChartRegion.id,
                homeSections = homeSections,
                homeAlbums = instantAlbums,
                homeArtists = localizedCachedArtists,
                homeResonanceTracks = localizedSnapshot?.resonanceTracks.orEmpty(),
                homeResonanceUpdatedAt = localizedSnapshot?.resonanceUpdatedAt ?: 0L,
                homeResonanceComments = localizedSnapshot?.resonanceComments.orEmpty(),
                homeArtistsLoading = HomeOfflinePolicy.remoteLoading(
                    localizedCachedArtists.isEmpty() && refreshRemote,
                    it.isDeviceOffline
                ),
                homeAlbumsLoading = HomeOfflinePolicy.remoteLoading(
                    instantAlbums.isEmpty() && refreshRemote,
                    it.isDeviceOffline
                ),
                isLoadingHome = HomeOfflinePolicy.remoteLoading(
                    refreshRemote && homeSections.isEmpty() && allTracks.isEmpty(),
                    it.isDeviceOffline
                ),
                homeError = null,
                charts = chartTracks,
                personalOrbitTracks = orbit,
                tracks = allTracks,
                searchResults = emptyList(),
                searchSuggestions = emptyList(),
                searchData = SearchResults(),
                searchError = null,
                isSearching = false,
                isLoadingCharts = HomeOfflinePolicy.remoteLoading(
                    refreshRemote && chartTracks.isEmpty(),
                    it.isDeviceOffline
                ),
                exploreZoneId = null,
                exploreCategoryParams = null,
                exploreCategories = exploreSnapshot?.categories.orEmpty(),
                exploreCategoryArtwork = exploreSnapshot?.artwork.orEmpty().withDistinctArtwork(),
                isExploreCategoriesLoading = false,
                isExploreLoading = false,
                exploreTracks = emptyList()
            )
        }
        val hasPlaybackHistory = _state.value.recentSearches.isNotEmpty() || _state.value.currentTrack != null
        warmPersistentOrbit(orbit, LevyraPersonalOrbit.DISPLAY_LIMIT, persist = hasPlaybackHistory)
        refreshMissingOfficialOrbitArtwork(orbit)
        persistHomeSnapshot()
        if (refreshRemote) {
            homeFeed.loadHomeFeed()
            loadCharts(selectedChartRegion.id)
            homeFeed.refreshAppleTrendingQuickPicks()
        }
        warmChartRegionMemoryCache()
    }

    fun restartOnboarding() {
        preferences.setOnboardingDraft(OnboardingDraft())
        _state.update { it.copy(showSettings = false, showOnboarding = true) }
    }

    fun playAll(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        leaveLiveRadioQueue()
        val startIndex = tracks.indexOf(autoplayStartTrack(tracks))
        queueEngine.replace(tracks, startIndex, keepPlaybackModes = true, radioEnabled = queueEngine.state.value.radioEnabled)
        queueIndex = startIndex
        startResolve(tracks[startIndex])
    }

    private fun autoplayStartTrack(tracks: List<Track>, random: Boolean = false): Track {
        val feedback = _state.value.recommendationFeedback
        val allowed = tracks.filterNot(feedback::isExplicitlyAvoided).ifEmpty { tracks }
        return if (random) allowed.random() else allowed.first()
    }

    private suspend fun refreshLocalQueueAvailability(tracks: List<Track>) {
        val localUris = tracks.mapNotNullTo(LinkedHashSet()) { track ->
            track.streamUrl.takeIf { it.startsWith("content://", ignoreCase = true) }
        }
        if (localUris.isEmpty()) {
            if (_state.value.queueUnavailableUris.isNotEmpty()) {
                _state.update { it.copy(queueUnavailableUris = emptySet()) }
            }
            return
        }
        val unavailable = withContext(Dispatchers.IO) {
            runCatching { localLibrary.unavailableContentUris(localUris) }.getOrDefault(emptySet())
        }
        if (unavailable != _state.value.queueUnavailableUris) {
            _state.update { it.copy(queueUnavailableUris = unavailable) }
        }
    }

    private fun observeQueueSpaces() {
        viewModelScope.launch {
            queueEngine.spaces.collect { spaces -> _state.update { it.copy(queueSpaces = spaces) } }
        }
    }

    private fun observeLocalLibrary() {
        viewModelScope.launch {
            localLibrary.status.collect { status ->
                _state.update { current ->
                    current.copy(
                        localLibrary = current.localLibrary.copy(
                            permissionGranted = status.permissionGranted,
                            scanning = status.scanning,
                            enriching = status.enriching,
                            lastScanAt = status.lastScanAt,
                            excludedFolders = status.excludedFolders,
                            message = localScanMessage(status)
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(localLibrary.availableMedia, localLibrarySortFlow) { rows, sort -> rows to sort }
                .collectLatest { (rows, sort) ->
                    val catalog = withContext(Dispatchers.Default) {
                        buildLocalLibraryCatalog(rows, sort.first, sort.second)
                    }
                    _state.update { it.copy(localLibrary = it.localLibrary.copy(catalog = catalog)) }
                }
        }
        viewModelScope.launch {
            confirmedLocalTrackIds(localLibrary.status, localLibrary::readAvailableTrackIds)
                .flowOn(Dispatchers.Default)
                .collect(::pruneMissingLocalSpeedDialPins)
        }
    }

    private fun localScanMessage(status: LocalLibraryStatus): String {
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        if (status.scanning) return strings.localScanning
        val result = status.lastResult ?: return ""
        return when {
            result.permissionDenied -> strings.localPermissionRequired
            result.failed -> strings.localScanFailed
            result.skippedUnchanged -> strings.localScanUpToDate
            else -> strings.formatLocalScanSummary(
                result.added,
                result.updated + result.moved,
                result.missing + result.removed
            )
        }
    }

    fun requestLocalLibraryScan(mode: LocalScanMode, force: Boolean = false) {
        localLibrary.requestScan(mode, force)
    }

    fun saveLocalAudioTags(
        identityKey: String,
        edits: com.luc4n3x.levyra.data.locallibrary.LocalTagEdits,
        onResult: (com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = localLibrary.saveTags(identityKey, edits)
            if (result is com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult.Success) {
                applyEditedLocalMedia(result.media.toLocalTrack())
            }
            onResult(result)
        }
    }

    fun loadLocalEmbeddedLyrics(identityKey: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            onResult(localLibrary.embeddedLyrics(identityKey))
        }
    }

    private fun applyEditedLocalMedia(edited: Track) {
        fun Track.withLocalEdit(): Track = if (streamUrl != edited.streamUrl) {
            this
        } else {
            copy(
                title = edited.title,
                artist = edited.artist,
                album = edited.album,
                thumbnailUrl = edited.thumbnailUrl,
                largeThumbnailUrl = edited.largeThumbnailUrl,
                year = edited.year,
                albumArtist = edited.albumArtist,
                trackNumber = edited.trackNumber,
                discNumber = edited.discNumber
            )
        }
        val snapshot = _state.value
        val affectsPlayback = snapshot.currentTrack?.streamUrl == edited.streamUrl ||
            snapshot.queue.any { it.streamUrl == edited.streamUrl }
        if (!affectsPlayback) return
        _state.update { current ->
            current.copy(
                currentTrack = current.currentTrack?.withLocalEdit(),
                queue = current.queue.map { it.withLocalEdit() }
            )
        }
        queueEngine.updateTrackMetadata(edited)
        PlaybackService.publishTrackMetadata(edited)
        if (snapshot.currentTrack?.streamUrl == edited.streamUrl) updateWidget()
    }

    fun refreshLocalLibraryAccess() {
        if (localLibrary.refreshPermission()) localLibrary.requestScan(LocalScanMode.Quick)
    }

    fun setLocalFolderExcluded(folderKey: String, excluded: Boolean) {
        localLibrary.setFolderExcluded(folderKey, excluded)
    }

    fun playLocalTracks(tracks: List<Track>, track: Track) {
        if (tracks.isEmpty()) return
        if (_state.value.isVideoMode) _state.update { it.copy(isVideoMode = false) }
        val index = tracks.indexOfFirst { samePlayableTrack(it, track) }.coerceAtLeast(0)
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            playOfflineQueue(tracks, index)
        } else {
            playFrom(tracks, track)
        }
    }

    fun playLocalTracksShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playOfflineQueue(shuffled, 0)
    }

    fun setLocalModeEnabled(enabled: Boolean) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() == enabled) return
        com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.setEnabled(levyraContext, enabled)
        if (enabled) {
            enterLocalMode()
        } else {
            exitLocalMode()
        }
    }

    private fun enterLocalMode() {
        cancelOnlineWorkForLocalMode()
        val snapshot = _state.value
        val currentTrack = snapshot.currentTrack
        val keepPlaying = currentTrack != null &&
            !snapshot.isVideoMode &&
            isLocalPlaybackTrack(currentTrack) &&
            isTrackAllowedInLocalMode(currentTrack, snapshot)
        if (!keepPlaying && currentTrack != null) {
            playJob?.cancel()
            pendingResumeJob?.cancel()
            pendingResumeJob = null
            streamTransitionId++
            playbackGeneration.begin("")
            player.stop()
        }
        val nextTab = com.luc4n3x.levyra.data.locallibrary.coerceTabForLocalMode(snapshot.selectedTab, localMode = true)
        _state.update { current -> localModeEnteredState(current, nextTab, keepPlaying) }
        localLibrary.startMediaStoreObserver()
        refreshLocalLibraryAccess()
        updateWidget()
        lyricsController.enterLocalMode(currentTrack.takeIf { keepPlaying })
    }

    private fun cancelOnlineWorkForLocalMode() {
        coldStartRefreshJob?.cancel()
        coldStartRefreshJob = null
        homeFeed.homeFeedJob?.cancel()
        homeFeed.homeAlbumsJob?.cancel()
        homeFeed.homeArtistsJob?.cancel()
        homeFeed.homeResonanceJob?.cancel()
        homeFeed.homeResonanceCommentsJob?.cancel()
        chartsJob?.cancel()
        chartPrefetchJob?.cancel()
        chartMemoryWarmJob?.cancel()
        chartEnrichJob?.cancel()
        radarJob?.cancel()
        similarSongsJob?.cancel()
        appleNewThisWeekJob?.cancel()
        freshCurrentsJob?.cancel()
        radio.clearRadioJob()
        radio.cancelLevyraMix()
        cancelBackgroundWarmups(cancelList = true)
        cancelResolutionSideJobs()
        lyricsController.cancelRequests()
        artistProfiles.cancelRequests()
        albumDetailController.cancelLoad()
        motionArtwork.cancelPageMotion()
        searchController.engine.onQueryChanged("", _state.value.languageCode)
        relaySession.shutdown()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ReleaseRadarWorker.cancel(levyraContext) }
            runCatching { SmartOfflineScheduler.cancel(levyraContext) }
        }
    }

    private fun localModeEnteredState(current: LevyraUiState, nextTab: com.luc4n3x.levyra.domain.LevyraTab, keepPlaying: Boolean): LevyraUiState {
        val entered = current.copy(
            selectedTab = nextTab,
            query = "",
            isSearching = false,
            isLoadingHome = false,
            isLoadingCharts = false,
            homeAlbumsLoading = false,
            homeArtistsLoading = false,
            showAlbum = false,
            showArtist = false,
            playlistHitPreview = null,
            showJam = false,
            showRecognition = false,
            showYourSound = false,
            showListeningInsights = false,
            showListeningRecap = false,
            showUpdatePrompt = false,
            motionArtwork = null,
            motionArtworkLoading = false,
            artistMotionArtwork = null,
            albumMotionArtwork = null,
            similarSongs = emptyList(),
            similarSongsLoading = false,
            youtubeEngagement = YoutubeEngagementState(),
            playerError = null
        )
        if (keepPlaying) return entered
        return entered.copy(
            isVideoMode = false,
            liveRadioStation = null,
            isPlaying = false,
            isResolving = false,
            currentTrack = null,
            positionMs = 0L,
            bufferedPositionMs = 0L,
            durationMs = 0L
        )
    }

    private fun exitLocalMode() {
        localLibrary.stopMediaStoreObserver()
        relaySession.startIfActivated()
        viewModelScope.launch(Dispatchers.IO) {
            val current = _state.value
            if (current.interfaceSettings.releaseNotificationsEnabled && current.followedArtists.isNotEmpty()) {
                runCatching { ReleaseRadarWorker.schedule(levyraContext) }
            }
            runCatching { SmartOfflineScheduler.schedule(levyraContext, current.smartOfflineSettings) }
        }
        if (!_state.value.isDeviceOffline) {
            homeFeed.refreshRemoteHomeContent()
            loadCharts(deferUntilHomeIdle = false)
        }
    }

    private fun localTrackIdSet(state: LevyraUiState): Set<String> =
        state.localLibrary.catalog.songs.mapTo(HashSet()) { it.id }

    private fun isTrackAllowedInLocalMode(
        track: Track,
        state: LevyraUiState,
        localTrackIds: Set<String> = localTrackIdSet(state)
    ): Boolean =
        com.luc4n3x.levyra.data.locallibrary.isLocalModePlayableTrack(
            track = track,
            downloadedTrackIds = state.downloadedTrackIds,
            localTrackIds = localTrackIds
        )

    private fun nextPlayableQueueTrack(respectRepeatOne: Boolean): Track? {
        if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            return queueEngine.next(respectRepeatOne = respectRepeatOne)
        }
        val state = _state.value
        val localIds = localTrackIdSet(state)
        val limit = queueEngine.state.value.tracks.size.coerceAtLeast(1)
        repeat(limit) {
            val candidate = queueEngine.next(respectRepeatOne = respectRepeatOne) ?: return null
            if (isTrackAllowedInLocalMode(candidate, state, localIds)) return candidate
        }
        return null
    }

    private fun previousPlayableQueueTrack(): Track? {
        if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            return queueEngine.previous()
        }
        val state = _state.value
        val localIds = localTrackIdSet(state)
        val limit = queueEngine.state.value.tracks.size.coerceAtLeast(1)
        repeat(limit) {
            val candidate = queueEngine.previous() ?: return null
            if (isTrackAllowedInLocalMode(candidate, state, localIds)) return candidate
        }
        return null
    }

    fun playStoryPost(post: StoryPost) {
        val track = post.toTrack()
        val snapshot = _state.value
        val finished = snapshot.currentTrack?.id == track.id && !snapshot.isPlaying &&
            track.durationMs > 0L && snapshot.positionMs >= track.durationMs - STORY_POST_END_SLACK_MS
        if (snapshot.currentTrack?.id != track.id || finished) {
            _state.update { it.withExplicitPlaybackMode(videoMode = post.kind == StoryPostKind.Video) }
            playFrom(listOf(track), track)
        } else if (!snapshot.isPlaying) {
            play()
        }
        openPlayerScreen()
    }

    fun showStoryPostVideo() {
        val snapshot = _state.value
        if (snapshot.isVideoMode || snapshot.isResolving) return
        val current = snapshot.currentTrack?.takeIf { it.isStoryPost() } ?: return
        val track = storyPosts.posts.value
            .firstOrNull { it.trackId == current.id && it.kind == StoryPostKind.Video }
            ?.toTrack() ?: return
        val loadedPositionMs = player.positionForTrack(current)
        val index = queueEngine.state.value.currentIndex
        if (index >= 0) queueEngine.updateTrackAt(index, track)
        _state.update { it.withExplicitPlaybackMode(videoMode = true).copy(currentTrack = track) }
        if (loadedPositionMs != null) {
            player.replaceSource(track = track, positionMs = loadedPositionMs, videoMode = true, playWhenReady = player.isPlaying)
        }
    }

    fun switchQueueSpace(spaceId: String) {
        if (spaceId.isBlank() || spaceId == _state.value.activeQueueSpaceId) return
        if (_state.value.jam.isActive) {
            jamController.rejectGuestLocalMutation()
            return
        }
        queueSpaceJob?.cancel()
        queueSpaceJob = viewModelScope.launch { performQueueSpaceSwitch(spaceId) }
    }

    private suspend fun performQueueSpaceSwitch(spaceId: String) {
        leaveLiveRadioQueue()
        val wasPlaying = _state.value.isPlaying
        val outgoingPositionMs = _state.value.currentTrack?.let { player.positionMs.coerceAtLeast(0L) }
        _state.update { it.copy(queueSwitching = true) }
        val loaded = try {
            playJob?.cancel()
            playbackGeneration.begin("")
            streamTransitionId++
            cancelResolutionSideJobs()
            player.pause()
            withContext(Dispatchers.IO) { queueEngine.switchSpace(spaceId, outgoingPositionMs) }
        } finally {
            _state.update { it.copy(queueSwitching = false) }
        }
        if (loaded == null || loaded.spaceId != spaceId) {
            if (wasPlaying) play()
            return
        }
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        val name = queueSpaceDisplayName(_state.value.queueSpaces.firstOrNull { it.id == spaceId }, strings)
        loopCurrentQueueOnCompletion = loaded.tracks.size > 1
        queueIndex = loaded.currentIndex
        _state.update { it.copy(offlineExportMessage = strings.formatQueueSpaceSwitched(name)) }
        val target = loaded.currentTrack
        if (target == null) {
            player.stop()
            pendingSeekMs = 0L
            _state.update {
                it.copy(
                    currentTrack = null,
                    isPlaying = false,
                    isResolving = false,
                    positionMs = 0L,
                    bufferedPositionMs = 0L,
                    durationMs = 0L,
                    motionArtwork = null,
                    motionArtworkLoading = false,
                    playerError = null
                )
            }
            updateWidget()
            return
        }
        pendingSeekMs = loaded.positionMs
        startResolve(target, startPaused = !wasPlaying)
    }

    fun createQueueSpace(name: String, seedWithCurrentQueue: Boolean = false) {
        val tracks = if (seedWithCurrentQueue) _state.value.queue else emptyList()
        viewModelScope.launch { queueEngine.createSpace(name, tracks) }
    }

    fun renameQueueSpace(spaceId: String, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { queueEngine.renameSpace(spaceId, name) }
    }

    fun duplicateQueueSpace(spaceId: String) {
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        val source = _state.value.queueSpaces.firstOrNull { it.id == spaceId }
        val name = duplicatedQueueSpaceName(queueSpaceDisplayName(source, strings))
        viewModelScope.launch { queueEngine.duplicateSpace(spaceId, name) }
    }

    fun clearQueueSpace(spaceId: String) {
        if (spaceId == _state.value.activeQueueSpaceId) {
            closePlayer()
            return
        }
        viewModelScope.launch { queueEngine.clearSpace(spaceId) }
    }

    fun deleteQueueSpace(spaceId: String) {
        val spaces = _state.value.queueSpaces
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        if (spaces.size <= 1) {
            _state.update { it.copy(offlineExportMessage = strings.queueSpaceDeleteLast) }
            return
        }
        if (spaceId != _state.value.activeQueueSpaceId) {
            viewModelScope.launch { queueEngine.deleteSpace(spaceId) }
            return
        }
        queueSpaceJob?.cancel()
        queueSpaceJob = viewModelScope.launch {
            val fallback = spaces.firstOrNull { it.id != spaceId } ?: return@launch
            performQueueSpaceSwitch(fallback.id)
            if (queueEngine.state.value.spaceId == spaceId) return@launch
            queueEngine.deleteSpace(spaceId)
        }
    }

    fun addTracksToQueueSpace(spaceId: String, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        if (spaceId == _state.value.activeQueueSpaceId) {
            addTracksToQueue(tracks)
            return
        }
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        val name = queueSpaceDisplayName(_state.value.queueSpaces.firstOrNull { it.id == spaceId }, strings)
        viewModelScope.launch {
            if (queueEngine.appendToSpace(spaceId, tracks)) {
                _state.update {
                    it.copy(offlineExportMessage = "$name: ${strings.formatTrackCount(tracks.size)}")
                }
            }
        }
    }

    fun prepareQueueSpacePlaylist(spaceId: String) {
        if (spaceId.isBlank()) return
        queuePlaylistExportJob?.cancel()
        queuePlaylistExportGeneration += 1L
        val requestGeneration = queuePlaylistExportGeneration
        _state.update {
            it.copy(queuePlaylistLoadingSpaceId = spaceId, queuePlaylistDraft = null)
        }
        queuePlaylistExportJob = viewModelScope.launch {
            val export = loadQueueSpacePlaylist(spaceId)
            if (requestGeneration != queuePlaylistExportGeneration) return@launch
            val strings = LevyraStrings.forCode(_state.value.languageCode)
            _state.update { current ->
                when {
                    export == null -> current.copy(
                        queuePlaylistLoadingSpaceId = null,
                        offlineExportMessage = strings.mixLabSaveFailed
                    )
                    export.tracks.isEmpty() -> current.copy(
                        queuePlaylistLoadingSpaceId = null,
                        offlineExportMessage = strings.queueEmpty
                    )
                    else -> current.copy(
                        queuePlaylistLoadingSpaceId = null,
                        queuePlaylistDraft = QueuePlaylistDraft(spaceId, export.tracks),
                        offlineExportMessage = if (export.skippedCount > 0) {
                            "${strings.formatTrackCount(export.skippedCount)} · ${strings.localFileUnavailable}"
                        } else {
                            current.offlineExportMessage
                        }
                    )
                }
            }
        }
    }

    fun dismissQueuePlaylistDraft() {
        _state.update { it.copy(queuePlaylistDraft = null) }
    }

    private suspend fun loadQueueSpacePlaylist(spaceId: String): QueuePlaylistExport? {
        val tracks = withContext(Dispatchers.IO) { queueEngine.tracksForSpace(spaceId) }
            ?: return null
        return prepareQueuePlaylistExport(tracks)
    }

    private fun isUnavailableLocalTrack(track: Track): Boolean =
        track.streamUrl.startsWith("content://", ignoreCase = true) &&
            track.streamUrl in _state.value.queueUnavailableUris

    private fun personalCollectionPlaybackError(): String {
        val code = _state.value.languageCode
        return if (hasInternetCapableNetwork()) {
            LevyraStrings.forCode(code).localFileUnavailable
        } else {
            com.luc4n3x.levyra.ui.i18n.LevyraPersonalCollectionCatalog.forCode(code)
                .error(com.luc4n3x.levyra.data.collections.CollectionSyncError.Offline)
        }
    }

    private fun skipUnavailableCollectionTrack(track: Track) {
        if (_state.value.currentTrack?.id != track.id) return
        val now = android.os.SystemClock.elapsedRealtime()
        while (collectionSkipTimestamps.isNotEmpty() && now - collectionSkipTimestamps.first() > COLLECTION_SKIP_WINDOW_MS) {
            collectionSkipTimestamps.removeFirst()
        }
        val queueSize = queueEngine.state.value.tracks.size
        if (queueSize <= 1 || collectionSkipTimestamps.size >= (queueSize - 1).coerceAtMost(MAX_UNAVAILABLE_LOCAL_SKIPS)) return
        collectionSkipTimestamps.addLast(now)
        nextLocal()
    }

    private fun handleUnavailableLocalTrack(track: Track) {
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        localLibrary.requestScan(LocalScanMode.Quick, force = true)
        val queueSize = queueEngine.state.value.tracks.size
        val canSkip = queueSize > 1 &&
            consecutiveUnavailableLocalSkips < queueSize.coerceAtMost(MAX_UNAVAILABLE_LOCAL_SKIPS)
        _state.update {
            it.copy(
                isResolving = false,
                isPlaying = false,
                currentTrack = track.copy(streamUrl = ""),
                playerError = strings.localFileUnavailable
            )
        }
        if (canSkip) {
            consecutiveUnavailableLocalSkips++
            nextLocal()
        } else {
            consecutiveUnavailableLocalSkips = 0
            player.stop()
        }
    }

    fun addToQueue(track: Track) {
        if (routeJamAction(JamAction.AddTrack(toJamTrack(track)))) return
        if (shouldPromptForQueueDestination(_state.value.queueSpaces)) {
            _state.update { current ->
                current.copy(
                    pendingQueueAddTracks = mergePendingQueueDestinationTracks(
                        current.pendingQueueAddTracks,
                        listOf(track)
                    )
                )
            }
            return
        }
        addToQueueLocal(track)
    }

    fun dismissQueueDestinationPicker() {
        if (_state.value.pendingQueueAddTracks.isEmpty()) return
        _state.update { it.copy(pendingQueueAddTracks = emptyList()) }
    }

    fun addPendingTrackToQueueSpace(spaceId: String) {
        val pending = _state.value.pendingQueueAddTracks
        if (pending.isEmpty()) return
        _state.update { it.copy(pendingQueueAddTracks = emptyList()) }
        if (spaceId == _state.value.activeQueueSpaceId) {
            pending.forEach(::addToQueueLocal)
            return
        }
        addTracksToQueueSpace(spaceId, pending)
    }

    private fun addToQueueLocal(track: Track) {
        val preserved = liveRadio.liveRadioQueueSnapshot
        if (preserved != null) {
            val updatedTracks = queueTracksAfterAddLast(preserved.tracks, listOf(track))
            liveRadio.liveRadioQueueSnapshot = preserved.copy(
                tracks = updatedTracks,
                generation = preserved.generation + 1L
            )
        } else {
            queueEngine.markManualPicks(listOf(track))
            queueEngine.addLast(track)
            refreshQueuePrefetch()
        }
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update { it.copy(offlineExportMessage = "${strings.addToQueue}: ${track.title}") }
    }

    fun addTracksToQueue(tracks: List<Track>) {
        val cleanTracks = tracks.distinctBy { it.id.ifBlank { "${it.title}|${it.artist}" } }
        if (cleanTracks.isEmpty()) return
        if (_state.value.jam.isActive) {
            val jam = _state.value.jam
            when {
                cleanTracks.size == 1 -> routeJamAction(JamAction.AddTrack(toJamTrack(cleanTracks.first())))
                jam.supportsBatchAddTracks -> routeJamAction(JamAction.AddTracks(cleanTracks.map(::toJamTrack)))
                else -> {
                    jamController.rejectGuestLocalMutation()
                    val strings = LevyraStrings.forCode(_state.value.languageCode)
                    _state.update { it.copy(offlineExportMessage = strings.jamNotAuthorized) }
                }
            }
            return
        }
        val preserved = liveRadio.liveRadioQueueSnapshot
        if (preserved != null) {
            val updatedTracks = queueTracksAfterAddLast(preserved.tracks, cleanTracks)
            liveRadio.liveRadioQueueSnapshot = preserved.copy(
                tracks = updatedTracks,
                generation = preserved.generation + 1L
            )
        } else {
            queueEngine.addLast(cleanTracks)
            refreshQueuePrefetch()
        }
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update {
            it.copy(offlineExportMessage = "${strings.addToQueue}: ${strings.formatTrackCount(cleanTracks.size)}")
        }
    }

    fun setPlaylistCover(playlistId: String, source: Uri, crop: PlaylistCoverCrop) =
        playlistLibrary.setPlaylistCover(playlistId, source, crop)

    fun resetPlaylistCover(playlistId: String) = playlistLibrary.resetPlaylistCover(playlistId)

    fun playTracksNext(tracks: List<Track>) {
        val cleanTracks = tracks.distinctBy { it.id.ifBlank { "${it.title}|${it.artist}" } }
        if (cleanTracks.isEmpty()) return
        if (_state.value.jam.isActive) {
            routeJamAction(JamAction.PlayNextTracks(cleanTracks.map(::toJamTrack)))
            return
        }
        if (!liveRadio.playNextInPreservedLiveRadioQueue(cleanTracks)) {
            queueEngine.playNext(cleanTracks)
            refreshQueuePrefetch()
        }
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update {
            it.copy(offlineExportMessage = "${strings.playNext}: ${strings.formatTrackCount(cleanTracks.size)}")
        }
    }

    fun playNext(track: Track) {
        if (_state.value.jam.isActive) {
            routeJamAction(JamAction.PlayNextTracks(listOf(toJamTrack(track))))
            return
        }
        if (!liveRadio.playNextInPreservedLiveRadioQueue(listOf(track))) {
            queueEngine.markManualPicks(listOf(track))
            queueEngine.playNext(track)
            refreshQueuePrefetch()
        }
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update { it.copy(offlineExportMessage = "${strings.playNext}: ${track.title}") }
    }

    fun removeFromQueue(index: Int) {
        val track = _state.value.queue.getOrNull(index) ?: return
        if (routeJamAction(JamAction.RemoveTrack(track.id))) return
        removeFromQueueLocal(index)
    }

    fun removeFromQueue(track: Track, expectedSpaceId: String) {
        if (routeJamAction(JamAction.RemoveTrack(track.id))) return
        val snapshot = queueEngine.remove(expectedSpaceId, track) ?: return
        if (snapshot.tracks.isEmpty()) {
            closePlayer()
        } else {
            refreshQueuePrefetch()
        }
        refreshSmartOrbit()
    }

    fun removeTracksFromQueue(indices: Collection<Int>) {
        val snapshot = _state.value
        val currentIndex = snapshot.queueCurrentIndex
        val targets = indices.filterTo(sortedSetOf<Int>()) {
            it in snapshot.queue.indices && it != currentIndex
        }
        if (targets.isEmpty()) return
        if (snapshot.jam.isActive) {
            targets.forEach { index ->
                snapshot.queue.getOrNull(index)?.let { routeJamAction(JamAction.RemoveTrack(it.id)) }
            }
            return
        }
        val updated = queueEngine.removeIndices(targets)
        if (updated.tracks.isEmpty()) closePlayer() else refreshQueuePrefetch()
        refreshSmartOrbit()
    }

    private fun removeFromQueueLocal(index: Int) {
        val snapshot = queueEngine.remove(index)
        if (snapshot.tracks.isEmpty()) {
            closePlayer()
        } else {
            refreshQueuePrefetch()
        }
        refreshSmartOrbit()
    }

    fun undoQueueRemoval() {
        if (jamController.rejectGuestLocalMutation()) return
        queueEngine.undoRemove()
        refreshQueuePrefetch()
    }

    fun moveQueueItem(from: Int, to: Int) {
        if (jamController.rejectGuestLocalMutation()) return
        queueEngine.move(from, to)
        refreshQueuePrefetch()
    }

    fun toggleContinuousRadio() = radio.toggleContinuousRadio()

    fun startSongRadio() = radio.startSongRadio()

    fun startSongRadioFrom(track: Track) {
        playFrom(listOf(track), track)
        startSongRadio()
    }

    suspend fun artistRadioTracks(track: Track): List<Track> =
        listOf(track) + repository.radio(track, _state.value.languageCode, 30, diversify = true).filterNot { it.id == track.id }

    suspend fun searchSongs(query: String, limit: Int): List<Track> =
        runCatchingPreservingCancellation { repository.search(query, limit, _state.value.languageCode) }
            .getOrNull()
            .orEmpty()

    fun playSimilarSong(track: Track) {
        val jam = _state.value.jam
        if (jam.role != JamRole.Guest) {
            queueEngine.playNext(track)
            playQueueTrack(track)
            return
        }
        val existingIndex = jam.session?.queue?.indexOfFirst { it.id == track.id } ?: -1
        when (jamSimilarSongAction(jam, existingIndex)) {
            JamSimilarSongAction.SelectExisting -> routeJamAction(JamAction.SelectIndex(existingIndex))
            JamSimilarSongAction.AddOnly -> routeJamAction(JamAction.AddTrack(toJamTrack(track)))
            JamSimilarSongAction.Reject -> jamController.rejectGuestLocalMutation()
            JamSimilarSongAction.AddThenSelect -> jamSession.addAndSelectJamTrack(track)
        }
    }

    private fun observeSimilarSongsSeed() {
        similarSongsSeedJob?.cancel()
        similarSongsSeedJob = viewModelScope.launch {
            val seedTrack = _state.map { it.currentTrack }.distinctUntilChanged()
            val playerVisible = _state.map { it.selectedTab == LevyraTab.Player }.distinctUntilChanged()
            combine(seedTrack, playerVisible, ::Pair).collect { (track, visible) ->
                refreshSimilarSongs(track, visible)
            }
        }
    }

    private fun refreshSimilarSongs(track: Track?, playerVisible: Boolean) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() || track == null || !playerVisible) {
            if (similarSongsJob?.isActive == true) {
                similarSongsJob?.cancel()
                similarSongsSeedIdentity = ""
            }
            similarSongsJob = null
            if (track == null) {
                similarSongsSeedIdentity = ""
                if (_state.value.similarSongs.isNotEmpty() || _state.value.similarSongsLoading) {
                    _state.update { it.copy(similarSongs = emptyList(), similarSongsLoading = false) }
                }
            }
            return
        }

        val seedIdentity = playbackIdentity(track)
        if (seedIdentity == similarSongsSeedIdentity) return
        similarSongsJob?.cancel()
        similarSongsSeedIdentity = seedIdentity
        val generation = similarSongsGeneration.incrementAndGet()
        _state.update { it.copy(similarSongs = emptyList(), similarSongsLoading = true) }
        similarSongsJob = viewModelScope.launch {
            try {
                delay(SIMILAR_SONGS_DEBOUNCE_MS)
                val pool = try {
                    repository.radio(track, _state.value.languageCode, SimilarSongsSelector.POOL_SIZE)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                if (generation != similarSongsGeneration.get()) return@launch
                rememberRelatedCandidates(track, pool)
                val exclusions = _state.value.artistExclusions
                val queuedTracks = queueEngine.state.value.tracks
                val bonusScores = smartOrbitPool.bonusScores
                val rankingProfile = smartRankingProfile(bonusScores)
                val selected = withContext(Dispatchers.Default) {
                    val allowed = exclusions.filterTracks(pool)
                    val ordered = rankingProfile?.let { profile ->
                        ListeningSignalRanker.rank(
                            candidates = allowed,
                            profile = profile,
                            limit = allowed.size,
                            contextArtist = track.artist,
                            bonusScores = bonusScores
                        )
                    } ?: allowed
                    SimilarSongsSelector.select(
                        candidates = ordered,
                        seed = track,
                        excludedIdentities = queuedTracks.mapTo(HashSet(), ::playbackIdentity)
                    )
                }
                if (generation != similarSongsGeneration.get()) return@launch
                if (selected.isEmpty()) similarSongsSeedIdentity = ""
                _state.update { it.copy(similarSongs = selected, similarSongsLoading = false) }
            } finally {
                if (generation == similarSongsGeneration.get() && _state.value.similarSongsLoading) {
                    _state.update { it.copy(similarSongsLoading = false) }
                }
            }
        }
    }

    fun setLyricsTranslationEnabled(value: Boolean) {
        preferences.setLyricsTranslationEnabled(value)
        _state.update {
            it.copy(
                lyricsTranslationEnabled = value,
                lyricsTranslationState = if (value) LyricsTranslationState.PENDING else LyricsTranslationState.DISABLED
            )
        }
        _state.value.currentTrack?.let { track ->
            lyricsController.applyTranslationSetting(track)
            lyricsController.prefetchAround(track)
        }
    }

    fun setLyricsProviderOrdering(ordering: LyricsProviderOrdering) {
        val stable = LyricsProviderOrdering.decode(ordering.encode())
        _state.update { it.copy(lyricsProviderOrdering = stable) }
        viewModelScope.launch {
            preferences.setLyricsProviderOrdering(stable)
            _state.value.currentTrack?.let { track ->
                lyricsController.fetch(track)
                lyricsController.prefetchAround(track)
            }
        }
    }

    fun adjustLyricsLatencyOffset(routeKey: String?, bluetooth: Boolean, deltaMs: Long) {
        updateLyricsLatencyProfiles { profiles ->
            profiles.withLatencyOffset(routeKey, bluetooth, profiles.resolve(routeKey, bluetooth) + deltaMs)
        }
    }

    fun clearLyricsLatencyOffset(routeKey: String) {
        updateLyricsLatencyProfiles { profiles -> profiles.withoutDevice(routeKey) }
    }

    fun adjustLyricsTrackOffset(trackId: String, deltaMs: Long) {
        updateLyricsLatencyProfiles { profiles ->
            profiles.withTrackOffset(trackId, profiles.trackOffsetMs(trackId) + deltaMs)
        }
    }

    fun setLyricsTrackOffset(trackId: String, offsetMs: Long) {
        updateLyricsLatencyProfiles { profiles -> profiles.withTrackOffset(trackId, offsetMs) }
    }

    private fun updateLyricsLatencyProfiles(transform: (LyricsLatencyProfiles) -> LyricsLatencyProfiles) {
        var updatedProfile: LyricsLatencyProfiles? = null
        _state.update { current ->
            val updated = transform(current.lyricsLatencyProfiles)
            updatedProfile = updated.takeIf { it != current.lyricsLatencyProfiles }
            current.copy(lyricsLatencyProfiles = updated)
        }
        updatedProfile?.let { profile ->
            viewModelScope.launch { preferences.setLyricsLatencyProfiles(profile) }
        }
    }

    fun selectChart(regionId: String) {
        val normalizedRegionId = ChartsCatalog.supportedRegion(regionId)?.id ?: return
        if (preferences.chartRegionId() != normalizedRegionId) preferences.setChartRegionId(normalizedRegionId)
        val current = _state.value
        if (
            !ChartsCatalog.requiresReload(
                requestedId = normalizedRegionId,
                currentId = current.selectedChartId,
                hasCharts = current.charts.isNotEmpty(),
                isLoading = current.isLoadingCharts
            )
        ) return
        val languageCode = current.languageCode
        val cached = chartsByRegion[chartsCacheKey(languageCode, normalizedRegionId)].orEmpty()
        _state.update {
            it.copy(
                selectedChartId = normalizedRegionId,
                charts = cached,
                isLoadingCharts = cached.isEmpty()
            )
        }
        loadCharts(normalizedRegionId)
        prefetchChartRegions(normalizedRegionId)
        if (cached.isNotEmpty()) upgradeSelectedChartArtwork(normalizedRegionId)
    }

    private fun upgradeSelectedChartArtwork(regionId: String) {
        val languageCode = _state.value.languageCode
        val charts = _state.value.charts.takeIf { _state.value.selectedChartId == regionId }.orEmpty()
        if (charts.none(::isChartArtworkPlaceholder)) return
        chartArtworkJob?.cancel()
        chartArtworkJob = viewModelScope.launch(Dispatchers.IO) {
            val country = ChartsCatalog.region(regionId).country
            var latest: List<Track>? = null
            for (batch in charts.filter(::isChartArtworkPlaceholder).chunked(CHART_ARTWORK_BATCH_SIZE)) {
                val replacements = chartsRepository.officialChartArtwork(batch, country)
                    .filterNot(::isChartArtworkPlaceholder)
                    .associateBy { it.id }
                if (!isActive) return@launch
                if (replacements.isEmpty()) continue
                _state.update { current ->
                    if (current.selectedChartId != regionId || current.languageCode != languageCode) return@update current
                    val next = current.charts.map { track ->
                        if (isChartArtworkPlaceholder(track)) replacements[track.id] ?: track else track
                    }
                    if (next == current.charts) current else current.copy(charts = next).also { latest = next }
                }
            }
            val updated = latest ?: return@launch
            val current = _state.value
            if (current.charts !== updated || current.selectedChartId != regionId || current.languageCode != languageCode) return@launch
            chartsByRegion[chartsCacheKey(languageCode, regionId)] = updated
            preferences.saveChartTracks(updated, languageCode, regionId)
        }
    }

    private fun warmChartRegionMemoryCache() {
        chartMemoryWarmJob?.cancel()
        chartCatalogPrimeJob?.cancel()
        chartMemoryWarmJob = viewModelScope.launch(Dispatchers.IO) {
            val languageCode = _state.value.languageCode
            val regionIds = if (chartWarmupCompact) {
                listOf(_state.value.selectedChartId)
            } else {
                ChartsCatalog.regions.map { it.id }
            }
            val stored = preferences.loadChartTracksByRegion(languageCode, regionIds)
            stored.forEach { (regionId, tracks) ->
                val repaired = LevyraStartupCatalog.repairTracks(tracks, languageCode)
                if (repaired.isNotEmpty()) chartsByRegion[chartsCacheKey(languageCode, regionId)] = repaired
            }

            val editorial = runCatching { chartsRepository.cachedCountryCharts(50) }.getOrDefault(emptyMap())
            val selectedId = _state.value.selectedChartId
            editorial.forEach { (regionId, tracks) ->
                if (tracks.isNotEmpty() && (!chartWarmupCompact || regionId in regionIds)) {
                    val cacheKey = chartsCacheKey(languageCode, regionId)
                    val stored = chartsByRegion[cacheKey].orEmpty()
                    if (stored.map(Track::id) != tracks.map(Track::id)) {
                        chartsByRegion[cacheKey] = tracks
                        if (regionId == selectedId) preferences.saveChartTracks(tracks, languageCode, regionId)
                    }
                }
            }
            if (!isActive || _state.value.languageCode != languageCode) return@launch

            val selected = chartsByRegion[chartsCacheKey(languageCode, selectedId)].orEmpty()
            if (selected.isNotEmpty() && selected.map(Track::id) != _state.value.charts.map(Track::id)) {
                publishPrefetchedCharts(languageCode, selectedId, selected)
                persistHomeSnapshot()
            }
            primeAllChartRegions(languageCode)
        }
    }

    private fun primeAllChartRegions(languageCode: String) {
        chartCatalogPrimeJob?.cancel()
        if (chartWarmupCompact) return
        val appContext = getApplication<Application>().applicationContext
        val concurrency = if (adaptivePlaybackPolicy.current(videoMode = false).lowRam) 1 else 2
        chartCatalogPrimeJob = viewModelScope.launch(Dispatchers.IO) {
            val semaphore = Semaphore(concurrency)
            ChartsCatalog.regions.take(CHART_PRIME_REGION_COUNT).map { region ->
                async {
                    semaphore.withPermit {
                        if (!isActive || _state.value.languageCode != languageCode) return@withPermit
                        val cacheKey = chartsCacheKey(languageCode, region.id)
                        if (isChartCacheFresh(cacheKey) || chartsByRegion[cacheKey].orEmpty().isNotEmpty()) return@withPermit
                        val result = runCatching { chartsRepository.topSongs(region.country) }.getOrDefault(emptyList())
                        if (result.isEmpty() || !isActive || _state.value.languageCode != languageCode) return@withPermit
                        chartsByRegion[cacheKey] = result
                        chartsFreshAt[cacheKey] = System.currentTimeMillis()
                        preferences.saveChartTracks(result, languageCode, region.id)
                        LevyraArtworkCache.preloadHome(appContext, result, 8)
                        publishPrefetchedCharts(languageCode, region.id, result)
                    }
                }
            }.awaitAll()
        }
    }

    private fun prefetchChartRegions(anchorRegionId: String) {
        val languageCode = _state.value.languageCode
        val regions = ChartsCatalog.regions
        val anchorIndex = regions.indexOfFirst { it.id == anchorRegionId }.coerceAtLeast(0)
        val candidateIds = buildList {
            addAll(regions.drop(anchorIndex + 1).take(4).map { it.id })
            addAll(regions.take(anchorIndex).takeLast(2).map { it.id })
            addAll(listOf("it", "us", "gb", "es", "fr", "de"))
        }
            .asSequence()
            .distinct()
            .filter { it != anchorRegionId }
            .take(8)
            .toList()
        if (candidateIds.isEmpty()) return
        chartPrefetchJob?.cancel()
        val appContext = getApplication<Application>().applicationContext
        chartPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val semaphore = Semaphore(3)
            candidateIds.map { regionId ->
                async {
                    semaphore.withPermit {
                        if (!isActive || _state.value.languageCode != languageCode) return@withPermit
                        val cacheKey = chartsCacheKey(languageCode, regionId)
                        if (chartsByRegion[cacheKey].orEmpty().isNotEmpty()) return@withPermit
                        val stored = preferences.loadChartTracks(languageCode, regionId)
                        if (stored.isNotEmpty()) {
                            chartsByRegion[cacheKey] = stored
                            LevyraArtworkCache.preloadHome(appContext, stored, 8)
                            publishPrefetchedCharts(languageCode, regionId, stored)
                            return@withPermit
                        }
                        val region = ChartsCatalog.region(regionId)
                        val result = runCatching { chartsRepository.topSongs(region.country) }.getOrDefault(emptyList())
                        if (result.isEmpty() || !isActive || _state.value.languageCode != languageCode) return@withPermit
                        chartsByRegion[cacheKey] = result
                        chartsFreshAt[cacheKey] = System.currentTimeMillis()
                        preferences.saveChartTracks(result, languageCode, regionId)
                        LevyraArtworkCache.preloadHome(appContext, result, 8)
                        publishPrefetchedCharts(languageCode, regionId, result)
                    }
                }
            }.awaitAll()
        }
    }

    private fun publishPrefetchedCharts(languageCode: String, regionId: String, charts: List<Track>) {
        if (_state.value.languageCode != languageCode || _state.value.selectedChartId != regionId) return
        _state.update { current ->
            if (current.languageCode != languageCode || current.selectedChartId != regionId) current
            else current.copy(charts = charts, isLoadingCharts = false)
        }
        if (_state.value.selectedChartId == regionId) upgradeSelectedChartArtwork(regionId)
    }

    private fun loadCharts(regionId: String = _state.value.selectedChartId, deferUntilHomeIdle: Boolean = false) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            chartsJob?.cancel()
            _state.update { if (it.isLoadingCharts) it.copy(isLoadingCharts = false) else it }
            return
        }
        val requestGeneration = chartsRequestGeneration.incrementAndGet()
        chartsJob?.cancel()
        chartsJob = viewModelScope.launch {
            val initialState = _state.value
            val languageCode = initialState.languageCode
            val cacheKey = chartsCacheKey(languageCode, regionId)
            val hasVisibleCharts = initialState.charts.isNotEmpty()
            val hasRegionData = chartsByRegion.containsKey(cacheKey)
            if (!isActive || _state.value.languageCode != languageCode || _state.value.selectedChartId != regionId) return@launch
            _state.update { current ->
                if (current.selectedChartId != regionId) current
                else current.copy(
                    isLoadingCharts = HomeOfflinePolicy.remoteLoading(
                        current.isLoadingCharts || !hasVisibleCharts,
                        current.isDeviceOffline
                    )
                )
            }

            if (isChartCacheFresh(cacheKey)) {
                val cached = chartsByRegion[cacheKey].orEmpty()
                _state.update { current ->
                    if (current.selectedChartId != regionId || cached.isEmpty()) current
                    else current.copy(charts = cached, isLoadingCharts = false)
                }
                upgradeSelectedChartArtwork(regionId)
                return@launch
            }

            if (!hasRegionData) {
                val stored = withContext(Dispatchers.IO) { preferences.loadChartTracks(languageCode, regionId) }
                if (stored.isNotEmpty()) {
                    chartsByRegion[chartsCacheKey(languageCode, regionId)] = stored
                    if (
                        isActive &&
                        chartsRequestGeneration.get() == requestGeneration &&
                        _state.value.languageCode == languageCode &&
                        _state.value.selectedChartId == regionId
                    ) {
                        _state.update { current ->
                            if (current.selectedChartId != regionId) current
                            else current.copy(charts = stored, isLoadingCharts = false)
                        }
                        upgradeSelectedChartArtwork(regionId)
                    }
                }
            }

            if (!HomeOfflinePolicy.shouldAttemptRemoteRefresh(_state.value.isDeviceOffline)) {
                _state.update { current ->
                    if (current.isLoadingCharts) current.copy(isLoadingCharts = false) else current
                }
                return@launch
            }

            val region = ChartsCatalog.region(regionId)
            val result = try {
                chartsRepository.topSongs(region.country)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Charts refresh failed for %s", regionId)
                emptyList()
            }
            if (
                !isActive ||
                chartsRequestGeneration.get() != requestGeneration ||
                _state.value.languageCode != languageCode ||
                _state.value.selectedChartId != regionId
            ) return@launch

            if (result.isEmpty()) {
                _state.update { current ->
                    if (current.selectedChartId == regionId) current.copy(isLoadingCharts = false) else current
                }
                return@launch
            }

            chartArtworkJob?.cancel()
            chartsByRegion[cacheKey] = result
            chartsFreshAt[cacheKey] = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                preferences.saveChartTracks(result, languageCode, regionId)
            }
            if (deferUntilHomeIdle && _state.value.charts != result) awaitHomeUiIdle()
            if (
                !isActive ||
                chartsRequestGeneration.get() != requestGeneration ||
                _state.value.languageCode != languageCode ||
                _state.value.selectedChartId != regionId
            ) return@launch

            _state.update { current ->
                if (current.selectedChartId != regionId) current
                else if (current.charts == result && !current.isLoadingCharts) current
                else current.copy(charts = result, isLoadingCharts = false)
            }
            upgradeSelectedChartArtwork(regionId)
            persistHomeSnapshot()
            homeFeed.refreshHomeResonanceIfStale()
            val startupPlan = homeStartupWorkPlan()
            viewModelScope.launch(Dispatchers.IO) {
                if (deferUntilHomeIdle) awaitHomeUiIdle(startupPlan)
                LevyraArtworkCache.preloadHome(
                    getApplication<Application>().applicationContext,
                    result,
                    startupPlan.chartArtworkCount
                )
            }
            enrichCharts(regionId, result, deferUntilHomeIdle)
            refreshOfficialMetadataBatch(result, 6, deferUntilHomeIdle)
        }
    }

    private fun enrichCharts(regionId: String, charts: List<Track>, deferUntilHomeIdle: Boolean = false) {
        chartEnrichJob?.cancel()
        chartEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            val startupPlan = homeStartupWorkPlan()
            val enrichmentCount = if (deferUntilHomeIdle) startupPlan.chartEnrichmentCount else 6
            val hot = charts.take(enrichmentCount)
            val semaphore = Semaphore(if (deferUntilHomeIdle) startupPlan.chartEnrichmentConcurrency else 2)
            val replacements = coroutineScope {
                hot.mapIndexed { index, entry ->
                    async {
                        semaphore.withPermit {
                            enrichChartEntry(
                                regionId = regionId,
                                entry = entry,
                                warm = index < if (deferUntilHomeIdle) startupPlan.chartWarmCount else 2,
                                deferUntilHomeIdle = deferUntilHomeIdle
                            )
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            if (replacements.isEmpty() || !isActive || _state.value.selectedChartId != regionId) return@launch
            if (deferUntilHomeIdle) awaitHomeUiIdle()
            _state.update { current ->
                if (current.selectedChartId != regionId) return@update current
                val updatedCharts = current.charts.map { chart -> replacements[chart.id] ?: chart }
                if (updatedCharts == current.charts) current else current.copy(charts = updatedCharts)
            }
            persistHomeSnapshot()
        }
    }

    private suspend fun enrichChartEntry(
        regionId: String,
        entry: Track,
        warm: Boolean,
        deferUntilHomeIdle: Boolean = false
    ): Pair<String, Track>? {
        if (!currentCoroutineContext().isActive || _state.value.selectedChartId != regionId) return null
        if (deferUntilHomeIdle) awaitHomeUiIdle()
        val match = if (entry.videoUrl.isNotBlank()) {
            entry
        } else {
            runCatchingPreservingCancellation {
                repository.searchSongMatch(entry.title, entry.artist, _state.value.languageCode)
            }.getOrNull() ?: return null
        }
        if (!currentCoroutineContext().isActive || _state.value.selectedChartId != regionId) return null
        val enriched = LevyraPersonalOrbit.preferAlbumArtwork(entry, match).copy(
            id = match.id,
            videoUrl = match.videoUrl,
            durationMs = if (match.durationMs > 0L) match.durationMs else entry.durationMs
        )
        if (warm) {
            if (deferUntilHomeIdle) awaitHomeUiIdle()
            val resolved = resolver.prefetch(match)
            if (resolved != null) runCatching { playbackWarmup.prime(resolved) }
        }
        return entry.id to enriched
    }

    val searchHiddenListens: StateFlow<Set<String>> = searchController.searchHiddenListens

    init {
        searchController.restoreHiddenListens()
    }

    fun removeRecentSearch(track: Track) = searchController.removeRecentSearch(track)

    fun toggleFavorite(track: Track) = favoritesController.toggleFavorite(track)

    fun setAutomationSettings(value: LevyraAutomationSettings) {
        val normalized = value.normalized()
        val previous = _state.value.automationSettings
        if (normalized == previous) return
        _state.update { it.copy(automationSettings = normalized) }
        viewModelScope.launch(Dispatchers.IO) {
            applyAutomationSettings(normalized, persist = true)
        }
        if (normalized.freshDiscovery != previous.freshDiscovery) refreshSmartOrbit()
    }

    private suspend fun applyAutomationSettings(
        requested: LevyraAutomationSettings,
        persist: Boolean
    ) {
        automationMutationMutex.withLock {
            val latest = _state.value.automationSettings
            if (persist && latest != requested) return
            val effective = if (persist) requested else latest
            if (persist) preferences.setAutomationSettings(effective)
            com.luc4n3x.levyra.player.BedtimeSleepScheduler.apply(
                getApplication<Application>().applicationContext,
                effective
            )
        }
    }

    fun toggleCurrentAlbumFavorite() = albumDetailController.toggleFavorite()

    fun toggleFavorites(tracks: List<Track>) = favoritesController.toggleFavorites(tracks)

    fun likeAllTracks(tracks: List<Track>) = favoritesController.likeAllTracks(tracks)

    fun removeFavorites(tracks: List<Track>) = favoritesController.removeFavorites(tracks)

    fun exportCurrentTrack() {
        val track = _state.value.currentTrack ?: return
        exportTrack(track)
    }

    fun openArtist(track: Track) {
        val reference = artistReferenceOf(track) ?: return
        openArtistReference(name = reference.name, browseId = reference.browseId)
    }

    suspend fun trackCredits(track: Track, retry: Boolean = false): TrackCredits =
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) TrackCredits()
        else trackCreditsRepository.load(track, retry)

    suspend fun playerArtistProfile(track: Track): ArtistProfile? {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() || track.isLiveRadio()) return null
        val credit = withContext(Dispatchers.Default) { artistCredits(track.artist, track.artistBrowseIds).firstOrNull() }
        val name = credit?.name?.takeIf { it.isNotBlank() } ?: track.artist
        return try {
            artistRepository.profile(credit?.browseId.orEmpty(), name)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Player artist profile failed for %s", name)
            null
        }
    }

    suspend fun playerArtistHits(track: Track, resolveArtwork: Boolean): List<ArtistHit> {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() || track.isLiveRadio()) return emptyList()
        return withContext(Dispatchers.Default) {
            resolvePlayerArtistHits(
                track = track,
                resolveArtwork = resolveArtwork,
                findByBrowseId = { browseId, name ->
                    runCatchingPreservingCancellation {
                        artistRepository.artistHit(browseId, name)
                    }.getOrNull()
                },
                findByName = { name ->
                    runCatchingPreservingCancellation {
                        artistRepository.artistHitFor(name)
                    }.getOrNull()
                }
            )
        }
    }

    fun openArtistFromPlayer(track: Track) {
        val reference = artistReferenceOf(track) ?: return
        restorePlayerReturnDetail()
        openArtistReference(name = reference.name, browseId = reference.browseId)
        if (_state.value.selectedTab == LevyraTab.Player) {
            moveToTab(previousTab(LevyraTab.Player), rememberCurrent = false)
        }
    }

    fun openArtistFromPlayer(hit: ArtistHit) {
        restorePlayerReturnDetail()
        openArtistReference(
            name = hit.name,
            browseId = hit.browseId,
            artworkHint = hit.thumbnailUrl
        )
        if (_state.value.selectedTab == LevyraTab.Player) {
            moveToTab(previousTab(LevyraTab.Player), rememberCurrent = false)
        }
    }

    fun openAlbumFromPlayer(album: AlbumHit) {
        restorePlayerReturnDetail()
        openAlbum(album)
        if (_state.value.selectedTab == LevyraTab.Player) {
            moveToTab(previousTab(LevyraTab.Player), rememberCurrent = false)
        }
    }

    fun openArtistFromAlbum() {
        val album = _state.value.albumDetail?.album ?: return
        openArtistReference(name = album.artist, browseId = album.artistBrowseId)
    }

    fun openArtistRelease(release: ArtistRelease, artistName: String) {
        openAlbumInternal(
            album = AlbumHit(
                title = release.title,
                artist = artistName.ifBlank { release.subtitle },
                year = release.year,
                thumbnailUrl = release.thumbnailUrl,
                query = listOf(release.title, artistName.ifBlank { release.subtitle }, "album").filter { it.isNotBlank() }.joinToString(" "),
                browseId = release.browseId
            ),
            returnTarget = DetailReturnTarget.Artist
        )
    }

    fun openArtistByName(name: String) {
        openArtistReference(name = name, browseId = "")
    }

    private fun openArtistReference(name: String, browseId: String, artworkHint: String = "") {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        playerReturnDetail = null
        val clean = name.trim()
        val normalizedBrowseId = browseId.trim()
        if (!isNavigableArtistName(clean)) return
        val requestedArtistListStateKey = nextArtistListStateKey(normalizedBrowseId)
        artistProfiles.cancelRequests()
        motionArtwork.cancelArtist()
        val previous = _state.value
        val previousProfileMatches = previous.artistProfile?.let { profile ->
            if (normalizedBrowseId.isNotBlank()) {
                profile.browseId.equals(normalizedBrowseId, ignoreCase = true)
            } else {
                profile.name.equals(clean, ignoreCase = true)
            }
        } == true
        val previousAlbum = previous.albumDetail
        val previousProfile = previous.artistProfile
        if (previous.showAlbum && previousAlbum != null) {
            pushDetailPage(DetailPage.AlbumPage(previousAlbum))
        } else if (previous.showArtist && previousProfile != null && !previousProfileMatches) {
            pushDetailPage(
                DetailPage.ArtistPage(
                    profile = previousProfile,
                    listStateKey = previous.artistListStateKey.ifBlank {
                        nextArtistListStateKey(previousProfile.browseId)
                    }
                )
            )
        }
        artistProfiles.load(clean, normalizedBrowseId, artworkHint, requestedArtistListStateKey)
    }

    fun closeArtist() {
        artistProfiles.cancelRequests()
        motionArtwork.cancelArtist()
        if (restoreDetailPage()) return
        _state.update {
            it.copy(
                showArtist = false,
                artistLoading = false,
                artistError = null,
                artistMotionArtwork = null,
                showAlbum = false,
                detailReturnTarget = DetailReturnTarget.None
            )
        }
    }

    fun openAlbum(album: AlbumHit) {
        openAlbumInternal(album, DetailReturnTarget.None)
    }

    fun openReleaseRadarEntry(entry: ReleaseRadarEntry) {
        val album = releaseRadarAlbumHit(entry)
        if (album != null) {
            openAlbum(album)
        } else {
            searchNow(releaseRadarSearchQuery(entry))
        }
    }

    private fun openAlbumInternal(album: AlbumHit, returnTarget: DetailReturnTarget) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        playerReturnDetail = null
        albumDetailController.cancelLoad()
        motionArtwork.cancelAlbum()
        if (returnTarget != DetailReturnTarget.Artist) {
            artistProfiles.cancelRequests()
            motionArtwork.cancelArtist()
        }
        val previous = _state.value
        val current = previous.albumDetail
        val sameAlbum = current != null && current.album.title.equals(album.title, ignoreCase = true) && current.album.artist.equals(album.artist, ignoreCase = true)
        val keepsArtistParent = returnTarget == DetailReturnTarget.Artist && previous.showArtist
        if (previous.showAlbum && current != null && !sameAlbum) {
            pushDetailPage(DetailPage.AlbumPage(current))
        } else if (!keepsArtistParent && previous.showArtist && previous.artistProfile != null) {
            pushDetailPage(
                DetailPage.ArtistPage(
                    profile = previous.artistProfile,
                    listStateKey = previous.artistListStateKey.ifBlank {
                        nextArtistListStateKey(previous.artistProfile.browseId)
                    }
                )
            )
        }
        _state.update { state ->
            val keepArtistParent = returnTarget == DetailReturnTarget.Artist && state.showArtist
            state.copy(
                showAlbum = true,
                albumLoading = true,
                albumError = null,
                albumDetail = if (sameAlbum) current else AlbumDetail(album, "", emptyList()),
                albumMotionArtwork = if (sameAlbum) state.albumMotionArtwork else null,
                showArtist = keepArtistParent,
                artistLoading = if (keepArtistParent) state.artistLoading else false,
                artistError = if (keepArtistParent) state.artistError else null,
                openPlaylist = null,
                detailReturnTarget = if (keepArtistParent) DetailReturnTarget.Artist else DetailReturnTarget.None
            )
        }
        albumDetailController.load(album)
    }

    fun closeAlbum() {
        albumDetailController.cancelLoad()
        motionArtwork.cancelAlbum()
        val current = _state.value
        if (current.detailReturnTarget == DetailReturnTarget.Artist && current.showArtist) {
            _state.update {
                it.copy(
                    showAlbum = false,
                    albumLoading = false,
                    albumError = null,
                    albumMotionArtwork = null,
                    showArtist = true,
                    detailReturnTarget = DetailReturnTarget.None
                )
            }
            return
        }
        if (restoreDetailPage()) return
        _state.update {
            it.copy(
                showAlbum = false,
                albumLoading = false,
                albumError = null,
                albumMotionArtwork = null,
                showArtist = false,
                detailReturnTarget = DetailReturnTarget.None
            )
        }
    }

    fun openPlayerScreen() {
        playerReturnDetail = playerReturnDetailOf(_state.value)
        albumDetailController.cancelLoad()
        playlistLibrary.cancelPlaylistHit()
        artistProfiles.cancelRequests()
        cancelPageMotion()
        detailBackStack.clear()
        _state.update {
            it.copy(
                showAlbum = false,
                showArtist = false,
                openPlaylist = null,
                playlistHitPreview = null,
                albumLoading = false,
                artistLoading = false,
                albumMotionArtwork = null,
                artistMotionArtwork = null,
                detailReturnTarget = DetailReturnTarget.None
            )
        }
        moveToTab(LevyraTab.Player, rememberCurrent = true)
        _state.value.currentTrack?.let(::refreshMotionArtworkAround)
    }

    private fun playerReturnDetailOf(state: LevyraUiState): PlayerReturnDetail? {
        val detailVisible = state.showAlbum || state.showArtist ||
            state.openPlaylist != null || state.playlistHitPreview != null
        return if (detailVisible) {
            PlayerReturnDetail(
                flags = DetailFlags(
                    showAlbum = state.showAlbum,
                    showArtist = state.showArtist,
                    albumLoading = state.albumLoading,
                    artistLoading = state.artistLoading
                ),
                openPlaylistId = state.openPlaylist?.id,
                playlistHitPreview = state.playlistHitPreview,
                detailReturnTarget = state.detailReturnTarget,
                backStack = detailBackStack.toList()
            )
        } else {
            null
        }
    }

    fun revealPlayerReturnDetail() = restorePlayerReturnDetail()

    private fun restorePlayerReturnDetail() {
        val saved = playerReturnDetail ?: return
        playerReturnDetail = null
        val current = _state.value
        val detailVisible = current.showAlbum || current.showArtist ||
            current.openPlaylist != null || current.playlistHitPreview != null
        if (detailVisible) return
        detailBackStack.clear()
        saved.backStack.forEach(detailBackStack::addLast)
        _state.update { state ->
            state.copy(
                showAlbum = saved.flags.showAlbum,
                showArtist = saved.flags.showArtist,
                openPlaylist = saved.openPlaylistId?.let { id -> state.playlists.firstOrNull { it.id == id } },
                playlistHitPreview = saved.playlistHitPreview,
                detailReturnTarget = saved.detailReturnTarget
            )
        }
        resumeRestoredDetailLoads(saved)
        refreshPageMotionArtwork()
    }

    private fun resumeRestoredDetailLoads(saved: PlayerReturnDetail) {
        val restored = _state.value
        if (saved.flags.showArtist) {
            restored.artistProfile?.let { profile ->
                if (saved.flags.artistLoading) {
                    openArtistReference(profile.name, profile.browseId, profile.thumbnailUrl)
                } else {
                    artistProfiles.startArtistLore(profile)
                }
            }
        }
        if (saved.flags.showAlbum && saved.flags.albumLoading) {
            restored.albumDetail?.album?.let { album -> openAlbumInternal(album, saved.detailReturnTarget) }
        }
        saved.playlistHitPreview?.takeIf { it.loading }?.let { preview -> openPlaylistHit(preview.hit) }
    }

    fun playAlbumSong(track: Track) {
        val detail = _state.value.albumDetail ?: return
        playFrom(detail.tracks, track, loopOnCompletion = true)
    }

    fun playCurrentAlbum() {
        val detail = _state.value.albumDetail ?: return
        if (detail.tracks.isEmpty()) return
        playFrom(detail.tracks, autoplayStartTrack(detail.tracks), loopOnCompletion = true)
    }

    fun shuffleCurrentAlbum() {
        val detail = _state.value.albumDetail ?: return
        if (detail.tracks.isEmpty() || _state.value.jam.role == JamRole.Guest) return
        if (!queueEngine.state.value.shuffleEnabled) queueEngine.setShuffle(true)
        playFrom(detail.tracks, autoplayStartTrack(detail.tracks, random = true), loopOnCompletion = true)
    }

    fun exportCurrentAlbum() {
        val detail = _state.value.albumDetail ?: return
        startBatchDownload(
            kind = BatchDownloadKind.Album,
            canonicalId = detail.album.browseId.ifBlank { detail.album.audioPlaylistId },
            title = detail.album.title,
            artworkUrl = detail.album.thumbnailUrl,
            tracks = detail.tracks
        )
    }

    fun exportAlbumHit(album: AlbumHit) {
        viewModelScope.launch {
            val detail = runCatchingPreservingCancellation {
                providerRouter.albumDetail(album, _state.value.languageCode)
            }.onFailure { Timber.w(it, "album batch download lookup failed") }.getOrNull()
            val tracks = detail?.tracks.orEmpty()
            if (tracks.isEmpty()) {
                _state.update { it.copy(offlineExportMessage = albumBatchUnavailableMessage()) }
                return@launch
            }
            startBatchDownload(
                kind = BatchDownloadKind.Album,
                canonicalId = album.browseId.ifBlank { album.audioPlaylistId },
                title = album.title,
                artworkUrl = album.thumbnailUrl,
                tracks = tracks
            )
        }
    }

    fun exportOpenPlaylist() {
        val playlist = _state.value.openPlaylist ?: return
        startBatchDownload(
            kind = BatchDownloadKind.Playlist,
            canonicalId = playlist.id,
            title = playlist.name,
            artworkUrl = playlist.coverUrl,
            tracks = playlist.items().flatMap { it.playableTracks() }.distinctBy { it.id }
        )
    }

    fun exportPlaylistHit(playlist: PlaylistHit) {
        val playlistId = playlist.playlistId.ifBlank { return }
        viewModelScope.launch {
            val content = runCatchingPreservingCancellation {
                playlistLibrary.playlistHitContent(playlist, REMOTE_PLAYLIST_TRACK_LIMIT)
            }.onFailure { Timber.w(it, "playlist batch download lookup failed") }.getOrNull()
            val tracks = content?.tracks.orEmpty()
            if (tracks.isEmpty()) {
                _state.update { it.copy(offlineExportMessage = playlistBatchUnavailableMessage()) }
                return@launch
            }
            startBatchDownload(
                kind = BatchDownloadKind.Playlist,
                canonicalId = playlistId,
                title = content?.hit?.title ?: playlist.title,
                artworkUrl = content?.hit?.thumbnailUrl ?: playlist.thumbnailUrl,
                tracks = tracks
            )
        }
    }

    fun playPlaylistHit(playlist: PlaylistHit) {
        if (playlist.playlistId.isBlank()) return
        viewModelScope.launch {
            val tracks = runCatchingPreservingCancellation {
                playlistLibrary.playlistHitContent(playlist, REMOTE_PLAYLIST_TRACK_LIMIT).tracks
            }.onFailure { Timber.w(it, "playlist playback lookup failed") }.getOrNull().orEmpty()
            if (tracks.isEmpty()) {
                _state.update { it.copy(searchError = playlistBatchUnavailableMessage()) }
                return@launch
            }
            _state.update { it.copy(tracks = mergeTracks(it.tracks, tracks)) }
            playFrom(tracks, tracks.first())
        }
    }

    fun openPlaylistHit(playlist: PlaylistHit) = playlistLibrary.openPlaylistHit(playlist)

    fun openApplePlaylist(playlist: PlaylistHit, storefront: String) = playlistLibrary.openApplePlaylist(playlist, storefront)

    fun toggleSaveOpenPlaylistHit() = playlistLibrary.toggleSaveOpenPlaylistHit()

    fun removeSavedPlaylist(key: String) = playlistLibrary.removeSavedPlaylist(key)

    fun openSavedPlaylist(saved: com.luc4n3x.levyra.domain.SavedPlaylist) = playlistLibrary.openSavedPlaylist(saved)

    fun closePlaylistHit() = playlistLibrary.closePlaylistHit()

    fun playOpenPlaylistHit(from: Track? = null, shuffled: Boolean = false) {
        val tracks = _state.value.playlistHitPreview?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        _state.update { it.copy(tracks = mergeTracks(it.tracks, tracks)) }
        val queue = if (shuffled) tracks.shuffled() else tracks
        playFrom(queue, from ?: autoplayStartTrack(queue))
    }

    fun exportOpenPlaylistHit() {
        val preview = _state.value.playlistHitPreview ?: return
        if (preview.tracks.isEmpty()) return
        startBatchDownload(
            kind = BatchDownloadKind.Playlist,
            canonicalId = preview.hit.playlistId,
            title = preview.hit.title,
            artworkUrl = preview.hit.thumbnailUrl,
            tracks = preview.tracks
        )
    }

    fun retryBatchDownload(batchKey: String) = offlineDownloads.retryBatchDownload(batchKey)

    fun cancelBatchDownload(batchKey: String) = offlineDownloads.cancelBatchDownload(batchKey)

    fun openDownloadsFolder() {
        _downloadsFolderRequests.tryEmit(Unit)
    }

    fun cancelAllDownloads() = offlineDownloads.cancelAllDownloads()

    fun dismissBatchCancel() = offlineDownloads.dismissBatchCancel()

    fun confirmBatchCancel() = offlineDownloads.confirmBatchCancel()

    private fun startBatchDownload(
        kind: BatchDownloadKind,
        canonicalId: String,
        title: String,
        artworkUrl: String,
        tracks: List<Track>
    ) = offlineDownloads.startBatchDownload(kind, canonicalId, title, artworkUrl, tracks)

    private fun albumBatchUnavailableMessage(): String =
        LevyraStrings.forCode(_state.value.languageCode).albumTracksUnavailable

    private fun playlistBatchUnavailableMessage(): String =
        LevyraStrings.forCode(_state.value.languageCode).playlistEmpty

    fun exportTracks(tracks: List<Track>, label: String = "Selezione offline") {
        exportTracksSequential(tracks, label)
    }

    private fun exportTracksSequential(tracks: List<Track>, label: String) =
        offlineDownloads.exportTracksSequential(tracks, label)

    fun playArtistSong(track: Track) {
        val profile = _state.value.artistProfile ?: return
        playFrom(profile.topSongs, track)
        artistProfiles.extendArtistQueue(profile)
    }

    fun playAllArtistSongs(shuffled: Boolean = false) {
        val profile = _state.value.artistProfile ?: return
        val songs = profile.topSongs
        if (songs.isEmpty()) return
        if (shuffled) {
            if (_state.value.jam.role == JamRole.Guest) return
            if (!queueEngine.state.value.shuffleEnabled) queueEngine.setShuffle(true)
        }
        playFrom(songs, autoplayStartTrack(songs, random = shuffled))
        artistProfiles.extendArtistQueue(profile)
    }

    fun downloadAllArtistSongs() {
        val profile = _state.value.artistProfile ?: return
        viewModelScope.launch {
            val songs = artistProfiles.allArtistSongs(profile)
            if (songs.isEmpty()) {
                _state.update { it.copy(offlineExportMessage = LevyraStrings.forCode(it.languageCode).playlistEmpty) }
                return@launch
            }
            startBatchDownload(
                kind = BatchDownloadKind.Artist,
                canonicalId = profile.browseId,
                title = profile.name,
                artworkUrl = profile.thumbnailUrl,
                tracks = songs
            )
        }
    }

    fun exportTrack(track: Track) = offlineDownloads.exportTrack(track)

    fun selectDownloadQuality(choice: DownloadQualityChoice) = offlineDownloads.selectDownloadQuality(choice)

    fun retryDownloadQualityProbe() = offlineDownloads.retryDownloadQualityProbe()

    fun dismissDownloadQualityPicker() = offlineDownloads.dismissDownloadQualityPicker()

    fun confirmDownloadQuality() = offlineDownloads.confirmDownloadQuality()

    fun deleteDownload(download: DownloadedTrack) = offlineDownloads.deleteDownload(download)

    fun deleteTrackDownload(trackId: String) = offlineDownloads.deleteTrackDownload(trackId)

    fun deleteDownloads(downloads: List<DownloadedTrack>) = offlineDownloads.deleteDownloads(downloads)


    private fun cleanPlaybackError(error: Throwable): String {
        Timber.w(error, "Playback failed")
        if (error is com.luc4n3x.levyra.data.collections.PersonalCollectionUnavailableException) {
            return com.luc4n3x.levyra.ui.i18n.LevyraPersonalCollectionCatalog.forCode(_state.value.languageCode)
                .error(com.luc4n3x.levyra.data.collections.CollectionSyncError.NotFound)
        }
        if (error is TimeoutCancellationException) {
            return LevyraStrings.forCode(_state.value.languageCode)
                .localizeUserError("timeout", youtubePlayback = true)
        }
        return cleanPlaybackError(error.message)
    }

    private fun cleanPlaybackError(message: String?): String {
        return LevyraStrings.forCode(_state.value.languageCode)
            .localizeUserError(message, youtubePlayback = true)
    }

    private fun cleanUserError(error: Throwable): String {
        if (error is TimeoutCancellationException) {
            return LevyraStrings.forCode(_state.value.languageCode).localizeUserError("timeout")
        }
        return cleanUserError(error.message)
    }

    private fun cleanUserError(message: String?): String {
        personalCollectionErrorMessage(message)?.let { return it }
        return LevyraStrings.forCode(_state.value.languageCode).localizeUserError(message)
    }

    private fun personalCollectionErrorMessage(message: String?): String? {
        val collectionStrings = com.luc4n3x.levyra.ui.i18n.LevyraPersonalCollectionCatalog.forCode(_state.value.languageCode)
        return when (message) {
            com.luc4n3x.levyra.player.offline.PERSONAL_COLLECTION_STREAM_ONLY -> collectionStrings.streamOnly
            com.luc4n3x.levyra.player.offline.PERSONAL_COLLECTION_NOT_AUDIO -> collectionStrings.notAudio
            com.luc4n3x.levyra.player.offline.PERSONAL_COLLECTION_TOO_LARGE ->
                collectionStrings.error(com.luc4n3x.levyra.data.collections.CollectionSyncError.TooLarge)
            else -> null
        }
    }

    fun clearOfflineExportMessage() {
        _state.update { it.copy(offlineExportMessage = null) }
    }

    fun handleSharedMedia(request: SharedMediaRequest) {
        when (request.kind) {
            SharedMediaKind.ExternalPlaylist -> {
                playlistImport.open(request.url)
                return
            }
            SharedMediaKind.PlaylistFile -> {
                playlistImport.open()
                runCatching { android.net.Uri.parse(request.url) }.getOrNull()?.let(::importPlaylistFile)
                return
            }
            else -> Unit
        }
        if (_state.value.sharedMediaPreview?.request?.key == request.key && _state.value.sharedMediaPreview?.loading == true) return
        sharedMediaJob?.cancel()
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update {
            it.copy(
                sharedMediaPreview = SharedMediaPreview(
                    request = request,
                    title = when (request.kind) {
                        SharedMediaKind.BulkLinks -> bulkLinkCaptureCopy(_state.value.languageCode).title
                        SharedMediaKind.Playlist -> strings.loadingSharedPlaylist
                        SharedMediaKind.Album -> strings.loadingSharedAlbum
                        SharedMediaKind.Artist, SharedMediaKind.Channel -> strings.loadingSharedArtist
                        else -> strings.openingSharedContent
                    },
                    subtitle = if (request.kind == SharedMediaKind.BulkLinks) {
                        bulkLinkCaptureCopy(_state.value.languageCode).resolving(request.bulkDetected)
                    } else {
                        request.url.ifBlank { request.query }
                    },
                    thumbnailUrl = "",
                    tracks = emptyList(),
                    loading = true
                )
            )
        }
        sharedMediaJob = viewModelScope.launch {
            val result = runCatching {
                sharedMediaResolver.resolve(request, _state.value.languageCode)
            }
            result.onSuccess { preview ->
                _state.update { it.copy(sharedMediaPreview = preview) }
            }.onFailure { error ->
                if (error is CancellationException) return@onFailure
                Timber.w(error, "Shared media resolution failed")
                _state.update {
                    it.copy(
                        sharedMediaPreview = SharedMediaPreview(
                            request = request,
                            title = LevyraStrings.forCode(it.languageCode).sharedContentUnavailable,
                            subtitle = request.url.ifBlank { request.query },
                            thumbnailUrl = "",
                            tracks = emptyList(),
                            error = cleanUserError(error)
                        )
                    )
                }
            }
        }
    }

    fun saveSharedMediaAsPlaylist() {
        val preview = _state.value.sharedMediaPreview ?: return
        if (preview.request.kind != SharedMediaKind.BulkLinks) return
        val tracks = preview.tracks
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
            .map { it.copy(streamUrl = "", videoStreamUrl = "") }
        if (tracks.isEmpty()) return
        dismissSharedMedia()
        viewModelScope.launch {
            val languageCode = _state.value.languageCode
            val locale = runCatching { java.util.Locale.forLanguageTag(languageCode) }.getOrDefault(java.util.Locale.ROOT)
            val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, locale).format(java.util.Date())
            val name = "${bulkLinkCaptureCopy(languageCode).playlistName} · $date"
            val message = try {
                val playlist = playlistStore.createWithTracks(name, tracks)
                loadPlaylists()
                playlistImportSuccessMessage(languageCode, tracks.size, tracks.size, playlist.name)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Bulk link playlist save failed")
                playlistImportFailureMessage(languageCode, PlaylistImportFailureKind.STORAGE, null)
            }
            _state.update { it.copy(offlineExportMessage = message) }
        }
    }

    fun dismissSharedMedia() {
        sharedMediaJob?.cancel()
        sharedMediaJob = null
        _state.update { it.copy(sharedMediaPreview = null) }
    }

    fun playSharedMedia() {
        val tracks = _state.value.sharedMediaPreview?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        dismissSharedMedia()
        if (tracks.size == 1) play(tracks.first()) else playAll(tracks)
    }

    fun playNextSharedMedia() {
        val tracks = _state.value.sharedMediaPreview?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        dismissSharedMedia()
        tracks.asReversed().forEach(::playNext)
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update {
            val message = if (tracks.size == 1) {
                "${strings.playNext}: ${tracks.first().title}"
            } else {
                "${strings.playNext}: ${strings.formatTrackCount(tracks.size)}"
            }
            it.copy(offlineExportMessage = message)
        }
    }

    fun queueSharedMedia() {
        val tracks = _state.value.sharedMediaPreview?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        dismissSharedMedia()
        tracks.forEach(::addToQueue)
        val strings = LevyraStrings.forCode(_state.value.languageCode)
        _state.update {
            val message = if (tracks.size == 1) {
                "${strings.addToQueue}: ${tracks.first().title}"
            } else {
                "${strings.addToQueue}: ${strings.formatTrackCount(tracks.size)}"
            }
            it.copy(offlineExportMessage = message)
        }
    }

    fun downloadSharedMedia() {
        val tracks = _state.value.sharedMediaPreview?.tracks.orEmpty()
        if (tracks.isEmpty()) return
        dismissSharedMedia()
        exportTracksSequential(tracks, if (tracks.size == 1) "Brano condiviso" else "Contenuto condiviso")
    }

    fun openExploreZone(zone: ExploreZone) {
        selectExploreZone(zone)
        _state.update { current -> current.copy(exploreOpenRequest = zone.id) }
        selectTab(LevyraTab.Explore)
    }

    fun openExploreCategory(category: ExploreCategory) {
        if (category.params.isBlank() || category.title.isBlank()) return
        selectExploreCategory(category)
        _state.update { current -> current.copy(exploreOpenRequest = com.luc4n3x.levyra.ui.exploreCategoryDestination(category)) }
        selectTab(LevyraTab.Explore)
    }

    fun openExploreGenreChart(zone: ExploreZone) {
        openExploreZoneChart(zone)
        _state.update { current -> current.copy(exploreOpenRequest = com.luc4n3x.levyra.ui.exploreGenreChartDestination(zone.id)) }
        selectTab(LevyraTab.Explore)
    }

    fun openExplorePodcasts() {
        _state.update { current -> current.copy(exploreOpenRequest = com.luc4n3x.levyra.domain.EXPLORE_PODCASTS_REQUEST) }
        selectTab(LevyraTab.Explore)
    }

    fun openExploreSamples(index: Int) {
        _state.update { current -> current.copy(exploreOpenRequest = "$EXPLORE_SAMPLES_REQUEST${index.coerceAtLeast(0)}") }
        selectTab(LevyraTab.Explore)
    }

    fun consumeExploreOpenRequest() {
        _state.update { current -> current.copy(exploreOpenRequest = null) }
    }

    fun selectTab(tab: LevyraTab) {
        val target = com.luc4n3x.levyra.data.locallibrary.coerceTabForLocalMode(
            tab,
            com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()
        )
        moveToTab(target, rememberCurrent = true)
        if (target == LevyraTab.Player && !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            _state.value.currentTrack?.let(::refreshYoutubeEngagement)
        }
    }

    fun navigateBack(): Boolean {
        val snapshot = _state.value
        return when {
            snapshot.youtubeEngagement.comments.visible -> {
                closeYoutubeComments()
                true
            }
            snapshot.showUpdatePrompt -> {
                dismissUpdatePrompt()
                true
            }
            snapshot.showAlbum -> {
                closeAlbum()
                true
            }
            snapshot.showArtist -> {
                closeArtist()
                true
            }
            snapshot.showQueue -> {
                closeQueue()
                true
            }
            snapshot.showLyrics -> {
                closeLyrics()
                true
            }
            snapshot.showSettings -> {
                closeSettings()
                true
            }
            snapshot.selectedTab != LevyraTab.Home -> {
                when (val action = tabBackStack.back(snapshot.selectedTab, snapshot.query)) {
                    TabBackAction.ClearSearch -> setQuery("")
                    is TabBackAction.ShowTab -> moveToTab(action.tab, rememberCurrent = false)
                }
                true
            }
            else -> false
        }
    }

    private fun moveToTab(tab: LevyraTab, rememberCurrent: Boolean) {
        val current = _state.value.selectedTab
        if (current == tab) return
        if (rememberCurrent) tabBackStack.rememberTransition(current, tab)
        _state.update { it.copy(selectedTab = tab) }
        if (current == LevyraTab.Player) restorePlayerReturnDetail()
    }

    private fun previousTab(current: LevyraTab): LevyraTab = tabBackStack.pop(current)

    fun selectMood(mood: Mood) {
        moveToTab(LevyraTab.Home, rememberCurrent = true)
        _state.update { it.copy(selectedMood = mood) }
        searchMood(mood)
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query, searchError = null) }
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        searchController.engine.onQueryChanged(query, _state.value.languageCode)
    }

    fun searchNow() {
        searchNow(_state.value.query)
    }

    fun searchNow(query: String) {
        if (!isSearchableQuery(query)) return
        moveToTab(LevyraTab.Search, rememberCurrent = true)
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            _state.update { it.copy(query = query, searchError = null) }
            return
        }
        searchController.engine.submit(query, _state.value.languageCode)
    }

    private fun applySearchSnapshot(snapshot: SearchSessionSnapshot) {
        val clean = snapshot.query
        val currentState = _state.value
        if (
            snapshot.results.artists.isNotEmpty() &&
            currentState.animationsEnabled &&
            currentState.motionArtworkEnabled
        ) {
            motionArtworkEngine.warmArtistMotionProvider(currentState.interfaceSettings.canvasSource)
        }
        _state.update { current ->
            val strings = LevyraStrings.forCode(current.languageCode)
            current.copy(
                searchSuggestions = snapshot.suggestions,
                searchData = snapshot.results,
                searchResults = snapshot.results.songs,
                isSearching = snapshot.remoteLoading,
                searchPending = snapshot.pending,
                searchError = when (snapshot.failure) {
                    SearchFailure.Failed -> strings.searchFailed
                    SearchFailure.NoResults -> strings.formatNoSearchResults(clean)
                    SearchFailure.None -> null
                },
                searchFilter = snapshot.filter,
                searchSectionContinuations = snapshot.sectionContinuations,
                searchSectionLoading = snapshot.sectionLoading
            )
        }
        if (!snapshot.pending) {
            officialMetadata.enqueueSearchArtwork(snapshot.results.songs)
        }
    }

    private fun searchAlbumDeduplicationKey(album: AlbumHit): String =
        "${albumRecommendationTextKey(album.title)}|${albumRecommendationTextKey(album.artist)}"

    fun setSearchFilter(filter: SearchFilter) {
        searchController.engine.selectFilter(filter)
    }

    fun loadMoreSearchSection(filter: SearchFilter) {
        searchController.engine.loadMore(filter)
    }

    fun searchAlbum(album: AlbumHit) {
        openAlbum(album)
    }

    fun playAlbumRecommendations(albums: List<AlbumHit>) {
        val snapshot = albums.filter { it.query.isNotBlank() }.take(10)
        if (snapshot.isEmpty()) return
        viewModelScope.launch {
            val languageCode = _state.value.languageCode
            val playable = withContext(Dispatchers.IO) {
                snapshot.mapNotNull { album -> repository.searchOne(album.query, languageCode) }
                    .distinctBy { youtubePlayableTrack(it)?.id ?: it.id }
            }
            if (playable.isEmpty()) return@launch
            val mergedTracks = mergeTracks(playable, _state.value.tracks)
            _state.update {
                it.copy(
                    tracks = mergedTracks,
                    searchResults = playable.take(12),
                    cacheReport = repository.cacheReport(),
                    searchError = null
                )
            }
            LevyraArtworkCache.preloadHome(getApplication<Application>().applicationContext, playable, 10)
            playFrom(playable, playable.first(), loopOnCompletion = true)
        }
    }

    fun openArtistFromHit(hit: ArtistHit) {
        openArtistReference(name = hit.name, browseId = hit.browseId, artworkHint = hit.thumbnailUrl)
    }

    private fun recordPlaybackHistory(track: Track) {
        if (track.title.isBlank() || track.artist.isBlank()) return
        val snapshot = _state.value
        val artworkDonors = buildList {
            addAll(snapshot.personalOrbitTracks)
            addAll(snapshot.recentSearches)
            addAll(snapshot.charts)
            addAll(snapshot.homeSections.flatMap { it.tracks })
            addAll(snapshot.favorites)
            addAll(snapshot.tracks)
        }
        val stableTrack = LevyraPersonalOrbit.prepareForOrbit(track, artworkDonors)
        val updated = LevyraPersonalOrbit.distinctHistory(listOf(stableTrack) + snapshot.recentSearches)
            .take(LevyraPersonalOrbit.DISPLAY_LIMIT)
        val orbit = LevyraPersonalOrbit.build(
            currentTrack = stableTrack,
            recentSearches = updated,
            favorites = snapshot.favorites,
            tracks = snapshot.tracks,
            homeSections = snapshot.homeSections,
            charts = snapshot.charts,
            cachedOrbit = snapshot.personalOrbitTracks,
            limit = LevyraPersonalOrbit.DISPLAY_LIMIT,
            languageCode = snapshot.languageCode,
            discoveries = smartOrbitDiscoveries,
            excluded = smartOrbitExclusion()
        )
        _state.update { it.copy(recentSearches = updated, personalOrbitTracks = orbit) }
        val appContext = getApplication<Application>().applicationContext
        if (LevyraPersonalOrbit.hasAnyArtwork(stableTrack)) {
            LevyraArtworkCache.preloadPriority(appContext, listOf(stableTrack), 1)
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.saveRecentSearches(updated)
            preferences.savePersonalOrbitTracks(orbit, snapshot.languageCode)
            if (LevyraPersonalOrbit.hasAnyArtwork(stableTrack)) {
                LevyraArtworkCache.cachePersistent(appContext, listOf(stableTrack), 1)
            }
        }
        if (needsOfficialMetadata(stableTrack)) {
            refreshOfficialOrbitArtwork(stableTrack)
        }
    }

    private fun refreshOfficialOrbitArtwork(track: Track) {
        enqueueOfficialMetadata(listOf(track), 1, false)
    }

    private fun refreshOfficialMetadataBatch(
        tracks: List<Track>,
        limit: Int,
        deferUntilHomeIdle: Boolean = false
    ) {
        enqueueOfficialMetadata(tracks, limit, deferUntilHomeIdle)
    }

    private fun refreshMissingOfficialOrbitArtwork(tracks: List<Track>, deferUntilHomeIdle: Boolean = false) =
        officialMetadata.refreshMissingOfficialOrbitArtwork(tracks, deferUntilHomeIdle)

    private fun enqueueOfficialMetadata(
        tracks: List<Track>,
        limit: Int,
        deferUntilHomeIdle: Boolean
    ) = officialMetadata.enqueueOfficialMetadata(tracks, limit, deferUntilHomeIdle)

    fun playQueueTrack(track: Track) {
        leaveLiveRadioQueue()
        val snapshot = queueEngine.state.value
        val index = snapshot.tracks.indexOfFirst { samePlayableTrack(it, track) }
        if (index < 0) {
            play(track)
            return
        }
        if (routeJamAction(JamAction.SelectIndex(index))) return
        queueEngine.markManualPicks(listOf(snapshot.tracks[index]))
        queueEngine.select(index, positionMs = 0L, rememberCurrent = true)
        loopCurrentQueueOnCompletion = snapshot.tracks.size > 1
        startResolve(snapshot.tracks[index])
    }

    fun playLiveRadio(station: RadioStation) {
        selectLiveRadioStation(station, playWhenReady = true)
        if (_state.value.liveRadioStation?.uuid != station.uuid) return
        viewModelScope.launch {
            runCatchingPreservingCancellation { liveRadioRepository.recordRecent(station) }
            if (!station.isCustom) runCatchingPreservingCancellation { liveRadioRepository.recordClick(station.uuid) }
        }
    }

    private fun selectLiveRadioStation(station: RadioStation, playWhenReady: Boolean) {
        if (jamController.rejectGuestLocalMutation()) return
        if (playWhenReady && !hasInternetCapableNetwork()) {
            _state.update {
                it.copy(playerError = LevyraLiveRadioCatalog.forCode(it.languageCode).internetRequired)
            }
            return
        }
        val streamUrl = station.preferredStreamUrl
        if (streamUrl.isBlank()) {
            _state.update {
                it.copy(playerError = LevyraLiveRadioCatalog.streamUnavailable(it.languageCode))
            }
            return
        }
        val track = station.toTrack(streamUrl)
        if (playWhenReady) {
            pendingResumeJob?.cancel()
            pendingResumeJob = null
        }
        playbackGeneration.begin(playbackIdentity(track))
        streamTransitionId++
        playJob?.cancel()
        cancelResolutionSideJobs()
        cancelBackgroundWarmups(cancelList = true)
        flushListenSession()
        sponsorJob?.cancel()
        sponsorSegments = emptyList()
        sponsorSkipTracker.reset()
        loopCurrentQueueOnCompletion = false
        streamRecoveryJob?.cancel()
        liveRadio.beginStationSession(station, track)
        queueIndex = 0
        pendingSeekMs = 0L
        if (playWhenReady) player.play(track, videoMode = false, startPositionMs = 0L)
        _state.update {
            it.copy(
                currentTrack = track,
                liveRadioStation = station,
                liveRadioNowPlaying = "",
                liveRadioReconnectAttempt = 0,
                isVideoMode = false,
                pendingVideoMode = null,
                isPlaying = playWhenReady,
                isResolving = false,
                positionMs = 0L,
                bufferedPositionMs = 0L,
                durationMs = 0L,
                playerError = null,
                motionArtwork = null,
                motionArtworkLoading = false,
                showQueue = false,
                showLyrics = false,
                lyrics = emptyList(),
                lyricsSections = emptyList(),
                lyricsLoading = false,
                lyricsSynced = false,
                lyricsProvider = "",
                lyricsTranslationState = LyricsTranslationState.DISABLED,
                activeLyric = null,
                youtubeEngagement = YoutubeEngagementState()
            )
        }
        updateWidget()
        liveRadio.saveLiveRadioPlayback(station)
        liveRadio.refreshLiveRadioArtwork(station, track.id)
    }

    private fun leaveLiveRadioQueue() = liveRadio.leaveLiveRadioQueue()

    fun play(track: Track) {
        if (_state.value.jam.role == JamRole.Guest) {
            val index = _state.value.jam.session?.queue?.indexOfFirst { it.id == track.id } ?: -1
            routeJamAction(if (index >= 0) JamAction.SelectIndex(index) else JamAction.AddTrack(toJamTrack(track)))
            return
        }
        leaveLiveRadioQueue()
        val contextualQueue = queueForTrack(track)
        loopCurrentQueueOnCompletion = contextualQueue.size > 1
        val index = contextualQueue.indexOfFirst { samePlayableTrack(it, track) }.coerceAtLeast(0)
        queueEngine.replace(contextualQueue, index, keepPlaybackModes = true, radioEnabled = queueEngine.state.value.radioEnabled)
        queueEngine.markManualPicks(listOfNotNull(contextualQueue.getOrNull(index)))
        queueIndex = index
        startResolve(contextualQueue.getOrElse(index) { track })
    }

    fun playFrom(list: List<Track>, track: Track, loopOnCompletion: Boolean = false, startPositionMs: Long = 0L) {
        if (list.isEmpty()) return
        if (_state.value.jam.role == JamRole.Guest) {
            play(track)
            return
        }
        leaveLiveRadioQueue()
        loopCurrentQueueOnCompletion = loopOnCompletion
        val index = list.indexOfFirst { samePlayableTrack(it, track) }.coerceAtLeast(0)
        val restoredPositionMs = startPositionMs.coerceAtLeast(0L)
        queueEngine.replace(
            list,
            index,
            positionMs = restoredPositionMs,
            keepPlaybackModes = true,
            radioEnabled = queueEngine.state.value.radioEnabled
        )
        queueEngine.markManualPicks(listOfNotNull(list.getOrNull(index)))
        if (restoredPositionMs > 0L) pendingSeekMs = restoredPositionMs
        queueIndex = index
        val start = list.getOrElse(index) { track }
        if (YoutubeMusicVideoType.isVideo(start.videoType)) {
            _state.update { current -> current.withExplicitPlaybackMode(musicVideoStartMode(start, current.isVideoMode)) }
        }
        startResolve(start)
    }

    fun playAudioFrom(list: List<Track>, track: Track, loopOnCompletion: Boolean = false, startPositionMs: Long = 0L) {
        if (list.isEmpty()) return
        _state.update { current -> current.withExplicitPlaybackMode(videoMode = musicVideoStartMode(track, requestedVideoMode = false)) }
        playFrom(list, track, loopOnCompletion, startPositionMs)
    }

    private val discoveryFeed = DiscoveryFeedController(
        application,
        _state,
        preferences,
        repository,
        chartsRepository,
        providerRouter
    )

    internal fun discoveryProfile(): com.luc4n3x.levyra.feature.discovery.DiscoveryTasteProfile =
        discoveryFeed.discoveryProfile()

    internal suspend fun onboardingDiscoverySeeds(): List<Track> = discoveryFeed.onboardingDiscoverySeeds()

    internal suspend fun chartDiscoverySeeds(market: String): List<Track> = discoveryFeed.chartDiscoverySeeds(market)

    internal fun discoverySources(): com.luc4n3x.levyra.feature.discovery.DiscoverySources =
        discoveryFeed.discoverySources()

    internal suspend fun discoveryScenes(): List<com.luc4n3x.levyra.domain.ExploreCategory> =
        discoveryFeed.discoveryScenes()

    internal suspend fun resolveDiscoveryAudio(track: Track): Track? = discoveryFeed.resolveDiscoveryAudio(track)

    internal fun pauseMainPlaybackForDiscovery(): String? {
        val snapshot = _state.value
        val current = snapshot.currentTrack ?: return null
        if (!snapshot.isPlaying && pendingResumeJob?.isActive != true) return null
        pause()
        return playbackIdentity(current)
    }

    internal fun resumeMainPlaybackAfterDiscovery(token: String) {
        val snapshot = _state.value
        val current = snapshot.currentTrack ?: return
        if (snapshot.isPlaying || snapshot.isResolving || playbackIdentity(current) != token) return
        togglePlay()
    }

    internal suspend fun saveDiscoveryTrack(playlistId: String, playlistName: String, track: Track): Boolean {
        val added = playlistStore.appendToStablePlaylist(playlistId, playlistName, track.copy(streamUrl = ""))
        loadPlaylists()
        return added
    }

    internal suspend fun removeDiscoveryTrack(playlistId: String, trackId: String) {
        playlistStore.removeTrack(playlistId, trackId)
        loadPlaylists()
        refreshOpenPlaylist(playlistId)
    }

    fun playVideoFrom(list: List<Track>, track: Track, loopOnCompletion: Boolean = false) {
        if (list.isEmpty()) return
        _state.update { current -> current.withExplicitPlaybackMode(videoMode = musicVideoStartMode(track, requestedVideoMode = true)) }
        playFrom(list, track, loopOnCompletion)
    }

    fun beginSamplesPlayback() {
        _state.update { current ->
            if (current.isSamplesOpen) current else current.copy(isSamplesOpen = true)
        }
    }

    fun playSample(list: List<Track>, track: Track) {
        val selected = selectYoutubeShortSample(list, track) ?: return
        leaveLiveRadioQueue()
        val currentState = _state.value
        val actualPositionMs = player.positionMs.coerceAtLeast(0L).takeIf { it > 0L }
            ?: currentState.positionMs
        val startingTransientSession = samplesPlaybackSession == null
        if (startingTransientSession) {
            samplesPlaybackSession = SamplesPlaybackSession(
                queue = queueEngine.state.value.copy(positionMs = actualPositionMs),
                currentTrack = currentState.currentTrack,
                videoMode = currentState.isVideoMode,
                loopOnCompletion = loopCurrentQueueOnCompletion,
                wasPlaying = currentState.isPlaying,
                positionMs = actualPositionMs
            )
        }

        beginSamplesPlayback()
        val videoMode = samplePlaybackVideoMode(selected)
        val alreadyActive = currentState.currentTrack?.let { current -> sameYoutubeShortSample(current, selected) } == true &&
            currentState.isVideoMode == videoMode && currentState.playerError == null

        loopCurrentQueueOnCompletion = false
        val session = samplesPlaybackSession ?: return
        if (startingTransientSession) {
            queueEngine.beginTransientPlayback(session.queue, listOf(selected), 0)
        } else {
            queueEngine.replaceTransient(listOf(selected), 0)
        }
        queueIndex = 0
        _state.update { current ->
            current.copy(isVideoMode = videoMode, isSamplesOpen = true)
        }

        if (alreadyActive) {
            if (!currentState.isPlaying) togglePlay()
            return
        }
        pendingSeekMs = 0L
        startResolve(selected)
    }

    fun endSamplesPlayback() {
        val session = samplesPlaybackSession
        _state.update { current ->
            if (current.isSamplesOpen) current.copy(isSamplesOpen = false) else current
        }
        if (session == null) return
        samplesPlaybackSession = null
        playbackGeneration.begin("")
        streamTransitionId++
        playJob?.cancel()
        cancelResolutionSideJobs()
        cancelBackgroundWarmups(cancelList = true)
        loopCurrentQueueOnCompletion = session.loopOnCompletion

        val restoredQueue = queueEngine.endTransientPlayback(session.queue)
        queueIndex = restoredQueue.currentIndex
        val restoredTrack = session.currentTrack
        if (restoredTrack == null) {
            player.stop()
            _state.update {
                it.copy(
                    isVideoMode = session.videoMode,
                    currentTrack = null,
                    isPlaying = false,
                    isResolving = false,
                    positionMs = 0L,
                    bufferedPositionMs = 0L,
                    durationMs = 0L,
                    playerError = null
                )
            }
            updateWidget()
            return
        }

        val durationMs = restoredTrack.durationMs
        val resumeMs = session.positionMs.coerceAtLeast(0L).let { position ->
            if (durationMs > 0L) position.coerceAtMost(durationMs) else position
        }
        _state.update { it.copy(isVideoMode = session.videoMode, playerError = null) }

        if (restoredTrack.streamUrl.isBlank()) {
            pendingSeekMs = resumeMs
            startResolve(restoredTrack, startPaused = !session.wasPlaying)
            return
        }

        repository.replace(restoredTrack)
        player.play(restoredTrack, session.videoMode, startPositionMs = resumeMs)
        if (!session.wasPlaying) player.pause()
        queueEngine.updatePosition(resumeMs)
        _state.update {
            it.copy(
                currentTrack = restoredTrack,
                isVideoMode = session.videoMode,
                isPlaying = session.wasPlaying,
                isResolving = false,
                positionMs = resumeMs,
                bufferedPositionMs = resumeMs,
                durationMs = effectiveDuration(restoredTrack),
                motionArtwork = if (session.videoMode) null else it.motionArtwork,
                motionArtworkLoading = if (session.videoMode) false else it.motionArtworkLoading,
                playerError = null
            )
        }
        if (session.videoMode) {
            motionArtwork.cancelRequests()
        } else {
            refreshMotionArtworkAround(restoredTrack)
        }
        refreshQueuePrefetch()
        updateWidget()
    }

    private fun startResolve(
        track: Track,
        autoRetryWhenOffline: Boolean = false,
        startPaused: Boolean = false,
        continuesListen: Boolean = false
    ) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() && !isTrackAllowedInLocalMode(track, _state.value)) {
            _state.update { it.copy(isResolving = false, isPlaying = false) }
            return
        }
        val filteredStart = !startPaused && contentFilterBlocksStart(track)
        if (filteredStart) {
            contentFilter.notifySkipped()
            val nextTrack = nextPlayableQueueTrack(respectRepeatOne = false)
            if (nextTrack != null) {
                pendingSeekMs = 0L
                startResolve(nextTrack, autoRetryWhenOffline)
                return
            }
        }
        val holdPaused = startPaused || filteredStart
        resolvingToPlay = !holdPaused
        pendingResumeJob?.cancel()
        pendingResumeJob = null
        streamTransitionId++
        cancelResolutionSideJobs(preserveMotionPrefetchKey = MotionArtworkIdentityKey.create(track))
        val engagementVideoId = youtubeEngagementVideoId(track)
        val requestId = playbackGeneration.begin(playbackIdentity(track)).generation
        val request = PlaybackResolveRequest(requestId, holdPaused, continuesListen)
        PlaybackStartTimeline.shared.begin(track.id, if (startPaused) "restore" else "play")
        playJob?.cancel()
        cancelBackgroundWarmups(cancelList = true, startingTrack = track)
        val localPlayback = isLocalPlaybackTrack(track)
        if (!localPlayback) resolver.warmNetwork()
        _state.update {
            it.copy(
                isResolving = true,
                playerError = null,
                currentTrack = track.copy(streamUrl = ""),
                youtubeEngagement = YoutubeEngagementState(videoId = engagementVideoId),
                isPlaying = false,
                positionMs = 0L,
                bufferedPositionMs = 0L,
                durationMs = track.durationMs,
                motionArtwork = null,
                motionArtworkLoading = it.animationsEnabled && !it.isVideoMode && !localPlayback
            )
        }
        playJob = viewModelScope.launch {
            resolveAndStartPlayback(track, request, autoRetryWhenOffline)
        }
        lyricsController.fetch(track)
        if (!localPlayback) {
            lyricsController.prefetchAround(track)
            refreshMotionArtworkAround(track)
        }
    }

    private fun cancelResolutionSideJobs(preserveMotionPrefetchKey: String? = null) {
        modeSwitchJob?.cancel()
        if (_state.value.pendingVideoMode != null) {
            _state.update { it.copy(pendingVideoMode = null) }
        }
        streamRecoveryJob?.cancel()
        alternateModePrefetchJob?.cancel()
        youtubeEngagementJob?.cancel()
        motionArtwork.cancelResolution(preserveMotionPrefetchKey)
        youtubeDislikeJob?.cancel()
        youtubeComments.cancelRequests()
        youtubeEngagementGeneration.incrementAndGet()
    }

    private suspend fun CoroutineScope.resolveAndStartPlayback(
        track: Track,
        request: PlaybackResolveRequest,
        autoRetryWhenOffline: Boolean
    ) {
        if (_state.value.isSamplesOpen && track.id.startsWith(SPOTIFY_CLIP_ID_PREFIX)) {
            player.stop()
            try {
                val playable = originalSpotifySample(track)
                if (isCurrentPlaybackRequest(request.id)) startPlayback(playable, request)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                if (isCurrentPlaybackRequest(request.id)) {
                    publishResolveFailure(track, error, request, autoRetryWhenOffline = false)
                }
            }
            return
        }
        if (track.isPersonalCollectionTrack()) {
            resolvePersonalCollectionPlayback(track, request)
            return
        }
        resolveStandardPlayback(track, request, autoRetryWhenOffline)
    }

    private suspend fun originalSpotifySample(track: Track): Track {
        val audio = withContext(Dispatchers.IO) { SpotifyClipCanvasRegistry.audio(track) }
            ?: throw IllegalStateException("Stream non disponibile")
        return track.withSpotifySampleAudio(audio)
    }

    private suspend fun CoroutineScope.resolvePersonalCollectionPlayback(
        track: Track,
        request: PlaybackResolveRequest
    ) {
        val playable = try {
            localDownloadedTrack(track) ?: resolver.resolve(track)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            if (isCurrentPlaybackRequest(request.id)) {
                publishResolveFailure(track, error, request, autoRetryWhenOffline = false)
            }
            return
        }
        if (!isCurrentPlaybackRequest(request.id)) return
        startPlayback(playable, request)
        prefetchAround(playable)
    }

    private suspend fun CoroutineScope.resolveStandardPlayback(
        requestedTrack: Track,
        request: PlaybackResolveRequest,
        autoRetryWhenOffline: Boolean
    ) {
        val track = preferredLocalAudio.streamedIdentity(requestedTrack.withoutPreferredLocalStream())
        val requestId = request.id
        val requestedVideoMode = _state.value.isVideoMode
        if (!requestedVideoMode && isDirectLocalUri(track)) {
            if (isCurrentPlaybackRequest(requestId)) startDirectLocalPlayback(track, request)
            return
        }
        if (playsMusicVideo(track, requestedVideoMode) && !videoController.knowsVideoSource(track)) player.stop()
        val selectedTrack = playbackSourceTrack(track, requestedVideoMode) ?: track
        if (isUnavailableLocalTrack(track)) {
            if (!isCurrentPlaybackRequest(requestId)) return
            handleUnavailableLocalTrack(track)
            return
        }
        val instant = instantlyPlayableTrack(track, selectedTrack, requestedVideoMode)
        if (instant != null) {
            if (!isCurrentPlaybackRequest(requestId)) return
            PlaybackStartTimeline.shared.mark("vm.cache.hit")
            startPlayback(preserveNativeSampleClip(track, preserveEditorialArtwork(track, instant)), request)
            prefetchAround(instant)
            return
        }
        player.stop()
        try {
            PlaybackStartTimeline.shared.mark("vm.resolve.start")
            val playable = preferredLocalAudio.streamOrCopy(track, requestedVideoMode) { resolveForPlayback(selectedTrack) }
            PlaybackStartTimeline.shared.mark("vm.resolve.done")
            if (!isCurrentPlaybackRequest(requestId)) return
            startPlayback(preserveNativeSampleClip(track, playable), request)
            prefetchAround(playable)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            if (!isCurrentPlaybackRequest(requestId)) return
            publishResolveFailure(track, error, request, autoRetryWhenOffline)
        }
    }

    private suspend fun instantlyPlayableTrack(track: Track, selectedTrack: Track, videoMode: Boolean): Track? =
        (if (preferredLocalAudio.streamMayReplaceCopy(track) && !isLocalPlaybackTrack(track)) null else localDownloadedTrack(track))
            ?: preferredLocalAudio.playableMatch(track, videoMode)
            ?: resolver.cached(selectedTrack, videoMode)?.let { if (videoMode) it else preferredLocalAudio.acceptStream(track, it) }

    private fun isDirectLocalUri(track: Track): Boolean =
        !track.isPersonalCollectionTrack() && (
            track.streamUrl.startsWith("content://", ignoreCase = true) ||
                track.streamUrl.startsWith("file://", ignoreCase = true)
            )

    private fun startDirectLocalPlayback(track: Track, request: PlaybackResolveRequest) {
        if (isUnavailableLocalTrack(track)) {
            handleUnavailableLocalTrack(track)
        } else {
            startPlayback(track.copy(videoStreamUrl = ""), request)
        }
    }

    private fun CoroutineScope.isCurrentPlaybackRequest(requestId: Long): Boolean =
        isActive && requestId == playRequestId

    private fun publishResolveFailure(
        track: Track,
        error: Throwable,
        request: PlaybackResolveRequest,
        autoRetryWhenOffline: Boolean
    ) {
        PlaybackStartTimeline.shared.finish("resolve-failed")
        val retryWhenOnline = autoRetryWhenOffline && !hasInternetCapableNetwork()
        player.stop()
        _state.update {
            it.copy(
                isResolving = false,
                isPlaying = false,
                positionMs = 0L,
                bufferedPositionMs = 0L,
                durationMs = track.durationMs,
                currentTrack = track.copy(streamUrl = ""),
                playerError = if (retryWhenOnline) null else cleanPlaybackError(error)
            )
        }
        if (retryWhenOnline) {
            scheduleOfflineAutoAdvanceRetry(track, request.id)
        } else if (!request.startPaused) {
            skipAfterUnrecoverableError(track)
        }
    }

    private fun skipAfterUnrecoverableError(track: Track) {
        if (track.isLiveRadio() || _state.value.currentTrack?.id != track.id) return
        if (!playbackFailureGuard.shouldSkipAfterUnrecoverableError(
                enabled = _state.value.automationSettings.skipUnrecoverableErrors,
                hasQueueItem = queueEngine.state.value.tracks.size > 1
            )
        ) {
            return
        }
        Timber.w("Skipping track after unrecoverable playback error")
        nextLocal()
    }

    private fun hasInternetCapableNetwork(): Boolean {
        val connectivity = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun scheduleOfflineAutoAdvanceRetry(track: Track, requestId: Long) {
        streamRecoveryJob?.cancel()
        streamRecoveryJob = viewModelScope.launch {
            val downloaded = if (_state.value.isVideoMode) null else queueEngine.nextWhere(preferredLocalAudio::isOnDevice)
            if (downloaded != null && requestId == playRequestId) {
                startResolve(downloaded, autoRetryWhenOffline = true)
                return@launch
            }
            while (isActive && requestId == playRequestId && !hasInternetCapableNetwork()) {
                delay(5_000L)
            }
            if (!isActive || requestId != playRequestId) return@launch
            startResolve(track, autoRetryWhenOffline = true)
        }
    }

    private suspend fun localDownloadedTrack(track: Track): Track? {
        if (track.id.isBlank() || _state.value.isVideoMode) return null
        val entity = withContext(Dispatchers.IO) {
            runCatching { downloadedTracksDao.byTrackId(track.id) }.getOrNull()
        } ?: return null
        if (entity.uri.isBlank() || isRejectedPreferredLocalStream(entity.uri.trim())) return null
        if (preferredLocalAudio.copyIsOutdated(track, entity.savedAt)) return null
        val uri = android.net.Uri.parse(entity.uri)
        val readable = withContext(Dispatchers.IO) {
            runCatching {
                when (uri.scheme?.lowercase()) {
                    "content" -> getApplication<Application>().contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
                    "file" -> java.io.File(uri.path.orEmpty()).let { it.exists() && it.length() > 0L }
                    else -> false
                }
            }.getOrDefault(false)
        }
        if (!readable) return null
        return track.copy(
            streamUrl = entity.uri,
            videoStreamUrl = "",
            durationMs = if (track.durationMs > 0L) track.durationMs else entity.durationMs,
            source = "Offline"
        )
    }

    private val explore = ExploreController(
        viewModelScope,
        application,
        _state,
        repository,
        editorialChartsRepository,
        preferences,
        startupExploreDiscovery,
        startupSettings,
        refreshOfficialMetadataBatch = { tracks, limit -> refreshOfficialMetadataBatch(tracks, limit) },
        ensureFreshCurrentsLoaded = { ensureFreshCurrentsLoaded() }
    )
    private val exploreCache = explore.exploreCache
    private val musicVideosRequestGeneration: Long get() = samples.musicVideosRequestGeneration
    private var freshCurrentsLoadedLanguage = ""
    private var freshCurrentsRequestLanguage = ""
    private var freshCurrentsRequestGeneration = 0L
    private var freshCurrentsJob: Job? = null
    private var newReleasesLoadedLanguage = ""
    private var newReleasesLoadedProfileSignature = ""
    private var newReleasesRequestLanguage = ""
    private var newReleasesRequestProfileSignature = ""
    private var newReleasesRequestGeneration = 0L
    private var newReleasesJob: Job? = null
    private val _appleNewThisWeek = MutableStateFlow(AppleNewThisWeek())
    val appleNewThisWeek: StateFlow<AppleNewThisWeek> = _appleNewThisWeek.asStateFlow()
    private var appleNewThisWeekJob: Job? = null
    val exploreGenreChart: StateFlow<ExploreGenreChartState> = explore.exploreGenreChart
    val exploreGenreDiscovery: StateFlow<ExploreGenreDiscoveryState> = explore.exploreGenreDiscovery

    private fun discoveryPreferredArtists(snapshot: LevyraUiState, limit: Int = 24): List<String> = buildList {
        snapshot.currentTrack?.artist?.let(::add)
        addAll(snapshot.followedArtists.map { artist -> artist.name })
        addAll(OnboardingArtists.selectedNames(preferences.tastes()))
        addAll(snapshot.recentListens.map { track -> track.artist })
        addAll(snapshot.favorites.map { track -> track.artist })
        addAll(snapshot.personalOrbitTracks.map { track -> track.artist })
        addAll(snapshot.homeResonanceTracks.map { track -> track.artist })
        addAll(snapshot.charts.map { track -> track.artist })
        snapshot.homeSections.forEach { section -> addAll(section.tracks.map { track -> track.artist }) }
    }
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinctBy { artist -> artist.lowercase(java.util.Locale.ROOT) }
        .take(limit)

    private fun ensureMusicVideosLoaded(force: Boolean = false) = samples.ensureMusicVideosLoaded(force)

    private fun ensureFreshCurrentsLoaded(force: Boolean = false) {
        val snapshot = _state.value
        val languageCode = snapshot.languageCode
        if (freshCurrentsJob?.isActive == true) {
            if (shouldReuseFreshCurrentsRequest(freshCurrentsRequestLanguage, languageCode, force)) return
            freshCurrentsJob?.cancel()
        }
        if (!force && freshCurrentsLoadedLanguage == languageCode && snapshot.exploreFreshTracks.isNotEmpty()) return

        val requestGeneration = ++freshCurrentsRequestGeneration
        freshCurrentsRequestLanguage = languageCode
        _state.update { current ->
            if (current.languageCode != languageCode) current
            else current.copy(
                exploreFreshTracks = if (freshCurrentsLoadedLanguage == languageCode) current.exploreFreshTracks else emptyList(),
                exploreWorldFreshTracks = if (freshCurrentsLoadedLanguage == languageCode) current.exploreWorldFreshTracks else emptyList(),
                isFreshCurrentsLoading = true
            )
        }
        freshCurrentsJob = viewModelScope.launch {
            try {
                val market = ChartsCatalog.defaultRegionForLanguage(languageCode).country
                val tracks = try {
                    chartsRepository.freshCurrentTracks(country = market, limit = 24)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    Timber.w(error, "Fresh currents failed for %s", market)
                    emptyList()
                }
                if (freshCurrentsRequestGeneration != requestGeneration || _state.value.languageCode != languageCode) return@launch
                if (tracks.isNotEmpty()) freshCurrentsLoadedLanguage = languageCode
                val worldTracks = try {
                    chartsRepository.worldFreshTracks(country = market, localTracks = tracks)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    Timber.w(error, "World fresh currents failed for %s", market)
                    emptyList()
                }
                if (freshCurrentsRequestGeneration != requestGeneration || _state.value.languageCode != languageCode) return@launch
                _state.update { current ->
                    if (current.languageCode != languageCode) current
                    else current.copy(
                        exploreFreshTracks = tracks,
                        exploreWorldFreshTracks = worldTracks,
                        exploreTracks = if (current.exploreZoneId == ExploreCatalog.NEW_RELEASES_ZONE_ID) tracks else current.exploreTracks,
                        isFreshCurrentsLoading = false,
                        isExploreLoading = if (current.exploreZoneId == ExploreCatalog.NEW_RELEASES_ZONE_ID) false else current.isExploreLoading
                    )
                }
                val appleTracks = appleArtworkFeed(tracks, market)
                if (freshCurrentsRequestGeneration != requestGeneration || _state.value.languageCode != languageCode) return@launch
                if (appleTracks !== tracks) {
                    _state.update { current ->
                        if (current.languageCode != languageCode) current
                        else current.copy(
                            exploreFreshTracks = appleTracks,
                            exploreTracks = if (current.exploreZoneId == ExploreCatalog.NEW_RELEASES_ZONE_ID) {
                                appleTracks
                            } else {
                                current.exploreTracks
                            }
                        )
                    }
                }
                val appleWorldTracks = appleArtworkFeed(worldTracks, market)
                if (freshCurrentsRequestGeneration != requestGeneration || _state.value.languageCode != languageCode) return@launch
                if (appleWorldTracks !== worldTracks) {
                    _state.update { current ->
                        if (current.languageCode != languageCode) current
                        else current.copy(exploreWorldFreshTracks = appleWorldTracks)
                    }
                }
                if (appleTracks.isNotEmpty()) refreshOfficialMetadataBatch(appleTracks, 8)
                if (appleWorldTracks.isNotEmpty()) refreshOfficialMetadataBatch(appleWorldTracks, 6)
            } finally {
                if (freshCurrentsRequestGeneration == requestGeneration) {
                    _state.update { current ->
                        if (current.languageCode == languageCode && current.isFreshCurrentsLoading) {
                            current.copy(isFreshCurrentsLoading = false)
                        } else current
                    }
                    freshCurrentsJob = null
                }
            }
        }
    }

    private suspend fun appleArtworkFeed(tracks: List<Track>, market: String): List<Track> {
        if (tracks.isEmpty()) return tracks
        val targets = tracks.take(FRESH_APPLE_ARTWORK_LIMIT)
        val resolved = coroutineScope {
            targets.map { track ->
                async {
                    try {
                        officialArtworkRepository.find(track, market)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        Timber.w(error, "Apple artwork failed for %s", track.title)
                        null
                    }
                }
            }.awaitAll()
        }
        if (resolved.all { it == null }) return tracks
        val upgraded = targets.mapIndexed { index, track ->
            resolved[index]?.let { apple -> track.withAppleArtwork(apple) } ?: track
        }
        return upgraded + tracks.drop(targets.size)
    }

    private fun Track.withAppleArtwork(apple: OfficialArtworkRepository.OfficialArtwork): Track {
        val thumbnail = apple.thumbnailUrl.trim()
        val large = apple.largeThumbnailUrl.trim().ifBlank { thumbnail }
        if (thumbnail.isBlank()) return this
        return copy(
            album = apple.album.ifBlank { album },
            thumbnailUrl = thumbnail,
            largeThumbnailUrl = large,
            isrc = isrc.ifBlank { apple.isrc },
            upc = upc.ifBlank { apple.upc },
            releaseDate = apple.releaseDate.ifBlank { releaseDate },
            year = apple.year.ifBlank { year },
            albumArtist = apple.albumArtist.ifBlank { albumArtist },
            trackTotal = apple.trackTotal.takeIf { it > 0 } ?: trackTotal,
            discTotal = apple.discTotal.takeIf { it > 0 } ?: discTotal,
            appleSongId = apple.appleSongId.ifBlank { appleSongId },
            appleAlbumId = apple.appleAlbumId.ifBlank { appleAlbumId },
            canonicalAlbumUrl = apple.canonicalAlbumUrl.ifBlank { canonicalAlbumUrl },
            explicit = explicit || apple.explicit,
            metadataProvider = apple.provider.ifBlank { metadataProvider },
            metadataConfidence = maxOf(metadataConfidence, officialMetadataConfidence(apple.score)),
            genre = genre.ifBlank { apple.genres.firstOrNull { it.isNotBlank() }.orEmpty().trim() }
        )
    }

    private suspend fun newReleaseSource(label: String, load: suspend () -> List<AlbumHit>): List<AlbumHit> =
        try {
            load()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "New releases source failed: %s", label)
            emptyList()
        }

    fun ensureAppleNewThisWeek(force: Boolean = false) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        val snapshot = _state.value
        val language = snapshot.languageCode
        val storefront = ChartsCatalog.region(snapshot.selectedChartId).country.takeIf { it.equals("it", ignoreCase = true) }
            ?: ChartsCatalog.defaultRegionForLanguage(language).country
        val week = java.time.LocalDate.now().let { it.get(java.time.temporal.IsoFields.WEEK_BASED_YEAR) * 100 + it.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR) }
        val key = "$storefront|${LevyraLanguageCatalog.normalize(language)}|$week"
        val current = _appleNewThisWeek.value
        if (!force && current.key == key && (current.albums.isNotEmpty() || appleNewThisWeekJob?.isActive == true)) return
        appleNewThisWeekJob?.cancel()
        _appleNewThisWeek.value = AppleNewThisWeek(key, if (current.key == key) current.albums else emptyList(), loading = true)
        appleNewThisWeekJob = viewModelScope.launch {
            val albums = newReleaseSource("apple new this week $storefront") {
                com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository.get(getApplication<Application>())
                    .newThisWeekAlbums(storefront, language, limit = APPLE_NEW_THIS_WEEK_LIMIT)
            }
            _appleNewThisWeek.update { latest ->
                if (latest.key != key) latest else AppleNewThisWeek(key, albums.ifEmpty { latest.albums }, loading = false)
            }
        }
    }

    private fun ensureOfficialNewReleasesLoaded(force: Boolean = false) {
        val snapshot = _state.value
        val languageCode = snapshot.languageCode
        val preferredArtists = discoveryPreferredArtists(snapshot, 24)
        val storefront = ChartsCatalog.region(snapshot.selectedChartId).country
        val profileSignature = buildString {
            append(LevyraLanguageCatalog.normalize(languageCode))
            append('|').append(storefront)
            append('|').append(preferredArtists.joinToString("|"))
        }
        val sameActiveRequest = newReleasesRequestLanguage == languageCode &&
            newReleasesRequestProfileSignature == profileSignature
        if (newReleasesJob?.isActive == true) {
            if (!force && sameActiveRequest) return
            newReleasesJob?.cancel()
        }
        if (
            !force &&
            newReleasesLoadedLanguage == languageCode &&
            newReleasesLoadedProfileSignature == profileSignature &&
            snapshot.exploreNewReleases.isNotEmpty()
        ) return

        val requestGeneration = ++newReleasesRequestGeneration
        newReleasesRequestLanguage = languageCode
        newReleasesRequestProfileSignature = profileSignature
        _state.update { current ->
            if (current.languageCode != languageCode) current
            else current.copy(
                exploreNewReleases = if (
                    newReleasesLoadedLanguage == languageCode &&
                    newReleasesLoadedProfileSignature == profileSignature
                ) current.exploreNewReleases else emptyList(),
                isNewReleasesLoading = true,
                newReleasesLoadFailed = false
            )
        }
        newReleasesJob = viewModelScope.launch {
            try {
                val appleCatalog = com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository.get(getApplication<Application>())
                val releases = newReleaseSource("storefront $storefront") {
                    val storefrontReleases = appleCatalog.newReleaseAlbums(storefront, languageCode, limit = 48)
                    prioritizeNewReleasesForUser(storefrontReleases, preferredArtists, limit = 48)
                }.ifEmpty {
                    newReleaseSource("storefront charts $storefront") {
                        val chartReleases = appleCatalog.recentChartAlbums(storefront, languageCode, limit = 48)
                        prioritizeNewReleasesForUser(chartReleases, preferredArtists, limit = 48)
                    }
                }.ifEmpty {
                    newReleaseSource("native editorial $storefront") {
                        val editorial = chartsRepository.newReleaseAlbums(country = storefront, limit = 48, nativeOnly = true)
                        prioritizeNewReleasesForUser(editorial, preferredArtists, limit = 48)
                    }
                }.ifEmpty {
                    newReleaseSource("personalized $languageCode") {
                        repository.newReleases(languageCode = languageCode, limit = 48, preferredArtists = preferredArtists)
                    }
                }.ifEmpty {
                    newReleaseSource("editorial $storefront") {
                        val editorial = chartsRepository.newReleaseAlbums(country = storefront, limit = 48)
                        prioritizeNewReleasesForUser(editorial, preferredArtists, limit = 48)
                    }
                }
                if (newReleasesRequestGeneration != requestGeneration || _state.value.languageCode != languageCode) return@launch
                if (releases.isNotEmpty()) {
                    newReleasesLoadedLanguage = languageCode
                    newReleasesLoadedProfileSignature = profileSignature
                }
                _state.update { current ->
                    if (current.languageCode != languageCode) current
                    else current.copy(
                        exploreNewReleases = releases,
                        isNewReleasesLoading = false,
                        newReleasesLoadFailed = releases.isEmpty()
                    )
                }
            } finally {
                if (newReleasesRequestGeneration == requestGeneration) {
                    _state.update { current ->
                        if (current.languageCode == languageCode && current.isNewReleasesLoading) {
                            current.copy(isNewReleasesLoading = false)
                        } else current
                    }
                    newReleasesJob = null
                }
            }
        }
    }

    fun ensureExplore(strings: LevyraStrings) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        if (_state.value.exploreZoneId == null && _state.value.exploreCategoryParams == null) {
            selectExploreZone(ExploreCatalog.getZones(strings).first())
        }
        editorialChartsRepository.warm()
        explore.ensureExploreCategoriesLoaded()
        explore.warmExploreDiscoveryArtwork()
        ensureFreshCurrentsLoaded()
        ensureOfficialNewReleasesLoaded()
        ensureMusicVideosLoaded()
        ensureExploreVideosLoaded()
    }

    private fun ensureExploreVideosLoaded() = explore.ensureExploreVideosLoaded()

    fun ensureExploreSamples() {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        ensureMusicVideosLoaded()
    }

    fun refreshExploreSamples() = samples.refreshExploreSamples()

    fun selectExploreZone(zone: ExploreZone) = explore.selectExploreZone(zone)

    fun selectExploreCategory(category: ExploreCategory) = explore.selectExploreCategory(category)

    fun openExploreCategoryChart(category: ExploreCategory) = explore.openExploreCategoryChart(category)

    fun openExploreZoneChart(zone: ExploreZone) = explore.openExploreZoneChart(zone)

    fun loadExploreZoneDiscovery(zone: ExploreZone) = explore.loadExploreZoneDiscovery(zone)

    fun loadExploreCategoryDiscovery(category: ExploreCategory) = explore.loadExploreCategoryDiscovery(category)

    fun ensureExploreTrackArtwork(track: Track) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        enqueueOfficialMetadata(listOf(track), 1, false)
    }

    fun ensureExploreCategoryArtwork(params: String, allowTrackFallback: Boolean) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        explore.ensureExploreCategoryArtwork(params, allowTrackFallback)
    }

    fun playDownloaded(download: DownloadedTrack, downloads: List<DownloadedTrack> = emptyList()) =
        offlineDownloads.playDownloaded(download, downloads)

    fun playDownloads(downloads: List<DownloadedTrack>, shuffled: Boolean) =
        offlineDownloads.playDownloads(downloads, shuffled)

    private fun playOfflineQueue(tracks: List<Track>, startIndex: Int) {
        val track = tracks[startIndex]
        leaveLiveRadioQueue()
        _state.update { it.copy(isVideoMode = false) }
        loopCurrentQueueOnCompletion = false
        queueEngine.replace(tracks, startIndex, keepPlaybackModes = true, radioEnabled = false)
        queueIndex = startIndex
        startResolve(track)
    }

    private fun resumePositionFor(track: Track): Long =
        if (track.isLiveRadio()) 0L else resumeStartPositionMs(pendingSeekMs, track.durationMs)

    private fun startPlayback(playable: Track, request: PlaybackResolveRequest) {
        if (request.id != playRequestId) return
        consecutiveUnavailableLocalSkips = 0
        val startPaused = shouldStartPlaybackPaused(request, playRequestId) || contentFilterBlocksStart(playable)
        val selectedIndex = queueEngine.state.value.currentIndex
        if (selectedIndex >= 0) queueEngine.updateTrackAt(selectedIndex, playable)
        repository.replace(playable)
        val resumeMs = resumePositionFor(playable)
        PlaybackStartTimeline.shared.mark("vm.handoff")
        player.play(playable, _state.value.isVideoMode, startPositionMs = resumeMs)
        if (startPaused) player.pause()
        queueEngine.updatePosition(resumeMs)
        pendingSeekMs = 0L
        _state.update {
            it.copy(
                currentTrack = playable,
                selectedVideoSubtitleId = null,
                tracks = mergeTracks(it.tracks, listOf(playable)),
                searchResults = mergeTracks(it.searchResults, listOf(playable)),
                activeLyric = lyricsEngine.currentLine(resumeMs, it.lyrics),
                isPlaying = !startPaused,
                isResolving = false,
                durationMs = effectiveDuration(playable),
                positionMs = resumeMs,
                cacheReport = repository.cacheReport(),
                playerError = null
            )
        }
        if (request.continuesListen && listeningSession.listenSessionTrack != null) {
            fetchSponsorSegments(playable)
        } else {
            handlePlaybackStartSideEffects(playable, startPaused)
        }
        refreshMotionArtworkAround(playable)
        videoController.refreshVideoQualityState(playable)
        prefetchAlternateMode(playable, _state.value.isVideoMode)
        if (_state.value.selectedTab == LevyraTab.Player) {
            refreshYoutubeEngagement(playable)
        }
        updateWidget()
    }

    private fun handlePlaybackStartSideEffects(track: Track, startPaused: Boolean) {
        val key = playbackIdentity(track)
        if (!shouldDispatchPlaybackStartSideEffects(startPaused)) {
            deferredPlaybackStartSideEffectsKey = key
            return
        }
        deferredPlaybackStartSideEffectsKey = null
        dispatchPlaybackStartSideEffects(track)
    }

    private fun commitDeferredPlaybackStartSideEffectsIfNeeded(track: Track) {
        val key = playbackIdentity(track)
        if (deferredPlaybackStartSideEffectsKey != key) return
        deferredPlaybackStartSideEffectsKey = null
        dispatchPlaybackStartSideEffects(track)
    }

    private fun dispatchPlaybackStartSideEffects(track: Track) {
        if (track.isLiveRadio()) return
        if (samplesPlaybackSession != null) {
            flushListenSession()
            return
        }
        recordPlaybackHistory(track)
        listeningSession.beginListenSession(track)
        recordSmartPlayback(track)
        fetchSponsorSegments(track)
    }

    private fun refreshYoutubeEngagement(track: Track) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        if (track.isLiveRadio() || track.source.equals("Offline", ignoreCase = true)) return
        val videoId = youtubeEngagementVideoId(track)
        if (videoId.isBlank()) return
        val generation = prepareYoutubeEngagement(videoId)

        refreshYoutubeDislikeEstimate(videoId, generation)
        youtubeComments.refreshSummary(videoId, generation)

        youtubeEngagementJob?.cancel()
        if (track.youtubeLikeCount >= 0L && track.youtubeViewCount >= 0L) return
        val requestId = playRequestId
        youtubeEngagementJob = viewModelScope.launch {
            val enriched = resolver.enrichYoutubeEngagement(track)
            if (!isActive || requestId != playRequestId) return@launch
            if (!isYoutubeEngagementRequestCurrent(videoId, generation)) return@launch
            val current = _state.value.currentTrack ?: return@launch
            if (!samePlayableTrack(current, enriched)) return@launch
            val merged = current.copy(
                youtubeLikeCount = enriched.youtubeLikeCount.takeIf { it >= 0L } ?: current.youtubeLikeCount,
                youtubeViewCount = enriched.youtubeViewCount.takeIf { it >= 0L } ?: current.youtubeViewCount
            )
            if (merged.youtubeLikeCount == current.youtubeLikeCount && merged.youtubeViewCount == current.youtubeViewCount) return@launch
            val selectedIndex = queueEngine.state.value.currentIndex
            if (selectedIndex >= 0) queueEngine.updateTrackAt(selectedIndex, merged)
            repository.replace(merged)
            _state.update {
                it.copy(
                    currentTrack = merged,
                    tracks = mergeTracks(it.tracks, listOf(merged)),
                    searchResults = mergeTracks(it.searchResults, listOf(merged))
                )
            }
        }
    }

    private fun prepareYoutubeEngagement(videoId: String): Long {
        val current = _state.value.youtubeEngagement
        if (current.videoId == videoId) return youtubeEngagementGeneration.get()
        val generation = youtubeEngagementGeneration.incrementAndGet()
        youtubeComments.resetForNewVideo()
        _state.update { state ->
            state.copy(youtubeEngagement = YoutubeEngagementState(videoId = videoId))
        }
        return generation
    }

    private fun isYoutubeEngagementRequestCurrent(videoId: String, generation: Long): Boolean {
        if (generation != youtubeEngagementGeneration.get()) return false
        val snapshot = _state.value
        if (snapshot.youtubeEngagement.videoId != videoId) return false
        val current = snapshot.currentTrack ?: return false
        return youtubeEngagementVideoId(current) == videoId
    }

    private fun refreshYoutubeDislikeEstimate(videoId: String, generation: Long) {
        val current = _state.value.youtubeEngagement
        if (current.videoId != videoId || current.dislikeEstimateLoading || current.dislikeEstimateAvailable) return
        youtubeDislikeJob?.cancel()
        _state.update { state ->
            if (state.youtubeEngagement.videoId != videoId) state else state.copy(
                youtubeEngagement = state.youtubeEngagement.copy(
                    dislikeEstimateLoading = true,
                    dislikeEstimateError = null
                )
            )
        }
        youtubeDislikeJob = viewModelScope.launch {
            val result = returnYoutubeDislikeRepository.estimate(videoId)
            if (!isActive || !isYoutubeEngagementRequestCurrent(videoId, generation)) return@launch
            _state.update { state ->
                if (state.youtubeEngagement.videoId != videoId) return@update state
                val updated = when (result) {
                    is ReturnYoutubeDislikeResult.Available -> {
                        if (result.estimate.deleted) {
                            state.youtubeEngagement.copy(
                                estimatedDislikeCount = -1L,
                                dislikeEstimateLoading = false,
                                dislikeEstimateAvailable = false,
                                dislikeEstimateError = null
                            )
                        } else {
                            state.youtubeEngagement.copy(
                                estimatedDislikeCount = result.estimate.dislikes,
                                dislikeEstimateLoading = false,
                                dislikeEstimateAvailable = true,
                                dislikeEstimateError = null
                            )
                        }
                    }
                    ReturnYoutubeDislikeResult.NotFound -> state.youtubeEngagement.copy(
                        estimatedDislikeCount = -1L,
                        dislikeEstimateLoading = false,
                        dislikeEstimateAvailable = false,
                        dislikeEstimateError = null
                    )
                    is ReturnYoutubeDislikeResult.RateLimited -> state.youtubeEngagement.copy(
                        estimatedDislikeCount = -1L,
                        dislikeEstimateLoading = false,
                        dislikeEstimateAvailable = false,
                        dislikeEstimateError = "rate_limited"
                    )
                    is ReturnYoutubeDislikeResult.Failed -> state.youtubeEngagement.copy(
                        estimatedDislikeCount = -1L,
                        dislikeEstimateLoading = false,
                        dislikeEstimateAvailable = false,
                        dislikeEstimateError = "unavailable"
                    )
                }
                state.copy(youtubeEngagement = updated)
            }
        }
    }

    fun openYoutubeComments() {
        val track = _state.value.currentTrack ?: return
        openYoutubeCommentsFor(track)
    }

    fun openYoutubeCommentsFor(track: Track) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        val videoId = youtubeEngagementVideoId(track)
        if (videoId.isBlank()) return
        youtubeComments.open(videoId, prepareYoutubeEngagement(videoId))
    }

    fun closeYoutubeComments() = youtubeComments.close()

    fun retryYoutubeComments() {
        val videoId = _state.value.youtubeEngagement.videoId
        if (videoId.isBlank()) return
        youtubeComments.refreshSummary(videoId, prepareYoutubeEngagement(videoId), force = true)
    }

    fun loadMoreYoutubeComments() = youtubeComments.loadMore(forceRefresh = false)

    fun retryYoutubeCommentsPage() = youtubeComments.loadMore(forceRefresh = true)

    fun toggleYoutubeCommentReplies(commentId: String) = youtubeComments.toggleReplies(commentId)

    fun loadMoreYoutubeCommentReplies(commentId: String) = youtubeComments.loadMoreReplies(commentId)

    private fun restartFromOtherSource(track: Track, positionMs: Long, playWhenReady: Boolean) {
        rejectPreferredLocalStream(track.streamUrl)
        restartAt(track, positionMs, playWhenReady)
    }

    private fun restartAt(track: Track, positionMs: Long, playWhenReady: Boolean) {
        pendingSeekMs = positionMs.coerceAtLeast(0L)
        startResolve(
            track.withoutPreferredLocalStream(),
            startPaused = !playWhenReady,
            continuesListen = listeningSession.listenSessionTrack?.id == track.id
        )
    }

    private fun refreshSponsorSegments(previous: Track, current: Track) {
        if (samplesPlaybackSession != null || previous.sponsorVideoId() == current.sponsorVideoId()) return
        fetchSponsorSegments(current)
    }

    private fun fetchSponsorSegments(track: Track) {
        sponsorJob?.cancel()
        sponsorSegments = emptyList()
        sponsorSkipTracker.reset()
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        val savedFile = track.source.equals("Offline", ignoreCase = true) || track.isPreferredLocalSubstitute()
        if (
            !_state.value.sponsorBlockEnabled ||
            track.id.isBlank() ||
            (!savedFile && (isLocalPlaybackTrack(track) || track.sponsorVideoId().isBlank() || track.id.startsWith("chart-")))
        ) return
        sponsorSkipTracker.beginPlayback(track.id)
        val ticket = playbackGeneration.current()
        offlineSponsorPlayback = if (savedFile) ticket to track.streamUrl else null
        sponsorJob = viewModelScope.launch {
            val result = try {
                if (savedFile) {
                    withContext(Dispatchers.IO) {
                        decodeOfflineSponsorSegments(downloadedTracksDao.byUri(track.streamUrl)?.sponsorSegmentsJson.orEmpty())
                    }
                } else {
                    sponsorBlockRepository.segments(track.sponsorVideoId())
                }
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                emptyList()
            }
            if (playbackGeneration.isCurrent(ticket) && _state.value.currentTrack?.id == track.id) sponsorSegments = result
        }
    }

    fun setSponsorBlock(value: Boolean) {
        preferences.setSponsorBlock(value)
        _state.update { it.copy(sponsorBlockEnabled = value) }
        if (!value) {
            sponsorJob?.cancel()
            sponsorSegments = emptyList()
            sponsorSkipTracker.reset()
            offlineSponsorPlayback = null
        } else {
            _state.value.currentTrack?.let { fetchSponsorSegments(it) }
        }
    }

    fun setSkipSilence(value: Boolean) = playbackPreferences.setSkipSilence(value)

    fun openQueue() {
        _state.update { it.copy(showQueue = true) }
    }

    fun closeQueue() {
        queuePlaylistExportJob?.cancel()
        queuePlaylistExportJob = null
        queuePlaylistExportGeneration += 1L
        _state.update {
            it.copy(
                showQueue = false,
                queuePlaylistLoadingSpaceId = null,
                queuePlaylistDraft = null
            )
        }
    }

    fun openLyrics() = lyricsController.open()

    fun closeLyrics() = lyricsController.close()

    fun loadLyricsVersions() = lyricsController.loadVersions()

    fun selectLyricsVersion(version: LyricsRepository.LyricsVersion) = lyricsController.selectVersion(version)

    fun useAutomaticLyrics() = lyricsController.useAutomatic()

    fun openCustomLyricsEditor() = lyricsController.openCustomEditor()

    fun dismissCustomLyricsEditor() = lyricsController.dismissCustomEditor()

    fun saveCustomLyrics(source: String) = lyricsController.saveCustom(source)

    fun deleteCustomLyrics() = lyricsController.deleteCustom()

    private fun refreshQueuePrefetch() {
        prefetchJob?.cancel()
        PlaybackService.clearPreparedQueueNextIfStale()
        val current = _state.value.currentTrack
        if (current != null && !isLocalPlaybackTrack(current)) lyricsController.prefetchAround(current)
        if (current != null && !isLocalPlaybackTrack(current) && !_state.value.isVideoMode) motionArtwork.prefetchNext(current)
        if (
            _state.value.isPlaying &&
            current != null &&
            current.streamUrl.isNotBlank() &&
            !isLocalPlaybackTrack(current)
        ) {
            prefetchAround(current)
        } else {
            cancelAdvancedQueuePrefetch()
        }
    }

    fun refreshCurrentMotionArtwork() = motionArtwork.refreshCurrent()

    private fun refreshMotionArtworkAround(current: Track) = motionArtwork.refreshAround(current)

    private fun cancelPageMotion() = motionArtwork.cancelPageMotion()

    private fun refreshPageMotionArtwork() = motionArtwork.refreshPage()

    private fun refreshArtistMotionArtwork(profile: ArtistProfile, keepCurrent: Boolean = false) =
        motionArtwork.refreshArtist(profile, keepCurrent)

    private fun refreshAlbumMotionArtwork(detail: AlbumDetail) = motionArtwork.refreshAlbum(detail)

    private fun lyricsNetworkProfile(): LyricsNetworkProfile {
        val connectivity = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return LyricsNetworkProfile(false, false)
        val network = connectivity.activeNetwork ?: return LyricsNetworkProfile(false, false)
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return LyricsNetworkProfile(false, false)
        val connected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val unmetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val backgroundRestricted = !unmetered &&
            connectivity.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        return LyricsNetworkProfile(connected && !backgroundRestricted, unmetered)
    }

    private fun prefetchAround(playable: Track) {
        prefetchNextTracks(playable)
        syncAdvancedQueuePrefetch()
    }

    private fun prefetchNextTracks(playable: Track) {
        prefetchJob?.cancel()
        PlaybackService.clearPreparedQueueNextIfStale()
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        if (isLocalPlaybackTrack(playable) || !lyricsNetworkProfile().connected) return
        if (!queuePrefetchAllowed(_state.value.audioSettings)) {
            radio.ensureRadioTail(force = false)
            return
        }
        val queueSnapshot = queueEngine.state.value
        val repeatsSingleTrack = queueSnapshot.repeatMode == RepeatMode.One
        val generation = queueSnapshot.generation
        val videoTarget = AtomicReference<String?>(null)
        videoPrefetchTarget = videoTarget
        prefetchJob = viewModelScope.launch(Dispatchers.IO) {
            withTimeoutOrNull(QUEUE_PREFETCH_START_DEFER_MS) { player.itemReady.first { it } }
            val videoMode = _state.value.isVideoMode
            val plan = adaptivePlaybackPolicy.current(videoMode)
            val upcoming = if (repeatsSingleTrack) emptyList() else queueEngine.upcoming(plan.resolveCount)
            val candidates = upcoming
                .filterNot { samePlayableTrack(it, playable) }
                .distinctBy { playbackIdentity(it) }
            if (candidates.isEmpty()) {
                radio.ensureRadioTail(force = false)
                return@launch
            }
            if (videoMode) videoTarget.set(playbackIdentity(candidates.first()))
            val semaphore = Semaphore(plan.concurrency.coerceAtLeast(1))
            coroutineScope {
                candidates.forEachIndexed { index, track ->
                    launch {
                        if (index > 0) delay(index * plan.staggerMs)
                        semaphore.withPermit {
                            if (!isActive || queueEngine.state.value.generation != generation) return@withPermit
                            val resolved = resolveQueuePrefetchTrack(track, videoMode)
                            if (resolved != null && index < plan.primeCount && queueEngine.state.value.generation == generation) {
                                if (videoMode) {
                                    runCatchingPreservingCancellation { playbackWarmup.primeVideo(resolved) }
                                } else {
                                    val tierBytes = queuePrefetchPrimeBytes(index, plan.primeBytes)
                                    if (tierBytes > 0L) {
                                        runCatchingPreservingCancellation {
                                            playbackWarmup.prime(resolved, tierBytes)
                                        }
                                    }
                                    if (index == 0 && !plan.lowRam && !plan.powerConstrained) {
                                        PlaybackService.prepareQueueNext(resolved)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            radio.ensureRadioTail(force = false)
        }
    }

    private suspend fun resolveQueuePrefetchTrack(track: Track, videoMode: Boolean): Track? {
        val source = playbackSourceTrack(track, videoMode)
            ?: track.takeIf { videoMode }
            ?: runCatchingPreservingCancellation {
                repository.searchSongMatch(track.title, track.artist, _state.value.languageCode)
            }.getOrNull()
            ?: return null
        return resolver.prefetch(source, videoMode)
    }

    private data class AdvancedPrefetchKey(
        val generation: Long,
        val identity: String,
        val windowSize: Int,
        val shuffleEnabled: Boolean,
        val mobileDataAllowed: Boolean
    )

    private fun syncAdvancedQueuePrefetch() {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            cancelAdvancedQueuePrefetch()
            return
        }
        val snapshot = _state.value
        val windowSize = snapshot.audioSettings.advancedQueuePrefetchTracks
        if (windowSize <= 0) {
            cancelAdvancedQueuePrefetch()
            return
        }
        val current = snapshot.currentTrack
        val queueSnapshot = queueEngine.state.value
        if (
            current == null ||
            snapshot.isVideoMode ||
            current.streamUrl.isBlank() ||
            current.isLiveRadio() ||
            isLocalPlaybackTrack(current) ||
            queueSnapshot.repeatMode == RepeatMode.One
        ) {
            cancelAdvancedQueuePrefetch()
            return
        }
        val key = AdvancedPrefetchKey(
            generation = queueSnapshot.generation,
            identity = playbackIdentity(current),
            windowSize = windowSize,
            shuffleEnabled = queueSnapshot.shuffleEnabled,
            mobileDataAllowed = snapshot.audioSettings.advancedQueuePrefetchOnMobileData
        )
        if (advancedPrefetchJob?.isActive == true && advancedPrefetchKey == key) return
        advancedPrefetchJob?.cancel()
        advancedPrefetchKey = key
        val lightPrefetch = prefetchJob
        advancedPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            lightPrefetch?.join()
            delay(ADVANCED_PREFETCH_START_DELAY_MS)
            val windowFinished = CompletableDeferred<Unit>()
            coroutineScope {
                val networkWatch = launch {
                    advancedPrefetchNetworkSuitable(key.mobileDataAllowed).collectLatest { suitable ->
                        if (suitable) {
                            try {
                                prefetchAdvancedWindow(current, key)
                            } finally {
                                if (advancedPrefetchKey == key) _offlineTransfers.update { it.copy(preload = emptyList()) }
                            }
                            windowFinished.complete(Unit)
                        }
                    }
                }
                windowFinished.await()
                networkWatch.cancel()
            }
        }
    }

    private fun cancelAdvancedQueuePrefetch() {
        advancedPrefetchJob?.cancel()
        advancedPrefetchJob = null
        advancedPrefetchKey = null
        _offlineTransfers.update { it.copy(preload = emptyList()) }
    }

    private fun isAdvancedPrefetchCurrent(key: AdvancedPrefetchKey): Boolean {
        val snapshot = _state.value
        val current = snapshot.currentTrack ?: return false
        val queueSnapshot = queueEngine.state.value
        return queueSnapshot.generation == key.generation &&
            queueSnapshot.shuffleEnabled == key.shuffleEnabled &&
            playbackIdentity(current) == key.identity &&
            snapshot.audioSettings.advancedQueuePrefetchTracks == key.windowSize &&
            snapshot.audioSettings.advancedQueuePrefetchOnMobileData == key.mobileDataAllowed
    }

    private fun advancedPrefetchConditionsMet(windowSize: Int): Boolean {
        val plan = adaptivePlaybackPolicy.current(false)
        val network = lyricsNetworkProfile()
        return advancedPrefetchAllowed(
            AdvancedPrefetchConditions(
                windowSize = windowSize,
                videoMode = _state.value.isVideoMode,
                connected = network.connected,
                unmetered = network.unmetered,
                mobileDataAllowed = _state.value.audioSettings.advancedQueuePrefetchOnMobileData,
                lowRam = plan.lowRam,
                powerConstrained = plan.powerConstrained,
                freeDiskBytes = getApplication<Application>().cacheDir.usableSpace
            )
        )
    }

    private suspend fun prefetchAdvancedWindow(current: Track, key: AdvancedPrefetchKey) {
        LevyraMediaCache.get(getApplication())
        val budgetBytes = advancedPrefetchBudgetBytes(LevyraMediaCache.configuredMaxBytes())
        var usedBytes = 0L
        var completeTracks = 0
        var stopReason = "window"
        val candidates = queueEngine.upcoming(key.windowSize)
            .filterNot { samePlayableTrack(it, current) || isLocalPlaybackTrack(it) || it.isLiveRadio() }
            .distinctBy { playbackIdentity(it) }
        val preloadKeys = startPreloadList(candidates)
        var holdingDownloadPriority = candidates.isNotEmpty()
        if (holdingDownloadPriority) OfflineTransferPriority.beginPreload()
        try {
            for ((index, track) in candidates.withIndex()) {
                if (holdingDownloadPriority && index >= PRELOAD_PRIORITY_TRACKS) {
                    OfflineTransferPriority.endPreload()
                    holdingDownloadPriority = false
                }
                currentCoroutineContext().ensureActive()
                val trackLimit = advancedPrefetchTrackLimit(usedBytes, budgetBytes)
                val blocker = advancedPrefetchBlocker(key, trackLimit)
                if (blocker != null) {
                    stopReason = blocker
                    break
                }
                if (isLocalPlaybackTrack(track) || track.isLiveRadio()) continue
                val resolved = resolveQueuePrefetchTrack(track, videoMode = false)
                if (resolved == null) {
                    Timber.d("advanced prefetch unresolved id=%s", track.id)
                    continue
                }
                if (!isAdvancedPrefetchCurrent(key)) {
                    stopReason = "stale"
                    break
                }
                val outcome = playbackWarmup.cacheCompletely(resolved, trackLimit) { progress ->
                    publishPreload(preloadKeys, index, progress)
                } ?: continue
                usedBytes += outcome.cachedBytes.coerceAtLeast(0L)
                if (outcome.complete) {
                    completeTracks++
                    publishPreload(preloadKeys, index, 100, complete = true)
                }
                delay(ADVANCED_PREFETCH_TRACK_GAP_MS)
            }
        } finally {
            if (holdingDownloadPriority) OfflineTransferPriority.endPreload()
        }
        Timber.d(
            "advanced prefetch window stop=%s complete=%d/%d used=%d budget=%d",
            stopReason,
            completeTracks,
            candidates.size,
            usedBytes,
            budgetBytes
        )
    }

    private fun advancedPrefetchBlocker(key: AdvancedPrefetchKey, trackLimit: Long): String? = when {
        !isAdvancedPrefetchCurrent(key) -> "stale"
        !advancedPrefetchConditionsMet(key.windowSize) -> "conditions"
        trackLimit <= 0L -> "budget"
        else -> null
    }

    private fun startPreloadList(candidates: List<Track>): List<String> {
        val keys = candidates.map(::playbackIdentity)
        _offlineTransfers.update { transfers ->
            transfers.copy(
                preload = candidates.mapIndexed { index, track ->
                    PreloadQueueItem(keys[index], track.title, track.artist, progress = 0, complete = false)
                }
            )
        }
        return keys
    }

    private fun publishPreload(keys: List<String>, index: Int, progress: Int, complete: Boolean = false) {
        _offlineTransfers.update { transfers ->
            val item = transfers.preload.getOrNull(index)?.takeIf { it.key == keys[index] }
            if (item == null || item.progress == progress && item.complete == complete) {
                transfers
            } else {
                transfers.copy(preload = transfers.preload.toMutableList().also { it[index] = item.copy(progress = progress, complete = complete) })
            }
        }
    }

    private fun advancedPrefetchNetworkSuitable(mobileDataAllowed: Boolean): Flow<Boolean> = callbackFlow {
        val connectivity = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val dataSaverOn = connectivity?.restrictBackgroundStatus ==
                    ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
                trySend(isAdvancedPrefetchNetwork(capabilities, mobileDataAllowed, dataSaverOn))
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        val registered = connectivity != null && runCatching {
            connectivity.registerDefaultNetworkCallback(callback)
        }.isSuccess
        if (!registered) trySend(false)
        awaitClose {
            if (registered) runCatching { connectivity.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    private fun isAdvancedPrefetchNetwork(
        capabilities: NetworkCapabilities,
        mobileDataAllowed: Boolean,
        dataSaverOn: Boolean
    ): Boolean = advancedPrefetchNetworkAllowed(
        internet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
        validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        unmetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        mobileDataAllowed = mobileDataAllowed,
        dataSaverOn = dataSaverOn
    )

    private suspend fun freshDiscoveryCandidates(
        candidates: List<Track>,
        minimumFresh: Int,
        unavailableIds: () -> Set<String> = ::emptySet
    ): List<Track> {
        val settings = _state.value.automationSettings.freshDiscovery
        if (!settings.enabled || candidates.isEmpty()) return candidates
        val startedAt = SystemClock.elapsedRealtime()
        val excludedIds = unavailableIds()
        val available = if (excludedIds.isEmpty()) candidates else candidates.filterNot { it.id in excludedIds }
        val lastPlayed = listeningPulseStore.lastPlayedByKey(FreshDiscovery.lookupKeys(available))
        val favorites = if (settings.allowFavorites) freshDiscoveryFavoriteMembership() else null
        val selected = FreshDiscovery.select(
            candidates = available,
            lastPlayedByKey = lastPlayed,
            settings = settings,
            isFavorite = { track -> favorites?.contains(track) == true },
            minimumFresh = minimumFresh
        )
        Timber.tag(FRESH_DISCOVERY_LOG_TAG).d(
            "kept %d/%d heardKeys=%d in %dms",
            selected.size,
            candidates.size,
            lastPlayed.size,
            SystemClock.elapsedRealtime() - startedAt
        )
        return selected
    }

    private fun freshDiscoveryFavoriteMembership(): FavoriteMembership {
        val favorites = _state.value.favorites
        freshDiscoveryFavorites?.takeIf { it.first === favorites }?.let { return it.second }
        return FavoriteMembership.of(favorites).also { freshDiscoveryFavorites = favorites to it }
    }

    private fun rankingSignalProfile(): com.luc4n3x.levyra.domain.ListeningSignalProfile? {
        val feedback = _state.value.recommendationFeedback
        val signals = listeningSignals
        val profile = when {
            signals == null && feedback.isEmpty -> return null
            signals == null -> com.luc4n3x.levyra.domain.ListeningSignalProfile(feedback = feedback)
            signals.feedback == feedback -> signals
            else -> signals.copy(feedback = feedback)
        }
        return profile.takeIf { it.hasSignal }
    }

    private fun smartRankingProfile(bonusScores: Map<String, Int>): ListeningSignalProfile? =
        rankingSignalProfile() ?: ListeningSignalProfile().takeIf { bonusScores.isNotEmpty() }

    private fun rememberRelatedCandidates(seed: Track, related: List<Track>) {
        if (related.isEmpty()) return
        val key = playbackIdentity(seed)
        val bounded = related.take(SmartOrbitEngine.RELATED_PER_SEED * 2)
        synchronized(relatedCandidateCache) {
            relatedCandidateCache[key] = bounded
            while (relatedCandidateCache.size > RELATED_CANDIDATE_CACHE_SEEDS) {
                relatedCandidateCache.remove(relatedCandidateCache.keys.first())
            }
        }
    }

    private fun cachedRelatedCandidates(seed: Track): List<Track>? =
        synchronized(relatedCandidateCache) { relatedCandidateCache[playbackIdentity(seed)] }

    private fun maybeRecordSignificantListen(durationMs: Long) {
        if (listeningSession.listenSessionSignificant) return
        val track = listeningSession.listenSessionTrack ?: return
        if (!ListenPlayPolicy.isSignificantProgress(listeningSession.listenSessionAccumulatedMs, durationMs)) return
        listeningSession.listenSessionSignificant = true
        if (track.isLiveRadio() || isLocalPlaybackTrack(track)) return
        val cached = cachedRelatedCandidates(track)
        val languageCode = _state.value.languageCode
        viewModelScope.launch(Dispatchers.IO) {
            val related = cached ?: if (lyricsNetworkProfile().connected) {
                runCatchingPreservingCancellation {
                    repository.radio(track, languageCode, SmartOrbitEngine.RELATED_PER_SEED)
                }.getOrNull().orEmpty()
            } else {
                emptyList()
            }
            if (related.isEmpty()) return@launch
            personalOrbit.recordRelated(track, related)
            withContext(Dispatchers.Main) { refreshSmartOrbit() }
        }
    }

    private fun smartOrbitExclusion(): (Track) -> Boolean = personalOrbit.smartOrbitExclusion()

    private fun refreshSmartOrbit() = personalOrbit.refreshSmartOrbit()

    private fun prefetchTop(tracks: List<Track>, count: Int = 8, respectHomeScroll: Boolean = false) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        val plan = adaptivePlaybackPolicy.current(videoMode = false)
        val effectiveCount = if (plan.lowRam || plan.powerConstrained) count.coerceAtMost(3) else count
        val candidates = tracks
            .filter { it.id.isNotBlank() || it.videoUrl.isNotBlank() }
            .distinctBy { youtubePlayableTrack(it)?.id ?: it.id }
            .take(effectiveCount.coerceIn(1, 8))
        if (candidates.isEmpty()) return
        listPrefetchJob?.cancel()
        listPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(if (plan.lowRam) 450L else 250L)
            if (respectHomeScroll) awaitHomeUiIdle()
            resolver.warmNetwork()
            val hotCount = if (respectHomeScroll || plan.lowRam || plan.powerConstrained) 1 else 4
            val hot = candidates.take(hotCount)
            val warmOnly = candidates.drop(hotCount)
            warmTracks(hot, concurrency = plan.concurrency, delayStepMs = plan.staggerMs, prime = true, respectHomeScroll = respectHomeScroll)
            warmTracks(warmOnly, concurrency = 1, delayStepMs = plan.staggerMs.coerceAtLeast(80L), prime = false, respectHomeScroll = respectHomeScroll)
        }
    }

    private fun cancelBackgroundWarmups(cancelList: Boolean = true, startingTrack: Track? = null) {
        if (!isPreparingVideo(startingTrack)) {
            prefetchJob?.cancel()
            prefetchJob = null
        }
        cancelAdvancedQueuePrefetch()
        lyricsController.cancelPrefetch()
        PlaybackService.clearPreparedQueueNext()
        if (cancelList) {
            listPrefetchJob?.cancel()
            listPrefetchJob = null
        }
    }

    private fun isPreparingVideo(track: Track?): Boolean =
        track != null && _state.value.isVideoMode && videoPrefetchTarget.get() == playbackIdentity(track)

    private suspend fun warmTracks(
        tracks: List<Track>,
        concurrency: Int,
        delayStepMs: Long,
        prime: Boolean,
        respectHomeScroll: Boolean = false
    ) = coroutineScope {
        val semaphore = Semaphore(concurrency.coerceAtLeast(1))
        tracks.distinctBy { youtubePlayableTrack(it)?.id ?: it.id }.forEachIndexed { index, track ->
            launch {
                if (index > 0 && delayStepMs > 0L) delay(index * delayStepMs)
                if (respectHomeScroll) awaitHomeUiIdle()
                semaphore.withPermit {
                    if (respectHomeScroll) awaitHomeUiIdle()
                    warmTrack(track, prime)
                }
            }
        }
    }

    private suspend fun warmTrack(track: Track, prime: Boolean) {
        val videoMode = _state.value.isVideoMode
        val youtube = if (videoMode) youtubePlayableTrack(track) else audioPlaybackTrack(track)
        val resolved = if (youtube != null) {
            resolver.prefetch(youtube, videoMode)
        } else {
            val match = runCatchingPreservingCancellation {
                repository.searchSongMatch(track.title, track.artist, _state.value.languageCode)
            }.getOrNull() ?: return
            resolver.prefetch(match, videoMode)
        }
        if (resolved != null && prime) {
            if (videoMode) {
                runCatching { playbackWarmup.primeVideo(resolved) }
            } else {
                runCatching { playbackWarmup.prime(resolved) }
            }
        }
    }

    private fun currentQueue(): List<Track> {
        val snapshot = _state.value
        return snapshot.queue.ifEmpty { snapshot.searchResults }.ifEmpty { snapshot.tracks }
    }

    private fun queueForTrack(track: Track): List<Track> {
        val snapshot = _state.value
        val sections = snapshot.homeSections.firstOrNull { section -> section.tracks.any { samePlayableTrack(it, track) } }?.tracks.orEmpty()
        val candidates = listOf(
            snapshot.openPlaylist?.tracks.orEmpty(),
            sections,
            snapshot.searchResults,
            snapshot.charts,
            snapshot.personalOrbitTracks,
            snapshot.tracks,
            snapshot.queue
        )
        val selected = candidates.firstOrNull { list -> list.any { samePlayableTrack(it, track) } && list.size > 1 }
            ?: candidates.firstOrNull { list -> list.any { samePlayableTrack(it, track) } }
            ?: listOf(track)
        return selected.distinctBy { playbackIdentity(it) }
    }

    private fun samePlayableTrack(left: Track, right: Track): Boolean = playbackIdentity(left) == playbackIdentity(right)

    fun play() {
        if (!queueRestored.isCompleted) {
            if (pendingResumeJob?.isActive == true) return
            pendingResumeJob = viewModelScope.launch {
                queueRestored.await()
                pendingResumeJob = null
                resumeCurrentPlayback()
            }
            return
        }
        resumeCurrentPlayback()
    }

    private fun resumeCurrentPlayback() {
        val queue = queueEngine.state.value
        val current = playbackTrackAfterQueueSync(_state.value.currentTrack, queue.currentTrack) ?: return
        if (current.streamUrl.isBlank()) {
            pendingSeekMs = queue.positionMs
            startResolve(current)
        } else {
            player.play(current, _state.value.isVideoMode, startPositionMs = resumePositionFor(current))
            _state.update { it.copy(isPlaying = true) }
            if (current.source.equals("Offline", ignoreCase = true) &&
                _state.value.sponsorBlockEnabled &&
                offlineSponsorPlayback != playbackGeneration.current() to current.streamUrl
            ) {
                fetchSponsorSegments(current)
            }
        }
    }
    fun pause() {
        pendingResumeJob?.cancel()
        pendingResumeJob = null
        player.pause()
    }

    fun togglePlay() {
        if (routeJamAction(JamAction.SetPlayWhenReady(!_state.value.isPlaying))) return
        togglePlayLocal()
    }

    private fun togglePlayLocal() {
        if (pendingResumeJob?.isActive == true) {
            pause()
            return
        }
        val current = _state.value.currentTrack ?: return
        if (current.streamUrl.isBlank()) {
            play()
            return
        }
        if (current.isLiveRadio()) {
            val snapshot = _state.value
            if (snapshot.isResolving && streamRecoveryJob?.isActive == true) {
                streamRecoveryJob?.cancel()
                liveRadio.stopLiveRadioRecovery()
                return
            }
            val station = snapshot.liveRadioStation
            if (!snapshot.isPlaying && station != null && (snapshot.playerError != null || !player.hasMediaItem)) {
                playLiveRadio(station)
                return
            }
        }
        if (_state.value.isPlaying) {
            pause()
            if (!current.isLiveRadio()) saveLastPlaybackAsync(current, player.positionMs)
            _state.update { it.copy(isPlaying = false) }
        } else {
            play()
        }
        updateWidget()
        if (_state.value.isPlaying) {
            _state.value.currentTrack?.let(::commitDeferredPlaybackStartSideEffectsIfNeeded)
        }
    }

    fun closePlayer() {
        pendingResumeJob?.cancel()
        pendingResumeJob = null
        leaveLiveRadioQueue()
        loopCurrentQueueOnCompletion = false
        streamTransitionId++
        playbackGeneration.begin("")
        playJob?.cancel()
        modeSwitchJob?.cancel()
        streamRecoveryJob?.cancel()
        alternateModePrefetchJob?.cancel()
        youtubeEngagementJob?.cancel()
        youtubeDislikeJob?.cancel()
        youtubeComments.cancelRequests()
        youtubeEngagementGeneration.incrementAndGet()
        prefetchJob?.cancel()
        motionArtwork.cancelResolution()
        lyricsController.cancelRequests()
        sponsorJob?.cancel()
        radio.clearRadioJob()
        PlaybackService.cancelSleepTimer()
        sponsorSegments = emptyList()
        sponsorSkipTracker.reset()
        cancelBackgroundWarmups(cancelList = true)
        pendingSeekMs = 0L
        queueIndex = -1
        flushListenSession()
        player.stop()
        queueEngine.clear()
        val leavingPlayer = _state.value.selectedTab == LevyraTab.Player
        _state.update {
            it.copy(
                selectedTab = if (it.selectedTab == LevyraTab.Player) LevyraTab.Home else it.selectedTab,
                currentTrack = null,
                liveRadioStation = null,
                liveRadioNowPlaying = "",
                liveRadioReconnectAttempt = 0,
                youtubeEngagement = YoutubeEngagementState(),
                queue = emptyList(),
                queueCurrentIndex = -1,
                queueUndoAvailable = false,
                queueHistoryCount = 0,
                radioEnabled = false,
                sleepTimerMinutes = 0,
                sleepTimerEndOfTrack = false,
                sleepTimerDeadlineElapsedRealtimeMs = 0L,
                sleepTimerTotalMs = 0L,
                showSleepTimer = false,
                isPlaying = false,
                pendingVideoMode = null,
                isResolving = false,
                positionMs = 0L,
                bufferedPositionMs = 0L,
                durationMs = 0L,
                motionArtwork = null,
                motionArtworkLoading = false,
                showQueue = false,
                showLyrics = false,
                lyrics = emptyList(),
                lyricsSections = emptyList(),
                lyricsLoading = false,
                lyricsSynced = false,
                lyricsProvider = "",
                lyricsTranslationState = LyricsTranslationState.DISABLED,
                activeLyric = null
            )
        }
        if (leavingPlayer) {
            restorePlayerReturnDetail()
        } else {
            playerReturnDetail = null
        }
        lastPlaybackSaveJob?.cancel()
        lastPlaybackSaveJob = viewModelScope.launch(Dispatchers.IO) {
            preferences.clearLastPlayback()
            queueEngine.flush()
        }
        updateWidget()
    }

    fun exitApplication(onReady: (terminateProcess: Boolean) -> Unit) {
        if (exitingApplication) return
        exitingApplication = true
        playJob?.cancel()
        modeSwitchJob?.cancel()
        streamRecoveryJob?.cancel()
        radio.cancelRadioJob()
        resumeShortcutJob?.cancel()
        pause()
        val current = _state.value.currentTrack
        val positionMs = playbackPositionForExit(
            playerPositionMs = current?.let(player::positionForTrack),
            pendingSeekMs = pendingSeekMs,
            selectedPositionMs = queueEngine.state.value.positionMs,
            isResolving = _state.value.isResolving
        )
        musicRecognition.cancelRecognizer()
        jamSession.close()
        relaySession.shutdown()
        viewModelScope.launch {
            lastPlaybackSaveJob?.join()
            liveRadio.awaitPlaybackSave()
            withContext(Dispatchers.IO) {
                if (current?.isLiveRadio() != true) {
                    preferences.saveLastPlayback(current, positionMs)
                    queueEngine.updatePosition(positionMs)
                }
                queueEngine.flush()
                preferences.flush()
            }
            PlaybackService.stopForAppExit()
            val terminateProcess = withContext(Dispatchers.IO) {
                runCatchingPreservingCancellation {
                    val work = WorkManager.getInstance(getApplication<Application>())
                        .getWorkInfosByTag("levyra_offline_export")
                        .get(5L, java.util.concurrent.TimeUnit.SECONDS)
                    canTerminateProcessForExit(work.map { it.state })
                }.getOrDefault(false)
            }
            onReady(terminateProcess)
        }
    }

    fun next() {
        if (routeJamAction(JamAction.Next)) return
        nextLocal()
    }

    private fun nextLocal() {
        if (_state.value.currentTrack?.isLiveRadio() == true) {
            skipLiveRadioStation(forward = true)
            return
        }
        val nextTrack = nextPlayableQueueTrack(respectRepeatOne = false)
        if (nextTrack != null) {
            startResolve(nextTrack)
            return
        }
        if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() && queueEngine.state.value.radioEnabled) radio.ensureRadioTail(force = true, playWhenReady = true)
    }

    fun previous() {
        if (routeJamAction(JamAction.Previous)) return
        previousLocal()
    }

    private fun previousLocal() {
        if (_state.value.currentTrack?.isLiveRadio() == true) {
            skipLiveRadioStation(forward = false)
            return
        }
        if (player.positionMs > 5_000L) {
            player.seekTo(0L)
            queueEngine.updatePosition(0L)
            _state.update { it.copy(positionMs = 0L) }
            return
        }
        previousPlayableQueueTrack()?.let(::startResolve)
    }

    private fun skipLiveRadioStation(forward: Boolean) {
        val currentId = _state.value.currentTrack?.takeIf { it.isLiveRadio() }?.id ?: return
        val wasPlaying = _state.value.isPlaying
        liveRadioSkipJob?.cancel()
        liveRadioSkipJob = viewModelScope.launch {
            val station = runCatchingPreservingCancellation { liveRadio.adjacentFavoriteStation(currentId, forward) }
                .onFailure { Timber.w("Live radio station skip failed: %s", it.javaClass.simpleName) }
                .getOrNull() ?: return@launch
            val latest = _state.value
            if (latest.currentTrack?.id != currentId || latest.isPlaying != wasPlaying) return@launch
            playLiveRadio(station)
        }
    }

    fun seekTo(progress: Float) {
        if (_state.value.currentTrack?.isLiveRadio() == true) return
        val duration = _state.value.durationMs.coerceAtLeast(1L)
        val target = (duration * progress.coerceIn(0f, 1f)).toLong()
        if (routeJamAction(JamAction.Seek(target))) return
        seekToPositionMs(target)
    }

    fun seekBy(deltaMs: Long) {
        if (deltaMs == 0L) return
        if (_state.value.currentTrack?.isLiveRadio() == true) return
        val currentPosition = player.positionMs.coerceAtLeast(0L)
        val duration = player.durationMs.takeIf { it > 0L } ?: _state.value.durationMs
        val unboundedTarget = (currentPosition + deltaMs).coerceAtLeast(0L)
        val target = if (duration > 0L) unboundedTarget.coerceAtMost(duration) else unboundedTarget
        if (routeJamAction(JamAction.Seek(target))) return
        seekToPositionMs(target)
    }

    private fun searchMood(mood: Mood) {
        val query = moodEngine.tagQueryFor(mood, _state.value.languageCode)
        _state.update { it.copy(query = query) }
        searchNow(query)
    }

    private fun saveLastPlaybackAsync(track: Track?, positionMs: Long) {
        if (track?.isLiveRadio() == true) return
        if (lastPlaybackSaveJob?.isActive == true) return
        val stableTrack = track?.copy(streamUrl = "", videoStreamUrl = "")
        lastPlaybackSaveJob = viewModelScope.launch(Dispatchers.IO) {
            preferences.saveLastPlayback(stableTrack, positionMs)
        }
    }

    private fun savePodcastProgressAsync(track: Track, positionMs: Long, durationMs: Long) {
        if (podcastProgressSaveJob?.isActive == true) return
        val row = com.luc4n3x.levyra.data.local.PodcastEpisodeProgressEntity(
            episodeId = track.id,
            payload = TrackPayloadCodec.encode(track.stablePodcastEpisode()),
            positionMs = positionMs,
            durationMs = durationMs,
            completed = com.luc4n3x.levyra.data.local.podcastEpisodeCompleted(positionMs, durationMs),
            updatedAt = System.currentTimeMillis()
        )
        podcastProgressSaveJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val dao = database.podcastLibraryDao()
                dao.saveProgress(row)
                dao.trimHistory()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Podcast progress save failed")
            }
        }
    }

    fun livePlaybackPositionMs(): Long =
        if (!player.isPlaying && player.positionMs == 0L && pendingSeekMs > 0L) {
            pendingSeekMs
        } else {
            player.positionMs
        }

    private fun startTicker() {
        viewModelScope.launch {
            var lastBackgroundUiUpdateMs = 0L
            var lastQueueUpdateMs = 0L
            var lastPlaybackSaveMs = 0L
            var nextUiTickMs = 0L
            while (isActive && !exitingApplication) {
                val snapshot = _state.value
                val current = snapshot.currentTrack
                val sponsorMediaKey = current?.id
                val checkSponsorSegments =
                    snapshot.sponsorBlockEnabled &&
                    sponsorSegments.isNotEmpty() &&
                    player.isPlaying
                if (checkSponsorSegments && sponsorMediaKey != null) {
                    sponsorSkipTracker
                        .planSkip(sponsorMediaKey, player.positionMs, sponsorSegments)
                        ?.let(player::seekTo)
                }

                val fastAmbientLyrics = snapshot.showAmbient && player.isPlaying
                val nowElapsed = android.os.SystemClock.elapsedRealtime()
                if (nowElapsed < nextUiTickMs) {
                    if (fastAmbientLyrics) {
                        val active = lyricsEngine.currentLine(livePlaybackPositionMs(), snapshot.lyrics)
                        if (snapshot.activeLyric != active) {
                            _state.update { it.copy(activeLyric = active) }
                        }
                    }
                    delay(minOf(50L, nextUiTickMs - nowElapsed))
                    continue
                }
                nextUiTickMs = nowElapsed + 500L
                val duration = current?.let { effectiveDuration(it) } ?: player.durationMs
                if (listeningSession.listenSessionTrack != null && player.isPlaying && listeningSession.listenTickElapsedMs > 0L) {
                    val delta = nowElapsed - listeningSession.listenTickElapsedMs
                    if (delta in 1..2_000L) listeningSession.listenSessionAccumulatedMs += delta
                    maybeRecordSignificantListen(duration)
                    listeningSession.maybePersistListenSession()
                }
                listeningSession.listenTickElapsedMs = nowElapsed

                if (player.isRendering) playbackFailureGuard.onHealthyPlayback()
                val position = livePlaybackPositionMs()
                val buffered = (player.bufferedPositionMs / 1_000L) * 1_000L
                val clampedBuffered = buffered.coerceAtLeast(position)
                val active = if (snapshot.showAmbient) {
                    lyricsEngine.currentLine(position, snapshot.lyrics)
                } else {
                    snapshot.activeLyric
                }
                val playbackStateChanged = snapshot.isPlaying != player.isPlaying
                val valuesChanged = snapshot.positionMs != position ||
                    snapshot.bufferedPositionMs != clampedBuffered ||
                    snapshot.durationMs != duration ||
                    playbackStateChanged ||
                    snapshot.activeLyric != active
                val shouldPublishUi = valuesChanged && (
                    snapshot.selectedTab == LevyraTab.Player ||
                        snapshot.showLyrics ||
                        snapshot.showAmbient ||
                        nowElapsed - lastBackgroundUiUpdateMs >= 1_000L ||
                        playbackStateChanged ||
                        snapshot.durationMs != duration
                    )
                if (shouldPublishUi) {
                    _state.update {
                        it.copy(
                            positionMs = position,
                            bufferedPositionMs = clampedBuffered,
                            durationMs = duration,
                            isPlaying = player.isPlaying,
                            activeLyric = active
                        )
                    }
                    lastBackgroundUiUpdateMs = nowElapsed
                }

                if (current != null && nowElapsed - lastQueueUpdateMs >= 1_000L) {
                    queueEngine.updatePosition(position)
                    lastQueueUpdateMs = nowElapsed
                }
                if (current != null && player.isPlaying && nowElapsed - lastPlaybackSaveMs >= 4_000L) {
                    saveLastPlaybackAsync(current, position)
                    if (current.isPodcastEpisode()) savePodcastProgressAsync(current, position, duration)
                    lastPlaybackSaveMs = nowElapsed
                }
                if (playbackStateChanged) {
                    updateWidget()
                }
                delay(if (checkSponsorSegments || fastAmbientLyrics) 50L else 500L)
            }
        }
    }


    private suspend fun resolveForPlayback(track: Track): Track {
        if (track.isPersonalCollectionTrack()) return resolver.resolve(track)
        if (isYoutubeShortTrack(track)) return resolvePlayableTrack(track)
        if (com.luc4n3x.levyra.data.needsCatalogYoutubeIdentity(track)) return resolvePlayableTrack(track)
        val errors = mutableListOf<String>()
        try {
            return preserveEditorialArtwork(track, resolvePlayableTrack(track))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            error.message?.takeIf(String::isNotBlank)?.let(errors::add)
        }
        val attemptedCandidates = mutableSetOf(track.id)
        for (genericOnly in listOf(false, true)) {
            if (genericOnly && _state.value.isVideoMode) break
            val candidates = searchPlayableCandidates(track, genericOnly)
            if (!genericOnly && candidates.isEmpty()) break
            for (candidate in candidates) {
                if (!attemptedCandidates.add(candidate.id)) continue
                tryPlayableCandidate(track, candidate, errors)?.let { return it }
            }
        }
        val reason = errors.firstOrNull() ?: "YouTube non ha fornito uno stream audio riproducibile per ${track.title}"
        throw IllegalStateException(reason)
    }

    private suspend fun tryPlayableCandidate(track: Track, candidate: Track, errors: MutableList<String>): Track? {
        val carried = LevyraPersonalOrbit.preferAlbumArtwork(candidate, track)
        val selected = if (_state.value.isVideoMode) {
            youtubePlayableTrack(carried, preferVideo = true) ?: youtubePlayableTrack(carried) ?: carried
        } else {
            youtubePlayableTrack(carried) ?: carried
        }
        return try {
            preserveEditorialArtwork(track, resolvePlayableTrack(selected))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            error.message
                ?.takeIf(String::isNotBlank)
                ?.let { errors += "${candidate.title} - ${candidate.artist}: $it" }
            resolver.invalidate(selected, _state.value.isVideoMode)
            null
        }
    }

    private suspend fun searchPlayableCandidates(track: Track, genericOnly: Boolean = false): List<Track> {
        val base = "${track.title} ${track.artist}".trim()
        val queries = if (_state.value.isVideoMode) {
            listOf("$base official music video", "$base official video", "$base music video", base)
        } else {
            listOf(base, "$base official audio", "$base official video", "$base visual video", "$base topic")
        }.map(String::trim).filter { it.length >= 2 }.distinct()
        val candidates = LinkedHashMap<String, Track>()
        for (query in queries) {
            val matches = if (_state.value.isVideoMode) {
                repository.searchMusicVideos(query, 8, _state.value.languageCode)
            } else if (genericOnly) {
                repository.search(query, 8, _state.value.languageCode)
            } else {
                repository.searchForPlayback(query, 8, _state.value.languageCode) { candidates ->
                    candidates.filter { isPlaybackCandidateCompatible(track, it) }
                }
            }
            matches.forEach { candidate ->
                if (candidate.id.isNotBlank() && !candidates.containsKey(candidate.id)) candidates[candidate.id] = candidate
            }
            if (candidates.size >= 10) break
        }
        return candidates.values
            .filter { isPlaybackCandidateCompatible(track, it) }
            .sortedByDescending { candidate ->
                if (_state.value.isVideoMode) {
                    videoPlaybackCandidateScore(track, candidate)
                } else {
                    playbackCandidateScore(track, candidate)
                }
            }
            .take(10)
    }

    private suspend fun resolvePlayableTrack(track: Track): Track {
        val resolved = providerRouter.resolve(track.copy(streamUrl = ""), _state.value.isVideoMode)
        if (resolved.id != track.id) {
            throw IllegalStateException("Resolver bloccato: il brano risolto non corrisponde al brano selezionato")
        }
        if (resolved.streamUrl.isBlank()) {
            throw IllegalStateException("YouTube non ha fornito uno stream audio riproducibile per ${track.title}")
        }
        return resolved
    }

    fun loadVideoSources() = videoController.loadVideoSources()

    fun loadAudioVersions() {
        _state.value.currentTrack?.takeIf(::offersAudioVersions)?.let(audioVersionController::load)
    }

    fun selectAudioVersion(videoId: String) {
        val track = _state.value.currentTrack ?: return
        if (_state.value.isVideoMode || !offersAudioVersions(track) || !audioVersionController.choose(track, videoId)) return
        preferredLocalAudio.forgetStreamFailure(track)
        PlaybackService.clearPreparedQueueNext()
        val startsSoon = _state.value.isResolving && playJob?.isActive == true && resolvingToPlay
        restartAt(track, livePlaybackPositionMs(), startsSoon || player.playWhenReady)
    }

    fun selectVideoSource(videoId: String) {
        val snapshot = _state.value
        val track = snapshot.currentTrack ?: return
        if (!snapshot.isVideoMode || snapshot.isResolving) return
        if (!YOUTUBE_PLAYABLE_VIDEO_ID.matches(videoId) || youtubeVideoId(track.videoUrl) == videoId) return
        val seed = videoController.videoSourceSeed(track)
        val key = videoController.videoSourceKey(seed)
        if (key != videoController.videoSourcesState.value.trackKey) return
        val candidate = videoController.verifiedVideoIdentityCache[key]?.ranked?.firstOrNull { videoCandidateId(it) == videoId } ?: return
        val sourceTrack = seed.withVerifiedVideoCandidate(candidate, PlaybackSourceIdentity.catalogVideoId(seed)) ?: return
        val transitionId = ++streamTransitionId
        streamRecoveryJob?.cancel()
        modeSwitchJob?.cancel()
        _state.update { it.copy(isResolving = true, playerError = null) }
        modeSwitchJob = viewModelScope.launch {
            try {
                val baseTrack = sourceTrack.withPreservedAudioIdentity(seed).forModeResolution()
                val resolved = preserveNativeSampleClip(seed, withContext(Dispatchers.IO) {
                    resolver.cached(baseTrack, true) ?: providerRouter.resolve(baseTrack, true)
                })
                if (!isActive || transitionId != streamTransitionId) return@launch
                videoController.videoSourceChoices.put(key, VideoSourceChoice(videoId, candidate.videoType))
                applySelectedVideoSource(resolved, key, videoId)
                refreshSponsorSegments(track, resolved)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                if (transitionId != streamTransitionId) return@launch
                _state.update {
                    it.copy(isResolving = false, isPlaying = player.isPlaying, playerError = cleanPlaybackError(error))
                }
            }
        }
    }

    private fun applySelectedVideoSource(resolved: Track, key: String, videoId: String) {
        val switchPositionMs = modeSwitchPositionMs(player.positionMs, resolved.durationMs)
        val shouldPlay = player.playWhenReady
        val currentIndex = queueEngine.state.value.currentIndex
        if (currentIndex >= 0) queueEngine.updateTrackAt(currentIndex, resolved)
        repository.replace(resolved)
        player.selectVideoSubtitle(null)
        player.replaceSource(
            track = resolved,
            positionMs = switchPositionMs,
            videoMode = true,
            playWhenReady = shouldPlay
        )
        queueEngine.updatePosition(switchPositionMs)
        _state.update {
            it.copy(
                currentTrack = resolved,
                isResolving = false,
                isPlaying = shouldPlay,
                positionMs = switchPositionMs,
                bufferedPositionMs = switchPositionMs,
                durationMs = resolved.durationMs.takeIf { duration -> duration > 0L } ?: it.durationMs,
                selectedVideoSubtitleId = null,
                playerError = null
            )
        }
        videoController.videoSourcesState.update { if (it.trackKey == key) it.copy(activeVideoId = videoId) else it }
        videoController.refreshVideoQualityState(resolved)
        prefetchAlternateMode(resolved, true)
        if (_state.value.selectedTab == LevyraTab.Player) refreshYoutubeEngagement(resolved)
        updateWidget()
    }

    private fun isLocalPlaybackTrack(track: Track): Boolean {
        val stream = track.withoutPreferredLocalStream().streamUrl.trim()
        return track.source.equals("Offline", ignoreCase = true) ||
            track.isPersonalCollectionTrack() ||
            stream.startsWith("content://", ignoreCase = true) ||
            stream.startsWith("file://", ignoreCase = true)
    }

    private fun effectiveDuration(track: Track): Long {
        return player.durationMs.takeIf { it > 0L } ?: track.durationMs
    }

    private fun calculateSmartScore(queue: List<Track>): Int {
        if (queue.isEmpty()) return 0
        val replay = queue.sumOf { it.replayScore } / queue.size
        val cache = queue.sumOf { it.cacheScore } / queue.size
        return ((replay * 0.68f) + (cache * 0.32f)).toInt().coerceIn(0, 100)
    }

    private fun instantAlbumRecommendations(state: LevyraUiState, limit: Int = 10): List<AlbumHit> {
        return instantAlbumRecommendationsFromTracks(
            primary = listOfNotNull(state.currentTrack) + state.recentListens + state.favorites + state.recentSearches,
            secondary = state.personalOrbitTracks + state.tracks + state.homeSections.flatMap { it.tracks } + state.charts,
            limit = limit,
            profile = state.smartProfile
        )
    }

    private fun instantAlbumRecommendationsFromTracks(
        primary: List<Track>,
        secondary: List<Track>,
        limit: Int,
        profile: SmartMusicProfile = _state.value.smartProfile
    ): List<AlbumHit> {
        fun candidates(source: List<Track>): List<Pair<Track, AlbumHit>> =
            mergeTracks(emptyList(), source).mapNotNull { track ->
                homeAlbumHitFromTrack(track)?.let { album -> track to album }
            }

        val primaryCandidates = candidates(primary)
        val albumCandidates = primaryCandidates + candidates(secondary)

        return albumCandidates
            .asSequence()
            .sortedWith(
                compareByDescending<Pair<Track, AlbumHit>> {
                    smartAlbumScore(it.second.title, it.second.artist, profile)
                }.thenByDescending { it.first.replayScore + it.first.cacheScore }
            )
            .distinctBy { albumRecommendationDeduplicationKey(it.second) }
            .map { it.second }
            .take(limit)
            .toList()
    }

    private fun mergeAlbums(primary: List<AlbumHit>, secondary: List<AlbumHit>): List<AlbumHit> {
        val map = LinkedHashMap<String, AlbumHit>()

        primary.forEach { album ->
            if (album.title.isBlank() || album.artist.isBlank() || album.thumbnailUrl.isBlank()) return@forEach
            map.putIfAbsent(albumRecommendationDeduplicationKey(album), album)
        }

        secondary.forEach { album ->
            if (album.title.isBlank() || album.artist.isBlank() || album.thumbnailUrl.isBlank()) return@forEach
            val key = albumRecommendationDeduplicationKey(album)
            val remote = map[key]
            if (remote == null) {
                map[key] = album
            } else {
                map[key] = remote.copy(
                    browseId = remote.browseId.ifBlank { album.browseId },
                    upc = remote.upc.ifBlank { album.upc }
                )
            }
        }
        return map.values.toList()
    }


    fun beginLastFmAuthorization(apiKey: String, sharedSecret: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val url = lastFmAuthorizationLock.withLock {
                lastFmScrobbling.saveApiCredentials(apiKey, sharedSecret)
                val url = lastFmScrobbling.requestToken()?.let(lastFmScrobbling::authorizationUrl)
                _state.update { it.copy(lastFmAuthorizationPending = url != null, lastFmAccount = null) }
                url
            }
            url?.let { _integrationAuthorizationUrls.emit(it) }
        }
    }

    fun completeLastFmAuthorization() {
        viewModelScope.launch(Dispatchers.IO) {
            lastFmAuthorizationLock.withLock {
                val authorizationProof = lastFmScrobbling.pendingToken() ?: return@withLock
                val account = lastFmScrobbling.completeAuthorization(authorizationProof)
                _state.update { it.copy(lastFmAuthorizationPending = account == null, lastFmAccount = account) }
            }
        }
    }

    fun clearLastFmAuthorization() {
        viewModelScope.launch(Dispatchers.IO) {
            lastFmAuthorizationLock.withLock {
                lastFmScrobbling.clear()
                scrobbling.forget(lastFmScrobbling.id)
                lastFmRefreshJob?.cancel()
                lastFmImportJob?.cancel()
                _lastFmPlaylists.value = LastFmPlaylistsState()
                _state.update { it.copy(lastFmAuthorizationPending = false, lastFmAccount = null) }
            }
        }
    }

    fun refreshLastFmPlaylists() {
        lastFmRefreshJob?.cancel()
        _lastFmPlaylists.update { it.copy(loading = true) }
        lastFmRefreshJob = viewModelScope.launch {
            val user = withContext(Dispatchers.IO) { lastFmScrobbling.resolvedAccountName() }
            if (user == null) {
                if (withContext(Dispatchers.IO) { lastFmScrobbling.isConfigured() }) {
                    _lastFmPlaylists.update { it.copy(loading = false) }
                } else {
                    lastFmImportJob?.cancel()
                    _lastFmPlaylists.value = LastFmPlaylistsState()
                    _state.update { it.copy(lastFmAccount = null) }
                }
                return@launch
            }
            _state.update { if (it.lastFmAccount.isNullOrBlank()) it.copy(lastFmAccount = user) else it }
            val (site, charts) = coroutineScope {
                val site = async {
                    runCatchingPreservingCancellation { lastFmSitePlaylists.playlists(user) }
                        .onFailure { Timber.w(it, "lastfm site playlists failed") }
                        .getOrNull()
                }
                val charts = async(Dispatchers.IO) {
                    runCatchingPreservingCancellation { lastFmScrobbling.chartPlaylists(user) }
                        .onFailure { Timber.w(it, "lastfm chart playlists failed") }
                        .getOrNull()
                }
                site.await() to charts.await()
            }
            _lastFmPlaylists.update { current ->
                val (previousSite, previousCharts) = current.playlists.partition { it.kind == com.luc4n3x.levyra.feature.scrobbling.LastFmPlaylistKind.Site }
                current.copy(loading = false, playlists = (site ?: previousSite) + (charts ?: previousCharts))
            }
            if (!withContext(Dispatchers.IO) { lastFmScrobbling.isConfigured() }) {
                lastFmImportJob?.cancel()
                _lastFmPlaylists.value = LastFmPlaylistsState()
                _state.update { it.copy(lastFmAccount = null) }
            }
        }
    }

    fun importLastFmPlaylist(playlist: com.luc4n3x.levyra.feature.scrobbling.LastFmPlaylist, title: String) {
        if (_lastFmPlaylists.value.importingId != null) return
        _lastFmPlaylists.update { it.copy(importingId = playlist.id) }
        lastFmImportJob = viewModelScope.launch {
            try {
                val tracks = playlist.tracks.ifEmpty {
                    val user = withContext(Dispatchers.IO) { lastFmScrobbling.resolvedAccountName() }
                    user?.let {
                        runCatchingPreservingCancellation { lastFmSitePlaylists.tracks(it, playlist.id) }
                            .onFailure { error -> Timber.w(error, "lastfm playlist tracks failed") }
                            .getOrNull()
                    }.orEmpty()
                }
                if (tracks.isEmpty()) {
                    val copy = com.luc4n3x.levyra.ui.i18n.lastFmCopy(_state.value.languageCode)
                    _state.update { it.copy(offlineExportMessage = copy.nothingToImport) }
                    return@launch
                }
                if (!withContext(Dispatchers.IO) { lastFmScrobbling.isConfigured() }) return@launch
                playlistImport.loadFile(com.luc4n3x.levyra.feature.scrobbling.ListenBrainzJson.xspf(title, tracks), "lastfm.xspf")
            } finally {
                _lastFmPlaylists.update { if (it.importingId == playlist.id) it.copy(importingId = null) else it }
            }
        }
    }

    fun saveListenBrainzToken(token: String) {
        viewModelScope.launch(Dispatchers.IO) {
            listenBrainzRefreshJob?.cancel()
            _listenBrainzPlaylists.value = ListenBrainzPlaylistsState()
            val saved = listenBrainzScrobbling.saveToken(token)
            _state.update { it.copy(listenBrainzConfigured = saved) }
            if (saved) scrobbling.resumePending()
        }
    }

    fun clearListenBrainzToken() {
        viewModelScope.launch(Dispatchers.IO) {
            listenBrainzScrobbling.clear()
            scrobbling.forget(listenBrainzScrobbling.id)
            listenBrainzRefreshJob?.cancel()
            _listenBrainzPlaylists.value = ListenBrainzPlaylistsState()
            _state.update { it.copy(listenBrainzConfigured = false) }
        }
    }

    fun refreshListenBrainzPlaylists() {
        listenBrainzRefreshJob?.cancel()
        _listenBrainzPlaylists.update { it.copy(loading = true) }
        listenBrainzRefreshJob = viewModelScope.launch {
            val account = withContext(Dispatchers.IO) { listenBrainzScrobbling.token() }
            val playlists = runCatchingPreservingCancellation { listenBrainzLibrary.playlists() }
                .onFailure { Timber.w(it, "listenbrainz playlists failed") }
                .getOrNull()
            val current = withContext(Dispatchers.IO) { listenBrainzScrobbling.token() }
            _listenBrainzPlaylists.update {
                if (current != account) it.copy(loading = false, playlists = emptyList())
                else it.copy(loading = false, playlists = playlists ?: it.playlists)
            }
        }
    }

    fun importListenBrainzPlaylist(playlist: com.luc4n3x.levyra.feature.scrobbling.ListenBrainzPlaylist, title: String) {
        if (_listenBrainzPlaylists.value.importingId != null) return
        _listenBrainzPlaylists.update { it.copy(importingId = playlist.id) }
        viewModelScope.launch {
            val tracks = runCatchingPreservingCancellation { listenBrainzLibrary.tracks(playlist) }
                .onFailure { Timber.w(it, "listenbrainz playlist tracks failed") }
                .getOrNull()
                .orEmpty()
            _listenBrainzPlaylists.update { it.copy(importingId = null) }
            if (tracks.isEmpty()) {
                val copy = com.luc4n3x.levyra.ui.i18n.listenBrainzCopy(_state.value.languageCode)
                _state.update { it.copy(offlineExportMessage = copy.nothingToImport) }
                return@launch
            }
            playlistImport.loadFile(com.luc4n3x.levyra.feature.scrobbling.ListenBrainzJson.xspf(title, tracks), "listenbrainz.xspf")
        }
    }

    fun saveAudDToken(token: String) {
        viewModelScope.launch(Dispatchers.IO) {
            LevyraRecognitionCenter.configureAudD(levyraContext, token)
            musicRecognition.resetCollector()
            _state.update { it.copy(audDConfigured = LevyraRecognitionCenter.isFallbackConfigured) }
        }
    }

    fun clearAudDToken() {
        viewModelScope.launch(Dispatchers.IO) {
            LevyraRecognitionCenter.clearAudD(levyraContext)
            musicRecognition.resetCollector()
            _state.update { it.copy(audDConfigured = false) }
        }
    }

    private fun flushListenSession() = listeningSession.flushListenSession()

    private fun refreshListeningPulse(force: Boolean = false) {
        if (listeningPulseRefreshJob?.isActive == true) return
        val now = android.os.SystemClock.elapsedRealtime()
        val waitMs = if (force) 0L else (PULSE_REFRESH_THROTTLE_MS - (now - lastListeningPulseRefreshMs)).coerceAtLeast(0L)
        listeningPulseRefreshJob = viewModelScope.launch(Dispatchers.IO) {
            if (waitMs > 0L) delay(waitMs)
            val events = listeningPulseStore.eventsWindow()
            val recent = listeningPulseStore.recentTracks()
            val mostPlayed = listeningPulseStore.mostPlayedTracks()
            val pulse = listeningPulseEngine.build(events)
            listeningRecapRepository.invalidateCache()
            if (_state.value.showListeningRecap) {
                refreshListeningRecap(force = true)
            }
            lastListeningPulseRefreshMs = android.os.SystemClock.elapsedRealtime()
            val signalSnapshot = _state.value
            val signals = com.luc4n3x.levyra.domain.ListeningSignalEngine.build(
                events = events,
                favorites = signalSnapshot.favorites,
                playlistTracks = signalSnapshot.playlists.flatMap { it.tracks },
                followedArtists = signalSnapshot.followedArtists.map { it.name }
            )
            ensureActive()
            personalOrbit.listeningSignals = signals
            personalOrbit.reloadPool()
            withContext(Dispatchers.Main) { refreshSmartOrbit() }
            _state.update { current ->
                val updated = current.copy(
                    listeningPulse = pulse,
                    recentListens = recent,
                    mostPlayedTracks = mostPlayed,
                    personalOrbitTracks = personalOrbit.rankSmartOrbit(current.personalOrbitTracks, current.recommendationFeedback)
                )
                val localAlbums = instantAlbumRecommendations(updated, HOME_ALBUM_RECOMMENDATION_LIMIT)
                val rankedAlbums = rankAlbumRecommendations(
                    remote = current.homeAlbums,
                    instant = localAlbums,
                    state = updated,
                    limit = HOME_ALBUM_RECOMMENDATION_LIMIT
                )
                val hasPersonalSignals = albumRecommendationSeeds(updated).any { it.artist.isNotBlank() || it.album.isNotBlank() }
                updated.copy(
                    homeAlbums = when {
                        rankedAlbums.isNotEmpty() -> rankedAlbums
                        hasPersonalSignals -> emptyList()
                        else -> current.homeAlbums
                    }
                )
            }
        }
    }

    private fun recordSmartPlayback(track: Track) {
        recordSmartProfile { smartMusicProfileStore.recordPlayback(track.copy(streamUrl = "", videoStreamUrl = "")) }
    }

    private fun recordSmartCompletion(track: Track) {
        recordSmartProfile { smartMusicProfileStore.recordCompletion(track.copy(streamUrl = "", videoStreamUrl = "")) }
    }

    private fun recordSmartFavorite(track: Track, added: Boolean) {
        recordSmartProfile { smartMusicProfileStore.recordFavorite(track.copy(streamUrl = "", videoStreamUrl = ""), added) }
    }

    private fun recordSmartDownload(track: Track) {
        recordSmartProfile { smartMusicProfileStore.recordDownload(track.copy(streamUrl = "", videoStreamUrl = "")) }
    }

    private fun recordSmartAlbumOpen(album: AlbumHit) {
        recordSmartProfile { smartMusicProfileStore.recordAlbumOpen(album) }
    }

    private fun recordSmartProfile(block: () -> SmartMusicProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = runCatching { block() }.getOrNull() ?: return@launch
            _state.update { current ->
                val personalizedState = current.copy(smartProfile = profile)
                val localAlbums = instantAlbumRecommendations(personalizedState, HOME_ALBUM_RECOMMENDATION_LIMIT)
                val boostedAlbums = rankAlbumRecommendations(
                    remote = current.homeAlbums,
                    instant = localAlbums,
                    state = personalizedState,
                    limit = HOME_ALBUM_RECOMMENDATION_LIMIT
                )
                val hasPersonalSignals = albumRecommendationSeeds(personalizedState).any { it.artist.isNotBlank() || it.album.isNotBlank() }
                current.copy(
                    smartProfile = profile,
                    homeAlbums = when {
                        boostedAlbums.isNotEmpty() -> boostedAlbums
                        hasPersonalSignals -> emptyList()
                        else -> current.homeAlbums
                    }
                )
            }
        }
    }

    private fun smartAlbumScore(albumTitle: String, artistName: String, profile: SmartMusicProfile): Int {
        val album = albumRecommendationTextKey(albumTitle)
        val artist = albumRecommendationTextKey(artistName)
        val albumScore = profile.topAlbums.firstOrNull { seed ->
            val label = albumRecommendationTextKey(seed.label)
            album.isNotBlank() && label.contains(album) && (artist.isBlank() || label.contains(artist))
        }?.weight ?: 0
        val artistScore = profile.topArtists.firstOrNull { seed -> albumRecommendationTextKey(seed.label) == artist }?.weight ?: 0
        return albumScore * 3 + artistScore * 2
    }

    private fun mergeTracks(old: List<Track>, incoming: List<Track>): List<Track> {
        val map = LinkedHashMap<String, Track>()
        old.forEach { map[it.id] = it }
        incoming.forEach { map[it.id] = it }
        return map.values.toList()
    }

    private companion object {
        private const val RESUME_SHORTCUT_RESTORE_TIMEOUT_MS = 3_000L
        private const val CHART_CACHE_FRESH_MS = 60L * 60L * 1000L
        private const val CHART_PRIME_REGION_COUNT = 28
        private const val CHART_WARMUP_COMPACT_HEAP_MB = 192
        private const val CHART_ARTWORK_BATCH_SIZE = 10
        private const val CATALOG_ART_TRACK_LOOKUP_TIMEOUT_MS = 2_500L
        private const val AUDIO_VERSION_SEARCH_LIMIT = 20
        private const val HOME_ALBUM_SEED_LIMIT = 16
        private const val FRESH_APPLE_ARTWORK_LIMIT = 21
        const val PULSE_REFRESH_THROTTLE_MS = 5_000L
        val WIDGET_DEFAULT_ACCENT = 0xFF6EE7FF.toInt()
        const val MIX_LAB_PLAYLIST_TAG = "Mix Lab"
    }

    override fun onCleared() {
        if (VideoFrameDropMonitor.Shared.onSustainedFrameDrops === videoController.videoFrameDropHandler) {
            VideoFrameDropMonitor.Shared.onSustainedFrameDrops = null
        }
        LevyraWidgetBridge.clear()
        localLibrary.stopMediaStoreObserver()
        PlaybackService.isSectionLoopActive = false
        musicRecognition.release()
        networkTestJob?.cancel()
        jamSession.release()
        relaySession.shutdown()
        if (playlistImportEngineDelegate.isInitialized()) playlistImportEngine.detach(playlistImportHost)
        _state.value.currentTrack?.takeUnless { exitingApplication || it.isLiveRadio() }?.let {
            preferences.saveLastPlayback(it, player.positionMs)
        }
        playbackPreferences.flushPendingAudioSettings()
        listeningSession.flushListenSessionBlocking()
        playJob?.cancel()
        modeSwitchJob?.cancel()
        streamRecoveryJob?.cancel()
        alternateModePrefetchJob?.cancel()
        youtubeEngagementJob?.cancel()
        youtubeDislikeJob?.cancel()
        youtubeComments.cancelRequests()
        returnYoutubeDislikeRepository.close()
        youtubeCommentsRepository.close()
        chartsRepository.close()
        cancelBackgroundWarmups()
        officialMetadata.release()
        chartEnrichJob?.cancel()
        sleepTimerCollectorJob?.cancel()
        lyricsController.cancelRequests()
        sponsorJob?.cancel()
        artistProfiles.cancelRequests()
        radarJob?.cancel()
        radio.cancelRadioJob()
        if (!exitingApplication) queueEngine.updatePosition(player.positionMs)
        player.release()
        playlistLibrary.cancelReplacementSearch()
        homeFeed.homeFeedJob?.cancel()
        homeFeed.homeAlbumsJob?.cancel()
        homeFeed.homeArtistsJob?.cancel()
        homeFeed.homeResonanceJob?.cancel()
        homeFeed.homeResonanceCommentsJob?.cancel()
        chartsJob?.cancel()
        chartPrefetchJob?.cancel()
        chartMemoryWarmJob?.cancel()
        chartCatalogPrimeJob?.cancel()
        homeFeed.homeSnapshotJob?.cancel()
        samples.cancelFeed()
        videoSectionMetadata.close()
        motionArtwork.close()
        radio.cancelLevyraMix()
        listeningSession.cancelListeningDna()
        personalOrbit.listeningSignals = null
        _state.update {
            LevyraUiState(speedDialPins = it.speedDialPins, interfaceSettings = it.interfaceSettings)
        }
        super.onCleared()
    }


    fun setMixFamiliarity(value: Float) = radio.setMixFamiliarity(value)

    fun clearMixMessage() = radio.clearMixMessage()

    fun surpriseMe() {
        startLevyraMix(LevyraMixKind.SurpriseMe)
    }

    fun saveActiveMixAsPlaylist(name: String) {
        saveDiscoveryAsPlaylist(name, _state.value.queue)
    }

    fun startLevyraMix(
        kind: LevyraMixKind,
        seedTrack: Track? = null,
        seedQuery: String = "",
        label: String = ""
    ) {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) return
        radio.startLevyraMix(kind, seedTrack, seedQuery, label)
    }

    fun saveDiscoveryAsPlaylist(name: String, tracks: List<Track>) {
        val cleanName = name.trim()
        val snapshot = tracks.filter { it.title.isNotBlank() }.take(LevyraMixDefaults.MixSize)
        if (cleanName.isEmpty() || snapshot.isEmpty()) return
        viewModelScope.launch {
            try {
                playlistStore.createWithTracks(cleanName, snapshot)
                loadPlaylists()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Discovery playlist save failed")
            }
        }
    }

    fun playListeningDnaTrack(entry: PulseTrack) = listeningSession.playListeningDnaTrack(entry)

    fun openListeningRecap(period: ListeningRecapPeriod = _state.value.listeningRecapPeriod) =
        listeningSession.openListeningRecap(period)

    fun openListeningInsights() = listeningSession.openListeningInsights()

    fun closeListeningInsights() = listeningSession.closeListeningInsights()

    fun playListeningInsightsTrack(entry: ListeningInsightsTrack) = listeningSession.playListeningInsightsTrack(entry)

    fun closeListeningRecap() = listeningSession.closeListeningRecap()

    fun selectListeningRecapPeriod(period: ListeningRecapPeriod) = listeningSession.selectListeningRecapPeriod(period)

    fun refreshListeningRecap(period: ListeningRecapPeriod = _state.value.listeningRecapPeriod, force: Boolean = false) =
        listeningSession.refreshListeningRecap(period, force)

    fun playListeningRecapTrack(entry: TopTrackStat) = listeningSession.playListeningRecapTrack(entry)

    fun openYourSound() = listeningSession.openYourSound()

    fun closeYourSound() = listeningSession.closeYourSound()

    fun selectListeningDnaPeriod(period: ListeningDnaPeriod) = listeningSession.selectListeningDnaPeriod(period)
}


private const val MAX_UNAVAILABLE_LOCAL_SKIPS = 8
private const val COLLECTION_SKIP_WINDOW_MS = 60_000L
