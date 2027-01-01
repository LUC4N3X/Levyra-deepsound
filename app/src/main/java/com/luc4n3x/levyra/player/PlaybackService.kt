package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.data.hqaudio.RetiredAudioProviders

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.MediaRouter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Looper
import android.os.Bundle
import android.app.ActivityManager
import android.os.Debug
import android.os.Build
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.isTelevision
import com.luc4n3x.levyra.automix.plan.AutoMixPreferences
import com.luc4n3x.levyra.automix.plan.PlannerInput
import com.luc4n3x.levyra.automix.plan.TransitionPlan
import com.luc4n3x.levyra.automix.plan.TransitionPlanner
import com.luc4n3x.levyra.automix.plan.TransitionStyle
import com.luc4n3x.levyra.automix.analysis.TrackAnalysis
import com.luc4n3x.levyra.automix.render.MixRenderer
import com.luc4n3x.levyra.data.FavoritesStore
import com.luc4n3x.levyra.data.AudioVersionChoices
import com.luc4n3x.levyra.data.ExcludedArtistsStore
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.data.PlaybackContentFilterRepository
import com.luc4n3x.levyra.data.PlaybackResolver
import com.luc4n3x.levyra.data.RecommendationFeedbackStore
import com.luc4n3x.levyra.data.SPOTIFY_CLIP_ID_PREFIX
import com.luc4n3x.levyra.data.SpotifyClipCanvasRegistry
import com.luc4n3x.levyra.data.isSpotifySampleAudioUrl
import com.luc4n3x.levyra.data.locallibrary.PreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.isPreferredLocalSubstitute
import com.luc4n3x.levyra.data.locallibrary.isRejectedPreferredLocalStream
import com.luc4n3x.levyra.data.locallibrary.rejectPreferredLocalStream
import com.luc4n3x.levyra.data.locallibrary.withPreferredLocalStream
import com.luc4n3x.levyra.data.locallibrary.withoutPreferredLocalStream
import com.luc4n3x.levyra.data.withSpotifySampleAudio
import com.luc4n3x.levyra.data.collections.PersonalCollectionHttp
import com.luc4n3x.levyra.data.collections.PersonalCollectionNetworkPolicy
import com.luc4n3x.levyra.data.collections.personalCollectionIdOf
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.classifyPlaybackFailureReason
import com.luc4n3x.levyra.data.isTerminalPlaybackFailure
import com.luc4n3x.levyra.data.playbackRecoveryPlanFor
import com.luc4n3x.levyra.data.YoutubeMusicRepository
import com.luc4n3x.levyra.diagnostics.CrashReporting
import com.luc4n3x.levyra.domain.ArtistExclusions
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.LevyraAutomationSettings
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.ReplayGainMetadata
import com.luc4n3x.levyra.domain.SmartAudioResolver
import com.luc4n3x.levyra.domain.SmartResumeCause
import com.luc4n3x.levyra.domain.SmartResumeMedia
import com.luc4n3x.levyra.domain.SmartResumeTracker
import com.luc4n3x.levyra.domain.ReplayGainMode
import com.luc4n3x.levyra.domain.selectReplayGain
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.GentleWakeCurve
import com.luc4n3x.levyra.domain.GentleWakeRuntimeState
import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.domain.MorningResumeSnapshot
import com.luc4n3x.levyra.domain.MotionControlSettings
import com.luc4n3x.levyra.domain.PlaybackPriorityCoordinator
import com.luc4n3x.levyra.domain.PlaybackSleepTimerMode
import com.luc4n3x.levyra.domain.SleepWithMusicSettings
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.automix.AutoMixAnalysisRepository
import com.luc4n3x.levyra.player.automix.AutoMixAudioProcessor
import com.luc4n3x.levyra.player.automix.AutoMixDeckInfo
import com.luc4n3x.levyra.player.automix.AutoMixFallbackReason
import com.luc4n3x.levyra.player.automix.AutoMixLiveState
import com.luc4n3x.levyra.player.automix.AutoMixMonitor
import com.luc4n3x.levyra.player.automix.AutoMixNeural
import com.luc4n3x.levyra.player.automix.AutoMixPcmDecoder
import com.luc4n3x.levyra.player.automix.AutoMixPhase
import com.luc4n3x.levyra.player.automix.AutoMixRegionLoader
import com.luc4n3x.levyra.player.automix.AutoMixRenderSession
import com.luc4n3x.levyra.player.automix.AutoMixRenderStatus
import java.time.LocalDate
import java.time.ZonedDateTime
import com.luc4n3x.levyra.feature.floatingplayer.FloatingPlayerController
import com.luc4n3x.levyra.feature.radio.LIVE_RADIO_SOURCE
import com.luc4n3x.levyra.feature.radio.LIVE_RADIO_RETRY_DELAYS_MS
import com.luc4n3x.levyra.feature.radio.LiveRadioArtworkResolver
import com.luc4n3x.levyra.feature.radio.LiveRadioPlaylistDataSource
import com.luc4n3x.levyra.feature.radio.LiveRadioStreamMetadata
import com.luc4n3x.levyra.feature.systemintegration.OPLUS_LYRIC_INFO_KEY
import com.luc4n3x.levyra.feature.systemintegration.OPlusLyricsPayloadContext
import com.luc4n3x.levyra.feature.systemintegration.buildOPlusLyricsPayload
import com.luc4n3x.levyra.feature.systemintegration.detectLevyraRomMediaCapabilities
import com.luc4n3x.levyra.feature.systemintegration.LevyraDeviceIntegrationCenter
import com.luc4n3x.levyra.feature.systemintegration.LevyraDeviceProfiles
import com.luc4n3x.levyra.feature.systemintegration.levyraIslandAdapters
import com.luc4n3x.levyra.feature.systemintegration.levyraIslandPlayerState
import com.luc4n3x.levyra.feature.radio.RadioUrlPolicy
import com.luc4n3x.levyra.feature.radio.cachedLiveRadioArtworkFile
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.feature.radio.liveRadioHlsManifestUrl
import com.luc4n3x.levyra.feature.radio.liveRadioNowPlaying
import com.luc4n3x.levyra.feature.radio.liveRadioSongLookupTrack
import com.luc4n3x.levyra.feature.radio.liveRadioSessionSubtitle
import com.luc4n3x.levyra.feature.radio.liveRadioSongTitleAndArtist
import com.luc4n3x.levyra.feature.radio.liveRadioStreamMetadata
import com.luc4n3x.levyra.feature.radio.nextLiveRadioStreamMetadata
import com.luc4n3x.levyra.feature.radio.resolveLiveRadioSongArtwork
import com.luc4n3x.levyra.feature.cast.RemotePlaybackBackendProvider
import com.luc4n3x.levyra.feature.cast.RemotePlaybackState
import com.luc4n3x.levyra.feature.cast.CastHandoffConverter
import com.luc4n3x.levyra.feature.cast.LocalPlaybackSnapshot
import com.luc4n3x.levyra.feature.audio.LevyraAudioOutputRepository
import com.luc4n3x.levyra.feature.audio.LevyraAudioOutputRoute
import com.luc4n3x.levyra.feature.audio.smartAudioDeviceKey
import com.luc4n3x.levyra.feature.audio.LevyraAudioRouteSelectionState
import com.luc4n3x.levyra.feature.audio.findLevyraAudioOutputDevice
import com.luc4n3x.levyra.feature.audio.queryLevyraAudioOutputState
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import com.luc4n3x.levyra.player.queue.withRestoredSkipSelection
import com.luc4n3x.levyra.player.queue.manualSkipWrappedToOrigin
import com.luc4n3x.levyra.data.hqaudio.HighQualityProviderHttpClient
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamSpec
import com.luc4n3x.levyra.player.jumo.JumoDataSource
import com.luc4n3x.levyra.player.sabr.SabrDataSource
import com.luc4n3x.levyra.player.sabr.SabrStreamSpec
import com.luc4n3x.levyra.runtime.RuntimeHooks
import com.luc4n3x.levyra.runtime.RuntimeSignal
import com.luc4n3x.levyra.player.enhanced.EnhancedAudioMetrics
import com.luc4n3x.levyra.player.puredirect.PureDirectController
import com.luc4n3x.levyra.player.puredirect.PureDirectPcmRoute
import com.luc4n3x.levyra.player.puredirect.PureDirectSink
import com.luc4n3x.levyra.player.puredirect.PureDirectState
import com.luc4n3x.levyra.player.puredirect.PureDirectUsbException
import com.luc4n3x.levyra.player.enhanced.EnhancedAudioProcessor
import com.luc4n3x.levyra.player.enhanced.EnhancedAudioSourceFormatListener
import com.luc4n3x.levyra.player.visualizer.SpectrumClockPublisher
import com.luc4n3x.levyra.ui.i18n.LevyraLiveRadioCatalog
import com.luc4n3x.levyra.ui.i18n.legalTermsRequired
import com.luc4n3x.levyra.widget.LevyraWidgetBridge
import com.luc4n3x.levyra.widget.LevyraWidgetCenter
import com.luc4n3x.levyra.widget.studio.WidgetStudioPlaybackSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.util.concurrent.TimeUnit
import java.io.IOException
import java.util.ArrayList

@UnstableApi
class PlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private lateinit var autoLibrary: AndroidAutoLibrary
    private lateinit var queueEngine: PersistentQueueEngine
    private lateinit var favoritesStore: FavoritesStore
    private lateinit var resolver: PlaybackResolver
    private lateinit var musicRepository: YoutubeMusicRepository
    private lateinit var sharedMediaSourceFactory: MediaSource.Factory
    private lateinit var stabilitySignals: PlaybackStabilitySignals
    private val adaptivePlaybackPolicy by lazy { AdaptivePlaybackPolicy(this) }
    private val playbackWarmup by lazy { PlaybackWarmup(this) }
    private var queueSkipJob: Job? = null
    private var appExitRequested = false
    private var servicePrefetchJob: Job? = null
    private var servicePrefetchTargetIdentity: String? = null
    private var servicePrefetchRequestToken = 0L
    @Volatile private var preparedQueueNext: PreparedQueueNext? = null
    private var serviceRecoveryJob: Job? = null
    private var serviceRecoveryRequest: PlaybackRecoveryRequest? = null
    private val playbackRecoveryGuard = PlaybackRecoveryGuard()
    private var stickyRestoreJob: Job? = null
    private var playbackWatchdogJob: Job? = null
    private var queueTransitionJob: Job? = null
    private var queueTransitionMonitorJob: Job? = null
    private var memoryGuardJob: Job? = null
    private var castHandoffJob: Job? = null
    private var memoryGuardHighSamples = 0
    private var lastMemoryRecycleElapsedMs = 0L
    private var transitionPlayer: ExoPlayer? = null
    private var transitionNormalization: NormalizationAudioProcessor? = null
    private var transitionHeadphoneProcessor: HeadphoneAudioProcessor? = null
    private var abandonedTransitionKey: String? = null
    private var currentAudioSettings = LevyraAudioSettings()
    private var requestedAudioSettings = LevyraAudioSettings()
    private var appliedSmartAudioDeviceKey: String? = null
    private var smartAudioRouteJob: Job? = null
    private var activeCustomBufferProfile: PlaybackBufferProfile? = null

    @Volatile
    private var aaudioOutputRequested = false
    private var primaryAudioSink: AudioSink? = null
    private var pureDirectSink: PureDirectSink? = null
    private var pureDirect: PureDirectController? = null
    private var currentAudioNormalization = false
    private val enhancedAudioProcessor = EnhancedAudioProcessor()
    private val normalizationProcessor = NormalizationAudioProcessor()
    private val autoMixProcessor = AutoMixAudioProcessor()
    private var autoMixRepository: AutoMixAnalysisRepository? = null
    private var autoMixRegionLoader: AutoMixRegionLoader? = null
    private val trackLoudnessMemory by lazy { TrackLoudnessMemory(this) }
    private val equalizerProcessor = LevyraEqualizerAudioProcessor()
    private val parametricEqualizerProcessor = LevyraParametricEqualizerAudioProcessor()
    private val spatialAudioProcessor = StereoSpatialAudioProcessor()
    private val headphoneAudioProcessor = HeadphoneAudioProcessor()
    private val nightListeningProcessor = NightListeningAudioProcessor()
    private val sleepTimbreProcessor = SleepTimbreAudioProcessor()
    private val adaptiveGainProcessor = AdaptiveGainAudioProcessor(meterOutput = true)
    private val limiterProcessor = TruePeakLimiterAudioProcessor()
    private val smartResumeTracker = SmartResumeTracker(SystemClock::elapsedRealtime)
    private val visualizerProcessor = VisualizerAudioProcessor()
    private var spectrumClockPublisher: SpectrumClockPublisher? = null
    private val pcm16OutputProcessor = Pcm16OutputAudioProcessor()
    private val audioOffloadController = AudioOffloadController()
    private lateinit var playbackWakeLock: PowerManager.WakeLock
    private lateinit var playbackStateStore: SharedPreferences
    private lateinit var audioManager: AudioManager
    private lateinit var mediaRouter: MediaRouter
    private var serviceRecoveryAttempts = 0
    private var serviceRecoveryExhausted = false
    private var watchdogPositionMs = C.TIME_UNSET
    private var watchdogAdvancedAtMs = 0L
    private val watchdogRecoveryAllowance = WatchdogRecoveryAllowance()
    private var lastPlaybackExpected: Boolean? = null
    private var lastPlaybackHeartbeatAtMs = 0L
    private var appliedPlayerWakeMode = C.WAKE_MODE_NETWORK

    private data class PreparedQueueNext(
        val sourceIdentity: String,
        val targetIdentity: String,
        val targetTrackId: String,
        val resolved: Track,
        val preparedAtElapsedMs: Long
    )

    private val platformMediaAudioAttributes by lazy {
        android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshAudioOutputProfile()
            refreshAudioRouteCenterState()
            if (addedDevices.any { it.isSink && isBluetoothOutputType(it.type) }) {
                resumeAfterRouteReconnect()
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            if (routedOutputIsBluetooth && removedDevices.any { it.isSink && isBluetoothOutputType(it.type) }) {
                lostRouteWasBluetooth = true
            }
            refreshAudioOutputProfile()
            refreshAudioRouteCenterState()
        }
    }

    private val mediaRouteCallback = object : MediaRouter.SimpleCallback() {
        override fun onRouteSelected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) {
            refreshAudioRouteCenterState()
        }

        override fun onRouteUnselected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) {
            refreshAudioRouteCenterState()
        }

        override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) {
            refreshAudioRouteCenterState()
        }
    }

    private val audioRouteVolumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val streamType = intent?.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
                ?: AudioManager.STREAM_MUSIC
            if (streamType == AudioManager.STREAM_MUSIC) refreshAudioRouteCenterState()
        }
    }

    private val deviceVolumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != VOLUME_CHANGED_ACTION) return
            if (intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1) != AudioManager.STREAM_MUSIC) return
            pausePlaybackIfMuted()
        }
    }

    companion object {
        private const val GENTLE_WAKE_RAMP_START_GRACE_MS = 10_000L
        private const val RUNNING_LOW_LEVEL = 10
        private const val RUNNING_CRITICAL_LEVEL = 15
        const val EXTRA_VIDEO_URL = "levyra.videoUrl"
        const val EXTRA_VIDEO_CACHE_KEY = "levyra.videoCacheKey"
        const val EXTRA_VIDEO_MIME_TYPE = "levyra.videoMimeType"
        const val EXTRA_VIDEO_MODE = "levyra.videoMode"
        const val EXTRA_LIVE_RADIO = "levyra.liveRadio"
        const val EXTRA_PERSONAL_COLLECTION = "levyra.personalCollection"
        const val EXTRA_STREAM_ONLY = "levyra.streamOnly"
        const val EXTRA_YOUTUBE_LOUDNESS_DB = "levyra.youtubeLoudnessDb"
        const val EXTRA_YOUTUBE_PERCEPTUAL_LOUDNESS_DB = "levyra.youtubePerceptualLoudnessDb"
        const val EXTRA_REPLAY_GAIN_TRACK_DB = "levyra.replayGain.trackDb"
        const val EXTRA_REPLAY_GAIN_ALBUM_DB = "levyra.replayGain.albumDb"
        const val EXTRA_REPLAY_GAIN_TRACK_PEAK = "levyra.replayGain.trackPeak"
        const val EXTRA_REPLAY_GAIN_ALBUM_PEAK = "levyra.replayGain.albumPeak"
        const val ACTION_GET_PLATFORM_TOKEN = "levyra.media.GET_PLATFORM_TOKEN"
        const val ACTION_SET_VIDEO_SUBTITLE = "levyra.media.SET_VIDEO_SUBTITLE"
        const val KEY_PLATFORM_TOKEN = "levyra.media.PLATFORM_TOKEN"
        const val KEY_VIDEO_SUBTITLE_ID = "levyra.media.VIDEO_SUBTITLE_ID"
        private const val PLAYBACK_STATE_PREFS = "levyra.playback.service.state"
        private const val KEY_PLAYBACK_EXPECTED = "playbackExpected"
        private const val KEY_PLAYBACK_HEARTBEAT_AT = "playbackHeartbeatAt"
        private const val PLAYBACK_HEARTBEAT_INTERVAL_MS = 30_000L
        private const val STICKY_RESTORE_MAX_AGE_MS = 12L * 60L * 60L * 1_000L
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val WATCHDOG_INTERVAL_MS = 5_000L
        private const val LIVE_RADIO_STALE_PAUSE_MS = 20_000L
        private const val WATCHDOG_STALL_TIMEOUT_MS = 15_000L
        private const val MAX_TRANSITION_LOOKAHEAD_MS = 20_000L
        private const val AUTOMIX_LOOKAHEAD_MS = 75_000L
        private const val AUTOMIX_DECISION_MS = 28_000L
        private val AUTOMIX_RUNNING_PHASES = setOf(AutoMixPhase.ANALYZING, AutoMixPhase.READY, AutoMixPhase.MIXING, AutoMixPhase.HANDOVER)
        private const val AUTOMIX_PREPARE_SECONDS = 8.0
        private const val AUTOMIX_REGION_SECONDS = 45.0
        private const val AUTOMIX_LOW_RAM_REGION_SECONDS = 30.0
        private const val AUTOMIX_REGION_MARGIN_SECONDS = 10.0
        private const val AUTOMIX_ALIGN_GRACE_SECONDS = 6.5
        private const val AUTOMIX_SECONDARY_LEAD_SECONDS = 4.0
        private const val AUTOMIX_POLL_MS = 100L
        private const val AUTOMIX_MIN_TRACK_MS = 60_000L
        private const val AUTOMIX_FALLBACK_CROSSFADE_SECONDS = 6
        private const val TRANSITION_PREPARE_TIMEOUT_MS = 8_000L
        private const val PREPARED_QUEUE_WAIT_MS = 2_000L
        private const val MANUAL_SKIP_RESOLVE_ATTEMPTS = 3
        private const val PREPARED_QUEUE_MAX_AGE_MS = 15L * 60L * 1_000L
        private const val SYSTEM_RADIO_START_FETCH = 30
        private const val SYSTEM_RADIO_START_TRACKS = 20
        private const val PREPARED_QUEUE_PRIME_BYTES = 384L * 1024L
        private const val PRIMARY_HANDOFF_WARN_MS = 5_000L
        private const val RECOVERY_CONNECTIVITY_WAIT_MS = 15_000L
        private const val RECOVERY_CONNECTIVITY_POLL_MS = 5_000L
        private const val PRIMARY_HANDOFF_FADE_MS = 80L
        private const val CROSSFADE_TICK_MS = 25L
        private const val INCOMING_AUDIBLE_TIMEOUT_MS = 1_500L
        private const val SEEK_TOLERANCE_MS = 1_500L
        private const val AUDIO_ROUTE_SELECTION_VERIFY_MS = 1_200L
        private const val AUDIO_ROUTE_FAILURE_FEEDBACK_MS = 4_000L
        private val ONLINE_RECOVERY_DELAYS_MS = longArrayOf(500L, 2_000L, 5_000L, 10_000L)
        private val LOCAL_RECOVERY_DELAYS_MS = longArrayOf(250L, 750L, 1_500L, 3_000L, 5_000L, 10_000L)

        private val _activePlayerFlow = MutableStateFlow<ExoPlayer?>(null)
        val activePlayerFlow: StateFlow<ExoPlayer?> = _activePlayerFlow.asStateFlow()

        private val _remotePlaybackStateFlow = MutableStateFlow(RemotePlaybackState())
        val remotePlaybackStateFlow: StateFlow<RemotePlaybackState> = _remotePlaybackStateFlow.asStateFlow()

        private val _sleepTimerStateFlow = MutableStateFlow<PlaybackSleepTimerState>(PlaybackSleepTimerState.Disabled)
        val sleepTimerStateFlow: StateFlow<PlaybackSleepTimerState> = _sleepTimerStateFlow.asStateFlow()

        private val _gentleWakeRuntimeStateFlow = MutableStateFlow(GentleWakeRuntimeState())
        val gentleWakeRuntimeStateFlow: StateFlow<GentleWakeRuntimeState> = _gentleWakeRuntimeStateFlow.asStateFlow()

        const val ACTION_START_GENTLE_WAKE_SERVICE = "com.luc4n3x.levyra.action.START_GENTLE_WAKE_SERVICE"

        private val _liveRadioMetadataFlow = MutableStateFlow(LiveRadioStreamMetadata())
        internal val liveRadioMetadataFlow: StateFlow<LiveRadioStreamMetadata> = _liveRadioMetadataFlow.asStateFlow()

        private val _liveRadioSongArtworkFlow = MutableStateFlow<Pair<String, String>?>(null)
        internal val liveRadioSongArtworkFlow: StateFlow<Pair<String, String>?> = _liveRadioSongArtworkFlow.asStateFlow()
        private val liveRadioSongArtworkEnabled = MutableStateFlow(true)

        internal fun setLiveRadioSongArtworkEnabled(enabled: Boolean) {
            liveRadioSongArtworkEnabled.value = enabled
        }

        private val _enhancedAudioMetricsFlow = MutableStateFlow(EnhancedAudioMetrics())
        val enhancedAudioMetricsFlow: StateFlow<EnhancedAudioMetrics> = _enhancedAudioMetricsFlow.asStateFlow()

        internal val nightListeningTelemetry: NightListeningTelemetry
            get() = activeService?.nightListeningProcessor?.let { processor ->
                NightListeningTelemetry(
                    processing = processor.processing,
                    gainReductionDb = processor.currentGainReductionDb,
                    inputLevelDb = processor.currentInputLevelDb
                )
            } ?: NightListeningTelemetry()

        internal val audioOffloadState: AudioOffloadState
            get() = activeService?.audioOffloadController?.state ?: AudioOffloadState()

        @Volatile
        var activePlayer: ExoPlayer? = null
            private set(value) {
                field = value
                _activePlayerFlow.value = value
            }

        fun startSleepTimer(minutes: Int): Boolean {
            val service = activeService ?: return false
            if (minutes <= 0) {
                service.sleepTimer.cancel()
                return true
            }
            val totalMs = minutes * 60_000L
            service.sleepTimer.startCountdown(totalMs, service.automationSettings.fadeMsFor(totalMs))
            return true
        }

        fun startSleepTimerEndOfTrack(): Boolean {
            val service = activeService ?: return false
            service.sleepTimer.startEndOfTrack()
            return true
        }

        fun cancelSleepTimer(): Boolean {
            val service = activeService ?: return false
            service.sleepTimer.cancel()
            return true
        }

        fun startSleepWithMusicTimer(minutes: Int, timbreSoftening: Boolean): Boolean {
            val service = activeService ?: return false
            if (!PlaybackPriorityCoordinator.canStartSleepFade(_gentleWakeRuntimeStateFlow.value.active)) {
                return false
            }
            if (minutes <= 0) {
                service.sleepTimer.cancel()
                return true
            }
            val totalMs = minutes * 60_000L
            service.sleepTimer.startSleepWithMusic(totalMs, timbreSoftening)
            return true
        }

        fun isGentleWakeRinging(): Boolean =
            _gentleWakeRuntimeStateFlow.value.active && !_gentleWakeRuntimeStateFlow.value.previewActive

        fun triggerGentleWakeAlarm(context: Context, settings: GentleWakeSettings) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, PlaybackService::class.java).apply {
                action = ACTION_START_GENTLE_WAKE_SERVICE
            }
            runCatching {
                androidx.core.content.ContextCompat.startForegroundService(appContext, intent)
            }.onFailure { error ->
                Timber.w(error, "GentleWake foreground service start failed")
                val service = activeService
                if (service != null) {
                    service.startGentleWakeInternal(settings, isPreview = false)
                } else {
                    runCatching { appContext.startService(intent) }
                        .onFailure { Timber.w(it, "GentleWake service start failed") }
                }
            }
        }

        fun startGentleWakePreview(settings: GentleWakeSettings): Boolean {
            val service = activeService ?: return false
            service.startGentleWakeInternal(settings, isPreview = true)
            return true
        }

        fun stopGentleWakePreview(): Boolean {
            val service = activeService ?: return false
            if (_gentleWakeRuntimeStateFlow.value.previewActive) {
                service.stopGentleWakeInternal(markDismissedForToday = false)
            }
            return true
        }

        fun snoozeGentleWakeAlarm(context: Context, customDelayMs: Long? = null) {
            val appContext = context.applicationContext
            val service = activeService
            if (service != null) {
                service.snoozeGentleWakeInternal(customDelayMs)
            } else {
                val settings = LevyraPreferences(appContext).gentleWakeSettings()
                val snoozeUntil = GentleWakeScheduler.scheduleSnooze(appContext, settings, customDelayMs)
                GentleWakeScheduler.cancelGentleWakeNotification(appContext)
                _gentleWakeRuntimeStateFlow.value = GentleWakeRuntimeState(snoozedUntilEpochMs = snoozeUntil)
            }
        }

        fun stopGentleWakeAlarmForToday(context: Context) {
            val appContext = context.applicationContext
            val service = activeService
            if (service != null) {
                service.stopGentleWakeInternal(markDismissedForToday = true)
            } else {
                val prefs = LevyraPreferences(appContext)
                val updated = prefs.gentleWakeSettings().copy(dismissedDateIso = LocalDate.now().toString())
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    prefs.setGentleWakeSettings(updated)
                    GentleWakeScheduler.clearSnooze(appContext, updated)
                }
                GentleWakeScheduler.cancelGentleWakeNotification(appContext)
                _gentleWakeRuntimeStateFlow.value = GentleWakeRuntimeState()
            }
        }

        fun publishLiveRadioArtwork(trackId: String, artworkUri: String): Boolean {
            val service = activeService ?: return false
            service.serviceScope.launch { service.publishLiveRadioArtworkInternal(trackId, artworkUri) }
            return true
        }

        fun publishTrackMetadata(track: Track): Boolean {
            val service = activeService ?: return false
            service.serviceScope.launch { service.publishTrackMetadataInternal(track) }
            return true
        }

        fun publishSystemLyrics(
            track: Track,
            lines: List<LyricLine>,
            synced: Boolean,
            provider: String
        ): Boolean {
            val service = activeService ?: return false
            service.serviceScope.launch {
                service.publishSystemLyricsInternal(track, lines, synced, provider)
            }
            return true
        }

        @Volatile
        private var activeService: PlaybackService? = null

        private val premiumAudioSettingsLock = Any()
        private var pendingAudioSettings: LevyraAudioSettings? = null
        private var pendingAudioNormalization = false

        @Volatile
        private var uiRecoveryAvailable = false

        @Volatile
        private var recoveryScreenVideoMode: Boolean? = null

        @Volatile
        var sleepTimerPauses = 0
            private set

        fun setUiRecoveryAvailable(available: Boolean) {
            uiRecoveryAvailable = available
            if (available) return
            val service = activeService ?: return
            service.serviceScope.launch { activePlayer?.let(service::takeOverLiveRadioReconnect) }
        }

        fun announceScreenRecovery(videoMode: Boolean) {
            recoveryScreenVideoMode = videoMode
        }

        fun recoveryVideoMode(screenVideoMode: Boolean): Boolean {
            val service = activeService ?: return screenVideoMode
            val player = service.mediaSession?.player ?: return screenVideoMode
            val loadedItem = player.currentMediaItem ?: return screenVideoMode
            return videoModeAfterHandoff(
                screenVideoMode = screenVideoMode,
                serviceRecovering = service.serviceRecoveryJob?.isActive == true,
                playerFailed = player.playerError != null,
                loadedVideoMode = loadedItem.mediaMetadata.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true
            )
        }

        suspend fun stopForAppExit() {
            val service = activeService ?: return
            service.appExitRequested = true
            service.queueSkipJob?.cancel()
            service.serviceRecoveryJob?.cancel()
            service.stickyRestoreJob?.cancel()
            service.cancelQueueTransition()
            service.cancelServicePrefetch()
            service.clearPreparedQueueNextInternal()
            service.markPlaybackExpected(false, force = true)
            withContext(Dispatchers.IO) {
                service.playbackStateStore.edit().putBoolean(KEY_PLAYBACK_EXPECTED, false).commit()
            }
            service.mediaSession?.player?.clearMediaItems()
            service.pauseAllPlayersAndStopSelf()
        }

        fun requestQueueNext(): Boolean {
            val service = activeService ?: return false
            service.skipQueue(forward = true, respectRepeatOne = false)
            return true
        }

        fun requestQueuePrevious(): Boolean {
            val service = activeService ?: return false
            service.skipQueue(forward = false, respectRepeatOne = false)
            return true
        }

        private val mutablePureDirectState = MutableStateFlow(PureDirectState())
        internal val pureDirectState = mutablePureDirectState.asStateFlow()

        internal fun refreshPureDirect() = activeService?.pureDirect?.refresh()
        internal fun enablePureDirect(id: String) = activeService?.pureDirect?.enable(id)
        internal fun disablePureDirect() = activeService?.pureDirect?.disable()
        internal fun testPureDirectRates(id: String) = activeService?.pureDirect?.testRates(id)
        internal fun playPureDirectSignal(id: String) = activeService?.pureDirect?.playSignal(id)
        internal fun pureDirectVolume(value: Int? = null) = activeService?.pureDirect?.readVolume(value)

        fun requestAudioOutput(routeKey: String?): Boolean {
            val service = activeService ?: return false
            service.audioRouteSelectionJob?.cancel()
            service.audioRouteSelectionJob = service.serviceScope.launch {
                service.selectAudioOutput(routeKey)
            }
            return true
        }

        fun prepareQueueNext(track: com.luc4n3x.levyra.domain.Track): Boolean =
            activeService?.prepareQueueNextInternal(track) == true

        fun clearPreparedQueueNext() {
            activeService?.clearPreparedQueueNextInternal()
        }

        fun clearPreparedQueueNextIfStale() {
            activeService?.clearPreparedQueueNextIfStaleInternal()
        }

        fun consumePreparedQueueNext(trackId: String) {
            activeService?.consumePreparedQueueNextInternal(trackId)
        }

        @Volatile
        var isQueueTransitionInProgress: Boolean = false
            private set

        @Volatile
        var isSectionLoopActive: Boolean = false

        fun applyPremiumAudioSettings(
            settings: LevyraAudioSettings,
            audioNormalization: Boolean
        ) {
            val normalized = settings.normalized()
            synchronized(premiumAudioSettingsLock) {
                pendingAudioSettings = normalized
                pendingAudioNormalization = audioNormalization
                activeService?.applyPremiumAudioSettingsInternal(normalized, audioNormalization)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val autoSearchRequests by lazy {
        AndroidAutoSearchRequests<MediaSession.ControllerInfo, MediaItem>(serviceScope) { autoLibrary.search(it) }
    }
    private val sleepTimer by lazy {
        PlaybackSleepTimer(
            scope = serviceScope,
            onFadeVolume = ::applySleepFadeVolume,
            onTimbreSoftness = ::applySleepTimbreSoftness,
            onExpiredWithMode = ::pausePlaybackForSleepTimer,
            onExpired = ::pausePlaybackForSleepTimer
        )
    }
    private var sleepTimerStateJob: Job? = null
    private var automationSettingsJob: Job? = null

    @Volatile
    private var automationSettings = LevyraAutomationSettings()
    private val playbackFailureGuard = ConsecutivePlaybackFailureGuard()
    private var sleepFadeBaselineVolume: Float? = null
    private val motionGestureController by lazy {
        MotionGestureController(
            context = this,
            onFlipToPause = ::handleMotionFlipToPause,
            onShakeToSkip = ::handleMotionShakeToSkip
        )
    }
    private var motionControlSettingsJob: Job? = null
    private var sleepWithMusicSettingsJob: Job? = null
    private var gentleWakeCrescendoJob: Job? = null
    private var gentleWakePreservedQueue: PlaybackQueueSnapshot? = null
    private var gentleWakePreservedRepeatMode: Int = Player.REPEAT_MODE_OFF
    private var gentleWakePlayingTone = false
    private var gentleWakeRestoreAudioAttributes: AudioAttributes? = null

    @Volatile
    private var sleepWithMusicSettings = SleepWithMusicSettings()
    private var pausedByRouteLossAtMs: Long? = null
    private var liveRadioPausedAtMs = C.TIME_UNSET
    private var liveRadioReconnectJob: Job? = null
    private var liveRadioReconnectAttempts = 0
    private var liveRadioReadyAtMs = C.TIME_UNSET
    private var liveRadioSkipTrackIds: Set<String> = emptySet()
    private var liveRadioSessionMediaId = ""
    private var liveRadioSessionSong: Pair<String, String>? = null
    private var liveRadioSessionArtwork: String? = null
    private var liveRadioSongArtworkKey: Triple<String, Pair<String, String>?, Boolean>? = null
    private var liveRadioSongArtworkJob: Job? = null
    private val liveRadioSongArtworkRepository by lazy { com.luc4n3x.levyra.data.OfficialArtworkRepository(applicationContext) }
    private var lastTransitionMediaId: String? = null
    private val romMediaCapabilities by lazy { detectLevyraRomMediaCapabilities() }
    private var romMediaId = ""
    private var romMediaGeneration = 0L
    private var deviceIntegration: LevyraDeviceIntegrationCenter? = null
    private var pendingDeviceLyrics: (() -> Unit)? = null
    private var deviceIntegrationResolved = false
    @Volatile private var autoAdvanceEndedSuppressed = false
    private var autoAdvanceSuppressionGeneration = 0L
    private var republishSessionPlaybackState: (() -> Unit)? = null

    @Volatile
    private var routedOutputIsBluetooth = false
    private var lostRouteWasBluetooth = false
    private var deviceVolumeReceiverRegistered = false
    private var audioRouteVolumeReceiverRegistered = false
    private var audioRouteSelectionJob: Job? = null
    private var audioRouteFeedbackResetJob: Job? = null
    private var preferredAudioRouteKey: String? = null
    private var audioRouteSelectionState = LevyraAudioRouteSelectionState.Idle
    private var systemMediaActions: SystemMediaActionController? = null
    private val studioWidgetSync by lazy { WidgetStudioPlaybackSync(this) }
    private var floatingPlayer: FloatingPlayerController? = null
    private val platformTokenCommand by lazy { SessionCommand(ACTION_GET_PLATFORM_TOKEN, Bundle.EMPTY) }
    private val videoSubtitleCommand by lazy { SessionCommand(ACTION_SET_VIDEO_SUBTITLE, Bundle.EMPTY) }

    private fun applyPremiumAudioSettingsInternal(
        settings: LevyraAudioSettings,
        audioNormalization: Boolean
    ) {
        requestedAudioSettings = settings.normalized()
        val normalized = SmartAudioResolver.resolve(requestedAudioSettings, currentSmartAudioDeviceKey())
        val parametricEnabled = normalized.parametricEqualizerEnabled && normalized.activeParametricProfile != null
        nightListeningProcessor.setConfiguration(
            normalized.nightListeningEnabled,
            normalized.nightListeningPreset,
            normalized.nightListeningTrimDb
        )
        AdaptiveListeningBus.configure(
            AdaptiveListeningConfig(
                enabled = requestedAudioSettings.adaptiveListeningEnabled,
                sensitivity = requestedAudioSettings.adaptiveListeningSensitivity,
                maxBoostDb = requestedAudioSettings.adaptiveListeningMaxBoostDb
            )
        )
        enhancedAudioProcessor.userEnabled = normalized.enhancedAudioEnabled
        normalizationProcessor.enabled = audioNormalization || normalized.replayGainActive
        equalizerProcessor.enabled = normalized.equalizerEnabled && !parametricEnabled
        equalizerProcessor.setBandLevels(normalized.bandLevels)
        equalizerProcessor.bassBoost = normalized.bassBoost
        equalizerProcessor.preampDb = normalized.preampDb
        parametricEqualizerProcessor.setConfiguration(parametricEnabled, normalized.activeParametricProfile)
        spatialAudioProcessor.strength = if (!normalized.headphoneSpatializationEnabled && (normalized.equalizerEnabled || parametricEnabled)) normalized.virtualizer else 0
        headphoneAudioProcessor.enabled = normalized.headphoneSpatializationEnabled
        transitionHeadphoneProcessor?.enabled = normalized.headphoneSpatializationEnabled
        limiterProcessor.enabled = truePeakLimiterRequired(normalized, parametricEnabled, audioNormalization)
        updateQueueTransitionSettings(normalized, audioNormalization)
        activePlayer?.currentMediaItem?.let { mediaItem ->
            val extras = mediaItem.mediaMetadata.extras ?: return@let
            val queueSnapshot = queueEngine.state.value
            configureNormalizationProcessor(
                processor = normalizationProcessor,
                settings = currentAudioSettings,
                loudnessKey = loudnessMemoryKey(mediaItem),
                youtubeLoudnessDb = extras.floatOrNull(EXTRA_YOUTUBE_LOUDNESS_DB),
                youtubePerceptualLoudnessDb = extras.floatOrNull(EXTRA_YOUTUBE_PERCEPTUAL_LOUDNESS_DB),
                replayGain = ReplayGainMetadata(
                    trackGainDb = extras.floatOrNull(EXTRA_REPLAY_GAIN_TRACK_DB),
                    albumGainDb = extras.floatOrNull(EXTRA_REPLAY_GAIN_ALBUM_DB),
                    trackPeak = extras.floatOrNull(EXTRA_REPLAY_GAIN_TRACK_PEAK),
                    albumPeak = extras.floatOrNull(EXTRA_REPLAY_GAIN_ALBUM_PEAK)
                ),
                albumContext = replayGainAlbumContext(
                    snapshot = queueSnapshot,
                    queueIndex = queueSnapshot.currentIndex,
                    track = queueSnapshot.currentTrack
                )
            )
        }
        updateAaudioOutputRequest(normalized.aaudioOutputEnabled)
        applySpectrumVisualizer(normalized.spectrumVisualizerStyle.enabled)
        refreshAudioOffloadPolicy()
    }

    private fun applySpectrumVisualizer(enabled: Boolean) {
        val publisher = spectrumClockPublisher ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            publisher.setEnabled(enabled)
        } else {
            serviceScope.launch { publisher.setEnabled(enabled) }
        }
    }

    private fun currentSmartAudioDeviceKey(): String? {
        if (!::audioManager.isInitialized || !::mediaRouter.isInitialized) return null
        return queryLevyraAudioOutputState(
            audioManager,
            mediaRouter,
            directAudioRouteSelectionAvailable(),
            preferredAudioRouteKey,
            audioRouteSelectionState
        ).active?.let(::smartAudioDeviceKey)
    }

    private fun reapplySmartAudioProfileIfRouteChanged(route: LevyraAudioOutputRoute?) {
        val key = route?.let(::smartAudioDeviceKey)
        if (key == appliedSmartAudioDeviceKey) return
        smartAudioRouteJob?.cancel()
        smartAudioRouteJob = serviceScope.launch {
            delay(SMART_AUDIO_ROUTE_SETTLE_MS)
            appliedSmartAudioDeviceKey = key
            if (requestedAudioSettings.smartAudioProfilesEnabled) {
                synchronized(premiumAudioSettingsLock) {
                    applyPremiumAudioSettingsInternal(requestedAudioSettings, currentAudioNormalization)
                }
            }
        }
    }

    private fun refreshAudioOffloadPolicy() {
        val player = activePlayer ?: return
        if (pureDirect?.requested == true) return
        val parameters = player.playbackParameters
        audioOffloadController.update(
            player,
            AudioOffloadInputs.from(
                settings = currentAudioSettings,
                enhancedAudioRequiresPcmProcessing = currentAudioSettings.enhancedAudioEnabled &&
                    !enhancedAudioProcessor.isLosslessSource,
                audioNormalization = currentAudioNormalization,
                speed = parameters.speed,
                pitch = parameters.pitch,
                skipSilenceEnabled = player.skipSilenceEnabled,
                aaudioOutputSupported = NativeAudioIntegration.isAaudioOutputSupported(),
                sleepTimbreSofteningActive = sleepTimbreProcessor.currentTargetSoftness() > 0.001f,
                trackQueue = !isLiveRadioMediaItem(player.currentMediaItem)
            )
        )
    }

    private fun configureNormalizationProcessor(
        processor: NormalizationAudioProcessor,
        settings: LevyraAudioSettings,
        loudnessKey: String?,
        youtubeLoudnessDb: Float?,
        youtubePerceptualLoudnessDb: Float?,
        replayGain: ReplayGainMetadata,
        albumContext: Boolean
    ) {
        val mode = settings.effectiveReplayGainMode
        val selection = selectReplayGain(mode, replayGain, albumContext)
        if (mode != ReplayGainMode.OFF && selection != null) {
            processor.setReplayGain(
                gainDb = selection.gainDb,
                peak = selection.peak,
                preampDb = settings.replayGainPreampDb,
                preventClipping = settings.replayGainPreventClipping
            )
        } else {
            processor.setYoutubeLoudness(
                loudnessDb = youtubeLoudnessDb,
                perceptualLoudnessDb = youtubePerceptualLoudnessDb,
                learnedLoudnessLufs = loudnessKey?.let(trackLoudnessMemory::loudnessLufs),
                measurementKey = loudnessKey
            )
        }
    }

    private fun loudnessMemoryKey(mediaItem: MediaItem?): String? {
        if (mediaItem == null || isLiveRadioMediaItem(mediaItem)) return null
        return TrackLoudnessMemory.key(mediaItem.mediaId, mediaItem.mediaMetadata.extras?.getString("levyra.source"))
    }

    private fun replayGainAlbumContext(
        snapshot: PlaybackQueueSnapshot,
        queueIndex: Int,
        track: Track?
    ): Boolean {
        val current = track ?: return false
        if (queueIndex !in snapshot.tracks.indices) return false
        val identity = replayGainAlbumIdentity(current)
        if (identity.isBlank()) return false
        val neighborIndices = if (snapshot.shuffleEnabled) {
            val playbackOrder = snapshot.shuffleOrder
                .filter { it in snapshot.tracks.indices }
                .distinct()
                .takeIf { it.size == snapshot.tracks.size }
                ?: return false
            val cursor = playbackOrder.indexOf(queueIndex)
            if (cursor < 0) return false
            sequenceOf(
                playbackOrder.getOrNull(cursor - 1),
                playbackOrder.getOrNull(cursor + 1)
            ).filterNotNull()
        } else {
            sequenceOf(queueIndex - 1, queueIndex + 1).filter { it in snapshot.tracks.indices }
        }
        return neighborIndices.any { replayGainAlbumIdentity(snapshot.tracks[it]) == identity }
    }

    private fun replayGainAlbumIdentity(track: Track): String {
        val browseId = track.albumBrowseId.trim()
        if (browseId.isNotEmpty()) return "id:$browseId"
        val appleAlbumId = track.appleAlbumId.trim()
        if (appleAlbumId.isNotEmpty()) return "apple:$appleAlbumId"
        val canonicalAlbumUrl = track.canonicalAlbumUrl.trim()
        if (canonicalAlbumUrl.isNotEmpty()) return "url:$canonicalAlbumUrl"
        val album = track.album.trim().lowercase()
        if (album.isEmpty()) return ""
        val albumArtist = track.albumArtist.ifBlank { track.artist }.trim().lowercase()
        return if (albumArtist.isNotEmpty()) "$albumArtist\u0000$album" else "album:$album"
    }

    private fun Bundle?.floatOrNull(key: String): Float? =
        this?.takeIf { it.containsKey(key) }?.getFloat(key)?.takeIf { it.isFinite() }

    private fun DefaultAudioSink.Builder.withLevyraAudioOutput(context: Context): DefaultAudioSink.Builder = apply {
        NativeAudioIntegration.audioOutputProvider(context) { aaudioOutputRequested }?.let(::setAudioOutputProvider)
    }

    private fun switchPureDirectOutput(connection: PureDirectPcmRoute?, resume: Boolean): Boolean {
        val player = activePlayer ?: return false
        val sink = pureDirectSink ?: return false
        val remote = mediaSession?.player?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
        if (connection != null && (remote || remotePlaybackStateFlow.value.connected ||
                player.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true ||
                _gentleWakeRuntimeStateFlow.value.active)
        ) return false
        val shouldPrepare = player.currentMediaItem != null
        player.pause()
        cancelPendingPlaybackRecovery()
        cancelQueueTransition()
        player.stop()
        player.createMessage { _, _ -> sink.select(connection) }.send()
        if (connection != null) {
            player.skipSilenceEnabled = false
            player.playbackParameters = PlaybackParameters.DEFAULT
        } else {
            player.skipSilenceEnabled = LevyraPreferences(this).skipSilence()
            player.playbackParameters = PlaybackParameters(currentAudioSettings.playbackSpeed, currentAudioSettings.pitch)
            refreshAudioOffloadPolicy()
        }
        if (shouldPrepare) player.prepare()
        player.playWhenReady = resume
        return true
    }

    private fun updateAaudioOutputRequest(requested: Boolean) {
        if (aaudioOutputRequested == requested) return
        aaudioOutputRequested = requested
        if (!NativeAudioIntegration.isAaudioOutputSupported()) return
        val player = activePlayer ?: return
        val sink = primaryAudioSink ?: return
        val provider = NativeAudioIntegration.audioOutputProvider(this) { aaudioOutputRequested } ?: return
        player.createMessage { _, _ -> sink.setAudioOutputProvider(provider) }.send()
    }

    private fun activateServiceAndApplyPendingAudioSettings() {
        synchronized(premiumAudioSettingsLock) {
            activeService = this
            pendingAudioSettings?.let { settings ->
                applyPremiumAudioSettingsInternal(settings, pendingAudioNormalization)
            }
        }
    }

    private fun updateRomMediaGeneration(mediaItem: MediaItem?) {
        val mediaId = mediaItem?.mediaId.orEmpty()
        if (mediaId == romMediaId) return
        romMediaId = mediaId
        romMediaGeneration = (romMediaGeneration + 1L).coerceAtLeast(1L)
    }

    private fun refreshLiveRadioStationLogo(trackId: String, currentArtwork: String) {
        serviceScope.launch {
            if (withContext(Dispatchers.IO) { cachedLiveRadioArtworkFile(cacheDir, currentArtwork) } != null) {
                return@launch
            }
            val artwork = try {
                val station = autoLibrary.favoriteRadioStation(trackId) ?: return@launch
                LiveRadioArtworkResolver.playerArtwork(this@PlaybackService, station)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            } ?: return@launch
            publishLiveRadioArtworkInternal(trackId, artwork)
        }
    }

    private fun refreshLiveRadioSongArtwork(mediaId: String, song: Pair<String, String>, publish: () -> Unit) {
        liveRadioSongArtworkJob = serviceScope.launch {
            val country = com.luc4n3x.levyra.domain.ChartsCatalog
                .defaultRegionForLanguage(LevyraPreferences(this@PlaybackService).languageCode()).country
            val resolved = resolveLiveRadioSongArtwork(song) { query ->
                try {
                    withContext(Dispatchers.IO) {
                        val artwork = liveRadioSongArtworkRepository.findApple(liveRadioSongLookupTrack(query.first, query.second), country)
                        artwork?.largeThumbnailUrl?.ifBlank { artwork.thumbnailUrl }
                            ?.takeIf(String::isNotBlank)
                            ?.let { LiveRadioArtworkResolver.storeSongArtwork(this@PlaybackService, it) }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            } ?: return@launch
            if (liveRadioSessionMediaId != mediaId || liveRadioSessionSong != song) return@launch
            liveRadioSessionSong = resolved.first
            liveRadioSessionArtwork = resolved.second
            _liveRadioSongArtworkFlow.value = mediaId to resolved.second
            publish()
        }
    }

    private fun publishLiveRadioArtworkInternal(trackId: String, artworkUri: String) {
        val player = activePlayer ?: return
        val current = player.currentMediaItem ?: return
        if (current.mediaId != trackId || !isLiveRadioMediaItem(current)) return
        val artwork = Uri.parse(artworkUri)
        if (current.mediaMetadata.artworkUri == artwork) return
        val updatedItem = current
            .buildUpon()
            .setMediaMetadata(current.mediaMetadata.buildUpon().setArtworkUri(artwork).build())
            .build()
        val index = player.currentMediaItemIndex
        if (index in 0 until player.mediaItemCount) player.replaceMediaItem(index, updatedItem)
    }

    private fun publishTrackMetadataInternal(track: Track) {
        val player = activePlayer ?: return
        if (track.streamUrl.isBlank()) return
        val fresh = LevyraMediaItemFactory.metadataOnly(track).mediaMetadata
        for (index in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(index)
            if (item.localConfiguration?.uri?.toString() != track.streamUrl) continue
            val extras = Bundle(item.mediaMetadata.extras ?: Bundle.EMPTY).apply {
                putString("levyra.title", track.title)
                putString("levyra.artist", track.artist)
                putString("levyra.album", track.album)
                putStringArrayList(EXTRA_ARTWORK_FALLBACKS, fresh.extras?.getStringArrayList(EXTRA_ARTWORK_FALLBACKS))
            }
            val metadata = item.mediaMetadata
                .buildUpon()
                .setTitle(fresh.title)
                .setDisplayTitle(fresh.displayTitle)
                .setArtist(fresh.artist)
                .setSubtitle(fresh.subtitle)
                .setAlbumTitle(fresh.albumTitle)
                .setArtworkUri(fresh.artworkUri)
                .setExtras(extras)
                .build()
            if (metadata != item.mediaMetadata) {
                player.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
            }
        }
    }

    private fun publishSystemLyricsInternal(
        track: Track,
        lines: List<LyricLine>,
        synced: Boolean,
        provider: String
    ) {
        val mediaId = LevyraMediaItemFactory.mediaId(track)
        val forwardLyrics = { deviceIntegration?.onLyrics(mediaId, track.id, lines, synced) }
        if (deviceIntegrationResolved) forwardLyrics() else pendingDeviceLyrics = { forwardLyrics() }
        if (!romMediaCapabilities.timedLyricsMetadata) return
        val player = activePlayer ?: return
        val current = player.currentMediaItem ?: return
        if (mediaId.isBlank() || current.mediaId != mediaId || romMediaId != mediaId) return

        val payload = buildOPlusLyricsPayload(
            track = track,
            lines = lines,
            synced = synced,
            context = OPlusLyricsPayloadContext(
                provider = provider,
                packageName = packageName,
                generation = romMediaGeneration
            )
        )
        val existingExtras = current.mediaMetadata.extras
        val existingPayload = existingExtras?.getString(OPLUS_LYRIC_INFO_KEY)
        if (existingPayload == payload) return
        if (payload == null && existingPayload == null) return

        val extras = Bundle(existingExtras ?: Bundle.EMPTY).apply {
            if (payload == null) remove(OPLUS_LYRIC_INFO_KEY) else putString(OPLUS_LYRIC_INFO_KEY, payload)
        }
        val updatedMetadata = current.mediaMetadata
            .buildUpon()
            .setExtras(extras)
            .build()
        val updatedItem = current
            .buildUpon()
            .setMediaMetadata(updatedMetadata)
            .build()
        val index = player.currentMediaItemIndex
        if (index in 0 until player.mediaItemCount && player.currentMediaItem?.mediaId == mediaId) {
            player.replaceMediaItem(index, updatedItem)
        }
    }

    private fun termsPending(): Boolean = legalTermsRequired(LevyraPreferences(this).termsAcceptedVersion())

    override fun onCreate() {
        super.onCreate()
        CrashReporting.record("playback service created")
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        mediaRouter = getSystemService(Context.MEDIA_ROUTER_SERVICE) as MediaRouter
        playbackStateStore = getSharedPreferences(PLAYBACK_STATE_PREFS, Context.MODE_PRIVATE)
        playbackWakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:PlaybackService")
            .apply { setReferenceCounted(false) }
        queueEngine = PersistentQueueEngine.get(this)
        serviceScope.launch {
            queueEngine.seedRecommendationFeedback(RecommendationFeedbackStore(applicationContext).load())
        }
        serviceScope.launch {
            PlaybackContentFilterRepository.get(applicationContext).state.collect { filter ->
                if (filter.loaded) clearPreparedQueueNextIfStaleInternal()
            }
        }
        serviceScope.launch(Dispatchers.IO) { trackLoudnessMemory.load() }
        normalizationProcessor.measurementListener = { key, integratedLufs, measuredBlocks ->
            trackLoudnessMemory.rememberInBackground(key, integratedLufs, measuredBlocks)
        }
        favoritesStore = FavoritesStore(this)
        resolver = PlaybackResolver.getInstance(this)
        musicRepository = YoutubeMusicRepository(this)
        autoLibrary = AndroidAutoLibrary(this, ::hasInternetCapableNetwork) { parentId ->
            serviceScope.launch { mediaSession?.notifyChildrenChanged(parentId, Int.MAX_VALUE, null) }
        }
        val prefs = LevyraPreferences(this)
        val snapshot = prefs.snapshot()
        val automaticBufferProfile = AdaptivePlaybackPolicy(this).serviceBuffers()
        val bufferProfile = playbackBufferProfile(automaticBufferProfile, snapshot.audioSettings.playbackBuffer)
        activeCustomBufferProfile = bufferProfile.takeIf {
            snapshot.audioSettings.playbackBuffer.mode == PlaybackBufferMode.CUSTOM
        }
        val stableBufferProfile = stabilityBufferProfile(bufferProfile, customProfile = activeCustomBufferProfile != null)
        val sharedAllocator = androidx.media3.exoplayer.upstream.DefaultAllocator(true, androidx.media3.common.C.DEFAULT_BUFFER_SEGMENT_SIZE)
        fun buildLoadControl(profile: PlaybackBufferProfile) = DefaultLoadControl.Builder()
            .setAllocator(sharedAllocator)
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                profile.playbackBufferMs,
                profile.rebufferMs
            )
            .setBackBuffer(profile.backBufferMs, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        stabilitySignals = PlaybackStabilitySignals()
        val loadControl = AdaptiveStabilityLoadControl(
            normal = buildLoadControl(bufferProfile),
            stable = buildLoadControl(stableBufferProfile),
            signals = stabilitySignals
        )
        val baseHttpFactory = PlaybackNetworkStack.playbackFactory(this)
            .setDefaultRequestProperties(
                mapOf(
                    "Accept" to "*/*",
                    "Accept-Encoding" to "identity"
                )
            )
        val upstreamFactory = LevyraYoutubeDataSource.Factory(baseHttpFactory)
        val liveRadioHttpClient = LevyraHttpClientFactory.streaming(this).newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(com.luc4n3x.levyra.feature.radio.RadioRedirectInterceptor())
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                if (!RadioUrlPolicy.isAllowed(request.url.toString())) {
                    throw IOException("Blocked unsafe live radio URL")
                }
                chain.proceed(request.newBuilder().header("Icy-MetaData", "1").build())
            }
            .dns(RadioUrlPolicy.publicDns)
            .readTimeout(LIVE_RADIO_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
        val liveRadioDataSourceFactory = OkHttpDataSource.Factory(liveRadioHttpClient)
            .setDefaultRequestProperties(
                mapOf(
                    "Accept" to "*/*",
                    "Accept-Encoding" to "identity",
                    "Icy-MetaData" to "1",
                    "User-Agent" to "Levyra/${BuildConfig.VERSION_NAME} (Android; Live Radio)"
                )
            )
        val cache = LevyraMediaCache.get(this)
        val cacheSinkFactory = CacheDataSink.Factory()
            .setCache(cache)
            .setFragmentSize(256L * 1024L)
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheWriteDataSinkFactory(cacheSinkFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val defaultFactory = DefaultMediaSourceFactory(cacheDataSourceFactory)

        val localDataSourceFactory = DefaultDataSource.Factory(this)
        val personalCollectionDataSourceFactory: (String) -> DataSource.Factory = { collectionId ->
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(
                    OkHttpDataSource.Factory(PersonalCollectionHttp.mediaClient)
                        .setDefaultRequestProperties(
                            mapOf(
                                "Accept" to "*/*",
                                "Accept-Encoding" to "identity",
                                PersonalCollectionNetworkPolicy.COLLECTION_HEADER to collectionId
                            )
                        )
                )
                .setCacheWriteDataSinkFactory(cacheSinkFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }

        val mergingFactory = LevyraMediaSourceFactory(
            defaultFactory,
            cacheDataSourceFactory,
            upstreamFactory,
            localDataSourceFactory,
            SabrDataSource.Factory(baseHttpFactory),
            JumoDataSource.Factory(HighQualityProviderHttpClient::downloadClient),
            liveRadioDataSourceFactory,
            personalCollectionDataSourceFactory
        ).apply {
            setLoadErrorHandlingPolicy(LevyraPlaybackLoadErrorHandlingPolicy)
        }
        sharedMediaSourceFactory = mergingFactory
        AutoMixPcmDecoder(this, mergingFactory).let { decoder ->
            autoMixRepository = AutoMixAnalysisRepository(this, decoder, serviceScope) { AutoMixNeural.model(this) }
            autoMixRegionLoader = AutoMixRegionLoader(decoder)
        }
        serviceScope.launch(Dispatchers.IO) { AutoMixNeural.refresh(this@PlaybackService) }

        val direct = PureDirectController(
            context = this,
            scope = serviceScope,
            state = mutablePureDirectState,
            switchOutput = ::switchPureDirectOutput,
            pausePlayback = {
                activePlayer?.let { player ->
                    player.playWhenReady.also { player.pause() }
                } ?: false
            },
            resumePlayback = { activePlayer?.play() },
            holdUsbAudio = { held -> activePlayer?.setHandleAudioBecomingNoisy(!held) }
        )
        pureDirect = direct
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(
                        arrayOf(
                            autoMixProcessor,
                            enhancedAudioProcessor,
                            normalizationProcessor,
                            equalizerProcessor,
                            parametricEqualizerProcessor,
                            spatialAudioProcessor,
                            headphoneAudioProcessor,
                            nightListeningProcessor,
                            sleepTimbreProcessor,
                            adaptiveGainProcessor,
                            limiterProcessor,
                            visualizerProcessor,
                            pcm16OutputProcessor
                        )
                    )
                    .withLevyraAudioOutput(context)
                    .build()
                    .also { primaryAudioSink = it }
                    .let { standard ->
                        PureDirectSink(
                            standard = standard,
                            update = direct::update,
                            failed = direct::failed
                        ).also { pureDirectSink = it }
                    }
            }
        }
        renderersFactory.setEnableDecoderFallback(true)
        renderersFactory.setMediaCodecSelector(VideoDecoderFallback.Shared.selector(NativeAudioIntegration.mediaCodecSelector))
        renderersFactory.setExtensionRendererMode(NativeAudioIntegration.EXTENSION_RENDERER_MODE)

        val player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(mergingFactory)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .raisePlaybackThreadPriority()
        player.addListener(stabilitySignals)
        player.addListener(loadControl)
        player.addAnalyticsListener(stabilitySignals)
        player.addAnalyticsListener(
            EnhancedAudioSourceFormatListener(enhancedAudioProcessor, "primary") {
                refreshAudioOffloadPolicy()
            }
        )
        player.addAnalyticsListener(audioOffloadController)
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: androidx.media3.common.Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?
            ) {
                direct.updateSource(format)
            }
        })
        player.addAnalyticsListener(VideoFrameDropMonitor.Shared)
        player.addAnalyticsListener(PlaybackStartTimelineListener())
        RuntimeHooks.attachPlayer(player)
        RuntimeHooks.player(RuntimeSignal.PLAYER_CREATED)
        RuntimeHooks.hot(RuntimeSignal.HOT_PLAYER_CREATE)
        currentAudioSettings = snapshot.audioSettings.normalized()
        currentAudioNormalization = snapshot.audioNormalization
        player.skipSilenceEnabled = snapshot.skipSilence
        applyPremiumAudioSettingsInternal(snapshot.audioSettings, snapshot.audioNormalization)
        RuntimeHooks.dsp(RuntimeSignal.DSP_CREATED)
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        mediaRouter.addCallback(
            MediaRouter.ROUTE_TYPE_LIVE_AUDIO,
            mediaRouteCallback,
            MediaRouter.CALLBACK_FLAG_UNFILTERED_EVENTS
        )
        registerAudioRouteVolumeReceiver()
        refreshAudioOutputProfile()
        refreshAudioRouteCenterState()
        serviceScope.launch {
            enhancedAudioProcessor.metricsState.collect {
                _enhancedAudioMetricsFlow.value = it
            }
        }

        activePlayer = player
        direct.initialize(usbBundled = NativeAudioIntegration.isPureDirectBundled())
        spectrumClockPublisher = SpectrumClockPublisher(player, serviceScope).also { publisher ->
            publisher.setEnabled(currentAudioSettings.spectrumVisualizerStyle.enabled)
        }
        refreshAudioOffloadPolicy()
        player.addListener(object : Player.Listener {
            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                refreshAudioOffloadPolicy()
            }

            override fun onSkipSilenceEnabledChanged(skipSilenceEnabled: Boolean) {
                refreshAudioOffloadPolicy()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                playbackRecoveryGuard.invalidate()
                if (direct.requested && mediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) {
                    direct.disable()
                }
                refreshAudioOffloadPolicy()
                smartResumeTracker.onMediaChanged(mediaItem?.mediaId.orEmpty())
                if (mediaItem?.mediaId != lastTransitionMediaId) {
                    lastTransitionMediaId = mediaItem?.mediaId
                    VideoDecoderFallback.Shared.reset()
                    _liveRadioMetadataFlow.value = LiveRadioStreamMetadata()
                    liveRadioPausedAtMs = C.TIME_UNSET
                    liveRadioReconnectJob?.cancel()
                    liveRadioReconnectAttempts = 0
                    liveRadioReadyAtMs = C.TIME_UNSET
                    if (isLiveRadioMediaItem(mediaItem)) {
                        refreshLiveRadioStationLogo(
                            mediaItem?.mediaId.orEmpty(),
                            mediaItem?.mediaMetadata?.artworkUri?.toString().orEmpty()
                        )
                    }
                }
                updateRomMediaGeneration(mediaItem)
                RuntimeHooks.player(
                    action = RuntimeSignal.PLAYER_TRANSITION,
                    mode = if (mediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) {
                        RuntimeSignal.MODE_VIDEO
                    } else {
                        RuntimeSignal.MODE_AUDIO
                    }
                )
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT && sleepTimer.consumeEndOfTrackBoundary()) {
                    pausePlaybackForSleepTimer()
                    return
                }
                updatePlayerWakeMode(player, mediaItem)
                applyPlaybackTrackSelection(player, mediaItem)
                if (serviceRecoveryJob?.isActive != true && stickyRestoreJob?.isActive != true) {
                    serviceRecoveryExhausted = false
                    serviceRecoveryAttempts = 0
                }
                val extras = mediaItem?.mediaMetadata?.extras
                enhancedAudioProcessor.isRemotePlayback = _remotePlaybackStateFlow.value.connected
                val queueSnapshot = queueEngine.state.value
                configureNormalizationProcessor(
                    processor = normalizationProcessor,
                    settings = currentAudioSettings,
                    loudnessKey = loudnessMemoryKey(mediaItem),
                    youtubeLoudnessDb = extras.floatOrNull(EXTRA_YOUTUBE_LOUDNESS_DB),
                    youtubePerceptualLoudnessDb = extras.floatOrNull(EXTRA_YOUTUBE_PERCEPTUAL_LOUDNESS_DB),
                    replayGain = ReplayGainMetadata(
                        trackGainDb = extras.floatOrNull(EXTRA_REPLAY_GAIN_TRACK_DB),
                        albumGainDb = extras.floatOrNull(EXTRA_REPLAY_GAIN_ALBUM_DB),
                        trackPeak = extras.floatOrNull(EXTRA_REPLAY_GAIN_TRACK_PEAK),
                        albumPeak = extras.floatOrNull(EXTRA_REPLAY_GAIN_ALBUM_PEAK)
                    ),
                    albumContext = replayGainAlbumContext(
                        snapshot = queueSnapshot,
                        queueIndex = queueSnapshot.currentIndex,
                        track = queueSnapshot.currentTrack
                    )
                )
                watchdogPositionMs = C.TIME_UNSET
                watchdogAdvancedAtMs = SystemClock.elapsedRealtime()
                if (!isLocalMediaItem(mediaItem) && !isLiveRadioMediaItem(mediaItem)) prefetchServiceQueueNext()
            }

            override fun onMetadata(metadata: Metadata) {
                if (!isLiveRadioMediaItem(player.currentMediaItem)) return
                val icy = (0 until metadata.length()).firstNotNullOfOrNull { index -> metadata[index] as? IcyInfo } ?: return
                val received = liveRadioStreamMetadata(icy.title, String(icy.rawMetadata, Charsets.UTF_8))
                _liveRadioMetadataFlow.value = nextLiveRadioStreamMetadata(_liveRadioMetadataFlow.value, received)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                RuntimeHooks.player(
                    action = RuntimeSignal.PLAYER_STATE,
                    value = playbackState,
                    mode = if (player.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) {
                        RuntimeSignal.MODE_VIDEO
                    } else {
                        RuntimeSignal.MODE_AUDIO
                    }
                )
                if (playbackState == Player.STATE_READY && player.playWhenReady) {
                    playbackFailureGuard.onHealthyPlayback()
                    if (liveRadioReadyAtMs == C.TIME_UNSET) liveRadioReadyAtMs = SystemClock.elapsedRealtime()
                } else {
                    settleLiveRadioStability()
                }
                if (playbackState != Player.STATE_ENDED) {
                    endAutoAdvanceSuppression()
                    return
                }
                if (isLiveRadioMediaItem(player.currentMediaItem)) {
                    markPlaybackExpected(false, force = true)
                    releasePlaybackWakeLock()
                    reconnectLiveRadioWithoutUi(player)
                    return
                }
                if (sleepTimer.consumeEndOfTrackBoundary()) {
                    pausePlaybackForSleepTimer()
                    return
                }
                when {
                    isQueueTransitionInProgress -> holdEndedForExternalAdvance(deliverCompletion = false)
                    LevyraWidgetBridge.onNext != null -> holdEndedForExternalAdvance(deliverCompletion = true)
                    else -> skipQueue(forward = true, respectRepeatOne = true, autoAdvance = true)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.cause?.cause is PureDirectUsbException) return
                PlaybackDiagnosticHistory.recordError(error.errorCodeName)
                if (VideoDecoderFallback.Shared.redirect(error)) {
                    Timber.w("Video decoder failed with %s; preparing playback again", error.errorCodeName)
                    player.prepare()
                    return
                }
                NativeAudioIntegration.redirectFailedPlatformDecoder(error)?.let { mimeType ->
                    Timber.w("Platform audio decoder failed for %s; retrying with FFmpeg", mimeType)
                    player.prepare()
                    return
                }
                if (openLiveRadioHlsManifest(player, error)) return
                if (_gentleWakeRuntimeStateFlow.value.active && !gentleWakePlayingTone) {
                    Timber.w("GentleWake source error %s; the alarm ramp switches to the tone", error.errorCodeName)
                    return
                }
                updatePlaybackProtection(player)
                discardIncompatiblePlaybackCache(error)
                val failureKind = classifyPlaybackFailureReason(playbackFailureReasonOf(error))
                val rejectedLocalStream =
                    rejectPreferredLocalStream(player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty())
                RuntimeHooks.player(
                    action = RuntimeSignal.PLAYER_ERROR,
                    mode = if (player.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) {
                        RuntimeSignal.MODE_VIDEO
                    } else {
                        RuntimeSignal.MODE_AUDIO
                    },
                    failure = failureKind.ordinal
                )
                if (isLiveRadioMediaItem(player.currentMediaItem)) {
                    markPlaybackExpected(false, force = true)
                    releasePlaybackWakeLock()
                    if (isRecoverableLiveRadioErrorCode(error.errorCode)) {
                        reconnectLiveRadioWithoutUi(player)
                    } else {
                        liveRadioReconnectJob?.cancel()
                    }
                } else if (
                    rejectedLocalStream &&
                    !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() &&
                    !isCurrentPlaybackLocal()
                ) {
                    scheduleServiceRecovery(error)
                } else if (
                    isTerminalPlaybackFailure(failureKind) &&
                    !isPlaybackCacheOnlyUri(player.currentMediaItem?.localConfiguration?.uri?.toString()) ||
                    rejectedLocalStream
                ) {
                    replaceUnplayableStream(error)
                } else {
                    scheduleServiceRecovery(error)
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady && termsPending()) {
                    player.pause()
                    return
                }
                if (playWhenReady && direct.blocksPlayback) {
                    direct.recordPlayIntent(true)
                    player.pause()
                    return
                }
                if (!playWhenReady) cancelPendingPlaybackRecovery()
                if (isLiveRadioMediaItem(player.currentMediaItem)) {
                    if (playWhenReady) {
                        reconnectStaleLiveRadio(player)
                    } else {
                        liveRadioReconnectJob?.cancel()
                        liveRadioReconnectAttempts = 0
                        liveRadioPausedAtMs = SystemClock.elapsedRealtime()
                    }
                }
                if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
                    lostRouteWasBluetooth = lostRouteWasBluetooth || routedOutputIsBluetooth
                    pausedByRouteLossAtMs = SystemClock.elapsedRealtime()
                } else {
                    lostRouteWasBluetooth = false
                    pausedByRouteLossAtMs = null
                }
                if (!playWhenReady && queueTransitionJob?.isActive == true) {
                    cancelQueueTransition()
                }
                if (playWhenReady && serviceRecoveryExhausted) {
                    serviceRecoveryExhausted = false
                    serviceRecoveryAttempts = 0
                    markPlaybackExpected(true, force = true)
                }
                trackSmartResume(player, playWhenReady, reason)
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                if (!player.playWhenReady) return
                when (playbackSuppressionReason) {
                    Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS ->
                        smartResumeTracker.onInterrupted(SmartResumeCause.TransientFocusLoss, player.currentMediaItem?.mediaId.orEmpty())
                    Player.PLAYBACK_SUPPRESSION_REASON_NONE -> applySmartResume(player)
                }
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK && !player.playWhenReady) smartResumeTracker.onUserTookControl()
                if (reason == Player.DISCONTINUITY_REASON_SEEK && autoMixProcessor.enabled && !isQueueTransitionInProgress && queueTransitionJob?.isActive == true) {
                    cancelQueueTransition()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                AdaptiveListeningBus.setPlaybackActive(isPlaying)
                syncMotionGestureContext()
            }

            override fun onEvents(player: Player, events: Player.Events) {
                PlaybackDiagnosticHistory.update(player)
                updatePlaybackProtection(player)
                deviceIntegration?.onPlayerEvents(events)
            }
        })
        startPlaybackWatchdog(player)
        serviceScope.launch {
            val profile = withContext(Dispatchers.IO) { LevyraDeviceProfiles.current(applicationContext) }
            val adapters = levyraIslandAdapters(applicationContext, profile)
            deviceIntegrationResolved = true
            if (adapters.isEmpty()) {
                pendingDeviceLyrics = null
                return@launch
            }
            deviceIntegration = LevyraDeviceIntegrationCenter(
                scope = serviceScope,
                adapters = adapters,
                latencyProfiles = prefs.lyricsLatencyProfilesFlow,
                audioOutput = LevyraAudioOutputRepository.state,
                playerState = { levyraIslandPlayerState(player) }
            )
            pendingDeviceLyrics?.invoke()
            pendingDeviceLyrics = null
            deviceIntegration?.refresh()
        }
        sleepTimerStateJob?.cancel()
        sleepTimerStateJob = serviceScope.launch {
            sleepTimer.state.collect { state -> _sleepTimerStateFlow.value = state }
        }
        automationSettingsJob?.cancel()
        audioRouteSelectionJob?.cancel()
        audioRouteFeedbackResetJob?.cancel()
        motionControlSettingsJob?.cancel()
        motionControlSettingsJob = serviceScope.launch {
            prefs.motionControlSettingsFlow.collect { settings ->
                motionGestureController.updateSettings(settings)
                syncMotionGestureContext()
            }
        }
        sleepWithMusicSettingsJob?.cancel()
        sleepWithMusicSettingsJob = serviceScope.launch {
            prefs.sleepWithMusicSettingsFlow.collect { settings ->
                sleepWithMusicSettings = settings
            }
        }
        automationSettingsJob = serviceScope.launch {
            prefs.automationSettingsFlow.collect { settings ->
                automationSettings = settings
                updateDeviceVolumeReceiver(settings.pauseOnMute)
            }
        }
        serviceScope.launch {
            while (isActive) {
                val queueTrack = queueEngine.state.value.currentTrack
                if (
                    queueTrack != null &&
                    player.currentMediaItem?.mediaId == LevyraMediaItemFactory.mediaId(queueTrack)
                ) {
                    queueEngine.updatePosition(player.currentPosition)
                }
                delay(2_000L)
            }
        }

        val systemActions = SystemMediaActionController(
            context = this,
            scope = serviceScope,
            queueState = queueEngine.state,
            favoriteMembership = favoritesStore.observeMembership(),
            canSeedRadio = { track -> !isLocalPlaybackTrack(track) },
            onStateChanged = studioWidgetSync::onActionsChanged
        )
        systemMediaActions = systemActions

        val callback = object : MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val commandBuilder = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                SystemMediaActionController.sessionCommands.forEach(commandBuilder::add)
                if (controller.packageName == packageName) {
                    commandBuilder.add(platformTokenCommand)
                    commandBuilder.add(videoSubtitleCommand)
                }
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    .setAvailableSessionCommands(commandBuilder.build())
                    .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                    .build()
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                isForPlayback: Boolean
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                serviceScope.launch(Dispatchers.IO) {
                    runCatching {
                        if (queueEngine.state.value.tracks.isEmpty()) {
                            queueEngine.restore(
                                fallbackTracks = emptyList(),
                                fallbackIndex = -1,
                                fallbackPositionMs = 0L,
                                fallbackRadioEnabled = true
                            )
                        }
                        val snapshot = queueEngine.state.value
                        val track = snapshot.currentTrack ?: error("Nessun brano da ripristinare")
                        if (track.isLiveRadio()) error("Live radio cannot be resumed as recorded playback")
                        val item = if (isForPlayback) {
                            val resolved = resolveQueueTrack(track)
                            queueEngine.updateTrackAt(snapshot.currentIndex, resolved)
                            LevyraMediaItemFactory.build(resolved)
                        } else {
                            LevyraMediaItemFactory.metadataOnly(track)
                        }
                        MediaSession.MediaItemsWithStartPosition(
                            listOf(item),
                            0,
                            snapshot.positionMs.coerceAtLeast(0L)
                        )
                    }.onSuccess { resumption ->
                        future.set(resumption)
                        if (isForPlayback) {
                            withContext(Dispatchers.Main) {
                                val resumed = queueEngine.state.value.currentTrack
                                if (resumed != null && !isLocalPlaybackTrack(resumed)) prefetchServiceQueueNext()
                            }
                        }
                    }.onFailure(future::setException)
                }
                return future
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                return when (customCommand.customAction) {
                    ACTION_GET_PLATFORM_TOKEN -> {
                        if (controller.packageName != packageName) {
                            Futures.immediateFuture(
                                SessionResult(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED)
                            )
                        } else {
                            val extras = Bundle().apply {
                                putParcelable(KEY_PLATFORM_TOKEN, session.platformToken)
                            }
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, extras))
                        }
                    }
                    ACTION_SET_VIDEO_SUBTITLE -> {
                        if (controller.packageName != packageName) {
                            Futures.immediateFuture(
                                SessionResult(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED)
                            )
                        } else {
                            applyVideoSubtitleSelection(
                                player,
                                args.getString(KEY_VIDEO_SUBTITLE_ID)?.trim().orEmpty()
                            )
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }
                    }
                    else -> SystemMediaCommand.fromCustomAction(customCommand.customAction)
                        ?.let { command -> handleSystemMediaCommand(command, session.player) }
                        ?: super.onCustomCommand(session, controller, customCommand, args)
                }
            }
            override fun onGetLibraryRoot(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<MediaItem>> {
                val rootParams = LibraryParams.Builder().setExtras(Bundle(params?.extras ?: Bundle.EMPTY).apply {
                    putBoolean("android.media.browse.SEARCH_SUPPORTED", true)
                }).build()
                return Futures.immediateFuture(LibraryResult.ofItem(autoLibrary.root(), rootParams))
            }

            override fun onGetChildren(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                return libraryListFuture(params) {
                    autoLibrary.children(parentId, page, pageSize)
                }
            }

            override fun onGetItem(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                mediaId: String
            ): ListenableFuture<LibraryResult<MediaItem>> {
                return libraryItemFuture(null) { autoLibrary.item(mediaId) }
            }

            override fun onSearch(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                query: String,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<Void>> {
                val request = autoSearchRequests.start(browser, query)
                return autoLibraryFuture {
                    val items = request.await()
                    if (!autoSearchRequests.isCurrent(browser, query, request)) {
                        throw CancellationException("Search superseded")
                    }
                    session.notifySearchResultChanged(browser, query, items.size, params)
                    Timber.d("Android Auto search ready: items=%d", items.size)
                    LibraryResult.ofVoid(params)
                }
            }

            override fun onDisconnected(session: MediaSession, controller: MediaSession.ControllerInfo) {
                autoSearchRequests.disconnect(controller)
                super.onDisconnected(session, controller)
            }

            override fun onGetSearchResult(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                query: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                return autoLibraryFuture {
                    val items = autoSearchRequests.result(browser, query)
                        .androidAutoWindow(AndroidAutoPageWindow.of(page, pageSize, 100))
                    LibraryResult.ofItemList(items, params)
                }
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>
            ): ListenableFuture<List<MediaItem>> {
                return mediaItemsFuture(controller) { autoLibrary.playableItems(mediaItems) }
            }

            override fun onSetMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>,
                startIndex: Int,
                startPositionMs: Long
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                PlaybackStartTimeline.shared.markOnce("svc.setItems")
                val spoken = mediaItems.singleOrNull()?.let(autoLibrary::spokenRequest)
                if (spoken?.queries?.isEmpty() == true) return onPlaybackResumption(mediaSession, controller, true)
                if (spoken == null && mediaItems.none { AndroidAutoLibrary.isAutoSelection(it.mediaId) }) {
                    return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
                }
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                val job = serviceScope.launch {
                    try {
                        val selected = spoken?.let { autoLibrary.playableSearch(it) }
                            ?: autoLibrary.playableSelection(mediaItems, startIndex)
                        future.set(MediaSession.MediaItemsWithStartPosition(listOf(selected), 0, startPositionMs))
                    } catch (cancelled: CancellationException) {
                        future.cancel(false)
                        throw cancelled
                    } catch (error: Exception) {
                        reportAutoBrowseError(controller, error)
                        future.setException(error)
                    }
                }
                future.addListener({ if (future.isCancelled) job.cancel() }, com.google.common.util.concurrent.MoreExecutors.directExecutor())
                job.invokeOnCompletion { if (!future.isDone) future.cancel(false) }
                return future
            }
        }

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val remotePlaybackBackend = RemotePlaybackBackendProvider.create(this)
        serviceScope.launch {
            remotePlaybackBackend.state.collect { state ->
                _remotePlaybackStateFlow.value = state
            }
        }
        val sessionPlayer = remotePlaybackBackend.attachLocalPlayer(player)
        serviceScope.launch {
            queueEngine.state.map { it.repeatMode }.distinctUntilChanged()
                .collect { followQueueRepeatMode(sessionPlayer) }
        }
        sessionPlayer.addListener(object : Player.Listener {
            override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
                if (deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                    if (direct.requested) direct.disable(resume = false)
                    audioRouteSelectionJob?.cancel()
                    audioRouteSelectionJob = null
                    audioRouteFeedbackResetJob?.cancel()
                    clearPreferredAudioOutput()
                    audioRouteSelectionState = LevyraAudioRouteSelectionState.Idle
                    cancelQueueTransition()
                    cancelServicePrefetch()
                    clearPreparedQueueNextInternal()
                    handoffQueueToCast(sessionPlayer)
                } else {
                    castHandoffJob?.cancel()
                }
                refreshAudioRouteCenterState()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (sessionPlayer.deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE) return
                val mediaId = mediaItem?.mediaId ?: return
                val snapshot = queueEngine.state.value
                val index = snapshot.tracks.indexOfFirst { LevyraMediaItemFactory.metadataOnly(it).mediaId == mediaId }
                if (index >= 0 && index != snapshot.currentIndex) {
                    queueEngine.select(index, sessionPlayer.currentPosition, rememberCurrent = true)
                }
            }
        })
        val forwardingPlayer = object : androidx.media3.common.ForwardingPlayer(sessionPlayer) {
            private val commandListeners = java.util.IdentityHashMap<Player.Listener, Player.Listener>()

            override fun play() {
                if (termsPending()) return
                super.play()
            }

            override fun pause() {
                direct.recordPlayIntent(false)
                cancelPendingPlaybackRecovery()
                endAutoAdvanceSuppression()
                super.pause()
            }

            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (playWhenReady && termsPending()) return
                direct.recordPlayIntent(playWhenReady)
                if (!playWhenReady) {
                    cancelPendingPlaybackRecovery()
                    endAutoAdvanceSuppression()
                }
                super.setPlayWhenReady(playWhenReady)
            }

            override fun stop() {
                direct.cancelProbe()
                cancelPendingPlaybackRecovery()
                endAutoAdvanceSuppression()
                super.setPlayWhenReady(false)
                super.stop()
            }

            override fun getPlaybackState(): Int =
                sessionPlaybackState(super.getPlaybackState(), autoAdvanceEndedSuppressed)

            fun republishPlaybackState() {
                val state = playbackState
                val events = Player.Events(
                    androidx.media3.common.FlagSet.Builder().add(Player.EVENT_PLAYBACK_STATE_CHANGED).build()
                )
                commandListeners.values.toList().forEach { listener ->
                    listener.onPlaybackStateChanged(state)
                    listener.onEvents(this, events)
                }
            }

            override fun addListener(listener: Player.Listener) {
                val wrapped = commandListeners.getOrPut(listener) {
                    object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) = listener.onEvents(player, events)
                        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = listener.onTimelineChanged(timeline, reason)
                        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) = listener.onTracksChanged(tracks)
                        override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = listener.onMediaMetadataChanged(getMediaMetadata())
                        override fun onPlaylistMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = listener.onPlaylistMetadataChanged(mediaMetadata)
                        override fun onIsLoadingChanged(isLoading: Boolean) = listener.onIsLoadingChanged(isLoading)
                        override fun onPlaybackStateChanged(playbackState: Int) =
                            listener.onPlaybackStateChanged(sessionPlaybackState(playbackState, autoAdvanceEndedSuppressed))
                        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = listener.onPlayWhenReadyChanged(playWhenReady, reason)
                        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) = listener.onPlaybackSuppressionReasonChanged(playbackSuppressionReason)
                        override fun onIsPlayingChanged(isPlaying: Boolean) = listener.onIsPlayingChanged(isPlaying)
                        override fun onRepeatModeChanged(repeatMode: Int) = listener.onRepeatModeChanged(repeatMode)
                        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = listener.onShuffleModeEnabledChanged(shuffleModeEnabled)
                        override fun onPlayerError(error: PlaybackException) = listener.onPlayerError(error)
                        override fun onPlayerErrorChanged(error: PlaybackException?) = listener.onPlayerErrorChanged(error)
                        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) = listener.onPositionDiscontinuity(oldPosition, newPosition, reason)
                        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = listener.onPlaybackParametersChanged(playbackParameters)
                        override fun onSeekBackIncrementChanged(seekBackIncrementMs: Long) = listener.onSeekBackIncrementChanged(seekBackIncrementMs)
                        override fun onSeekForwardIncrementChanged(seekForwardIncrementMs: Long) = listener.onSeekForwardIncrementChanged(seekForwardIncrementMs)
                        override fun onMaxSeekToPreviousPositionChanged(maxSeekToPreviousPositionMs: Long) = listener.onMaxSeekToPreviousPositionChanged(maxSeekToPreviousPositionMs)
                        override fun onTrackSelectionParametersChanged(parameters: androidx.media3.common.TrackSelectionParameters) = listener.onTrackSelectionParametersChanged(parameters)
                        override fun onAudioSessionIdChanged(audioSessionId: Int) = listener.onAudioSessionIdChanged(audioSessionId)
                        override fun onAudioAttributesChanged(audioAttributes: AudioAttributes) = listener.onAudioAttributesChanged(audioAttributes)
                        override fun onVolumeChanged(volume: Float) = listener.onVolumeChanged(volume)
                        override fun onSkipSilenceEnabledChanged(skipSilenceEnabled: Boolean) = listener.onSkipSilenceEnabledChanged(skipSilenceEnabled)
                        override fun onSurfaceSizeChanged(width: Int, height: Int) = listener.onSurfaceSizeChanged(width, height)
                        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = listener.onVideoSizeChanged(videoSize)
                        override fun onRenderedFirstFrame() = listener.onRenderedFirstFrame()
                        override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) = listener.onDeviceInfoChanged(deviceInfo)
                        override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) = listener.onDeviceVolumeChanged(volume, muted)
                        override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) = listener.onCues(cueGroup)

                        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                            listener.onAvailableCommandsChanged(getAvailableCommands())
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            listener.onMediaItemTransition(mediaItem, reason)
                            listener.onAvailableCommandsChanged(getAvailableCommands())
                        }
                    }
                }
                super.addListener(wrapped)
            }

            override fun removeListener(listener: Player.Listener) {
                commandListeners.remove(listener)?.let { super.removeListener(it) }
            }

            override fun getDuration(): Long {
                if (isLiveRadioMediaItem(currentMediaItem)) return androidx.media3.common.C.TIME_UNSET
                val realDuration = super.getDuration()
                if (realDuration > 0L) return realDuration
                val metadataDuration = currentMediaItem?.mediaMetadata?.extras
                    ?.getLong("levyra.durationMs", androidx.media3.common.C.TIME_UNSET)
                    ?: androidx.media3.common.C.TIME_UNSET
                return metadataDuration.takeIf { it > 0L } ?: androidx.media3.common.C.TIME_UNSET
            }

            override fun isCurrentMediaItemSeekable(): Boolean {
                return !isLiveRadioMediaItem(currentMediaItem) && getDuration() > 0L && !isCurrentMediaItemLive
            }

            override fun isCurrentMediaItemLive(): Boolean {
                return isLiveRadioMediaItem(currentMediaItem) || super.isCurrentMediaItemLive()
            }

            override fun getMediaMetadata(): androidx.media3.common.MediaMetadata {
                val base = super.getMediaMetadata()
                val song = liveRadioSessionSong ?: return base
                if (currentMediaItem?.mediaId != liveRadioSessionMediaId) return base
                return base.buildUpon()
                    .setTitle(song.first)
                    .setDisplayTitle(song.first)
                    .setArtist(song.second)
                    .setSubtitle(liveRadioSessionSubtitle(artist = song.second, stationName = base.title?.toString().orEmpty()))
                    .setAlbumTitle(base.title)
                    .apply {
                        liveRadioSessionArtwork?.let { artwork ->
                            setArtworkData(null, null)
                            setArtworkUri(Uri.parse(artwork))
                            setExtras(
                                Bundle(base.extras ?: Bundle.EMPTY).apply {
                                    putStringArrayList(
                                        EXTRA_ARTWORK_FALLBACKS,
                                        arrayListOf(artwork).apply {
                                            addAll(base.extras?.getStringArrayList(EXTRA_ARTWORK_FALLBACKS).orEmpty())
                                            base.artworkUri?.toString()?.let(::add)
                                        }
                                    )
                                }
                            )
                        }
                    }
                    .build()
            }

            fun publishLiveRadioSessionState() {
                if (!isLiveRadioMediaItem(currentMediaItem)) return
                val metadata = mediaMetadata
                val commands = availableCommands
                val events = Player.Events(
                    androidx.media3.common.FlagSet.Builder()
                        .addAll(Player.EVENT_MEDIA_METADATA_CHANGED, Player.EVENT_AVAILABLE_COMMANDS_CHANGED)
                        .build()
                )
                commandListeners.values.toList().forEach { listener ->
                    listener.onMediaMetadataChanged(metadata)
                    listener.onAvailableCommandsChanged(commands)
                    listener.onEvents(this, events)
                }
            }

            override fun getAvailableCommands(): androidx.media3.common.Player.Commands {
                val commands = super.getAvailableCommands().buildUpon()
                if (isCurrentMediaItemSeekable) {
                    commands.add(androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                } else {
                    commands.remove(androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                }
                commands.remove(androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS)
                commands.remove(androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                commands.remove(androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT)
                commands.remove(androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                if (canSkipToPreviousTrack()) {
                    commands.addAll(
                        androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS,
                        androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                    )
                }
                if (canSkipToNextTrack()) {
                    commands.addAll(
                        androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT,
                        androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
                    )
                }
                return commands.build()
            }

            override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

            override fun hasNextMediaItem(): Boolean = canSkipToNextTrack()

            override fun hasPreviousMediaItem(): Boolean = canSkipToPreviousTrack()

            override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
                if (isLiveRadioMediaItem(currentMediaItem)) return
                super.seekTo(mediaItemIndex, positionMs)
            }

            override fun seekToNext() = seekRemoteOrLocal(forward = true)

            override fun seekToNextMediaItem() = seekRemoteOrLocal(forward = true)

            override fun seekToPrevious() = seekRemoteOrLocal(forward = false)

            override fun seekToPreviousMediaItem() = seekRemoteOrLocal(forward = false, allowRewind = false)

            private fun seekRemoteOrLocal(forward: Boolean, allowRewind: Boolean = true) {
                if (isLiveRadioMediaItem(currentMediaItem)) {
                    if (sessionPlayer.deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE) skipLiveRadioStation(forward)
                    return
                }
                if (sessionPlayer.deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                    skipQueue(forward, respectRepeatOne = false, allowRewind = allowRewind)
                    return
                }
                if (!forward && allowRewind && sessionPlayer.currentPosition > 5_000L) {
                    sessionPlayer.seekTo(0L)
                    queueEngine.updatePosition(0L)
                    return
                }
                val canMoveInsideWindow = if (forward) {
                    sessionPlayer.currentMediaItemIndex < sessionPlayer.mediaItemCount - 1
                } else {
                    sessionPlayer.currentMediaItemIndex > 0
                }
                if (canMoveInsideWindow) {
                    if (forward) super.seekToNextMediaItem() else super.seekToPreviousMediaItem()
                } else {
                    skipCastQueue(forward, sessionPlayer)
                }
            }
        }

        republishSessionPlaybackState = forwardingPlayer::republishPlaybackState
        mediaSession = MediaLibrarySession.Builder(this, forwardingPlayer, callback)
            .setSessionActivity(sessionActivity)
            .setMediaButtonPreferences(systemActions.initialButtons())
            .setBitmapLoader(LevyraSessionBitmapLoader.create(this, serviceScope))
            .build()
            .also(systemActions::attach)
            .also(studioWidgetSync::attach)
        if (!isTelevision()) {
            floatingPlayer = FloatingPlayerController(this, forwardingPlayer).also { controller ->
                serviceScope.launch { controller.follow(prefs.floatingPlayerEnabledFlow) }
            }
        }
        serviceScope.launch {
            autoLibrary.radioSkipTrackIds().collect { ids ->
                liveRadioSkipTrackIds = ids
                forwardingPlayer.publishLiveRadioSessionState()
            }
        }
        serviceScope.launch {
            liveRadioSongArtworkEnabled.value = LevyraPreferences(this@PlaybackService).liveRadioSongArtwork()
            kotlinx.coroutines.flow.combine(_liveRadioMetadataFlow, liveRadioSongArtworkEnabled, ::Pair).collect { (metadata, artworkEnabled) ->
                val item = forwardingPlayer.currentMediaItem
                val station = item?.mediaMetadata?.title?.toString().orEmpty()
                val nowPlaying = if (isLiveRadioMediaItem(item)) {
                    liveRadioNowPlaying(
                        metadata = metadata,
                        stationName = station,
                        advertisementLabel = LevyraLiveRadioCatalog.advertisement(LevyraPreferences(this@PlaybackService).languageCode())
                    )
                } else {
                    ""
                }
                liveRadioSessionMediaId = item?.mediaId.orEmpty()
                val song = nowPlaying.takeIf { it.isNotBlank() }?.let { liveRadioSongTitleAndArtist(it, station) }
                val artworkKey = Triple(liveRadioSessionMediaId, song, artworkEnabled)
                if (artworkKey != liveRadioSongArtworkKey) {
                    liveRadioSongArtworkKey = artworkKey
                    liveRadioSessionArtwork = null
                    _liveRadioSongArtworkFlow.value = null
                    liveRadioSongArtworkJob?.cancel()
                    liveRadioSessionSong = song
                    if (artworkEnabled && song != null && song.second != station) {
                        refreshLiveRadioSongArtwork(liveRadioSessionMediaId, song) { forwardingPlayer.publishLiveRadioSessionState() }
                    }
                }
                forwardingPlayer.publishLiveRadioSessionState()
            }
        }

        setMediaNotificationProvider(DefaultMediaNotificationProvider(this))
        NotificationManagerCompat.from(this).deleteNotificationChannel(RETIRED_PLAYBACK_LIVE_UPDATE_CHANNEL_ID)
        activateServiceAndApplyPendingAudioSettings()
        refreshAudioRouteCenterState()
        startQueueTransitionMonitor(player)
        startMemoryGuard(player)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val inForeground = isRunningInForeground()
        CrashReporting.record("playback service start ${intent?.action ?: "no action"}, foreground=$inForeground")
        if (intent?.action == Intent.ACTION_MEDIA_BUTTON && !inForeground) {
            runCatching {
                val channelId = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    getSystemService(android.app.NotificationManager::class.java)?.createNotificationChannel(
                        android.app.NotificationChannel(
                            channelId,
                            getString(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_NAME_RESOURCE_ID),
                            android.app.NotificationManager.IMPORTANCE_LOW
                        )
                    )
                }
                val notification = androidx.core.app.NotificationCompat.Builder(this, channelId)
                    .setSmallIcon(com.luc4n3x.levyra.R.drawable.ic_widget_playing)
                    .setContentTitle(getString(com.luc4n3x.levyra.R.string.app_name))
                    .setSilent(true)
                    .build()
                androidx.core.app.ServiceCompat.startForeground(
                    this,
                    MEDIA_BUTTON_START_NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
                androidx.core.app.ServiceCompat.stopForeground(this, androidx.core.app.ServiceCompat.STOP_FOREGROUND_REMOVE)
            }.getOrElse { error ->
                Timber.w(error, "Media button foreground start failed")
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
        }
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_START_GENTLE_WAKE_SERVICE) {
            val prefs = LevyraPreferences(this)
            runCatching {
                androidx.core.app.ServiceCompat.startForeground(
                    this,
                    GentleWakeScheduler.GENTLE_WAKE_NOTIFICATION_ID,
                    GentleWakeScheduler.buildGentleWakeRingingNotification(
                        context = this,
                        languageCode = prefs.languageCode(),
                        sourceTitle = "",
                        usingEmergencyFallback = false
                    ),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            }.onFailure { Timber.w(it, "GentleWake foreground start failed") }
            val wakeSettings = prefs.gentleWakeSettings()
            startGentleWakeInternal(wakeSettings, isPreview = false)
            return START_STICKY
        }
        if (intent == null && !scheduleStickyPlaybackRestore(startId)) return START_NOT_STICKY
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun isRunningInForeground(): Boolean =
        getSystemService(ActivityManager::class.java).getRunningServices(Int.MAX_VALUE).any {
            it.service.className == PlaybackService::class.java.name && it.foreground
        }

    private fun handleSystemMediaCommand(
        command: SystemMediaCommand,
        sessionPlayer: Player
    ): ListenableFuture<SessionResult> {
        val queue = queueEngine.state.value
        val sessionItem = systemMediaSessionItem(sessionPlayer.currentMediaItem)
        val invalidState = Futures.immediateFuture(SessionResult(androidx.media3.session.SessionError.ERROR_INVALID_STATE))
        when (command) {
            SystemMediaCommand.AddFavorite, SystemMediaCommand.RemoveFavorite -> {
                val target = systemFavoriteTarget(queue, sessionItem) ?: return invalidState
                val favorite = command == SystemMediaCommand.AddFavorite
                val result = SettableFuture.create<SessionResult>()
                serviceScope.launch {
                    try {
                        favoritesStore.setFavorite(target, favorite)
                        result.set(SessionResult(SessionResult.RESULT_SUCCESS))
                    } catch (cancelled: CancellationException) {
                        result.cancel(false)
                        throw cancelled
                    } catch (error: Exception) {
                        Timber.w(error, "System favorite action failed")
                        result.set(SessionResult(androidx.media3.session.SessionError.ERROR_UNKNOWN))
                    }
                }
                return result
            }
            SystemMediaCommand.EnableShuffle, SystemMediaCommand.DisableShuffle -> {
                if (!systemQueueControlsAvailable(queue, sessionItem)) return invalidState
                queueEngine.setShuffle(command == SystemMediaCommand.EnableShuffle)
                clearPreparedQueueNextIfStaleInternal()
            }
            SystemMediaCommand.SetRepeatOff, SystemMediaCommand.SetRepeatAll, SystemMediaCommand.SetRepeatOne -> {
                val mode = command.repeatModeTarget
                if (mode == null || !systemQueueControlsAvailable(queue, sessionItem)) return invalidState
                queueEngine.setRepeatMode(mode)
                followQueueRepeatMode(sessionPlayer)
                clearPreparedQueueNextIfStaleInternal()
            }
            SystemMediaCommand.StartRadio -> {
                val seed = systemFavoriteTarget(queue, sessionItem)?.takeUnless(::isLocalPlaybackTrack)
                    ?: return invalidState
                return startRadioFromCurrent(seed)
            }
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    private val excludedArtistsStore by lazy { ExcludedArtistsStore(applicationContext) }

    private fun startRadioFromCurrent(seed: com.luc4n3x.levyra.domain.Track): ListenableFuture<SessionResult> {
        val result = SettableFuture.create<SessionResult>()
        val initial = queueEngine.setRadioEnabled(true)
        serviceScope.launch {
            try {
                val fetched = musicRepository.radio(
                    seed = seed,
                    languageCode = LevyraPreferences(this@PlaybackService).languageCode(),
                    limit = SYSTEM_RADIO_START_FETCH,
                    diversify = true
                )
                val additions = ArtistExclusions.from(excludedArtistsStore.load()).filterTracks(fetched)
                val current = queueEngine.state.value
                val stillSeeded = current.radioEnabled && current.spaceId == initial.spaceId &&
                    current.currentTrack?.let(::playbackQueueIdentity) == playbackQueueIdentity(seed)
                if (additions.isEmpty() || !stillSeeded) {
                    result.set(SessionResult(androidx.media3.session.SessionError.ERROR_INVALID_STATE))
                    return@launch
                }
                queueEngine.insertRadioTracksAfterCurrent(additions, SYSTEM_RADIO_START_TRACKS)
                clearPreparedQueueNextIfStaleInternal()
                result.set(SessionResult(SessionResult.RESULT_SUCCESS))
            } catch (cancelled: CancellationException) {
                result.cancel(false)
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "System start radio action failed")
                result.set(SessionResult(androidx.media3.session.SessionError.ERROR_UNKNOWN))
            }
        }
        return result
    }

    private fun canSkipToPreviousTrack(): Boolean {
        val item = mediaSession?.player?.currentMediaItem ?: activePlayer?.currentMediaItem
        if (isLiveRadioMediaItem(item)) return canSkipLiveRadioStation(item)
        return queueEngine.state.value.currentTrack != null
    }

    private fun canSkipToNextTrack(): Boolean {
        val item = mediaSession?.player?.currentMediaItem ?: activePlayer?.currentMediaItem
        if (isLiveRadioMediaItem(item)) return canSkipLiveRadioStation(item)
        val snapshot = queueEngine.state.value
        if (snapshot.currentTrack == null) return false
        return snapshot.currentIndex < snapshot.tracks.lastIndex ||
            snapshot.shuffleEnabled ||
            snapshot.repeatMode != com.luc4n3x.levyra.domain.RepeatMode.Off ||
            snapshot.radioEnabled
    }

    private fun canSkipLiveRadioStation(item: MediaItem?): Boolean =
        item?.mediaId in liveRadioSkipTrackIds &&
            mediaSession?.player?.deviceInfo?.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE

    private fun skipLiveRadioStation(forward: Boolean) {
        val player = activePlayer ?: return
        val playingId = player.currentMediaItem?.mediaId ?: return
        val currentId = queueEngine.state.value.currentTrack?.takeIf { it.isLiveRadio() }?.id ?: playingId
        queueSkipJob?.cancel()
        queueSkipJob = serviceScope.launch {
            val station = try {
                autoLibrary.adjacentRadioStation(currentId, forward)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w("Live radio station skip failed: %s", error.javaClass.simpleName)
                null
            } ?: return@launch
            if (player.currentMediaItem?.mediaId != playingId) return@launch
            withContext(kotlinx.coroutines.NonCancellable) {
                val next = try {
                    autoLibrary.playableRadioStation(station)
                } catch (error: Exception) {
                    Timber.w("Live radio station skip failed: %s", error.javaClass.simpleName)
                    return@withContext
                }
                val play = player.playWhenReady
                player.setMediaItem(next)
                player.prepare()
                if (play) player.play()
            }
        }
    }

    private fun skipQueue(
        forward: Boolean,
        respectRepeatOne: Boolean,
        autoAdvance: Boolean = false,
        allowRewind: Boolean = true,
        onAdvanced: ((playing: Boolean) -> Unit)? = null
    ) {
        val activeMediaItem = activePlayer?.currentMediaItem ?: mediaSession?.player?.currentMediaItem
        if (isLiveRadioMediaItem(activeMediaItem)) return
        cancelQueueTransition()
        queueSkipJob?.cancel()
        cancelServicePrefetch()
        val suppression = if (autoAdvance && activePlayer?.playbackState == Player.STATE_ENDED) {
            beginAutoAdvanceSuppression()
        } else {
            endAutoAdvanceSuppression()
            null
        }
        queueSkipJob = serviceScope.launch {
            try {
                runQueueSkip(forward, respectRepeatOne, autoAdvance, allowRewind, onAdvanced)
            } finally {
                if (suppression != null) endAutoAdvanceSuppression(suppression)
            }
        }
    }

    private suspend fun runQueueSkip(
        forward: Boolean,
        respectRepeatOne: Boolean,
        autoAdvance: Boolean,
        allowRewind: Boolean,
        onAdvanced: ((playing: Boolean) -> Unit)?
    ) {
        val player = activePlayer ?: return
        if (allowRewind && rewindInsteadOfSkip(player, forward)) return
        val playIntent = captureRecoveryRequest()
        val origin = queueEngine.state.value
        var attempts = 0
        var failedKey = ""
        while (true) {
            if (attempts > 0) {
                if (recoveryQueueKey() != failedKey) return
                if (autoAdvance && !isPlaybackRecoveryExpected()) return
            }
            val beforeSelection = recoveryQueueKey()
            val stillOwned = { queue: PlaybackQueueSnapshot -> retryStillOwned(queue, attempts, failedKey, autoAdvance) }
            val selected = withContext(Dispatchers.IO) {
                selectSkipTarget(forward, respectRepeatOne && attempts == 0, stillOwned)
            }
            if (selected == null && recoveryQueueKey() != beforeSelection) return
            val target = skipTargetOrRestoreOrigin(selected, autoAdvance, attempts, origin, player)
                ?.let { reachableTarget(it, autoAdvance) } ?: return
            val selectionKey = recoveryQueueKey()
            val resolved = withContext(Dispatchers.IO) { resolveSkipTarget(target, autoAdvance) }
            if (recoveryQueueKey() != selectionKey) return
            if (resolved != null) {
                advanceToSkipTarget(player, resolved, playIntent, onAdvanced)
                return
            }
            failedKey = selectionKey
            attempts++
            if (attempts < origin.tracks.size && onlyDeviceTracksPlayable(autoAdvance)) continue
            if (finishFailedSkipAttempt(target, autoAdvance, attempts, origin, player)) return
        }
    }

    private suspend fun reachableTarget(
        target: com.luc4n3x.levyra.domain.Track,
        autoAdvance: Boolean
    ): com.luc4n3x.levyra.domain.Track? {
        if (!autoAdvance || com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() || hasInternetCapableNetwork()) return target
        val localAudio = PreferredLocalAudio.get(this)
        val selectionKey = recoveryQueueKey()
        val selectedIndex = queueEngine.state.value.currentIndex
        val stillSelected = { recoveryQueueKey() == selectionKey && queueEngine.state.value.currentIndex == selectedIndex }
        val playable = preparedQueueTrackForTarget(playbackQueueIdentity(target))?.let { playsWithoutNetwork(it) } == true ||
            localAudio.isOnDevice(target)
        if (!stillSelected()) return null
        if (playable) return target
        return queueEngine.nextWhere(localAudio::isOnDevice) ?: target.takeIf { stillSelected() }
    }

    private fun onlyDeviceTracksPlayable(autoAdvance: Boolean): Boolean =
        com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() ||
            (!autoAdvance && !hasInternetCapableNetwork())

    private fun retryStillOwned(queue: PlaybackQueueSnapshot, attempts: Int, failedKey: String, autoAdvance: Boolean): Boolean =
        attempts == 0 ||
            (recoveryQueueKey(queue) == failedKey && (!autoAdvance || isPlaybackRecoveryExpected()))

    private fun beginAutoAdvanceSuppression(): Long {
        val generation = ++autoAdvanceSuppressionGeneration
        autoAdvanceEndedSuppressed = true
        CrashReporting.record("auto advance from ended")
        republishSessionPlaybackState?.invoke()
        return generation
    }

    private fun holdEndedForExternalAdvance(deliverCompletion: Boolean) {
        val generation = beginAutoAdvanceSuppression()
        serviceScope.launch {
            if (deliverCompletion && autoAdvanceEndedSuppressed && generation == autoAdvanceSuppressionGeneration) {
                LevyraWidgetBridge.onTrackCompleted?.invoke()
            }
            delay(EXTERNAL_ADVANCE_HOLD_MS)
            endAutoAdvanceSuppression(generation)
        }
    }

    private fun endAutoAdvanceSuppression(generation: Long = autoAdvanceSuppressionGeneration) {
        if (!autoAdvanceEndedSuppressed || generation != autoAdvanceSuppressionGeneration) return
        autoAdvanceEndedSuppressed = false
        if (activePlayer?.playbackState == Player.STATE_ENDED) republishSessionPlaybackState?.invoke()
    }

    private fun advanceToSkipTarget(
        player: ExoPlayer,
        resolved: com.luc4n3x.levyra.domain.Track,
        playIntent: PlaybackRecoveryRequest,
        onAdvanced: ((playing: Boolean) -> Unit)?
    ) {
        val play = playbackRecoveryGuard.isCurrentGeneration(playIntent) || player.playWhenReady
        playSkipTarget(player, resolved, play)
        onAdvanced?.invoke(play)
    }

    private fun finishFailedSkipAttempt(
        target: com.luc4n3x.levyra.domain.Track,
        autoAdvance: Boolean,
        attempts: Int,
        origin: PlaybackQueueSnapshot,
        player: ExoPlayer
    ): Boolean {
        if (autoAdvance) {
            if (shouldTryNextAutoAdvanceTarget(attempts, isPlaybackRecoveryExpected(), hasInternetCapableNetwork())) {
                Timber.w("Background queue auto-advance skipped unavailable %s", target.title)
                return false
            }
            restoreSkipOrigin(origin, player)
            abandonAutoAdvance(target, autoAdvance = true)
            return true
        }
        if (attempts < MANUAL_SKIP_RESOLVE_ATTEMPTS) return false
        restoreSkipOrigin(origin, player)
        return true
    }

    private fun skipTargetOrRestoreOrigin(
        target: com.luc4n3x.levyra.domain.Track?,
        autoAdvance: Boolean,
        attempts: Int,
        origin: PlaybackQueueSnapshot,
        player: ExoPlayer
    ): com.luc4n3x.levyra.domain.Track? {
        if (target == null) {
            if (attempts > 0) {
                restoreSkipOrigin(origin, player)
                if (autoAdvance) releaseAutoAdvancePlayback()
            }
            return null
        }
        if (!autoAdvance && manualSkipWrappedToOrigin(origin, target, attempts)) {
            restoreSkipOrigin(origin, player)
            return null
        }
        return target
    }

    private fun restoreSkipOrigin(origin: PlaybackQueueSnapshot, player: ExoPlayer) {
        Timber.w("Manual skip found no playable track; keeping the current one")
        val current = queueEngine.state.value
        if (current.spaceId != origin.spaceId) return
        val sameQueue = current.tracks.map(::playbackQueueIdentity) == origin.tracks.map(::playbackQueueIdentity)
        if (sameQueue) {
            queueEngine.restoreSnapshot(current.withRestoredSkipSelection(origin, player.currentPosition))
        } else {
            current.tracks.indexOfFirst { playbackQueueIdentity(it) == origin.currentTrack?.let(::playbackQueueIdentity) }
                .takeIf { it >= 0 }
                ?.let { index -> queueEngine.select(index, player.currentPosition.coerceAtLeast(0L), rememberCurrent = false) }
        }
    }

    private fun rewindInsteadOfSkip(player: ExoPlayer, forward: Boolean): Boolean {
        if (forward || player.currentPosition <= 5_000L) return false
        player.seekTo(0L)
        queueEngine.updatePosition(0L)
        return true
    }

    private suspend fun selectSkipTarget(
        forward: Boolean,
        respectRepeatOne: Boolean,
        owned: (PlaybackQueueSnapshot) -> Boolean
    ): com.luc4n3x.levyra.domain.Track? {
        if (queueEngine.state.value.tracks.isEmpty()) {
            queueEngine.restore(
                fallbackTracks = emptyList(),
                fallbackIndex = -1,
                fallbackPositionMs = 0L,
                fallbackRadioEnabled = true
            )
        }
        val selected = if (forward) queueEngine.nextIf(owned, respectRepeatOne) else queueEngine.previous()
        if (selected != null || !forward || !owned(queueEngine.state.value)) return selected
        return expandRadioForSkip()
    }

    private suspend fun expandRadioForSkip(): com.luc4n3x.levyra.domain.Track? {
        val initial = queueEngine.state.value
        if (!initial.radioEnabled) return null
        val seed = initial.currentTrack ?: return null
        if (isLocalPlaybackTrack(seed) || !hasInternetCapableNetwork()) return null
        val additions = try {
            musicRepository.radio(seed, LevyraPreferences(this).languageCode(), 5)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Background radio expansion failed")
            emptyList()
        }
        if (additions.isEmpty()) return null
        val current = queueEngine.state.value
        if (!current.radioEnabled || current.generation != initial.generation ||
            current.currentTrack?.let(::playbackQueueIdentity) != playbackQueueIdentity(seed)
        ) return null
        queueEngine.appendRadioTracks(additions)
        return queueEngine.next(respectRepeatOne = false)
    }

    private suspend fun resolveSkipTarget(
        target: com.luc4n3x.levyra.domain.Track,
        autoAdvance: Boolean
    ): com.luc4n3x.levyra.domain.Track? {
        val targetIdentity = playbackQueueIdentity(target)
        preparedQueueTrackForTarget(targetIdentity)
            ?.takeIf { hasInternetCapableNetwork() || playsWithoutNetwork(it) }
            ?.let { resolved ->
                consumePreparedQueueNextInternal(target.id.ifBlank { resolved.id })
                return resolved
            }
        return if (autoAdvance && !com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            resolveQueueTrackPersistently(target)
        } else {
            runCatching { resolveQueueTrack(target) }
                .onFailure { Timber.w(it, "Background queue resolution failed") }
                .getOrNull()
                ?.takeIf { hasInternetCapableNetwork() || playsWithoutNetwork(it) }
        }
    }

    private suspend fun playsWithoutNetwork(track: com.luc4n3x.levyra.domain.Track): Boolean =
        isLocalPlaybackUri(track.streamUrl) || isPlaybackCacheOnlyUri(track.streamUrl) ||
            (track.isPersonalCollectionTrack() && getSystemService(ConnectivityManager::class.java)?.activeNetwork != null) ||
            hasCompletePlaybackCache(track, videoMode = false)

    private fun abandonAutoAdvance(target: com.luc4n3x.levyra.domain.Track, autoAdvance: Boolean) {
        if (!autoAdvance) return
        Timber.e("Background queue auto-advance gave up for %s", target.title)
        releaseAutoAdvancePlayback()
    }

    private fun releaseAutoAdvancePlayback() {
        markPlaybackExpected(false, force = true)
        releasePlaybackWakeLock()
    }

    private fun playSkipTarget(player: ExoPlayer, resolved: com.luc4n3x.levyra.domain.Track, play: Boolean) {
        queueEngine.updateTrackAt(queueEngine.state.value.currentIndex, resolved)
        player.setMediaItem(LevyraMediaItemFactory.build(resolved))
        RuntimeHooks.player(RuntimeSignal.PLAYER_PREPARE)
        RuntimeHooks.hot(RuntimeSignal.HOT_PLAYER_PREPARE)
        player.prepare()
        if (play) player.play()
        queueEngine.updatePosition(0L)
        LevyraWidgetCenter.update(
            this,
            resolved.title,
            resolved.artist,
            resolved.largeThumbnailUrl.ifBlank { resolved.thumbnailUrl },
            play
        )
        if (!isLocalPlaybackTrack(resolved)) prefetchServiceQueueNext()
    }

    private fun prefetchServiceQueueNext() {
        if (isLiveRadioMediaItem(mediaSession?.player?.currentMediaItem)) return
        val target = queueEngine.upcoming(1).firstOrNull() ?: return
        prepareQueueNextInternal(target)
    }

    private fun prepareQueueNextInternal(target: Track): Boolean {
        if (!currentAudioSettings.preloadNextTrack) return false
        val snapshot = queueEngine.state.value
        val current = snapshot.currentTrack ?: return false
        val expectedNext = queueEngine.upcoming(1).firstOrNull() ?: return false
        val sourceIdentity = playbackQueueIdentity(current)
        val targetIdentity = playbackQueueIdentity(target)
        if (targetIdentity != playbackQueueIdentity(expectedNext)) return false

        val now = SystemClock.elapsedRealtime()
        preparedQueueNext?.let { prepared ->
            if (queuePrecacheMatchesTransition(
                    preparedSourceIdentity = prepared.sourceIdentity,
                    preparedTargetIdentity = prepared.targetIdentity,
                    currentSourceIdentity = sourceIdentity,
                    currentTargetIdentity = targetIdentity,
                    preparedAtElapsedMs = prepared.preparedAtElapsedMs,
                    nowElapsedMs = now,
                    maxAgeMs = PREPARED_QUEUE_MAX_AGE_MS
                ) && prepared.resolved.streamUrl.isNotBlank()
            ) {
                return true
            }
            if (queuePrecacheMatchesTarget(
                    preparedTargetIdentity = prepared.targetIdentity,
                    requestedTargetIdentity = targetIdentity,
                    preparedAtElapsedMs = prepared.preparedAtElapsedMs,
                    nowElapsedMs = now,
                    maxAgeMs = PREPARED_QUEUE_MAX_AGE_MS
                ) && prepared.resolved.streamUrl.isNotBlank()
            ) {
                preparedQueueNext = prepared.copy(sourceIdentity = sourceIdentity)
                return true
            }
        }

        if (servicePrefetchJob?.isActive == true && servicePrefetchTargetIdentity == targetIdentity) return true
        if (!isLocalPlaybackTrack(target) && !hasInternetCapableNetwork()) return false

        cancelServicePrefetch()
        val requestToken = ++servicePrefetchRequestToken
        servicePrefetchTargetIdentity = targetIdentity
        servicePrefetchJob = serviceScope.launch {
            try {
                val resolved = withContext(Dispatchers.IO) {
                    runCatching { resolveQueueTrack(target) }
                        .onFailure { Timber.d(it, "Service queue prefetch skipped") }
                        .getOrNull()
                } ?: return@launch
                if (!queuePairStillCurrent(sourceIdentity, targetIdentity)) return@launch

                preparedQueueNext = PreparedQueueNext(
                    sourceIdentity = sourceIdentity,
                    targetIdentity = targetIdentity,
                    targetTrackId = target.id,
                    resolved = resolved,
                    preparedAtElapsedMs = SystemClock.elapsedRealtime()
                )
                if (!isLocalPlaybackUri(resolved.streamUrl)) {
                    withContext(Dispatchers.IO) {
                        runCatching { playbackWarmup.prime(resolved, PREPARED_QUEUE_PRIME_BYTES) }
                            .onFailure { Timber.d(it, "Prepared queue warmup skipped") }
                    }
                }
            } finally {
                if (servicePrefetchRequestToken == requestToken) {
                    servicePrefetchTargetIdentity = null
                    servicePrefetchJob = null
                }
            }
        }
        return true
    }

    private fun queuePairStillCurrent(sourceIdentity: String, targetIdentity: String): Boolean {
        val current = queueEngine.state.value.currentTrack?.let(::playbackQueueIdentity) ?: return false
        val next = queueEngine.upcoming(1).firstOrNull()?.let(::playbackQueueIdentity) ?: return false
        return current == sourceIdentity && next == targetIdentity
    }

    private fun preparedQueueTrackForTarget(targetIdentity: String): Track? {
        val prepared = preparedQueueNext ?: return null
        val now = SystemClock.elapsedRealtime()
        if (!queuePrecacheMatchesTarget(
                preparedTargetIdentity = prepared.targetIdentity,
                requestedTargetIdentity = targetIdentity,
                preparedAtElapsedMs = prepared.preparedAtElapsedMs,
                nowElapsedMs = now,
                maxAgeMs = PREPARED_QUEUE_MAX_AGE_MS
            ) || prepared.resolved.streamUrl.isBlank()
        ) {
            if (!isQueuePrecacheFresh(prepared.preparedAtElapsedMs, now, PREPARED_QUEUE_MAX_AGE_MS)) {
                preparedQueueNext = null
            }
            return null
        }
        if (!preparedLocalStreamStillAllowed(prepared.resolved)) {
            preparedQueueNext = null
            return null
        }
        return prepared.resolved
    }

    private fun preparedLocalStreamStillAllowed(track: Track): Boolean {
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() && !isLocalPlaybackUri(track.streamUrl)) return false
        return !track.isPreferredLocalSubstitute() || !isRejectedPreferredLocalStream(track.streamUrl)
    }

    private fun preparedQueueTrackForTransition(sourceIdentity: String, targetIdentity: String): Track? {
        val prepared = preparedQueueNext ?: return null
        val now = SystemClock.elapsedRealtime()
        if (!queuePrecacheMatchesTransition(
                preparedSourceIdentity = prepared.sourceIdentity,
                preparedTargetIdentity = prepared.targetIdentity,
                currentSourceIdentity = sourceIdentity,
                currentTargetIdentity = targetIdentity,
                preparedAtElapsedMs = prepared.preparedAtElapsedMs,
                nowElapsedMs = now,
                maxAgeMs = PREPARED_QUEUE_MAX_AGE_MS
            ) || prepared.resolved.streamUrl.isBlank()
        ) {
            if (!isQueuePrecacheFresh(prepared.preparedAtElapsedMs, now, PREPARED_QUEUE_MAX_AGE_MS)) {
                preparedQueueNext = null
            }
            return null
        }
        if (!preparedLocalStreamStillAllowed(prepared.resolved)) {
            preparedQueueNext = null
            return null
        }
        return prepared.resolved
    }

    private suspend fun awaitPreparedQueueTrackForTransition(
        sourceIdentity: String,
        targetIdentity: String
    ): Track? {
        preparedQueueTrackForTransition(sourceIdentity, targetIdentity)?.let { return it }
        val inFlight = servicePrefetchJob
        if (servicePrefetchTargetIdentity != targetIdentity || inFlight?.isActive != true) return null
        return withTimeoutOrNull(PREPARED_QUEUE_WAIT_MS) {
            while (inFlight.isActive) {
                preparedQueueTrackForTransition(sourceIdentity, targetIdentity)?.let { return@withTimeoutOrNull it }
                delay(25L)
            }
            preparedQueueTrackForTransition(sourceIdentity, targetIdentity)
        }
    }

    private fun clearPreparedQueueNextInternal() {
        preparedQueueNext = null
        cancelServicePrefetch()
    }

    private fun clearPreparedQueueNextIfStaleInternal() {
        val currentIdentity = queueEngine.state.value.currentTrack?.let(::playbackQueueIdentity)
        val nextIdentity = queueEngine.upcoming(1).firstOrNull()?.let(::playbackQueueIdentity)
        if (currentIdentity == null || nextIdentity == null) {
            clearPreparedQueueNextInternal()
            return
        }
        val now = SystemClock.elapsedRealtime()
        preparedQueueNext = preparedQueueNext
            ?.takeIf { it.resolved.streamUrl.isNotBlank() }
            ?.takeIf { prepared ->
                queuePrecacheMatchesTarget(
                    preparedTargetIdentity = prepared.targetIdentity,
                    requestedTargetIdentity = nextIdentity,
                    preparedAtElapsedMs = prepared.preparedAtElapsedMs,
                    nowElapsedMs = now,
                    maxAgeMs = PREPARED_QUEUE_MAX_AGE_MS
                )
            }
            ?.copy(sourceIdentity = currentIdentity)
        if (servicePrefetchTargetIdentity != nextIdentity) cancelServicePrefetch()
    }

    private fun consumePreparedQueueNextInternal(trackId: String) {
        val prepared = preparedQueueNext ?: return
        if (!queuePrecacheMatchesTrackId(prepared.targetTrackId, prepared.resolved.id, trackId)) return
        preparedQueueNext = null
        if (servicePrefetchTargetIdentity == prepared.targetIdentity) cancelServicePrefetch()
    }

    private fun cancelServicePrefetch() {
        servicePrefetchRequestToken++
        servicePrefetchJob?.cancel()
        servicePrefetchJob = null
        servicePrefetchTargetIdentity = null
    }

    private suspend fun resolveQueueTrackPersistently(
        track: com.luc4n3x.levyra.domain.Track
    ): com.luc4n3x.levyra.domain.Track? {
        PreferredLocalAudio.get(this).playableMatch(track.withoutPreferredLocalStream())?.let { return it }
        var attempts = 0
        while (isPlaybackRecoveryExpected() && !isStickyRestoreExpired()) {
            if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled() && !isLocalPlaybackTrack(track) &&
                !hasInternetCapableNetwork() && !PreferredLocalAudio.get(this).isOnDevice(track)
            ) {
                releasePlaybackWakeLock()
                Timber.d("Background queue auto-advance waiting for network")
                delay(5_000L)
                attempts = 0
                continue
            }
            acquirePlaybackWakeLock()
            val resolved = runCatching { resolveQueueTrack(track) }
                .onFailure { Timber.w(it, "Background queue resolution failed") }
                .getOrNull()
            if (resolved != null) return resolved
            if (attempts >= ONLINE_RECOVERY_DELAYS_MS.lastIndex) return null
            delay(ONLINE_RECOVERY_DELAYS_MS[attempts])
            attempts++
        }
        return null
    }

    private suspend fun resolveQueueTrack(queueTrack: com.luc4n3x.levyra.domain.Track): com.luc4n3x.levyra.domain.Track {
        val localAudio = PreferredLocalAudio.get(this)
        val track = localAudio.streamedIdentity(queueTrack.withoutPreferredLocalStream())
        if (com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
            if (isLocalPlaybackTrack(track)) {
                if (isLocalPlaybackUri(track.streamUrl)) return track.copy(videoStreamUrl = "")
                return downloadedQueueTrack(track)
                    ?: resolver.withLocalLibraryStream(track)
                        .takeIf { isLocalPlaybackUri(it.streamUrl) }
                        ?.copy(videoStreamUrl = "")
                    ?: throw IOException("Local Mode: offline file unavailable")
            }
            downloadedQueueTrack(track)?.let { return it.withPreferredLocalStream(it.streamUrl) }
            localAudio.playableMatch(track)?.let { return it }
            throw IOException("Local Mode: track is not available on this device")
        }
        if (track.id.startsWith(SPOTIFY_CLIP_ID_PREFIX) && track.source == "Spotify Samples") {
            if (isSpotifySampleAudioUrl(track.streamUrl)) return track
            return withContext(Dispatchers.IO) {
                SpotifyClipCanvasRegistry.attach(this@PlaybackService)
                val audio = SpotifyClipCanvasRegistry.audio(track) ?: throw IOException("Stream non disponibile")
                track.withSpotifySampleAudio(audio)
            }
        }
        if (track.isPersonalCollectionTrack()) return resolver.resolve(track)
        if (isLocalPlaybackTrack(track)) {
            if (!isLocalPlaybackUri(track.streamUrl)) {
                return downloadedQueueTrack(track)
                    ?: resolver.withLocalLibraryStream(track)
                        .takeIf { isLocalPlaybackUri(it.streamUrl) }
                        ?.copy(videoStreamUrl = "")
                    ?: throw IOException("File offline non disponibile per ${track.title}")
            }
            return track.copy(videoStreamUrl = "")
        }
        localAudio.playableMatch(track)?.let { return it }
        return localAudio.streamOrCopy(track) { resolveOnlineQueueTrack(track) }
    }

    private suspend fun resolveOnlineQueueTrack(track: com.luc4n3x.levyra.domain.Track): com.luc4n3x.levyra.domain.Track {
        val hasYoutubeIdentity = track.videoUrl.contains("youtube.com", true) ||
            track.videoUrl.contains("youtu.be", true) ||
            Regex("^[A-Za-z0-9_-]{11}$").matches(track.id)
        val candidate = if (hasYoutubeIdentity) {
            track
        } else {
            if (!hasInternetCapableNetwork()) throw IOException("Connessione Internet non disponibile")
            val match = musicRepository.searchSongMatch(track.title, track.artist, LevyraPreferences(this).languageCode())
            match?.copy(
                title = track.title.ifBlank { match.title },
                artist = track.artist.ifBlank { match.artist },
                album = track.album.ifBlank { match.album },
                thumbnailUrl = track.thumbnailUrl.ifBlank { match.thumbnailUrl },
                largeThumbnailUrl = track.largeThumbnailUrl.ifBlank { match.largeThumbnailUrl },
                accentStart = track.accentStart,
                accentEnd = track.accentEnd
            ) ?: track
        }
        return resolver.resolve(candidate)
    }

    private fun updateQueueTransitionSettings(settings: LevyraAudioSettings, audioNormalization: Boolean) {
        currentAudioSettings = settings.normalized()
        currentAudioNormalization = audioNormalization
        val autoMixWasRunning = AutoMixMonitor.state.value.phase in AUTOMIX_RUNNING_PHASES
        transitionPlayer?.setPlaybackParameters(
            PlaybackParameters(currentAudioSettings.playbackSpeed, currentAudioSettings.pitch)
        )
        autoMixProcessor.enabled = currentAudioSettings.autoMixEnabled &&
            currentAudioSettings.playbackSpeed == 1f &&
            currentAudioSettings.pitch == 1f
        AutoMixMonitor.update {
            when {
                autoMixProcessor.enabled ->
                    if (it.phase == AutoMixPhase.OFF || it.phase == AutoMixPhase.UNAVAILABLE) it.copy(phase = AutoMixPhase.IDLE, fallbackReason = AutoMixFallbackReason.NONE) else it
                currentAudioSettings.autoMixEnabled ->
                    AutoMixLiveState(phase = AutoMixPhase.UNAVAILABLE, fallbackReason = AutoMixFallbackReason.PLAYBACK_SPEED, modelReady = it.modelReady)
                else -> AutoMixLiveState(phase = AutoMixPhase.OFF, modelReady = it.modelReady)
            }
        }
        val autoMixStopped = autoMixWasRunning && !autoMixProcessor.enabled
        if (autoMixStopped || !currentAudioSettings.autoMixEnabled && (currentAudioSettings.crossfadeSeconds <= 0 || !currentAudioSettings.gaplessEnabled)) {
            cancelQueueTransition()
        }
    }

    private fun startQueueTransitionMonitor(player: ExoPlayer) {
        queueTransitionMonitorJob?.cancel()
        queueTransitionMonitorJob = serviceScope.launch {
            while (isActive) {
                maybePrepareQueueTransition(player)
                delay(250L)
            }
        }
    }

    private fun queueTransitionBlocked(player: ExoPlayer): Boolean {
        if (pureDirect?.requested == true) return true
        if (isLiveRadioMediaItem(player.currentMediaItem) || sleepTimer.isEndOfTrackActive()) return true
        if (isSectionLoopActive) {
            if (queueTransitionJob?.isActive == true) cancelQueueTransition()
            return true
        }
        return queueTransitionJob?.isActive == true || !player.isPlaying || player.playbackState != Player.STATE_READY
    }

    private fun maybePrepareQueueTransition(player: ExoPlayer) {
        if (queueTransitionBlocked(player)) return
        val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: return
        val remaining = duration - player.currentPosition
        val autoMixActive = autoMixProcessor.enabled && autoMixRepository != null
        if (remaining !in 1L..(if (autoMixActive) AUTOMIX_LOOKAHEAD_MS else MAX_TRANSITION_LOOKAHEAD_MS)) return
        val snapshot = queueEngine.state.value
        val current = snapshot.currentTrack ?: return
        val nextIndex = queueEngine.nextPlayableIndex(snapshot) ?: return
        val next = snapshot.tracks.getOrNull(nextIndex) ?: return
        if (abandonedTransitionKey == transitionKey(snapshot.generation, playbackQueueIdentity(next))) return
        val videoMode = player.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true
        if (autoMixActive && duration > AUTOMIX_MIN_TRACK_MS) {
            launchAutoMixTransition(player, snapshot, current, duration, next, nextIndex, videoMode)
            return
        }
        val plan = (
            if (currentAudioSettings.autoMixEnabled) {
                autoMixFallbackPlan(current.copy(durationMs = duration), next, snapshot.repeatMode, videoMode, snapshot.shuffleEnabled)
            } else {
                planAutoMix(
                    current = current.copy(durationMs = duration),
                    next = next,
                    settings = currentAudioSettings,
                    repeatMode = snapshot.repeatMode,
                    videoMode = videoMode,
                    lowRam = adaptivePlaybackPolicy.current(videoMode = false).lowRam,
                    shuffleEnabled = snapshot.shuffleEnabled
                )
            }
        ) ?: return
        if (remaining > plan.preloadLeadMs) return
        queueTransitionJob = serviceScope.launch {
            runQueueTransition(player, snapshot, current, next, nextIndex, plan)
        }
    }

    private fun launchAutoMixTransition(
        player: ExoPlayer,
        snapshot: PlaybackQueueSnapshot,
        current: Track,
        duration: Long,
        next: Track,
        nextIndex: Int,
        videoMode: Boolean
    ) {
        if (videoMode || snapshot.repeatMode == com.luc4n3x.levyra.domain.RepeatMode.One) return
        val lowRam = adaptivePlaybackPolicy.current(videoMode = false).lowRam
        val fallback = autoMixFallbackPlan(current.copy(durationMs = duration), next, snapshot.repeatMode, videoMode, snapshot.shuffleEnabled)
        queueTransitionJob = serviceScope.launch {
            runAutoMixTransition(player, snapshot, current, next, nextIndex, fallback, lowRam)
        }
    }

    private suspend fun runQueueTransition(
        primary: ExoPlayer,
        snapshot: PlaybackQueueSnapshot,
        current: Track,
        target: Track,
        targetQueueIndex: Int,
        plan: AutoMixPlan
    ) {
        val currentIdentity = playbackQueueIdentity(current)
        val targetIdentity = playbackQueueIdentity(target)
        var secondary: ExoPlayer? = null
        try {
            val resolved = awaitPreparedQueueTrackForTransition(currentIdentity, targetIdentity)
                ?: withContext(Dispatchers.IO) { resolveQueueTrack(target) }
            if (!transitionStillValid(snapshot.generation, currentIdentity, targetIdentity, primary)) return
            secondary = prepareTransitionPlayerWithDecoderFallback(
                track = resolved,
                queueSnapshot = snapshot,
                queueIndex = targetQueueIndex
            ) {
                transitionStillValid(snapshot.generation, currentIdentity, targetIdentity, primary)
            } ?: run {
                abandonedTransitionKey = transitionKey(snapshot.generation, targetIdentity)
                return
            }

            while (primary.duration > 0L && primary.duration - primary.currentPosition > plan.transitionMs) {
                if (!transitionStillValid(snapshot.generation, currentIdentity, targetIdentity, primary)) return
                delay(50L)
            }
            if (!transitionStillValid(snapshot.generation, currentIdentity, targetIdentity, primary)) return

            isQueueTransitionInProgress = true
            secondary.play()
            val crossfaded = runCrossfadeRamp(
                outgoing = primary,
                incoming = secondary,
                ramp = CrossfadeRamp(CrossfadeCurve.EqualPower, fixedSpanMs = null, INCOMING_AUDIBLE_TIMEOUT_MS),
                sessionPlayer = primary,
                outgoingRemainingMs = { (primary.duration - primary.currentPosition).coerceAtLeast(0L) }
            ) {
                transitionStillValid(snapshot.generation, currentIdentity, targetIdentity, primary) &&
                    primary.duration - primary.currentPosition <= plan.transitionMs + SEEK_TOLERANCE_MS
            }
            if (!crossfaded) {
                Timber.w("Crossfade incoming player never became audible for %s", resolved.title)
                abandonedTransitionKey = transitionKey(snapshot.generation, targetIdentity)
                return
            }

            val handedOff = queueEngine.handoffNext(
                expectedGeneration = snapshot.generation,
                expectedCurrentIdentity = currentIdentity,
                expectedNextIdentity = targetIdentity,
                resolved = resolved
            )
            if (handedOff == null) {
                Timber.w("Crossfade queue changed before compare-and-set handoff")
                return
            }
            consumePreparedQueueNextInternal(target.id.ifBlank { resolved.id })

            if (!handBackToPrimary(primary, secondary, resolved, targetIdentity)) return
            queueEngine.updatePosition(primary.currentPosition)
            if (!isLocalPlaybackTrack(resolved)) prefetchServiceQueueNext()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Queue crossfade failed")
        } finally {
            finishQueueTransition(primary, secondary)
        }
    }

    private fun analysisKey(track: Track): String =
        TrackLoudnessMemory.key(LevyraMediaItemFactory.mediaId(track), track.source) ?: track.id

    private fun autoMixPreferences(settings: LevyraAudioSettings) = AutoMixPreferences(
        automatic = settings.autoMixAutomatic,
        intensity = settings.autoMixIntensity,
        smartLoop = settings.autoMixSmartLoop,
        harmonicMixing = settings.autoMixHarmonic
    )

    private fun autoMixFallbackPlan(current: Track, next: Track, repeatMode: com.luc4n3x.levyra.domain.RepeatMode, videoMode: Boolean, shuffle: Boolean): AutoMixPlan? =
        planAutoMix(
            current = current,
            next = next,
            settings = currentAudioSettings.copy(
                gaplessEnabled = true,
                crossfadeSeconds = currentAudioSettings.crossfadeSeconds.takeIf { it > 0 } ?: AUTOMIX_FALLBACK_CROSSFADE_SECONDS,
                djSoftMode = true
            ),
            repeatMode = repeatMode,
            videoMode = videoMode,
            lowRam = false,
            shuffleEnabled = shuffle
        )

    private class AutoMixAttempt {
        var secondary: ExoPlayer? = null
        var session: AutoMixRenderSession? = null
        var useFallback = false
    }

    private suspend fun runAutoMixTransition(
        primary: ExoPlayer,
        snapshot: PlaybackQueueSnapshot,
        current: Track,
        target: Track,
        targetQueueIndex: Int,
        fallback: AutoMixPlan?,
        lowRam: Boolean
    ) {
        val repository = autoMixRepository ?: return
        val loader = autoMixRegionLoader ?: return
        val currentIdentity = playbackQueueIdentity(current)
        val targetIdentity = playbackQueueIdentity(target)
        val valid = { transitionStillValid(snapshot.generation, currentIdentity, targetIdentity, primary) }
        val attempt = AutoMixAttempt()
        try {
            performAutoMixTransition(primary, snapshot, current, target, targetQueueIndex, lowRam, repository, loader, valid, attempt)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Timber.w(error, "AutoMix transition failed")
            attempt.useFallback = attempt.session == null
        } finally {
            attempt.session?.let(autoMixProcessor::cancel)
            finishQueueTransition(primary, attempt.secondary)
            AutoMixMonitor.update { if (it.phase == AutoMixPhase.FALLBACK) it else it.copy(phase = AutoMixPhase.IDLE, heardMixSeconds = 0.0) }
        }
        if (attempt.useFallback && valid()) {
            if (fallback != null) runQueueTransition(primary, snapshot, current, target, targetQueueIndex, fallback)
            else abandonedTransitionKey = transitionKey(snapshot.generation, targetIdentity)
        }
    }

    private suspend fun performAutoMixTransition(
        primary: ExoPlayer,
        snapshot: PlaybackQueueSnapshot,
        current: Track,
        target: Track,
        targetQueueIndex: Int,
        lowRam: Boolean,
        repository: AutoMixAnalysisRepository,
        loader: AutoMixRegionLoader,
        valid: () -> Boolean,
        attempt: AutoMixAttempt
    ) {
        val currentIdentity = playbackQueueIdentity(current)
        val targetIdentity = playbackQueueIdentity(target)
        val resolved = resolveAutoMixTarget(currentIdentity, targetIdentity, target, snapshot.generation) ?: return
        if (!valid()) return
        val currentItem = primary.currentMediaItem ?: return
        val incomingItem = LevyraMediaItemFactory.build(resolved)
        val analyses = analyzeAutoMixDecks(primary, repository, current, currentItem, resolved, incomingItem, target.durationMs)
        if (!valid()) return
        val sampleRate = autoMixProcessor.configuredSampleRate
        val plan = planAutoMix(primary, snapshot, current, target, analyses, sampleRate, lowRam, attempt) ?: return
        if (plan.style == TransitionStyle.GAPLESS) {
            autoMixFallback(AutoMixFallbackReason.SAME_RELEASE)
            abandonedTransitionKey = transitionKey(snapshot.generation, targetIdentity)
            return
        }
        val secondary = prepareTransitionPlayerWithDecoderFallback(resolved, snapshot, targetQueueIndex, valid)?.also { attempt.secondary = it } ?: run {
            abandonedTransitionKey = transitionKey(snapshot.generation, targetIdentity)
            return
        }
        secondary.seekTo((plan.incomingHandoverSeconds * 1000).toLong())
        val armed = armAutoMix(primary, snapshot.generation, incomingItem, plan, sampleRate, lowRam, loader, valid, attempt) ?: return
        attempt.session = armed
        AutoMixMonitor.update { it.copy(phase = AutoMixPhase.READY) }
        if (!awaitAutoMixStart(armed, valid)) return
        isQueueTransitionInProgress = true
        AutoMixMonitor.update { it.copy(phase = AutoMixPhase.MIXING) }
        if (!followAutoMix(primary, secondary, armed)) return
        AutoMixMonitor.update { it.copy(phase = AutoMixPhase.HANDOVER) }
        completeAutoMixHandoff(primary, secondary, snapshot.generation, currentIdentity, targetIdentity, target, resolved)
    }

    private fun planAutoMix(
        primary: ExoPlayer,
        snapshot: PlaybackQueueSnapshot,
        current: Track,
        target: Track,
        analyses: Pair<TrackAnalysis?, TrackAnalysis?>?,
        sampleRate: Int,
        lowRam: Boolean,
        attempt: AutoMixAttempt
    ): TransitionPlan? {
        val outgoing = analyses?.first
        val incoming = analyses?.second
        if (outgoing == null || incoming == null) return abandonAutoMix(AutoMixFallbackReason.ANALYSIS_MISSING, attempt)
        if (sampleRate <= 0) return abandonAutoMix(AutoMixFallbackReason.INCOMPATIBLE_OUTPUT, attempt)
        val plan = TransitionPlanner.plan(
            PlannerInput(
                outgoing = outgoing,
                incoming = incoming,
                outgoingDurationSeconds = primary.duration / 1000.0,
                earliestCueSeconds = primary.currentPosition / 1000.0 + AUTOMIX_PREPARE_SECONDS,
                sameRelease = continuesSameRelease(current, target, snapshot.shuffleEnabled),
                preferences = autoMixPreferences(currentAudioSettings),
                maxRegionSeconds = if (lowRam) AUTOMIX_LOW_RAM_REGION_SECONDS else AUTOMIX_REGION_SECONDS
            )
        )
        AutoMixMonitor.update { it.copy(plan = plan) }
        return plan
    }

    private suspend fun armAutoMix(
        primary: ExoPlayer,
        generation: Long,
        incomingItem: MediaItem,
        plan: TransitionPlan,
        sampleRate: Int,
        lowRam: Boolean,
        loader: AutoMixRegionLoader,
        valid: () -> Boolean,
        attempt: AutoMixAttempt
    ): AutoMixRenderSession? {
        val window = plan.incomingRegion(AUTOMIX_REGION_MARGIN_SECONDS)
        val region = loader.load(
            incomingItem,
            window.start,
            window.endInclusive,
            sampleRate,
            autoMixIncomingGain(),
            (if (lowRam) AUTOMIX_LOW_RAM_REGION_SECONDS else AUTOMIX_REGION_SECONDS) + AUTOMIX_REGION_MARGIN_SECONDS
        )
        if (region == null || !valid()) {
            autoMixFallback(AutoMixFallbackReason.DECODE_FAILED)
            attempt.useFallback = region == null
            return null
        }
        val renderer = withContext(Dispatchers.Default) { MixRenderer(plan, sampleRate, region) }
        val armed = AutoMixRenderSession(renderer, generation)
        if (primary.currentPosition / 1000.0 >= plan.outCueSeconds - 0.5 || !autoMixProcessor.arm(armed)) {
            return abandonAutoMix(AutoMixFallbackReason.INCOMPATIBLE_OUTPUT, attempt)
        }
        return armed
    }

    private fun abandonAutoMix(reason: AutoMixFallbackReason, attempt: AutoMixAttempt): Nothing? {
        autoMixFallback(reason)
        attempt.useFallback = true
        return null
    }

    private suspend fun completeAutoMixHandoff(
        primary: ExoPlayer,
        secondary: ExoPlayer,
        generation: Long,
        currentIdentity: String,
        targetIdentity: String,
        target: Track,
        resolved: Track
    ) {
        val handedOff = queueEngine.handoffNext(
            expectedGeneration = generation,
            expectedCurrentIdentity = currentIdentity,
            expectedNextIdentity = targetIdentity,
            resolved = resolved
        )
        if (handedOff == null) {
            Timber.w("AutoMix queue changed before compare-and-set handoff")
            return
        }
        consumePreparedQueueNextInternal(target.id.ifBlank { resolved.id })
        if (!handBackToPrimary(primary, secondary, resolved, targetIdentity)) return
        queueEngine.updatePosition(primary.currentPosition)
        if (!isLocalPlaybackTrack(resolved)) prefetchServiceQueueNext()
    }

    private suspend fun resolveAutoMixTarget(
        currentIdentity: String,
        targetIdentity: String,
        target: Track,
        generation: Long
    ): Track? = awaitPreparedQueueTrackForTransition(currentIdentity, targetIdentity) ?: try {
        withContext(Dispatchers.IO) { resolveQueueTrack(target) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Timber.w(error, "AutoMix next track unavailable")
        abandonedTransitionKey = transitionKey(generation, targetIdentity)
        null
    }

    private suspend fun analyzeAutoMixDecks(
        primary: ExoPlayer,
        repository: AutoMixAnalysisRepository,
        current: Track,
        currentItem: MediaItem,
        resolved: Track,
        incomingItem: MediaItem,
        fallbackDurationMs: Long
    ): Pair<TrackAnalysis?, TrackAnalysis?>? {
        val durationMs = primary.duration
        val incomingDurationMs = resolved.durationMs.takeIf { it > 0 } ?: fallbackDurationMs
        val outgoingKey = analysisKey(current)
        val incomingKey = analysisKey(resolved)
        val outgoingCached = withContext(Dispatchers.IO) { repository.cached(outgoingKey) }
        AutoMixMonitor.update {
            it.copy(
                phase = AutoMixPhase.ANALYZING,
                outgoing = AutoMixDeckInfo(outgoingKey, current.title, current.artist, current.largeThumbnailUrl.ifBlank { current.thumbnailUrl }, outgoingCached),
                incoming = AutoMixDeckInfo(incomingKey, resolved.title, resolved.artist, resolved.largeThumbnailUrl.ifBlank { resolved.thumbnailUrl }, null),
                plan = null,
                heardMixSeconds = 0.0,
                fallbackReason = AutoMixFallbackReason.NONE
            )
        }
        repository.retain(setOf(outgoingKey, incomingKey))
        val outgoingRequest = withContext(Dispatchers.IO) { repository.request(outgoingKey, currentItem, durationMs) }
        val incomingRequest = withContext(Dispatchers.IO) { repository.request(incomingKey, incomingItem, incomingDurationMs) }
        val decisionBudget = (durationMs - primary.currentPosition - AUTOMIX_DECISION_MS).coerceAtLeast(0L)
        val analyses = when {
            decisionBudget > 0L -> withTimeoutOrNull(decisionBudget) { outgoingRequest.await() to incomingRequest.await() }
            outgoingRequest.isCompleted && incomingRequest.isCompleted -> outgoingRequest.await() to incomingRequest.await()
            else -> null
        }
        AutoMixMonitor.update { state ->
            state.copy(
                outgoing = state.outgoing?.copy(analysis = analyses?.first),
                incoming = state.incoming?.copy(analysis = analyses?.second)
            )
        }
        return analyses
    }

    private fun autoMixIncomingGain(): Float {
        val incomingGain = if (transitionNormalization?.enabled == true) transitionNormalization?.metadataGain() else null
        val outgoingGain = if (normalizationProcessor.enabled) normalizationProcessor.appliedGain else 1f
        return ((incomingGain ?: outgoingGain) / outgoingGain.coerceAtLeast(0.05f)).coerceIn(0.1f, 4f)
    }

    private suspend fun awaitAutoMixStart(armed: AutoMixRenderSession, valid: () -> Boolean): Boolean {
        while (armed.status == AutoMixRenderStatus.ARMED) {
            if (!valid()) {
                autoMixProcessor.cancel(armed)
                return false
            }
            delay(CROSSFADE_TICK_MS)
        }
        if (armed.status != AutoMixRenderStatus.MIXING) {
            autoMixFallback(AutoMixFallbackReason.CANCELLED)
            return false
        }
        return true
    }

    private fun autoMixFallback(reason: AutoMixFallbackReason) {
        Timber.d("AutoMix fallback %s", reason)
        AutoMixMonitor.update { it.copy(phase = AutoMixPhase.FALLBACK, fallbackReason = reason) }
    }

    private suspend fun followAutoMix(primary: ExoPlayer, secondary: ExoPlayer, session: AutoMixRenderSession): Boolean {
        val plan = session.plan
        val renderer = session.renderer
        var secondaryStarted = false
        val aligner = HandoffAligner()
        var aligned = false
        while (true) {
            if (autoMixInterrupted(primary, session)) return false
            val heard = (primary.currentPosition / 1000.0 - plan.outCueSeconds).coerceAtLeast(0.0)
            AutoMixMonitor.update { it.copy(heardMixSeconds = heard, peakLevel = session.peakLevel) }
            if (!primary.playWhenReady) {
                if (secondaryStarted) {
                    secondary.pause()
                    aligner.interrupt()
                    aligned = false
                }
                delay(AUTOMIX_POLL_MS)
                continue
            }
            secondaryStarted = driveAutoMixSecondary(secondary, renderer, heard, secondaryStarted)
            if (aligned && !secondary.isPlaying) {
                aligner.interrupt()
                aligned = false
            }
            if (secondaryStarted && !aligned) {
                aligned = stepAutoMixAlignment(aligner, renderer, secondary, heard) ?: return false
            }
            if (autoMixReadyForHandover(session, heard, aligned, secondaryStarted)) {
                if (!secondary.isPlaying) return false
                return runCrossfadeRamp(
                    outgoing = primary,
                    incoming = secondary,
                    ramp = CrossfadeRamp(CrossfadeCurve.EqualGain, PRIMARY_HANDOFF_FADE_MS, INCOMING_AUDIBLE_TIMEOUT_MS),
                    sessionPlayer = primary,
                    outgoingRemainingMs = { Long.MAX_VALUE / 4 }
                ) {
                    session.status == AutoMixRenderStatus.MIXING || session.status == AutoMixRenderStatus.DRAINED
                }
            }
            delay(if (secondaryStarted) CROSSFADE_TICK_MS else AUTOMIX_POLL_MS)
        }
    }

    private fun autoMixInterrupted(primary: ExoPlayer, session: AutoMixRenderSession): Boolean =
        session.status == AutoMixRenderStatus.CANCELLED ||
            session.status == AutoMixRenderStatus.REJECTED ||
            primary.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE ||
            primary.playerError != null

    private fun driveAutoMixSecondary(
        secondary: ExoPlayer,
        renderer: MixRenderer,
        heard: Double,
        started: Boolean
    ): Boolean {
        if (heard >= renderer.plan.unitRateTrackingStart(AUTOMIX_SECONDARY_LEAD_SECONDS) && !started) {
            secondary.volume = 0f
            secondary.seekTo((renderer.incomingReferenceSeconds(heard) * 1000).toLong().coerceAtLeast(0L))
            secondary.play()
            return true
        }
        if (started && !secondary.playWhenReady) secondary.play()
        return started
    }

    private fun stepAutoMixAlignment(aligner: HandoffAligner, renderer: MixRenderer, secondary: ExoPlayer, heard: Double): Boolean? {
        val reference = (renderer.incomingReferenceSeconds(heard) * 1000).toLong()
        return when (
            val step = aligner.step(
                nowMs = SystemClock.elapsedRealtime(),
                primaryPositionMs = secondary.currentPosition,
                primaryPlaying = secondary.isPlaying,
                secondaryPositionMs = reference,
                primaryDurationMs = secondary.duration
            )
        ) {
            HandoffAlignStep.Wait -> false
            is HandoffAlignStep.Seek -> {
                secondary.seekTo(step.positionMs)
                false
            }
            is HandoffAlignStep.Aligned -> true
            is HandoffAlignStep.Unaligned -> {
                Timber.w("AutoMix handover fading with %d ms residual offset", step.offsetMs)
                true
            }
            HandoffAlignStep.PrimarySilent -> null
        }
    }

    private fun autoMixReadyForHandover(session: AutoMixRenderSession, heard: Double, aligned: Boolean, secondaryStarted: Boolean): Boolean {
        val plan = session.plan
        val late = heard >= plan.handoverMixSeconds + AUTOMIX_ALIGN_GRACE_SECONDS
        return (aligned && heard >= plan.handoverMixSeconds) || (secondaryStarted && late) || session.status == AutoMixRenderStatus.DRAINED
    }

    private suspend fun handBackToPrimary(
        primary: ExoPlayer,
        secondary: ExoPlayer,
        resolved: Track,
        targetIdentity: String
    ): Boolean {
        transitionNormalization?.let { normalizationProcessor.continueFromGain(it.appliedGain) }
        primary.volume = 0f
        primary.setMediaItem(
            LevyraMediaItemFactory.build(resolved),
            secondary.currentPosition.coerceAtLeast(0L)
        )
        RuntimeHooks.player(RuntimeSignal.PLAYER_PREPARE)
        RuntimeHooks.hot(RuntimeSignal.HOT_PLAYER_PREPARE)
        primary.prepare()

        if (!awaitPrimaryHandoffReady(primary, secondary, targetIdentity, resolved.title)) return false
        if (!alignPrimaryHandoff(primary, secondary, targetIdentity)) return false
        return runCrossfadeRamp(
            outgoing = secondary,
            incoming = primary,
            ramp = CrossfadeRamp(CrossfadeCurve.EqualGain, PRIMARY_HANDOFF_FADE_MS, INCOMING_AUDIBLE_TIMEOUT_MS),
            sessionPlayer = primary,
            outgoingRemainingMs = { (secondary.duration - secondary.currentPosition).coerceAtLeast(0L) }
        ) {
            handoffStillValid(primary, secondary, targetIdentity)
        }
    }

    private suspend fun finishQueueTransition(primary: ExoPlayer, secondary: ExoPlayer?) {
        val endedWhileTransitionHeld = isQueueTransitionInProgress &&
            primary.playbackState == Player.STATE_ENDED &&
            currentCoroutineContext().isActive
        isQueueTransitionInProgress = false
        primary.volume = currentEffectiveBaseVolume()
        releaseTransitionPlayer(secondary)
        if (!endedWhileTransitionHeld) return
        LevyraWidgetBridge.onTrackCompleted?.invoke()
            ?: skipQueue(forward = true, respectRepeatOne = true, autoAdvance = true)
    }

    private suspend fun prepareTransitionPlayerWithDecoderFallback(
        track: Track,
        queueSnapshot: PlaybackQueueSnapshot,
        queueIndex: Int,
        transitionIsValid: () -> Boolean
    ): ExoPlayer? {
        for (attempt in 0 until 2) {
            val candidate = buildTransitionPlayer(track, queueSnapshot, queueIndex).also { transitionPlayer = it }
            candidate.setPlaybackParameters(
                PlaybackParameters(currentAudioSettings.playbackSpeed, currentAudioSettings.pitch)
            )
            candidate.volume = 0f
            candidate.setMediaItem(LevyraMediaItemFactory.build(track))
            RuntimeHooks.player(RuntimeSignal.PLAYER_PREPARE)
            RuntimeHooks.hot(RuntimeSignal.HOT_PLAYER_PREPARE)
            candidate.prepare()

            val prepared = withTimeoutOrNull(TRANSITION_PREPARE_TIMEOUT_MS) {
                while (candidate.playbackState != Player.STATE_READY) {
                    if (!transitionIsValid()) return@withTimeoutOrNull false
                    if (candidate.playerError != null) return@withTimeoutOrNull false
                    delay(50L)
                }
                true
            } == true
            if (prepared) return candidate

            val decoderError = candidate.playerError
            releaseTransitionPlayer(candidate)
            if (
                attempt == 0 &&
                decoderError != null &&
                NativeAudioIntegration.redirectFailedBackgroundDecoder(decoderError) != null
            ) {
                continue
            }
            return null
        }
        return null
    }

    private suspend fun awaitPrimaryHandoffReady(
        primary: ExoPlayer,
        secondary: ExoPlayer,
        targetIdentity: String,
        title: String
    ): Boolean {
        val startedAt = SystemClock.elapsedRealtime()
        var warned = false
        while (true) {
            if (!handoffStillValid(primary, secondary, targetIdentity)) return false
            if (primary.playbackState == Player.STATE_READY && primary.playerError == null) return true
            if (secondary.playbackState == Player.STATE_ENDED || secondary.playerError != null) return false
            if (!warned && SystemClock.elapsedRealtime() - startedAt >= PRIMARY_HANDOFF_WARN_MS) {
                warned = true
                Timber.w("Crossfade handoff still preparing primary player for %s", title)
            }
            delay(40L)
        }
    }

    private suspend fun alignPrimaryHandoff(
        primary: ExoPlayer,
        secondary: ExoPlayer,
        targetIdentity: String
    ): Boolean {
        val aligner = HandoffAligner()
        while (true) {
            if (!handoffStillValid(primary, secondary, targetIdentity)) return false
            if (primary.playerError != null || secondary.playerError != null) return false
            if (secondary.playbackState == Player.STATE_ENDED) return false
            when (
                val step = aligner.step(
                    nowMs = SystemClock.elapsedRealtime(),
                    primaryPositionMs = primary.currentPosition,
                    primaryPlaying = primary.isPlaying,
                    secondaryPositionMs = secondary.currentPosition,
                    primaryDurationMs = primary.duration
                )
            ) {
                HandoffAlignStep.Wait -> Unit
                is HandoffAlignStep.Seek -> primary.seekTo(step.positionMs)
                is HandoffAlignStep.Aligned -> return true
                is HandoffAlignStep.Unaligned -> {
                    Timber.w("Crossfade handoff fading with %d ms residual offset", step.offsetMs)
                    return true
                }
                HandoffAlignStep.PrimarySilent -> {
                    Timber.w("Crossfade handoff primary player never became audible")
                    return false
                }
            }
            delay(CROSSFADE_TICK_MS)
        }
    }

    private fun handoffStillValid(
        primary: ExoPlayer,
        secondary: ExoPlayer,
        targetIdentity: String
    ): Boolean {
        val current = queueEngine.state.value
        return playbackQueueIdentity(current.currentTrack ?: return false) == targetIdentity &&
            current.repeatMode != com.luc4n3x.levyra.domain.RepeatMode.One &&
            primary.playWhenReady &&
            secondary.playWhenReady &&
            primary.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            primary.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) != true
    }

    private fun buildTransitionPlayer(
        track: Track,
        queueSnapshot: PlaybackQueueSnapshot,
        queueIndex: Int
    ): ExoPlayer {
        val normalization = NormalizationAudioProcessor().apply {
            enabled = currentAudioNormalization || currentAudioSettings.replayGainActive
            configureNormalizationProcessor(
                processor = this,
                settings = currentAudioSettings,
                loudnessKey = TrackLoudnessMemory.key(LevyraMediaItemFactory.mediaId(track), track.source)
                    .takeUnless { track.isLiveRadio() },
                youtubeLoudnessDb = track.youtubeLoudnessDb,
                youtubePerceptualLoudnessDb = track.youtubePerceptualLoudnessDb,
                replayGain = ReplayGainMetadata(
                    trackGainDb = track.replayGainTrackDb,
                    albumGainDb = track.replayGainAlbumDb,
                    trackPeak = track.replayGainTrackPeak,
                    albumPeak = track.replayGainAlbumPeak
                ),
                albumContext = replayGainAlbumContext(
                    snapshot = queueSnapshot,
                    queueIndex = queueIndex,
                    track = track
                )
            )
        }
        transitionNormalization = normalization
        val parametricActive = currentAudioSettings.parametricEqualizerEnabled &&
            currentAudioSettings.activeParametricProfile != null
        val equalizer = LevyraEqualizerAudioProcessor().apply {
            enabled = currentAudioSettings.equalizerEnabled && !parametricActive
            setBandLevels(currentAudioSettings.bandLevels)
            bassBoost = currentAudioSettings.bassBoost
            preampDb = currentAudioSettings.preampDb
            outputProfile = equalizerProcessor.outputProfile
        }
        val parametricEqualizer = LevyraParametricEqualizerAudioProcessor().apply {
            setConfiguration(parametricActive, currentAudioSettings.activeParametricProfile)
        }
        val spatial = StereoSpatialAudioProcessor().apply {
            strength = if (!currentAudioSettings.headphoneSpatializationEnabled && (currentAudioSettings.equalizerEnabled || parametricActive)) {
                currentAudioSettings.virtualizer
            } else {
                0
            }
        }
        val headphone = HeadphoneAudioProcessor().apply { enabled = currentAudioSettings.headphoneSpatializationEnabled }
        transitionHeadphoneProcessor = headphone
        val nightListening = NightListeningAudioProcessor().apply {
            setConfiguration(
                currentAudioSettings.nightListeningEnabled,
                currentAudioSettings.nightListeningPreset,
                currentAudioSettings.nightListeningTrimDb
            )
        }
        val limiter = TruePeakLimiterAudioProcessor().apply {
            enabled = truePeakLimiterRequired(currentAudioSettings, parametricActive, currentAudioNormalization)
        }
        val enhancedAudio = EnhancedAudioProcessor().apply {
            userEnabled = currentAudioSettings.enhancedAudioEnabled
            isRemotePlayback = remotePlaybackStateFlow.value.connected
        }
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildVideoRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                eventHandler: Handler,
                eventListener: VideoRendererEventListener,
                allowedVideoJoiningTimeMs: Long,
                out: ArrayList<Renderer>
            ) = Unit

            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                .setAudioProcessors(
                    arrayOf(
                        enhancedAudio,
                        normalization,
                        equalizer,
                        parametricEqualizer,
                        spatial,
                        headphone,
                        nightListening,
                        AdaptiveGainAudioProcessor(meterOutput = false),
                        limiter,
                        Pcm16OutputAudioProcessor()
                    )
                )
                .withLevyraAudioOutput(context)
                .build()
        }.apply {
            setEnableDecoderFallback(true)
            setMediaCodecSelector(NativeAudioIntegration.mediaCodecSelector)
            setExtensionRendererMode(NativeAudioIntegration.EXTENSION_RENDERER_MODE)
        }
        val builder = ExoPlayer.Builder(this)
            .setRenderersFactory(renderers)
            .setMediaSourceFactory(sharedMediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false
            )
            .setHandleAudioBecomingNoisy(false)
        activeCustomBufferProfile?.let { profile ->
            builder.setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        profile.minBufferMs,
                        profile.maxBufferMs,
                        transitionPlaybackBufferMs(profile.playbackBufferMs),
                        profile.rebufferMs
                    )
                    .setBackBuffer(profile.backBufferMs, false)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            )
        }
        return builder
            .build()
            .raisePlaybackThreadPriority()
            .also { transitionPlayer ->
                preferredAudioRouteKey
                    ?.let { findLevyraAudioOutputDevice(audioManager, it) }
                    ?.let(transitionPlayer::setPreferredAudioDevice)
                transitionPlayer.addAnalyticsListener(EnhancedAudioSourceFormatListener(enhancedAudio, "transition"))
                RuntimeHooks.attachPlayer(transitionPlayer)
            }
    }

    private suspend fun runCrossfadeRamp(
        outgoing: ExoPlayer,
        incoming: ExoPlayer,
        ramp: CrossfadeRamp,
        sessionPlayer: ExoPlayer,
        outgoingRemainingMs: () -> Long,
        isValid: () -> Boolean
    ): Boolean {
        while (true) {
            if (!outgoing.playWhenReady || !incoming.playWhenReady || !isValid()) {
                throw CancellationException("Playback paused during crossfade")
            }
            if (sessionPlayer.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                throw CancellationException("Playback suppressed during crossfade")
            }
            val base = currentEffectiveBaseVolume()
            when (
                val step = ramp.step(
                    nowMs = SystemClock.elapsedRealtime(),
                    incomingPositionMs = incoming.currentPosition,
                    incomingPlaying = incoming.isPlaying,
                    outgoingRemainingMs = outgoingRemainingMs()
                )
            ) {
                is CrossfadeRampStep.Gains -> {
                    outgoing.volume = step.outgoing * base
                    incoming.volume = step.incoming * base
                }
                CrossfadeRampStep.Complete -> {
                    outgoing.volume = 0f
                    incoming.volume = base
                    return true
                }
                CrossfadeRampStep.IncomingSilent -> return false
            }
            delay(CROSSFADE_TICK_MS)
        }
    }

    private fun transitionKey(generation: Long, targetIdentity: String): String = "$generation:$targetIdentity"

    private fun transitionStillValid(
        generation: Long,
        currentIdentity: String,
        targetIdentity: String,
        player: ExoPlayer
    ): Boolean {
        val current = queueEngine.state.value
        return current.generation == generation &&
            playbackQueueIdentity(current.currentTrack ?: return false) == currentIdentity &&
            current.repeatMode != com.luc4n3x.levyra.domain.RepeatMode.One &&
            !sleepTimer.isEndOfTrackActive() &&
            queueEngine.upcoming(1).firstOrNull()?.let(::playbackQueueIdentity) == targetIdentity &&
            player.playWhenReady &&
            player.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) != true
    }

    private fun applyPlaybackTrackSelection(player: ExoPlayer, mediaItem: MediaItem?) {
        val videoMode = mediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true
        val disableVideo = PlaybackTrackSelectionPolicy.disableVideoTracks(videoMode)
        runCatching {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disableVideo)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .setPreferredTextLanguage(null)
                .build()
        }.onFailure { Timber.w(it, "Track selection update failed") }
    }

    private fun applyVideoSubtitleSelection(player: ExoPlayer, subtitleId: String) {
        val videoMode = player.currentMediaItem?.mediaMetadata?.extras
            ?.getBoolean(EXTRA_VIDEO_MODE, false) == true
        val selection = subtitleId.takeIf { videoMode && it.isNotBlank() }?.let { requestedId ->
            player.currentTracks.groups.firstNotNullOfOrNull { group ->
                if (group.type != C.TRACK_TYPE_TEXT) return@firstNotNullOfOrNull null
                val index = (0 until group.length).firstOrNull { group.getTrackFormat(it).id == requestedId }
                    ?: return@firstNotNullOfOrNull null
                TrackSelectionOverride(group.mediaTrackGroup, listOf(index))
            }
        }
        runCatching {
            val builder = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, selection == null)
                .setPreferredTextLanguage(null)
            if (selection != null) builder.setOverrideForType(selection)
            player.trackSelectionParameters = builder.build()
        }.onFailure { Timber.w(it, "Subtitle track selection update failed") }
    }

    private fun startMemoryGuard(player: ExoPlayer) {
        memoryGuardJob?.cancel()
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val threshold = PlaybackMemoryGuardPolicy.thresholdBytes(
            totalDeviceMemoryBytes = memoryInfo.totalMem,
            lowRamDevice = activityManager.isLowRamDevice
        )
        memoryGuardJob = serviceScope.launch {
            while (isActive) {
                delay(PlaybackMemoryGuardPolicy.SAMPLE_INTERVAL_MS)
                if (!player.isPlaying) {
                    memoryGuardHighSamples = 0
                    continue
                }
                val nativeAllocatedBytes = withContext(Dispatchers.Default) { Debug.getNativeHeapAllocatedSize() }
                if (activePlayer !== player || !player.isPlaying) {
                    memoryGuardHighSamples = 0
                    continue
                }
                memoryGuardHighSamples = PlaybackMemoryGuardPolicy.nextHighSampleCount(
                    current = memoryGuardHighSamples,
                    nativeAllocatedBytes = nativeAllocatedBytes,
                    thresholdBytes = threshold
                )
                val now = SystemClock.elapsedRealtime()
                if (
                    PlaybackMemoryGuardPolicy.shouldRecycle(
                        highSamples = memoryGuardHighSamples,
                        nowElapsedMs = now,
                        lastRecycleElapsedMs = lastMemoryRecycleElapsedMs
                    )
                ) {
                    memoryGuardHighSamples = 0
                    lastMemoryRecycleElapsedMs = now
                    recyclePlaybackPipeline(player, threshold, nativeAllocatedBytes)
                }
            }
        }
    }

    private fun recyclePlaybackPipeline(
        player: ExoPlayer,
        thresholdBytes: Long,
        nativeAllocatedBytes: Long
    ) {
        val item = player.currentMediaItem ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val resumePlayback = player.playWhenReady
        Timber.w(
            "Native playback memory %d bytes above %d, recycling playback pipeline",
            nativeAllocatedBytes,
            thresholdBytes
        )
        cancelQueueTransition()
        clearPreparedQueueNextInternal()
        runCatching { player.stop() }.onFailure { Timber.w(it, "Memory guard stop failed") }
        runCatching { player.clearMediaItems() }.onFailure { Timber.w(it, "Memory guard clear failed") }
        runCatching {
            player.setMediaItem(item, position)
            RuntimeHooks.player(
                action = RuntimeSignal.PLAYER_PREPARE,
                mode = if (item.mediaMetadata.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) {
                    RuntimeSignal.MODE_VIDEO
                } else {
                    RuntimeSignal.MODE_AUDIO
                }
            )
            RuntimeHooks.hot(RuntimeSignal.HOT_PLAYER_PREPARE)
            player.prepare()
            player.playWhenReady = resumePlayback
        }.onFailure { Timber.w(it, "Memory guard playback restore failed") }
    }

    private fun cancelQueueTransition() {
        queueTransitionJob?.cancel()
        queueTransitionJob = null
        isQueueTransitionInProgress = false
        activePlayer?.volume = currentEffectiveBaseVolume()
        releaseTransitionPlayer()
    }

    private fun currentEffectiveBaseVolume(): Float {
        val wakeState = _gentleWakeRuntimeStateFlow.value
        val baseline = sleepFadeBaselineVolume ?: 1f
        val targetMultiplier = PlaybackPriorityCoordinator.effectivePlayerVolume(
            gentleWakeActive = wakeState.active,
            gentleWakeVolume = wakeState.currentVolumeFraction,
            sleepFadeVolume = sleepTimer.currentFadeVolume()
        )
        return (baseline * targetMultiplier).coerceIn(0f, 1f)
    }

    private fun applySleepTimbreSoftness(softness: Float) {
        val previousActive = sleepTimbreProcessor.currentTargetSoftness() > 0.001f
        sleepTimbreProcessor.setTargetSoftness(softness)
        val nowActive = sleepTimbreProcessor.currentTargetSoftness() > 0.001f
        if (previousActive != nowActive) {
            refreshAudioOffloadPolicy()
        }
    }

    private fun applySleepFadeVolume(volume: Float) {
        val player = mediaSession?.player ?: return
        if (volume >= 1f) {
            val baseline = sleepFadeBaselineVolume ?: return
            sleepFadeBaselineVolume = null
            runCatching { player.volume = baseline }
                .onFailure { Timber.w(it, "Sleep timer volume restore failed") }
            return
        }
        if (pureDirect?.requested == true && pureDirect?.controlsGain != true) return
        val baseline = sleepFadeBaselineVolume ?: player.volume.also { sleepFadeBaselineVolume = it }
        runCatching { player.volume = (baseline * volume).coerceIn(0f, 1f) }
            .onFailure { Timber.w(it, "Sleep timer fade failed") }
    }

    private fun resumeAfterRouteReconnect() {
        val player = mediaSession?.player ?: return
        refreshAudioOutputProfile()
        if (!lostRouteWasBluetooth || !routedOutputIsBluetooth) return
        val eligible = PlaybackAutomationPolicy.shouldResumeOnRouteReconnect(
            enabled = automationSettings.resumeOnBluetoothReconnect,
            pausedByRouteLossAtMs = pausedByRouteLossAtMs,
            nowMs = SystemClock.elapsedRealtime(),
            playerReady = player.playbackState == Player.STATE_READY,
            hasQueueItem = player.mediaItemCount > 0 && player.currentMediaItem != null,
            alreadyPlaying = player.playWhenReady
        )
        if (!eligible) return
        pausedByRouteLossAtMs = null
        lostRouteWasBluetooth = false
        runCatching { player.play() }.onFailure { Timber.w(it, "Bluetooth resume failed") }
    }

    private fun pausePlaybackIfMuted() {
        val player = mediaSession?.player ?: return
        val manager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val streamVolume = runCatching { manager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(1)
        if (!PlaybackAutomationPolicy.shouldPauseForMute(automationSettings.pauseOnMute, streamVolume, player.isPlaying)) {
            return
        }
        pausedByRouteLossAtMs = null
        lostRouteWasBluetooth = false
        runCatching { player.pause() }.onFailure { Timber.w(it, "Mute pause failed") }
    }

    private fun replaceUnplayableStream(error: PlaybackException) {
        if (streamedAudioTrack() == null) return abandonUnrecoverableTrack()
        val request = captureRecoveryRequest()
        serviceScope.launch {
            val copyReady = streamFallsBackToCopy()
            if (!isRecoveryRequestCurrent(request)) return@launch
            val replaceable = copyReady || streamedAudioTrack()?.let(AudioVersionChoices::setAsideUnplayable) == true
            if (replaceable) scheduleServiceRecovery(error) else abandonUnrecoverableTrack()
        }
    }

    private suspend fun streamFallsBackToCopy(): Boolean =
        streamedAudioTrack()?.let { PreferredLocalAudio.get(this).fallsBackToCopy(it) } == true

    private fun streamedAudioTrack(): Track? {
        if (isCurrentPlaybackLocal()) return null
        if (mediaSession?.player?.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) return null
        return queueEngine.state.value.currentTrack?.takeIf { PreferredLocalAudio.get(this).streamMayReplaceCopy(it) }
    }

    private fun abandonUnrecoverableTrack() {
        serviceRecoveryExhausted = true
        markPlaybackExpected(false, force = true)
        releasePlaybackWakeLock()
        skipUnrecoverableTrack()
    }

    private fun skipUnrecoverableTrack() {
        val player = mediaSession?.player ?: return
        if (isLiveRadioMediaItem(player.currentMediaItem)) return
        val hasQueueItem = player.mediaItemCount > 0
        if (!playbackFailureGuard.shouldSkipAfterUnrecoverableError(
                enabled = automationSettings.skipUnrecoverableErrors,
                hasQueueItem = hasQueueItem
            )
        ) {
            return
        }
        Timber.w("Skipping track after unrecoverable playback error")
        skipQueue(forward = true, respectRepeatOne = false, autoAdvance = true) { playing ->
            serviceRecoveryExhausted = false
            serviceRecoveryAttempts = 0
            markPlaybackExpected(playing, force = true)
        }
    }

    private fun updateDeviceVolumeReceiver(enabled: Boolean) {
        if (enabled == deviceVolumeReceiverRegistered) return
        if (enabled) {
            val filter = IntentFilter(VOLUME_CHANGED_ACTION)
            val registered = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(deviceVolumeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    registerReceiver(deviceVolumeReceiver, filter)
                }
            }.isSuccess
            deviceVolumeReceiverRegistered = registered
        } else {
            runCatching { unregisterReceiver(deviceVolumeReceiver) }
            deviceVolumeReceiverRegistered = false
        }
    }

    private fun pausePlaybackForSleepTimer() {
        pausePlaybackForSleepTimer(PlaybackSleepTimerMode.CLASSIC)
        if (true) return
        cancelQueueTransition()
        mediaSession?.player?.pause()
    }

    private fun pausePlaybackForSleepTimer(
        mode: PlaybackSleepTimerMode
    ) {
        if (mode == PlaybackSleepTimerMode.SLEEP_WITH_MUSIC) {
            captureMorningResumeSnapshotIfNeeded()
        }
        applySleepTimbreSoftness(0f)
        applySleepFadeVolume(1f)
        cancelQueueTransition()
        sleepTimerPauses++
        mediaSession?.player?.pause()
    }

    private fun captureMorningResumeSnapshotIfNeeded() {
        val prefs = LevyraPreferences(this)
        val currentSleepSettings = sleepWithMusicSettings.normalized()
        if (!currentSleepSettings.morningResumeEnabled) return
        val player = mediaSession?.player ?: activePlayer ?: return
        val queueSnapshot = queueEngine.state.value
        val activeTrack = queueSnapshot.currentTrack ?: return
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val now = ZonedDateTime.now()
        val promptAt = MorningResumeSnapshot.computeMorningPromptTime(
            now = now,
            sleepSettings = currentSleepSettings,
            gentleWakeSettings = prefs.gentleWakeSettings()
        )
        val snapshot = MorningResumeSnapshot(
            track = activeTrack,
            positionMs = if (activeTrack.isLiveRadio()) 0L else positionMs,
            queue = queueSnapshot.tracks.ifEmpty { listOf(activeTrack) },
            queueIndex = queueSnapshot.currentIndex.coerceAtLeast(0),
            shuffleEnabled = queueSnapshot.shuffleEnabled,
            repeatMode = queueSnapshot.repeatMode,
            isLiveRadio = activeTrack.isLiveRadio(),
            radioStationUuid = activeTrack.id.removePrefix("live-radio:"),
            capturedAtEpochMs = now.toInstant().toEpochMilli(),
            promptAtEpochMs = promptAt.toInstant().toEpochMilli(),
            dismissed = false
        )
        serviceScope.launch(Dispatchers.IO) {
            prefs.setMorningResumeSnapshot(snapshot)
            GentleWakeScheduler.scheduleMorningResumePrompt(this@PlaybackService, snapshot)
        }
    }

    private fun isAndroidAutoSessionConnected(): Boolean {
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
        if (uiModeManager?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_CAR) {
            return true
        }
        val controllers = mediaSession?.connectedControllers.orEmpty()
        return controllers.any { info ->
            val pkg = info.packageName
            pkg.contains("projection.gearhead", ignoreCase = true) ||
                pkg.contains("android.auto", ignoreCase = true) ||
                pkg.contains("com.google.android.carassistant", ignoreCase = true)
        }
    }

    private fun syncMotionGestureContext() {
        val playing = activePlayer?.isPlaying == true
        val alarmRinging = _gentleWakeRuntimeStateFlow.value.active &&
            !_gentleWakeRuntimeStateFlow.value.previewActive
        motionGestureController.updatePlaybackContext(
            playing = playing,
            alarmRinging = alarmRinging,
            autoConnected = isAndroidAutoSessionConnected()
        )
    }

    private fun handleMotionFlipToPause() {
        val player = mediaSession?.player ?: activePlayer ?: return
        if (!player.isPlaying) return
        pausedByRouteLossAtMs = null
        lostRouteWasBluetooth = false
        runCatching { player.pause() }.onFailure { Timber.w(it, "Flip-to-pause failed") }
    }

    private fun handleMotionShakeToSkip() {
        val player = mediaSession?.player ?: activePlayer ?: return
        if (!player.isPlaying || !canSkipToNextTrack()) return
        val widgetNext = LevyraWidgetBridge.onNext
        if (widgetNext != null) {
            widgetNext.invoke()
        } else {
            skipQueue(forward = true, respectRepeatOne = false, allowRewind = false)
        }
    }

    private fun startGentleWakeInternal(
        settings: GentleWakeSettings,
        isPreview: Boolean
    ) {
        val normalized = settings.normalized()
        if (pureDirect?.requested == true) pureDirect?.disable(resume = false)
        sleepTimer.cancel()
        applySleepTimbreSoftness(0f)
        gentleWakeCrescendoJob?.cancel()
        gentleWakeCrescendoJob = serviceScope.launch {
            val prefs = LevyraPreferences(this@PlaybackService)
            val languageCode = prefs.languageCode()
            val resolved = withContext(Dispatchers.IO) {
                GentleWakePlaybackCoordinator.resolveAlarmSource(
                    context = this@PlaybackService,
                    settings = normalized,
                    languageCode = languageCode
                )
            }
            val firstTrack = resolved.tracks.firstOrNull() ?: return@launch
            val totalDurationMs = if (isPreview) {
                15_000L
            } else {
                normalized.crescendoMinutes * 60_000L
            }
            val initialVol = GentleWakeCurve.volumeAt(0L, totalDurationMs, normalized.maxVolumeFraction)
            _gentleWakeRuntimeStateFlow.value = GentleWakeRuntimeState(
                active = true,
                snoozedUntilEpochMs = 0L,
                currentVolumeFraction = initialVol,
                targetVolumeFraction = normalized.maxVolumeFraction,
                crescendoDurationMs = totalDurationMs,
                elapsedMs = 0L,
                sourceTitle = resolved.displayTitle,
                usingEmergencyFallback = resolved.usingEmergencyFallback,
                previewActive = isPreview
            )
            syncMotionGestureContext()

            if (!isPreview) {
                GentleWakeScheduler.postGentleWakeRingingNotification(
                    context = this@PlaybackService,
                    languageCode = languageCode,
                    sourceTitle = resolved.displayTitle,
                    usingEmergencyFallback = resolved.usingEmergencyFallback
                )
                GentleWakeScheduler.apply(this@PlaybackService, normalized)
            }

            val player = activePlayer ?: return@launch
            cancelQueueTransition()
            val playTrack = gentleWakePlayableTrack(firstTrack)
            val alarmTracks = if (playTrack == null) {
                listOf(gentleWakeToneTrack(languageCode))
            } else {
                resolved.tracks
            }
            gentleWakePlayingTone = playTrack == null ||
                playTrack.id == GentleWakeToneGenerator.BUILT_IN_TONE_TRACK_ID

            if (queueEngine.isTransientPlaybackActive) {
                queueEngine.replaceTransient(alarmTracks, 0)
            } else {
                val preserved = queueEngine.state.value
                gentleWakePreservedQueue = preserved
                gentleWakePreservedRepeatMode = player.repeatMode
                queueEngine.beginTransientPlayback(preserved, alarmTracks, 0)
            }
            if (playTrack == null) markGentleWakeEmergencyFallback(languageCode)
            setGentleWakeAlarmAudio(player, alarmActive = true)
            player.volume = initialVol
            player.repeatMode = if (alarmTracks.size <= 1) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
            player.setMediaItem(LevyraMediaItemFactory.build(playTrack ?: alarmTracks.first()), 0L)
            player.prepare()
            player.play()

            runGentleWakeRamp(player, totalDurationMs, normalized.maxVolumeFraction, isPreview)
        }
    }

    private suspend fun gentleWakePlayableTrack(firstTrack: Track): Track? {
        val local = firstTrack.streamUrl.startsWith("file://") ||
            firstTrack.streamUrl.startsWith("content://") ||
            firstTrack.streamUrl.startsWith("/")
        if (local) return firstTrack
        if (firstTrack.isLiveRadio()) {
            return firstTrack.takeIf(GentleWakePlaybackCoordinator::isRemoteAlarmCandidate)
        }
        return withContext(Dispatchers.IO) {
            runCatching { resolveSkipTarget(firstTrack, autoAdvance = false) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
        }
    }

    private fun setGentleWakeAlarmAudio(player: ExoPlayer, alarmActive: Boolean) {
        if (alarmActive) {
            if (gentleWakeRestoreAudioAttributes == null) gentleWakeRestoreAudioAttributes = player.audioAttributes
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_ALARM)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false
            )
        } else {
            val restore = gentleWakeRestoreAudioAttributes ?: return
            gentleWakeRestoreAudioAttributes = null
            player.setAudioAttributes(restore, true)
        }
    }

    private suspend fun gentleWakeToneTrack(languageCode: String): Track {
        val copy = com.luc4n3x.levyra.ui.i18n.smartListeningCopyForCode(languageCode)
        return withContext(Dispatchers.IO) {
            GentleWakeToneGenerator.ensureToneTrack(
                context = this@PlaybackService,
                title = copy.builtInToneName,
                subtitle = copy.builtInToneSubtitle
            )
        }
    }

    private fun markGentleWakeEmergencyFallback(languageCode: String) {
        val state = _gentleWakeRuntimeStateFlow.value
        if (!state.active) return
        val toneName = com.luc4n3x.levyra.ui.i18n.smartListeningCopyForCode(languageCode).builtInToneName
        _gentleWakeRuntimeStateFlow.value = state.copy(sourceTitle = toneName, usingEmergencyFallback = true)
        if (!state.previewActive) {
            GentleWakeScheduler.postGentleWakeRingingNotification(
                context = this,
                languageCode = languageCode,
                sourceTitle = toneName,
                usingEmergencyFallback = true
            )
        }
    }

    private suspend fun fallBackToGentleWakeTone(player: ExoPlayer) {
        if (gentleWakePlayingTone) return
        gentleWakePlayingTone = true
        val languageCode = LevyraPreferences(this).languageCode()
        val tone = gentleWakeToneTrack(languageCode)
        if (!_gentleWakeRuntimeStateFlow.value.active) return
        Timber.w("GentleWake source failed; ringing the built-in tone")
        queueEngine.replaceTransient(listOf(tone), 0)
        markGentleWakeEmergencyFallback(languageCode)
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.setMediaItem(LevyraMediaItemFactory.build(tone), 0L)
        player.prepare()
        player.play()
    }

    private suspend fun CoroutineScope.runGentleWakeRamp(
        player: ExoPlayer,
        totalDurationMs: Long,
        maxVolumeFraction: Float,
        isPreview: Boolean
    ) {
        val requestedAtMs = SystemClock.elapsedRealtime()
        var rampStartedAtMs = -1L
        var lastHealthyAtMs = requestedAtMs
        while (isActive && _gentleWakeRuntimeStateFlow.value.active) {
            val nowMs = SystemClock.elapsedRealtime()
            val playbackReady = player.playbackState == Player.STATE_READY
            if (playbackReady || !player.playWhenReady) lastHealthyAtMs = nowMs
            if (!gentleWakePlayingTone && GentleWakePlaybackCoordinator.shouldFallBackToTone(
                    hasPlayerError = player.playerError != null,
                    playWhenReady = player.playWhenReady,
                    playbackReady = playbackReady,
                    lastHealthyAtMs = lastHealthyAtMs,
                    nowMs = nowMs
                )
            ) {
                fallBackToGentleWakeTone(player)
                lastHealthyAtMs = SystemClock.elapsedRealtime()
            }
            if (rampStartedAtMs < 0L &&
                (player.isPlaying || nowMs - requestedAtMs >= GENTLE_WAKE_RAMP_START_GRACE_MS)
            ) {
                rampStartedAtMs = nowMs
            }
            val elapsed = if (rampStartedAtMs < 0L) 0L else (nowMs - rampStartedAtMs).coerceAtLeast(0L)
            val nextVol = GentleWakeCurve.volumeAt(elapsed, totalDurationMs, maxVolumeFraction)
            player.volume = nextVol
            _gentleWakeRuntimeStateFlow.value = _gentleWakeRuntimeStateFlow.value.copy(
                currentVolumeFraction = nextVol,
                elapsedMs = elapsed.coerceAtMost(totalDurationMs)
            )
            if (isPreview && elapsed >= totalDurationMs) {
                stopGentleWakeInternal(markDismissedForToday = false)
                return
            }
            delay(200L)
        }
    }

    private fun snoozeGentleWakeInternal(customDelayMs: Long? = null) {
        gentleWakeCrescendoJob?.cancel()
        gentleWakeCrescendoJob = serviceScope.launch {
            val player = activePlayer
            val startVol = player?.volume ?: _gentleWakeRuntimeStateFlow.value.currentVolumeFraction
            val fadeDurationMs = 900L
            val startedAt = SystemClock.elapsedRealtime()
            while (player != null && isActive) {
                val elapsed = SystemClock.elapsedRealtime() - startedAt
                if (elapsed >= fadeDurationMs) break
                player.volume = GentleWakeCurve.snoozeFadeOutVolume(startVol, elapsed, fadeDurationMs)
                delay(60L)
            }
            player?.pause()
            player?.volume = 1f
            player?.let { setGentleWakeAlarmAudio(it, alarmActive = false) }
            player?.repeatMode = playerRepeatMode(queueEngine.state.value.repeatMode, remote = false)
            val settings = LevyraPreferences(this@PlaybackService).gentleWakeSettings()
            val snoozeUntil = GentleWakeScheduler.scheduleSnooze(this@PlaybackService, settings, customDelayMs)
            GentleWakeScheduler.cancelGentleWakeNotification(this@PlaybackService)
            _gentleWakeRuntimeStateFlow.value = GentleWakeRuntimeState(
                active = false,
                snoozedUntilEpochMs = snoozeUntil,
                targetVolumeFraction = settings.maxVolumeFraction
            )
            syncMotionGestureContext()
        }
    }

    private fun stopGentleWakeInternal(markDismissedForToday: Boolean) {
        gentleWakeCrescendoJob?.cancel()
        gentleWakeCrescendoJob = null
        val player = activePlayer
        val wasPreview = _gentleWakeRuntimeStateFlow.value.previewActive
        player?.pause()
        player?.volume = 1f
        player?.let { setGentleWakeAlarmAudio(it, alarmActive = false) }
        gentleWakePreservedQueue?.let { preserved ->
            gentleWakePreservedQueue = null
            player?.repeatMode = gentleWakePreservedRepeatMode
            player?.stop()
            player?.clearMediaItems()
            queueEngine.endTransientPlayback(preserved)
        }
        GentleWakeScheduler.cancelGentleWakeNotification(this)
        _gentleWakeRuntimeStateFlow.value = GentleWakeRuntimeState()
        syncMotionGestureContext()
        if (markDismissedForToday && !wasPreview) {
            serviceScope.launch(Dispatchers.IO) {
                val prefs = LevyraPreferences(this@PlaybackService)
                val updated = prefs.gentleWakeSettings().copy(dismissedDateIso = LocalDate.now().toString())
                prefs.setGentleWakeSettings(updated)
                GentleWakeScheduler.clearSnooze(this@PlaybackService, updated)
            }
        }
    }

    private fun releaseTransitionPlayer(expected: ExoPlayer? = null) {
        val player = transitionPlayer ?: return
        if (expected != null && player !== expected) return
        transitionPlayer = null
        transitionNormalization = null
        transitionHeadphoneProcessor = null
        runCatching { player.pause() }
            .onFailure { Timber.w(it, "Queue crossfade secondary pause failed") }
        runCatching { player.clearMediaItems() }
            .onFailure { Timber.w(it, "Queue crossfade secondary clear failed") }
        runCatching { player.release() }
            .onFailure { Timber.w(it, "Queue crossfade secondary release failed") }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (shouldCancelPrefetchForMemoryPressure(level)) {
            clearPreparedQueueNextInternal()
            cancelQueueTransition()
        }
    }

    private fun shouldCancelPrefetchForMemoryPressure(level: Int): Boolean =
        level == RUNNING_LOW_LEVEL ||
            level == RUNNING_CRITICAL_LEVEL ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        CrashReporting.record("playback service task removed")
        val player = mediaSession?.player
        val playbackExpected = playbackStateStore.getBoolean(KEY_PLAYBACK_EXPECTED, false)
        uiRecoveryAvailable = false
        activePlayer?.let(::takeOverLiveRadioReconnect)
        val keepAlive = player != null && keepServiceAfterTaskRemoval(
            hasMedia = player.mediaItemCount > 0,
            playbackState = player.playbackState,
            playWhenReady = player.playWhenReady,
            playbackExpected = playbackExpected,
            reconnectingLiveRadio = liveRadioReconnectJob?.isActive == true
        )
        if (!keepAlive) pauseAllPlayersAndStopSelf()
    }

    private fun trackSmartResume(player: Player, playWhenReady: Boolean, reason: Int) {
        val mediaKey = player.currentMediaItem?.mediaId.orEmpty()
        if (playWhenReady) {
            if (player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) applySmartResume(player)
            return
        }
        when (reason) {
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> smartResumeTracker.onInterrupted(SmartResumeCause.FocusLoss, mediaKey)
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> smartResumeTracker.onInterrupted(SmartResumeCause.OutputLost, mediaKey)
            Player.PLAY_WHEN_READY_CHANGE_REASON_SUPPRESSED_TOO_LONG -> smartResumeTracker.onInterrupted(SmartResumeCause.SuppressedOutput, mediaKey)
            else -> smartResumeTracker.onUserTookControl()
        }
    }

    private fun applySmartResume(player: Player) {
        if (!smartResumeTracker.hasPendingInterruption) return
        val settings = requestedAudioSettings
        val duration = player.duration
        val target = smartResumeTracker.onResumed(
            enabled = settings.smartResumeEnabled,
            profile = settings.smartResumeProfile,
            minPauseSeconds = settings.smartResumeMinPauseSeconds,
            media = SmartResumeMedia(
                key = player.currentMediaItem?.mediaId.orEmpty(),
                positionMs = player.currentPosition,
                durationMs = if (duration == C.TIME_UNSET) 0L else duration,
                seekable = player.isCurrentMediaItemSeekable,
                live = player.isCurrentMediaItemLive || isLiveRadioMediaItem(player.currentMediaItem)
            )
        ) ?: return
        player.seekTo(target)
    }

    override fun onDestroy() {
        CrashReporting.record("playback service destroyed")
        AdaptiveListeningBus.setPlaybackActive(false)
        RuntimeHooks.dsp(RuntimeSignal.DSP_RELEASED)
        queueSkipJob?.cancel()
        clearPreparedQueueNextInternal()
        serviceRecoveryJob?.cancel()
        stickyRestoreJob?.cancel()
        playbackWatchdogJob?.cancel()
        cancelQueueTransition()
        memoryGuardJob?.cancel()
        castHandoffJob?.cancel()
        queueTransitionMonitorJob?.cancel()
        sleepTimerStateJob?.cancel()
        automationSettingsJob?.cancel()
        motionControlSettingsJob?.cancel()
        sleepWithMusicSettingsJob?.cancel()
        gentleWakeCrescendoJob?.cancel()
        motionGestureController.release()
        systemMediaActions?.detach()
        systemMediaActions = null
        studioWidgetSync.detach()
        floatingPlayer?.setEnabled(false)
        floatingPlayer = null
        deviceIntegration?.release()
        deviceIntegration = null
        pendingDeviceLyrics = null
        updateDeviceVolumeReceiver(false)
        sleepTimer.cancel()
        _sleepTimerStateFlow.value = PlaybackSleepTimerState.Disabled
        _liveRadioMetadataFlow.value = LiveRadioStreamMetadata()
        _liveRadioSongArtworkFlow.value = null
        _remotePlaybackStateFlow.value = RemotePlaybackState()
        if (!appExitRequested) mediaSession?.player?.let { queueEngine.updatePosition(it.currentPosition) }
        releasePlaybackWakeLock()
        synchronized(premiumAudioSettingsLock) {
            if (activeService === this) activeService = null
        }
        if (::autoLibrary.isInitialized) autoLibrary.close()
        spectrumClockPublisher?.release()
        spectrumClockPublisher = null
        pureDirect?.close()
        pureDirect = null
        serviceScope.cancel()
        mediaSession?.run {
            RuntimeHooks.player(RuntimeSignal.PLAYER_RELEASED)
            player.release()
            release()
        }
        activePlayer = null
        mediaSession = null
        runCatching {
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        }
        runCatching { mediaRouter.removeCallback(mediaRouteCallback) }
        unregisterAudioRouteVolumeReceiver()
        LevyraAudioOutputRepository.reset()
        super.onDestroy()
    }

    private fun followQueueRepeatMode(sessionPlayer: Player) {
        if (_gentleWakeRuntimeStateFlow.value.active) return
        sessionPlayer.repeatMode = playerRepeatMode(
            queueEngine.state.value.repeatMode,
            remote = sessionPlayer.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
        )
    }

    private fun handoffQueueToCast(castPlayer: Player) {
        val snapshot = queueEngine.state.value
        val current = snapshot.currentTrack ?: return
        val handoff = CastHandoffConverter.toHandoff(
            LocalPlaybackSnapshot(
                queueIds = snapshot.tracks.map(::playbackQueueIdentity),
                currentIndex = snapshot.currentIndex,
                positionMs = castPlayer.currentPosition,
                playing = castPlayer.playWhenReady,
                shuffle = snapshot.shuffleEnabled,
                repeatMode = snapshot.repeatMode
            )
        )
        val generation = snapshot.generation
        val window = snapshot.tracks.subList(
            handoff.windowStartIndex,
            handoff.windowStartIndex + handoff.queueWindowIds.size
        )
        castHandoffJob?.cancel()
        castHandoffJob = serviceScope.launch(Dispatchers.IO) {
            val resolved = window.map { track -> resolver.resolve(track, isVideoMode = false, allowLocalAudio = false) }
            val currentState = queueEngine.state.value
            if (currentState.generation != generation ||
                currentState.currentTrack?.let(::playbackQueueIdentity) != playbackQueueIdentity(current)
            ) return@launch
            withContext(Dispatchers.Main) {
                if (castPlayer.deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE) return@withContext
                castPlayer.setMediaItems(resolved.map { LevyraMediaItemFactory.build(it) }, handoff.currentIndex, handoff.positionMs)
                castPlayer.shuffleModeEnabled = handoff.shuffle
                followQueueRepeatMode(castPlayer)
                castPlayer.prepare()
                if (handoff.playing) castPlayer.play()
            }
        }
    }

    private fun skipCastQueue(forward: Boolean, castPlayer: Player) {
        queueSkipJob?.cancel()
        queueSkipJob = serviceScope.launch(Dispatchers.IO) {
            val selected = if (forward) queueEngine.next(respectRepeatOne = false) else queueEngine.previous()
            if (selected != null) withContext(Dispatchers.Main) { handoffQueueToCast(castPlayer) }
        }
    }

    private fun refreshAudioOutputProfile() {
        if (!::audioManager.isInitialized) return
        val types = routedOutputTypes(audioManager)
        routedOutputIsBluetooth = types.any(::isBluetoothOutputType)
        equalizerProcessor.outputProfile = when {
            types.any { it == AudioDeviceInfo.TYPE_USB_DEVICE || it == AudioDeviceInfo.TYPE_USB_HEADSET || it == AudioDeviceInfo.TYPE_USB_ACCESSORY } -> LevyraEqualizerAudioProcessor.OutputProfile.USB
            types.any { it == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it == AudioDeviceInfo.TYPE_WIRED_HEADSET || it == AudioDeviceInfo.TYPE_LINE_ANALOG } -> LevyraEqualizerAudioProcessor.OutputProfile.WIRED
            types.any(::isBluetoothOutputType) -> LevyraEqualizerAudioProcessor.OutputProfile.BLUETOOTH
            else -> LevyraEqualizerAudioProcessor.OutputProfile.SPEAKER
        }
    }

    private fun refreshAudioRouteCenterState() {
        if (!::audioManager.isInitialized || !::mediaRouter.isInitialized) return
        var snapshot = queryLevyraAudioOutputState(
            audioManager = audioManager,
            mediaRouter = mediaRouter,
            directSelectionAvailable = directAudioRouteSelectionAvailable(),
            requestedRouteKey = preferredAudioRouteKey,
            selectionState = audioRouteSelectionState
        )
        val requested = preferredAudioRouteKey
        if (requested != null && snapshot.connected.none { it.routeKey == requested }) {
            clearPreferredAudioOutput()
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Failed
            scheduleAudioRouteFailureFeedbackReset()
            snapshot = queryLevyraAudioOutputState(
                audioManager,
                mediaRouter,
                directAudioRouteSelectionAvailable(),
                preferredAudioRouteKey,
                audioRouteSelectionState
            )
        } else if (requested != null && snapshot.active?.routeKey == requested) {
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Idle
            snapshot = snapshot.copy(selectionState = audioRouteSelectionState)
        } else if (requested != null && audioRouteSelectionState == LevyraAudioRouteSelectionState.Idle) {
            clearPreferredAudioOutput()
            snapshot = queryLevyraAudioOutputState(
                audioManager,
                mediaRouter,
                directAudioRouteSelectionAvailable(),
                preferredAudioRouteKey,
                audioRouteSelectionState
            )
        }
        LevyraAudioOutputRepository.publish(snapshot)
        reapplySmartAudioProfileIfRouteChanged(snapshot.active)
    }

    private suspend fun selectAudioOutput(routeKey: String?) {
        audioRouteFeedbackResetJob?.cancel()
        if (!directAudioRouteSelectionAvailable()) {
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Failed
            scheduleAudioRouteFailureFeedbackReset()
            refreshAudioRouteCenterState()
            return
        }
        if (routeKey == null) {
            clearPreferredAudioOutput()
            if (pureDirect?.requested == true) pureDirect?.disable()
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Idle
            refreshAudioRouteCenterState()
            return
        }
        val device = findLevyraAudioOutputDevice(audioManager, routeKey)
        if (device == null) {
            preferredAudioRouteKey = null
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Failed
            scheduleAudioRouteFailureFeedbackReset()
            refreshAudioRouteCenterState()
            return
        }
        preferredAudioRouteKey = routeKey
        audioRouteSelectionState = LevyraAudioRouteSelectionState.Applying
        refreshAudioRouteCenterState()
        val applied = runCatching {
            activePlayer?.setPreferredAudioDevice(device)
            transitionPlayer?.setPreferredAudioDevice(device)
        }.onFailure { Timber.w(it, "Audio output preference failed") }.isSuccess
        if (!applied) {
            clearPreferredAudioOutput()
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Failed
            scheduleAudioRouteFailureFeedbackReset()
            refreshAudioRouteCenterState()
            return
        }
        if (pureDirect?.requested == true) pureDirect?.disable()
        delay(AUDIO_ROUTE_SELECTION_VERIFY_MS)
        val activeRouteKey = queryLevyraAudioOutputState(
            audioManager,
            mediaRouter,
            directSelectionAvailable = true,
            requestedRouteKey = preferredAudioRouteKey,
            selectionState = audioRouteSelectionState
        ).active?.routeKey
        if (activeRouteKey == routeKey) {
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Idle
        } else {
            clearPreferredAudioOutput()
            audioRouteSelectionState = LevyraAudioRouteSelectionState.Failed
            scheduleAudioRouteFailureFeedbackReset()
        }
        refreshAudioRouteCenterState()
    }

    private fun scheduleAudioRouteFailureFeedbackReset() {
        audioRouteFeedbackResetJob?.cancel()
        audioRouteFeedbackResetJob = serviceScope.launch {
            delay(AUDIO_ROUTE_FAILURE_FEEDBACK_MS)
            if (audioRouteSelectionState == LevyraAudioRouteSelectionState.Failed) {
                audioRouteSelectionState = LevyraAudioRouteSelectionState.Idle
                refreshAudioRouteCenterState()
            }
        }
    }

    private fun directAudioRouteSelectionAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            activePlayer != null &&
            mediaSession?.player?.deviceInfo?.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE

    private fun clearPreferredAudioOutput() {
        preferredAudioRouteKey = null
        runCatching { activePlayer?.setPreferredAudioDevice(null) }
            .onFailure { Timber.w(it, "Unable to clear preferred audio output") }
        runCatching { transitionPlayer?.setPreferredAudioDevice(null) }
            .onFailure { Timber.w(it, "Unable to clear transition audio output") }
    }

    private fun registerAudioRouteVolumeReceiver() {
        if (audioRouteVolumeReceiverRegistered) return
        val filter = IntentFilter(VOLUME_CHANGED_ACTION)
        audioRouteVolumeReceiverRegistered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(audioRouteVolumeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(audioRouteVolumeReceiver, filter)
            }
        }.isSuccess
    }

    private fun unregisterAudioRouteVolumeReceiver() {
        if (!audioRouteVolumeReceiverRegistered) return
        runCatching { unregisterReceiver(audioRouteVolumeReceiver) }
        audioRouteVolumeReceiverRegistered = false
    }

    private fun isBluetoothOutputType(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)

    @Suppress("DEPRECATION")
    private fun routedOutputTypes(manager: AudioManager): Set<Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return runCatching {
                manager.getAudioDevicesForAttributes(platformMediaAudioAttributes).map { it.type }.toSet()
            }.getOrDefault(emptySet())
        }
        return when {
            manager.isBluetoothA2dpOn -> setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            manager.isBluetoothScoOn -> setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
            manager.isWiredHeadsetOn -> setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
            else -> emptySet()
        }
    }

    private fun updatePlaybackProtection(player: Player) {
        (player as? ExoPlayer)?.let { updatePlayerWakeMode(it, it.currentMediaItem) }
        val isLiveRadio = isLiveRadioMediaItem(player.currentMediaItem)
        val playbackExpected = !serviceRecoveryExhausted &&
            player.mediaItemCount > 0 &&
            player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED
        if (playbackExpected) {
            acquirePlaybackWakeLock()
            if (isLiveRadio) {
                markPlaybackExpected(false, force = true)
            } else {
                markPlaybackExpected(true)
            }
        } else if (!shouldPreservePlaybackExpectation(player)) {
            releasePlaybackWakeLock()
            markPlaybackExpected(false)
        }
    }

    private fun reconnectStaleLiveRadio(player: ExoPlayer) {
        val pausedAtMs = liveRadioPausedAtMs
        liveRadioPausedAtMs = C.TIME_UNSET
        if (pausedAtMs == C.TIME_UNSET || SystemClock.elapsedRealtime() - pausedAtMs < LIVE_RADIO_STALE_PAUSE_MS) return
        val mediaId = player.currentMediaItem?.mediaId ?: return
        liveRadioReconnectJob?.cancel()
        liveRadioReconnectJob = serviceScope.launch {
            val stillCurrent = player.currentMediaItem?.mediaId == mediaId && player.playWhenReady
            val loaded = player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING
            if (!stillCurrent || !loaded) return@launch
            _liveRadioMetadataFlow.value = LiveRadioStreamMetadata()
            player.stop()
            player.prepare()
        }
    }

    private fun openLiveRadioHlsManifest(player: ExoPlayer, error: PlaybackException): Boolean {
        val item = player.currentMediaItem?.takeIf(::isLiveRadioMediaItem) ?: return false
        val manifestUrl = liveRadioHlsManifestUrl(error) ?: return false
        player.setMediaItem(
            item.buildUpon().setUri(manifestUrl).setMimeType(MimeTypes.APPLICATION_M3U8).build()
        )
        player.prepare()
        return true
    }

    private fun settleLiveRadioStability() {
        liveRadioReconnectAttempts = liveRadioAttemptsAfterLeavingReady(
            liveRadioReadyAtMs,
            SystemClock.elapsedRealtime(),
            liveRadioReconnectAttempts
        )
        liveRadioReadyAtMs = C.TIME_UNSET
    }

    private fun takeOverLiveRadioReconnect(player: ExoPlayer) {
        if (!isLiveRadioMediaItem(player.currentMediaItem) || !player.playWhenReady) return
        if (liveRadioTakeoverNeeded(player.playbackState, player.playerError?.errorCode)) {
            reconnectLiveRadioWithoutUi(player)
        }
    }

    private fun isLiveRadioOnline(): Boolean =
        getSystemService(ConnectivityManager::class.java)?.hasInternetBeyondVpn() ?: hasInternetCapableNetwork()

    private suspend fun awaitLiveRadioConnectivity() {
        while (!isLiveRadioOnline()) {
            liveRadioReconnectAttempts = 0
            releasePlaybackWakeLock()
            delay(LIVE_RADIO_NETWORK_POLL_MS)
        }
    }

    private fun reconnectLiveRadioWithoutUi(player: ExoPlayer) {
        if (uiRecoveryAvailable || !player.playWhenReady || liveRadioReconnectJob?.isActive == true) return
        if (_gentleWakeRuntimeStateFlow.value.active) return
        val mediaId = player.currentMediaItem?.mediaId ?: return
        settleLiveRadioStability()
        liveRadioReconnectJob = serviceScope.launch {
            awaitLiveRadioConnectivity()
            if (!liveRadioReconnectNeeded(player.playbackState)) return@launch
            val bufferedBeforeMs = player.bufferedPosition
            val delayMs = LIVE_RADIO_RETRY_DELAYS_MS.getOrNull(liveRadioReconnectAttempts)
                ?: LIVE_RADIO_RETRY_DELAYS_MS.last()
            acquirePlaybackWakeLock()
            delay(delayMs)
            awaitLiveRadioConnectivity()
            if (player.currentMediaItem?.mediaId != mediaId || !player.playWhenReady) return@launch
            if (!liveRadioReconnectNeeded(player.playbackState, bufferedBeforeMs, player.bufferedPosition)) return@launch
            if (liveRadioReconnectAttempts >= LIVE_RADIO_RETRY_DELAYS_MS.size) {
                Timber.w("Live radio reconnection exhausted")
                releasePlaybackWakeLock()
                player.pause()
                return@launch
            }
            acquirePlaybackWakeLock()
            liveRadioReconnectAttempts++
            _liveRadioMetadataFlow.value = LiveRadioStreamMetadata()
            player.stop()
            player.seekToDefaultPosition()
            player.prepare()
        }
    }

    private fun isPlaybackRecoveryInFlight(): Boolean =
        serviceRecoveryJob?.isActive == true ||
            stickyRestoreJob?.isActive == true ||
            queueSkipJob?.isActive == true

    private fun cancelPendingPlaybackRecovery() {
        playbackRecoveryGuard.invalidate()
        serviceRecoveryJob?.cancel()
        serviceRecoveryJob = null
        stickyRestoreJob?.cancel()
        stickyRestoreJob = null
        markPlaybackExpected(false, force = true)
        releasePlaybackWakeLock()
    }

    private fun recoveryQueueKey(queue: PlaybackQueueSnapshot = queueEngine.state.value): String =
        "${queue.spaceId}:${queue.currentTrack?.let(::playbackQueueIdentity).orEmpty()}"

    private fun captureRecoveryRequest(): PlaybackRecoveryRequest =
        playbackRecoveryGuard.capture(recoveryQueueKey())

    private fun isRecoveryRequestCurrent(request: PlaybackRecoveryRequest): Boolean =
        playbackRecoveryGuard.isCurrent(request, recoveryQueueKey())

    private fun shouldPreservePlaybackExpectation(player: Player): Boolean =
        isPlaybackRecoveryInFlight() &&
            (player.mediaItemCount == 0 ||
                player.playbackState == Player.STATE_ENDED ||
                player.playbackState == Player.STATE_IDLE)

    @SuppressLint("WakelockTimeout")
    private fun acquirePlaybackWakeLock() {
        if (!playbackWakeLock.isHeld) playbackWakeLock.acquire()
    }

    private fun releasePlaybackWakeLock() {
        if (::playbackWakeLock.isInitialized && playbackWakeLock.isHeld) playbackWakeLock.release()
    }

    private fun markPlaybackExpected(expected: Boolean, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val heartbeatDue = expected && now - lastPlaybackHeartbeatAtMs >= PLAYBACK_HEARTBEAT_INTERVAL_MS
        if (!force && lastPlaybackExpected == expected && !heartbeatDue) return
        lastPlaybackExpected = expected
        lastPlaybackHeartbeatAtMs = now
        playbackStateStore.edit()
            .putBoolean(KEY_PLAYBACK_EXPECTED, expected)
            .putLong(KEY_PLAYBACK_HEARTBEAT_AT, now)
            .apply()
    }

    private data class ServiceRecoveryPlan(
        val localPlayback: Boolean,
        val delaysMs: LongArray,
        val positionMs: Long,
        val request: PlaybackRecoveryRequest
    )

    private fun discardIncompatiblePlaybackCache(error: PlaybackException) {
        val mediaItem = mediaSession?.player?.currentMediaItem ?: activePlayer?.currentMediaItem
        if (isLiveRadioMediaItem(mediaItem)) return
        val reason = playbackFailureReasonOf(error)
        val plan = playbackRecoveryPlanFor(classifyPlaybackFailureReason(reason))
        val track = queueEngine.state.value.currentTrack ?: return
        if (isLocalPlaybackTrack(track)) return
        val configuration = mediaItem?.localConfiguration
        val mediaItemUri = configuration?.uri?.toString()?.takeIf(::isPlaybackCacheOnlyUri) ?: track.streamUrl
        val videoMode = mediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true
        val keys = failedPlaybackCacheKeys(mediaItemUri, configuration?.customCacheKey, plan.invalidateCache) {
            playbackCacheKeysToDiscard(
                streamKey = LevyraPlaybackCacheKey.stream(track),
                videoKey = LevyraPlaybackCacheKey.video(track),
                videoMode = videoMode,
                hasSeparateVideoStream = track.videoStreamUrl.isNotBlank()
            )
        }
        if (keys.isEmpty()) return
        if (isPlaybackCacheOnlyUri(mediaItemUri)) keys.forEach(PlaybackCacheHintStore::forgetCacheKey)
        serviceScope.launch(Dispatchers.IO) {
            val cache = runCatching { LevyraMediaCache.get(this@PlaybackService) }.getOrNull() ?: return@launch
            keys.forEach { key ->
                if (removePlaybackCacheResource(cache, key)) {
                    RuntimeHooks.cache(RuntimeSignal.CACHE_EVICTION)
                    Timber.w("Discarded unplayable cache entry key=%s", key)
                }
            }
        }
    }

    private fun scheduleServiceRecovery(error: PlaybackException) {
        val plan = serviceRecoveryPlan() ?: return
        RuntimeHooks.player(RuntimeSignal.PLAYER_RECOVERY)
        serviceRecoveryRequest = plan.request
        recoveryScreenVideoMode = null
        serviceRecoveryJob = serviceScope.launch {
            runServiceRecovery(error, plan)
        }
    }

    private fun hasCurrentServiceRecovery(): Boolean {
        if (serviceRecoveryJob?.isActive != true) return false
        if (serviceRecoveryRequest?.let(::isRecoveryRequestCurrent) == true) return true
        serviceRecoveryJob?.cancel()
        serviceRecoveryJob = null
        serviceRecoveryAttempts = 0
        serviceRecoveryExhausted = false
        releasePlaybackWakeLock()
        return false
    }

    private fun serviceRecoveryPlan(): ServiceRecoveryPlan? {
        if (hasCurrentServiceRecovery()) return null
        if (!isPlaybackRecoveryExpected()) return null
        val localPlayback = isCurrentPlaybackLocal()
        return ServiceRecoveryPlan(
            localPlayback = localPlayback,
            delaysMs = if (localPlayback) LOCAL_RECOVERY_DELAYS_MS else ONLINE_RECOVERY_DELAYS_MS,
            positionMs = mediaSession?.player?.currentPosition?.coerceAtLeast(0L) ?: 0L,
            request = captureRecoveryRequest()
        )
    }

    private suspend fun runServiceRecovery(error: PlaybackException, plan: ServiceRecoveryPlan) {
        if (awaitUiRecovery(plan.localPlayback)) return
        if (!isRecoveryRequestCurrent(plan.request)) return
        val copyReady = streamFallsBackToCopy()
        var awaitedConnectivity = false
        while (isPlaybackRecoveryExpected()) {
            if (!isRecoveryRequestCurrent(plan.request)) return
            if (finishHealthyServiceRecovery()) return
            if (awaitRecoveryConnectivity(plan.localPlayback || copyReady)) {
                awaitedConnectivity = true
                continue
            }
            if (awaitedConnectivity) {
                awaitedConnectivity = false
            }
            if (finishExhaustedServiceRecovery(error, plan.delaysMs)) return
            if (attemptServiceRecovery(error, plan, copyReady)) return
        }
        releasePlaybackWakeLock()
    }

    private fun isPlaybackRecoveryExpected(): Boolean =
        playbackStateStore.getBoolean(KEY_PLAYBACK_EXPECTED, false)

    private suspend fun awaitUiRecovery(localPlayback: Boolean): Boolean {
        if (!uiRecoveryAvailable || localPlayback) return false
        releasePlaybackWakeLock()
        repeat(8) {
            delay(750L)
            if (finishHealthyServiceRecovery()) return true
        }
        val player = mediaSession?.player
        return player != null &&
            player.playWhenReady &&
            player.playbackState == Player.STATE_BUFFERING
    }

    private fun finishHealthyServiceRecovery(): Boolean {
        if (!isPlaybackHealthy(mediaSession?.player)) return false
        serviceRecoveryExhausted = false
        mediaSession?.player?.let(::updatePlaybackProtection)
        return true
    }

    private suspend fun awaitRecoveryConnectivity(localPlayback: Boolean): Boolean {
        if (localPlayback || hasInternetCapableNetwork()) return false
        releasePlaybackWakeLock()
        Timber.d("Background playback recovery waiting for network")
        val connectivity = getSystemService(ConnectivityManager::class.java)
        if (connectivity?.awaitInternetNetwork(RECOVERY_CONNECTIVITY_WAIT_MS) == null) {
            delay(RECOVERY_CONNECTIVITY_POLL_MS)
        }
        return true
    }

    private fun finishExhaustedServiceRecovery(
        error: PlaybackException,
        delaysMs: LongArray
    ): Boolean {
        if (serviceRecoveryAttempts < delaysMs.size) return false
        serviceRecoveryExhausted = true
        mediaSession?.player?.pause()
        markPlaybackExpected(false, force = true)
        releasePlaybackWakeLock()
        Timber.e(error, "Background playback recovery exhausted")
        skipUnrecoverableTrack()
        return true
    }

    private suspend fun attemptServiceRecovery(
        error: PlaybackException,
        plan: ServiceRecoveryPlan,
        copyReady: Boolean
    ): Boolean {
        val attempt = serviceRecoveryAttempts++
        acquirePlaybackWakeLock()
        delay(plan.delaysMs[attempt])
        if (!isRecoveryRequestCurrent(plan.request)) return true
        if (stopServiceRecoveryPausedByUser()) return true
        val restored = restoreCurrentPlayback(
            positionMs = plan.positionMs,
            preferFreshResolution = !plan.localPlayback && (copyReady || hasInternetCapableNetwork()),
            activeRecovery = true,
            request = plan.request,
            copyReady = copyReady,
            allowVideo = { serviceRecoveryAllowsVideo(error.errorCode, recoveryScreenVideoMode) }
        )
        if (!restored && stopServiceRecoveryPausedByUser()) return true
        if (restored) {
            Timber.i(
                "Background playback recovery restored attempt=%d local=%s playWhenReady=%s positionMs=%d",
                attempt + 1,
                plan.localPlayback,
                mediaSession?.player?.playWhenReady,
                plan.positionMs
            )
            return true
        }
        Timber.w(error, "Background playback recovery attempt %d failed", attempt + 1)
        return false
    }

    private fun stopServiceRecoveryPausedByUser(): Boolean {
        if (mediaSession?.player?.playWhenReady != false) return false
        Timber.i("Background playback recovery stopped: paused during recovery")
        markPlaybackExpected(false, force = true)
        releasePlaybackWakeLock()
        return true
    }

    private fun isPlaybackHealthy(player: Player?): Boolean = player != null &&
        player.mediaItemCount > 0 &&
        player.playWhenReady &&
        player.playbackState == Player.STATE_READY

    private fun scheduleStickyPlaybackRestore(startId: Int): Boolean {
        if (!isPlaybackRecoveryExpected()) {
            stopSelfResult(startId)
            return false
        }
        if (isStickyRestoreExpired()) {
            stopStickyRestore(startId)
            return false
        }
        acquirePlaybackWakeLock()
        stickyRestoreJob?.cancel()
        stickyRestoreJob = serviceScope.launch {
            restoreStickyPlayback(startId)
        }
        return true
    }

    private suspend fun restoreStickyPlayback(startId: Int) {
        delay(250L)
        val player = mediaSession?.player ?: run {
            stopStickyRestore(startId)
            return
        }
        if (player.mediaItemCount > 0 || player.playWhenReady) return
        val snapshot = restoreQueueSnapshot()
        if (player.mediaItemCount > 0 || player.playWhenReady) return
        val currentTrack = snapshot.currentTrack ?: run {
            stopStickyRestore(startId)
            return
        }
        val request = captureRecoveryRequest()
        if (!awaitStickyRestoreConnectivity(currentTrack, request)) {
            if (!isRecoveryRequestCurrent(request)) return
            if (isStickyRestoreExpired()) stopStickyRestore(startId)
            return
        }
        val restored = restoreCurrentPlayback(
            snapshot.positionMs,
            preferFreshResolution = !isLocalPlaybackTrack(currentTrack),
            activeRecovery = false,
            request = request
        )
        if (!restored) {
            if (!isRecoveryRequestCurrent(request)) return
            Timber.w("Sticky background playback restore failed")
            stopStickyRestore(startId)
        }
    }

    private suspend fun restoreQueueSnapshot(): PlaybackQueueSnapshot = withContext(Dispatchers.IO) {
        if (queueEngine.state.value.tracks.isEmpty()) {
            queueEngine.restore(
                fallbackTracks = emptyList(),
                fallbackIndex = -1,
                fallbackPositionMs = 0L,
                fallbackRadioEnabled = true
            )
        } else {
            queueEngine.state.value
        }
    }

    private suspend fun awaitStickyRestoreConnectivity(
        track: com.luc4n3x.levyra.domain.Track,
        request: PlaybackRecoveryRequest
    ): Boolean {
        if (isLocalPlaybackTrack(track) || PreferredLocalAudio.get(this).isOnDevice(track)) return true
        while (isRecoveryRequestCurrent(request) && isPlaybackRecoveryExpected() && !isStickyRestoreExpired()) {
            if (hasInternetCapableNetwork()) {
                acquirePlaybackWakeLock()
                return true
            }
            releasePlaybackWakeLock()
            Timber.d("Sticky playback restore waiting for network")
            delay(5_000L)
        }
        return false
    }

    private fun isStickyRestoreExpired(): Boolean {
        val heartbeatAt = playbackStateStore.getLong(KEY_PLAYBACK_HEARTBEAT_AT, 0L)
        return heartbeatAt <= 0L ||
            System.currentTimeMillis() - heartbeatAt > STICKY_RESTORE_MAX_AGE_MS
    }

    private fun stopStickyRestore(startId: Int) {
        markPlaybackExpected(false, force = true)
        releasePlaybackWakeLock()
        stopSelfResult(startId)
    }

    private suspend fun hasCompletePlaybackCache(track: Track, videoMode: Boolean): Boolean {
        if (videoMode || isLocalPlaybackTrack(track) || track.streamUrl.isBlank()) return false
        return withContext(Dispatchers.IO) {
            val cache = runCatching { LevyraMediaCache.get(this@PlaybackService) }.getOrNull()
                ?: return@withContext false
            isPlaybackResourceFullyCached(cache, LevyraPlaybackCacheKey.stream(track))
        }
    }

    private suspend fun restoreCurrentPlayback(
        positionMs: Long,
        preferFreshResolution: Boolean,
        activeRecovery: Boolean,
        request: PlaybackRecoveryRequest,
        copyReady: Boolean = false,
        allowVideo: () -> Boolean = { true }
    ): Boolean {
        val player = mediaSession?.player ?: return false
        if (!isRecoveryRequestCurrent(request)) return false
        if (isLiveRadioMediaItem(player.currentMediaItem)) return false
        if (!playbackStateStore.getBoolean(KEY_PLAYBACK_EXPECTED, false)) return false
        val keepsVideo = allowVideo()
        val (mediaItem, resolvedTrack) = selectRecoveryItem(
            currentItem = player.currentMediaItem?.let { if (keepsVideo) it else it.withoutVideo() },
            queueTrack = queueEngine.state.value.currentTrack,
            preferFreshResolution = preferFreshResolution,
            copyReady = copyReady
        ) ?: return false
        if (isRejectedPreferredLocalStream(mediaItem.localConfiguration?.uri?.toString().orEmpty())) return false
        if (isRecoveryRestoreStale(request, activeRecovery, player.playWhenReady)) {
            Timber.i("Playback recovery restore skipped: playback changed during stream resolution")
            return false
        }
        if (allowVideo() != keepsVideo) {
            Timber.i("Playback recovery restore restarted: the screen changed between video and audio")
            return restoreCurrentPlayback(positionMs, preferFreshResolution, activeRecovery, request, copyReady, allowVideo)
        }
        resolvedTrack?.let { queueEngine.updateTrackAt(queueEngine.state.value.currentIndex, it) }
        startRestoredItem(player, mediaItem, positionMs)
        return true
    }

    private suspend fun selectRecoveryItem(
        currentItem: MediaItem?,
        queueTrack: Track?,
        preferFreshResolution: Boolean,
        copyReady: Boolean
    ): Pair<MediaItem, Track?>? {
        val videoMode = currentItem?.mediaMetadata?.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true
        var resolvedTrack: Track? = null
        val mediaItem = when {
            queueTrack != null && isLocalPlaybackTrack(queueTrack) -> localRecoveryItem(queueTrack, currentItem)
            isLocalMediaItem(currentItem) -> currentItem
            preferFreshResolution && !copyReady && queueTrack != null && hasCompletePlaybackCache(queueTrack, videoMode) -> {
                Timber.d("Background recovery replayed a complete cache entry")
                LevyraMediaItemFactory.build(queueTrack, videoMode)
            }
            preferFreshResolution && queueTrack != null -> {
                resolvedTrack = freshRecoveryTrack(queueTrack)
                resolvedTrack?.let { LevyraMediaItemFactory.build(it, videoMode) } ?: currentItem
            }
            else -> currentItem ?: queueTrack
                ?.takeIf { it.streamUrl.isNotBlank() }
                ?.let { LevyraMediaItemFactory.build(it, videoMode) }
        } ?: return null
        return mediaItem to resolvedTrack
    }

    private suspend fun localRecoveryItem(queueTrack: Track, currentItem: MediaItem?): MediaItem? = when {
        isLocalPlaybackUri(queueTrack.streamUrl) -> LevyraMediaItemFactory.build(queueTrack, false)
        isLocalMediaItem(currentItem) -> currentItem
        else -> downloadedQueueTrack(queueTrack)?.let { LevyraMediaItemFactory.build(it, false) }
    }

    private suspend fun freshRecoveryTrack(queueTrack: Track): Track? = withContext(Dispatchers.IO) {
        runCatching { resolveQueueTrack(queueTrack) }
            .onFailure { Timber.w(it, "Fresh background stream resolution failed") }
            .getOrNull()
    }

    private fun startRestoredItem(player: Player, mediaItem: MediaItem, positionMs: Long) {
        (player as? ExoPlayer)?.let { updatePlayerWakeMode(it, mediaItem) }
        acquirePlaybackWakeLock()
        player.setMediaItem(mediaItem, recoveryRestorePositionMs(player, positionMs))
        RuntimeHooks.player(
            action = RuntimeSignal.PLAYER_PREPARE,
            mode = if (mediaItem.mediaMetadata.extras?.getBoolean(EXTRA_VIDEO_MODE, false) == true) {
                RuntimeSignal.MODE_VIDEO
            } else {
                RuntimeSignal.MODE_AUDIO
            }
        )
        RuntimeHooks.hot(RuntimeSignal.HOT_PLAYER_PREPARE)
        player.prepare()
        player.play()
        updatePlaybackProtection(player)
    }

    private fun MediaItem.withoutVideo(): MediaItem {
        val audioExtras = Bundle(mediaMetadata.extras ?: Bundle.EMPTY).apply {
            putBoolean(EXTRA_VIDEO_MODE, false)
            remove(EXTRA_VIDEO_URL)
            remove(EXTRA_VIDEO_CACHE_KEY)
            remove(EXTRA_VIDEO_MIME_TYPE)
        }
        return buildUpon()
            .setSubtitleConfigurations(emptyList())
            .setMediaMetadata(mediaMetadata.buildUpon().setExtras(audioExtras).build())
            .build()
    }

    private fun isRecoveryRestoreStale(
        request: PlaybackRecoveryRequest,
        activeRecovery: Boolean,
        playWhenReady: Boolean
    ): Boolean =
        !isRecoveryRequestCurrent(request) ||
            !isPlaybackRecoveryExpected() ||
            shouldAbortActiveRecoveryRestore(activeRecovery, playWhenReady) ||
            (!activeRecovery && isStickyRestoreExpired())

    private fun recoveryRestorePositionMs(player: Player, fallbackPositionMs: Long): Long {
        val positionMs = if (player.currentMediaItem != null) player.currentPosition else fallbackPositionMs
        return positionMs.coerceAtLeast(0L)
    }

    private fun startPlaybackWatchdog(player: ExoPlayer) {
        playbackWatchdogJob?.cancel()
        watchdogAdvancedAtMs = SystemClock.elapsedRealtime()
        playbackWatchdogJob = serviceScope.launch {
            while (isActive) {
                delay(WATCHDOG_INTERVAL_MS)
                inspectPlaybackWatchdog(player)
            }
        }
    }

    private fun inspectPlaybackWatchdog(player: ExoPlayer) {
        val now = SystemClock.elapsedRealtime()
        refreshAudioOutputProfile()
        if (isQueueTransitionInProgress || queueSkipJob?.isActive == true || stickyRestoreJob?.isActive == true) {
            resetWatchdogProgress(now)
            return
        }
        if (!shouldPreservePlaybackExpectation(player)) markPlaybackExpected(isPlaybackExpected(player))
        if (resetWatchdogForExhaustedRecovery(now)) return
        if (resetWatchdogForInactivePlayer(player, now)) return
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        if (recordWatchdogProgress(positionMs, now)) return
        if (!isWatchdogStalled(now)) return
        scheduleWatchdogRecovery(positionMs)
        watchdogAdvancedAtMs = now
    }

    private fun isPlaybackExpected(player: ExoPlayer): Boolean = !serviceRecoveryExhausted &&
        !isLiveRadioMediaItem(player.currentMediaItem) &&
        player.mediaItemCount > 0 &&
        player.playWhenReady &&
        player.playbackState != Player.STATE_ENDED

    private fun resetWatchdogForExhaustedRecovery(now: Long): Boolean {
        if (!serviceRecoveryExhausted) return false
        resetWatchdogProgress(now)
        return true
    }

    private fun resetWatchdogForInactivePlayer(player: ExoPlayer, now: Long): Boolean {
        if (isPlayerActivelyPlaying(player)) return false
        resetWatchdogProgress(now)
        return true
    }

    private fun isPlayerActivelyPlaying(player: ExoPlayer): Boolean = player.mediaItemCount > 0 &&
        player.playWhenReady &&
        player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
        (player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY)

    private fun resetWatchdogProgress(now: Long) {
        watchdogPositionMs = C.TIME_UNSET
        watchdogAdvancedAtMs = now
    }

    private fun recordWatchdogProgress(positionMs: Long, now: Long): Boolean {
        if (!hasWatchdogPositionAdvanced(positionMs)) return false
        if (isGenuineWatchdogProgress(watchdogPositionMs, positionMs)) watchdogRecoveryAllowance.reset()
        watchdogPositionMs = positionMs
        watchdogAdvancedAtMs = now
        return true
    }

    private fun hasWatchdogPositionAdvanced(positionMs: Long): Boolean =
        watchdogPositionMs == C.TIME_UNSET ||
            positionMs > watchdogPositionMs + WATCHDOG_PROGRESS_THRESHOLD_MS ||
            positionMs < watchdogPositionMs

    private fun isWatchdogStalled(now: Long): Boolean =
        now - watchdogAdvancedAtMs >= WATCHDOG_STALL_TIMEOUT_MS

    private fun scheduleWatchdogRecovery(positionMs: Long) {
        if (hasCurrentServiceRecovery()) return
        if (isLiveRadioMediaItem(activePlayer?.currentMediaItem)) {
            activePlayer?.takeIf { it.playbackState == Player.STATE_BUFFERING }?.let(::reconnectLiveRadioWithoutUi)
            return
        }
        if (!watchdogRecoveryAllowance.isAvailable()) {
            Timber.d("Playback watchdog recovery deferred to load retries at %d ms", positionMs)
            return
        }
        val request = captureRecoveryRequest()
        serviceRecoveryRequest = request
        serviceRecoveryJob = serviceScope.launch {
            val copyReady = streamFallsBackToCopy()
            if (!copyReady && shouldDeferWatchdogForConnectivity(isCurrentPlaybackLocal(), hasInternetCapableNetwork())) {
                Timber.d("Playback watchdog waiting for network at %d ms", positionMs)
                return@launch
            }
            Timber.w("Playback watchdog detected a stalled player at %d ms", positionMs)
            val restored = restoreCurrentPlayback(
                positionMs,
                preferFreshResolution = !isCurrentPlaybackLocal() && (copyReady || hasInternetCapableNetwork()),
                activeRecovery = true,
                request = request,
                copyReady = copyReady
            )
            if (restored) watchdogRecoveryAllowance.consume() else Timber.w("Playback watchdog recovery failed")
        }
    }

    private fun isCurrentPlaybackLocal(): Boolean {
        val player = mediaSession?.player
        return isLocalMediaItem(player?.currentMediaItem) ||
            queueEngine.state.value.currentTrack?.let(::isLocalPlaybackTrack) == true
    }

    private fun isLocalPlaybackTrack(track: com.luc4n3x.levyra.domain.Track): Boolean =
        track.source.equals("Offline", ignoreCase = true) ||
            isLocalPlaybackUri(track.withoutPreferredLocalStream().streamUrl)

    private suspend fun downloadedQueueTrack(track: com.luc4n3x.levyra.domain.Track): com.luc4n3x.levyra.domain.Track? {
        if (track.id.isBlank()) return null
        return withContext(Dispatchers.IO) {
            val entity = runCatching {
                com.luc4n3x.levyra.data.local.LevyraDatabase.get(applicationContext).downloadedTracksDao().byTrackId(track.id)
            }.getOrNull() ?: return@withContext null
            val uri = Uri.parse(entity.uri.trim())
            val readable = runCatching {
                when (uri.scheme?.lowercase()) {
                    "content" -> contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
                    "file" -> java.io.File(uri.path.orEmpty()).let { it.exists() && it.length() > 0L }
                    else -> false
                }
            }.getOrDefault(false)
            if (!readable || isRejectedPreferredLocalStream(entity.uri.trim())) return@withContext null
            track.copy(
                streamUrl = entity.uri.trim(),
                videoStreamUrl = "",
                durationMs = track.durationMs.takeIf { it > 0L } ?: entity.durationMs
            )
        }
    }

    private fun isLocalPlaybackUri(value: String): Boolean {
        if (RetiredAudioProviders.isTidalManifestUri(value)) return false
        val clean = value.trim()
        return clean.startsWith("content://", ignoreCase = true) ||
            clean.startsWith("file://", ignoreCase = true)
    }

    private fun isLocalMediaItem(mediaItem: MediaItem?): Boolean {
        val uri = mediaItem?.localConfiguration?.uri?.toString().orEmpty()
        if (RetiredAudioProviders.isTidalManifestUri(uri) || isRejectedPreferredLocalStream(uri)) return false
        val scheme = mediaItem?.localConfiguration?.uri?.scheme.orEmpty()
        if (scheme.equals("content", ignoreCase = true) || scheme.equals("file", ignoreCase = true)) return true
        return mediaItem?.mediaMetadata?.extras
            ?.getString("levyra.source")
            ?.equals("Offline", ignoreCase = true) == true
    }

    private fun updatePlayerWakeMode(player: ExoPlayer, mediaItem: MediaItem?) {
        val wakeMode = if (isLocalMediaItem(mediaItem)) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NETWORK
        if (wakeMode == appliedPlayerWakeMode) return
        player.setWakeMode(wakeMode)
        appliedPlayerWakeMode = wakeMode
    }

    private fun hasInternetCapableNetwork(): Boolean {
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun libraryItemFuture(
        params: LibraryParams?,
        block: suspend () -> MediaItem
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val future = SettableFuture.create<LibraryResult<MediaItem>>()
        serviceScope.launch(Dispatchers.IO) {
            val result = runCatching { LibraryResult.ofItem(block(), params) }
                .getOrElse { error ->
                    Timber.w(error, "Android Auto item load failed")
                    LibraryResult.ofItem(autoLibrary.root(), params)
                }
            future.set(result)
        }
        return future
    }

    private fun libraryListFuture(
        params: LibraryParams?,
        block: suspend () -> List<MediaItem>
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        return autoLibraryFuture {
            val items = withTimeout(15_000L) {
                withContext(Dispatchers.IO) {
                    com.luc4n3x.levyra.data.runCatchingPreservingCancellation { block() }.getOrThrow()
                }
            }
            LibraryResult.ofItemList(items, params)
        }
    }

    private fun <T : Any> autoLibraryFuture(block: suspend () -> LibraryResult<T>): ListenableFuture<LibraryResult<T>> {
        val future = SettableFuture.create<LibraryResult<T>>()
        val job = serviceScope.launch {
            try {
                future.set(block())
            } catch (timeout: TimeoutCancellationException) {
                Timber.w("Android Auto library request timed out")
                future.set(LibraryResult.ofError<T>(SessionError(SessionError.ERROR_IO,
                    com.luc4n3x.levyra.ui.i18n.LevyraStrings.forCode(LevyraPreferences(this@PlaybackService).languageCode()).networkTestTimeout,
                    Bundle().apply { putString(AndroidAutoLibrary.EXTRA_SEARCH_FAILURE, "timeout") })))
            } catch (cancelled: CancellationException) {
                future.cancel(false)
                throw cancelled
            } catch (error: AndroidAutoBrowseException) {
                future.set(LibraryResult.ofError<T>(SessionError(error.code, error.message.orEmpty())))
            } catch (error: Exception) {
                Timber.w("Android Auto library request failed: %s", error.javaClass.simpleName)
                future.set(LibraryResult.ofError<T>(SessionError(
                    if (error is IllegalArgumentException) SessionError.ERROR_BAD_VALUE else SessionError.ERROR_IO,
                    com.luc4n3x.levyra.ui.i18n.LevyraStrings.forCode(LevyraPreferences(this@PlaybackService).languageCode()).networkTestUnknown)))
            }
        }
        future.addListener({ if (future.isCancelled) job.cancel() }, com.google.common.util.concurrent.MoreExecutors.directExecutor())
        job.invokeOnCompletion { if (!future.isDone) future.cancel(false) }
        return future
    }

    private fun mediaItemsFuture(
        controller: MediaSession.ControllerInfo,
        block: suspend () -> List<MediaItem>
    ): ListenableFuture<List<MediaItem>> {
        val future = SettableFuture.create<List<MediaItem>>()
        val job = serviceScope.launch(Dispatchers.IO) {
            val items = runCatching { block() }
                .getOrElse { error ->
                    Timber.w(error, "Android Auto media item resolve failed")
                    withContext(Dispatchers.Main) { reportAutoBrowseError(controller, error) }
                    emptyList()
                }
            future.set(items)
        }
        future.addListener({ if (future.isCancelled) job.cancel() }, com.google.common.util.concurrent.MoreExecutors.directExecutor())
        return future
    }

    private fun reportAutoBrowseError(controller: MediaSession.ControllerInfo, error: Throwable) {
        if (error !is AndroidAutoBrowseException) return
        mediaSession?.sendError(controller, SessionError(error.code, error.message.orEmpty()))
    }

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        if (pageSize <= 0) return items
        val safePage = page.coerceAtLeast(0)
        val from = safePage.toLong() * pageSize.toLong()
        if (from >= items.size) return emptyList()
        val start = from.toInt()
        val end = (start + pageSize).coerceAtMost(items.size)
        return items.subList(start, end)
    }
}

@UnstableApi
private object LevyraPlaybackLoadErrorHandlingPolicy : LoadErrorHandlingPolicy {
    override fun getFallbackSelectionFor(
        fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
        loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
    ): LoadErrorHandlingPolicy.FallbackSelection? = null

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        transientNetworkRetryDelayMs(loadErrorInfo.exception, loadErrorInfo.errorCount)

    override fun getMinimumLoadableRetryCount(dataType: Int): Int = TRANSIENT_NETWORK_LOAD_RETRIES
}

internal const val TRANSIENT_NETWORK_LOAD_RETRIES = 8

private object LiveRadioLoadErrorHandlingPolicy : LoadErrorHandlingPolicy {
    override fun getFallbackSelectionFor(
        fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
        loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
    ): LoadErrorHandlingPolicy.FallbackSelection? = null

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        liveRadioLoadRetryDelayMs(loadErrorInfo.exception, loadErrorInfo.errorCount)

    override fun getMinimumLoadableRetryCount(dataType: Int): Int = LIVE_RADIO_LOAD_RETRIES
}

internal const val LIVE_RADIO_LOAD_RETRIES = 2
internal const val LIVE_RADIO_STABLE_MS = 10_000L

internal fun liveRadioReconnectNeeded(
    playbackState: Int,
    bufferedBeforeMs: Long = C.TIME_UNSET,
    bufferedNowMs: Long = C.TIME_UNSET
): Boolean = when (playbackState) {
    Player.STATE_READY -> false
    Player.STATE_BUFFERING -> bufferedBeforeMs == C.TIME_UNSET || bufferedNowMs <= bufferedBeforeMs
    else -> true
}

internal fun liveRadioTakeoverNeeded(playbackState: Int, errorCode: Int?): Boolean =
    (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) &&
        (errorCode == null || isRecoverableLiveRadioErrorCode(errorCode))

internal fun keepServiceAfterTaskRemoval(
    hasMedia: Boolean,
    playbackState: Int,
    playWhenReady: Boolean,
    playbackExpected: Boolean,
    reconnectingLiveRadio: Boolean
): Boolean = hasMedia && (
    (reconnectingLiveRadio && playWhenReady) ||
        (playbackState != Player.STATE_ENDED && (playWhenReady || playbackExpected))
    )

internal fun liveRadioAttemptsAfterLeavingReady(readyAtMs: Long, nowMs: Long, attempts: Int): Int =
    if (readyAtMs != C.TIME_UNSET && nowMs - readyAtMs >= LIVE_RADIO_STABLE_MS) 0 else attempts
internal const val LIVE_RADIO_READ_TIMEOUT_SECONDS = 15L

internal fun liveRadioLoadRetryDelayMs(error: Throwable, errorCount: Int): Long =
    if (errorCount > LIVE_RADIO_LOAD_RETRIES) C.TIME_UNSET else transientNetworkRetryDelayMs(error, errorCount)

internal const val WATCHDOG_RECOVERIES_WITHOUT_PROGRESS = 1
private const val WATCHDOG_PROGRESS_THRESHOLD_MS = 250L
private const val RETIRED_PLAYBACK_LIVE_UPDATE_CHANNEL_ID = "levyra_playback_live_update"
private const val MEDIA_BUTTON_START_NOTIFICATION_ID = 0x4c4d4253

internal class WatchdogRecoveryAllowance(private val limit: Int = WATCHDOG_RECOVERIES_WITHOUT_PROGRESS) {
    private var used = 0

    fun isAvailable(): Boolean = used < limit

    fun consume() {
        used++
    }

    fun reset() {
        used = 0
    }
}

internal const val AUTO_ADVANCE_RESOLVE_ATTEMPTS = 5

internal fun shouldTryNextAutoAdvanceTarget(attempts: Int, playbackExpected: Boolean, hasInternet: Boolean): Boolean =
    playbackExpected && hasInternet && attempts < AUTO_ADVANCE_RESOLVE_ATTEMPTS

internal fun shouldDeferWatchdogForConnectivity(localPlayback: Boolean, hasInternet: Boolean): Boolean =
    !localPlayback && !hasInternet

internal fun isGenuineWatchdogProgress(previousPositionMs: Long, positionMs: Long): Boolean =
    previousPositionMs != C.TIME_UNSET && positionMs > previousPositionMs + WATCHDOG_PROGRESS_THRESHOLD_MS

internal fun shouldAbortActiveRecoveryRestore(activeRecovery: Boolean, playWhenReady: Boolean): Boolean =
    activeRecovery && !playWhenReady

internal fun transientNetworkRetryDelayMs(error: Throwable, errorCount: Int): Long {
    if (errorCount > TRANSIENT_NETWORK_LOAD_RETRIES) return C.TIME_UNSET
    if (!isTransientNetworkFailure(error)) return C.TIME_UNSET
    return (1_000L shl (errorCount - 1).coerceIn(0, 3)).coerceAtMost(5_000L)
}

private const val SMART_AUDIO_ROUTE_SETTLE_MS = 350L

internal data class NightListeningTelemetry(
    val processing: Boolean = false,
    val gainReductionDb: Float = 0f,
    val inputLevelDb: Float = -90f
)

private const val EXTERNAL_ADVANCE_HOLD_MS = 30_000L

internal fun playerRepeatMode(mode: com.luc4n3x.levyra.domain.RepeatMode, remote: Boolean): Int = when (mode) {
    com.luc4n3x.levyra.domain.RepeatMode.One -> Player.REPEAT_MODE_ONE
    com.luc4n3x.levyra.domain.RepeatMode.All -> if (remote) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
    com.luc4n3x.levyra.domain.RepeatMode.Off -> Player.REPEAT_MODE_OFF
}

internal fun sessionPlaybackState(playerState: Int, autoAdvancing: Boolean): Int =
    if (autoAdvancing && playerState == Player.STATE_ENDED) Player.STATE_BUFFERING else playerState

internal fun truePeakLimiterRequired(
    settings: LevyraAudioSettings,
    parametricActive: Boolean,
    audioNormalization: Boolean
): Boolean = settings.nightListeningEnabled || settings.adaptiveListeningEnabled || settings.limiterEnabled &&
    (settings.equalizerEnabled || parametricActive || settings.virtualizer > 0 ||
        settings.replayGainActive || audioNormalization)

internal fun isPersonalCollectionMediaItem(mediaItem: MediaItem?): Boolean {
    if (mediaItem == null) return false
    val extras = mediaItem.mediaMetadata.extras ?: mediaItem.requestMetadata.extras
    if (extras?.getBoolean(PlaybackService.EXTRA_PERSONAL_COLLECTION, false) != true) return false
    val scheme = mediaItem.localConfiguration?.uri?.scheme.orEmpty().lowercase()
    return scheme == "https" || scheme == "http"
}

internal fun isStreamOnlyMediaItem(mediaItem: MediaItem): Boolean {
    val extras = mediaItem.mediaMetadata.extras ?: mediaItem.requestMetadata.extras
    return extras?.getBoolean(PlaybackService.EXTRA_STREAM_ONLY, false) == true
}

internal fun isLiveRadioMediaItem(mediaItem: MediaItem?): Boolean {
    if (mediaItem == null) return false
    if (mediaItem.mediaId.startsWith("live-radio:")) return true
    if (mediaItem.mediaMetadata.mediaType == androidx.media3.common.MediaMetadata.MEDIA_TYPE_RADIO_STATION) return true
    val extras = mediaItem.mediaMetadata.extras ?: mediaItem.requestMetadata.extras
    return extras?.getBoolean(PlaybackService.EXTRA_LIVE_RADIO, false) == true ||
        extras?.getString("levyra.source") == LIVE_RADIO_SOURCE
}

@UnstableApi
private class LevyraMediaSourceFactory(
    private val delegate: DefaultMediaSourceFactory,
    private val dataSourceFactory: DataSource.Factory,
    private val uncachedDataSourceFactory: DataSource.Factory,
    private val localDataSourceFactory: DataSource.Factory,
    private val sabrDataSourceFactory: DataSource.Factory,
    private val jumoDataSourceFactory: DataSource.Factory,
    private val liveRadioDataSourceFactory: DataSource.Factory,
    private val personalCollectionDataSourceFactory: (String) -> DataSource.Factory
) : MediaSource.Factory {
    private var loadErrorHandlingPolicy: LoadErrorHandlingPolicy = LevyraPlaybackLoadErrorHandlingPolicy
    private var drmSessionManagerProvider: androidx.media3.exoplayer.drm.DrmSessionManagerProvider? = null

    private val subtitleDataSourceFactory: DataSource.Factory by lazy {
        OkHttpDataSource.Factory(LevyraHttpClientFactory.externalIntegrations())
    }

    override fun getSupportedTypes(): IntArray = delegate.supportedTypes

    override fun setDrmSessionManagerProvider(
        provider: androidx.media3.exoplayer.drm.DrmSessionManagerProvider
    ): MediaSource.Factory {
        drmSessionManagerProvider = provider
        delegate.setDrmSessionManagerProvider(provider)
        return this
    }

    override fun setLoadErrorHandlingPolicy(
        policy: LoadErrorHandlingPolicy
    ): MediaSource.Factory {
        loadErrorHandlingPolicy = policy
        delegate.setLoadErrorHandlingPolicy(policy)
        return this
    }

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val videoUrl = mediaItem.mediaMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_URL)
            ?: mediaItem.requestMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_URL)

        if (videoUrl.isNullOrBlank()) {
            return mediaSourceFor(mediaItem)
        }

        val videoCacheKey = mediaItem.mediaMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_CACHE_KEY)
            ?: mediaItem.requestMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_CACHE_KEY)
        val videoMimeType = mediaItem.mediaMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_MIME_TYPE)
            ?: mediaItem.requestMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_MIME_TYPE)

        val audioSource = mediaSourceFor(mediaItem)
        val videoItem = MediaItem.Builder()
            .setUri(videoUrl)
            .apply {
                if (!videoCacheKey.isNullOrBlank()) setCustomCacheKey(videoCacheKey)
                if (!videoMimeType.isNullOrBlank()) setMimeType(videoMimeType)
            }
            .build()
        val videoSource = mediaSourceFor(videoItem)

        return MergingMediaSource(true, true, audioSource, videoSource)
    }

    private fun mediaSourceFor(mediaItem: MediaItem): MediaSource {
        val subtitleUris = mediaItem.localConfiguration?.subtitleConfigurations
            .orEmpty()
            .mapTo(hashSetOf()) { it.uri }
        val personalCollectionId = personalCollectionIdOf(mediaItem.mediaId)
        if (personalCollectionId != null && isPersonalCollectionMediaItem(mediaItem)) {
            val factory = DefaultMediaSourceFactory(personalCollectionDataSourceFactory(personalCollectionId))
                .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
            drmSessionManagerProvider?.let { factory.setDrmSessionManagerProvider(it) }
            return factory.createMediaSource(mediaItem)
        }
        val localUri = mediaItem.localConfiguration?.uri
        val inferredManifestMimeType = mediaItem.localConfiguration?.mimeType
            ?.takeIf { it.isNotBlank() }
            ?: LevyraMediaItemFactory.mimeTypeFor(localUri?.toString().orEmpty(), false)
                ?.takeIf { it == MimeTypes.APPLICATION_M3U8 || it == MimeTypes.APPLICATION_MPD }
        val liveRadio = isLiveRadioMediaItem(mediaItem)
        val routedFactory = when {
            liveRadio && inferredManifestMimeType == null -> LiveRadioPlaylistDataSource.Factory(liveRadioDataSourceFactory)
            liveRadio -> liveRadioDataSourceFactory
            else -> LevyraRoutingDataSourceFactory(
                dataSourceFactory = if (isStreamOnlyMediaItem(mediaItem)) uncachedDataSourceFactory else dataSourceFactory,
                localDataSourceFactory = localDataSourceFactory,
                sabrDataSourceFactory = sabrDataSourceFactory,
                jumoDataSourceFactory = jumoDataSourceFactory,
                subtitleDataSourceFactory = subtitleDataSourceFactory,
                subtitleUris = subtitleUris
            )
        }
        val factory = DefaultMediaSourceFactory(routedFactory).setLoadErrorHandlingPolicy(
            if (liveRadio) LiveRadioLoadErrorHandlingPolicy else loadErrorHandlingPolicy
        )
        drmSessionManagerProvider?.let { factory.setDrmSessionManagerProvider(it) }
        val item = if (
            SabrStreamSpec.isSabrUri(localUri?.toString().orEmpty()) ||
            JumoStreamSpec.isJumoUri(localUri?.toString().orEmpty()) ||
            localUri?.scheme.orEmpty().lowercase() == "content" ||
            localUri?.scheme.orEmpty().lowercase() == "file"
        ) {
            mediaItem.buildUpon().setCustomCacheKey(null).build()
        } else if (mediaItem.localConfiguration?.mimeType.isNullOrBlank() && inferredManifestMimeType != null) {
            mediaItem.buildUpon().setMimeType(inferredManifestMimeType).build()
        } else {
            mediaItem
        }
        return factory.createMediaSource(item)
    }

}

@UnstableApi
private class LevyraRoutingDataSourceFactory(
    private val dataSourceFactory: DataSource.Factory,
    private val localDataSourceFactory: DataSource.Factory,
    private val sabrDataSourceFactory: DataSource.Factory,
    private val jumoDataSourceFactory: DataSource.Factory,
    private val subtitleDataSourceFactory: DataSource.Factory,
    private val subtitleUris: Set<Uri>
) : DataSource.Factory {
    override fun createDataSource(): DataSource = LevyraRoutingDataSource(
        dataSourceFactory = dataSourceFactory,
        localDataSourceFactory = localDataSourceFactory,
        sabrDataSourceFactory = sabrDataSourceFactory,
        jumoDataSourceFactory = jumoDataSourceFactory,
        subtitleDataSourceFactory = subtitleDataSourceFactory,
        subtitleUris = subtitleUris
    )
}

@UnstableApi
private class LevyraRoutingDataSource(
    private val dataSourceFactory: DataSource.Factory,
    private val localDataSourceFactory: DataSource.Factory,
    private val sabrDataSourceFactory: DataSource.Factory,
    private val jumoDataSourceFactory: DataSource.Factory,
    private val subtitleDataSourceFactory: DataSource.Factory,
    private val subtitleUris: Set<Uri>
) : DataSource {
    private val transferListeners = mutableListOf<TransferListener>()
    private var delegate: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        if (transferListener !in transferListeners) {
            transferListeners += transferListener
        }
        delegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val previous = delegate
        if (previous != null) {
            delegate = null
            runCatching { previous.close() }
        }
        val uri = dataSpec.uri
        val scheme = uri.scheme.orEmpty().lowercase()
        if (scheme == "http") {
            throw IOException("Cleartext HTTP is only allowed for live radio")
        }
        val factory = when {
            uri in subtitleUris -> subtitleDataSourceFactory
            SabrStreamSpec.isSabrUri(uri.toString()) -> sabrDataSourceFactory
            JumoStreamSpec.isJumoUri(uri.toString()) -> jumoDataSourceFactory
            scheme == "content" || scheme == "file" -> localDataSourceFactory
            else -> dataSourceFactory
        }
        val source = factory.createDataSource()
        transferListeners.forEach(source::addTransferListener)
        delegate = source
        return source.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(delegate).read(buffer, offset, length)

    override fun getUri(): Uri? = delegate?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        delegate?.responseHeaders.orEmpty()

    override fun close() {
        val source = delegate
        delegate = null
        source?.close()
    }
}
