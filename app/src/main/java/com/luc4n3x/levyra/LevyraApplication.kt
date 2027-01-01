package com.luc4n3x.levyra

import android.app.Application
import android.content.ComponentCallbacks2
import android.os.Trace
import com.luc4n3x.levyra.data.AudioVersionChoices
import com.luc4n3x.levyra.data.AutomaticBackupScheduler
import com.luc4n3x.levyra.data.FollowedArtistsStore
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.data.LevyraArtworkStartupMetrics
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.domain.LevyraMusicRegion
import com.luc4n3x.levyra.data.NewPipeRuntime
import com.luc4n3x.levyra.data.PlaybackResolver
import com.luc4n3x.levyra.data.spotify.SpotifyYouTubeMatchCache
import com.luc4n3x.levyra.data.ReleaseRadarWorker
import com.luc4n3x.levyra.data.SmartOfflineScheduler
import com.luc4n3x.levyra.data.YoutubeLocalDecoder
import com.luc4n3x.levyra.data.preloadLevyraPreferences
import com.luc4n3x.levyra.data.network.LevyraNetworkController
import com.luc4n3x.levyra.feature.cast.CastRuntimeInitializer
import com.luc4n3x.levyra.player.offline.OfflineAudioMaintenance
import com.luc4n3x.levyra.player.PlaybackNetworkStack
import com.luc4n3x.levyra.player.waveseek.WaveSeekRuntime
import com.luc4n3x.levyra.runtime.RuntimeHooks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

class LevyraApplication : Application() {
    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        com.luc4n3x.levyra.diagnostics.CrashReporting.install(this)
        if (com.luc4n3x.levyra.diagnostics.CrashReporting.isDiagnosticsProcess(this)) return
        startupSection("Levyra.cast") { CastRuntimeInitializer.initialize(this) }
        startupSection("Levyra.runtimeHooks") { RuntimeHooks.start(this) }
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        startupSection("Levyra.preferences") {
            preloadLevyraPreferences(this)
            val preferences = LevyraPreferences(this)
            com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.initialize(this)
            LevyraMusicRegion.apply(preferences.musicRegionId())
            val startupLanguage = preferences.languageCode()
            startupScope.launch(Dispatchers.IO) {
                com.luc4n3x.levyra.ui.i18n.LevyraStrings.preload(startupLanguage)
                if (startupLanguage != "en") {
                    com.luc4n3x.levyra.ui.i18n.LevyraStrings.preload("en")
                }
            }
        }
        startupSection("Levyra.audioVersions") { AudioVersionChoices.initialize(this) }
        LevyraArtworkStartupMetrics.beginSession()
        startupSection("Levyra.network") {
            runCatching { LevyraNetworkController.applyStoredConfiguration(this) }
                .onFailure { Timber.w(it, "Network configuration bootstrap failed") }
        }
        startupSection("Levyra.artworkCache") { LevyraArtworkCache.configure(this) }
        startupScope.launch(Dispatchers.IO) {
            try {
                com.luc4n3x.levyra.launcher.LauncherIconSwitcher.current(this@LevyraApplication)
            } catch (error: RuntimeException) {
                Timber.w(error, "Launcher icon state unavailable")
            }
        }
        startupScope.launch(Dispatchers.IO) {
            SpotifyYouTubeMatchCache.init(this@LevyraApplication)
        }
        startupSection("Levyra.decoder") { YoutubeLocalDecoder.install(this) }
        startupSection("Levyra.playbackNetwork") { PlaybackNetworkStack.initialize(this) }
        startupSection("Levyra.waveSeek") { WaveSeekRuntime.start(this) }
        startupSection("Levyra.extractor") {
            runCatching { NewPipeRuntime.ensure(this) }
                .onFailure { Timber.w(it, "Extractor initialization failed") }
        }
        startupSection("Levyra.warmPlayback") {
            if (!com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()) {
                warmPlaybackPipeline()
            }
        }
        startupScope.launch {
            delay(1800L)
            runDeferredStartupWork()
        }
    }

    private suspend fun runDeferredStartupWork() {
        val localMode = com.luc4n3x.levyra.data.locallibrary.LocalModePolicy.isEnabled()
        scheduleReleaseRadar(localMode)
        runCatching {
            AutomaticBackupScheduler.schedule(
                this@LevyraApplication,
                LevyraPreferences(this@LevyraApplication).backupSettings()
            )
        }.onFailure { Timber.w(it, "Automatic backup scheduling failed") }
        runCatching {
            if (localMode) {
                SmartOfflineScheduler.cancel(this@LevyraApplication)
            } else {
                SmartOfflineScheduler.schedule(
                    this@LevyraApplication,
                    LevyraPreferences(this@LevyraApplication).smartOfflineSettings()
                )
            }
        }.onFailure { Timber.w(it, "Smart Offline scheduling failed") }
        runCatching {
            val prefs = LevyraPreferences(this@LevyraApplication)
            com.luc4n3x.levyra.player.MotionGestureController.inspectCapability(this@LevyraApplication)
            com.luc4n3x.levyra.player.GentleWakeScheduler.apply(this@LevyraApplication, prefs.gentleWakeSettings())
            com.luc4n3x.levyra.player.GentleWakeScheduler.scheduleMorningResumePrompt(
                this@LevyraApplication,
                prefs.morningResumeSnapshot()
            )
        }.onFailure { Timber.w(it, "Smart listening scheduling failed") }
        try {
            if (!localMode && com.luc4n3x.levyra.data.local.LevyraDatabase.get(this@LevyraApplication).pendingScrobblesDao().count() > 0) {
                com.luc4n3x.levyra.feature.scrobbling.ScrobbleQueueScheduler.schedule(this@LevyraApplication)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Scrobble queue scheduling failed")
        }
        try {
            OfflineAudioMaintenance.run(this@LevyraApplication)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Offline audio maintenance failed")
        }
    }

    private suspend fun scheduleReleaseRadar(localMode: Boolean) {
        try {
            val releaseNotificationsEnabled = !localMode && LevyraPreferences(this@LevyraApplication)
                .interfaceSettings()
                .releaseNotificationsEnabled
            if (!releaseNotificationsEnabled) {
                ReleaseRadarWorker.cancel(this@LevyraApplication)
            } else {
                when (val followedArtists = FollowedArtistsStore(this@LevyraApplication).loadOrNull()) {
                    null -> Timber.w("Release radar state unavailable; preserving existing schedule")
                    emptyList<com.luc4n3x.levyra.domain.FollowedArtist>() ->
                        ReleaseRadarWorker.cancel(this@LevyraApplication)
                    else -> ReleaseRadarWorker.schedule(this@LevyraApplication)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Release radar scheduling failed")
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (shouldReleaseMemory(level)) YoutubeLocalDecoder.trimMemory()
    }

    private fun shouldReleaseMemory(level: Int): Boolean =
        level == RUNNING_LOW_LEVEL ||
            level == RUNNING_CRITICAL_LEVEL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND

    private companion object {
        const val RUNNING_LOW_LEVEL = 10
        const val RUNNING_CRITICAL_LEVEL = 15
    }

    private fun warmPlaybackPipeline() {
        startupScope.launch {
            runCatching { PlaybackResolver.getInstance(this@LevyraApplication).warmNetwork() }
                .onFailure { Timber.w(it, "Network warmup failed") }
        }
        startupScope.launch {
            delay(2500L)
            runCatching { YoutubeLocalDecoder.prewarm() }
                .onFailure { Timber.w(it, "Local decoder prewarm failed") }
        }
    }
}

private inline fun <T> startupSection(name: String, block: () -> T): T {
    Trace.beginSection(name)
    try {
        return block()
    } finally {
        Trace.endSection()
    }
}
