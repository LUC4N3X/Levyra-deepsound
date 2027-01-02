package com.luc4n3x.levyra.desktop.core.model

import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopSettingsTest {
    @Test
    fun appIconDefaultsToOriginalAndStaysBounded() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertEquals("", json.decodeFromString(DesktopSettings.serializer(), "{}").appIcon)
        assertEquals("onyx", json.decodeFromString(DesktopSettings.serializer(),
            json.encodeToString(DesktopSettings.serializer(), DesktopSettings(appIcon = "onyx"))).appIcon)
        assertEquals(DesktopSettings.MAX_APP_ICON_ID_LENGTH, DesktopSettings(appIcon = " " + "x".repeat(80)).sanitized().appIcon.length)
    }

    @Test
    fun onlineAudioPreferenceStaysOffForExistingSettings() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertFalse(json.decodeFromString(DesktopSettings.serializer(), "{\"preferLocalAudio\":true}").preferOnlineAudio)
    }

    @Test
    fun sidebarButtonAlwaysSwitchesWhatIsOnScreen() {
        assertEquals(SidebarMode.COMPACT, SidebarMode.FOLLOW_WINDOW.toggled(narrowWindow = false))
        assertEquals(SidebarMode.EXPANDED, SidebarMode.FOLLOW_WINDOW.toggled(narrowWindow = true))
        for (narrow in listOf(true, false)) {
            assertEquals(SidebarMode.COMPACT, SidebarMode.COMPACT.toggled(narrow).toggled(narrow))
        }
    }

    @Test
    fun sidebarStaysCompactAfterAnUpdateAndFollowsTheWindowOnANewInstall() {
        val root = Files.createTempDirectory("levyra-sidebar")
        val paths = AppPaths(root)
        try {
            SettingsStore.create(paths).update { it.copy(preferLocalAudio = !it.preferLocalAudio) }
            assertEquals(SidebarMode.FOLLOW_WINDOW, SettingsStore.create(paths).current.sidebarMode)

            Files.writeString(paths.settingsFile, "{\"preferLocalAudio\":true}")
            assertEquals(SidebarMode.COMPACT, SettingsStore.create(paths).current.sidebarMode)

            SettingsStore.create(paths).update { it.copy(sidebarMode = SidebarMode.EXPANDED) }
            assertEquals(SidebarMode.EXPANDED, SettingsStore.create(paths).current.sidebarMode)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun headphoneModeDefaultsOffAndRoundTripsInExistingSettingsJson() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertFalse(json.decodeFromString(DesktopSettings.serializer(), "{}").headphoneSpatializationEnabled)
        val enabled = DesktopSettings(headphoneSpatializationEnabled = true)
        assertTrue(json.decodeFromString(DesktopSettings.serializer(),
            json.encodeToString(DesktopSettings.serializer(), enabled)).headphoneSpatializationEnabled)
    }

    @Test
    fun playlistTrackSortsDefaultEmptyRoundTripAndStayBounded() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertTrue(json.decodeFromString(DesktopSettings.serializer(), "{}").playlistTrackSorts.isEmpty())
        val sorted = DesktopSettings(playlistTrackSorts = mapOf("a" to "TitleAscending", "b" to "NewestFirst"))
        assertEquals(
            sorted.playlistTrackSorts.toList(),
            json.decodeFromString(DesktopSettings.serializer(), json.encodeToString(DesktopSettings.serializer(), sorted))
                .playlistTrackSorts.toList()
        )
        val oversized = DesktopSettings(
            playlistTrackSorts = (0..com.luc4n3x.levyra.domain.MAX_PLAYLIST_TRACK_SORTS).associate { "p$it" to "TitleAscending" } + ("" to "x")
        ).sanitized()
        assertEquals(com.luc4n3x.levyra.domain.MAX_PLAYLIST_TRACK_SORTS, oversized.playlistTrackSorts.size)
        assertFalse("p0" in oversized.playlistTrackSorts)
        assertFalse("" in oversized.playlistTrackSorts)
    }

    @Test
    fun languageChangesChartCountryAndPreservesContentCountry() {
        val original = DesktopSettings(language = AppLanguage.ITALIAN, contentCountry = "IT")
        assertEquals("IT", original.effectiveChartCountry)

        val english = original.withLanguage(AppLanguage.ENGLISH).sanitized()
        assertEquals("US", english.effectiveChartCountry)
        assertEquals("IT", english.contentCountry)

        val manual = english.copy(chartCountry = "de").sanitized()
        assertEquals("DE", manual.effectiveChartCountry)
        assertEquals(manual, manual.withLanguage(AppLanguage.ENGLISH))
    }

    @Test
    fun crossfadeIsSnappedToASupportedStep() {
        assertEquals(0, DesktopSettings.normalizeCrossfade(-500))
        assertEquals(0, DesktopSettings.normalizeCrossfade(500))
        assertEquals(2_000, DesktopSettings.normalizeCrossfade(2_400))
        assertEquals(6_000, DesktopSettings.normalizeCrossfade(5_500))
        assertEquals(12_000, DesktopSettings.normalizeCrossfade(90_000))
        assertEquals(
            4_000,
            DesktopSettings(crossfadeMs = 4_100).sanitized().crossfadeMs
        )
    }

    @Test
    fun audioOutputDeviceIdIsTrimmedAndBounded() {
        val long = "x".repeat(DesktopSettings.MAX_OUTPUT_DEVICE_ID_LENGTH + 40)
        assertEquals(
            "{0.0.0}",
            DesktopSettings(audioOutputDeviceId = "  {0.0.0}  ").sanitized().audioOutputDeviceId
        )
        assertEquals(
            DesktopSettings.MAX_OUTPUT_DEVICE_ID_LENGTH,
            DesktopSettings(audioOutputDeviceId = long).sanitized().audioOutputDeviceId.length
        )
    }

    @Test
    fun languageCatalogMatchesAndroidSupportedLanguages() {
        assertEquals(47, AppLanguage.entries.size)
        assertEquals(
            setOf(
                "en",
                "it",
                "es",
                "fr",
                "de",
                "pt",
                "nl",
                "pl",
                "ro",
                "el",
                "sv",
                "da",
                "cs",
                "uk",
                "ru",
                "tr",
                "ar",
                "zh",
                "ja",
                "ko",
                "hi",
                "id",
                "vi",
                "th",
                "fil",
                "he",
                "fi",
                "et", "pt-BR", "zh-Hant", "hu", "bg", "nb", "ca", "bn", "kk", "sr", "sq", "hr", "sk", "ms", "fa",
                "ur", "ta", "te", "mr", "gu"
            ),
            AppLanguage.entries.map { it.tag }.toSet()
        )
    }

    @Test
    fun legacyLanguageAliasesAreNormalized() {
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("in-ID"))
        assertEquals(AppLanguage.FILIPINO, AppLanguage.fromTag("tl_PH"))
        assertEquals(AppLanguage.HEBREW, AppLanguage.fromTag("iw-IL"))
        assertEquals(AppLanguage.BRAZILIAN_PORTUGUESE, AppLanguage.fromTag("pt_BR"))
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.fromTag("zh-TW"))
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.fromTag("zh-Hant"))
    }

    @Test
    fun rtlLanguagesAreExplicit() {
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertTrue(AppLanguage.HEBREW.isRtl)
        assertTrue(AppLanguage.PERSIAN.isRtl)
        assertTrue(AppLanguage.fromTag("ur-PK").isRtl)
        assertEquals("PK", AppLanguage.fromTag("ur-PK").defaultCountry)
        assertEquals("IN", AppLanguage.fromTag("ta-IN").defaultCountry)
        assertFalse(AppLanguage.TAMIL.isRtl)
        assertFalse(AppLanguage.ITALIAN.isRtl)
    }

    @Test
    fun onboardingDataIsSanitizedWithoutLosingValidChoices() {
        val settings = DesktopSettings(
            language = AppLanguage.ITALIAN,
            contentCountry = " italy ",
            displayName = "  Luca  ",
            selectedTasteIds = setOf("HITS", "rap", "invalid"),
            onboardingCompleted = true,
            volume = 150
        ).sanitized()

        assertEquals("IT", settings.contentCountry)
        assertEquals("Luca", settings.displayName)
        assertEquals(setOf("hits", "rap"), settings.selectedTasteIds)
        assertTrue(settings.onboardingCompleted)
        assertEquals(100, settings.volume)
    }

    @Test
    fun playbackSpeedStaysInsideTheEngineRange() {
        assertEquals(DesktopSettings.MAX_SPEED, DesktopSettings.normalizeSpeed(4f), 0.001f)
        assertEquals(DesktopSettings.MIN_SPEED, DesktopSettings.normalizeSpeed(0.1f), 0.001f)
        assertEquals(DesktopSettings.DEFAULT_SPEED, DesktopSettings.normalizeSpeed(Float.NaN), 0.001f)
        assertEquals(1.25f, DesktopSettings.normalizeSpeed(1.25f), 0.001f)
        assertEquals(1.5f, DesktopSettings(playbackSpeed = 1.5f).sanitized().playbackSpeed, 0.001f)
        assertEquals(
            DesktopSettings.MAX_SPEED,
            DesktopSettings(playbackSpeed = 9f).sanitized().playbackSpeed,
            0.001f
        )
    }

    @Test
    fun speedStepsStayInsideTheSupportedRange() {
        assertTrue(
            DesktopSettings.SPEED_STEPS.all { step ->
                step >= DesktopSettings.MIN_SPEED && step <= DesktopSettings.MAX_SPEED
            }
        )
        assertTrue(DesktopSettings.DEFAULT_SPEED in DesktopSettings.SPEED_STEPS)
    }

    @Test
    fun desktopPowerFeaturesAreOnByDefault() {
        val settings = DesktopSettings()

        assertTrue(settings.preloadNextTrack)
        assertTrue(settings.globalMediaKeys)
        assertTrue(settings.customTitleBar)
        assertFalse(settings.waveformSeekBar)
        assertFalse(settings.preferLocalAudio)
        assertFalse(settings.preferOnlineAudio)
        assertEquals(DesktopSettings.DEFAULT_SPEED, settings.playbackSpeed, 0.001f)
    }

    @Test
    fun blankCountryFallsBackToLanguageCountry() {
        val settings = DesktopSettings(
            language = AppLanguage.JAPANESE,
            contentCountry = ""
        ).sanitized()

        assertEquals("JP", settings.contentCountry)
    }

    @Test
    fun termsAcceptanceDefaultsToUnacceptedForExistingSettingsJson() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertEquals(0, json.decodeFromString(DesktopSettings.serializer(), "{\"onboardingCompleted\":true}").termsAcceptedVersion)
        assertEquals(1, json.decodeFromString(DesktopSettings.serializer(), "{\"termsAcceptedVersion\":1}").termsAcceptedVersion)
        assertEquals(1, DesktopSettings(termsAcceptedVersion = 1).sanitized().termsAcceptedVersion)
    }

    @Test
    fun listEntranceDefaultsToTodayAndUnknownStylesFallBack() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val legacy = json.decodeFromString(DesktopSettings.serializer(), "{}")
        assertEquals("default", legacy.listEntrance)
        assertFalse(legacy.listEntranceOnlyFirst)
        val chosen = DesktopSettings(listEntrance = "from_right", listEntranceOnlyFirst = true)
        val restored = json.decodeFromString(DesktopSettings.serializer(), json.encodeToString(DesktopSettings.serializer(), chosen))
        assertEquals("from_right", restored.sanitized().listEntrance)
        assertTrue(restored.listEntranceOnlyFirst)
        assertEquals("default", DesktopSettings(listEntrance = "sparkle").sanitized().listEntrance)
    }

    @Test
    fun animationSettingsDefaultToTodayAndRoundTrip() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val legacy = json.decodeFromString(DesktopSettings.serializer(), "{\"listEntrance\":\"fade\"}")
        assertTrue(legacy.animationsEnabled)
        assertEquals(1f, legacy.animationSpeed)
        val chosen = DesktopSettings(animationsEnabled = false, animationSpeed = 1.75f)
        val restored = json.decodeFromString(DesktopSettings.serializer(), json.encodeToString(DesktopSettings.serializer(), chosen))
        assertFalse(restored.animationsEnabled)
        assertEquals(1.75f, restored.animationSpeed)
        assertEquals(2f, DesktopSettings(animationSpeed = 30f).sanitized().animationSpeed)
        assertEquals(1f, DesktopSettings(animationSpeed = Float.NaN).sanitized().animationSpeed)
    }
}
