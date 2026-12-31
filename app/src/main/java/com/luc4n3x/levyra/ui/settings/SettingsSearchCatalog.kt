package com.luc4n3x.levyra.ui.settings

import com.luc4n3x.levyra.feature.settings.SettingsSearchEntry
import com.luc4n3x.levyra.ui.i18n.volumeNormalizationSubtitle
import com.luc4n3x.levyra.ui.i18n.volumeNormalizationTitle
import com.luc4n3x.levyra.ui.i18n.IconStudioText
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.SettingsHubText
import com.luc4n3x.levyra.ui.i18n.VisualCraftText
import com.luc4n3x.levyra.ui.i18n.settingsHubCopy
import com.luc4n3x.levyra.ui.i18n.advancedPrefetchCopy
import com.luc4n3x.levyra.ui.i18n.aiMusicFilterCopy
import com.luc4n3x.levyra.ui.i18n.advancedPrefetchMobileDataCopy
import com.luc4n3x.levyra.ui.i18n.automationCopy
import com.luc4n3x.levyra.ui.i18n.deviceIntegrationCopy
import com.luc4n3x.levyra.ui.i18n.iconStudioCopy
import com.luc4n3x.levyra.ui.i18n.dockMorph
import com.luc4n3x.levyra.ui.i18n.floatingNav
import com.luc4n3x.levyra.ui.i18n.floatingPlayerCopy
import com.luc4n3x.levyra.ui.i18n.musicRegionCopy
import com.luc4n3x.levyra.ui.i18n.parametricEqCopy
import com.luc4n3x.levyra.ui.i18n.playerCommentsSubtitle
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.i18n.preferLocalAudioCopy
import com.luc4n3x.levyra.ui.i18n.smartOfflineCopy
import com.luc4n3x.levyra.ui.i18n.smartListeningCopy
import com.luc4n3x.levyra.ui.i18n.visualCraftCopy
import com.luc4n3x.levyra.ui.preloadNextTrack
import com.luc4n3x.levyra.ui.preloadNextTrackSubtitle
import java.util.Locale

internal const val SETTINGS_CATEGORY_AUDIO = "audio"

internal val DOWNLOADS_ADVANCED_SEARCH_IDS = setOf(
    "downloads.speed_limit",
    "downloads.simultaneous",
    "downloads.auto_resume",
    "downloads.embed_metadata",
    "downloads.embed_artwork",
    "downloads.verify",
    "downloads.skip_duplicates"
)

private class SettingsSearchCategory(val id: String, val label: String)

private class SettingsSearchCategories(strings: LevyraStrings, locale: Locale) {
    val design = SettingsSearchCategory("design", settingsCategoryTitle(strings.design, locale))
    val home = SettingsSearchCategory("home", settingsCategoryTitle(strings.homeInterfaceSection, locale))
    val player = SettingsSearchCategory("player", settingsCategoryTitle(strings.player, locale))
    val audio = SettingsSearchCategory(SETTINGS_CATEGORY_AUDIO, strings.audioEngine)
    val downloads = SettingsSearchCategory("downloads", settingsCategoryTitle(strings.downloads, locale))
    val lyrics = SettingsSearchCategory("lyrics", settingsCategoryTitle(strings.lyricsAnalysisSection, locale))
    val backup = SettingsSearchCategory("backup", strings.vaultTitle)
    val system = SettingsSearchCategory("system", settingsCategoryTitle(strings.preferences, locale))
    val app = SettingsSearchCategory("app", settingsCategoryTitle(strings.app, locale))
    val youtubeMusic = SettingsSearchCategory("youtube_music", "YouTube Music")
    val integrations = SettingsSearchCategory("integrations", settingsCategoryTitle(strings.integrations, locale))
    val network = SettingsSearchCategory("network", settingsCategoryTitle(strings.networkTitle, locale))
    val ambient = SettingsSearchCategory("ambient", settingsCategoryTitle(strings.ambientSettingsTitle, locale))
    val content = SettingsSearchCategory("content", strings.settingsHubCopy[SettingsHubText.Content])
    val smartListening = SettingsSearchCategory("smart_listening", strings.smartListeningCopy().hubTitle)
}

internal fun settingsCategoryTitle(value: String, locale: Locale): String =
    value.trim().lowercase(locale).replaceFirstChar { character ->
        if (character.isLowerCase()) character.titlecase(locale) else character.toString()
    }

internal fun settingsSearchEntries(
    strings: LevyraStrings,
    locale: Locale,
    updatesAvailable: Boolean,
    aaudioOutputAvailable: Boolean,
    floatingPlayerAvailable: Boolean
): List<SettingsSearchEntry> {
    val categories = SettingsSearchCategories(strings, locale)
    return buildList {
        appearanceEntries(strings, categories)
        playerEntries(strings, categories, floatingPlayerAvailable)
        audioEntries(strings, categories, aaudioOutputAvailable)
        libraryEntries(strings, categories)
        systemEntries(strings, categories, updatesAvailable)
    }
}

private fun MutableList<SettingsSearchEntry>.entry(
    id: String,
    title: String,
    description: String,
    keywords: String,
    category: SettingsSearchCategory
) {
    add(SettingsSearchEntry(id, title, description, keywords, category.id, category.label))
}

private fun MutableList<SettingsSearchEntry>.appearanceEntries(strings: LevyraStrings, categories: SettingsSearchCategories) {
    entry("design.theme_studio", strings.themeStudio, strings.themeStudioSubtitle, "${strings.theme} ${strings.themeAccent} theme color palette accent", categories.design)
    entry("design.icon_studio", strings.iconStudioCopy[IconStudioText.Title], strings.iconStudioCopy[IconStudioText.Intro], "icon app icon launcher home screen minimal", categories.design)
    entry("design.app_font", strings.appFont, strings.appFontSubtitle, "font typography text", categories.design)
    entry("design.animations", strings.animations, strings.animationsSubtitle, "animation motion", categories.design)
    entry("design.animation_speed", strings.visualCraftCopy[VisualCraftText.AnimationSpeed], strings.visualCraftCopy[VisualCraftText.AnimationSpeedSubtitle], "animation speed motion fast slow transitions", categories.design)
    entry("design.startup_animation", strings.visualCraftCopy[VisualCraftText.StartupAnimation], strings.visualCraftCopy[VisualCraftText.StartupAnimationSubtitle], "startup splash launch logo intro", categories.design)
    entry("design.visual_performance", strings.visualPerformance, strings.visualPerformanceFullSubtitle, "${strings.visualPerformanceAuto} ${strings.visualPerformanceSmooth} performance fps", categories.design)
    entry("design.liquid_glass", strings.liquidGlass, strings.liquidGlassSubtitle, "glass blur transparency", categories.design)
    entry("design.dock_morph", strings.dockMorph().title, strings.dockMorph().subtitle, "dock mini player navigation bar compact scroll merge", categories.design)
    entry("design.floating_nav", strings.floatingNav().title, strings.floatingNav().subtitle, "sidebar floating navigation side edge left right drag rail hide bottom bar", categories.design)
    entry("design.motion_artwork", strings.motionArtwork, strings.motionArtworkSubtitle, "canvas animated artwork video cover", categories.design)
    entry("design.canvas_quality", strings.canvasQuality, strings.canvasQualitySubtitle, "canvas video quality resolution", categories.design)
    entry("design.canvas_source", strings.canvasSource, strings.canvasSourceSubtitle, "canvas provider source", categories.design)
    entry("design.canvas_wifi_only", strings.motionArtworkWifiOnly, strings.motionArtworkWifiOnlySubtitle, "canvas wifi data", categories.design)
    entry("design.dynamic_color", strings.dynamicColor, strings.dynamicColorSubtitle, "material you color wallpaper", categories.design)
    entry("home.compact", strings.compactHome, strings.compactHomeSubtitle, "home layout", categories.home)
    entry("home.your_orbit", strings.yourOrbitSetting, strings.showPersonalListening, "personal orbit listening", categories.home)
    entry("home.voices", strings.voicesSetting, strings.voicesSettingSubtitle, "voices", categories.home)
    entry("home.new_releases", strings.newReleasesSetting, strings.showRecentReleases, "releases", categories.home)
    entry("home.release_radar", strings.releaseRadar, strings.followedArtistsSubtitle, "releases radar notifications artists", categories.home)
    entry("home.albums_for_you", strings.albumsForYouSetting, strings.showRecommendedAlbums, "albums recommendations", categories.home)
    entry("home.trending_artists", strings.trendingArtists, strings.showDiscoveredArtists, "artists trending", categories.home)
    entry("design.pure_black", strings.pureBlack, strings.pureBlackSubtitle, "amoled oled black dark", categories.design)
    entry("home.top_charts", strings.top50Charts, strings.showChartsCountry, "charts top 50", categories.home)
}

private fun MutableList<SettingsSearchEntry>.playerEntries(
    strings: LevyraStrings,
    categories: SettingsSearchCategories,
    floatingPlayerAvailable: Boolean
) {
    val automation = strings.automationCopy()
    entry("player.video_quality", strings.videoQuality, strings.videoQualitySubtitle, "video quality resolution 1080p 720p", categories.player)
    entry("player.music_video_preference", strings.musicVideoPreference, strings.musicVideoPreferenceSubtitle, "music video audio song mode remember", categories.player)
    entry("player.immersive_status_bar", strings.immersiveHideStatusBar, strings.immersiveHideStatusBarSubtitle, "immersive fullscreen status bar", categories.player)
    entry("player.immersive_navigation_bar", strings.immersiveHideNavigationBar, strings.immersiveHideNavigationBarSubtitle, "immersive fullscreen navigation bar gestures", categories.player)
    entry("player.immersive_full", strings.immersiveFull, strings.immersiveFullSubtitle, "immersive fullscreen system bars", categories.player)
    entry("player.immersive_everywhere", strings.immersiveEverywhere, strings.immersiveEverywhereSubtitle, "immersive fullscreen whole app", categories.player)
    entry("player.visual_mode", strings.playerVisualMode, strings.playerVisualModeSubtitle, "canvas artwork immersive", categories.player)
    entry("player.background", strings.playerBackground, strings.playerBackgroundSubtitle, "background blur", categories.player)
    entry("player.haptics", strings.hapticFeedback, strings.hapticFeedbackSubtitle, "haptic vibration", categories.player)
    entry("player.gestures", strings.advancedGestures, strings.advancedGesturesSubtitle, "gestures swipe tap", categories.player)
    entry("player.gesture_horizontal", strings.playerGestureHorizontalSwipe, strings.playerGestureHorizontalSwipeSubtitle, "gestures swipe", categories.player)
    entry("player.gesture_double_tap", strings.playerGestureDoubleTapAction, strings.playerGestureDoubleTapActionSubtitle, "gestures double tap", categories.player)
    entry("player.double_tap_seek", strings.doubleTapSeek, strings.doubleTapSeekSubtitle, "gestures double tap seek", categories.player)
    entry("player.gesture_long_press", strings.playerGestureLongPressAction, strings.playerGestureLongPressActionSubtitle, "gestures long press", categories.player)
    entry("player.long_press", strings.longPress, strings.longPressSubtitle, "gestures long press", categories.player)
    entry("player.gesture_vertical", strings.playerGestureVerticalSwipe, strings.playerGestureVerticalSwipeSubtitle, "gestures swipe", categories.player)
    entry("ambient.open", strings.ambientOpen, strings.ambientModeSubtitle, "ambient standby clock", categories.ambient)
    entry("ambient.layout", strings.ambientLayout, strings.ambientLayoutSubtitle, "ambient layout", categories.ambient)
    entry("ambient.clock", strings.ambientShowClock, strings.ambientShowClockSubtitle, "ambient clock", categories.ambient)
    entry("ambient.title", strings.ambientShowTitle, strings.ambientShowTitleSubtitle, "ambient title", categories.ambient)
    entry("ambient.progress", strings.ambientShowProgress, strings.ambientShowProgressSubtitle, "ambient progress", categories.ambient)
    entry("ambient.amoled", strings.ambientAmoledBlack, strings.ambientAmoledBlackSubtitle, "ambient amoled black", categories.ambient)
    entry("ambient.brightness", strings.ambientBrightness, strings.ambientModeSubtitle, "ambient brightness", categories.ambient)
    entry("ambient.auto_dim", strings.ambientAutoDim, strings.ambientModeSubtitle, "ambient dim", categories.ambient)
    entry("ambient.pixel_shift", strings.ambientPixelShift, strings.ambientModeSubtitle, "ambient burn in oled", categories.ambient)
    entry("ambient.proximity", strings.ambientProximityBlackout, strings.ambientModeSubtitle, "ambient proximity sensor", categories.ambient)
    entry("ambient.lyrics", strings.ambientShowLyrics, strings.ambientModeSubtitle, "ambient lyrics", categories.ambient)
    entry("ambient.canvas", strings.ambientShowCanvas, strings.ambientModeSubtitle, "ambient canvas", categories.ambient)
    entry("content.excluded_artists", strings.excludedArtists, strings.excludedArtistsEmpty, "block hide artists", categories.content)
    entry("audio.sponsorblock", strings.sponsorBlock, strings.sponsorBlockSubtitle, "sponsorblock segments skip", categories.audio)
    entry("player.enhance_video_metadata", strings.enhanceVideoMetadata, strings.enhanceVideoMetadataSubtitle, "video metadata", categories.player)
    entry("audio.skip_silence", strings.skipSilence, strings.skipSilenceSubtitle, "silence skip", categories.audio)
    entry("player.keep_screen_on", strings.keepScreenOn, strings.keepScreenOnSubtitle, "keep screen awake display timeout sleep", categories.player)
    entry("player.comments", strings.commentsLabel, playerCommentsSubtitle(strings.code), "comments line hide show clean player", categories.player)
    if (floatingPlayerAvailable) {
        val floatingPlayer = floatingPlayerCopy(strings.code)
        entry("player.floating_player", floatingPlayer.title, floatingPlayer.subtitle, "floating player overlay bubble popup other apps", categories.player)
    }
    entry("smart_listening.bluetooth_resume", automation.bluetoothResume, automation.bluetoothResumeSubtitle, "bluetooth headphones car automation", categories.smartListening)
    entry("smart_listening.pause_on_mute", automation.pauseOnMute, automation.pauseOnMuteSubtitle, "mute volume automation", categories.smartListening)
    entry("downloads.auto_download_favorites", automation.autoDownloadFavorites, automation.autoDownloadFavoritesSubtitle, "download favorites automation", categories.downloads)
    entry("audio.skip_unrecoverable", automation.skipUnrecoverable, automation.skipUnrecoverableSubtitle, "skip error automation", categories.audio)
    val smartListening = strings.smartListeningCopy()
    entry("smart_listening.hub", smartListening.hubTitle, smartListening.hubSubtitle, "smart listening ascolto intelligente motion flip shake gentle wake alarm sleep timer morning resume", categories.smartListening)
    entry("smart_listening.motion", smartListening.motionSectionTitle, smartListening.motionSectionSubtitle, "motion controls controlli movimento flip shake sensor accelerometer", categories.smartListening)
    entry("smart_listening.flip", smartListening.flipToPauseTitle, smartListening.flipToPauseSubtitle, "flip to pause capovolgi pausa face down sensor", categories.smartListening)
    entry("smart_listening.shake", smartListening.shakeToSkipTitle, smartListening.shakeToSkipSubtitle, "shake to skip scuoti brano successivo next track sensitivity", categories.smartListening)
    entry("smart_listening.wake", smartListening.gentleWakeTitle, smartListening.gentleWakeSubtitle, "gentle wake sveglia musicale graduale alarm crescendo snooze", categories.smartListening)
    entry("smart_listening.sleep", smartListening.sleepWithMusicTitle, smartListening.sleepWithMusicSubtitle, "sleep with music addormentati musica sleep timer fade timbre morning resume", categories.smartListening)
    entry("smart_listening.morning_resume", smartListening.morningResumeTitle, smartListening.morningResumeSubtitle, "morning resume ripresa mattino buongiorno good morning", categories.smartListening)
}

private fun MutableList<SettingsSearchEntry>.audioEntries(
    strings: LevyraStrings,
    categories: SettingsSearchCategories,
    aaudioOutputAvailable: Boolean
) {
    val parametric = strings.parametricEqCopy()
    entry("audio.engine", strings.audioEngine, strings.audioEngineSubtitle, "audio sound output", categories.audio)
    entry("audio.quality", strings.audioQuality, strings.audioSectionQuality, "${strings.audioQualityAuto} ${strings.audioQualityHigh} ${strings.audioQualityLow} quality bitrate streaming", categories.audio)
    entry("audio.alternative_hq", strings.alternativeAudioTitle, strings.alternativeAudioSubtitle, "${strings.alternativeAudioPrefer320} ${strings.alternativeAudioPreferLossless} 320 kbps flac lossless hi-res jiosaavn hq hifi bitrate", categories.audio)
    entry("audio.equalizer", strings.equalizer, strings.equalizerSubtitle, "${parametric.graphicEq} ${parametric.parametricEq} eq equaliser preset bands", categories.audio)
    entry("audio.autoeq", strings.autoEqCatalog, strings.autoEqCatalogHint, "${strings.autoEqImport} autoeq eq headphones", categories.audio)
    entry("audio.preamp", strings.preamp, strings.audioSectionEqualizer, "preamp gain eq", categories.audio)
    entry("audio.bass_boost", strings.bassBoost, strings.audioSectionEqualizer, "bass eq", categories.audio)
    entry("audio.virtualizer", strings.virtualizer, strings.audioSectionSpatial, "spatial surround stereo", categories.audio)
    entry("audio.enhanced", strings.enhancedAudioTitle, strings.enhancedAudioSubtitle, "enhance", categories.audio)
    entry("audio.limiter", strings.truePeakLimiter, strings.audioSectionDynamics, "limiter true peak clipping dbtp", categories.audio)
    entry("audio.normalization", volumeNormalizationTitle(strings.code), volumeNormalizationSubtitle(strings.code), "normalization normalize loudness volume level", categories.audio)
    entry("audio.replay_gain", strings.replayGain, strings.audioSectionDynamics, "replaygain normalization loudness volume clipping", categories.audio)
    entry("audio.crossfade", strings.crossfade, strings.audioSectionPlayback, "transition fade", categories.audio)
    entry("audio.dj_soft", strings.djSoft, strings.audioSectionPlayback, "dj transition automix", categories.audio)
    entry("audio.gapless", strings.gapless, strings.audioSectionPlayback, "gapless seamless", categories.audio)
    entry("audio.preload", strings.preloadNextTrack, strings.preloadNextTrackSubtitle, "preload prefetch cache buffer", categories.audio)
    entry("audio.efficiency", strings.audioEfficiencyTitle, strings.audioEfficiencySubtitle, "${strings.audioEfficiencyAutomatic} ${strings.audioEfficiencyOff} offload battery hardware efficiency power", categories.audio)
    if (aaudioOutputAvailable) {
        entry("audio.aaudio", strings.audioOutputAaudio, strings.audioOutputAaudioSubtitle, "aaudio latency output", categories.audio)
    }
    entry("audio.tempo", strings.tempo, strings.audioSectionPlayback, "tempo speed rate", categories.audio)
    entry("audio.pitch", strings.pitch, strings.audioSectionPlayback, "pitch key", categories.audio)
}

private fun MutableList<SettingsSearchEntry>.libraryEntries(strings: LevyraStrings, categories: SettingsSearchCategories) {
    val smartOffline = strings.smartOfflineCopy()
    entry("downloads.smart_offline", smartOffline.title, smartOffline.subtitle, "automatic offline history favorites", categories.downloads)
    entry("downloads.smart_offline_storage", smartOffline.storageLimit, smartOffline.storageLimitSubtitle, "limit 500 mb 1 gb 2 gb 5 gb", categories.downloads)
    entry("downloads.smart_offline_constraints", smartOffline.wifiOnly, smartOffline.chargingOnlySubtitle, "wifi charging battery", categories.downloads)
    val advancedPrefetch = advancedPrefetchCopy(strings.code)
    entry("downloads.advanced_prefetch", advancedPrefetch.title, advancedPrefetch.description, "preload prefetch playlist queue cache upcoming tracks offline 5 10 15", categories.downloads)
    val advancedPrefetchMobileData = advancedPrefetchMobileDataCopy(strings.code)
    entry("downloads.advanced_prefetch_mobile_data", advancedPrefetchMobileData.title, advancedPrefetchMobileData.description, "preload prefetch mobile data cellular 4g 5g lte", categories.downloads)
    entry("downloads.quality", strings.downloadQualityPreset, strings.downloadQualityPresetSubtitle, "quality bitrate format", categories.downloads)
    entry("downloads.destination", strings.downloadDestination, strings.downloadDestinationSubtitle, "download destination private storage music folder public", categories.downloads)
    entry("downloads.location", strings.downloadLocation, strings.downloadLocationSubtitle, "folder storage sd card", categories.downloads)
    entry("downloads.folder_organization", strings.downloadFolderOrganization, strings.downloadFolderOrganizationSubtitle, "folder organize", categories.downloads)
    entry("downloads.speed_limit", strings.downloadSpeedLimit, strings.downloadSpeedLimitSubtitle, "speed bandwidth", categories.downloads)
    entry("downloads.wifi_only", strings.wifiOnly, strings.wifiOnlySubtitle, "wifi data", categories.downloads)
    entry("downloads.charging_only", strings.chargingOnly, strings.chargingOnlySubtitle, "battery charging", categories.downloads)
    entry("downloads.auto_resume", strings.automaticResume, strings.partialDownloadResume, "resume", categories.downloads)
    entry("downloads.simultaneous", strings.simultaneousDownloads, strings.simultaneousDownloadsSubtitle, "parallel concurrent", categories.downloads)
    entry("downloads.embed_metadata", strings.downloadEmbedMetadata, strings.downloadEmbedMetadataSubtitle, "metadata tags", categories.downloads)
    entry("downloads.embed_artwork", strings.downloadEmbedArtwork, strings.downloadEmbedArtworkSubtitle, "artwork cover", categories.downloads)
    entry("downloads.verify", strings.downloadVerifyFile, strings.downloadVerifyFileSubtitle, "verify integrity", categories.downloads)
    entry("downloads.skip_duplicates", strings.downloadSkipDuplicates, strings.downloadSkipDuplicatesSubtitle, "duplicates", categories.downloads)
    entry("lyrics.provider_priority", strings.lyricsProviderPriority, strings.lyricsProviderPrioritySubtitle, "${strings.lyrics} lyrics synced provider", categories.lyrics)
    entry("lyrics.analysis", strings.lyricsAnalysisCompact, strings.lyricsAnalysisCompactSubtitle, "${strings.lyrics} lyrics analysis", categories.lyrics)
    entry("backup.vault", strings.vaultTitle, strings.vaultSubtitle, "backup", categories.backup)
    entry("backup.automatic", strings.automaticBackup, strings.automaticBackupSubtitle, "backup schedule", categories.backup)
    entry("backup.frequency", strings.backupFrequency, strings.automaticBackupSubtitle, "backup schedule", categories.backup)
    entry("backup.retention", strings.backupRetention, strings.automaticBackupSubtitle, "backup retention", categories.backup)
    entry("backup.charging_only", strings.backupChargingOnly, strings.backupChargingOnlySubtitle, "backup charging battery", categories.backup)
    entry("backup.location", strings.backupLocation, strings.backupLocationSubtitle, "backup folder", categories.backup)
    entry("backup.before_updates", strings.backupBeforeUpdates, strings.backupBeforeUpdatesSubtitle, "backup update", categories.backup)
    entry("backup.now", strings.backupNow, strings.backupNowSubtitle, "backup", categories.backup)
    entry("backup.create", strings.createDataBackup, strings.createDataBackupSubtitle, "backup export", categories.backup)
    entry("backup.restore", strings.restoreBackup, strings.restoreBackupSubtitle, "backup restore import", categories.backup)
    entry("backup.manage", strings.manageBackups, strings.manageBackupsSubtitle, "backup", categories.backup)
}

private fun MutableList<SettingsSearchEntry>.systemEntries(
    strings: LevyraStrings,
    categories: SettingsSearchCategories,
    updatesAvailable: Boolean
) {
    entry("system.battery", strings.batteryUnrestricted, strings.batteryUnrestrictedSubtitle, "battery optimization background", categories.system)
    entry("system.local_mode", localModeCopy(strings.code).title, localModeCopy(strings.code).subtitle, "local mode offline simple player device music storage files", categories.system)
    entry("system.prefer_local_audio", preferLocalAudioCopy(strings.code).title, preferLocalAudioCopy(strings.code).subtitle, "local offline device files storage mp3 flac library", categories.system)
    entry("system.prefer_online_audio", preferLocalAudioCopy(strings.code).onlineTitle, preferLocalAudioCopy(strings.code).onlineSubtitle, "online streaming downloads offline quality priority flac", categories.system)
    entry("system.highest_quality_audio", preferLocalAudioCopy(strings.code).highestQualityTitle, preferLocalAudioCopy(strings.code).highestQualitySubtitle, "highest quality downloads streaming lossless hi-res flac bitrate priority", categories.system)
    entry("system.playback_diagnostics", strings.playbackDiagnostics, strings.playbackDiagnosticsSubtitle, "diagnostics logs debug", categories.system)
    entry("system.export_diagnostics", strings.exportSafeDiagnostics, strings.safeDiagnosticsSubtitle, "diagnostics logs export", categories.system)
    entry("content.redo_questionnaire", strings.redoQuestionnaire, strings.redoQuestionnaireSubtitle, "onboarding genres taste", categories.content)
    entry("content.profile_photo", strings.profilePhoto, strings.profilePhotoAddSubtitle, "avatar photo profile", categories.content)
    entry("system.language", strings.language, strings.languageSubtitle, "language locale", categories.system)
    val musicRegion = musicRegionCopy(strings.code)
    val regional = com.luc4n3x.levyra.ui.i18n.LevyraRegionalStrings.forCode(strings.code)
    entry("content.music_region", regional.contentCountryTitle, musicRegion.automatic, "${musicRegion.title} music region country market charts", categories.content)
    entry("content.audio_language", regional.audioLanguageTitle, regional.audioLanguageBody, "audio language dub track voice", categories.content)
    val aiFilter = aiMusicFilterCopy(strings.code)
    entry("content.ai_music_filter", aiFilter.skip, aiFilter.title, "${aiFilter.skipSubtitle} ai artificial intelligence generated synthetic", categories.content)
    entry("content.blocked_songs", aiFilter.skip, aiFilter.blockedSongs, "${aiFilter.blockSong} ${aiFilter.unblockSong} blocked songs tracks", categories.content)
    entry("content.ai_classifications", aiFilter.skip, aiFilter.classifications, "${aiFilter.label} ${aiFilter.markAiMusic} ${aiFilter.markAiVoice} ${aiFilter.markNotAi}", categories.content)
    if (updatesAvailable) {
        entry("app.updates", strings.updates, strings.checkNewVersions, "version update", categories.app)
    }
    entry("youtube_music.account", "YouTube Music", com.luc4n3x.levyra.ui.i18n.youtubeMusicCopy(strings.code).introduction, "youtube music google login account cookie library playlist likes", categories.youtubeMusic)
    entry("integrations.spotify", "Spotify", strings.integrations, "spotify json zip", categories.integrations)
    entry("integrations.lastfm", "Last.fm", strings.integrations, "lastfm scrobble scrobbling", categories.integrations)
    entry("integrations.listenbrainz", "ListenBrainz", strings.integrations, "listenbrainz scrobble scrobbling", categories.integrations)
    entry("integrations.audd", "AudD", strings.integrations, "audd recognition identify", categories.integrations)
    entry("system.device_integration", deviceIntegrationCopy(strings.code).title, deviceIntegrationCopy(strings.code).subtitle, "hyperos xiaomi poco redmi super island vivo originos atomic island oppo oneplus realme coloros oxygenos samsung one ui now bar honor pixel battery autostart background", categories.system)
    entry("network.dns", strings.networkDns, strings.networkSubtitle, "${strings.networkCustomDohUrl} dns doh", categories.network)
    entry("network.proxy", strings.networkProxy, strings.networkSubtitle, "${strings.networkProxyHost} ${strings.networkProxyAuthentication} proxy http socks", categories.network)
    entry("network.byedpi", strings.networkByeDpi, strings.networkByeDpiSubtitle, "byedpi dpi desync", categories.network)
    entry("network.bypass_streams", strings.networkBypassStreams, strings.networkBypassStreamsSubtitle, "proxy streams", categories.network)
    entry("network.restricted_compatibility", strings.networkRestrictedCompatibility, strings.networkRestrictedCompatibilitySubtitle, "youtube restricted", categories.network)
    entry("network.region_profile", strings.networkYoutubeRegionProfile, strings.networkYoutubeRegionProfileSubtitle, "youtube region country", categories.network)
    entry("player.jam", strings.jamTitle, strings.jamSubtitle, "jam session together", categories.player)
}
