package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.automix.plan.MixIntensity
import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.luc4n3x.levyra.domain.ADVANCED_QUEUE_PREFETCH_OFF
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.HiddenHomePlaylist
import com.luc4n3x.levyra.domain.HiddenHomePlaylists
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.LevyraTvMode
import com.luc4n3x.levyra.domain.withPlaylistTrackSort
import com.luc4n3x.levyra.domain.LevyraAudioQuality
import com.luc4n3x.levyra.domain.HomeSection
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.domain.LevyraMusicRegion
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.LevyraAudioPresets
import com.luc4n3x.levyra.domain.LevyraAudioPreset
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.FreshDiscoverySettings
import com.luc4n3x.levyra.domain.FreshDiscoveryWindow
import com.luc4n3x.levyra.domain.LevyraAutomationSettings
import com.luc4n3x.levyra.domain.LevyraBedtimeSchedule
import com.luc4n3x.levyra.domain.LevyraBackupFrequency
import com.luc4n3x.levyra.domain.LevyraBackupSettings
import com.luc4n3x.levyra.domain.LevyraCanvasQuality
import com.luc4n3x.levyra.domain.LevyraVisualPerformance
import com.luc4n3x.levyra.domain.ArtworkCropMode
import com.luc4n3x.levyra.domain.LevyraCanvasSource
import com.luc4n3x.levyra.domain.LevyraDownloadDestination
import com.luc4n3x.levyra.domain.LevyraDownloadFolderMode
import com.luc4n3x.levyra.domain.LevyraDownloadPreset
import com.luc4n3x.levyra.domain.LevyraDownloadSettings
import com.luc4n3x.levyra.domain.LevyraSmartOfflineSettings
import com.luc4n3x.levyra.domain.rememberSmartOfflineRemovals
import com.luc4n3x.levyra.domain.LevyraAmbientMode
import com.luc4n3x.levyra.domain.LevyraAmbientSettings
import com.luc4n3x.levyra.domain.DockScrollEffect
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraCustomTheme
import com.luc4n3x.levyra.domain.LevyraCustomThemes
import com.luc4n3x.levyra.domain.LevyraHomeStudioSettings
import com.luc4n3x.levyra.domain.LevyraMiniPlayerStudioSettings
import com.luc4n3x.levyra.domain.LevyraNavigationStudioSettings
import com.luc4n3x.levyra.domain.LevyraLyricsStudioSettings
import com.luc4n3x.levyra.domain.LibrarySort
import com.luc4n3x.levyra.domain.LibrarySortDirection
import com.luc4n3x.levyra.domain.LevyraFontPreset
import com.luc4n3x.levyra.domain.LyricsProviderOrdering
import com.luc4n3x.levyra.domain.VideoQualityTarget
import com.luc4n3x.levyra.domain.PlayerBackgroundMode
import com.luc4n3x.levyra.domain.ReactiveAuraPreset
import com.luc4n3x.levyra.domain.PlayerColorMode
import com.luc4n3x.levyra.domain.PlayerDoubleTapAction
import com.luc4n3x.levyra.domain.PlayerLongPressAction
import com.luc4n3x.levyra.domain.PlayerVerticalSwipeAction
import com.luc4n3x.levyra.domain.PlayerVisualMode
import com.luc4n3x.levyra.domain.ParametricEqBand
import com.luc4n3x.levyra.domain.NightListeningPreset
import com.luc4n3x.levyra.domain.OnboardingDraft
import com.luc4n3x.levyra.domain.OrbitLayout
import com.luc4n3x.levyra.domain.ParametricEqProfile
import com.luc4n3x.levyra.domain.ParametricFilterType
import com.luc4n3x.levyra.domain.AudioOffloadPreference
import com.luc4n3x.levyra.domain.SpectrumVisualizerStyle
import com.luc4n3x.levyra.domain.DEFAULT_GENTLE_WAKE_DAYS
import com.luc4n3x.levyra.domain.GentleWakeSettings
import com.luc4n3x.levyra.domain.GentleWakeSourceType
import com.luc4n3x.levyra.domain.MorningResumeSnapshot
import com.luc4n3x.levyra.domain.MotionControlSettings
import com.luc4n3x.levyra.domain.MotionShakeSensitivity
import com.luc4n3x.levyra.domain.ReplayGainMode
import com.luc4n3x.levyra.domain.SleepWithMusicSettings
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

private const val PREFERENCES_NAME = "levyra_prefs"
internal const val DEFAULT_SPONSORBLOCK_ENABLED = true
internal const val JAM_DISPLAY_NAME_MAX_LENGTH = 32

internal fun normalizeJamDisplayName(value: String): String =
    value.trim().take(JAM_DISPLAY_NAME_MAX_LENGTH)

private val Context.levyraDataStore by preferencesDataStore(
    name = PREFERENCES_NAME,
    produceMigrations = { context -> listOf(SharedPreferencesMigration(context, PREFERENCES_NAME)) }
)

data class LevyraPreferencesSnapshot(
    val onboarded: Boolean,
    val tastes: Set<String>,
    val userName: String,
    val languageCode: String,
    val musicRegionId: String = LevyraMusicRegion.AUTO,
    val animationsEnabled: Boolean,
    val motionArtworkEnabled: Boolean,
    val dynamicColor: Boolean,
    val sponsorBlock: Boolean,
    val skipSilence: Boolean,
    val preferLocalAudio: Boolean = false,
    val floatingPlayerEnabled: Boolean = false,
    val preferOnlineAudio: Boolean = false,
    val highestQualityAudio: Boolean = false,
    val localModeEnabled: Boolean = false,
    val audioQuality: String,
    val dismissedUpdateVersion: String,
    val lastTrack: Track?,
    val lastPositionMs: Long,
    val recentSearches: List<Track>,
    val personalOrbitTracks: List<Track>,
    val audioNormalization: Boolean,
    val lyricsTranslationEnabled: Boolean,
    val themePreset: String,
    val themeAccent: Int = 0,
    val ambientSettings: LevyraAmbientSettings = LevyraAmbientSettings(),
    val audioSettings: LevyraAudioSettings,
    val interfaceSettings: LevyraInterfaceSettings,
    val downloadSettings: LevyraDownloadSettings,
    val smartOfflineSettings: LevyraSmartOfflineSettings = LevyraSmartOfflineSettings(),
    val backupSettings: LevyraBackupSettings,
    val automationSettings: LevyraAutomationSettings = LevyraAutomationSettings(),
    val jamDisplayName: String = "",
    val highQualityAudioMode: HighQualityAudioMode = HighQualityAudioMode.DEFAULT,
    val qobuzEnabled: Boolean = true,
    val lyricsLatencyProfiles: LyricsLatencyProfiles = LyricsLatencyProfiles(),
    val videoQualityTarget: VideoQualityTarget = VideoQualityTarget.AUTO,
    val lyricsProviderOrdering: LyricsProviderOrdering = LyricsProviderOrdering(),
    val lyricsStudioSettings: LevyraLyricsStudioSettings = LevyraLyricsStudioSettings(),
    val homeStudioSettings: LevyraHomeStudioSettings = LevyraHomeStudioSettings(),
    val homeCompositionSettings: com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings = com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings(),
    val hiddenHomePlaylists: List<HiddenHomePlaylist> = emptyList(),
    val preferredAudioLanguage: String = "",
    val miniPlayerStudioSettings: LevyraMiniPlayerStudioSettings = LevyraMiniPlayerStudioSettings(),
    val customThemes: List<LevyraCustomTheme> = emptyList(),
    val navigationStudioSettings: LevyraNavigationStudioSettings = LevyraNavigationStudioSettings(),
    val motionControlSettings: MotionControlSettings = MotionControlSettings(),
    val gentleWakeSettings: GentleWakeSettings = GentleWakeSettings(),
    val sleepWithMusicSettings: SleepWithMusicSettings = SleepWithMusicSettings(),
    val morningResumeSnapshot: MorningResumeSnapshot? = null
)

@Volatile
private var sharedPreferencesStore: LevyraPreferencesStore? = null

private fun sharedPreferencesStore(context: Context): LevyraPreferencesStore =
    sharedPreferencesStore ?: synchronized(LevyraPreferencesStore::class.java) {
        sharedPreferencesStore ?: LevyraPreferencesStore(
            context.applicationContext.levyraDataStore,
            CoroutineScope(SupervisorJob() + Dispatchers.IO)
        ).also { sharedPreferencesStore = it }
    }

internal fun preloadLevyraPreferences(context: Context) {
    sharedPreferencesStore(context)
}

class LevyraPreferences internal constructor(private val store: LevyraPreferencesStore) {
    constructor(context: Context) : this(sharedPreferencesStore(context))

    fun snapshot(): LevyraPreferencesSnapshot = store.derived("snapshot") { snapshotFrom(it) }

    suspend fun restoreSnapshot(snapshot: LevyraPreferencesSnapshot) {
        val normalizedLanguage = LevyraLanguageCatalog.normalize(snapshot.languageCode)
        LevyraMusicRegion.apply(snapshot.musicRegionId)
        val normalizedAudio = snapshot.audioSettings.normalized()
        val normalizedInterface = snapshot.interfaceSettings.normalized()
        val normalizedAmbient = snapshot.ambientSettings.normalized()
        val normalizedDownloads = snapshot.downloadSettings.normalized()
        val normalizedSmartOffline = snapshot.smartOfflineSettings.normalized()
        val normalizedBackup = snapshot.backupSettings.normalized()
        val recentSearchesJson = JSONArray().apply { snapshot.recentSearches.forEach { put(TrackJson.toJson(it)) } }.toString()
        val personalOrbitJson = JSONArray().apply {
            snapshot.personalOrbitTracks.take(LevyraPersonalOrbit.DISPLAY_LIMIT).forEach { put(TrackJson.toJson(it)) }
        }.toString()
        store.commit { mutable ->
            mutable[KEY_ONBOARDED] = snapshot.onboarded
            mutable[KEY_TASTES] = snapshot.tastes
            mutable[KEY_USER_NAME] = snapshot.userName
            mutable[KEY_LANGUAGE_CODE] = normalizedLanguage
            mutable[KEY_MUSIC_REGION_ID] = LevyraMusicRegion.normalize(snapshot.musicRegionId)
            mutable[KEY_ANIMATIONS] = snapshot.animationsEnabled
            mutable[KEY_MOTION_ARTWORK] = snapshot.motionArtworkEnabled
            mutable[KEY_DYNAMIC_COLOR] = snapshot.dynamicColor
            mutable[KEY_SPONSORBLOCK] = snapshot.sponsorBlock
            mutable[KEY_SKIP_SILENCE] = snapshot.skipSilence
            mutable[KEY_PREFER_LOCAL_AUDIO] = snapshot.preferLocalAudio
            mutable[KEY_FLOATING_PLAYER] = snapshot.floatingPlayerEnabled
            mutable[KEY_PREFER_ONLINE_AUDIO] = snapshot.preferOnlineAudio
            mutable[KEY_HIGHEST_QUALITY_AUDIO] = snapshot.highestQualityAudio
            mutable[KEY_LOCAL_MODE] = snapshot.localModeEnabled
            mutable[KEY_AUDIO_QUALITY] = normalizeAudioQuality(snapshot.audioQuality)
            mutable[KEY_HIGH_QUALITY_ALTERNATIVE_AUDIO] = snapshot.highQualityAudioMode.storageValue
            mutable[KEY_QOBUZ_ENABLED] = snapshot.qobuzEnabled
            mutable[KEY_AUDIO_NORMALIZATION] = snapshot.audioNormalization
            mutable[KEY_LYRICS_TRANSLATION] = snapshot.lyricsTranslationEnabled
            mutable[KEY_LYRICS_LATENCY_PROFILES] = snapshot.lyricsLatencyProfiles.encode()
            mutable[KEY_VIDEO_QUALITY] = snapshot.videoQualityTarget.storageValue
            mutable[KEY_LYRICS_PROVIDER_ORDERING] = snapshot.lyricsProviderOrdering.encode()
            mutable[KEY_LYRICS_STUDIO_SETTINGS] = snapshot.lyricsStudioSettings.encode()
            mutable[KEY_HOME_STUDIO_SETTINGS] = snapshot.homeStudioSettings.encode()
            mutable[KEY_HOME_COMPOSITION_SETTINGS] = snapshot.homeCompositionSettings.encode()
            mutable[KEY_HIDDEN_HOME_PLAYLISTS] = HiddenHomePlaylists.toJson(snapshot.hiddenHomePlaylists).toString()
            mutable[KEY_PREFERRED_AUDIO_LANGUAGE] = com.luc4n3x.levyra.data.AudioLanguageIntelligence.normalizeLanguage(snapshot.preferredAudioLanguage)
            mutable[KEY_MINI_PLAYER_STUDIO_SETTINGS] = snapshot.miniPlayerStudioSettings.encode()
            mutable[KEY_NAVIGATION_STUDIO_SETTINGS] = snapshot.navigationStudioSettings.encode()
            mutable[KEY_CUSTOM_THEMES] = LevyraCustomThemes.encode(snapshot.customThemes)
            mutable[KEY_THEME_PRESET] = com.luc4n3x.levyra.ui.theme.LevyraThemes.normalize(snapshot.themePreset)
            mutable[KEY_THEME_ACCENT] = snapshot.themeAccent
            mutable[KEY_AMBIENT_BRIGHTNESS] = normalizedAmbient.brightness
            mutable[KEY_AMBIENT_AUTO_DIM] = normalizedAmbient.autoDim
            mutable[KEY_AMBIENT_AUTO_DIM_SECONDS] = normalizedAmbient.autoDimAfterSeconds
            mutable[KEY_AMBIENT_PIXEL_SHIFT] = normalizedAmbient.pixelShift
            mutable[KEY_AMBIENT_PROXIMITY_BLACKOUT] = normalizedAmbient.proximityBlackout
            mutable[KEY_AMBIENT_SHOW_LYRICS] = normalizedAmbient.showLyrics
            mutable[KEY_AMBIENT_SHOW_CANVAS] = normalizedAmbient.showCanvas
            mutable[KEY_AMBIENT_MODE] = normalizedAmbient.mode.id
            mutable[KEY_AMBIENT_SHOW_CLOCK] = normalizedAmbient.showClock
            mutable[KEY_AMBIENT_SHOW_TITLE] = normalizedAmbient.showTitle
            mutable[KEY_AMBIENT_SHOW_PROGRESS] = normalizedAmbient.showProgress
            mutable[KEY_AMBIENT_AMOLED_BLACK] = normalizedAmbient.amoledBlack
            mutable[KEY_JAM_DISPLAY_NAME] = normalizeJamDisplayName(snapshot.jamDisplayName)
            writeAutomationSettings(mutable, snapshot.automationSettings.normalized())
            writeMotionControlSettings(mutable, snapshot.motionControlSettings.normalized())
            writeGentleWakeSettings(mutable, snapshot.gentleWakeSettings.normalized())
            writeSleepWithMusicSettings(mutable, snapshot.sleepWithMusicSettings.normalized())
            writeMorningResumeSnapshot(mutable, snapshot.morningResumeSnapshot)
            mutable[KEY_AUDIO_EQ_ENABLED] = normalizedAudio.equalizerEnabled
            mutable[KEY_AUDIO_EQ_PRESET] = normalizedAudio.presetId
            mutable[KEY_AUDIO_EQ_BANDS] = normalizedAudio.bandLevels.joinToString(",")
            mutable[KEY_AUDIO_BASS_BOOST] = normalizedAudio.bassBoost
            mutable[KEY_AUDIO_VIRTUALIZER] = normalizedAudio.virtualizer
            mutable[KEY_AUDIO_HEADPHONE_SPATIALIZATION] = normalizedAudio.headphoneSpatializationEnabled
            mutable[KEY_AUDIO_PREAMP_DB] = normalizedAudio.preampDb
            mutable[KEY_AUDIO_CUSTOM_PRESETS] = customPresetsToJson(normalizedAudio.customPresets)
            mutable[KEY_AUDIO_LIMITER] = normalizedAudio.limiterEnabled
            mutable[KEY_AUDIO_CROSSFADE] = normalizedAudio.crossfadeSeconds
            mutable[KEY_AUDIO_DJ_SOFT] = normalizedAudio.djSoftMode
            mutable[KEY_AUDIO_AUTOMIX] = normalizedAudio.autoMixEnabled
            mutable[KEY_AUDIO_AUTOMIX_AUTOMATIC] = normalizedAudio.autoMixAutomatic
            mutable[KEY_AUDIO_AUTOMIX_INTENSITY] = normalizedAudio.autoMixIntensity.name
            mutable[KEY_AUDIO_AUTOMIX_LOOP] = normalizedAudio.autoMixSmartLoop
            mutable[KEY_AUDIO_AUTOMIX_HARMONIC] = normalizedAudio.autoMixHarmonic
            mutable[KEY_AUDIO_REPLAY_GAIN] = normalizedAudio.replayGainActive
            mutable[KEY_AUDIO_REPLAY_GAIN_MODE] = normalizedAudio.effectiveReplayGainMode.storageValue
            mutable[KEY_AUDIO_REPLAY_GAIN_PREAMP] = normalizedAudio.replayGainPreampDb
            mutable[KEY_AUDIO_REPLAY_GAIN_PREVENT_CLIPPING] = normalizedAudio.replayGainPreventClipping
            mutable[KEY_AUDIO_SPEED] = normalizedAudio.playbackSpeed
            mutable[KEY_AUDIO_PITCH] = normalizedAudio.pitch
            mutable[KEY_AUDIO_GAPLESS] = normalizedAudio.gaplessEnabled
            mutable[KEY_AUDIO_PRELOAD_NEXT] = normalizedAudio.preloadNextTrack
            mutable[KEY_AUDIO_ADVANCED_QUEUE_PREFETCH] = normalizedAudio.advancedQueuePrefetchTracks
            mutable[KEY_AUDIO_ADVANCED_QUEUE_PREFETCH_MOBILE_DATA] = normalizedAudio.advancedQueuePrefetchOnMobileData
            mutable[KEY_AUDIO_AAUDIO_OUTPUT] = normalizedAudio.aaudioOutputEnabled
            mutable[KEY_AUDIO_PARAMETRIC_ENABLED] = normalizedAudio.parametricEqualizerEnabled
            mutable[KEY_AUDIO_PARAMETRIC_ACTIVE] = normalizedAudio.activeParametricProfile?.let(::parametricProfileToJson)?.toString().orEmpty()
            mutable[KEY_AUDIO_PARAMETRIC_PROFILES] = parametricProfilesToJson(normalizedAudio.customParametricProfiles)
            mutable[KEY_AUDIO_ORBIT_LAYOUT] = normalizedAudio.orbitLayout?.encoded().orEmpty()
            mutable[KEY_AUDIO_ENHANCED_AUDIO] = normalizedAudio.enhancedAudioEnabled
            mutable[KEY_AUDIO_OFFLOAD_PREFERENCE] = normalizedAudio.audioOffloadPreference.storageValue
            mutable[KEY_AUDIO_SPECTRUM_VISUALIZER] = normalizedAudio.spectrumVisualizerStyle.storageValue
            mutable[KEY_AUDIO_NIGHT_ENABLED] = normalizedAudio.nightListeningEnabled
            mutable[KEY_AUDIO_NIGHT_PRESET] = normalizedAudio.nightListeningPreset.storageValue
            mutable[KEY_AUDIO_NIGHT_TRIM] = normalizedAudio.nightListeningTrimDb
            mutable[KEY_AUDIO_SMART_PROFILES_ENABLED] = normalizedAudio.smartAudioProfilesEnabled
            mutable[KEY_AUDIO_SMART_RESUME_ENABLED] = normalizedAudio.smartResumeEnabled
            mutable[KEY_AUDIO_SMART_RESUME_PROFILE] = normalizedAudio.smartResumeProfile.storageValue
            mutable[KEY_AUDIO_SMART_RESUME_MIN_PAUSE] = normalizedAudio.smartResumeMinPauseSeconds
            mutable[KEY_AUDIO_ADAPTIVE_ENABLED] = normalizedAudio.adaptiveListeningEnabled
            mutable[KEY_AUDIO_ADAPTIVE_SENSITIVITY] = normalizedAudio.adaptiveListeningSensitivity.storageValue
            mutable[KEY_AUDIO_ADAPTIVE_MAX_BOOST] = normalizedAudio.adaptiveListeningMaxBoostDb
            mutable[KEY_AUDIO_SMART_PROFILES] = smartAudioProfilesToJson(normalizedAudio.smartAudioProfiles)
            mutable[KEY_AUDIO_BUFFER_MODE] = normalizedAudio.playbackBuffer.mode.storageValue
            mutable[KEY_AUDIO_BUFFER_MIN_SECONDS] = normalizedAudio.playbackBuffer.minBufferSeconds
            mutable[KEY_AUDIO_BUFFER_MAX_SECONDS] = normalizedAudio.playbackBuffer.maxBufferSeconds
            mutable[KEY_AUDIO_BUFFER_PLAYBACK_SECONDS] = normalizedAudio.playbackBuffer.playbackBufferSeconds
            mutable[KEY_AUDIO_BUFFER_REBUFFER_SECONDS] = normalizedAudio.playbackBuffer.rebufferSeconds
            mutable[KEY_UI_COMPACT_HOME] = normalizedInterface.compactHome
            mutable[KEY_UI_PERSONAL_ORBIT] = normalizedInterface.showPersonalOrbit
            mutable[KEY_UI_RESONANCE] = normalizedInterface.showResonance
            mutable[KEY_UI_NEW_RELEASES] = normalizedInterface.showNewReleases
            mutable[KEY_RELEASE_NOTIFICATIONS] = normalizedInterface.releaseNotificationsEnabled
            mutable[KEY_UI_ALBUMS] = normalizedInterface.showAlbumsForYou
            mutable[KEY_UI_ARTISTS] = normalizedInterface.showTrendingArtists
            mutable[KEY_UI_CHARTS] = normalizedInterface.showCharts
            mutable[KEY_UI_FONT_PRESET] = normalizedInterface.fontPreset.name
            mutable[KEY_UI_PLAYER_GESTURES] = normalizedInterface.playerGesturesEnabled
            mutable[KEY_UI_SWIPE_TRACK_CHANGE] = normalizedInterface.swipeTrackChangeEnabled
            mutable[KEY_UI_DOCK_SCROLL_EFFECT] = normalizedInterface.dockScrollEffect.storageId
            mutable[KEY_UI_DOUBLE_TAP_ACTION] = normalizedInterface.doubleTapAction.name
            mutable[KEY_UI_DOUBLE_TAP_SECONDS] = normalizedInterface.doubleTapSeekSeconds
            mutable[KEY_UI_LONG_PRESS_ACTION] = normalizedInterface.longPressAction.name
            mutable[KEY_UI_LONG_PRESS_SPEED] = normalizedInterface.longPressSpeed
            mutable[KEY_UI_ANIMATION_SPEED] = normalizedInterface.animationSpeed
            mutable[KEY_UI_VERTICAL_SWIPE_ACTION] = normalizedInterface.verticalSwipeAction.name
            mutable[KEY_UI_CANVAS_QUALITY] = normalizedInterface.canvasQuality.name
            mutable[KEY_UI_CANVAS_SOURCE] = normalizedInterface.canvasSource.name
            mutable[KEY_UI_VISUAL_PERFORMANCE] = normalizedInterface.visualPerformance.name
            mutable[KEY_UI_ARTWORK_CROP] = normalizedInterface.artworkCrop.storageId
            mutable[KEY_UI_LIQUID_GLASS] = normalizedInterface.liquidGlassEnabled
            mutable[KEY_UI_GLASS_BLUR] = normalizedInterface.glassBlur
            mutable[KEY_UI_GLASS_TRANSPARENCY] = normalizedInterface.glassTransparency
            mutable[KEY_UI_GLASS_TINT] = normalizedInterface.glassTint
            mutable[KEY_UI_GLASS_LOOK] = normalizedInterface.glassLook
            mutable[KEY_UI_GLASS_REFRACTION] = normalizedInterface.glassRefraction
            mutable[KEY_UI_MOTION_ARTWORK_WIFI_ONLY] = normalizedInterface.motionArtworkWifiOnly
            mutable[KEY_UI_ENHANCE_VIDEO_METADATA] = normalizedInterface.enhanceVideoMetadata
            mutable[KEY_UI_KEEP_SCREEN_ON_WHILE_PLAYING] = normalizedInterface.keepScreenOnWhilePlaying
            mutable[KEY_UI_PURE_BLACK] = normalizedInterface.pureBlack
            mutable[KEY_UI_STARTUP_ANIMATION] = normalizedInterface.startupAnimation
            mutable[KEY_UI_LIST_ENTRANCE] = normalizedInterface.listEntrance.storageValue
            mutable[KEY_UI_LIST_ENTRANCE_ONLY_FIRST] = normalizedInterface.listEntranceOnlyFirst
            mutable[KEY_UI_TV_MODE] = normalizedInterface.tvMode.storageId
            mutable[KEY_UI_SKIN] = normalizedInterface.skin.name
            mutable[KEY_PRISM_APPEARANCE] = normalizedInterface.prism.appearance.name
            mutable[KEY_PRISM_PLAYER_LAYOUT] = normalizedInterface.prism.playerLayout.name
            mutable[KEY_PRISM_TRANSLUCENCY] = normalizedInterface.prism.translucency.name
            mutable[KEY_TORQUE_ACCENT] = normalizedInterface.torque.accent.name
            mutable[KEY_IVORY_APPEARANCE] = normalizedInterface.ivory.appearance.name
            mutable[KEY_UI_HAPTIC_FEEDBACK] = normalizedInterface.hapticFeedback
            mutable[KEY_UI_IMMERSIVE_HIDE_STATUS] = normalizedInterface.immersive.hideStatusBar
            mutable[KEY_UI_IMMERSIVE_HIDE_NAVIGATION] = normalizedInterface.immersive.hideNavigationBar
            mutable[KEY_UI_IMMERSIVE_FULL] = normalizedInterface.immersive.fullImmersive
            mutable[KEY_UI_IMMERSIVE_EVERYWHERE] = normalizedInterface.immersive.everywhere
            mutable[KEY_UI_MUSIC_VIDEO_PREFERENCE] = normalizedInterface.musicVideoPreference.storageValue
            mutable[KEY_UI_LAST_MUSIC_VIDEO_MODE] = normalizedInterface.lastMusicVideoMode
            mutable[KEY_UI_PLAYER_FOCUS] = normalizedInterface.playerFocusEnabled
            mutable[KEY_UI_FLOATING_NAV_ENABLED] = normalizedInterface.floatingNav.enabled
            mutable[KEY_UI_FLOATING_NAV_SIDE] = normalizedInterface.floatingNav.side.storageId
            mutable[KEY_UI_FLOATING_NAV_ANCHOR] = normalizedInterface.floatingNav.anchor
            mutable[KEY_UI_FLOATING_NAV_HIDE_BOTTOM_BAR] = normalizedInterface.floatingNav.hideBottomBar
            mutable[KEY_UI_PLAYER_VISUAL_MODE] = normalizedInterface.playerVisualMode.name
            mutable[KEY_UI_PLAYER_BACKGROUND] = normalizedInterface.playerBackground.name
            mutable[KEY_UI_REACTIVE_AURA_PRESET] = normalizedInterface.reactiveAuraPreset.name
            mutable[KEY_UI_REACTIVE_AURA_INTENSITY] = normalizedInterface.reactiveAuraIntensity
            mutable[KEY_UI_PLAYER_VOLUME_BAR] = normalizedInterface.playerVolumeBar
            mutable[KEY_UI_PLAYER_COMMENTS] = normalizedInterface.playerComments
            mutable[KEY_UI_PLAYER_COLOR_MODE] = normalizedInterface.playerColorMode.name
            mutable[KEY_UI_PLAYER_COLOR_ACCENT] = normalizedInterface.playerColorAccent
            mutable[KEY_UI_LIBRARY_SORT] = normalizedInterface.librarySort.name
            mutable[KEY_UI_LIBRARY_SORT_DIRECTION] = normalizedInterface.librarySortDirection.name
            mutable[KEY_DOWNLOAD_WIFI_ONLY] = normalizedDownloads.wifiOnly
            mutable[KEY_DOWNLOAD_CHARGING_ONLY] = normalizedDownloads.chargingOnly
            mutable[KEY_DOWNLOAD_RESUMABLE] = normalizedDownloads.resumable
            mutable[KEY_DOWNLOAD_CONCURRENCY] = normalizedDownloads.maxConcurrentDownloads
            mutable[KEY_DOWNLOAD_PRESET] = normalizedDownloads.preset.name
            mutable[KEY_DOWNLOAD_FOLDER_MODE] = normalizedDownloads.folderMode.name
            mutable[KEY_DOWNLOAD_DESTINATION] = normalizedDownloads.destination.name
            mutable[KEY_DOWNLOAD_DESTINATION_TREE_URI] = normalizedDownloads.destinationTreeUri
            mutable[KEY_DOWNLOAD_MAX_RATE] = normalizedDownloads.maxRateKbps
            mutable[KEY_DOWNLOAD_EMBED_METADATA] = normalizedDownloads.embedMetadata
            mutable[KEY_DOWNLOAD_EMBED_ARTWORK] = normalizedDownloads.embedArtwork
            mutable[KEY_DOWNLOAD_VERIFY_FILE] = normalizedDownloads.verifyFile
            mutable[KEY_DOWNLOAD_SKIP_EXISTING] = normalizedDownloads.skipExisting
            writeSmartOfflineSettings(mutable, normalizedSmartOffline)
            mutable[KEY_BACKUP_ENABLED] = normalizedBackup.enabled
            mutable[KEY_BACKUP_FREQUENCY] = normalizedBackup.frequency.name
            mutable[KEY_BACKUP_RETENTION] = normalizedBackup.retentionCount
            mutable[KEY_BACKUP_CHARGING_ONLY] = normalizedBackup.chargingOnly
            mutable[KEY_BACKUP_PRE_UPDATE] = normalizedBackup.preUpdate
            mutable[KEY_RECENT_SEARCHES] = recentSearchesJson
            mutable[personalOrbitTracksKey(normalizedLanguage)] = personalOrbitJson
            if (snapshot.lastTrack == null) {
                mutable.remove(KEY_LAST_TRACK)
                mutable.remove(KEY_LAST_POSITION)
            } else {
                mutable[KEY_LAST_TRACK] = TrackJson.toJson(snapshot.lastTrack).toString()
                mutable[KEY_LAST_POSITION] = snapshot.lastPositionMs.coerceAtLeast(0L)
            }
        }
    }

    fun isOnboarded(): Boolean = read { it[KEY_ONBOARDED] ?: false }

    fun setOnboarded(tastes: Set<String>) {
        setOnboardingState(true, tastes)
    }

    fun setOnboardingState(onboarded: Boolean, tastes: Set<String>) {
        write {
            it[KEY_ONBOARDED] = onboarded
            it[KEY_TASTES] = tastes
        }
    }

    fun onboardingDraft(): OnboardingDraft = read {
        OnboardingDraft(
            step = it[KEY_ONBOARDING_DRAFT_STEP].orEmpty(),
            languageCode = it[KEY_ONBOARDING_DRAFT_LANGUAGE].orEmpty(),
            name = it[KEY_ONBOARDING_DRAFT_NAME].orEmpty(),
            artistIds = it[KEY_ONBOARDING_DRAFT_ARTISTS].orEmpty()
        )
    }

    fun setOnboardingDraft(draft: OnboardingDraft) {
        write {
            it[KEY_ONBOARDING_DRAFT_STEP] = draft.step
            it[KEY_ONBOARDING_DRAFT_LANGUAGE] = draft.languageCode
            it[KEY_ONBOARDING_DRAFT_NAME] = draft.name
            it[KEY_ONBOARDING_DRAFT_ARTISTS] = draft.artistIds
        }
    }

    fun youtubeMusicIntroSeen(): Boolean = read { it[KEY_YOUTUBE_MUSIC_INTRO_SEEN] ?: false }

    fun setYoutubeMusicIntroSeen() {
        write { it[KEY_YOUTUBE_MUSIC_INTRO_SEEN] = true }
    }

    fun termsAcceptedVersion(): Int = read { it[KEY_TERMS_ACCEPTED_VERSION] ?: 0 }

    fun setTermsAcceptedVersion(version: Int) {
        write { it[KEY_TERMS_ACCEPTED_VERSION] = version }
    }

    fun supportPromptState(): SupportPromptState = read {
        SupportPromptState(
            versionCode = it[KEY_SUPPORT_PROMPT_VERSION] ?: 0,
            opens = it[KEY_SUPPORT_PROMPT_OPENS] ?: 0,
            lastOpenAtMs = it[KEY_SUPPORT_PROMPT_LAST_OPEN_AT] ?: 0L,
            finished = it[KEY_SUPPORT_PROMPT_FINISHED] ?: false
        )
    }

    fun recordSupportPromptOpen(state: SupportPromptState) {
        write {
            it[KEY_SUPPORT_PROMPT_VERSION] = state.versionCode
            it[KEY_SUPPORT_PROMPT_OPENS] = state.opens
            it[KEY_SUPPORT_PROMPT_LAST_OPEN_AT] = state.lastOpenAtMs
        }
    }

    suspend fun finishSupportPrompt() {
        store.commit { it[KEY_SUPPORT_PROMPT_FINISHED] = true }
    }

    fun donationPromptVersion(): String = read { it[KEY_DONATION_PROMPT_VERSION].orEmpty() }

    fun newYearDonationSeen(): Boolean = read { it[KEY_NEW_YEAR_DONATION_SEEN] ?: false }

    fun setDonationPromptVersion(version: String) {
        write { it[KEY_DONATION_PROMPT_VERSION] = version }
    }

    suspend fun finishNewYearDonation(version: String) {
        store.commit {
            it[KEY_DONATION_PROMPT_VERSION] = version
            it[KEY_NEW_YEAR_DONATION_SEEN] = true
        }
    }

    fun tastes(): Set<String> = read { it[KEY_TASTES].orEmpty() }

    fun userName(): String = read { it[KEY_USER_NAME].orEmpty() }

    fun setUserName(name: String) {
        write { it[KEY_USER_NAME] = name }
    }

    fun languageCode(): String = read { LevyraLanguageCatalog.normalize(it[KEY_LANGUAGE_CODE].orEmpty().ifBlank { LevyraLanguageCatalog.deviceDefault() }) }

    fun setLanguageCode(code: String) {
        write { it[KEY_LANGUAGE_CODE] = LevyraLanguageCatalog.normalize(code) }
    }

    fun animationsEnabled(): Boolean = read { it[KEY_ANIMATIONS] ?: true }

    fun setAnimationsEnabled(value: Boolean) {
        write { it[KEY_ANIMATIONS] = value }
    }

    suspend fun setMotionArtworkEnabled(value: Boolean) {
        try {
            store.commit { it[KEY_MOTION_ARTWORK] = value }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore write failed")
        }
    }

    fun themePreset(): String = read {
        com.luc4n3x.levyra.ui.theme.LevyraThemes.normalize(it[KEY_THEME_PRESET].orEmpty())
    }

    fun setThemePreset(value: String) {
        write { it[KEY_THEME_PRESET] = com.luc4n3x.levyra.ui.theme.LevyraThemes.normalize(value) }
    }

    fun themeAccent(): Int = read { it[KEY_THEME_ACCENT] ?: 0 }

    val customThemesFlow: kotlinx.coroutines.flow.Flow<List<LevyraCustomTheme>> = store.preferences
        .map { preferences -> LevyraCustomThemes.decode(preferences[KEY_CUSTOM_THEMES]) }
        .distinctUntilChanged()

    fun customThemes(): List<LevyraCustomTheme> = read { LevyraCustomThemes.decode(it[KEY_CUSTOM_THEMES]) }

    fun setCustomThemes(value: List<LevyraCustomTheme>) {
        write { it[KEY_CUSTOM_THEMES] = LevyraCustomThemes.encode(value) }
    }

    fun setThemeAccent(value: Int) {
        write { it[KEY_THEME_ACCENT] = value }
    }

    fun dynamicColor(): Boolean = read { it[KEY_DYNAMIC_COLOR] ?: true }

    fun setDynamicColor(value: Boolean) {
        write { it[KEY_DYNAMIC_COLOR] = value }
    }

    fun sponsorBlock(): Boolean = read {
        it[KEY_SPONSORBLOCK] ?: DEFAULT_SPONSORBLOCK_ENABLED
    }

    fun setSponsorBlock(value: Boolean) {
        write { it[KEY_SPONSORBLOCK] = value }
    }

    fun skipSilence(): Boolean = read { it[KEY_SKIP_SILENCE] ?: false }

    fun setSkipSilence(value: Boolean) {
        write { it[KEY_SKIP_SILENCE] = value }
    }

    fun audioNormalization(): Boolean = read { it[KEY_AUDIO_NORMALIZATION] ?: false }

    fun setAudioNormalization(value: Boolean) {
        write { it[KEY_AUDIO_NORMALIZATION] = value }
    }

    fun preferLocalAudio(): Boolean = read { it[KEY_PREFER_LOCAL_AUDIO] ?: false }

    fun setPreferLocalAudio(value: Boolean) {
        write { it[KEY_PREFER_LOCAL_AUDIO] = value }
    }

    val floatingPlayerEnabledFlow: kotlinx.coroutines.flow.Flow<Boolean> = store.preferences
        .map { it[KEY_FLOATING_PLAYER] ?: false }
        .distinctUntilChanged()

    fun floatingPlayerEnabled(): Boolean = read { it[KEY_FLOATING_PLAYER] ?: false }

    fun setFloatingPlayerEnabled(value: Boolean) {
        write { it[KEY_FLOATING_PLAYER] = value }
    }

    fun preferOnlineAudio(): Boolean = read { it[KEY_PREFER_ONLINE_AUDIO] ?: false }

    fun setPreferOnlineAudio(value: Boolean) {
        write { it[KEY_PREFER_ONLINE_AUDIO] = value }
    }

    fun highestQualityAudio(): Boolean = read { it[KEY_HIGHEST_QUALITY_AUDIO] ?: false }

    fun setHighestQualityAudio(value: Boolean) {
        write { it[KEY_HIGHEST_QUALITY_AUDIO] = value }
    }

    fun aiMusicFilterSettings(): com.luc4n3x.levyra.domain.AiMusicFilterSettings = read {
        com.luc4n3x.levyra.domain.AiMusicFilterSettings(
            skipAiMusic = it[KEY_AI_FILTER_SKIP] ?: false,
            includeSuspected = it[KEY_AI_FILTER_INCLUDE_SUSPECTED] ?: false,
            allowManualPlayback = it[KEY_AI_FILTER_ALLOW_MANUAL] ?: true
        )
    }

    fun setAiMusicFilterSettings(value: com.luc4n3x.levyra.domain.AiMusicFilterSettings) {
        write {
            it[KEY_AI_FILTER_SKIP] = value.skipAiMusic
            it[KEY_AI_FILTER_INCLUDE_SUSPECTED] = value.includeSuspected
            it[KEY_AI_FILTER_ALLOW_MANUAL] = value.allowManualPlayback
        }
    }

    val localModeEnabledFlow: kotlinx.coroutines.flow.Flow<Boolean> = store.preferences
        .map { it[KEY_LOCAL_MODE] ?: false }
        .distinctUntilChanged()

    fun localModeEnabled(): Boolean = read { it[KEY_LOCAL_MODE] ?: false }

    fun setLocalModeEnabled(value: Boolean) {
        com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.publish(value)
        write { it[KEY_LOCAL_MODE] = value }
    }

    fun liveRadioSongArtwork(): Boolean = read { it[KEY_LIVE_RADIO_SONG_ARTWORK] ?: true }

    fun setLiveRadioSongArtwork(value: Boolean) {
        write { it[KEY_LIVE_RADIO_SONG_ARTWORK] = value }
    }

    fun lyricsTranslationEnabled(): Boolean = read { it[KEY_LYRICS_TRANSLATION] ?: false }

    fun setLyricsTranslationEnabled(value: Boolean) {
        write { it[KEY_LYRICS_TRANSLATION] = value }
    }

    fun interfaceSettings(): LevyraInterfaceSettings = read { interfaceSettingsFrom(it) }

    fun setInterfaceSettings(value: LevyraInterfaceSettings) {
        val normalized = value.normalized()
        write {
            it[KEY_UI_COMPACT_HOME] = normalized.compactHome
            it[KEY_UI_PERSONAL_ORBIT] = normalized.showPersonalOrbit
            it[KEY_UI_RESONANCE] = normalized.showResonance
            it[KEY_UI_NEW_RELEASES] = normalized.showNewReleases
            it[KEY_RELEASE_NOTIFICATIONS] = normalized.releaseNotificationsEnabled
            it[KEY_UI_ALBUMS] = normalized.showAlbumsForYou
            it[KEY_UI_ARTISTS] = normalized.showTrendingArtists
            it[KEY_UI_CHARTS] = normalized.showCharts
            it[KEY_UI_FONT_PRESET] = normalized.fontPreset.name
            it[KEY_UI_PLAYER_GESTURES] = normalized.playerGesturesEnabled
            it[KEY_UI_SWIPE_TRACK_CHANGE] = normalized.swipeTrackChangeEnabled
            it[KEY_UI_DOCK_SCROLL_EFFECT] = normalized.dockScrollEffect.storageId
            it[KEY_UI_DOUBLE_TAP_ACTION] = normalized.doubleTapAction.name
            it[KEY_UI_DOUBLE_TAP_SECONDS] = normalized.doubleTapSeekSeconds
            it[KEY_UI_LONG_PRESS_ACTION] = normalized.longPressAction.name
            it[KEY_UI_LONG_PRESS_SPEED] = normalized.longPressSpeed
            it[KEY_UI_ANIMATION_SPEED] = normalized.animationSpeed
            it[KEY_UI_VERTICAL_SWIPE_ACTION] = normalized.verticalSwipeAction.name
            it[KEY_UI_CANVAS_QUALITY] = normalized.canvasQuality.name
            it[KEY_UI_CANVAS_SOURCE] = normalized.canvasSource.name
            it[KEY_UI_VISUAL_PERFORMANCE] = normalized.visualPerformance.name
            it[KEY_UI_ARTWORK_CROP] = normalized.artworkCrop.storageId
            it[KEY_UI_LIQUID_GLASS] = normalized.liquidGlassEnabled
            it[KEY_UI_GLASS_BLUR] = normalized.glassBlur
            it[KEY_UI_GLASS_TRANSPARENCY] = normalized.glassTransparency
            it[KEY_UI_GLASS_TINT] = normalized.glassTint
            it[KEY_UI_GLASS_LOOK] = normalized.glassLook
            it[KEY_UI_GLASS_REFRACTION] = normalized.glassRefraction
            it[KEY_UI_MOTION_ARTWORK_WIFI_ONLY] = normalized.motionArtworkWifiOnly
            it[KEY_UI_ENHANCE_VIDEO_METADATA] = normalized.enhanceVideoMetadata
            it[KEY_UI_KEEP_SCREEN_ON_WHILE_PLAYING] = normalized.keepScreenOnWhilePlaying
            it[KEY_UI_PURE_BLACK] = normalized.pureBlack
            it[KEY_UI_STARTUP_ANIMATION] = normalized.startupAnimation
            it[KEY_UI_LIST_ENTRANCE] = normalized.listEntrance.storageValue
            it[KEY_UI_LIST_ENTRANCE_ONLY_FIRST] = normalized.listEntranceOnlyFirst
            it[KEY_UI_TV_MODE] = normalized.tvMode.storageId
            it[KEY_UI_SKIN] = normalized.skin.name
            it[KEY_PRISM_APPEARANCE] = normalized.prism.appearance.name
            it[KEY_PRISM_PLAYER_LAYOUT] = normalized.prism.playerLayout.name
            it[KEY_PRISM_TRANSLUCENCY] = normalized.prism.translucency.name
            it[KEY_TORQUE_ACCENT] = normalized.torque.accent.name
            it[KEY_IVORY_APPEARANCE] = normalized.ivory.appearance.name
            it[KEY_UI_HAPTIC_FEEDBACK] = normalized.hapticFeedback
            it[KEY_UI_IMMERSIVE_HIDE_STATUS] = normalized.immersive.hideStatusBar
            it[KEY_UI_IMMERSIVE_HIDE_NAVIGATION] = normalized.immersive.hideNavigationBar
            it[KEY_UI_IMMERSIVE_FULL] = normalized.immersive.fullImmersive
            it[KEY_UI_IMMERSIVE_EVERYWHERE] = normalized.immersive.everywhere
            it[KEY_UI_MUSIC_VIDEO_PREFERENCE] = normalized.musicVideoPreference.storageValue
            it[KEY_UI_LAST_MUSIC_VIDEO_MODE] = normalized.lastMusicVideoMode
            it[KEY_UI_PLAYER_FOCUS] = normalized.playerFocusEnabled
            it[KEY_UI_FLOATING_NAV_ENABLED] = normalized.floatingNav.enabled
            it[KEY_UI_FLOATING_NAV_SIDE] = normalized.floatingNav.side.storageId
            it[KEY_UI_FLOATING_NAV_ANCHOR] = normalized.floatingNav.anchor
            it[KEY_UI_FLOATING_NAV_HIDE_BOTTOM_BAR] = normalized.floatingNav.hideBottomBar
            it[KEY_UI_PLAYER_VISUAL_MODE] = normalized.playerVisualMode.name
            it[KEY_UI_PLAYER_BACKGROUND] = normalized.playerBackground.name
            it[KEY_UI_REACTIVE_AURA_PRESET] = normalized.reactiveAuraPreset.name
            it[KEY_UI_REACTIVE_AURA_INTENSITY] = normalized.reactiveAuraIntensity
            it[KEY_UI_PLAYER_VOLUME_BAR] = normalized.playerVolumeBar
            it[KEY_UI_PLAYER_COMMENTS] = normalized.playerComments
            it[KEY_UI_PLAYER_COLOR_MODE] = normalized.playerColorMode.name
            it[KEY_UI_PLAYER_COLOR_ACCENT] = normalized.playerColorAccent
            it[KEY_UI_LIBRARY_SORT] = normalized.librarySort.name
            it[KEY_UI_LIBRARY_SORT_DIRECTION] = normalized.librarySortDirection.name
        }
    }

    fun ambientSettings(): LevyraAmbientSettings = read { ambientSettingsFrom(it) }

    fun setAmbientSettings(value: LevyraAmbientSettings) {
        val normalized = value.normalized()
        write {
            it[KEY_AMBIENT_BRIGHTNESS] = normalized.brightness
            it[KEY_AMBIENT_AUTO_DIM] = normalized.autoDim
            it[KEY_AMBIENT_AUTO_DIM_SECONDS] = normalized.autoDimAfterSeconds
            it[KEY_AMBIENT_PIXEL_SHIFT] = normalized.pixelShift
            it[KEY_AMBIENT_PROXIMITY_BLACKOUT] = normalized.proximityBlackout
            it[KEY_AMBIENT_SHOW_LYRICS] = normalized.showLyrics
            it[KEY_AMBIENT_SHOW_CANVAS] = normalized.showCanvas
            it[KEY_AMBIENT_MODE] = normalized.mode.id
            it[KEY_AMBIENT_SHOW_CLOCK] = normalized.showClock
            it[KEY_AMBIENT_SHOW_TITLE] = normalized.showTitle
            it[KEY_AMBIENT_SHOW_PROGRESS] = normalized.showProgress
            it[KEY_AMBIENT_AMOLED_BLACK] = normalized.amoledBlack
        }
    }

    fun downloadSettings(): LevyraDownloadSettings = read { downloadSettingsFrom(it) }

    fun setDownloadSettings(value: LevyraDownloadSettings) {
        val normalized = value.normalized()
        write {
            it[KEY_DOWNLOAD_WIFI_ONLY] = normalized.wifiOnly
            it[KEY_DOWNLOAD_CHARGING_ONLY] = normalized.chargingOnly
            it[KEY_DOWNLOAD_RESUMABLE] = normalized.resumable
            it[KEY_DOWNLOAD_CONCURRENCY] = normalized.maxConcurrentDownloads
            it[KEY_DOWNLOAD_PRESET] = normalized.preset.name
            it[KEY_DOWNLOAD_FOLDER_MODE] = normalized.folderMode.name
            it[KEY_DOWNLOAD_DESTINATION] = normalized.destination.name
            it[KEY_DOWNLOAD_DESTINATION_TREE_URI] = normalized.destinationTreeUri
            it[KEY_DOWNLOAD_MAX_RATE] = normalized.maxRateKbps
            it[KEY_DOWNLOAD_EMBED_METADATA] = normalized.embedMetadata
            it[KEY_DOWNLOAD_EMBED_ARTWORK] = normalized.embedArtwork
            it[KEY_DOWNLOAD_VERIFY_FILE] = normalized.verifyFile
            it[KEY_DOWNLOAD_SKIP_EXISTING] = normalized.skipExisting
        }
    }

    fun smartOfflineSettings(): LevyraSmartOfflineSettings = read { smartOfflineSettingsFrom(it) }

    val smartOfflineSettingsFlow: kotlinx.coroutines.flow.Flow<LevyraSmartOfflineSettings> = store.preferences
        .map(::smartOfflineSettingsFrom)
        .distinctUntilChanged()

    suspend fun setSmartOfflineSettings(value: LevyraSmartOfflineSettings): Boolean {
        val normalized = value.normalized()
        return try {
            store.commit { writeSmartOfflineSettings(it, normalized) }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore Smart Offline write failed")
            false
        }
    }

    fun smartOfflineRemovedTracks(): Set<String> = read { it[KEY_SMART_OFFLINE_REMOVED_TRACKS].orEmpty() }

    fun addSmartOfflineRemovedTracks(trackKeys: Set<String>) = write {
        if (it[KEY_SMART_OFFLINE_ENABLED] == true) {
            it[KEY_SMART_OFFLINE_REMOVED_TRACKS] =
                rememberSmartOfflineRemovals(it[KEY_SMART_OFFLINE_REMOVED_TRACKS].orEmpty(), trackKeys)
        }
    }

    fun backupSettings(): LevyraBackupSettings = read { backupSettingsFrom(it) }

    fun setBackupSettings(value: LevyraBackupSettings) {
        val normalized = value.normalized()
        write {
            it[KEY_BACKUP_ENABLED] = normalized.enabled
            it[KEY_BACKUP_FREQUENCY] = normalized.frequency.name
            it[KEY_BACKUP_RETENTION] = normalized.retentionCount
            it[KEY_BACKUP_CHARGING_ONLY] = normalized.chargingOnly
            it[KEY_BACKUP_PRE_UPDATE] = normalized.preUpdate
        }
    }

    fun lastBackupAt(): Long = read { it[KEY_VAULT_LAST_BACKUP] ?: 0L }

    fun setLastBackupAt(value: Long) {
        write { it[KEY_VAULT_LAST_BACKUP] = value.coerceAtLeast(0L) }
    }

    fun backupTreeUri(): String = read { it[KEY_VAULT_BACKUP_TREE_URI].orEmpty() }

    fun setBackupTreeUri(value: String) {
        write { it[KEY_VAULT_BACKUP_TREE_URI] = value }
    }

    suspend fun persistBackupTreeUri(value: String) {
        store.commit { it[KEY_VAULT_BACKUP_TREE_URI] = value }
    }

    fun vaultSyncFileUri(): String = read { it[KEY_VAULT_SYNC_FILE_URI].orEmpty() }

    fun vaultSyncFileWritesEnabled(): Boolean = read { it[KEY_VAULT_SYNC_FILE_WRITES_ENABLED] ?: false }

    fun vaultSyncFileLastWriteAt(): Long = read { it[KEY_VAULT_SYNC_FILE_LAST_WRITE] ?: 0L }

    suspend fun persistVaultSyncFile(uri: String, writesEnabled: Boolean) {
        store.commit {
            if (it[KEY_VAULT_SYNC_FILE_URI] != uri) it[KEY_VAULT_SYNC_FILE_LAST_WRITE] = 0L
            it[KEY_VAULT_SYNC_FILE_URI] = uri
            it[KEY_VAULT_SYNC_FILE_WRITES_ENABLED] = writesEnabled
        }
    }

    suspend fun setVaultSyncFileWritesEnabled(value: Boolean) {
        store.commit { it[KEY_VAULT_SYNC_FILE_WRITES_ENABLED] = value }
    }

    fun setVaultSyncFileLastWriteAt(value: Long) {
        write { it[KEY_VAULT_SYNC_FILE_LAST_WRITE] = value.coerceAtLeast(0L) }
    }

    fun vaultRuntimeState(): Pair<Long, String> = read {
        (it[KEY_VAULT_LAST_BACKUP] ?: 0L) to it[KEY_VAULT_BACKUP_TREE_URI].orEmpty()
    }

    fun jamDisplayName(): String = read { it[KEY_JAM_DISPLAY_NAME].orEmpty() }

    fun setJamDisplayName(value: String) {
        write { it[KEY_JAM_DISPLAY_NAME] = normalizeJamDisplayName(value) }
    }

    fun relayActivated(): Boolean = read { it[KEY_RELAY_ACTIVATED] ?: false }

    fun setRelayActivated() {
        write { it[KEY_RELAY_ACTIVATED] = true }
    }

    fun relayVisible(): Boolean = read { it[KEY_RELAY_VISIBLE] ?: true }

    fun setRelayVisible(value: Boolean) {
        write { it[KEY_RELAY_VISIBLE] = value }
    }

    fun relayDeviceName(): String = read { it[KEY_RELAY_DEVICE_NAME].orEmpty() }

    fun setRelayDeviceName(value: String) {
        write { it[KEY_RELAY_DEVICE_NAME] = value }
    }

    fun jamGuestId(): String {
        val existing = read { it[KEY_JAM_GUEST_ID].orEmpty() }
        if (com.luc4n3x.levyra.feature.jam.JamIdentity.isValid(existing)) return existing
        val generated = java.util.UUID.randomUUID().toString().replace("-", "").lowercase()
        write { it[KEY_JAM_GUEST_ID] = generated }
        return generated
    }

    fun audioSettings(): LevyraAudioSettings = store.derived("audio_settings") { audioSettingsFrom(it) }

    fun setAudioSettings(value: LevyraAudioSettings) {
        val normalized = value.normalized()
        write {
            it[KEY_AUDIO_EQ_ENABLED] = normalized.equalizerEnabled
            it[KEY_AUDIO_EQ_PRESET] = normalized.presetId
            it[KEY_AUDIO_EQ_BANDS] = normalized.bandLevels.joinToString(",")
            it[KEY_AUDIO_BASS_BOOST] = normalized.bassBoost
            it[KEY_AUDIO_VIRTUALIZER] = normalized.virtualizer
            it[KEY_AUDIO_HEADPHONE_SPATIALIZATION] = normalized.headphoneSpatializationEnabled
            it[KEY_AUDIO_PREAMP_DB] = normalized.preampDb
            it[KEY_AUDIO_CUSTOM_PRESETS] = customPresetsToJson(normalized.customPresets)
            it[KEY_AUDIO_LIMITER] = normalized.limiterEnabled
            it[KEY_AUDIO_CROSSFADE] = normalized.crossfadeSeconds
            it[KEY_AUDIO_DJ_SOFT] = normalized.djSoftMode
            it[KEY_AUDIO_AUTOMIX] = normalized.autoMixEnabled
            it[KEY_AUDIO_AUTOMIX_AUTOMATIC] = normalized.autoMixAutomatic
            it[KEY_AUDIO_AUTOMIX_INTENSITY] = normalized.autoMixIntensity.name
            it[KEY_AUDIO_AUTOMIX_LOOP] = normalized.autoMixSmartLoop
            it[KEY_AUDIO_AUTOMIX_HARMONIC] = normalized.autoMixHarmonic
            it[KEY_AUDIO_REPLAY_GAIN] = normalized.replayGainActive
            it[KEY_AUDIO_REPLAY_GAIN_MODE] = normalized.effectiveReplayGainMode.storageValue
            it[KEY_AUDIO_REPLAY_GAIN_PREAMP] = normalized.replayGainPreampDb
            it[KEY_AUDIO_REPLAY_GAIN_PREVENT_CLIPPING] = normalized.replayGainPreventClipping
            it[KEY_AUDIO_SPEED] = normalized.playbackSpeed
            it[KEY_AUDIO_PITCH] = normalized.pitch
            it[KEY_AUDIO_GAPLESS] = normalized.gaplessEnabled
            it[KEY_AUDIO_PRELOAD_NEXT] = normalized.preloadNextTrack
            it[KEY_AUDIO_ADVANCED_QUEUE_PREFETCH] = normalized.advancedQueuePrefetchTracks
            it[KEY_AUDIO_ADVANCED_QUEUE_PREFETCH_MOBILE_DATA] = normalized.advancedQueuePrefetchOnMobileData
            it[KEY_AUDIO_AAUDIO_OUTPUT] = normalized.aaudioOutputEnabled
            it[KEY_AUDIO_PARAMETRIC_ENABLED] = normalized.parametricEqualizerEnabled
            it[KEY_AUDIO_PARAMETRIC_ACTIVE] = normalized.activeParametricProfile?.let(::parametricProfileToJson)?.toString().orEmpty()
            it[KEY_AUDIO_PARAMETRIC_PROFILES] = parametricProfilesToJson(normalized.customParametricProfiles)
            it[KEY_AUDIO_ORBIT_LAYOUT] = normalized.orbitLayout?.encoded().orEmpty()
            it[KEY_AUDIO_ENHANCED_AUDIO] = normalized.enhancedAudioEnabled
            it[KEY_AUDIO_OFFLOAD_PREFERENCE] = normalized.audioOffloadPreference.storageValue
            it[KEY_AUDIO_SPECTRUM_VISUALIZER] = normalized.spectrumVisualizerStyle.storageValue
            it[KEY_AUDIO_NIGHT_ENABLED] = normalized.nightListeningEnabled
            it[KEY_AUDIO_NIGHT_PRESET] = normalized.nightListeningPreset.storageValue
            it[KEY_AUDIO_NIGHT_TRIM] = normalized.nightListeningTrimDb
            it[KEY_AUDIO_SMART_PROFILES_ENABLED] = normalized.smartAudioProfilesEnabled
            it[KEY_AUDIO_SMART_RESUME_ENABLED] = normalized.smartResumeEnabled
            it[KEY_AUDIO_SMART_RESUME_PROFILE] = normalized.smartResumeProfile.storageValue
            it[KEY_AUDIO_SMART_RESUME_MIN_PAUSE] = normalized.smartResumeMinPauseSeconds
            it[KEY_AUDIO_ADAPTIVE_ENABLED] = normalized.adaptiveListeningEnabled
            it[KEY_AUDIO_ADAPTIVE_SENSITIVITY] = normalized.adaptiveListeningSensitivity.storageValue
            it[KEY_AUDIO_ADAPTIVE_MAX_BOOST] = normalized.adaptiveListeningMaxBoostDb
            it[KEY_AUDIO_SMART_PROFILES] = smartAudioProfilesToJson(normalized.smartAudioProfiles)
            it[KEY_AUDIO_BUFFER_MODE] = normalized.playbackBuffer.mode.storageValue
            it[KEY_AUDIO_BUFFER_MIN_SECONDS] = normalized.playbackBuffer.minBufferSeconds
            it[KEY_AUDIO_BUFFER_MAX_SECONDS] = normalized.playbackBuffer.maxBufferSeconds
            it[KEY_AUDIO_BUFFER_PLAYBACK_SECONDS] = normalized.playbackBuffer.playbackBufferSeconds
            it[KEY_AUDIO_BUFFER_REBUFFER_SECONDS] = normalized.playbackBuffer.rebufferSeconds
        }
    }

    fun audioQuality(): String = read { normalizeAudioQuality(it[KEY_AUDIO_QUALITY].orEmpty()) }

    fun setAudioQuality(value: String) {
        write { it[KEY_AUDIO_QUALITY] = normalizeAudioQuality(value) }
    }

    fun highQualityAudioMode(): HighQualityAudioMode =
        read { HighQualityAudioMode.fromStorage(it[KEY_HIGH_QUALITY_ALTERNATIVE_AUDIO]) }

    fun setHighQualityAudioMode(mode: HighQualityAudioMode) {
        write { it[KEY_HIGH_QUALITY_ALTERNATIVE_AUDIO] = mode.storageValue }
    }

    fun qobuzEnabled(): Boolean = read { it[KEY_QOBUZ_ENABLED] ?: true }

    fun setQobuzEnabled(enabled: Boolean) {
        write { it[KEY_QOBUZ_ENABLED] = enabled }
    }

    fun musicRegionId(): String = read { LevyraMusicRegion.normalize(it[KEY_MUSIC_REGION_ID]) }

    fun setMusicRegionId(regionId: String) {
        val normalized = LevyraMusicRegion.normalize(regionId)
        write { it[KEY_MUSIC_REGION_ID] = normalized }
        LevyraMusicRegion.apply(normalized)
    }

    fun chartRegionId(): String = read { it[KEY_CHART_REGION_ID].orEmpty() }

    fun setChartRegionId(regionId: String) {
        write { it[KEY_CHART_REGION_ID] = regionId }
    }

    fun dismissedUpdateVersion(): String = read { it[KEY_DISMISSED_UPDATE_VERSION].orEmpty() }

    fun setDismissedUpdateVersion(version: String) {
        write { it[KEY_DISMISSED_UPDATE_VERSION] = version }
    }

    fun saveLastPlayback(track: Track?, positionMs: Long) {
        write {
            if (track == null) {
                it.remove(KEY_LAST_TRACK)
                it.remove(KEY_LAST_POSITION)
            } else {
                it[KEY_LAST_TRACK] = TrackJson.toJson(track).toString()
                it[KEY_LAST_POSITION] = positionMs.coerceAtLeast(0L)
            }
        }
    }

    suspend fun clearLastPlayback() {
        store.commit {
            it.remove(KEY_LAST_TRACK)
            it.remove(KEY_LAST_POSITION)
        }
    }

    fun lastTrack(): Track? = snapshot().lastTrack

    fun lastPositionMs(): Long = read { it[KEY_LAST_POSITION] ?: 0L }

    suspend fun flush() = store.commit { }

    fun listeningLifetimeBackfillVersion(): Int = read { it[KEY_LISTENING_LIFETIME_BACKFILL] ?: 0 }

    fun setListeningLifetimeBackfillVersion(value: Int) {
        write { it[KEY_LISTENING_LIFETIME_BACKFILL] = value.coerceAtLeast(0) }
    }

    fun listeningPulseLastPruneMs(): Long = read { it[KEY_LISTENING_PULSE_LAST_PRUNE] ?: 0L }

    fun setListeningPulseLastPruneMs(value: Long) {
        write { it[KEY_LISTENING_PULSE_LAST_PRUNE] = value.coerceAtLeast(0L) }
    }

    fun loadRecentSearches(): List<Track> = snapshot().recentSearches

    fun searchHiddenListens(): Set<String> = read { it[KEY_SEARCH_HIDDEN_LISTENS].orEmpty() }

    fun saveSearchHiddenListens(keys: Set<String>) {
        write { it[KEY_SEARCH_HIDDEN_LISTENS] = keys }
    }

    fun saveRecentSearches(tracks: List<Track>) {
        val array = JSONArray()
        tracks.forEach { array.put(TrackJson.toJson(it)) }
        write { it[KEY_RECENT_SEARCHES] = array.toString() }
    }

    fun loadHomeSections(languageCode: String = languageCode()): List<HomeSection> {
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        return store.derived("home_sections:${LevyraMusicRegion.cacheScope(normalized)}") { preferences ->
            parseHomeSections(preferences[homeSectionsKey(normalized)].orEmpty())
        }
    }

    fun saveHomeSections(sections: List<HomeSection>, languageCode: String = languageCode()) {
        val array = JSONArray()
        sections.take(10).forEach { section ->
            val tracks = JSONArray()
            section.tracks.take(20).forEach { track -> tracks.put(TrackJson.toJson(track)) }
            if (tracks.length() > 0) {
                array.put(JSONObject().put("title", section.title).put("tracks", tracks))
            }
        }
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        write { it[homeSectionsKey(normalized)] = array.toString() }
    }

    fun loadHomeAlbums(languageCode: String = languageCode()): List<AlbumHit> {
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        return store.derived("home_albums:${LevyraMusicRegion.cacheScope(normalized)}") { preferences ->
            parseAlbumHits(preferences[homeAlbumsKey(normalized)].orEmpty())
        }
    }

    fun saveHomeAlbums(albums: List<AlbumHit>, languageCode: String = languageCode()) {
        val array = JSONArray()
        albums.asSequence()
            .filter(::isSafeCachedHomeAlbumHit)
            .take(14)
            .forEach { album ->
                array.put(
                    JSONObject()
                        .put("title", album.title)
                        .put("artist", album.artist)
                        .put("year", album.year)
                        .put("thumbnailUrl", album.thumbnailUrl)
                        .put("query", album.query)
                        .put("browseId", album.browseId)
                        .put("artistBrowseId", album.artistBrowseId)
                        .put("audioPlaylistId", album.audioPlaylistId)
                        .put("explicit", album.explicit)
                        .put("releaseDate", album.releaseDate)
                        .put("upc", album.upc)
                        .put("canonicalUrl", album.canonicalUrl)
                        .put("metadataProvider", album.metadataProvider)
                        .put("metadataConfidence", album.metadataConfidence)
                )
            }
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        write { it[homeAlbumsKey(normalized)] = array.toString() }
    }

    internal fun loadExploreDiscovery(languageCode: String = languageCode()): ExploreDiscoverySnapshot? {
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        return store.derived("explore_discovery:${LevyraMusicRegion.cacheScope(normalized)}") { preferences ->
            decodeExploreDiscoverySnapshot(
                raw = preferences[exploreDiscoveryKey(normalized)].orEmpty(),
                languageCode = normalized
            ) ?: ExploreDiscoverySnapshot(normalized, 0L, emptyList(), emptyMap())
        }.takeIf { snapshot -> snapshot.categories.isNotEmpty() }
    }

    internal fun saveExploreDiscovery(
        categories: List<com.luc4n3x.levyra.domain.ExploreCategory>,
        artwork: Map<String, String>,
        languageCode: String = languageCode(),
        savedAtMs: Long = System.currentTimeMillis()
    ) {
        if (categories.isEmpty()) return
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        val encoded = encodeExploreDiscoverySnapshot(
            languageCode = normalized,
            categories = categories,
            artwork = artwork,
            savedAtMs = savedAtMs
        )
        write { it[exploreDiscoveryKey(normalized)] = encoded }
    }

    fun loadChartTracks(languageCode: String = languageCode(), regionId: String = ""): List<Track> {
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        val chartRegion = regionId.ifBlank { com.luc4n3x.levyra.domain.ChartsCatalog.defaultRegionForLanguage(normalized).id }
        return store.derived("chart_tracks:$normalized:${chartRegion.lowercase()}") { preferences ->
            parseTrackList(preferences[chartTracksKey(normalized, chartRegion)].orEmpty())
        }
    }

    fun loadChartTracksByRegion(
        languageCode: String = languageCode(),
        regionIds: List<String>
    ): Map<String, List<Track>> {
        if (regionIds.isEmpty()) return emptyMap()
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        return read { preferences ->
            val out = LinkedHashMap<String, List<Track>>(regionIds.size)
            regionIds.forEach { regionId ->
                val region = regionId.trim().lowercase()
                if (region.isBlank() || out.containsKey(region)) return@forEach
                val raw = preferences[chartTracksKey(normalized, region)].orEmpty()
                if (raw.isBlank()) return@forEach
                val tracks = parseTrackList(raw)
                if (tracks.isNotEmpty()) out[region] = tracks
            }
            out
        }
    }

    fun saveChartTracks(tracks: List<Track>, languageCode: String = languageCode(), regionId: String = "") {
        val array = JSONArray()
        tracks.take(50).forEach { track -> array.put(TrackJson.toJson(track)) }
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        val chartRegion = regionId.ifBlank { com.luc4n3x.levyra.domain.ChartsCatalog.defaultRegionForLanguage(normalized).id }
        write { it[chartTracksKey(normalized, chartRegion)] = array.toString() }
    }

    fun loadPersonalOrbitTracks(languageCode: String = languageCode()): List<Track> {
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        return store.derived("personal_orbit:$normalized") { preferences ->
            parseTrackList(preferences[personalOrbitTracksKey(normalized)].orEmpty())
        }
    }

    fun savePersonalOrbitTracks(tracks: List<Track>, languageCode: String = languageCode()) {
        val array = JSONArray()
        tracks.take(LevyraPersonalOrbit.DISPLAY_LIMIT).forEach { track -> array.put(TrackJson.toJson(track)) }
        val normalized = LevyraLanguageCatalog.normalize(languageCode)
        write { it[personalOrbitTracksKey(normalized)] = array.toString() }
    }

    private fun snapshotFrom(preferences: Preferences): LevyraPreferencesSnapshot {
        val normalizedLanguage = LevyraLanguageCatalog.normalize(preferences[KEY_LANGUAGE_CODE].orEmpty().ifBlank { LevyraLanguageCatalog.deviceDefault() })
        val localizedOrbit = preferences[personalOrbitTracksKey(normalizedLanguage)].orEmpty()
        return LevyraPreferencesSnapshot(
            onboarded = preferences[KEY_ONBOARDED] ?: false,
            tastes = preferences[KEY_TASTES].orEmpty(),
            userName = preferences[KEY_USER_NAME].orEmpty(),
            languageCode = normalizedLanguage,
            musicRegionId = LevyraMusicRegion.normalize(preferences[KEY_MUSIC_REGION_ID]),
            animationsEnabled = preferences[KEY_ANIMATIONS] ?: true,
            motionArtworkEnabled = preferences[KEY_MOTION_ARTWORK] ?: true,
            dynamicColor = preferences[KEY_DYNAMIC_COLOR] ?: true,
            sponsorBlock = preferences[KEY_SPONSORBLOCK] ?: DEFAULT_SPONSORBLOCK_ENABLED,
            skipSilence = preferences[KEY_SKIP_SILENCE] ?: false,
            preferLocalAudio = preferences[KEY_PREFER_LOCAL_AUDIO] ?: false,
            floatingPlayerEnabled = preferences[KEY_FLOATING_PLAYER] ?: false,
            preferOnlineAudio = preferences[KEY_PREFER_ONLINE_AUDIO] ?: false,
            highestQualityAudio = preferences[KEY_HIGHEST_QUALITY_AUDIO] ?: false,
            localModeEnabled = preferences[KEY_LOCAL_MODE] ?: false,
            audioQuality = normalizeAudioQuality(preferences[KEY_AUDIO_QUALITY].orEmpty()),
            dismissedUpdateVersion = preferences[KEY_DISMISSED_UPDATE_VERSION].orEmpty(),
            lastTrack = parseTrack(preferences[KEY_LAST_TRACK].orEmpty(), "Last track restore failed"),
            lastPositionMs = preferences[KEY_LAST_POSITION] ?: 0L,
            recentSearches = parseTrackList(preferences[KEY_RECENT_SEARCHES].orEmpty()),
            personalOrbitTracks = parseTrackList(localizedOrbit),
            audioNormalization = preferences[KEY_AUDIO_NORMALIZATION] ?: false,
            lyricsTranslationEnabled = preferences[KEY_LYRICS_TRANSLATION] ?: false,
            themePreset = com.luc4n3x.levyra.ui.theme.LevyraThemes.normalize(preferences[KEY_THEME_PRESET].orEmpty()),
            themeAccent = preferences[KEY_THEME_ACCENT] ?: 0,
            ambientSettings = ambientSettingsFrom(preferences),
            audioSettings = audioSettingsFrom(preferences),
            interfaceSettings = interfaceSettingsFrom(preferences),
            downloadSettings = downloadSettingsFrom(preferences),
            smartOfflineSettings = smartOfflineSettingsFrom(preferences),
            backupSettings = backupSettingsFrom(preferences),
            automationSettings = automationSettingsFrom(preferences),
            jamDisplayName = preferences[KEY_JAM_DISPLAY_NAME].orEmpty(),
            highQualityAudioMode = HighQualityAudioMode.fromStorage(preferences[KEY_HIGH_QUALITY_ALTERNATIVE_AUDIO]),
            qobuzEnabled = preferences[KEY_QOBUZ_ENABLED] ?: true,
            lyricsLatencyProfiles = LyricsLatencyProfiles.decode(preferences[KEY_LYRICS_LATENCY_PROFILES].orEmpty()),
            videoQualityTarget = VideoQualityTarget.fromStorage(preferences[KEY_VIDEO_QUALITY]),
            lyricsProviderOrdering = LyricsProviderOrdering.decode(preferences[KEY_LYRICS_PROVIDER_ORDERING]),
            lyricsStudioSettings = LevyraLyricsStudioSettings.decode(preferences[KEY_LYRICS_STUDIO_SETTINGS]),
            homeStudioSettings = LevyraHomeStudioSettings.decode(preferences[KEY_HOME_STUDIO_SETTINGS]),
            homeCompositionSettings = com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings.decode(preferences[KEY_HOME_COMPOSITION_SETTINGS]),
            hiddenHomePlaylists = HiddenHomePlaylists.decode(preferences[KEY_HIDDEN_HOME_PLAYLISTS]),
            preferredAudioLanguage = com.luc4n3x.levyra.data.AudioLanguageIntelligence.normalizeLanguage(preferences[KEY_PREFERRED_AUDIO_LANGUAGE]),
            miniPlayerStudioSettings = LevyraMiniPlayerStudioSettings.decode(preferences[KEY_MINI_PLAYER_STUDIO_SETTINGS]),
            customThemes = LevyraCustomThemes.decode(preferences[KEY_CUSTOM_THEMES]),
            navigationStudioSettings = LevyraNavigationStudioSettings.decode(preferences[KEY_NAVIGATION_STUDIO_SETTINGS]),
            motionControlSettings = motionControlSettingsFrom(preferences),
            gentleWakeSettings = gentleWakeSettingsFrom(preferences),
            sleepWithMusicSettings = sleepWithMusicSettingsFrom(preferences),
            morningResumeSnapshot = morningResumeSnapshotFrom(preferences)
        )
    }


    private fun interfaceSettingsFrom(preferences: Preferences): LevyraInterfaceSettings {
        val storedVisualMode = preferences[KEY_UI_PLAYER_VISUAL_MODE]
        val visualMode = when {
            storedVisualMode != null -> PlayerVisualMode.from(storedVisualMode)
            preferences.contains(KEY_MOTION_ARTWORK) -> {
                if (preferences[KEY_MOTION_ARTWORK] == true) {
                    PlayerVisualMode.Cinema
                } else {
                    PlayerVisualMode.Artwork
                }
            }
            else -> PlayerVisualMode.Flow
        }
        val storedBackground = preferences[KEY_UI_PLAYER_BACKGROUND]
        val background = when {
            storedBackground != null -> PlayerBackgroundMode.from(storedBackground)
            preferences[KEY_UI_PURE_BLACK] == true -> PlayerBackgroundMode.PureBlack
            else -> PlayerBackgroundMode.Dynamic
        }
        val librarySort = LibrarySort.from(preferences[KEY_UI_LIBRARY_SORT].orEmpty())
        return LevyraInterfaceSettings(
            compactHome = preferences[KEY_UI_COMPACT_HOME] ?: false,
            showPersonalOrbit = preferences[KEY_UI_PERSONAL_ORBIT] ?: true,
            showResonance = preferences[KEY_UI_RESONANCE] ?: true,
            showNewReleases = preferences[KEY_UI_NEW_RELEASES] ?: true,
            releaseNotificationsEnabled = preferences[KEY_RELEASE_NOTIFICATIONS] ?: false,
            showAlbumsForYou = preferences[KEY_UI_ALBUMS] ?: true,
            showTrendingArtists = preferences[KEY_UI_ARTISTS] ?: true,
            showCharts = preferences[KEY_UI_CHARTS] ?: true,
            fontPreset = LevyraFontPreset.from(preferences[KEY_UI_FONT_PRESET].orEmpty()),
            playerGesturesEnabled = preferences[KEY_UI_PLAYER_GESTURES] ?: true,
            swipeTrackChangeEnabled = preferences[KEY_UI_SWIPE_TRACK_CHANGE] ?: true,
            dockScrollEffect = DockScrollEffect.from(preferences[KEY_UI_DOCK_SCROLL_EFFECT]),
            doubleTapAction = PlayerDoubleTapAction.from(preferences[KEY_UI_DOUBLE_TAP_ACTION].orEmpty()),
            doubleTapSeekSeconds = preferences[KEY_UI_DOUBLE_TAP_SECONDS] ?: 10,
            longPressAction = PlayerLongPressAction.from(preferences[KEY_UI_LONG_PRESS_ACTION].orEmpty()),
            longPressSpeed = preferences[KEY_UI_LONG_PRESS_SPEED] ?: 2f,
            verticalSwipeAction = PlayerVerticalSwipeAction.from(preferences[KEY_UI_VERTICAL_SWIPE_ACTION].orEmpty()),
            canvasQuality = LevyraCanvasQuality.from(preferences[KEY_UI_CANVAS_QUALITY].orEmpty()),
            canvasSource = LevyraCanvasSource.from(preferences[KEY_UI_CANVAS_SOURCE].orEmpty()),
            visualPerformance = LevyraVisualPerformance.from(preferences[KEY_UI_VISUAL_PERFORMANCE].orEmpty()),
            artworkCrop = ArtworkCropMode.from(preferences[KEY_UI_ARTWORK_CROP]),
            liquidGlassEnabled = preferences[KEY_UI_LIQUID_GLASS] ?: true,
            glassBlur = preferences[KEY_UI_GLASS_BLUR] ?: LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL,
            glassTransparency = preferences[KEY_UI_GLASS_TRANSPARENCY] ?: LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL,
            glassTint = preferences[KEY_UI_GLASS_TINT] ?: LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL,
            glassLook = preferences[KEY_UI_GLASS_LOOK] ?: LevyraInterfaceSettings.DEFAULT_GLASS_LEVEL,
            glassRefraction = preferences[KEY_UI_GLASS_REFRACTION] ?: true,
            motionArtworkWifiOnly = preferences[KEY_UI_MOTION_ARTWORK_WIFI_ONLY] ?: false,
            enhanceVideoMetadata = preferences[KEY_UI_ENHANCE_VIDEO_METADATA] ?: false,
            keepScreenOnWhilePlaying = preferences[KEY_UI_KEEP_SCREEN_ON_WHILE_PLAYING] ?: false,
            pureBlack = preferences[KEY_UI_PURE_BLACK] ?: false,
            startupAnimation = preferences[KEY_UI_STARTUP_ANIMATION] ?: true,
            animationSpeed = com.luc4n3x.levyra.domain.normalizeAnimationSpeed(
                preferences[KEY_UI_ANIMATION_SPEED] ?: com.luc4n3x.levyra.domain.DEFAULT_ANIMATION_SPEED
            ),
            listEntrance = com.luc4n3x.levyra.domain.ListEntranceStyle.fromStorage(preferences[KEY_UI_LIST_ENTRANCE]),
            listEntranceOnlyFirst = preferences[KEY_UI_LIST_ENTRANCE_ONLY_FIRST] ?: false,
            tvMode = LevyraTvMode.from(preferences[KEY_UI_TV_MODE]),
            skin = com.luc4n3x.levyra.domain.LevyraSkin.from(preferences[KEY_UI_SKIN].orEmpty()),
            prism = com.luc4n3x.levyra.domain.PrismSettings.from(
                preferences[KEY_PRISM_APPEARANCE].orEmpty(),
                preferences[KEY_PRISM_PLAYER_LAYOUT].orEmpty(),
                preferences[KEY_PRISM_TRANSLUCENCY].orEmpty()
            ),
            torque = com.luc4n3x.levyra.domain.TorqueSettings.from(preferences[KEY_TORQUE_ACCENT].orEmpty()),
            ivory = com.luc4n3x.levyra.domain.IvorySettings.from(preferences[KEY_IVORY_APPEARANCE].orEmpty()),
            hapticFeedback = preferences[KEY_UI_HAPTIC_FEEDBACK] ?: true,
            immersive = com.luc4n3x.levyra.domain.LevyraImmersiveSettings(
                hideStatusBar = preferences[KEY_UI_IMMERSIVE_HIDE_STATUS] ?: false,
                hideNavigationBar = preferences[KEY_UI_IMMERSIVE_HIDE_NAVIGATION] ?: false,
                fullImmersive = preferences[KEY_UI_IMMERSIVE_FULL] ?: false,
                everywhere = preferences[KEY_UI_IMMERSIVE_EVERYWHERE] ?: false
            ),
            musicVideoPreference = com.luc4n3x.levyra.domain.MusicVideoPlaybackPreference.fromStorage(
                preferences[KEY_UI_MUSIC_VIDEO_PREFERENCE]
            ),
            lastMusicVideoMode = preferences[KEY_UI_LAST_MUSIC_VIDEO_MODE] ?: false,
            playerFocusEnabled = preferences[KEY_UI_PLAYER_FOCUS] ?: false,
            floatingNav = com.luc4n3x.levyra.domain.LevyraFloatingNavSettings(
                enabled = preferences[KEY_UI_FLOATING_NAV_ENABLED] ?: false,
                side = com.luc4n3x.levyra.domain.FloatingNavSide.from(preferences[KEY_UI_FLOATING_NAV_SIDE]),
                anchor = preferences[KEY_UI_FLOATING_NAV_ANCHOR]
                    ?: com.luc4n3x.levyra.domain.LevyraFloatingNavSettings.DEFAULT_ANCHOR,
                hideBottomBar = preferences[KEY_UI_FLOATING_NAV_HIDE_BOTTOM_BAR] ?: false
            ).normalized(),
            playerVisualMode = visualMode,
            playerBackground = background,
            reactiveAuraPreset = ReactiveAuraPreset.from(preferences[KEY_UI_REACTIVE_AURA_PRESET].orEmpty()),
            reactiveAuraIntensity = preferences[KEY_UI_REACTIVE_AURA_INTENSITY]
                ?: LevyraInterfaceSettings.DEFAULT_REACTIVE_AURA_INTENSITY,
            playerVolumeBar = preferences[KEY_UI_PLAYER_VOLUME_BAR] ?: true,
            playerComments = preferences[KEY_UI_PLAYER_COMMENTS] ?: true,
            playerColorMode = PlayerColorMode.from(preferences[KEY_UI_PLAYER_COLOR_MODE].orEmpty()),
            playerColorAccent = preferences[KEY_UI_PLAYER_COLOR_ACCENT] ?: PlayerColorMode.DEFAULT_ACCENT,
            librarySort = librarySort,
            librarySortDirection = LibrarySortDirection.from(
                preferences[KEY_UI_LIBRARY_SORT_DIRECTION].orEmpty(),
                librarySort.defaultDirection
            )
        ).normalized()
    }

    private fun ambientSettingsFrom(preferences: Preferences): LevyraAmbientSettings = LevyraAmbientSettings(
        brightness = preferences[KEY_AMBIENT_BRIGHTNESS] ?: 0.35f,
        autoDim = preferences[KEY_AMBIENT_AUTO_DIM] ?: true,
        autoDimAfterSeconds = preferences[KEY_AMBIENT_AUTO_DIM_SECONDS] ?: 20,
        pixelShift = preferences[KEY_AMBIENT_PIXEL_SHIFT] ?: true,
        proximityBlackout = preferences[KEY_AMBIENT_PROXIMITY_BLACKOUT] ?: false,
        showLyrics = preferences[KEY_AMBIENT_SHOW_LYRICS] ?: true,
        showCanvas = preferences[KEY_AMBIENT_SHOW_CANVAS] ?: true,
        mode = LevyraAmbientMode.from(preferences[KEY_AMBIENT_MODE]),
        showClock = preferences[KEY_AMBIENT_SHOW_CLOCK] ?: true,
        showTitle = preferences[KEY_AMBIENT_SHOW_TITLE] ?: true,
        showProgress = preferences[KEY_AMBIENT_SHOW_PROGRESS] ?: true,
        amoledBlack = preferences[KEY_AMBIENT_AMOLED_BLACK] ?: true
    ).normalized()

    private fun downloadSettingsFrom(preferences: Preferences): LevyraDownloadSettings = LevyraDownloadSettings(
        wifiOnly = preferences[KEY_DOWNLOAD_WIFI_ONLY] ?: false,
        chargingOnly = preferences[KEY_DOWNLOAD_CHARGING_ONLY] ?: false,
        resumable = preferences[KEY_DOWNLOAD_RESUMABLE] ?: true,
        maxConcurrentDownloads = preferences[KEY_DOWNLOAD_CONCURRENCY] ?: 2,
        preset = LevyraDownloadPreset.from(preferences[KEY_DOWNLOAD_PRESET].orEmpty()),
        folderMode = LevyraDownloadFolderMode.from(preferences[KEY_DOWNLOAD_FOLDER_MODE].orEmpty()),
        destination = LevyraDownloadDestination.from(
            preferences[KEY_DOWNLOAD_DESTINATION].orEmpty(),
            preferences[KEY_DOWNLOAD_DESTINATION_TREE_URI].orEmpty()
        ),
        destinationTreeUri = preferences[KEY_DOWNLOAD_DESTINATION_TREE_URI].orEmpty(),
        maxRateKbps = preferences[KEY_DOWNLOAD_MAX_RATE] ?: 0,
        embedMetadata = preferences[KEY_DOWNLOAD_EMBED_METADATA] ?: true,
        embedArtwork = preferences[KEY_DOWNLOAD_EMBED_ARTWORK] ?: true,
        verifyFile = preferences[KEY_DOWNLOAD_VERIFY_FILE] ?: true,
        skipExisting = preferences[KEY_DOWNLOAD_SKIP_EXISTING] ?: true
    ).normalized()

    private fun smartOfflineSettingsFrom(preferences: Preferences): LevyraSmartOfflineSettings =
        LevyraSmartOfflineSettings(
            enabled = preferences[KEY_SMART_OFFLINE_ENABLED] ?: false,
            storageLimitBytes = preferences[KEY_SMART_OFFLINE_STORAGE_LIMIT]
                ?: LevyraSmartOfflineSettings.ONE_GIB,
            wifiOnly = preferences[KEY_SMART_OFFLINE_WIFI_ONLY] ?: true,
            chargingOnly = preferences[KEY_SMART_OFFLINE_CHARGING_ONLY] ?: false,
            preferFavorites = preferences[KEY_SMART_OFFLINE_PREFER_FAVORITES] ?: true,
            excludedArtists = preferences[KEY_SMART_OFFLINE_EXCLUDED_ARTISTS].orEmpty(),
            excludedPlaylists = preferences[KEY_SMART_OFFLINE_EXCLUDED_PLAYLISTS].orEmpty(),
            lastRefreshAt = preferences[KEY_SMART_OFFLINE_LAST_REFRESH_AT] ?: 0L
        ).normalized()

    private fun writeSmartOfflineSettings(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        value: LevyraSmartOfflineSettings
    ) {
        mutable[KEY_SMART_OFFLINE_ENABLED] = value.enabled
        if (!value.enabled) mutable.remove(KEY_SMART_OFFLINE_REMOVED_TRACKS)
        mutable[KEY_SMART_OFFLINE_STORAGE_LIMIT] = value.storageLimitBytes
        mutable[KEY_SMART_OFFLINE_WIFI_ONLY] = value.wifiOnly
        mutable[KEY_SMART_OFFLINE_CHARGING_ONLY] = value.chargingOnly
        mutable[KEY_SMART_OFFLINE_PREFER_FAVORITES] = value.preferFavorites
        mutable[KEY_SMART_OFFLINE_EXCLUDED_ARTISTS] = value.excludedArtists
        mutable[KEY_SMART_OFFLINE_EXCLUDED_PLAYLISTS] = value.excludedPlaylists
        mutable[KEY_SMART_OFFLINE_LAST_REFRESH_AT] = value.lastRefreshAt
    }

    private fun backupSettingsFrom(preferences: Preferences): LevyraBackupSettings = LevyraBackupSettings(
        enabled = preferences[KEY_BACKUP_ENABLED] ?: false,
        frequency = LevyraBackupFrequency.from(preferences[KEY_BACKUP_FREQUENCY].orEmpty()),
        retentionCount = preferences[KEY_BACKUP_RETENTION] ?: 5,
        chargingOnly = preferences[KEY_BACKUP_CHARGING_ONLY] ?: true,
        preUpdate = preferences[KEY_BACKUP_PRE_UPDATE] ?: true
    ).normalized()

    private fun homeSectionsKey(languageCode: String): Preferences.Key<String> = stringPreferencesKey("home_sections_v2_${LevyraMusicRegion.cacheScope(languageCode)}")

    private fun homeAlbumsKey(languageCode: String): Preferences.Key<String> = stringPreferencesKey("home_albums_${LevyraMusicRegion.cacheScope(languageCode)}")

    private fun exploreDiscoveryKey(languageCode: String): Preferences.Key<String> =
        stringPreferencesKey("explore_discovery_v1_${LevyraMusicRegion.cacheScope(languageCode)}")

    private fun chartTracksKey(languageCode: String, regionId: String): Preferences.Key<String> = stringPreferencesKey("chart_tracks_v2_${LevyraLanguageCatalog.normalize(languageCode)}_${regionId.lowercase()}")

    private fun personalOrbitTracksKey(languageCode: String): Preferences.Key<String> = stringPreferencesKey("personal_orbit_tracks_${LevyraLanguageCatalog.normalize(languageCode)}")

    private fun parseTrack(raw: String, warning: String): Track? {
        if (raw.isBlank()) return null
        return runCatching { TrackJson.fromJson(JSONObject(raw)) }
            .onFailure { Timber.w(it, warning) }
            .getOrNull()
    }

    private fun parseTrackList(raw: String): List<Track> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(TrackJson::fromJson) }
        }.onFailure { Timber.w(it, "Recent searches restore failed") }.getOrDefault(emptyList())
    }

    private fun parseHomeSections(raw: String): List<HomeSection> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val section = array.optJSONObject(index) ?: return@mapNotNull null
                val title = section.optString("title").ifBlank { "Per te" }
                val tracks = parseTrackList(section.optJSONArray("tracks")?.toString().orEmpty())
                HomeSection(title, tracks).takeIf { it.tracks.isNotEmpty() }
            }
        }.onFailure { Timber.w(it, "Home sections restore failed") }.getOrDefault(emptyList())
    }

    private fun parseAlbumHits(raw: String): List<AlbumHit> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val title = item.optString("title").trim()
                val artist = item.optString("artist").trim()
                val thumbnailUrl = item.optString("thumbnailUrl").trim()
                if (title.isBlank() || artist.isBlank() || thumbnailUrl.isBlank()) {
                    null
                } else {
                    AlbumHit(
                        title = title,
                        artist = artist,
                        year = item.optString("year").trim(),
                        thumbnailUrl = thumbnailUrl,
                        query = item.optString("query").trim().ifBlank { "$title $artist album" },
                        browseId = item.optString("browseId").trim(),
                        artistBrowseId = item.optString("artistBrowseId").trim(),
                        audioPlaylistId = item.optString("audioPlaylistId").trim(),
                        explicit = item.optBoolean("explicit"),
                        releaseDate = item.optString("releaseDate").trim(),
                        upc = item.optString("upc").trim(),
                        canonicalUrl = item.optString("canonicalUrl").trim(),
                        metadataProvider = item.optString("metadataProvider").trim(),
                        metadataConfidence = item.optInt("metadataConfidence").coerceIn(0, 100)
                    ).takeIf(::isSafeCachedHomeAlbumHit)
                }
            }
        }.onFailure { Timber.w(it, "Home albums restore failed") }.getOrDefault(emptyList())
    }

    private fun normalizeAudioQuality(value: String): String = LevyraAudioQuality.normalize(value)

    private fun audioSettingsFrom(preferences: Preferences): LevyraAudioSettings {
        val customPresets = customPresetsFromJson(preferences[KEY_AUDIO_CUSTOM_PRESETS].orEmpty())
        val activeParametricProfile = parametricProfileFromJsonText(preferences[KEY_AUDIO_PARAMETRIC_ACTIVE].orEmpty())
        val customParametricProfiles = parametricProfilesFromJson(preferences[KEY_AUDIO_PARAMETRIC_PROFILES].orEmpty())
        val storedPresetId = preferences[KEY_AUDIO_EQ_PRESET].orEmpty()
        val customPreset = customPresets.firstOrNull { it.id == storedPresetId }
        val presetId = customPreset?.id ?: LevyraAudioPresets.normalizePreset(storedPresetId)
        val fallbackLevels = customPreset?.levels ?: LevyraAudioPresets.levelsFor(presetId)
        val levels = parseBandLevels(preferences[KEY_AUDIO_EQ_BANDS].orEmpty()).takeIf { it.size == LevyraAudioPresets.bandCount } ?: fallbackLevels
        val legacyReplayGain = preferences[KEY_AUDIO_REPLAY_GAIN] ?: false
        val replayGainMode = ReplayGainMode.fromStorage(preferences[KEY_AUDIO_REPLAY_GAIN_MODE], legacyReplayGain)
        return LevyraAudioSettings(
            equalizerEnabled = preferences[KEY_AUDIO_EQ_ENABLED] ?: false,
            presetId = presetId,
            bandLevels = levels,
            bassBoost = preferences[KEY_AUDIO_BASS_BOOST] ?: (customPreset?.bassBoost ?: LevyraAudioPresets.preset(presetId).bassBoost),
            virtualizer = preferences[KEY_AUDIO_VIRTUALIZER] ?: (customPreset?.virtualizer ?: LevyraAudioPresets.preset(presetId).virtualizer),
            headphoneSpatializationEnabled = preferences[KEY_AUDIO_HEADPHONE_SPATIALIZATION] ?: false,
            preampDb = preferences[KEY_AUDIO_PREAMP_DB] ?: 0f,
            limiterEnabled = preferences[KEY_AUDIO_LIMITER] ?: true,
            crossfadeSeconds = preferences[KEY_AUDIO_CROSSFADE] ?: 0,
            djSoftMode = preferences[KEY_AUDIO_DJ_SOFT] ?: false,
            autoMixEnabled = preferences[KEY_AUDIO_AUTOMIX] ?: false,
            autoMixAutomatic = preferences[KEY_AUDIO_AUTOMIX_AUTOMATIC] ?: true,
            autoMixIntensity = MixIntensity.entries.firstOrNull { it.name == preferences[KEY_AUDIO_AUTOMIX_INTENSITY] } ?: MixIntensity.BALANCED,
            autoMixSmartLoop = preferences[KEY_AUDIO_AUTOMIX_LOOP] ?: true,
            autoMixHarmonic = preferences[KEY_AUDIO_AUTOMIX_HARMONIC] ?: true,
            replayGainEnabled = replayGainMode != ReplayGainMode.OFF,
            replayGainMode = replayGainMode,
            replayGainPreampDb = preferences[KEY_AUDIO_REPLAY_GAIN_PREAMP] ?: 0f,
            replayGainPreventClipping = preferences[KEY_AUDIO_REPLAY_GAIN_PREVENT_CLIPPING] ?: true,
            playbackSpeed = preferences[KEY_AUDIO_SPEED] ?: 1f,
            pitch = preferences[KEY_AUDIO_PITCH] ?: 1f,
            gaplessEnabled = preferences[KEY_AUDIO_GAPLESS] ?: true,
            preloadNextTrack = preferences[KEY_AUDIO_PRELOAD_NEXT] ?: true,
            advancedQueuePrefetchTracks = preferences[KEY_AUDIO_ADVANCED_QUEUE_PREFETCH] ?: ADVANCED_QUEUE_PREFETCH_OFF,
            advancedQueuePrefetchOnMobileData = preferences[KEY_AUDIO_ADVANCED_QUEUE_PREFETCH_MOBILE_DATA] ?: false,
            aaudioOutputEnabled = preferences[KEY_AUDIO_AAUDIO_OUTPUT] ?: false,
            customPresets = customPresets,
            parametricEqualizerEnabled = preferences[KEY_AUDIO_PARAMETRIC_ENABLED] ?: false,
            activeParametricProfile = activeParametricProfile,
            customParametricProfiles = customParametricProfiles,
            orbitLayout = OrbitLayout.decode(preferences[KEY_AUDIO_ORBIT_LAYOUT]),
            enhancedAudioEnabled = preferences[KEY_AUDIO_ENHANCED_AUDIO] ?: true,
            audioOffloadPreference = AudioOffloadPreference.fromStorage(preferences[KEY_AUDIO_OFFLOAD_PREFERENCE]),
            spectrumVisualizerStyle = SpectrumVisualizerStyle.fromStorage(preferences[KEY_AUDIO_SPECTRUM_VISUALIZER]),
            nightListeningEnabled = preferences[KEY_AUDIO_NIGHT_ENABLED] ?: false,
            nightListeningPreset = NightListeningPreset.fromStorage(preferences[KEY_AUDIO_NIGHT_PRESET]),
            nightListeningTrimDb = preferences[KEY_AUDIO_NIGHT_TRIM] ?: 0f,
            smartAudioProfilesEnabled = preferences[KEY_AUDIO_SMART_PROFILES_ENABLED] ?: false,
            smartAudioProfiles = smartAudioProfilesFromJson(preferences[KEY_AUDIO_SMART_PROFILES].orEmpty()),
            smartResumeEnabled = preferences[KEY_AUDIO_SMART_RESUME_ENABLED] ?: false,
            smartResumeProfile = com.luc4n3x.levyra.domain.SmartResumeProfile.fromStorage(preferences[KEY_AUDIO_SMART_RESUME_PROFILE]),
            smartResumeMinPauseSeconds = preferences[KEY_AUDIO_SMART_RESUME_MIN_PAUSE] ?: com.luc4n3x.levyra.domain.SmartResumeCurve.DEFAULT_PAUSE_SECONDS,
            adaptiveListeningEnabled = preferences[KEY_AUDIO_ADAPTIVE_ENABLED] ?: false,
            adaptiveListeningSensitivity = com.luc4n3x.levyra.domain.AdaptiveSensitivity.fromStorage(preferences[KEY_AUDIO_ADAPTIVE_SENSITIVITY]),
            adaptiveListeningMaxBoostDb = preferences[KEY_AUDIO_ADAPTIVE_MAX_BOOST] ?: com.luc4n3x.levyra.domain.AdaptiveListeningLimits.DEFAULT_BOOST_DB,
            playbackBuffer = PlaybackBufferSettings(
                mode = PlaybackBufferMode.fromStorage(preferences[KEY_AUDIO_BUFFER_MODE]),
                minBufferSeconds = preferences[KEY_AUDIO_BUFFER_MIN_SECONDS] ?: PlaybackBufferSettings.BALANCED_MIN_SECONDS,
                maxBufferSeconds = preferences[KEY_AUDIO_BUFFER_MAX_SECONDS] ?: PlaybackBufferSettings.BALANCED_MAX_SECONDS,
                playbackBufferSeconds = preferences[KEY_AUDIO_BUFFER_PLAYBACK_SECONDS] ?: PlaybackBufferSettings.BALANCED_PLAYBACK_SECONDS,
                rebufferSeconds = preferences[KEY_AUDIO_BUFFER_REBUFFER_SECONDS] ?: PlaybackBufferSettings.BALANCED_REBUFFER_SECONDS
            )
        ).normalized()
    }

    private fun parseBandLevels(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }
    }

    val automationSettingsFlow: kotlinx.coroutines.flow.Flow<LevyraAutomationSettings> = store.preferences
        .map { preferences -> automationSettingsFrom(preferences) }
        .distinctUntilChanged()

    val lyricsLatencyProfilesFlow: kotlinx.coroutines.flow.Flow<LyricsLatencyProfiles> = store.preferences
        .map { preferences -> LyricsLatencyProfiles.decode(preferences[KEY_LYRICS_LATENCY_PROFILES].orEmpty()) }
        .distinctUntilChanged()

    suspend fun setLyricsLatencyProfiles(value: LyricsLatencyProfiles) {
        try {
            store.commit { it[KEY_LYRICS_LATENCY_PROFILES] = value.encode() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore lyrics latency profile write failed")
        }
    }

    val playlistTrackSortsFlow: kotlinx.coroutines.flow.Flow<Map<String, String>> = store.preferences
        .map { preferences -> preferences[KEY_PLAYLIST_TRACK_SORTS].orEmpty() }
        .distinctUntilChanged()
        .map(::decodePlaylistTrackSorts)
        .flowOn(Dispatchers.Default)

    suspend fun setPlaylistTrackSort(playlistId: String, sort: String?) {
        try {
            withContext(Dispatchers.Default) {
                store.commit { mutable ->
                    val current = decodePlaylistTrackSorts(mutable[KEY_PLAYLIST_TRACK_SORTS].orEmpty())
                    mutable[KEY_PLAYLIST_TRACK_SORTS] = encodePlaylistTrackSorts(current.withPlaylistTrackSort(playlistId, sort))
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore playlist sort write failed")
        }
    }

    fun videoQualityTarget(): VideoQualityTarget = read { VideoQualityTarget.fromStorage(it[KEY_VIDEO_QUALITY]) }

    val videoQualityTargetFlow: kotlinx.coroutines.flow.Flow<VideoQualityTarget> = store.preferences
        .map { preferences -> VideoQualityTarget.fromStorage(preferences[KEY_VIDEO_QUALITY]) }
        .distinctUntilChanged()

    fun setVideoQualityTarget(target: VideoQualityTarget) {
        write { it[KEY_VIDEO_QUALITY] = target.storageValue }
    }

    val lyricsProviderOrderingFlow: kotlinx.coroutines.flow.Flow<LyricsProviderOrdering> = store.preferences
        .map { preferences -> LyricsProviderOrdering.decode(preferences[KEY_LYRICS_PROVIDER_ORDERING]) }
        .distinctUntilChanged()

    fun lyricsProviderOrdering(): LyricsProviderOrdering =
        read { LyricsProviderOrdering.decode(it[KEY_LYRICS_PROVIDER_ORDERING]) }

    suspend fun setLyricsProviderOrdering(value: LyricsProviderOrdering) {
        try {
            store.commit { it[KEY_LYRICS_PROVIDER_ORDERING] = value.encode() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore lyrics provider ordering write failed")
        }
    }

    val lyricsStudioSettingsFlow: kotlinx.coroutines.flow.Flow<LevyraLyricsStudioSettings> = store.preferences
        .map { preferences -> LevyraLyricsStudioSettings.decode(preferences[KEY_LYRICS_STUDIO_SETTINGS]) }
        .distinctUntilChanged()

    fun lyricsStudioSettings(): LevyraLyricsStudioSettings =
        read { LevyraLyricsStudioSettings.decode(it[KEY_LYRICS_STUDIO_SETTINGS]) }

    suspend fun setLyricsStudioSettings(value: LevyraLyricsStudioSettings): Boolean {
        return try {
            store.commit { it[KEY_LYRICS_STUDIO_SETTINGS] = value.normalized().encode() }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore lyrics studio settings write failed")
            false
        }
    }

    val homeStudioSettingsFlow: kotlinx.coroutines.flow.Flow<LevyraHomeStudioSettings> = store.preferences
        .map { preferences -> LevyraHomeStudioSettings.decode(preferences[KEY_HOME_STUDIO_SETTINGS]) }
        .distinctUntilChanged()

    fun homeCompositionSettings(): com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings =
        read { com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings.decode(it[KEY_HOME_COMPOSITION_SETTINGS]) }

    fun setHomeCompositionSettings(value: com.luc4n3x.levyra.domain.LevyraHomeCompositionSettings) {
        write { it[KEY_HOME_COMPOSITION_SETTINGS] = value.normalized().encode() }
    }

    fun hiddenHomePlaylists(): List<HiddenHomePlaylist> = read { HiddenHomePlaylists.decode(it[KEY_HIDDEN_HOME_PLAYLISTS]) }

    fun setHiddenHomePlaylists(value: List<HiddenHomePlaylist>) {
        write { it[KEY_HIDDEN_HOME_PLAYLISTS] = HiddenHomePlaylists.toJson(value).toString() }
    }

    fun preferredAudioLanguage(): String =
        read { com.luc4n3x.levyra.data.AudioLanguageIntelligence.normalizeLanguage(it[KEY_PREFERRED_AUDIO_LANGUAGE]) }

    fun setPreferredAudioLanguage(value: String) {
        write { it[KEY_PREFERRED_AUDIO_LANGUAGE] = com.luc4n3x.levyra.data.AudioLanguageIntelligence.normalizeLanguage(value) }
    }

    fun homeStudioSettings(): LevyraHomeStudioSettings =
        read { LevyraHomeStudioSettings.decode(it[KEY_HOME_STUDIO_SETTINGS]) }

    suspend fun setHomeStudioSettings(value: LevyraHomeStudioSettings): Boolean {
        return try {
            store.commit { it[KEY_HOME_STUDIO_SETTINGS] = value.normalized().encode() }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore home studio settings write failed")
            false
        }
    }

    val miniPlayerStudioSettingsFlow: kotlinx.coroutines.flow.Flow<LevyraMiniPlayerStudioSettings> = store.preferences
        .map { preferences -> LevyraMiniPlayerStudioSettings.decode(preferences[KEY_MINI_PLAYER_STUDIO_SETTINGS]) }
        .distinctUntilChanged()

    fun miniPlayerStudioSettings(): LevyraMiniPlayerStudioSettings =
        read { LevyraMiniPlayerStudioSettings.decode(it[KEY_MINI_PLAYER_STUDIO_SETTINGS]) }

    suspend fun setMiniPlayerStudioSettings(value: LevyraMiniPlayerStudioSettings): Boolean {
        return try {
            store.commit { it[KEY_MINI_PLAYER_STUDIO_SETTINGS] = value.normalized().encode() }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore mini player studio settings write failed")
            false
        }
    }

    val navigationStudioSettingsFlow: kotlinx.coroutines.flow.Flow<LevyraNavigationStudioSettings> = store.preferences
        .map { preferences -> LevyraNavigationStudioSettings.decode(preferences[KEY_NAVIGATION_STUDIO_SETTINGS]) }
        .distinctUntilChanged()

    fun navigationStudioSettings(): LevyraNavigationStudioSettings =
        read { LevyraNavigationStudioSettings.decode(it[KEY_NAVIGATION_STUDIO_SETTINGS]) }

    suspend fun setNavigationStudioSettings(value: LevyraNavigationStudioSettings): Boolean {
        return try {
            store.commit { it[KEY_NAVIGATION_STUDIO_SETTINGS] = value.normalized().encode() }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore navigation studio settings write failed")
            false
        }
    }

    suspend fun setAutomationSettings(value: LevyraAutomationSettings) {
        val normalized = value.normalized()
        try {
            store.commit { writeAutomationSettings(it, normalized) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore automation write failed")
        }
    }

    private fun writeAutomationSettings(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        value: LevyraAutomationSettings
    ) {
        mutable[KEY_AUTOMATION_BT_RESUME] = value.resumeOnBluetoothReconnect
        mutable[KEY_AUTOMATION_PAUSE_ON_MUTE] = value.pauseOnMute
        mutable[KEY_AUTOMATION_AUTO_DOWNLOAD_FAVORITES] = value.autoDownloadFavorites
        mutable[KEY_AUTOMATION_SKIP_UNRECOVERABLE] = value.skipUnrecoverableErrors
        mutable[KEY_SLEEP_FADE_ENABLED] = value.sleepFadeOutEnabled
        mutable[KEY_SLEEP_FADE_SECONDS] = value.sleepFadeOutSeconds
        mutable[KEY_BEDTIME_ENABLED] = value.bedtime.enabled
        mutable[KEY_BEDTIME_START_MINUTE] = value.bedtime.startMinuteOfDay
        mutable[KEY_BEDTIME_DURATION_MINUTES] = value.bedtime.durationMinutes
        mutable[KEY_BEDTIME_DAYS] = value.bedtime.days.map { it.name }.toSet()
        mutable[KEY_FRESH_DISCOVERY_ENABLED] = value.freshDiscovery.enabled
        mutable[KEY_FRESH_DISCOVERY_WINDOW] = value.freshDiscovery.window.id
        mutable[KEY_FRESH_DISCOVERY_ALLOW_FAVORITES] = value.freshDiscovery.allowFavorites
    }

    private fun automationSettingsFrom(preferences: Preferences): LevyraAutomationSettings {
        val storedDays = preferences[KEY_BEDTIME_DAYS]
        val days = storedDays
            ?.mapNotNull { name -> runCatching { java.time.DayOfWeek.valueOf(name) }.getOrNull() }
            ?.toSet()
            ?: LevyraBedtimeSchedule.DEFAULT_DAYS
        return LevyraAutomationSettings(
            resumeOnBluetoothReconnect = preferences[KEY_AUTOMATION_BT_RESUME] ?: false,
            pauseOnMute = preferences[KEY_AUTOMATION_PAUSE_ON_MUTE] ?: false,
            autoDownloadFavorites = preferences[KEY_AUTOMATION_AUTO_DOWNLOAD_FAVORITES] ?: false,
            skipUnrecoverableErrors = preferences[KEY_AUTOMATION_SKIP_UNRECOVERABLE] ?: false,
            sleepFadeOutEnabled = preferences[KEY_SLEEP_FADE_ENABLED] ?: false,
            sleepFadeOutSeconds = preferences[KEY_SLEEP_FADE_SECONDS]
                ?: LevyraAutomationSettings.DEFAULT_FADE_SECONDS,
            bedtime = LevyraBedtimeSchedule(
                enabled = preferences[KEY_BEDTIME_ENABLED] ?: false,
                startMinuteOfDay = preferences[KEY_BEDTIME_START_MINUTE]
                    ?: LevyraBedtimeSchedule.DEFAULT_START_MINUTE,
                durationMinutes = preferences[KEY_BEDTIME_DURATION_MINUTES]
                    ?: LevyraBedtimeSchedule.DEFAULT_DURATION_MINUTES,
                days = days
            ),
            freshDiscovery = FreshDiscoverySettings(
                enabled = preferences[KEY_FRESH_DISCOVERY_ENABLED] ?: false,
                window = FreshDiscoveryWindow.from(preferences[KEY_FRESH_DISCOVERY_WINDOW]),
                allowFavorites = preferences[KEY_FRESH_DISCOVERY_ALLOW_FAVORITES] ?: true
            )
        ).normalized()
    }

    val motionControlSettingsFlow: kotlinx.coroutines.flow.Flow<MotionControlSettings> = store.preferences
        .map { preferences -> motionControlSettingsFrom(preferences) }
        .distinctUntilChanged()

    val gentleWakeSettingsFlow: kotlinx.coroutines.flow.Flow<GentleWakeSettings> = store.preferences
        .map { preferences -> gentleWakeSettingsFrom(preferences) }
        .distinctUntilChanged()

    val sleepWithMusicSettingsFlow: kotlinx.coroutines.flow.Flow<SleepWithMusicSettings> = store.preferences
        .map { preferences -> sleepWithMusicSettingsFrom(preferences) }
        .distinctUntilChanged()

    val morningResumeSnapshotFlow: kotlinx.coroutines.flow.Flow<MorningResumeSnapshot?> = store.preferences
        .map { preferences -> morningResumeSnapshotFrom(preferences) }
        .distinctUntilChanged()

    fun motionControlSettings(): MotionControlSettings = read(::motionControlSettingsFrom)

    fun gentleWakeSettings(): GentleWakeSettings = read(::gentleWakeSettingsFrom)

    fun sleepWithMusicSettings(): SleepWithMusicSettings = read(::sleepWithMusicSettingsFrom)

    fun morningResumeSnapshot(): MorningResumeSnapshot? = read(::morningResumeSnapshotFrom)

    suspend fun setMotionControlSettings(value: MotionControlSettings) {
        val normalized = value.normalized()
        try {
            store.commit { writeMotionControlSettings(it, normalized) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore motion control write failed")
        }
    }

    suspend fun setGentleWakeSettings(value: GentleWakeSettings) {
        val normalized = value.normalized()
        try {
            store.commit { writeGentleWakeSettings(it, normalized) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore gentle wake write failed")
        }
    }

    suspend fun setSleepWithMusicSettings(value: SleepWithMusicSettings) {
        val normalized = value.normalized()
        try {
            store.commit { writeSleepWithMusicSettings(it, normalized) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore sleep with music write failed")
        }
    }

    suspend fun setMorningResumeSnapshot(value: MorningResumeSnapshot?) {
        try {
            store.commit { writeMorningResumeSnapshot(it, value) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "DataStore morning resume snapshot write failed")
        }
    }

    private fun writeMotionControlSettings(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        value: MotionControlSettings
    ) {
        mutable[KEY_MOTION_CONTROLS_ENABLED] = value.enabled
        mutable[KEY_MOTION_FLIP_PAUSE] = value.flipToPauseEnabled
        mutable[KEY_MOTION_SHAKE_SKIP] = value.shakeToSkipEnabled
        mutable[KEY_MOTION_SHAKE_SENSITIVITY] = value.shakeSensitivity.id
        mutable[KEY_MOTION_SCREEN_OFF] = value.allowScreenOffWhenSupported
        mutable[KEY_MOTION_FLIP_DELAY_MS] = value.flipConfirmationDelayMs
    }

    private fun motionControlSettingsFrom(preferences: Preferences): MotionControlSettings =
        MotionControlSettings(
            enabled = preferences[KEY_MOTION_CONTROLS_ENABLED] ?: false,
            flipToPauseEnabled = preferences[KEY_MOTION_FLIP_PAUSE] ?: true,
            shakeToSkipEnabled = preferences[KEY_MOTION_SHAKE_SKIP] ?: true,
            shakeSensitivity = MotionShakeSensitivity.from(preferences[KEY_MOTION_SHAKE_SENSITIVITY]),
            allowScreenOffWhenSupported = preferences[KEY_MOTION_SCREEN_OFF] ?: false,
            flipConfirmationDelayMs = preferences[KEY_MOTION_FLIP_DELAY_MS]
                ?: MotionControlSettings.DEFAULT_FLIP_CONFIRMATION_DELAY_MS
        ).normalized()

    private fun writeGentleWakeSettings(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        value: GentleWakeSettings
    ) {
        mutable[KEY_GENTLE_WAKE_ENABLED] = value.enabled
        mutable[KEY_GENTLE_WAKE_HOUR] = value.hour
        mutable[KEY_GENTLE_WAKE_MINUTE] = value.minute
        mutable[KEY_GENTLE_WAKE_DAYS] = value.days.map { it.name }.toSet()
        mutable[KEY_GENTLE_WAKE_SOURCE_TYPE] = value.sourceType.id
        mutable[KEY_GENTLE_WAKE_SOURCE_ID] = value.sourceId
        mutable[KEY_GENTLE_WAKE_SOURCE_TITLE] = value.sourceTitle
        mutable[KEY_GENTLE_WAKE_SOURCE_SUBTITLE] = value.sourceSubtitle
        mutable[KEY_GENTLE_WAKE_SOURCE_ARTWORK] = value.sourceArtworkUrl
        mutable[KEY_GENTLE_WAKE_SOURCE_PAYLOAD] = value.sourcePayloadJson
        mutable[KEY_GENTLE_WAKE_CRESCENDO_MINUTES] = value.crescendoMinutes
        mutable[KEY_GENTLE_WAKE_MAX_VOLUME] = value.maxVolumeFraction
        mutable[KEY_GENTLE_WAKE_SNOOZE_MINUTES] = value.snoozeMinutes
        mutable[KEY_GENTLE_WAKE_DISMISSED_DATE] = value.dismissedDateIso
    }

    private fun gentleWakeSettingsFrom(preferences: Preferences): GentleWakeSettings {
        val storedDays = preferences[KEY_GENTLE_WAKE_DAYS]
            ?.mapNotNull { raw -> runCatching { java.time.DayOfWeek.valueOf(raw) }.getOrNull() }
            ?.toSet()
            ?: DEFAULT_GENTLE_WAKE_DAYS
        return GentleWakeSettings(
            enabled = preferences[KEY_GENTLE_WAKE_ENABLED] ?: false,
            hour = preferences[KEY_GENTLE_WAKE_HOUR] ?: 7,
            minute = preferences[KEY_GENTLE_WAKE_MINUTE] ?: 30,
            days = storedDays,
            sourceType = GentleWakeSourceType.from(preferences[KEY_GENTLE_WAKE_SOURCE_TYPE]),
            sourceId = preferences[KEY_GENTLE_WAKE_SOURCE_ID].orEmpty(),
            sourceTitle = preferences[KEY_GENTLE_WAKE_SOURCE_TITLE].orEmpty(),
            sourceSubtitle = preferences[KEY_GENTLE_WAKE_SOURCE_SUBTITLE].orEmpty(),
            sourceArtworkUrl = preferences[KEY_GENTLE_WAKE_SOURCE_ARTWORK].orEmpty(),
            sourcePayloadJson = preferences[KEY_GENTLE_WAKE_SOURCE_PAYLOAD].orEmpty(),
            crescendoMinutes = preferences[KEY_GENTLE_WAKE_CRESCENDO_MINUTES] ?: 3,
            maxVolumeFraction = preferences[KEY_GENTLE_WAKE_MAX_VOLUME] ?: 0.80f,
            snoozeMinutes = preferences[KEY_GENTLE_WAKE_SNOOZE_MINUTES] ?: 5,
            dismissedDateIso = preferences[KEY_GENTLE_WAKE_DISMISSED_DATE].orEmpty()
        ).normalized()
    }

    private fun writeSleepWithMusicSettings(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        value: SleepWithMusicSettings
    ) {
        mutable[KEY_SLEEP_WITH_MUSIC_PREFER_SMART] = value.preferSmartSleepMode
        mutable[KEY_SLEEP_WITH_MUSIC_DURATION] = value.defaultDurationMinutes
        mutable[KEY_SLEEP_WITH_MUSIC_TIMBRE] = value.timbreSofteningEnabled
        mutable[KEY_SLEEP_WITH_MUSIC_MORNING_RESUME] = value.morningResumeEnabled
        mutable[KEY_SLEEP_WITH_MUSIC_MORNING_HOUR] = value.morningPromptHour
        mutable[KEY_SLEEP_WITH_MUSIC_MORNING_MINUTE] = value.morningPromptMinute
        mutable[KEY_SLEEP_WITH_MUSIC_LINK_WAKE] = value.linkMorningPromptToGentleWake
    }

    private fun sleepWithMusicSettingsFrom(preferences: Preferences): SleepWithMusicSettings =
        SleepWithMusicSettings(
            preferSmartSleepMode = preferences[KEY_SLEEP_WITH_MUSIC_PREFER_SMART] ?: false,
            defaultDurationMinutes = preferences[KEY_SLEEP_WITH_MUSIC_DURATION] ?: 15,
            timbreSofteningEnabled = preferences[KEY_SLEEP_WITH_MUSIC_TIMBRE] ?: true,
            morningResumeEnabled = preferences[KEY_SLEEP_WITH_MUSIC_MORNING_RESUME] ?: true,
            morningPromptHour = preferences[KEY_SLEEP_WITH_MUSIC_MORNING_HOUR] ?: 8,
            morningPromptMinute = preferences[KEY_SLEEP_WITH_MUSIC_MORNING_MINUTE] ?: 0,
            linkMorningPromptToGentleWake = preferences[KEY_SLEEP_WITH_MUSIC_LINK_WAKE] ?: true
        ).normalized()

    private fun writeMorningResumeSnapshot(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        value: MorningResumeSnapshot?
    ) {
        if (value == null) {
            mutable.remove(KEY_MORNING_RESUME_SNAPSHOT)
        } else {
            mutable[KEY_MORNING_RESUME_SNAPSHOT] = value.toJson().toString()
        }
    }

    private fun morningResumeSnapshotFrom(preferences: Preferences): MorningResumeSnapshot? {
        val raw = preferences[KEY_MORNING_RESUME_SNAPSHOT].orEmpty()
        if (raw.isBlank()) return null
        return runCatching { MorningResumeSnapshot.fromJson(JSONObject(raw)) }.getOrNull()
    }

    private fun <T> read(selector: (Preferences) -> T): T = selector(store.current())

    private fun write(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit(block)
    }

    private companion object {
        const val JAM_DISPLAY_NAME_MAX_LENGTH = 32
        val KEY_JAM_DISPLAY_NAME = stringPreferencesKey("jam_display_name")
        val KEY_JAM_GUEST_ID = stringPreferencesKey("jam_guest_id")
        val KEY_RELAY_ACTIVATED = booleanPreferencesKey("relay_activated")
        val KEY_RELAY_VISIBLE = booleanPreferencesKey("relay_visible")
        val KEY_RELAY_DEVICE_NAME = stringPreferencesKey("relay_device_name")
        val KEY_ONBOARDED = booleanPreferencesKey("onboarded")
        val KEY_ONBOARDING_DRAFT_STEP = stringPreferencesKey("onboarding_draft_step")
        val KEY_ONBOARDING_DRAFT_LANGUAGE = stringPreferencesKey("onboarding_draft_language")
        val KEY_ONBOARDING_DRAFT_NAME = stringPreferencesKey("onboarding_draft_name")
        val KEY_ONBOARDING_DRAFT_ARTISTS = stringSetPreferencesKey("onboarding_draft_artists")
        val KEY_YOUTUBE_MUSIC_INTRO_SEEN = booleanPreferencesKey("youtube_music_intro_seen")
        val KEY_TERMS_ACCEPTED_VERSION = intPreferencesKey("terms_accepted_version")
        val KEY_SUPPORT_PROMPT_VERSION = intPreferencesKey("support_prompt_version")
        val KEY_SUPPORT_PROMPT_OPENS = intPreferencesKey("support_prompt_opens")
        val KEY_SUPPORT_PROMPT_LAST_OPEN_AT = longPreferencesKey("support_prompt_last_open_at")
        val KEY_SUPPORT_PROMPT_FINISHED = booleanPreferencesKey("support_prompt_finished")
        val KEY_DONATION_PROMPT_VERSION = stringPreferencesKey("donation_prompt_version")
        val KEY_NEW_YEAR_DONATION_SEEN = booleanPreferencesKey("new_year_donation_seen")
        val KEY_TASTES = stringSetPreferencesKey("tastes")
        val KEY_SEARCH_HIDDEN_LISTENS = stringSetPreferencesKey("search_hidden_listens")
        val KEY_LAST_TRACK = stringPreferencesKey("last_track")
        val KEY_LAST_POSITION = longPreferencesKey("last_position")
        val KEY_ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val KEY_MOTION_ARTWORK = booleanPreferencesKey("motion_artwork_enabled")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val KEY_SPONSORBLOCK = booleanPreferencesKey("sponsorblock_enabled")
        val KEY_SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val KEY_PREFER_LOCAL_AUDIO = booleanPreferencesKey("prefer_local_audio")
        val KEY_FLOATING_PLAYER = booleanPreferencesKey("floating_player")
        val KEY_PREFER_ONLINE_AUDIO = booleanPreferencesKey("prefer_online_audio")
        val KEY_HIGHEST_QUALITY_AUDIO = booleanPreferencesKey("highest_quality_audio")
        val KEY_AI_FILTER_SKIP = booleanPreferencesKey("ai_filter_skip")
        val KEY_AI_FILTER_INCLUDE_SUSPECTED = booleanPreferencesKey("ai_filter_include_suspected")
        val KEY_AI_FILTER_ALLOW_MANUAL = booleanPreferencesKey("ai_filter_allow_manual")
        val KEY_LOCAL_MODE = booleanPreferencesKey("local_mode_enabled")
        val KEY_LIVE_RADIO_SONG_ARTWORK = booleanPreferencesKey("live_radio_song_artwork")
        val KEY_AUTOMATION_BT_RESUME = booleanPreferencesKey("automation_bluetooth_resume")
        val KEY_AUTOMATION_PAUSE_ON_MUTE = booleanPreferencesKey("automation_pause_on_mute")
        val KEY_AUTOMATION_AUTO_DOWNLOAD_FAVORITES = booleanPreferencesKey("automation_auto_download_favorites")
        val KEY_AUTOMATION_SKIP_UNRECOVERABLE = booleanPreferencesKey("automation_skip_unrecoverable")
        val KEY_SLEEP_FADE_ENABLED = booleanPreferencesKey("sleep_timer_fade_enabled")
        val KEY_SLEEP_FADE_SECONDS = intPreferencesKey("sleep_timer_fade_seconds")
        val KEY_BEDTIME_ENABLED = booleanPreferencesKey("bedtime_schedule_enabled")
        val KEY_BEDTIME_START_MINUTE = intPreferencesKey("bedtime_start_minute")
        val KEY_BEDTIME_DURATION_MINUTES = intPreferencesKey("bedtime_duration_minutes")
        val KEY_BEDTIME_DAYS = stringSetPreferencesKey("bedtime_days")
        val KEY_FRESH_DISCOVERY_ENABLED = booleanPreferencesKey("fresh_discovery_enabled")
        val KEY_FRESH_DISCOVERY_WINDOW = stringPreferencesKey("fresh_discovery_window")
        val KEY_FRESH_DISCOVERY_ALLOW_FAVORITES = booleanPreferencesKey("fresh_discovery_allow_favorites")
        val KEY_AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val KEY_HIGH_QUALITY_ALTERNATIVE_AUDIO = stringPreferencesKey("high_quality_alternative_audio")
        val KEY_QOBUZ_ENABLED = booleanPreferencesKey("qobuz_enabled")
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_LANGUAGE_CODE = stringPreferencesKey("language_code")
        val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val KEY_HOME_SECTIONS = stringPreferencesKey("home_sections")
        val KEY_CHART_TRACKS = stringPreferencesKey("chart_tracks")
        val KEY_CHART_REGION_ID = stringPreferencesKey("chart_region_id")
        val KEY_MUSIC_REGION_ID = stringPreferencesKey("music_region_id")
        val KEY_PERSONAL_ORBIT_TRACKS = stringPreferencesKey("personal_orbit_tracks")
        val KEY_DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val KEY_AUDIO_NORMALIZATION = booleanPreferencesKey("audio_normalization")
        val KEY_LYRICS_TRANSLATION = booleanPreferencesKey("lyrics_translation_enabled")
        val KEY_LYRICS_LATENCY_PROFILES = stringPreferencesKey("lyrics_latency_profiles")
        val KEY_PLAYLIST_TRACK_SORTS = stringPreferencesKey("playlist_track_sorts")
        val KEY_VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val KEY_LYRICS_PROVIDER_ORDERING = stringPreferencesKey("lyrics_provider_ordering")
        val KEY_LYRICS_STUDIO_SETTINGS = stringPreferencesKey("lyrics_studio_settings")
        val KEY_HOME_STUDIO_SETTINGS = stringPreferencesKey("home_studio_settings")
        val KEY_HOME_COMPOSITION_SETTINGS = stringPreferencesKey("home_composition_settings")
        val KEY_HIDDEN_HOME_PLAYLISTS = stringPreferencesKey("hidden_home_playlists")
        val KEY_PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("audio_language_choice_v2")
        val KEY_MINI_PLAYER_STUDIO_SETTINGS = stringPreferencesKey("mini_player_studio_settings")
        val KEY_NAVIGATION_STUDIO_SETTINGS = stringPreferencesKey("navigation_studio_settings")
        val KEY_CUSTOM_THEMES = stringPreferencesKey("custom_themes")
        val KEY_THEME_PRESET = stringPreferencesKey("theme_preset")
        val KEY_THEME_ACCENT = intPreferencesKey("theme_accent")
        val KEY_AUDIO_EQ_ENABLED = booleanPreferencesKey("audio_equalizer_enabled")
        val KEY_AUDIO_EQ_PRESET = stringPreferencesKey("audio_equalizer_preset")
        val KEY_AUDIO_EQ_BANDS = stringPreferencesKey("audio_equalizer_bands")
        val KEY_AUDIO_BASS_BOOST = intPreferencesKey("audio_bass_boost")
        val KEY_AUDIO_VIRTUALIZER = intPreferencesKey("audio_virtualizer")
        val KEY_AUDIO_HEADPHONE_SPATIALIZATION = booleanPreferencesKey("audio_headphone_spatialization")
        val KEY_AUDIO_PREAMP_DB = floatPreferencesKey("audio_preamp_db")
        val KEY_AUDIO_CUSTOM_PRESETS = stringPreferencesKey("audio_custom_presets")
        val KEY_AUDIO_LIMITER = booleanPreferencesKey("audio_limiter_enabled")
        val KEY_AUDIO_CROSSFADE = intPreferencesKey("audio_crossfade_seconds")
        val KEY_AUDIO_DJ_SOFT = booleanPreferencesKey("audio_dj_soft")
        val KEY_AUDIO_AUTOMIX = booleanPreferencesKey("audio_automix")
        val KEY_AUDIO_AUTOMIX_AUTOMATIC = booleanPreferencesKey("audio_automix_automatic")
        val KEY_AUDIO_AUTOMIX_INTENSITY = stringPreferencesKey("audio_automix_intensity")
        val KEY_AUDIO_AUTOMIX_LOOP = booleanPreferencesKey("audio_automix_smart_loop")
        val KEY_AUDIO_AUTOMIX_HARMONIC = booleanPreferencesKey("audio_automix_harmonic")
        val KEY_AUDIO_REPLAY_GAIN = booleanPreferencesKey("audio_replay_gain")
        val KEY_AUDIO_REPLAY_GAIN_MODE = stringPreferencesKey("audio_replay_gain_mode")
        val KEY_AUDIO_REPLAY_GAIN_PREAMP = floatPreferencesKey("audio_replay_gain_preamp_db")
        val KEY_AUDIO_REPLAY_GAIN_PREVENT_CLIPPING = booleanPreferencesKey("audio_replay_gain_prevent_clipping")
        val KEY_AUDIO_SPEED = floatPreferencesKey("audio_speed")
        val KEY_AUDIO_PITCH = floatPreferencesKey("audio_pitch")
        val KEY_AUDIO_GAPLESS = booleanPreferencesKey("audio_gapless")
        val KEY_AUDIO_PRELOAD_NEXT = booleanPreferencesKey("audio_preload_next_track")
        val KEY_AUDIO_ADVANCED_QUEUE_PREFETCH = intPreferencesKey("audio_advanced_queue_prefetch_tracks")
        val KEY_AUDIO_ADVANCED_QUEUE_PREFETCH_MOBILE_DATA = booleanPreferencesKey("audio_advanced_queue_prefetch_mobile_data")
        val KEY_AUDIO_AAUDIO_OUTPUT = booleanPreferencesKey("audio_aaudio_output")
        val KEY_AUDIO_PARAMETRIC_ENABLED = booleanPreferencesKey("audio_parametric_equalizer_enabled")
        val KEY_AUDIO_PARAMETRIC_ACTIVE = stringPreferencesKey("audio_parametric_active_profile")
        val KEY_AUDIO_PARAMETRIC_PROFILES = stringPreferencesKey("audio_parametric_profiles")
        val KEY_AUDIO_ORBIT_LAYOUT = stringPreferencesKey("audio_orbit_layout")
        val KEY_AUDIO_ENHANCED_AUDIO = booleanPreferencesKey("audio_enhanced_audio_enabled")
        val KEY_AUDIO_OFFLOAD_PREFERENCE = stringPreferencesKey("audio_offload_preference")
        val KEY_AUDIO_SPECTRUM_VISUALIZER = stringPreferencesKey("audio_spectrum_visualizer")
        val KEY_AUDIO_NIGHT_ENABLED = booleanPreferencesKey("audio_night_listening_enabled")
        val KEY_AUDIO_NIGHT_PRESET = stringPreferencesKey("audio_night_listening_preset")
        val KEY_AUDIO_NIGHT_TRIM = floatPreferencesKey("audio_night_listening_trim_db")
        val KEY_AUDIO_SMART_RESUME_ENABLED = booleanPreferencesKey("audio_smart_resume_enabled")
        val KEY_AUDIO_SMART_RESUME_PROFILE = stringPreferencesKey("audio_smart_resume_profile")
        val KEY_AUDIO_SMART_RESUME_MIN_PAUSE = intPreferencesKey("audio_smart_resume_min_pause_seconds")
        val KEY_AUDIO_ADAPTIVE_ENABLED = booleanPreferencesKey("audio_adaptive_listening_enabled")
        val KEY_AUDIO_ADAPTIVE_SENSITIVITY = stringPreferencesKey("audio_adaptive_listening_sensitivity")
        val KEY_AUDIO_ADAPTIVE_MAX_BOOST = floatPreferencesKey("audio_adaptive_listening_max_boost_db")
        val KEY_AUDIO_SMART_PROFILES_ENABLED = booleanPreferencesKey("audio_smart_profiles_enabled")
        val KEY_AUDIO_SMART_PROFILES = stringPreferencesKey("audio_smart_profiles")
        val KEY_AUDIO_BUFFER_MODE = stringPreferencesKey("audio_playback_buffer_mode")
        val KEY_AUDIO_BUFFER_MIN_SECONDS = floatPreferencesKey("audio_playback_buffer_min_seconds")
        val KEY_AUDIO_BUFFER_MAX_SECONDS = floatPreferencesKey("audio_playback_buffer_max_seconds")
        val KEY_AUDIO_BUFFER_PLAYBACK_SECONDS = floatPreferencesKey("audio_playback_buffer_start_seconds")
        val KEY_AUDIO_BUFFER_REBUFFER_SECONDS = floatPreferencesKey("audio_playback_buffer_rebuffer_seconds")
        val KEY_LISTENING_PULSE_LAST_PRUNE = longPreferencesKey("listening_pulse_last_prune")
        val KEY_LISTENING_LIFETIME_BACKFILL = intPreferencesKey("listening_lifetime_backfill")
        val KEY_UI_COMPACT_HOME = booleanPreferencesKey("ui_compact_home")
        val KEY_UI_PERSONAL_ORBIT = booleanPreferencesKey("ui_show_personal_orbit")
        val KEY_UI_RESONANCE = booleanPreferencesKey("ui_show_resonance")
        val KEY_UI_NEW_RELEASES = booleanPreferencesKey("ui_show_new_releases")
        val KEY_RELEASE_NOTIFICATIONS = booleanPreferencesKey("release_notifications_enabled")
        val KEY_UI_ALBUMS = booleanPreferencesKey("ui_show_albums")
        val KEY_UI_ARTISTS = booleanPreferencesKey("ui_show_artists")
        val KEY_UI_CHARTS = booleanPreferencesKey("ui_show_charts")
        val KEY_UI_FONT_PRESET = stringPreferencesKey("ui_font_preset")
        val KEY_UI_PLAYER_GESTURES = booleanPreferencesKey("ui_player_gestures")
        val KEY_UI_SWIPE_TRACK_CHANGE = booleanPreferencesKey("ui_swipe_track_change")
        val KEY_UI_DOCK_SCROLL_EFFECT = stringPreferencesKey("ui_dock_scroll_effect")
        val KEY_UI_DOUBLE_TAP_ACTION = stringPreferencesKey("ui_double_tap_action")
        val KEY_UI_PURE_BLACK = booleanPreferencesKey("ui_pure_black")
        val KEY_UI_STARTUP_ANIMATION = booleanPreferencesKey("ui_startup_animation")
        val KEY_UI_LIST_ENTRANCE = stringPreferencesKey("ui_list_entrance")
        val KEY_UI_LIST_ENTRANCE_ONLY_FIRST = booleanPreferencesKey("ui_list_entrance_only_first")
        val KEY_UI_TV_MODE = stringPreferencesKey("ui_tv_mode")
        val KEY_UI_SKIN = stringPreferencesKey("ui_skin")
        val KEY_PRISM_APPEARANCE = stringPreferencesKey("prism_appearance")
        val KEY_PRISM_PLAYER_LAYOUT = stringPreferencesKey("prism_player_layout")
        val KEY_PRISM_TRANSLUCENCY = stringPreferencesKey("prism_translucency")
        val KEY_TORQUE_ACCENT = stringPreferencesKey("torque_accent")
        val KEY_IVORY_APPEARANCE = stringPreferencesKey("ivory_appearance")
        val KEY_UI_HAPTIC_FEEDBACK = booleanPreferencesKey("ui_haptic_feedback")
        val KEY_UI_IMMERSIVE_HIDE_STATUS = booleanPreferencesKey("ui_immersive_hide_status")
        val KEY_UI_IMMERSIVE_HIDE_NAVIGATION = booleanPreferencesKey("ui_immersive_hide_navigation")
        val KEY_UI_IMMERSIVE_FULL = booleanPreferencesKey("ui_immersive_full")
        val KEY_UI_IMMERSIVE_EVERYWHERE = booleanPreferencesKey("ui_immersive_everywhere")
        val KEY_UI_FLOATING_NAV_ENABLED = booleanPreferencesKey("ui_floating_nav_enabled")
        val KEY_UI_FLOATING_NAV_SIDE = stringPreferencesKey("ui_floating_nav_side")
        val KEY_UI_FLOATING_NAV_ANCHOR = floatPreferencesKey("ui_floating_nav_anchor")
        val KEY_UI_FLOATING_NAV_HIDE_BOTTOM_BAR = booleanPreferencesKey("ui_floating_nav_hide_bottom_bar")
        val KEY_UI_MUSIC_VIDEO_PREFERENCE = stringPreferencesKey("ui_music_video_preference")
        val KEY_UI_LAST_MUSIC_VIDEO_MODE = booleanPreferencesKey("ui_last_music_video_mode")
        val KEY_UI_PLAYER_FOCUS = booleanPreferencesKey("ui_player_focus")
        val KEY_UI_DOUBLE_TAP_SECONDS = intPreferencesKey("ui_double_tap_seconds")
        val KEY_UI_LONG_PRESS_ACTION = stringPreferencesKey("ui_long_press_action")
        val KEY_UI_LONG_PRESS_SPEED = floatPreferencesKey("ui_long_press_speed")
        val KEY_UI_ANIMATION_SPEED = floatPreferencesKey("ui_animation_speed")
        val KEY_UI_VERTICAL_SWIPE_ACTION = stringPreferencesKey("ui_vertical_swipe_action")
        val KEY_UI_CANVAS_QUALITY = stringPreferencesKey("ui_canvas_quality")
        val KEY_UI_CANVAS_SOURCE = stringPreferencesKey("ui_canvas_source")
        val KEY_UI_VISUAL_PERFORMANCE = stringPreferencesKey("ui_visual_performance")
        val KEY_UI_ARTWORK_CROP = stringPreferencesKey("ui_artwork_crop")
        val KEY_UI_LIQUID_GLASS = booleanPreferencesKey("ui_liquid_glass")
        val KEY_UI_GLASS_BLUR = intPreferencesKey("ui_glass_blur")
        val KEY_UI_GLASS_TRANSPARENCY = intPreferencesKey("ui_glass_transparency")
        val KEY_UI_GLASS_TINT = intPreferencesKey("ui_glass_tint")
        val KEY_UI_GLASS_LOOK = intPreferencesKey("ui_glass_look")
        val KEY_UI_GLASS_REFRACTION = booleanPreferencesKey("ui_glass_refraction")
        val KEY_UI_MOTION_ARTWORK_WIFI_ONLY = booleanPreferencesKey("ui_motion_artwork_wifi_only")
        val KEY_UI_ENHANCE_VIDEO_METADATA = booleanPreferencesKey("ui_enhance_video_metadata")
        val KEY_UI_KEEP_SCREEN_ON_WHILE_PLAYING = booleanPreferencesKey("ui_keep_screen_on_while_playing")
        val KEY_UI_PLAYER_VISUAL_MODE = stringPreferencesKey("ui_player_visual_mode")
        val KEY_UI_PLAYER_BACKGROUND = stringPreferencesKey("ui_player_background")
        val KEY_UI_REACTIVE_AURA_PRESET = stringPreferencesKey("ui_reactive_aura_preset")
        val KEY_UI_REACTIVE_AURA_INTENSITY = intPreferencesKey("ui_reactive_aura_intensity")
        val KEY_UI_PLAYER_VOLUME_BAR = booleanPreferencesKey("ui_player_volume_bar")
        val KEY_UI_PLAYER_COMMENTS = booleanPreferencesKey("ui_player_comments")
        val KEY_UI_PLAYER_COLOR_MODE = stringPreferencesKey("ui_player_color_mode")
        val KEY_UI_PLAYER_COLOR_ACCENT = intPreferencesKey("ui_player_color_accent")
        val KEY_UI_LIBRARY_SORT = stringPreferencesKey("ui_library_sort")
        val KEY_UI_LIBRARY_SORT_DIRECTION = stringPreferencesKey("ui_library_sort_direction")
        val KEY_AMBIENT_BRIGHTNESS = floatPreferencesKey("ambient_brightness")
        val KEY_AMBIENT_AUTO_DIM = booleanPreferencesKey("ambient_auto_dim")
        val KEY_AMBIENT_AUTO_DIM_SECONDS = intPreferencesKey("ambient_auto_dim_seconds")
        val KEY_AMBIENT_PIXEL_SHIFT = booleanPreferencesKey("ambient_pixel_shift")
        val KEY_AMBIENT_PROXIMITY_BLACKOUT = booleanPreferencesKey("ambient_proximity_blackout")
        val KEY_AMBIENT_SHOW_LYRICS = booleanPreferencesKey("ambient_show_lyrics")
        val KEY_AMBIENT_SHOW_CANVAS = booleanPreferencesKey("ambient_show_canvas")
        val KEY_AMBIENT_MODE = stringPreferencesKey("ambient_mode")
        val KEY_AMBIENT_SHOW_CLOCK = booleanPreferencesKey("ambient_show_clock")
        val KEY_AMBIENT_SHOW_TITLE = booleanPreferencesKey("ambient_show_title")
        val KEY_AMBIENT_SHOW_PROGRESS = booleanPreferencesKey("ambient_show_progress")
        val KEY_AMBIENT_AMOLED_BLACK = booleanPreferencesKey("ambient_amoled_black")
        val KEY_DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val KEY_DOWNLOAD_CHARGING_ONLY = booleanPreferencesKey("download_charging_only")
        val KEY_DOWNLOAD_RESUMABLE = booleanPreferencesKey("download_resumable")
        val KEY_DOWNLOAD_CONCURRENCY = intPreferencesKey("download_concurrency")
        val KEY_DOWNLOAD_PRESET = stringPreferencesKey("download_preset")
        val KEY_DOWNLOAD_FOLDER_MODE = stringPreferencesKey("download_folder_mode")
        val KEY_DOWNLOAD_DESTINATION = stringPreferencesKey("download_destination")
        val KEY_DOWNLOAD_DESTINATION_TREE_URI = stringPreferencesKey("download_destination_tree_uri")
        val KEY_DOWNLOAD_MAX_RATE = intPreferencesKey("download_max_rate_kbps")
        val KEY_DOWNLOAD_EMBED_METADATA = booleanPreferencesKey("download_embed_metadata")
        val KEY_DOWNLOAD_EMBED_ARTWORK = booleanPreferencesKey("download_embed_artwork")
        val KEY_DOWNLOAD_VERIFY_FILE = booleanPreferencesKey("download_verify_file")
        val KEY_DOWNLOAD_SKIP_EXISTING = booleanPreferencesKey("download_skip_existing")
        val KEY_SMART_OFFLINE_ENABLED = booleanPreferencesKey("smart_offline_enabled")
        val KEY_SMART_OFFLINE_STORAGE_LIMIT = longPreferencesKey("smart_offline_storage_limit_bytes")
        val KEY_SMART_OFFLINE_WIFI_ONLY = booleanPreferencesKey("smart_offline_wifi_only")
        val KEY_SMART_OFFLINE_CHARGING_ONLY = booleanPreferencesKey("smart_offline_charging_only")
        val KEY_SMART_OFFLINE_PREFER_FAVORITES = booleanPreferencesKey("smart_offline_prefer_favorites")
        val KEY_SMART_OFFLINE_EXCLUDED_ARTISTS = stringSetPreferencesKey("smart_offline_excluded_artists")
        val KEY_SMART_OFFLINE_EXCLUDED_PLAYLISTS = stringSetPreferencesKey("smart_offline_excluded_playlists")
        val KEY_SMART_OFFLINE_LAST_REFRESH_AT = longPreferencesKey("smart_offline_last_refresh_at")
        val KEY_SMART_OFFLINE_REMOVED_TRACKS = stringSetPreferencesKey("smart_offline_removed_tracks")
        val KEY_BACKUP_ENABLED = booleanPreferencesKey("automatic_backup_enabled")
        val KEY_BACKUP_FREQUENCY = stringPreferencesKey("automatic_backup_frequency")
        val KEY_BACKUP_RETENTION = intPreferencesKey("automatic_backup_retention")
        val KEY_BACKUP_CHARGING_ONLY = booleanPreferencesKey("automatic_backup_charging_only")
        val KEY_BACKUP_PRE_UPDATE = booleanPreferencesKey("automatic_backup_pre_update")
        val KEY_VAULT_LAST_BACKUP = longPreferencesKey("vault_last_backup_at")
        val KEY_VAULT_BACKUP_TREE_URI = stringPreferencesKey("vault_backup_tree_uri")
        val KEY_VAULT_SYNC_FILE_URI = stringPreferencesKey("vault_sync_file_uri")
        val KEY_VAULT_SYNC_FILE_WRITES_ENABLED = booleanPreferencesKey("vault_sync_file_writes_enabled")
        val KEY_VAULT_SYNC_FILE_LAST_WRITE = longPreferencesKey("vault_sync_file_last_write_at")
        val KEY_MOTION_CONTROLS_ENABLED = booleanPreferencesKey("motion_controls_enabled")
        val KEY_MOTION_FLIP_PAUSE = booleanPreferencesKey("motion_flip_to_pause")
        val KEY_MOTION_SHAKE_SKIP = booleanPreferencesKey("motion_shake_to_skip")
        val KEY_MOTION_SHAKE_SENSITIVITY = stringPreferencesKey("motion_shake_sensitivity")
        val KEY_MOTION_SCREEN_OFF = booleanPreferencesKey("motion_allow_screen_off")
        val KEY_MOTION_FLIP_DELAY_MS = longPreferencesKey("motion_flip_delay_ms")
        val KEY_GENTLE_WAKE_ENABLED = booleanPreferencesKey("gentle_wake_enabled")
        val KEY_GENTLE_WAKE_HOUR = intPreferencesKey("gentle_wake_hour")
        val KEY_GENTLE_WAKE_MINUTE = intPreferencesKey("gentle_wake_minute")
        val KEY_GENTLE_WAKE_DAYS = stringSetPreferencesKey("gentle_wake_days")
        val KEY_GENTLE_WAKE_SOURCE_TYPE = stringPreferencesKey("gentle_wake_source_type")
        val KEY_GENTLE_WAKE_SOURCE_ID = stringPreferencesKey("gentle_wake_source_id")
        val KEY_GENTLE_WAKE_SOURCE_TITLE = stringPreferencesKey("gentle_wake_source_title")
        val KEY_GENTLE_WAKE_SOURCE_SUBTITLE = stringPreferencesKey("gentle_wake_source_subtitle")
        val KEY_GENTLE_WAKE_SOURCE_ARTWORK = stringPreferencesKey("gentle_wake_source_artwork")
        val KEY_GENTLE_WAKE_SOURCE_PAYLOAD = stringPreferencesKey("gentle_wake_source_payload")
        val KEY_GENTLE_WAKE_CRESCENDO_MINUTES = intPreferencesKey("gentle_wake_crescendo_minutes")
        val KEY_GENTLE_WAKE_MAX_VOLUME = floatPreferencesKey("gentle_wake_max_volume")
        val KEY_GENTLE_WAKE_SNOOZE_MINUTES = intPreferencesKey("gentle_wake_snooze_minutes")
        val KEY_GENTLE_WAKE_DISMISSED_DATE = stringPreferencesKey("gentle_wake_dismissed_date")
        val KEY_SLEEP_WITH_MUSIC_PREFER_SMART = booleanPreferencesKey("sleep_with_music_prefer_smart")
        val KEY_SLEEP_WITH_MUSIC_DURATION = intPreferencesKey("sleep_with_music_duration_minutes")
        val KEY_SLEEP_WITH_MUSIC_TIMBRE = booleanPreferencesKey("sleep_with_music_timbre_softening")
        val KEY_SLEEP_WITH_MUSIC_MORNING_RESUME = booleanPreferencesKey("sleep_with_music_morning_resume")
        val KEY_SLEEP_WITH_MUSIC_MORNING_HOUR = intPreferencesKey("sleep_with_music_morning_hour")
        val KEY_SLEEP_WITH_MUSIC_MORNING_MINUTE = intPreferencesKey("sleep_with_music_morning_minute")
        val KEY_SLEEP_WITH_MUSIC_LINK_WAKE = booleanPreferencesKey("sleep_with_music_link_gentle_wake")
        val KEY_MORNING_RESUME_SNAPSHOT = stringPreferencesKey("morning_resume_snapshot_json")
    }
}

internal fun customPresetToJson(preset: LevyraAudioPreset): JSONObject = JSONObject()
    .put("id", preset.id)
    .put("label", preset.fallbackLabel)
    .put("levels", JSONArray(preset.levels))
    .put("bassBoost", preset.bassBoost)
    .put("virtualizer", preset.virtualizer)
    .put("preampDb", preset.preampDb.toDouble())

internal fun customPresetsToJson(presets: List<LevyraAudioPreset>): String =
    JSONArray().apply { presets.forEach { put(customPresetToJson(it)) } }.toString()

internal fun customPresetFromJson(json: JSONObject): LevyraAudioPreset? {
    val id = json.optString("id").trim()
    if (!id.startsWith(LevyraAudioPresets.CUSTOM_PRESET_PREFIX)) return null
    val levelsArray = json.optJSONArray("levels") ?: return null
    val levels = buildList {
        for (index in 0 until levelsArray.length()) add(levelsArray.optInt(index))
    }
    if (levels.size != LevyraAudioPresets.bandCount) return null
    return LevyraAudioPreset(
        id = id,
        fallbackLabel = json.optString("label").ifBlank { "Custom" },
        levels = levels,
        bassBoost = json.optInt("bassBoost"),
        virtualizer = json.optInt("virtualizer"),
        preampDb = json.optDouble("preampDb", 0.0).toFloat()
    )
}

internal fun customPresetsFromJson(value: String): List<LevyraAudioPreset> = runCatching {
    val array = JSONArray(value)
    buildList {
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.let(::customPresetFromJson)?.let(::add)
        }
    }
}.getOrDefault(emptyList())

internal fun parametricBandToJson(band: ParametricEqBand): JSONObject = JSONObject()
    .put("frequencyHz", band.frequencyHz.toDouble())
    .put("gainDb", band.gainDb.toDouble())
    .put("q", band.q.toDouble())
    .put("filterType", band.filterType.autoEqCode)
    .put("enabled", band.enabled)

internal fun parametricBandFromJson(json: JSONObject): ParametricEqBand? {
    val filterType = ParametricFilterType.fromAutoEqCode(json.optString("filterType")) ?: return null
    return ParametricEqBand(
        frequencyHz = json.optDouble("frequencyHz", Double.NaN).toFloat(),
        gainDb = json.optDouble("gainDb", Double.NaN).toFloat(),
        q = json.optDouble("q", Double.NaN).toFloat(),
        filterType = filterType,
        enabled = json.optBoolean("enabled", true)
    ).normalized()
}

internal fun parametricProfileToJson(profile: ParametricEqProfile): JSONObject = JSONObject()
    .put("id", profile.id)
    .put("name", profile.name)
    .put("preampDb", profile.preampDb.toDouble())
    .put("bands", JSONArray().apply { profile.bands.forEach { put(parametricBandToJson(it)) } })
    .apply { profile.orbitLayout?.let { put("orbitLayout", it.encoded()) } }

internal fun parametricProfileFromJson(json: JSONObject): ParametricEqProfile? {
    val bandsArray = json.optJSONArray("bands") ?: return null
    val bands = ArrayList<ParametricEqBand>(bandsArray.length())
    for (index in 0 until bandsArray.length()) {
        val band = bandsArray.optJSONObject(index)?.let(::parametricBandFromJson) ?: return null
        bands += band
    }
    return ParametricEqProfile(
        id = json.optString("id"),
        name = json.optString("name"),
        preampDb = json.optDouble("preampDb", Double.NaN).toFloat(),
        bands = bands,
        orbitLayout = OrbitLayout.decode(json.optString("orbitLayout"))
    ).normalized()
}

internal fun parametricProfileFromJsonText(value: String): ParametricEqProfile? = runCatching {
    if (value.isBlank()) null else parametricProfileFromJson(JSONObject(value))
}.getOrNull()

internal fun parametricProfilesToJson(profiles: List<ParametricEqProfile>): String =
    JSONArray().apply { profiles.forEach { put(parametricProfileToJson(it)) } }.toString()

internal fun parametricProfilesFromJson(value: String): List<ParametricEqProfile> = runCatching {
    val array = JSONArray(value)
    buildList {
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.let(::parametricProfileFromJson)?.let(::add)
        }
    }
}.getOrDefault(emptyList())
