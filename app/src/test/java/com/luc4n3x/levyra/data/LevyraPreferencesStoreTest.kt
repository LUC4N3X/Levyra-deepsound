package com.luc4n3x.levyra.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.luc4n3x.levyra.domain.ChartsCatalog
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.LevyraAudioPreset
import java.io.IOException
import com.luc4n3x.levyra.domain.LevyraAudioPresets
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.domain.LevyraAutomationSettings
import com.luc4n3x.levyra.domain.LevyraLyricsStudioSettings
import com.luc4n3x.levyra.domain.LyricsAlignment
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraSkin
import com.luc4n3x.levyra.domain.LevyraSmartOfflineSettings
import com.luc4n3x.levyra.domain.DockScrollEffect
import com.luc4n3x.levyra.domain.LevyraVisualPerformance
import com.luc4n3x.levyra.domain.OnboardingDraft
import com.luc4n3x.levyra.domain.PlayerDoubleTapAction
import com.luc4n3x.levyra.domain.PlayerLongPressAction
import com.luc4n3x.levyra.domain.PlayerVerticalSwipeAction
import com.luc4n3x.levyra.domain.PlayerVisualMode
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LevyraPreferencesStoreTest {
    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val mutex = Mutex()
        private val persisted = MutableStateFlow(emptyPreferences())

        @Volatile
        var readGate: CompletableDeferred<Unit>? = null

        @Volatile
        var readFailuresRemaining: Int = 0

        @Volatile
        var writeFailuresRemaining: Int = 0

        override val data: Flow<Preferences> = flow {
            if (readFailuresRemaining > 0) {
                readFailuresRemaining -= 1
                throw IOException("Injected read failure")
            }
            readGate?.await()
            emitAll(persisted)
        }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            if (writeFailuresRemaining > 0) {
                writeFailuresRemaining -= 1
                throw IOException("Injected write failure")
            }
            return mutex.withLock { transform(persisted.value).also { persisted.value = it } }
        }
    }

    private val scopes = mutableListOf<CoroutineScope>()
    private val disk = InMemoryPreferencesDataStore()

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        com.luc4n3x.levyra.domain.LevyraMusicRegion.apply(com.luc4n3x.levyra.domain.LevyraMusicRegion.AUTO)
    }

    private fun open(): Pair<LevyraPreferencesStore, LevyraPreferences> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }
        val store = LevyraPreferencesStore(disk, scope)
        return store to LevyraPreferences(store)
    }

    private fun reopen(): LevyraPreferences = open().second

    private fun flush(store: LevyraPreferencesStore) = runBlocking { store.commit { } }

    @Test
    fun smartOfflineRemembersDeletedSongsOnlyWhileItIsOn() = runBlocking {
        val (store, preferences) = open()
        preferences.addSmartOfflineRemovedTracks(setOf("before"))
        flush(store)
        assertEquals(emptySet<String>(), reopen().smartOfflineRemovedTracks())

        preferences.setSmartOfflineSettings(LevyraSmartOfflineSettings(enabled = true))
        preferences.addSmartOfflineRemovedTracks(setOf("deleted"))
        preferences.setSmartOfflineSettings(LevyraSmartOfflineSettings(enabled = true, wifiOnly = false))
        assertEquals(setOf("deleted"), reopen().smartOfflineRemovedTracks())

        preferences.setSmartOfflineSettings(LevyraSmartOfflineSettings(enabled = false))
        assertEquals(emptySet<String>(), reopen().smartOfflineRemovedTracks())
    }

    @Test
    fun prismConfigurationSurvivesSkinSwitchAndStoreRecreation() {
        val (store, preferences) = open()
        val prism = com.luc4n3x.levyra.domain.PrismSettings(
            appearance = com.luc4n3x.levyra.domain.PrismAppearance.Light,
            playerLayout = com.luc4n3x.levyra.domain.PrismPlayerLayout.Focus,
            translucency = com.luc4n3x.levyra.domain.PrismTranslucency.Reduced
        )
        val saved = LevyraInterfaceSettings(
            skin = com.luc4n3x.levyra.domain.LevyraSkin.Prism,
            prism = prism, playerVisualMode = PlayerVisualMode.Flow, pureBlack = true, startupAnimation = false, animationSpeed = 0.75f,
            listEntrance = com.luc4n3x.levyra.domain.ListEntranceStyle.ReverseScale, listEntranceOnlyFirst = true,
            tvMode = com.luc4n3x.levyra.domain.LevyraTvMode.Never
        )
        preferences.setInterfaceSettings(saved)
        flush(store)
        assertEquals(saved, reopen().interfaceSettings())
        preferences.setInterfaceSettings(saved.copy(skin = com.luc4n3x.levyra.domain.LevyraSkin.Default))
        flush(store)
        assertEquals(prism, reopen().interfaceSettings().prism)
        assertEquals(PlayerVisualMode.Flow, reopen().interfaceSettings().playerVisualMode)
        assertTrue(reopen().interfaceSettings().pureBlack)
        assertFalse(reopen().interfaceSettings().startupAnimation)
        assertEquals(0.75f, reopen().interfaceSettings().animationSpeed)
    }

    @Test
    fun skinPersistsAcrossStoreRecreationWithoutReplacingDefaultCustomization() {
        val (store, preferences) = open()
        preferences.setThemePreset(com.luc4n3x.levyra.ui.theme.LevyraThemes.FROST)
        preferences.setThemeAccent(0xFF1256AB.toInt())
        preferences.setInterfaceSettings(LevyraInterfaceSettings(skin = com.luc4n3x.levyra.domain.LevyraSkin.Nocturne78))
        flush(store)
        val reopened = reopen()
        assertEquals(com.luc4n3x.levyra.domain.LevyraSkin.Nocturne78, reopened.interfaceSettings().skin)
        assertEquals(com.luc4n3x.levyra.ui.theme.LevyraThemes.FROST, reopened.themePreset())
        assertEquals(0xFF1256AB.toInt(), reopened.themeAccent())
    }

    @Test
    fun lyricsStudioWriteFailureReportsFailureAndKeepsPersistedSettings() = runBlocking {
        val (_, preferences) = open()
        val original = LevyraLyricsStudioSettings()
        val changed = original.copy(alignment = LyricsAlignment.CENTER)
        assertTrue(preferences.setLyricsStudioSettings(original))
        disk.writeFailuresRemaining = 1
        assertFalse(preferences.setLyricsStudioSettings(changed))
        assertEquals(original, preferences.lyricsStudioSettings())
        assertEquals(original, reopen().lyricsStudioSettings())
    }

    @Test
    fun lyricsStudioSuccessfulWriteSurvivesReopening() = runBlocking {
        val (_, preferences) = open()
        val settings = LevyraLyricsStudioSettings().copy(
            alignment = LyricsAlignment.END
        )
        assertTrue(preferences.setLyricsStudioSettings(settings))
        assertEquals(settings, reopen().lyricsStudioSettings())
    }

    @Test
    fun emptyStoreExposesExistingDefaults() {
        val (_, preferences) = open()
        val snapshot = preferences.snapshot()

        assertFalse(snapshot.onboarded)
        assertTrue(snapshot.animationsEnabled)
        assertTrue(snapshot.dynamicColor)
        assertEquals(DEFAULT_SPONSORBLOCK_ENABLED, snapshot.sponsorBlock)
        assertEquals("High", snapshot.audioQuality)
        assertEquals(LevyraAudioSettings().normalized(), preferences.audioSettings())
        assertEquals(PlayerVisualMode.Flow, preferences.interfaceSettings().playerVisualMode)
        assertEquals(LevyraVisualPerformance.Full, preferences.interfaceSettings().visualPerformance)
        assertNull(snapshot.lastTrack)
        assertEquals(LevyraAutomationSettings().normalized(), runBlocking { preferences.automationSettingsFlow.first() })
    }

    @Test
    fun storedAudioQualityChoicesSurviveTheHighDefault() {
        mapOf("High" to "High", "Auto" to "Auto", "Low" to "Low", "" to "High", "Medium" to "High").forEach { (stored, expected) ->
            runBlocking { disk.edit { it[stringPreferencesKey("audio_quality")] = stored } }
            val (_, preferences) = open()

            assertEquals("stored=\"$stored\"", expected, preferences.audioQuality())
            assertEquals("stored=\"$stored\"", expected, preferences.snapshot().audioQuality)
        }
    }

    @Test
    fun restoringASnapshotKeepsAnExplicitAudioQualityChoice() {
        listOf("Auto", "High", "Low").forEach { choice ->
            val (store, preferences) = open()
            runBlocking { preferences.restoreSnapshot(preferences.snapshot().copy(audioQuality = choice)) }
            flush(store)

            assertEquals(choice, preferences.audioQuality())
            assertEquals(choice, reopen().audioQuality())
        }
    }

    @Test
    fun restoringASnapshotKeepsThisDeviceVaultSyncFileLink() {
        val (store, preferences) = open()
        val snapshot = preferences.snapshot()
        runBlocking { preferences.persistVaultSyncFile("content://drive/document/levyra-sync", writesEnabled = true) }
        preferences.setVaultSyncFileLastWriteAt(42L)
        runBlocking { preferences.restoreSnapshot(snapshot) }
        flush(store)

        val reopened = reopen()
        assertEquals("content://drive/document/levyra-sync", reopened.vaultSyncFileUri())
        assertTrue(reopened.vaultSyncFileWritesEnabled())
        assertEquals(42L, reopened.vaultSyncFileLastWriteAt())
    }

    @Test
    fun persistedValuesAndLegacyMappingsLoadIntoMemory() {
        runBlocking {
            disk.edit {
                it[booleanPreferencesKey("onboarded")] = true
                it[stringPreferencesKey("user_name")] = "Luca"
                it[intPreferencesKey("audio_crossfade_seconds")] = 6
                it[booleanPreferencesKey("motion_artwork_enabled")] = true
            }
        }
        val (_, preferences) = open()

        assertTrue(preferences.isOnboarded())
        assertEquals("Luca", preferences.userName())
        assertEquals(6, preferences.audioSettings().crossfadeSeconds)
        assertEquals(PlayerVisualMode.Cinema, preferences.interfaceSettings().playerVisualMode)
    }

    @Test
    fun writesAreVisibleImmediatelyAndSurviveRecreation() {
        val (store, preferences) = open()

        preferences.setUserName("Luca")
        preferences.setLanguageCode("it")
        preferences.setDynamicColor(false)
        preferences.setSkipSilence(true)
        assertFalse(preferences.preferOnlineAudio())
        preferences.setPreferOnlineAudio(true)
        preferences.setInterfaceSettings(LevyraInterfaceSettings(keepScreenOnWhilePlaying = true))
        preferences.setJamDisplayName("  DJ Luca  ")
        assertEquals("Luca", preferences.userName())
        assertEquals("it", preferences.languageCode())
        assertFalse(preferences.dynamicColor())
        assertTrue(preferences.skipSilence())
        assertEquals("DJ Luca", preferences.jamDisplayName())

        flush(store)
        val reopened = reopen()

        assertEquals("Luca", reopened.userName())
        assertEquals("it", reopened.languageCode())
        assertFalse(reopened.dynamicColor())
        assertTrue(reopened.skipSilence())
        assertTrue(reopened.preferOnlineAudio())
        assertTrue(reopened.snapshot().preferOnlineAudio)
        assertTrue(reopened.interfaceSettings().keepScreenOnWhilePlaying)
        assertEquals("DJ Luca", reopened.jamDisplayName())
    }

    @Test
    fun floatingPlayerStaysOffAfterAnUpdateAndSurvivesARestore() {
        val (store, preferences) = open()
        assertFalse(preferences.floatingPlayerEnabled())
        assertFalse(runBlocking { preferences.floatingPlayerEnabledFlow.first() })

        preferences.setFloatingPlayerEnabled(true)
        flush(store)
        assertTrue(reopen().floatingPlayerEnabled())
        assertTrue(runBlocking { reopen().floatingPlayerEnabledFlow.first() })

        val saved = preferences.snapshot()
        preferences.setFloatingPlayerEnabled(false)
        runBlocking { preferences.restoreSnapshot(saved) }
        assertTrue(preferences.floatingPlayerEnabled())
    }

    @Test
    fun upgradedStoreWithoutVisualPerformanceKeyResolvesToFull() {
        runBlocking {
            disk.edit {
                it[booleanPreferencesKey("onboarded")] = true
                it[stringPreferencesKey("ui_canvas_quality")] = "High"
                it[booleanPreferencesKey("ui_player_gestures")] = false
            }
        }
        val (_, preferences) = open()

        assertEquals(LevyraVisualPerformance.Full, preferences.interfaceSettings().visualPerformance)
    }

    @Test
    fun unknownStoredVisualPerformanceFallsBackToFull() {
        runBlocking {
            disk.edit { it[stringPreferencesKey("ui_visual_performance")] = "Turbo" }
        }
        val (_, preferences) = open()

        assertEquals(LevyraVisualPerformance.Full, preferences.interfaceSettings().visualPerformance)
    }

    @Test
    fun chartMarketIsUnsetUntilChosenAndSurvivesRecreation() {
        val (store, preferences) = open()
        assertEquals("", preferences.chartRegionId())

        preferences.setChartRegionId("ru")
        assertEquals("ru", preferences.chartRegionId())
        flush(store)

        val reopened = reopen()
        assertEquals("ru", reopened.chartRegionId())
        assertEquals(
            "ru",
            ChartsCatalog.startupRegion(
                storedRegionId = reopened.chartRegionId(),
                deviceCountry = "IT",
                languageCode = reopened.languageCode()
            ).id
        )
    }

    @Test
    fun onboardingDraftSurvivesRecreationWithoutTouchingSavedTastes() {
        val (store, preferences) = open()
        assertEquals(OnboardingDraft(), preferences.onboardingDraft())

        val draft = OnboardingDraft("Taste", "fr", "Ada ", setOf("artist:One", "artist:Two"))
        preferences.setOnboardingDraft(draft)
        flush(store)

        val reopened = reopen()
        assertEquals(draft, reopened.onboardingDraft())
        assertFalse(reopened.isOnboarded())
        assertEquals(emptySet<String>(), reopened.tastes())
        assertEquals("", reopened.userName())
    }

    @Test
    fun visualPerformanceChoiceSurvivesRecreation() {
        val (store, preferences) = open()
        preferences.setInterfaceSettings(LevyraInterfaceSettings(visualPerformance = LevyraVisualPerformance.Smooth))
        flush(store)

        assertEquals(LevyraVisualPerformance.Smooth, reopen().interfaceSettings().visualPerformance)
    }

    @Test
    fun playerGestureActionsSurviveRecreation() {
        val (store, preferences) = open()
        val configured = LevyraInterfaceSettings(
            releaseNotificationsEnabled = true,
            swipeTrackChangeEnabled = false,
            doubleTapAction = PlayerDoubleTapAction.PlayPause,
            longPressAction = PlayerLongPressAction.Queue,
            verticalSwipeAction = PlayerVerticalSwipeAction.Volume
        )

        preferences.setInterfaceSettings(configured)
        flush(store)

        assertEquals(configured, reopen().interfaceSettings())
    }

    @Test
    fun dockScrollEffectStartsTideAndSurvivesRecreationAndSkinChanges() {
        val (store, preferences) = open()
        flush(store)
        assertEquals(DockScrollEffect.Tide, reopen().interfaceSettings().dockScrollEffect)

        preferences.setInterfaceSettings(LevyraInterfaceSettings(dockScrollEffect = DockScrollEffect.Merge))
        flush(store)
        preferences.setInterfaceSettings(reopen().interfaceSettings().copy(skin = LevyraSkin.Prism))
        flush(store)

        val restored = reopen().interfaceSettings()
        assertEquals(DockScrollEffect.Merge, restored.dockScrollEffect)
        assertEquals(LevyraSkin.Prism, restored.skin)
    }

    @Test
    fun rapidWritesKeepLastIntent() {
        val (store, preferences) = open()

        repeat(200) { index ->
            preferences.setAudioSettings(LevyraAudioSettings(crossfadeSeconds = index % 12))
        }
        preferences.setAudioSettings(LevyraAudioSettings(crossfadeSeconds = 3, playbackSpeed = 1.25f, pitch = 0.9f))
        assertEquals(3, preferences.audioSettings().crossfadeSeconds)

        flush(store)
        val reopened = reopen().audioSettings()

        assertEquals(3, reopened.crossfadeSeconds)
        assertEquals(1.25f, reopened.playbackSpeed, 0f)
        assertEquals(0.9f, reopened.pitch, 0f)
    }

    @Test
    fun customPlaybackBufferIsVisibleImmediatelyAndSurvivesRecreation() {
        val (store, preferences) = open()
        val configured = PlaybackBufferSettings(
            mode = PlaybackBufferMode.CUSTOM,
            minBufferSeconds = 9f,
            maxBufferSeconds = 30f,
            playbackBufferSeconds = 0.8f,
            rebufferSeconds = 1.4f
        )

        preferences.setAudioSettings(LevyraAudioSettings(playbackBuffer = configured))
        assertEquals(configured, preferences.audioSettings().playbackBuffer)
        flush(store)

        assertEquals(configured, reopen().audioSettings().playbackBuffer)
    }

    @Test
    fun concurrentWritesToDifferentKeysAreAllKept() {
        val (store, preferences) = open()

        runBlocking {
            (0 until 50).map { index ->
                async(Dispatchers.Default) {
                    if (index % 2 == 0) preferences.setUserName("user-$index") else preferences.setAudioQuality("High")
                    preferences.setListeningLifetimeBackfillVersion(7)
                }
            }.awaitAll()
        }
        preferences.setUserName("final")
        flush(store)

        val reopened = reopen()
        assertEquals("final", reopened.userName())
        assertEquals("High", reopened.audioQuality())
        assertEquals(7, reopened.listeningLifetimeBackfillVersion())
    }

    @Test
    fun transientInitialReadFailureRecoversPersistedValues() {
        runBlocking {
            disk.edit {
                it[stringPreferencesKey("user_name")] = "Recovered"
                it[booleanPreferencesKey("onboarded")] = true
            }
        }
        disk.readFailuresRemaining = 1

        val (_, preferences) = open()

        assertEquals("Recovered", preferences.userName())
        assertTrue(preferences.isOnboarded())
    }

    @Test
    fun failedWriteRollsBackOptimisticValueAndKeepsNewerWrites() {
        runBlocking {
            disk.edit {
                it[stringPreferencesKey("user_name")] = "Persisted"
                it[stringPreferencesKey("audio_quality")] = "Auto"
            }
        }
        val (store, preferences) = open()
        assertEquals("Persisted", preferences.userName())
        disk.writeFailuresRemaining = 1

        preferences.setUserName("Failed")
        preferences.setAudioQuality("High")
        flush(store)

        assertEquals("Persisted", preferences.userName())
        assertEquals("High", preferences.audioQuality())

        val reopened = reopen()
        assertEquals("Persisted", reopened.userName())
        assertEquals("High", reopened.audioQuality())
    }

    @Test
    fun writesIssuedBeforeInitialLoadAreAppliedOverPersistedState() {
        runBlocking {
            disk.edit {
                it[stringPreferencesKey("user_name")] = "Persisted"
                it[booleanPreferencesKey("onboarded")] = true
            }
        }
        val gate = CompletableDeferred<Unit>()
        disk.readGate = gate
        val (store, preferences) = open()

        preferences.setUserName("Newer")
        gate.complete(Unit)

        assertEquals("Newer", preferences.userName())
        assertTrue(preferences.isOnboarded())
        flush(store)
        disk.readGate = null
        val reopened = reopen()
        assertEquals("Newer", reopened.userName())
        assertTrue(reopened.isOnboarded())
    }

    @Test
    fun restoreSnapshotIsVisibleImmediatelyAndDurable() {
        val (_, preferences) = open()
        val customPreset = LevyraAudioPreset(
            id = "${LevyraAudioPresets.CUSTOM_PRESET_PREFIX}night",
            fallbackLabel = "Night",
            levels = List(LevyraAudioPresets.bandCount) { it - 2 },
            bassBoost = 60,
            virtualizer = 40,
            preampDb = -2f
        )
        val restored = preferences.snapshot().copy(
            onboarded = true,
            userName = "Restored",
            languageCode = "de",
            highQualityAudioMode = HighQualityAudioMode.OFF,
            audioSettings = LevyraAudioSettings(
                equalizerEnabled = true,
                presetId = customPreset.id,
                bandLevels = customPreset.levels,
                customPresets = listOf(customPreset),
                crossfadeSeconds = 5
            ),
            interfaceSettings = LevyraInterfaceSettings(playerVisualMode = PlayerVisualMode.Cinema),
            automationSettings = LevyraAutomationSettings(pauseOnMute = true),
            jamDisplayName = "Jam"
        )
        preferences.setUserName("Before restore")

        runBlocking { preferences.restoreSnapshot(restored) }

        assertEquals("Restored", preferences.userName())
        assertEquals("de", preferences.languageCode())
        assertEquals(HighQualityAudioMode.OFF, preferences.highQualityAudioMode())
        assertEquals(listOf(customPreset), preferences.audioSettings().customPresets)
        assertTrue(runBlocking { preferences.automationSettingsFlow.first() }.pauseOnMute)

        val snapshot = reopen().snapshot()
        assertTrue(snapshot.onboarded)
        assertEquals("Restored", snapshot.userName)
        assertEquals("de", snapshot.languageCode)
        assertEquals(HighQualityAudioMode.OFF, snapshot.highQualityAudioMode)
        assertEquals(customPreset.id, snapshot.audioSettings.presetId)
        assertEquals(listOf(customPreset), snapshot.audioSettings.customPresets)
        assertEquals(5, snapshot.audioSettings.crossfadeSeconds)
        assertEquals(PlayerVisualMode.Cinema, snapshot.interfaceSettings.playerVisualMode)
        assertTrue(snapshot.automationSettings.pauseOnMute)
        assertEquals("Jam", snapshot.jamDisplayName)
    }

    @Test
    fun structuredValuesAreParsedOncePerStateAndRefreshAfterWrites() {
        val (store, preferences) = open()
        val track = Track(
            id = "abc",
            title = "Song",
            artist = "Artist",
            album = "",
            durationMs = 1000L,
            streamUrl = "",
            videoUrl = "",
            thumbnailUrl = "",
            largeThumbnailUrl = "",
            source = "youtube",
            moodTags = emptySet(),
            energy = 0,
            vocal = 0,
            replayScore = 0,
            cacheScore = 0,
            accentStart = 0,
            accentEnd = 0
        )
        preferences.saveRecentSearches(listOf(track))
        preferences.saveLastPlayback(track, 4200L)

        val first = preferences.snapshot()
        assertSame(first, preferences.snapshot())
        assertEquals(listOf("abc"), preferences.loadRecentSearches().map { it.id })
        assertEquals("abc", preferences.lastTrack()?.id)
        assertEquals(4200L, preferences.lastPositionMs())

        flush(store)
        val reopened = reopen()
        assertEquals("abc", reopened.lastTrack()?.id)
        assertEquals(4200L, reopened.lastPositionMs())

        preferences.saveLastPlayback(null, 0L)
        assertNull(preferences.lastTrack())
        assertEquals(0L, preferences.lastPositionMs())
    }

    @Test
    fun manualMusicRegionSurvivesLanguageChangeRestartAndBackup() {
        val (store, preferences) = open()
        assertEquals("", preferences.musicRegionId())

        preferences.setMusicRegionId("br")
        preferences.setLanguageCode("it")
        assertEquals("br", preferences.musicRegionId())
        assertEquals("it", preferences.languageCode())
        assertEquals("br", com.luc4n3x.levyra.domain.LevyraMusicRegion.selectedId)
        flush(store)

        val snapshot = preferences.snapshot()
        assertEquals("br", snapshot.musicRegionId)
        val (_, restarted) = open()
        assertEquals("br", restarted.musicRegionId())

        preferences.setMusicRegionId("")
        assertEquals("", com.luc4n3x.levyra.domain.LevyraMusicRegion.selectedId)
        runBlocking { preferences.restoreSnapshot(snapshot) }
        assertEquals("br", preferences.musicRegionId())
        assertEquals("br", com.luc4n3x.levyra.domain.LevyraMusicRegion.selectedId)
        preferences.setMusicRegionId("")
    }

    @Test
    fun storedPortugueseStaysPortugalAndBrazilStaysBrazil() {
        val (_, preferences) = open()
        preferences.setLanguageCode("pt")
        assertEquals("pt", preferences.languageCode())
        preferences.setLanguageCode("pt_BR")
        assertEquals("pt-BR", preferences.languageCode())
        assertEquals("pt-BR", preferences.snapshot().languageCode)
    }

    @Test
    fun automationFlowFollowsInMemoryWrites() {
        val (_, preferences) = open()

        runBlocking { preferences.setAutomationSettings(LevyraAutomationSettings(resumeOnBluetoothReconnect = true)) }

        assertTrue(runBlocking { preferences.automationSettingsFlow.first() }.resumeOnBluetoothReconnect)
    }
}
