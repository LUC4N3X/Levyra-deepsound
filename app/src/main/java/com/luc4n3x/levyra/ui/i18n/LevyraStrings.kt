package com.luc4n3x.levyra.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.luc4n3x.levyra.domain.DOWNLOAD_QUALITY_UNAVAILABLE
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.domain.LyricsProviderId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

class LevyraStrings private constructor(
    val code: String,
    private val pack: LevyraL10nPack
) {
    internal fun value(key: String): String = pack[xmlKeyFor(key)]
    internal val entryKeys: Set<String> get() = allRequiredKeys
    private fun directionalValue(value: String): String {
        val clean = value.trim()
        return if (LevyraLanguageCatalog.isRtl(code) && clean.isNotBlank()) "\u2068$clean\u2069" else clean
    }

    val smartOffline: LevyraSmartOfflineCopy
        get() = LevyraSmartOfflineCopy(
            title = value("smartOfflineTitle"),
            subtitle = value("smartOfflineSubtitle"),
            enabled = value("smartOfflineEnabled"),
            enabledSubtitle = value("smartOfflineEnabledSubtitle"),
            storageLimit = value("smartOfflineStorageLimit"),
            storageLimitSubtitle = value("smartOfflineStorageLimitSubtitle"),
            custom = value("smartOfflineCustom"),
            customStorage = value("smartOfflineCustomStorage"),
            customStorageSubtitle = value("smartOfflineCustomStorageSubtitle"),
            megabytes = value("smartOfflineMegabytes"),
            wifiOnly = value("smartOfflineWifiOnly"),
            wifiOnlySubtitle = value("smartOfflineWifiOnlySubtitle"),
            chargingOnly = value("smartOfflineChargingOnly"),
            chargingOnlySubtitle = value("smartOfflineChargingOnlySubtitle"),
            preferFavorites = value("smartOfflinePreferFavorites"),
            preferFavoritesSubtitle = value("smartOfflinePreferFavoritesSubtitle"),
            excludedArtists = value("smartOfflineExcludedArtists"),
            excludedArtistsSubtitle = value("smartOfflineExcludedArtistsSubtitle"),
            excludedPlaylists = value("smartOfflineExcludedPlaylists"),
            excludedPlaylistsSubtitle = value("smartOfflineExcludedPlaylistsSubtitle"),
            commaSeparatedHint = value("smartOfflineCommaSeparatedHint"),
            save = value("smartOfflineSave"),
            refresh = value("smartOfflineRefresh"),
            refreshSubtitle = value("smartOfflineRefreshSubtitle"),
            updatedToday = value("smartOfflineUpdatedToday"),
            neverUpdated = value("smartOfflineNeverUpdated"),
            protectedManual = value("smartOfflineProtectedManual")
        )

    fun formatSmartOfflineUpdatedAt(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        if (timestamp <= 0L) return smartOffline.neverUpdated
        val zone = ZoneId.systemDefault()
        val updatedDay = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        if (updatedDay == today) return smartOffline.updatedToday
        val date = updatedDay.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(code))
        )
        val safeDate = if (LevyraLanguageCatalog.isRtl(code)) "\u2068$date\u2069" else date
        return value("smartOfflineUpdatedDatePattern").replace("{date}", safeDate)
    }

    val librarySortBy: String get() = value("librarySortBy")
    val librarySortDirection: String get() = value("librarySortDirection")
    val librarySortNewestFirst: String get() = value("librarySortNewestFirst")
    val librarySortOldestFirst: String get() = value("librarySortOldestFirst")
    val librarySortLongestFirst: String get() = value("librarySortLongestFirst")
    val librarySortShortestFirst: String get() = value("librarySortShortestFirst")
    val librarySortAscending: String get() = value("librarySortAscending")
    val librarySortDescending: String get() = value("librarySortDescending")
    val librarySortCustomOrder: String get() = value("librarySortCustomOrder")
    val ambientMode: String get() = value("ambientMode")
    val ambientModeSubtitle: String get() = value("ambientModeSubtitle")
    val ambientOpen: String get() = value("ambientOpen")
    val ambientExit: String get() = value("ambientExit")
    val ambientSettingsTitle: String get() = value("ambientSettingsTitle")
    val ambientBrightness: String get() = value("ambientBrightness")
    val ambientAutoDim: String get() = value("ambientAutoDim")
    val ambientPixelShift: String get() = value("ambientPixelShift")
    val ambientProximityBlackout: String get() = value("ambientProximityBlackout")
    val ambientShowLyrics: String get() = value("ambientShowLyrics")
    val ambientShowCanvas: String get() = value("ambientShowCanvas")
    val ambientNothingPlaying: String get() = value("ambientNothingPlaying")
    val ambientLayout: String get() = value("ambientLayout")
    val ambientLayoutSubtitle: String get() = value("ambientLayoutSubtitle")
    val ambientShowClockSubtitle: String get() = value("ambientShowClockSubtitle")
    val ambientShowTitleSubtitle: String get() = value("ambientShowTitleSubtitle")
    val ambientShowProgressSubtitle: String get() = value("ambientShowProgressSubtitle")
    val ambientAmoledBlackSubtitle: String get() = value("ambientAmoledBlackSubtitle")
    val ambientModeMinimal: String get() = value("ambientModeMinimal")
    val ambientModeArtwork: String get() = value("ambientModeArtwork")
    val ambientModeSpotlight: String get() = value("ambientModeSpotlight")
    val ambientModeLyrics: String get() = value("ambientModeLyrics")
    val ambientShowClock: String get() = value("ambientShowClock")
    val ambientShowTitle: String get() = value("ambientShowTitle")
    val ambientShowProgress: String get() = value("ambientShowProgress")
    val ambientAmoledBlack: String get() = value("ambientAmoledBlack")
    val themeStudio: String get() = value("themeStudio")
    val themeStudioSubtitle: String get() = value("themeStudioSubtitle")
    val themeStudioPreview: String get() = value("themeStudioPreview")
    val themeAccent: String get() = value("themeAccent")
    val themeAccentFromPreset: String get() = value("themeAccentFromPreset")
    val themeAccentBlue: String get() = value("themeAccentBlue")
    val themeAccentGreen: String get() = value("themeAccentGreen")
    val themeAccentIndigo: String get() = value("themeAccentIndigo")
    val themeAccentOrange: String get() = value("themeAccentOrange")
    val themeAccentPink: String get() = value("themeAccentPink")
    val themeAccentCyan: String get() = value("themeAccentCyan")
    val themeAccentPurple: String get() = value("themeAccentPurple")
    val themeAccentYellow: String get() = value("themeAccentYellow")
    val lyricsStudio: String get() = value("lyricsStudio")
    val lyricsStudioSubtitle: String get() = value("lyricsStudioSubtitle")
    val lyricsStudioPresets: String get() = value("lyricsStudioPresets")
    val lyricsStyleOriginal: String get() = value("lyricsStyleOriginal")
    val lyricsStyleOriginalDesc: String get() = value("lyricsStyleOriginalDesc")
    val lyricsStyleExpressive: String get() = value("lyricsStyleExpressive")
    val lyricsStyleExpressiveDesc: String get() = value("lyricsStyleExpressiveDesc")
    val lyricsStyleMinimal: String get() = value("lyricsStyleMinimal")
    val lyricsStyleMinimalDesc: String get() = value("lyricsStyleMinimalDesc")
    val lyricsStyleFocus: String get() = value("lyricsStyleFocus")
    val lyricsStyleFocusDesc: String get() = value("lyricsStyleFocusDesc")
    val lyricsStyleCinematic: String get() = value("lyricsStyleCinematic")
    val lyricsStyleCinematicDesc: String get() = value("lyricsStyleCinematicDesc")
    val lyricsStudioTypography: String get() = value("lyricsStudioTypography")
    val lyricsStudioFont: String get() = value("lyricsStudioFont")
    val lyricsStudioTextSize: String get() = value("lyricsStudioTextSize")
    val lyricsStudioFontWeight: String get() = value("lyricsStudioFontWeight")
    val lyricsStudioAlignment: String get() = value("lyricsStudioAlignment")
    val lyricsStudioLineSpacing: String get() = value("lyricsStudioLineSpacing")
    val lyricsStudioInactiveScale: String get() = value("lyricsStudioInactiveScale")
    val lyricsStudioColors: String get() = value("lyricsStudioColors")
    val lyricsStudioActiveColor: String get() = value("lyricsStudioActiveColor")
    val lyricsStudioColorWhite: String get() = value("lyricsStudioColorWhite")
    val lyricsStudioColorAuto: String get() = value("lyricsStudioColorAuto")
    val lyricsStudioColorCustom: String get() = value("lyricsStudioColorCustom")
    val lyricsStudioInactiveOpacity: String get() = value("lyricsStudioInactiveOpacity")
    val lyricsStudioEffects: String get() = value("lyricsStudioEffects")
    val lyricsStudioGlow: String get() = value("lyricsStudioGlow")
    val lyricsStudioGlowOff: String get() = value("lyricsStudioGlowOff")
    val lyricsStudioGlowSubtle: String get() = value("lyricsStudioGlowSubtle")
    val lyricsStudioGlowVibrant: String get() = value("lyricsStudioGlowVibrant")
    val lyricsStudioWordKaraoke: String get() = value("lyricsStudioWordKaraoke")
    val lyricsStudioWordKaraokeSubtitle: String get() = value("lyricsStudioWordKaraokeSubtitle")
    val lyricsStudioDepthBlur: String get() = value("lyricsStudioDepthBlur")
    val lyricsStudioDepthBlurSubtitle: String get() = value("lyricsStudioDepthBlurSubtitle")
    val lyricsStudioBackground: String get() = value("lyricsStudioBackground")
    val lyricsStudioBgOriginal: String get() = value("lyricsStudioBgOriginal")
    val lyricsStudioBgSolid: String get() = value("lyricsStudioBgSolid")
    val lyricsStudioBgAmoled: String get() = value("lyricsStudioBgAmoled")
    val lyricsStudioBgGradient: String get() = value("lyricsStudioBgGradient")
    val lyricsStudioBgBlurredArtwork: String get() = value("lyricsStudioBgBlurredArtwork")
    val lyricsStudioBgCinematic: String get() = value("lyricsStudioBgCinematic")
    val lyricsStudioReset: String get() = value("lyricsStudioReset")
    val lyricsStudioResetConfirm: String get() = value("lyricsStudioResetConfirm")
    val lyricsStudioPreview: String get() = value("lyricsStudioPreview")
    val lyricsStudioAlignStart: String get() = value("lyricsStudioAlignStart")
    val lyricsStudioAlignCenter: String get() = value("lyricsStudioAlignCenter")
    val lyricsStudioAlignEnd: String get() = value("lyricsStudioAlignEnd")
    val lyricsStudioSizeCompact: String get() = value("lyricsStudioSizeCompact")
    val lyricsStudioSizeStandard: String get() = value("lyricsStudioSizeStandard")
    val lyricsStudioSizeLarge: String get() = value("lyricsStudioSizeLarge")
    val lyricsStudioSizeExtraLarge: String get() = value("lyricsStudioSizeExtraLarge")
    val lyricsStudioWeightMedium: String get() = value("lyricsStudioWeightMedium")
    val lyricsFontsTitle: String get() = value("lyricsFontsTitle")
    val lyricsFontsHint: String get() = value("lyricsFontsHint")
    val lyricsFontsImport: String get() = value("lyricsFontsImport")
    val lyricsFontsImporting: String get() = value("lyricsFontsImporting")
    val lyricsFontsImported: String get() = value("lyricsFontsImported")
    val lyricsFontsReplaced: String get() = value("lyricsFontsReplaced")
    val lyricsFontsInvalid: String get() = value("lyricsFontsInvalid")
    val lyricsFontsTooLarge: String get() = value("lyricsFontsTooLarge")
    val lyricsFontsLibraryFull: String get() = value("lyricsFontsLibraryFull")
    val lyricsFontsFailed: String get() = value("lyricsFontsFailed")
    val lyricsFontsUnavailable: String get() = value("lyricsFontsUnavailable")
    val lyricsFontsVariable: String get() = value("lyricsFontsVariable")
    val lyricsFontsRename: String get() = value("lyricsFontsRename")
    val lyricsFontsReplace: String get() = value("lyricsFontsReplace")
    val lyricsFontsDeleteTitle: String get() = value("lyricsFontsDeleteTitle")
    val lyricsFontsDeleteBody: String get() = value("lyricsFontsDeleteBody")
    val lyricsFontsName: String get() = value("lyricsFontsName")
    val lyricsFontsOptions: String get() = value("lyricsFontsOptions")
    val lyricsStudioSizeHuge: String get() = value("lyricsStudioSizeHuge")
    val lyricsStudioWeightSemiBold: String get() = value("lyricsStudioWeightSemiBold")
    val lyricsStudioWeightBold: String get() = value("lyricsStudioWeightBold")
    val lyricsStudioWeightExtraBold: String get() = value("lyricsStudioWeightExtraBold")
    val lyricsStudioWeightBlack: String get() = value("lyricsStudioWeightBlack")
    val lyricsStudioSpacingCompact: String get() = value("lyricsStudioSpacingCompact")
    val lyricsStudioSpacingStandard: String get() = value("lyricsStudioSpacingStandard")
    val lyricsStudioSpacingRelaxed: String get() = value("lyricsStudioSpacingRelaxed")
    val lyricsStudioSpacingSpacious: String get() = value("lyricsStudioSpacingSpacious")
    val playerVisualMode: String get() = value("playerVisualMode")
    val playerVisualModeSubtitle: String get() = value("playerVisualModeSubtitle")
    val playerDeck: String get() = value("playerDeck")
    val playerDeckSubtitle: String get() = value("playerDeckSubtitle")
    val playerDeckExpressive: String get() = value("playerDeckExpressive")
    val playerDeckPulse: String get() = value("playerDeckPulse")
    val playerDeckImmersiveHint: String get() = value("playerDeckImmersiveHint")
    val playerDeckCardHint: String get() = value("playerDeckCardHint")
    val playerDeckArtworkHint: String get() = value("playerDeckArtworkHint")
    val playerDeckExpressiveHint: String get() = value("playerDeckExpressiveHint")
    val playerDeckPulseHint: String get() = value("playerDeckPulseHint")
    val playerDeckStack: String get() = value("playerDeckStack")
    val playerDeckStackHint: String get() = value("playerDeckStackHint")
    val playerDeckFolio: String get() = value("playerDeckFolio")
    val playerDeckFolioHint: String get() = value("playerDeckFolioHint")
    val playerDeckFlow: String get() = value("playerDeckFlow")
    val playerGoogleCast: String get() = value("playerGoogleCast")
    val playerDeckFlowHint: String get() = value("playerDeckFlowHint")
    val playerDeckEmber: String get() = value("playerDeckEmber")
    val playerDeckEmberHint: String get() = value("playerDeckEmberHint")
    val removeDownloadPrompt: String get() = LevyraDownloadRemovalStrings.prompt(code)
    internal val downloadQuality: DownloadQualityCopy get() = LevyraDownloadQualityStrings.forCode(code)
    val playerDeckDefaultBadge: String get() = value("playerDeckDefaultBadge")
    val playerDeckLandscapeNote: String get() = value("playerDeckLandscapeNote")
    val playlistStudio: String get() = value("playlistStudio")
    val playlistStudioNew: String get() = value("playlistStudioNew")
    val playlistStudioEdit: String get() = value("playlistStudioEdit")
    val playlistStudioOpen: String get() = value("playlistStudioOpen")
    val playlistStudioNameHint: String get() = value("playlistStudioNameHint")
    val playlistStudioNameRequired: String get() = value("playlistStudioNameRequired")
    val playlistStudioCover: String get() = value("playlistStudioCover")
    val playlistStudioCoverCurrent: String get() = value("playlistStudioCoverCurrent")
    val playlistStudioCoverAutomatic: String get() = value("playlistStudioCoverAutomatic")
    val playlistStudioCoverArtwork: String get() = value("playlistStudioCoverArtwork")
    val playlistStudioCoverMosaic: String get() = value("playlistStudioCoverMosaic")
    val playlistStudioCoverSpotlight: String get() = value("playlistStudioCoverSpotlight")
    val playlistStudioCoverSignal: String get() = value("playlistStudioCoverSignal")
    val playlistStudioCoverPhoto: String get() = value("playlistStudioCoverPhoto")
    val playlistStudioChooseArtwork: String get() = value("playlistStudioChooseArtwork")
    val playlistStudioAddSongs: String get() = value("playlistStudioAddSongs")
    val playlistStudioSearchLibrary: String get() = value("playlistStudioSearchLibrary")
    val playlistStudioInPlaylist: String get() = value("playlistStudioInPlaylist")
    val playlistStudioStateSaved: String get() = value("playlistStudioStateSaved")
    val playlistStudioStateUnsaved: String get() = value("playlistStudioStateUnsaved")
    val playlistStudioStateSaving: String get() = value("playlistStudioStateSaving")
    val playlistStudioStateFailed: String get() = value("playlistStudioStateFailed")
    val playlistStudioRetry: String get() = value("playlistStudioRetry")
    val playlistStudioUndo: String get() = value("playlistStudioUndo")
    val playlistStudioEmptyTitle: String get() = value("playlistStudioEmptyTitle")
    val playlistStudioEmptyBody: String get() = value("playlistStudioEmptyBody")
    val playlistStudioLibraryEmpty: String get() = value("playlistStudioLibraryEmpty")
    val playlistStudioLoading: String get() = value("playlistStudioLoading")
    val playlistStudioDiscardTitle: String get() = value("playlistStudioDiscardTitle")
    val playlistStudioDiscardBody: String get() = value("playlistStudioDiscardBody")
    val playlistStudioDiscard: String get() = value("playlistStudioDiscard")
    val playlistStudioKeepEditing: String get() = value("playlistStudioKeepEditing")
    fun playlistStudioRemoved(title: String): String = value("playlistStudioRemoved").replace("{title}", directionalValue(title))
    fun playlistStudioMoved(title: String): String = value("playlistStudioMoved").replace("{title}", directionalValue(title))
    fun chartMarketTitle(count: Int, country: String): String =
        value("chartMarketTitle").replace("{count}", count.toString()).replace("{country}", directionalValue(country))
    val chartMarketChange: String get() = value("chartMarketChange")
    val chartMarketSheetTitle: String get() = value("chartMarketSheetTitle")
    val chartMarketSearchHint: String get() = value("chartMarketSearchHint")
    val chartMarketSuggested: String get() = value("chartMarketSuggested")
    val chartMarketYourRegion: String get() = value("chartMarketYourRegion")
    val chartMarketAllCountries: String get() = value("chartMarketAllCountries")
    fun chartMarketNoResults(query: String): String =
        value("chartMarketNoResults").replace("{query}", directionalValue(query))
    val homeSoundtrackRadio: String get() = value("homeSoundtrackRadio")
    val profilePhoto: String get() = value("profilePhoto")
    val profilePhotoAddSubtitle: String get() = value("profilePhotoAddSubtitle")
    val profilePhotoChangeSubtitle: String get() = value("profilePhotoChangeSubtitle")
    val profilePhotoRemove: String get() = value("profilePhotoRemove")
    val profilePhotoFailed: String get() = value("profilePhotoFailed")
    val homeSoundtrackTitle: String get() = value("homeSoundtrackTitle")
    val homeSoundtrackTodayTitle: String get() = value("homeSoundtrackTodayTitle")
    fun homeSoundtrackLead(artists: List<String>): String {
        val names = artists.asSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase() }
            .take(3)
            .map(::directionalValue)
            .toList()
        if (names.isEmpty()) return value("homeSoundtrackLeadFallback")
        val joined = if (names.size == 1) {
            names.first()
        } else {
            names.dropLast(1).joinToString(value("homeSoundtrackListSeparator")) +
                value("homeSoundtrackListLastSeparator") + names.last()
        }
        return value("homeSoundtrackLeadArtists").replace("{artists}", joined)
    }
    val mixLab: String get() = value("mixLab")
    val mixLabSubtitle: String get() = value("mixLabSubtitle")
    val mixLabConfigureTitle: String get() = value("mixLabConfigureTitle")
    val mixLabFamiliarity: String get() = value("mixLabFamiliarity")
    val mixLabFamiliarityFavorites: String get() = value("mixLabFamiliarityFavorites")
    val mixLabFamiliarityDiscovery: String get() = value("mixLabFamiliarityDiscovery")
    val mixLabRecency: String get() = value("mixLabRecency")
    val mixLabRecencyClassics: String get() = value("mixLabRecencyClassics")
    val mixLabRecencyNew: String get() = value("mixLabRecencyNew")
    val mixLabDuration: String get() = value("mixLabDuration")
    val mixLabDurationShort: String get() = value("mixLabDurationShort")
    val mixLabDurationMedium: String get() = value("mixLabDurationMedium")
    val mixLabDurationLong: String get() = value("mixLabDurationLong")
    val mixLabDurationAny: String get() = value("mixLabDurationAny")
    val mixLabTrackCount: String get() = value("mixLabTrackCount")
    val mixLabGenres: String get() = value("mixLabGenres")
    val mixLabGenresHint: String get() = value("mixLabGenresHint")
    val mixLabArtists: String get() = value("mixLabArtists")
    val mixLabArtistsHint: String get() = value("mixLabArtistsHint")
    val mixLabMood: String get() = value("mixLabMood")
    val mixLabMoodHint: String get() = value("mixLabMoodHint")
    val mixLabPresets: String get() = value("mixLabPresets")
    val mixLabPresetChill: String get() = value("mixLabPresetChill")
    val mixLabPresetWorkout: String get() = value("mixLabPresetWorkout")
    val mixLabPresetLateNight: String get() = value("mixLabPresetLateNight")
    val mixLabPresetRediscover: String get() = value("mixLabPresetRediscover")
    val mixLabPresetFreshFinds: String get() = value("mixLabPresetFreshFinds")
    val mixLabGenerate: String get() = value("mixLabGenerate")
    val mixLabRegenerate: String get() = value("mixLabRegenerate")
    val mixLabTuneParameters: String get() = value("mixLabTuneParameters")
    val mixLabGenerating: String get() = value("mixLabGenerating")
    val mixLabPreviewTitle: String get() = value("mixLabPreviewTitle")
    fun mixLabPreviewTracks(count: Int): String = value("mixLabPreviewTracks").replace("{count}", count.toString())
    fun mixLabPreviewArtists(count: Int): String = value("mixLabPreviewArtists").replace("{count}", count.toString())
    fun mixLabPreviewFamiliarShare(percent: Int): String = value("mixLabPreviewFamiliarShare").replace("{percent}", percent.toString())
    fun mixLabPreviewDiscoveryShare(percent: Int): String = value("mixLabPreviewDiscoveryShare").replace("{percent}", percent.toString())
    val mixLabPlay: String get() = value("mixLabPlay")
    val mixLabShuffle: String get() = value("mixLabShuffle")
    val mixLabAddToQueue: String get() = value("mixLabAddToQueue")
    val mixLabSaveAsPlaylist: String get() = value("mixLabSaveAsPlaylist")
    val mixLabSaveDialogTitle: String get() = value("mixLabSaveDialogTitle")
    val mixLabSaveDialogNameHint: String get() = value("mixLabSaveDialogNameHint")
    val mixLabSaveConfirm: String get() = value("mixLabSaveConfirm")
    val mixLabSaveCancel: String get() = value("mixLabSaveCancel")
    val mixLabSaveSuccess: String get() = value("mixLabSaveSuccess")
    val mixLabSaveFailed: String get() = value("mixLabSaveFailed")
    val mixLabSaveRetry: String get() = value("mixLabSaveRetry")
    val mixLabErrorTitle: String get() = value("mixLabErrorTitle")
    val mixLabErrorBody: String get() = value("mixLabErrorBody")
    val mixLabErrorRetry: String get() = value("mixLabErrorRetry")
    val mixLabEmptyArtists: String get() = value("mixLabEmptyArtists")
    val playerVisualModeArtwork: String get() = value("playerVisualModeArtwork")
    val playerVisualModeCinema: String get() = value("playerVisualModeCinema")
    val playerVisualModeCanvasImmersive: String get() = value("playerVisualModeCanvasImmersive")
    val playerBackground: String get() = value("playerBackground")
    val playerBackgroundSubtitle: String get() = value("playerBackgroundSubtitle")
    val playerBackgroundDynamic: String get() = value("playerBackgroundDynamic")
    val playerBackgroundBlur: String get() = value("playerBackgroundBlur")
    val playerBackgroundDark: String get() = value("playerBackgroundDark")
    val playerBackgroundPureBlack: String get() = value("playerBackgroundPureBlack")
    val playerBackgroundAurora: String get() = value("playerBackgroundAurora")
    val playerBackgroundGradient: String get() = value("playerBackgroundGradient")
    val playerBackgroundReactiveAura: String get() = value("playerBackgroundReactiveAura")
    val reactiveAuraPresetCalm: String get() = value("reactiveAuraPresetCalm")
    val playerVolumeBar: String get() = value("playerVolumeBar")
    val playerVolumeBarSubtitle: String get() = value("playerVolumeBarSubtitle")
    val reactiveAuraPresetFlow: String get() = value("reactiveAuraPresetFlow")
    val reactiveAuraPresetPulse: String get() = value("reactiveAuraPresetPulse")
    val reactiveAuraIntensity: String get() = value("reactiveAuraIntensity")
    val reactiveAuraRecommended: String get() = value("reactiveAuraRecommended")
    val playerColors: String get() = value("playerColors")
    val playerColorsSubtitle: String get() = value("playerColorsSubtitle")
    val playerColorsDynamic: String get() = value("playerColorsDynamic")
    val playerColorsTheme: String get() = value("playerColorsTheme")
    val playerColorsCustom: String get() = value("playerColorsCustom")
    val playerColorsDynamicHint: String get() = value("playerColorsDynamicHint")
    val playerColorsThemeHint: String get() = value("playerColorsThemeHint")
    val playerColorsCustomHint: String get() = value("playerColorsCustomHint")
    val playerGestureHorizontalSwipe: String get() = value("playerGestureHorizontalSwipe")
    val playerGestureHorizontalSwipeSubtitle: String get() = value("playerGestureHorizontalSwipeSubtitle")
    val playerGestureDoubleTapAction: String get() = value("playerGestureDoubleTapAction")
    val playerGestureDoubleTapActionSubtitle: String get() = value("playerGestureDoubleTapActionSubtitle")
    val playerGestureLongPressAction: String get() = value("playerGestureLongPressAction")
    val playerGestureLongPressActionSubtitle: String get() = value("playerGestureLongPressActionSubtitle")
    val playerGestureVerticalSwipe: String get() = value("playerGestureVerticalSwipe")
    val playerGestureVerticalSwipeSubtitle: String get() = value("playerGestureVerticalSwipeSubtitle")
    val gestureActionSeek: String get() = value("gestureActionSeek")
    val gestureActionPlayPause: String get() = value("gestureActionPlayPause")
    val gestureActionFavorite: String get() = value("gestureActionFavorite")
    val gestureActionQueue: String get() = value("gestureActionQueue")
    val gestureActionLyrics: String get() = value("gestureActionLyrics")
    val gestureActionSpeed: String get() = value("gestureActionSpeed")
    val gestureActionBrightnessVolume: String get() = value("gestureActionBrightnessVolume")
    val gestureActionVolume: String get() = value("gestureActionVolume")
    val gestureActionDisabled: String get() = value("gestureActionDisabled")
    val enterImmersive: String get() = value("enterImmersive")
    val exitImmersive: String get() = value("exitImmersive")
    val forgottenFavorites: String get() = value("forgottenFavorites")
    val forgottenFavoritesSubtitle: String get() = value("forgottenFavoritesSubtitle")
    val excludeArtist: String get() = value("excludeArtist")
    val includeArtist: String get() = value("includeArtist")
    val excludedArtists: String get() = value("excludedArtists")
    val excludedArtistsEmpty: String get() = value("excludedArtistsEmpty")
    val playlistTags: String get() = value("playlistTags")
    val newPlaylistTag: String get() = value("newPlaylistTag")
    val playlistTagName: String get() = value("playlistTagName")
    val editPlaylistTags: String get() = value("editPlaylistTags")
    val filterByTag: String get() = value("filterByTag")
    val playlistTagLimitReached: String get() = value("playlistTagLimitReached")
    val hidePlaylist: String get() = value("hidePlaylist")
    val unhidePlaylist: String get() = value("unhidePlaylist")
    val hiddenPlaylists: String get() = value("hiddenPlaylists")
    val hiddenPlaylistsEmpty: String get() = value("hiddenPlaylistsEmpty")
    val welcomeBadge: String get() = value("welcomeBadge")
    val levyraMix: String get() = value("levyraMix")
    val mixCreate: String get() = value("mixCreate")
    val mixStartRadio: String get() = value("mixStartRadio")
    val mixFamiliarLabel: String get() = value("mixFamiliarLabel")
    val mixDiscoveryLabel: String get() = value("mixDiscoveryLabel")
    val surpriseMe: String get() = value("surpriseMe")
    val saveSelection: String get() = value("saveSelection")
    val mixUnavailable: String get() = value("mixUnavailable")
    val yourSound: String get() = value("yourSound")
    val yourSoundSubtitle: String get() = value("yourSoundSubtitle")
    val dnaPeriodWeek: String get() = value("dnaPeriodWeek")
    val dnaPeriodMonth: String get() = value("dnaPeriodMonth")
    val dnaPeriodHalfYear: String get() = value("dnaPeriodHalfYear")
    val dnaPeriodAll: String get() = value("dnaPeriodAll")
    val dnaDiscovery: String get() = value("dnaDiscovery")
    val dnaRhythm: String get() = value("dnaRhythm")
    val dnaEmpty: String get() = value("dnaEmpty")
    val discoverMore: String get() = value("discoverMore")
    val welcomeTitle: String get() = value("welcomeTitle")
    val languageQuestion: String get() = value("languageQuestion")
    val nameQuestion: String get() = value("nameQuestion")
    val namePlaceholder: String get() = value("namePlaceholder")
    val tasteQuestion: String get() = value("tasteQuestion")
    val skipAndContinue: String get() = value("skipAndContinue")
    val introHeadline: String get() = value("introHeadline")
    val introBody: String get() = value("introBody")
    val introFeatureSound: String get() = value("introFeatureSound")
    val introFeatureLyrics: String get() = value("introFeatureLyrics")
    val introFeatureOffline: String get() = value("introFeatureOffline")
    val introStart: String get() = value("introStart")
    val expandPlayer: String get() = value("expandPlayer")
    val collapsePlayer: String get() = value("collapsePlayer")
    val lyricsFocus: String get() = value("lyricsFocus")
    val startListening: String get() = value("startListening")
    val settings: String get() = value("settings")
    val settingsSubtitle: String get() = value("settingsSubtitle")
    val design: String get() = value("design")
    val playback: String get() = value("playback")
    val preferences: String get() = value("preferences")
    val app: String get() = value("app")
    val animations: String get() = value("animations")
    val animationsSubtitle: String get() = value("animationsSubtitle")
    val motionArtwork: String get() = value("motionArtwork")
    val motionArtworkSubtitle: String get() = value("motionArtworkSubtitle")
    val canvasQuality: String get() = value("canvasQuality")
    val canvasQualitySubtitle: String get() = value("canvasQualitySubtitle")
    val canvasQualityAuto: String get() = value("audioQualityAuto")
    val canvasQualityDataSaver: String get() = value("downloadPresetDataSaver")
    val canvasQualityHigh: String get() = value("audioQualityHigh")
    val canvasSource: String get() = value("canvasSource")
    val canvasSourceSubtitle: String get() = value("canvasSourceSubtitle")
    val canvasSourceCommunity: String get() = value("canvasSourceCommunity")
    val canvasSourceAuto: String get() = value("audioQualityAuto")
    val canvasSourceApple: String get() = "Apple Music"
    val canvasSourceTidal: String get() = "TIDAL"
    val motionArtworkWifiOnly: String get() = value("motionArtworkWifiOnly")
    val motionArtworkWifiOnlySubtitle: String get() = value("motionArtworkWifiOnlySubtitle")
    val sharePlaylist: String get() = value("sharePlaylist")
    val enhanceVideoMetadata: String get() = value("enhanceVideoMetadata")
    val enhanceVideoMetadataSubtitle: String get() = value("enhanceVideoMetadataSubtitle")
    val recognizeMusic: String get() = value("recognizeMusic")
    val dynamicColor: String get() = value("dynamicColor")
    val dynamicColorSubtitle: String get() = value("dynamicColorSubtitle")
    val sponsorBlock: String get() = value("sponsorBlock")
    val sponsorBlockSubtitle: String get() = value("sponsorBlockSubtitle")
    val skipSilence: String get() = value("skipSilence")
    val skipSilenceSubtitle: String get() = value("skipSilenceSubtitle")
    val redoQuestionnaire: String get() = value("redoQuestionnaire")
    val redoQuestionnaireSubtitle: String get() = value("redoQuestionnaireSubtitle")
    val language: String get() = value("language")
    val languageSubtitle: String get() = value("languageSubtitle")
    val home: String get() = value("home")
    val search: String get() = value("search")
    val library: String get() = value("library")
    val player: String get() = value("player")
    val queue: String get() = value("queue")
    val lyrics: String get() = value("lyrics")
    val related: String get() = value("related")
    val song: String get() = value("song")
    val video: String get() = value("video")
    val nowPlaying: String get() = value("nowPlaying")
    val emptyPlayer: String get() = value("emptyPlayer")
    val phoneSpeaker: String get() = value("phoneSpeaker")
    val connected: String get() = value("connected")
    val volume: String get() = value("volume")
    val audioQuality: String get() = value("audioQuality")
    val done: String get() = value("done")
    val queueEmpty: String get() = value("queueEmpty")
    val lyricsUnavailable: String get() = value("lyricsUnavailable")
    val synced: String get() = value("synced")
    val libraryTitle: String get() = value("libraryTitle")
    val librarySubtitle: String get() = value("librarySubtitle")
    val playlists: String get() = value("playlists")
    val newItem: String get() = value("newItem")
    val downloads: String get() = value("downloads")
    val favorites: String get() = value("favorites")
    val recent: String get() = value("recent")
    val quickPicks: String get() = value("quickPicks")
    val play: String get() = value("play")
    val newReleases: String get() = value("newReleases")
    val albumsForYou: String get() = value("albumsForYou")
    val top50Unavailable: String get() = value("top50Unavailable")
    val artists: String get() = value("artists")
    val albumsAndSingles: String get() = value("albumsAndSingles")
    val songs: String get() = value("songs")
    val searchPlaceholder: String get() = value("searchPlaceholder")
    val back: String get() = value("back")
    val clear: String get() = value("clear")
    val voice: String get() = value("voice")
    val createPlaylistHint: String get() = value("createPlaylistHint")
    val selectLanguagePrompt: String get() = value("selectLanguagePrompt")
    val explore: String get() = value("explore")
    val exploreTitle: String get() = value("exploreTitle")
    val exploreSubtitle: String get() = value("exploreSubtitle")
    val exploreMoods: String get() = value("exploreMoods")
    val exploreMoodSection: String get() = value("exploreMoodSection")
    val exploreSamples: String get() = value("exploreSamples")
    val exploreSamplesSubtitle: String get() = value("exploreSamplesSubtitle")
    val exploreSamplesError: String get() = value("exploreSamplesError")
    val exploreSamplesRetry: String get() = value("exploreSamplesRetry")
    val exploreFresh: String get() = value("exploreFresh")
    val freshScopeWorld: String get() = value("freshScopeWorld")
    val freshMomentTitle: String get() = value("freshMomentTitle")
    val exploreNewVideos: String get() = value("exploreNewVideos")
    val exploreEmpty: String get() = value("exploreEmpty")
    val localWaveName: String get() = value("localWaveName")
    val localWaveEmoji: String get() = value("localWaveEmoji")
    val localWaveQuery: String get() = value("localWaveQuery")
    val exploreNewReleases: String get() = value("exploreNewReleases")
    val exploreRapDrill: String get() = value("exploreRapDrill")
    val exploreElectronic: String get() = value("exploreElectronic")
    val explorePopGlobal: String get() = value("explorePopGlobal")
    val exploreRnbSoul: String get() = value("exploreRnbSoul")
    val exploreRockAlt: String get() = value("exploreRockAlt")
    val exploreLatino: String get() = value("exploreLatino")
    val exploreLofiChill: String get() = value("exploreLofiChill")
    val exploreJpopAnime: String get() = value("exploreJpopAnime")
    val exploreAfrobeats: String get() = value("exploreAfrobeats")
    val followArtist: String get() = value("followArtist")
    val followingArtist: String get() = value("followingArtist")
    val releaseRadar: String get() = value("releaseRadar")
    val similarArtists: String get() = value("similarArtists")
    val similarToFollowed: String get() = value("similarToFollowed")
    val theme: String get() = value("theme")
    val themeSubtitle: String get() = value("themeSubtitle")
    val appFont: String get() = pack["core_app_font"]
    val appFontSubtitle: String get() = pack["core_app_font_subtitle"]
    val personalOrbitTitle: String get() = value("personalOrbitTitle")
    val personalOrbitSubtitle: String get() = value("personalOrbitSubtitle")
    val voicesTitle: String get() = value("voicesTitle")
    val voicesSubtitle: String get() = value("voicesSubtitle")
    val totalComments: String get() = value("totalComments")
    val engagement: String get() = value("engagement")
    val commentsLabel: String get() = value("commentsLabel")
    val mostCommentedTracks: String get() = value("mostCommentedTracks")
    val monthlyListeners: String get() = value("monthlyListeners")
    val commentsOverline: String get() = value("commentsOverline")
    val tapToOpenComments: String get() = value("tapToOpenComments")
    val noCommentsAvailable: String get() = value("noCommentsAvailable")
    val commentsDisabledLabel: String get() = value("commentsDisabled")
    val commentsDisabled: String get() = value("commentsDisabled")
    val audioSectionQuality: String get() = value("audioSectionQuality")
    val audioSectionEqualizer: String get() = value("audioSectionEqualizer")
    val audioSectionSpatial: String get() = value("audioSectionSpatial")
    val audioSectionDynamics: String get() = value("audioSectionDynamics")
    val audioSectionEnhancement: String get() = enhancementSectionTitle(code)
    val enhancedAudioTitle: String get() = "Levyra Enhanced Audio"
    val enhancedAudioSubtitle: String get() = enhancedAudioSubtitle(code)
    val audioEfficiencyTitle: String get() = pack["core_audio_efficiency_title"]
    val audioEfficiencySubtitle: String get() = pack["core_audio_efficiency_subtitle"]
    val audioEfficiencyAutomatic: String get() = pack["core_audio_efficiency_automatic"]
    val audioEfficiencyOff: String get() = pack["core_audio_efficiency_off"]
    val audioSectionPlayback: String get() = value("audioSectionPlayback")
    val audioResetEqualizer: String get() = value("audioResetEqualizer")
    val audioPresetCustom: String get() = value("audioPresetCustom")
    val audioBands: String get() = value("audioBands")
    val autoEqImport: String get() = value("autoEqImport")
    val autoEqImportHint: String get() = value("autoEqImportHint")
    val autoEqPickFile: String get() = value("autoEqPickFile")
    val autoEqApply: String get() = value("autoEqApply")
    val autoEqSavePreset: String get() = value("autoEqSavePreset")
    val autoEqPresetName: String get() = value("autoEqPresetName")
    val autoEqInvalidProfile: String get() = value("autoEqInvalidProfile")
    val autoEqInputTooLarge: String get() = value("autoEqInputTooLarge")
    val autoEqAdjustedNotice: String get() = value("autoEqAdjustedNotice")
    val autoEqCatalog: String get() = value("autoEqCatalog")
    val autoEqCatalogHint: String get() = value("autoEqCatalogHint")
    val autoEqCatalogSearch: String get() = value("autoEqCatalogSearch")
    val autoEqCatalogLoading: String get() = value("autoEqCatalogLoading")
    val autoEqCatalogEmpty: String get() = value("autoEqCatalogEmpty")
    val autoEqCatalogUnavailable: String get() = value("autoEqCatalogUnavailable")
    val autoEqCatalogProfileFailed: String get() = value("autoEqCatalogProfileFailed")
    val autoEqCatalogRetry: String get() = value("autoEqCatalogRetry")
    val autoEqCatalogAttribution: String get() = value("autoEqCatalogAttribution")
    val audioEngine: String get() = value("audioEngine")
    val audioEngineSubtitle: String get() = value("audioEngineSubtitle")
    val equalizer: String get() = value("equalizer")
    val equalizerSubtitle: String get() = value("equalizerSubtitle")
    val preset: String get() = value("preset")
    val bassBoost: String get() = value("bassBoost")
    val virtualizer: String get() = value("virtualizer")
    val preamp: String get() = "Preamp"
    val truePeakLimiter: String get() = pack["core_true_peak_limiter"]
    val truePeakLimiterSubtitle: String get() = pack["core_true_peak_limiter_subtitle"]
    val crossfade: String get() = value("crossfade")
    val djSoft: String get() = value("djSoft")
    val replayGain: String get() = value("replayGain")
    val tempo: String get() = value("tempo")
    val pitch: String get() = value("pitch")
    val gapless: String get() = value("gapless")
    val audioOutputAaudio: String get() = value("audioOutputAaudio")
    val audioOutputAaudioSubtitle: String get() = value("audioOutputAaudioSubtitle")
    val restartRequiredTitle: String get() = value("restartRequiredTitle")
    val restartRequiredBody: String get() = value("restartRequiredBody")
    val restartNow: String get() = value("restartNow")
    val later: String get() = value("later")
    val audioQualityAuto: String get() = value("audioQualityAuto")
    val audioQualityHigh: String get() = value("audioQualityHigh")
    val audioQualityLow: String get() = value("audioQualityLow")
    val alternativeAudioTitle: String get() = value("alternativeAudioTitle")
    val alternativeAudioSubtitle: String get() = value("alternativeAudioSubtitle")
    val alternativeAudioOff: String get() = value("alternativeAudioOff")
    val alternativeAudioAutomatic: String get() = value("alternativeAudioAutomatic")
    val alternativeAudioPrefer320: String get() = value("alternativeAudioPrefer320")
    val alternativeAudioPreferLossless: String get() = value("alternativeAudioPreferLossless")
    val qobuzAudioSubtitle: String get() = value("qobuzAudioSubtitle")
    val settingsSearchPlaceholder: String get() = value("settingsSearchPlaceholder")
    val settingsSearchEmpty: String get() = value("settingsSearchEmpty")
    val pulseSectionBand: String get() = value("pulseSectionBand")
    val pulseTitle: String get() = value("pulseTitle")
    val pulseSubtitle: String get() = value("pulseSubtitle")
    val followedArtistsTitle: String get() = value("followedArtistsTitle")
    val followedArtistsSubtitle: String get() = value("followedArtistsSubtitle")
    val listeningHistoryEmptyTitle: String get() = value("listeningHistoryEmptyTitle")
    val listeningHistoryEmptyDetail: String get() = value("listeningHistoryEmptyDetail")
    val pulseMinutes: String get() = value("pulseMinutes")
    val pulseMinuteShort: String get() = value("pulseMinuteShort")
    val pulsePlays: String get() = value("pulsePlays")
    val pulseStreak: String get() = value("pulseStreak")
    val pulseCompletion: String get() = value("pulseCompletion")
    val pulseTopArtists: String get() = value("pulseTopArtists")
    val pulseWeek: String get() = value("pulseWeek")
    val pulsePeakHour: String get() = value("pulsePeakHour")
    val pulseEmpty: String get() = value("pulseEmpty")
    val listeningRecap: String get() = value("listeningRecap")
    val recapSubtitle: String get() = value("recapSubtitle")
    val recapPeriod7Days: String get() = value("recapPeriod7Days")
    val recapPeriod30Days: String get() = value("recapPeriod30Days")
    val recapPeriod365Days: String get() = value("recapPeriod365Days")
    val recapPeriodAllTime: String get() = value("recapPeriodAllTime")
    val topTracksTitle: String get() = value("topTracksTitle")
    val topArtistsTitle: String get() = value("topArtistsTitle")
    val topAlbumsTitle: String get() = value("topAlbumsTitle")
    val highlightsTitle: String get() = value("highlightsTitle")
    val streakHighlight: String get() = value("streakHighlight")
    val favoriteTimeHighlight: String get() = value("favoriteTimeHighlight")
    val mostActiveDayHighlight: String get() = value("mostActiveDayHighlight")
    val replayHighlight: String get() = value("replayHighlight")
    val discoveryHighlight: String get() = value("discoveryHighlight")
    val emptyRecapTitle: String get() = value("emptyRecapTitle")
    val emptyRecapSubtitle: String get() = value("emptyRecapSubtitle")
    val openRecap: String get() = value("openRecap")
    val pulseProPeak: String get() = value("pulseProPeak")
    val pulseProAverage: String get() = value("pulseProAverage")
    val pulseProActivity: String get() = value("pulseProActivity")
    val daypartMorning: String get() = value("daypartMorning")
    val daypartAfternoon: String get() = value("daypartAfternoon")
    val daypartEvening: String get() = value("daypartEvening")
    val daypartNight: String get() = value("daypartNight")
    val recapStreakMax: String get() = value("recapStreakMax")
    val recapUnitDays: String get() = value("recapUnitDays")
    val recapUnitHours: String get() = value("recapUnitHours")
    val recapUnitMinutes: String get() = value("recapUnitMinutes")
    val recapRecentActivity: String get() = value("recapRecentActivity")
    val recapActivityLast30Days: String get() = value("recapActivityLast30Days")
    val recapCompletionRate: String get() = value("recapCompletionRate")
    val recapRepeatLabel: String get() = value("recapRepeatLabel")
    val listeningInsights: String get() = value("listeningInsights")
    val listeningInsightsSubtitle: String get() = value("listeningInsightsSubtitle")
    val insightsPeriod24h: String get() = value("insightsPeriod24h")
    val insightsPeriod7d: String get() = value("insightsPeriod7d")
    val insightsPeriod30d: String get() = value("insightsPeriod30d")
    val insightsPeriod6m: String get() = value("insightsPeriod6m")
    val insightsPeriodAll: String get() = value("insightsPeriodAll")
    val insightsListened: String get() = value("insightsListened")
    val insightsPrevious: String get() = value("insightsPrevious")
    val insightsActivity: String get() = value("insightsActivity")
    val insightsRhythm: String get() = value("insightsRhythm")
    val insightsActiveAround: String get() = value("insightsActiveAround")
    val insightsDiscovery: String get() = value("insightsDiscovery")
    val insightsNewTracks: String get() = value("insightsNewTracks")
    val insightsHistory: String get() = value("insightsHistory")
    val insightsSearchHistory: String get() = value("insightsSearchHistory")
    val insightsToday: String get() = value("insightsToday")
    val insightsYesterday: String get() = value("insightsYesterday")
    val insightsLoadMore: String get() = value("insightsLoadMore")
    val insightsDetailAvailable: String get() = value("insightsDetailAvailable")
    val insightsError: String get() = value("insightsError")
    val insightsEmpty: String get() = value("insightsEmpty")
    val insightsLifetime: String get() = value("insightsLifetime")
    val insightsDetailedTimeline: String get() = value("insightsDetailedTimeline")
    val insightsSessions: String get() = value("insightsSessions")
    val insightsSessionsShort: String get() = value("insightsSessionsShort")
    val insightsSessionAverage: String get() = value("insightsSessionAverage")
    val insightsLongestSession: String get() = value("insightsLongestSession")
    val insightsTopGenres: String get() = value("insightsTopGenres")
    val insightsGenreCoverage: String get() = value("insightsGenreCoverage")
    val listeningHistory: String get() = value("listeningHistory")
    val listeningHistorySubtitle: String get() = value("listeningHistorySubtitle")
    val listeningPrompt: String get() = value("listeningPrompt")
    val voiceSearchUnsupported: String get() = value("voiceSearchUnsupported")
    val musicFiltersComingSoon: String get() = value("musicFiltersComingSoon")
    val recentSearches: String get() = value("recentSearches")
    val actions: String get() = value("actions")
    val removeFromFavorites: String get() = value("removeFromFavorites")
    val addToFavorites: String get() = value("addToFavorites")
    val playNext: String get() = value("playNext")
    val addToQueue: String get() = value("addToQueue")
    val addToPlaylist: String get() = value("addToPlaylist")
    val alreadyOffline: String get() = value("alreadyOffline")
    val download: String get() = value("download")
    val openArtist: String get() = value("openArtist")
    val openAlbum: String get() = value("openAlbum")
    val deleteDownload: String get() = value("deleteDownload")
    val share: String get() = value("share")
    val appUpToDate: String get() = value("appUpToDate")
    val appUpdateCheckFailed: String get() = value("appUpdateCheckFailed")
    fun appUpdateAvailable(version: String): String = value("appUpdateAvailable").replace("{version}", version)
    val shareSong: String get() = value("shareSong")
    val integrations: String get() = value("integrations")
    val apiKeyLabel: String get() = value("apiKeyLabel")
    val sharedSecretLabel: String get() = value("sharedSecretLabel")
    val credentialTokenLabel: String get() = value("credentialTokenLabel")
    val lastFmApprovalHint: String get() = value("lastFmApprovalHint")
    val lastFmConnected: String get() = value("lastFmConnected")
    val subtitlesOff: String get() = value("subtitlesOff")
    val subtitlesLabel: String get() = value("subtitlesLabel")
    val removeFromRecentSearches: String get() = value("removeFromRecentSearches")
    val songOptions: String get() = value("songOptions")
    val goToPlayer: String get() = value("goToPlayer")
    val saveOffline: String get() = value("saveOffline")
    val favorite: String get() = value("favorite")
    val downloaded: String get() = value("downloaded")
    val remove: String get() = value("remove")
    val removeFromPlaylist: String get() = value("removeFromPlaylist")
    val youMightAlsoLike: String get() = value("youMightAlsoLike")
    val topResult: String get() = value("topResult")
    val currentlyPlaying: String get() = value("currentlyPlaying")
    val artistLabel: String get() = value("artistLabel")
    val playNow: String get() = value("playNow")
    val biography: String get() = value("biography")
    val newUpdate: String get() = value("newUpdate")
    val updateDescription: String get() = value("updateDescription")
    val whatsNew: String get() = value("whatsNew")
    val update: String get() = value("update")
    val updateRetry: String get() = value("updateRetry")
    val updateDownloading: String get() = value("updateDownloading")
    val updatePreparing: String get() = value("updatePreparing")
    val updateInstalling: String get() = value("updateInstalling")
    val updateReadyToInstall: String get() = value("updateReadyToInstall")
    val updateFailed: String get() = value("updateFailed")
    val updateAllowInstalls: String get() = value("updateAllowInstalls")
    val updateLinkUnavailable: String get() = value("updateLinkUnavailable")
    val cannotOpenDownload: String get() = value("cannotOpenDownload")
    val externalLinkUnavailable: String get() = value("externalLinkUnavailable")
    val cannotOpenExternalLink: String get() = value("cannotOpenExternalLink")
    val continuousRadio: String get() = value("continuousRadio")
    val continuousRadioSubtitle: String get() = value("continuousRadioSubtitle")
    val artistsLabelPlural: String get() = value("artistsLabelPlural")
    val albumMood: String get() = value("albumMood")
    val openLyricsAnalysis: String get() = value("openLyricsAnalysis")
    val closeLyrics: String get() = value("closeLyrics")
    val lyricsDuet: String get() = value("lyricsDuet")
    val lyricsCinema: String get() = value("lyricsCinema")
    val lyricsPage: String get() = value("lyricsPage")
    val lyricsRomanization: String get() = value("lyricsRomanization")
    val lyricsCompact: String get() = value("lyricsCompact")
    val startRadio: String get() = value("startRadio")
    val selectAll: String get() = value("selectAll")
    val removeFromQueue: String get() = value("removeFromQueue")
    val selectTrack: String get() = value("selectTrack")
    val deselectTrack: String get() = value("deselectTrack")
    val moreLikeThis: String get() = value("moreLikeThis")
    val lessLikeThis: String get() = value("lessLikeThis")
    val playbackDiagnostics: String get() = value("playbackDiagnostics")
    val playbackDiagnosticsSubtitle: String get() = value("playbackDiagnosticsSubtitle")
    val diagnosticsCopyReport: String get() = value("diagnosticsCopyReport")
    val diagnosticsCopied: String get() = value("diagnosticsCopied")
    val diagnosticsPrivacyNote: String get() = value("diagnosticsPrivacyNote")
    val diagnosticsStatusHealthy: String get() = value("diagnosticsStatusHealthy")
    val diagnosticsStatusFallback: String get() = value("diagnosticsStatusFallback")
    val diagnosticsStatusError: String get() = value("diagnosticsStatusError")
    val diagnosticsStatusIdle: String get() = value("diagnosticsStatusIdle")
    val diagnosticsSectionPlayback: String get() = value("diagnosticsSectionPlayback")
    val diagnosticsSectionFormats: String get() = value("diagnosticsSectionFormats")
    val diagnosticsSectionNetwork: String get() = value("diagnosticsSectionNetwork")
    val diagnosticsSectionResolver: String get() = value("diagnosticsSectionResolver")
    val diagnosticsNoPlayback: String get() = value("diagnosticsNoPlayback")
    val changeLyrics: String get() = value("changeLyrics")
    val automaticLyrics: String get() = value("automaticLyrics")
    val selectVerses: String get() = value("selectVerses")
    val copyVerses: String get() = value("copyVerses")
    val shareVerses: String get() = value("shareVerses")
    val shareLyrics: String get() = value("shareLyrics")
    val shareLyricsContinue: String get() = value("shareLyricsContinue")
    val shareLyricsPreviewTitle: String get() = value("shareLyricsPreviewTitle")
    val shareLyricsPreviewDescription: String get() = value("shareLyricsPreviewDescription")
    val shareLyricsStyleArtwork: String get() = value("shareLyricsStyleArtwork")
    val shareLyricsStyleGradient: String get() = value("shareLyricsStyleGradient")
    val shareLyricsStyleMinimal: String get() = value("shareLyricsStyleMinimal")
    val shareLyricsTextOriginal: String get() = value("shareLyricsTextOriginal")
    val shareLyricsTextTranslation: String get() = value("shareLyricsTextTranslation")
    val shareLyricsShareImage: String get() = value("shareLyricsShareImage")
    val receiptTitle: String get() = value("receiptTitle")
    val receiptEntryTitle: String get() = value("receiptEntryTitle")
    val receiptEntrySubtitle: String get() = value("receiptEntrySubtitle")
    val receiptPreviewDescription: String get() = value("receiptPreviewDescription")
    val receiptStyleAurora: String get() = value("receiptStyleAurora")
    val receiptStyleNoir: String get() = value("receiptStyleNoir")
    val receiptStylePaper: String get() = value("receiptStylePaper")
    val receiptMinutesListened: String get() = value("receiptMinutesListened")
    val receiptTopArtist: String get() = value("receiptTopArtist")
    val receiptSaved: String get() = value("receiptSaved")
    val receiptSaveFailed: String get() = value("receiptSaveFailed")
    val receiptEmpty: String get() = value("receiptEmpty")
    val receiptCaption: String get() = value("receiptCaption")
    val wrappedEntryTitle: String get() = value("wrappedEntryTitle")
    val wrappedEntrySubtitle: String get() = value("wrappedEntrySubtitle")
    val wrappedYearInMusic: String get() = value("wrappedYearInMusic")
    val wrappedTapToBegin: String get() = value("wrappedTapToBegin")
    val wrappedMinutesTitle: String get() = value("wrappedMinutesTitle")
    val wrappedMinutesUnit: String get() = value("wrappedMinutesUnit")
    val wrappedHours: String get() = value("wrappedHours")
    val wrappedTrendUp: String get() = value("wrappedTrendUp")
    val wrappedTrendDown: String get() = value("wrappedTrendDown")
    val wrappedArtistTitle: String get() = value("wrappedArtistTitle")
    val wrappedTracksTitle: String get() = value("wrappedTracksTitle")
    val wrappedRhythmTitle: String get() = value("wrappedRhythmTitle")
    val wrappedPeakHour: String get() = value("wrappedPeakHour")
    val wrappedFinaleTitle: String get() = value("wrappedFinaleTitle")
    val wrappedEmpty: String get() = value("wrappedEmpty")
    val wrappedReceiptTitle: String get() = value("wrappedReceiptTitle")
    val shareLyricsPreparing: String get() = value("shareLyricsPreparing")
    val shareLyricsFailed: String get() = value("shareLyricsFailed")
    val shareLyricsLineSelected: String get() = value("shareLyricsLineSelected")
    val shareLyricsLineNotSelected: String get() = value("shareLyricsLineNotSelected")
    val shareLyricsHint: String get() = value("shareLyricsHint")
    val lyricsSyncedStatus: String get() = value("lyricsSyncedStatus")
    val lyricsUnsyncedStatus: String get() = value("lyricsUnsyncedStatus")
    val lyricsSource: String get() = value("lyricsSource")
    val lyricsVersions: String get() = value("lyricsVersions")
    val lyricsSections: String get() = value("lyricsSections")
    val lyricsSectionIntro: String get() = value("lyricsSectionIntro")
    val lyricsSectionVerse: String get() = value("lyricsSectionVerse")
    val lyricsSectionPreChorus: String get() = value("lyricsSectionPreChorus")
    val lyricsSectionChorus: String get() = value("lyricsSectionChorus")
    val lyricsSectionBridge: String get() = value("lyricsSectionBridge")
    val lyricsSectionInstrumental: String get() = value("lyricsSectionInstrumental")
    val lyricsSectionOutro: String get() = value("lyricsSectionOutro")
    val automaticTranslation: String get() = value("automaticTranslation")
    val automaticTranslationSubtitle: String get() = value("automaticTranslationSubtitle")
    val lyricsTranslationWorking: String get() = value("lyricsTranslationWorking")
    val lyricsTranslationDownloadRequired: String get() = value("lyricsTranslationDownloadRequired")
    val lyricsTranslationDownloading: String get() = value("lyricsTranslationDownloading")
    val lyricsTranslationUnavailable: String get() = value("lyricsTranslationUnavailable")
    val lyricsTranslationFailed: String get() = value("lyricsTranslationFailed")
    val atmosphere: String get() = value("atmosphere")
    val themes: String get() = value("themes")
    val chorusDetected: String get() = value("chorusDetected")
    val goToChorus: String get() = value("goToChorus")
    val close: String get() = value("close")
    val artworkPreview: String get() = value("artworkPreview")
    val saveArtwork: String get() = value("saveArtwork")
    val artworkSaved: String get() = value("artworkSaved")
    val artworkSaveFailed: String get() = value("artworkSaveFailed")
    val pulseRhythm: String get() = value("pulseRhythm")
    val lyricsCalibrate: String get() = value("lyricsCalibrate")
    val lyricsOffsetEarlier: String get() = value("lyricsOffsetEarlier")
    val lyricsOffsetLater: String get() = value("lyricsOffsetLater")
    val lyricsOffsetReset: String get() = value("lyricsOffsetReset")
    val playbackTileLabel: String get() = value("playbackTileLabel")
    val playbackPaused: String get() = value("playbackPaused")
    val visualPerformance: String get() = value("visualPerformance")
    val visualPerformanceFull: String get() = value("visualPerformanceFull")
    val visualPerformanceAuto: String get() = value("visualPerformanceAuto")
    val visualPerformanceSmooth: String get() = value("visualPerformanceSmooth")
    val visualPerformanceFullSubtitle: String get() = value("visualPerformanceFullSubtitle")
    val liquidGlass: String get() = value("liquidGlass")
    val liquidGlassSubtitle: String get() = value("liquidGlassSubtitle")
    val immersiveSection: String get() = value("immersiveSection")
    val immersiveHideStatusBar: String get() = value("immersiveHideStatusBar")
    val immersiveHideStatusBarSubtitle: String get() = value("immersiveHideStatusBarSubtitle")
    val immersiveHideNavigationBar: String get() = value("immersiveHideNavigationBar")
    val immersiveHideNavigationBarSubtitle: String get() = value("immersiveHideNavigationBarSubtitle")
    val immersiveFull: String get() = value("immersiveFull")
    val immersiveFullSubtitle: String get() = value("immersiveFullSubtitle")
    val immersiveEverywhere: String get() = value("immersiveEverywhere")
    val immersiveEverywhereSubtitle: String get() = value("immersiveEverywhereSubtitle")
    val musicVideoPreference: String get() = value("musicVideoPreference")
    val musicVideoPreferenceSubtitle: String get() = value("musicVideoPreferenceSubtitle")
    val musicVideoPreferAudio: String get() = value("musicVideoPreferAudio")
    val musicVideoPreferVideo: String get() = value("musicVideoPreferVideo")
    val musicVideoRememberLast: String get() = value("musicVideoRememberLast")
    val musicVideoAutomatic: String get() = value("musicVideoAutomatic")
    val visualPerformanceAutoSubtitle: String get() = value("visualPerformanceAutoSubtitle")
    val visualPerformanceSmoothSubtitle: String get() = value("visualPerformanceSmoothSubtitle")
    val playerLyricsShowArtwork: String get() = value("playerLyricsShowArtwork")
    val playerLyricsOpenFull: String get() = value("playerLyricsOpenFull")
    val playerLyricsSearching: String get() = value("playerLyricsSearching")
    val playerLyricsUnavailable: String get() = value("playerLyricsUnavailable")
    val playbackTileIdle: String get() = value("playbackTileIdle")
    val complete: String get() = value("complete")
    val delete: String get() = value("delete")
    val newPlaylist: String get() = value("newPlaylist")
    val playlistName: String get() = value("playlistName")
    val create: String get() = value("create")
    val cancel: String get() = value("cancel")
    val newPlaylistName: String get() = value("newPlaylistName")
    val createNewPlaylist: String get() = value("createNewPlaylist")
    val createAndAdd: String get() = value("createAndAdd")
    val downloadPlaylist: String get() = value("downloadPlaylist")
    val playAll: String get() = value("playAll")
    val playingFrom: String get() = value("playingFrom")
    val closePlayer: String get() = value("closePlayer")
    val options: String get() = value("options")
    val showLyrics: String get() = value("showLyrics")
    val shuffle: String get() = value("shuffle")
    val previous: String get() = value("previous")
    val next: String get() = value("next")
    val repeat: String get() = value("repeat")
    val persistentQueue: String get() = value("persistentQueue")
    val continueListening: String get() = value("continueListening")
    val favoritesPlain: String get() = value("favoritesPlain")
    val offline: String get() = value("offline")
    val offlineHomeTitle: String get() = value("offlineHomeTitle")
    val offlineHomeMessage: String get() = value("offlineHomeMessage")
    val offlineHomeRetry: String get() = value("offlineHomeRetry")
    val offlineHomeDownloads: String get() = value("offlineHomeDownloads")
    val offlineHomePlaylists: String get() = value("offlineHomePlaylists")
    val offlineHomeFavorites: String get() = value("offlineHomeFavorites")
    val offlineHomeRecent: String get() = value("offlineHomeRecent")
    val homeRemoteUnavailable: String get() = value("homeRemoteUnavailable")
    val homeRemoteEmpty: String get() = value("homeRemoteEmpty")
    val more: String get() = value("more")
    val mix: String get() = value("mix")
    val mixForYou: String get() = value("mixForYou")
    val genres: String get() = value("genres")
    val smartMusicProfile: String get() = value("smartMusicProfile")
    val flow: String get() = value("flow")
    val pictureInPicture: String get() = value("pictureInPicture")
    val discoveryFlow: String get() = value("discoveryFlow")
    val shareDiagnostics: String get() = value("shareDiagnostics")
    val albumUnavailable: String get() = value("albumUnavailable")
    val albumTracksUnavailable: String get() = value("albumTracksUnavailable")
    val albumTracksLoadFailed: String get() = value("albumTracksLoadFailed")
    val showLess: String get() = value("showLess")
    val showMore: String get() = value("showMore")
    val playing: String get() = value("playing")
    val artistProfileUnavailable: String get() = value("artistProfileUnavailable")
    val popularTracks: String get() = value("popularTracks")
    val showAll: String get() = value("showAll")
    val versionLabel: String get() = value("versionLabel")
    val generalImprovements: String get() = value("generalImprovements")
    val historyLabel: String get() = value("historyLabel")
    val undoRemoval: String get() = value("undoRemoval")
    val lyricsAnalysis: String get() = value("lyricsAnalysis")
    val linesLabel: String get() = value("linesLabel")
    val wordsLabel: String get() = value("wordsLabel")
    val localAnalysis: String get() = value("localAnalysis")
    val open: String get() = value("open")
    val newRelease: String get() = value("newRelease")
    val newReleaseSubtitle: String get() = value("newReleaseSubtitle")
    val saved: String get() = value("saved")
    val save: String get() = value("save")
    val noOfflineDownloads: String get() = value("noOfflineDownloads")
    val createFirstPlaylist: String get() = value("createFirstPlaylist")
    val createFirstPlaylistSubtitle: String get() = value("createFirstPlaylistSubtitle")
    val downloadTrackHint: String get() = value("downloadTrackHint")
    val savedTracks: String get() = value("savedTracks")
    val favoritesEmpty: String get() = value("favoritesEmpty")
    val playlistEmpty: String get() = value("playlistEmpty")
    val showPersonalListening: String get() = value("showPersonalListening")
    val showRecentReleases: String get() = value("showRecentReleases")
    val showRecommendedAlbums: String get() = value("showRecommendedAlbums")
    val showDiscoveredArtists: String get() = value("showDiscoveredArtists")
    val showChartsCountry: String get() = value("showChartsCountry")
    val partialDownloadResume: String get() = value("partialDownloadResume")
    val lyricsAnalysisSection: String get() = value("lyricsAnalysisSection")
    val lyricsAnalysisCompact: String get() = value("lyricsAnalysisCompact")
    val lyricsAnalysisCompactSubtitle: String get() = value("lyricsAnalysisCompactSubtitle")
    val videoQuality: String get() = value("videoQuality")
    val videoQualitySubtitle: String get() = value("videoQualitySubtitle")
    val videoQualityAuto: String get() = value("videoQualityAuto")
    val videoQualityAutoSubtitle: String get() = value("videoQualityAutoSubtitle")
    val videoSource: String get() = value("videoSource")
    val videoSourceSubtitle: String get() = value("videoSourceSubtitle")
    val videoSourceOfficial: String get() = value("videoSourceOfficial")
    val videoSourceEmpty: String get() = value("videoSourceEmpty")
    val videoOptions: String get() = value("videoOptions")
    val lyricsProviderPriority: String get() = value("lyricsProviderPriority")
    val lyricsProviderPrioritySubtitle: String get() = value("lyricsProviderPrioritySubtitle")
    val lyricsProviderOrderHint: String get() = value("lyricsProviderOrderHint")
    val lyricsProviderEnabled: String get() = value("lyricsProviderEnabled")
    val lyricsProviderDisabled: String get() = value("lyricsProviderDisabled")
    val lyricsProviderMoveUp: String get() = value("lyricsProviderMoveUp")
    val lyricsProviderMoveDown: String get() = value("lyricsProviderMoveDown")

    fun lyricsProviderName(id: LyricsProviderId): String = when (id) {
        LyricsProviderId.YOUTUBE_MUSIC -> value("lyricsProviderYoutubeMusic")
        LyricsProviderId.LRCLIB_EXACT -> value("lyricsProviderLrclibExact")
        LyricsProviderId.LRCLIB_SEARCH -> value("lyricsProviderLrclibSearch")
        LyricsProviderId.LYRICS_PLUS -> value("lyricsProviderLyricsPlus")
        LyricsProviderId.BINIMUM -> value("lyricsProviderBinimum")
        LyricsProviderId.NETEASE -> "NetEase Cloud Music"
        LyricsProviderId.KUGOU -> "Kugou"
        LyricsProviderId.JIOSAAVN -> "JioSaavn"
        LyricsProviderId.YOUTUBE_TRANSCRIPT -> value("lyricsProviderYoutubeTranscript")
        LyricsProviderId.LYRICS_OVH -> value("lyricsProviderLyricsOvh")
    }
    val createDataBackup: String get() = value("createDataBackup")
    val createDataBackupSubtitle: String get() = value("createDataBackupSubtitle")
    val updateAvailable: String get() = value("updateAvailable")
    val updates: String get() = value("updates")
    val checkingLatestVersion: String get() = value("checkingLatestVersion")
    val latestVersionReady: String get() = value("latestVersionReady")
    val latestInstalled: String get() = value("latestInstalled")
    val checkNewVersions: String get() = value("checkNewVersions")
    val releasePageReady: String get() = value("releasePageReady")
    val installedVersion: String get() = value("installedVersion")
    val openPlayer: String get() = value("openPlayer")
    val searchSongsArtists: String get() = value("searchSongsArtists")
    val songsPlain: String get() = value("songsPlain")
    val shareVia: String get() = value("shareVia")
    val emptySearchPrompt: String get() = value("emptySearchPrompt")
    val cancelDownload: String get() = value("cancelDownload")
    val readAll: String get() = value("readAll")
    val singlesAndEps: String get() = value("singlesAndEps")
    val compilations: String get() = pack["core_compilations"]
    val tapHeartToAdd: String get() = value("tapHeartToAdd")
    val all: String get() = value("all")
    val automaticResume: String get() = value("automaticResume")
    val simultaneousDownloads: String get() = value("simultaneousDownloads")
    val simultaneousDownloadsSubtitle: String get() = value("simultaneousDownloadsSubtitle")
    val backupRestoreSection: String get() = value("backupRestoreSection")
    val automaticBackup: String get() = value("vaultAutomaticBackup")
    val automaticBackupSubtitle: String get() = value("vaultAutomaticBackupSubtitle")
    val backupFrequency: String get() = value("vaultBackupFrequency")
    val backupRetention: String get() = value("vaultBackupRetention")
    val backupChargingOnly: String get() = value("vaultBackupChargingOnly")
    val backupChargingOnlySubtitle: String get() = value("vaultBackupChargingOnlySubtitle")
    fun backupFrequencyLabel(name: String): String = when (name) {
        "Daily" -> value("vaultBackupDaily")
        "Monthly" -> value("vaultBackupMonthly")
        else -> value("vaultBackupWeekly")
    }
    fun backupRetentionLabel(count: Int): String = value("vaultBackupCopies").replace("%d", count.toString())
    val vaultTitle: String get() = value("vaultScreenTitle")
    val vaultSubtitle: String get() = value("vaultSubtitle")
    val backupNow: String get() = value("vaultBackupNow")
    val backupNowSubtitle: String get() = value("vaultBackupNowSubtitle")
    val lastBackup: String get() = value("vaultLastBackup")
    val lastBackupNever: String get() = value("vaultLastBackupNever")
    val backupLocation: String get() = value("vaultBackupLocation")
    val backupLocationSubtitle: String get() = value("vaultBackupLocationSubtitle")
    val backupLocationSafSelected: String get() = value("vaultBackupLocationSafSelected")
    val backupLocationInternal: String get() = value("vaultBackupLocationInternal")
    val backupLocationInternalSubtitle: String get() = value("vaultBackupLocationInternalSubtitle")
    val backupBeforeUpdates: String get() = value("vaultBackupBeforeUpdates")
    val backupBeforeUpdatesSubtitle: String get() = value("vaultBackupBeforeUpdatesSubtitle")
    val manageBackups: String get() = value("vaultManageBackups")
    val manageBackupsSubtitle: String get() = value("vaultManageBackupsSubtitle")
    val vaultBusy: String get() = value("vaultBusy")
    val restorePreviewTitle: String get() = value("vaultRestorePreviewTitle")
    val restorePreviewCompatible: String get() = value("vaultRestorePreviewCompatible")
    val restorePreviewIncompatible: String get() = value("vaultRestorePreviewIncompatible")
    val restorePreviewCreated: String get() = value("vaultRestorePreviewCreated")
    val restorePreviewVersion: String get() = value("vaultRestorePreviewVersion")
    val restorePreviewSize: String get() = value("vaultRestorePreviewSize")
    val restorePreviewContents: String get() = value("vaultRestorePreviewContents")
    val restoreConfirm: String get() = value("vaultRestoreConfirm")
    val restoreConfirmBody: String get() = value("vaultRestoreConfirmBody")
    val preUpdateBackupFailedTitle: String get() = value("vaultPreUpdateBackupFailedTitle")
    val preUpdateBackupFailedBody: String get() = value("vaultPreUpdateBackupFailedBody")
    val preUpdateBackupRetry: String get() = value("vaultPreUpdateBackupRetry")
    val preUpdateBackupContinue: String get() = value("vaultPreUpdateBackupContinue")
    val restoreBackup: String get() = value("restoreBackup")
    val restoreBackupSubtitle: String get() = value("restoreBackupSubtitle")
    val playbackResilienceSection: String get() = value("playbackResilienceSection")
    val exportSafeDiagnostics: String get() = value("exportSafeDiagnostics")
    val batteryUnrestricted: String get() = value("batteryUnrestricted")
    val batteryUnrestrictedSubtitle: String get() = value("batteryUnrestrictedSubtitle")
    val batteryUnrestrictedActive: String get() = value("batteryUnrestrictedActive")
    val downloadQualityPreset: String get() = value("downloadQualityPreset")
    val downloadQualityPresetSubtitle: String get() = value("downloadQualityPresetSubtitle")
    val downloadPresetAutomatic: String get() = value("downloadPresetAutomatic")
    val downloadPresetHighQuality: String get() = value("downloadPresetHighQuality")
    val downloadPresetDataSaver: String get() = value("downloadPresetDataSaver")
    val downloadLocation: String get() = value("downloadLocation")
    val downloadLocationSubtitle: String get() = value("downloadLocationSubtitle")
    val downloadLocationDefault: String get() = value("downloadLocationDefault")
    val downloadLocationReset: String get() = value("downloadLocationReset")
    val downloadLocationResetSubtitle: String get() = value("downloadLocationResetSubtitle")
    val downloadLocationUnavailable: String get() = value("downloadLocationUnavailable")
    val downloadLocationPermissionFailed: String get() = value("downloadLocationPermissionFailed")
    val downloadFolderOrganization: String get() = value("downloadFolderOrganization")
    val downloadFolderOrganizationSubtitle: String get() = value("downloadFolderOrganizationSubtitle")
    val downloadFolderArtist: String get() = value("downloadFolderArtist")
    val downloadFolderArtistAlbum: String get() = value("downloadFolderArtistAlbum")
    val keepScreenOn: String get() = value("keepScreenOn")
    val customLyrics: String get() = value("customLyrics")
    val addCustomLyrics: String get() = value("addCustomLyrics")
    val customLyricsHint: String get() = value("customLyricsHint")
    val customLyricsPaste: String get() = value("customLyricsPaste")
    val customLyricsUnsynced: String get() = value("customLyricsUnsynced")
    val customLyricsInvalid: String get() = value("customLyricsInvalid")
    val customLyricsSkipped: String get() = value("customLyricsSkipped")
    val customLyricsTooLong: String get() = value("customLyricsTooLong")
    val customLyricsRestore: String get() = value("customLyricsRestore")
    val customLyricsRestoreBody: String get() = value("customLyricsRestoreBody")
    val customLyricsFailed: String get() = value("customLyricsFailed")
    val keepScreenOnSubtitle: String get() = value("keepScreenOnSubtitle")
    val downloadSpeedLimit: String get() = value("downloadSpeedLimit")
    val downloadSpeedLimitSubtitle: String get() = value("downloadSpeedLimitSubtitle")
    val downloadSpeedUnlimited: String get() = value("downloadSpeedUnlimited")
    val downloadEmbedMetadata: String get() = value("downloadEmbedMetadata")
    val downloadEmbedMetadataSubtitle: String get() = value("downloadEmbedMetadataSubtitle")
    val downloadEmbedArtwork: String get() = value("downloadEmbedArtwork")
    val downloadEmbedArtworkSubtitle: String get() = value("downloadEmbedArtworkSubtitle")
    val downloadVerifyFile: String get() = value("downloadVerifyFile")
    val downloadVerifyFileSubtitle: String get() = value("downloadVerifyFileSubtitle")
    val downloadSkipDuplicates: String get() = value("downloadSkipDuplicates")
    val downloadSkipDuplicatesSubtitle: String get() = value("downloadSkipDuplicatesSubtitle")
    val trailTitle: String get() = value("trailTitle")
    val trailPlays: String get() = value("trailPlays")
    val trailUnique: String get() = value("trailUnique")
    val trailLastPlayed: String get() = value("trailLastPlayed")
    val statPlays: String get() = value("statPlays")
    val statArtists: String get() = value("statArtists")
    val statTracks: String get() = value("statTracks")

    val levyraSelection: String get() = value("levyraSelection")
    val releasedToday: String get() = value("releasedToday")
    val justReleased: String get() = value("justReleased")
    val chartTrending: String get() = value("chartTrending")
    val selectedForYou: String get() = value("selectedForYou")
    val availableToday: String get() = value("availableToday")
    val releasedThisWeek: String get() = value("releasedThisWeek")
    val popularInCharts: String get() = value("popularInCharts")
    val collectionsTitle: String get() = value("collectionsTitle")
    val collectionsSubtitle: String get() = value("collectionsSubtitle")
    val collectionFresh: String get() = value("collectionFresh")
    val collectionLocal: String get() = value("collectionLocal")
    val collectionWorkout: String get() = value("collectionWorkout")
    val collectionChill: String get() = value("collectionChill")
    val collectionFocus: String get() = value("collectionFocus")
    val collectionParty: String get() = value("collectionParty")
    val collectionRap: String get() = value("collectionRap")
    val collectionPop: String get() = value("collectionPop")
    val collectionDiscovery: String get() = value("collectionDiscovery")
    val collectionCharts: String get() = value("collectionCharts")
    val collectionRepeat: String get() = value("collectionRepeat")
    val collectionThrowback: String get() = value("collectionThrowback")
    val collectionGems: String get() = value("collectionGems")
    val collectionUpdatedToday: String get() = value("collectionUpdatedToday")
    val collectionEditorial: String get() = value("collectionEditorial")
    val generateResolverTrace: String get() = value("generateResolverTrace")
    val safeDiagnosticsSubtitle: String get() = value("safeDiagnosticsSubtitle")
    val check: String get() = value("check")
    val checking: String get() = value("checking")
    val dragToReorder: String get() = value("dragToReorder")
    val homeInterfaceSection: String get() = value("homeInterfaceSection")
    val compactHome: String get() = value("compactHome")
    val compactHomeSubtitle: String get() = value("compactHomeSubtitle")
    val yourOrbitSetting: String get() = value("yourOrbitSetting")
    val voicesSetting: String get() = value("voicesSetting")
    val voicesSettingSubtitle: String get() = value("voicesSettingSubtitle")
    val newReleasesSetting: String get() = value("newReleasesSetting")
    val albumsForYouSetting: String get() = value("albumsForYouSetting")
    val trendingArtists: String get() = value("trendingArtists")
    val top50Charts: String get() = value("top50Charts")
    val mobilePlayerSection: String get() = value("mobilePlayerSection")
    val advancedGestures: String get() = value("advancedGestures")
    val advancedGesturesSubtitle: String get() = value("advancedGesturesSubtitle")
    val pureBlack: String get() = value("pureBlack")
    val pureBlackSubtitle: String get() = value("pureBlackSubtitle")
    val hapticFeedback: String get() = value("hapticFeedback")
    val hapticFeedbackSubtitle: String get() = value("hapticFeedbackSubtitle")
    val doubleTapSeek: String get() = value("doubleTapSeek")
    val doubleTapSeekSubtitle: String get() = value("doubleTapSeekSubtitle")
    val longPress: String get() = value("longPress")
    val longPressSubtitle: String get() = value("longPressSubtitle")
    val downloadEngineSection: String get() = value("downloadEngineSection")
    val wifiOnly: String get() = value("wifiOnly")
    val wifiOnlySubtitle: String get() = value("wifiOnlySubtitle")
    val chargingOnly: String get() = value("chargingOnly")
    val chargingOnlySubtitle: String get() = value("chargingOnlySubtitle")
    val resumeDownload: String get() = value("resumeDownload")
    val pauseDownload: String get() = value("pauseDownload")
    val signedApkReady: String get() = value("signedApkReady")
    val downloadsInProgress: String get() = value("downloadsInProgress")
    val downloadInProgress: String get() = value("downloadInProgress")
    val newAlbums: String get() = value("newAlbums")
    val newSingles: String get() = value("newSingles")
    val newAlbum: String get() = value("newAlbum")
    val downloadsFolder: String get() = value("downloadsFolder")
    val offlineDownloadsPlain: String get() = value("offlineDownloadsPlain")
    val downloadDestination: String get() = value("downloadDestination")
    val downloadDestinationSubtitle: String get() = value("downloadDestinationSubtitle")
    val downloadDestinationPrivate: String get() = value("downloadDestinationPrivate")
    val downloadDestinationPublic: String get() = value("downloadDestinationPublic")
    val downloadSavedIn: String get() = value("downloadSavedIn")
    val offlineSavedForListening: String get() = value("offlineSavedForListening")
    val offlineStorageFull: String get() = value("offlineStorageFull")
    val offlineRestoreFolderAccess: String get() = value("offlineRestoreFolderAccess")
    val offlineFolderAccessMismatch: String get() = value("offlineFolderAccessMismatch")
    val personalPlaylists: String get() = value("personalPlaylists")
    val searchingYouTubeMusic: String get() = value("searchingYouTubeMusic")
    val searchingLyrics: String get() = value("searchingLyrics")
    val pause: String get() = value("pause")
    val newSingle: String get() = value("newSingle")
    val albumsPlain: String get() = value("albumsPlain")
    val albumPlain: String get() = value("albumPlain")
    val singlePlain: String get() = value("singlePlain")
    val playlistsPlain: String get() = value("playlistsPlain")
    val profileActive: String get() = value("profileActive")
    val profileLearning: String get() = value("profileLearning")
    val newBadge: String get() = value("newBadge")
    val brightness: String get() = value("brightness")
    val timer: String get() = value("timer")
    val sleepTimer: String get() = value("sleepTimer")
    val sleepTimerEndOfTrack: String get() = value("sleepTimerEndOfTrack")
    val sleepTimerCancel: String get() = value("sleepTimerCancel")
    val sleepTimerCancelled: String get() = value("sleepTimerCancelled")
    val sleepTimerRemaining: String get() = value("sleepTimerRemaining")
    val recognitionListening: String get() = value("recognitionListening")
    val recognitionProcessing: String get() = value("recognitionProcessing")
    val recognitionTapToListen: String get() = value("recognitionTapToListen")
    val recognitionTitle: String get() = value("recognitionTitle")
    val recognitionSubtitle: String get() = value("recognitionSubtitle")
    val recognitionListenMicrophone: String get() = value("recognitionListenMicrophone")
    val recognitionListenDevice: String get() = value("recognitionListenDevice")
    val recognitionCancelAction: String get() = value("recognitionCancelAction")
    val recognitionNoMatch: String get() = value("recognitionNoMatch")
    val recognitionFailed: String get() = value("recognitionFailed")
    val recognitionPermissionRequired: String get() = value("recognitionPermissionRequired")
    val recognitionUnavailable: String get() = value("recognitionUnavailable")
    val recognitionHistoryEmpty: String get() = value("recognitionHistoryEmpty")
    val recognitionHistoryTitle: String get() = value("recognitionHistoryTitle")
    val recognitionClearHistory: String get() = value("recognitionClearHistory")
    val recognitionCatalogMatch: String get() = value("recognitionCatalogMatch")
    val recognitionCatalogMissing: String get() = value("recognitionCatalogMissing")
    val jamTitle: String get() = value("jamTitle")
    val jamSubtitle: String get() = value("jamSubtitle")
    val jamCreate: String get() = value("jamCreate")
    val jamJoin: String get() = value("jamJoin")
    val jamLeave: String get() = value("jamLeave")
    val jamEnd: String get() = value("jamEnd")
    val jamSessionCode: String get() = value("jamSessionCode")
    val jamCodeHint: String get() = value("jamCodeHint")
    val jamParticipants: String get() = value("jamParticipants")
    val jamPermissions: String get() = value("jamPermissions")
    val jamPermissionHostOnly: String get() = value("jamPermissionHostOnly")
    val jamPermissionAddSongs: String get() = value("jamPermissionAddSongs")
    val jamPermissionCollaborative: String get() = value("jamPermissionCollaborative")
    val jamDisplayName: String get() = value("jamDisplayName")
    val jamRoleHost: String get() = value("jamRoleHost")
    val jamRoleGuest: String get() = value("jamRoleGuest")
    val jamConnecting: String get() = value("jamConnecting")
    val jamDisconnected: String get() = value("jamDisconnected")
    val jamInvalidCode: String get() = value("jamInvalidCode")
    val jamConnectionFailed: String get() = value("jamConnectionFailed")
    val jamNotAuthorized: String get() = value("jamNotAuthorized")
    val jamHostEnded: String get() = value("jamHostEnded")
    val jamLocalNetworkOnly: String get() = value("jamLocalNetworkOnly")
    val jamHostControls: String get() = value("jamHostControls")
    val jamApprovalRequired: String get() = value("jamApprovalRequired")
    val jamApprovalRequiredSubtitle: String get() = value("jamApprovalRequiredSubtitle")
    val jamPendingRequests: String get() = value("jamPendingRequests")
    val jamApprove: String get() = value("jamApprove")
    val jamReject: String get() = value("jamReject")
    val jamKick: String get() = value("jamKick")
    val jamBan: String get() = value("jamBan")
    val jamBannedGuests: String get() = value("jamBannedGuests")
    val jamClearBans: String get() = value("jamClearBans")
    val jamLockSession: String get() = value("jamLockSession")
    val jamLockSessionSubtitle: String get() = value("jamLockSessionSubtitle")
    val jamLocked: String get() = value("jamLocked")
    val jamAwaitingApproval: String get() = value("jamAwaitingApproval")
    val jamRejected: String get() = value("jamRejected")
    val jamBannedMessage: String get() = value("jamBannedMessage")
    val jamSessionLockedMessage: String get() = value("jamSessionLockedMessage")
    val jamSessionFull: String get() = value("jamSessionFull")
    val jamRemovedMessage: String get() = value("jamRemovedMessage")
    val jamNoParticipants: String get() = value("jamNoParticipants")
    val jamYou: String get() = value("jamYou")
    val jamShareInvite: String get() = value("jamShareInvite")
    val networkTitle: String get() = value("networkTitle")
    val networkSubtitle: String get() = value("networkSubtitle")
    val networkDns: String get() = value("networkDns")
    val networkDnsSystem: String get() = value("networkDnsSystem")
    val networkDnsCustom: String get() = value("networkDnsCustom")
    val networkCustomDohUrl: String get() = value("networkCustomDohUrl")
    val networkProxy: String get() = value("networkProxy")
    val networkProxyDisabled: String get() = value("networkProxyDisabled")
    val networkProxyHost: String get() = value("networkProxyHost")
    val networkProxyPort: String get() = value("networkProxyPort")
    val networkProxyAuthentication: String get() = value("networkProxyAuthentication")
    val networkProxyUsername: String get() = value("networkProxyUsername")
    val networkProxyPassword: String get() = value("networkProxyPassword")
    val networkBypassStreams: String get() = value("networkBypassStreams")
    val networkBypassStreamsSubtitle: String get() = value("networkBypassStreamsSubtitle")
    val networkRestrictedCompatibility: String get() = value("networkRestrictedCompatibility")
    val networkRestrictedCompatibilitySubtitle: String get() = value("networkRestrictedCompatibilitySubtitle")
    val networkByeDpi: String get() = value("networkByeDpi")
    val networkByeDpiSubtitle: String get() = value("networkByeDpiSubtitle")
    val networkYoutubeRegionProfile: String get() = value("networkYoutubeRegionProfile")
    val networkYoutubeRegionProfileSubtitle: String get() = value("networkYoutubeRegionProfileSubtitle")
    val networkTest: String get() = value("networkTest")
    val networkTestSuccess: String get() = value("networkTestSuccess")
    val networkTestDnsFailed: String get() = value("networkTestDnsFailed")
    val networkTestProxyAuthFailed: String get() = value("networkTestProxyAuthFailed")
    val networkTestTimeout: String get() = value("networkTestTimeout")
    val networkTestRefused: String get() = value("networkTestRefused")
    val networkTestTls: String get() = value("networkTestTls")
    val networkTestInvalid: String get() = value("networkTestInvalid")
    val networkTestUnknown: String get() = value("networkTestUnknown")
    val networkErrorProxyHost: String get() = value("networkErrorProxyHost")
    val networkErrorProxyPort: String get() = value("networkErrorProxyPort")
    val networkErrorProxyCredentials: String get() = value("networkErrorProxyCredentials")
    val networkErrorDohUrl: String get() = value("networkErrorDohUrl")
    val networkApplied: String get() = value("networkApplied")
    fun formatSleepTimerMinutes(minutes: Int): String {
        val amount = NumberFormat.getIntegerInstance(Locale.forLanguageTag(code))
            .format(minutes.coerceAtLeast(0))
        val unit = pack["core_sleep_timer_minute_unit"]
        val separator = if (translationKey(code, regional = true) in setOf("zh", "ja", "ko")) "" else " "
        return directionalValue("$amount$separator$unit")
    }
    val normalizationShort: String get() = value("normalizationShort")
    val coverAndTags: String get() = value("coverAndTags")
    val madeWithBy: String get() = value("madeWithBy")
    val legalInformation: String get() = settingsFooterLegalInformation(code)
    val activeIndicator: String get() = value("activeIndicator")
    val queueSpaces: String get() = value("queueSpaces")
    val queueSpacesSubtitle: String get() = value("queueSpacesSubtitle")
    val queueSpaceDefaultName: String get() = value("queueSpaceDefaultName")
    val queueSpaceNew: String get() = value("queueSpaceNew")
    val queueSpaceNameHint: String get() = value("queueSpaceNameHint")
    val queueSpaceRename: String get() = value("queueSpaceRename")
    val queueSpaceDuplicate: String get() = value("queueSpaceDuplicate")
    val queueSpaceClear: String get() = value("queueSpaceClear")
    val queueSpaceDelete: String get() = value("queueSpaceDelete")
    val queueSpaceDeleteConfirm: String get() = value("queueSpaceDeleteConfirm")
    val queueSpaceDeleteLast: String get() = value("queueSpaceDeleteLast")
    val queueSpaceAddTo: String get() = value("queueSpaceAddTo")
    val queueSpaceEmpty: String get() = value("queueSpaceEmpty")
    val localOnDevice: String get() = value("localOnDevice")
    val localOnDeviceSubtitle: String get() = value("localOnDeviceSubtitle")
    val localFolders: String get() = value("localFolders")
    val localScanQuick: String get() = value("localScanQuick")
    val localScanFull: String get() = value("localScanFull")
    val localRebuildLevyra: String get() = value("localRebuildLevyra")
    val localScanning: String get() = value("localScanning")
    val localScanFailed: String get() = localScanFailedLocalization(code)
    val localScanUpToDate: String get() = value("localScanUpToDate")
    val localEmpty: String get() = value("localEmpty")
    val localPermissionRequired: String get() = value("localPermissionRequired")
    val localGrantPermission: String get() = value("localGrantPermission")
    val localUnknownArtist: String get() = value("localUnknownArtist")
    val localUnknownAlbum: String get() = value("localUnknownAlbum")
    val localHideFolder: String get() = value("localHideFolder")
    val localShowFolder: String get() = value("localShowFolder")
    val localFileUnavailable: String get() = value("localFileUnavailable")
    val localDuplicatesHidden: String get() = value("localDuplicatesHidden")
    val localFullTagSearchHint: String get() = value("localFullTagSearchHint")
    val localEditTags: String get() = value("localEditTags")
    val localTagEditorTitle: String get() = value("localTagEditorTitle")
    val localTagEditorSubtitle: String get() = value("localTagEditorSubtitle")
    val localTagTitle: String get() = value("localTagTitle")
    val localTagArtist: String get() = value("localTagArtist")
    val localTagAlbum: String get() = value("localTagAlbum")
    val localTagAlbumArtist: String get() = value("localTagAlbumArtist")
    val localTagGenre: String get() = value("localTagGenre")
    val localTagYear: String get() = value("localTagYear")
    val localTagTrack: String get() = value("localTagTrack")
    val localTagDisc: String get() = value("localTagDisc")
    val localTagComposer: String get() = value("localTagComposer")
    val localTagLyricist: String get() = value("localTagLyricist")
    val localTagComment: String get() = value("localTagComment")
    val localTagCopyright: String get() = value("localTagCopyright")
    val localTagCredits: String get() = value("localTagCredits")
    val localTagSave: String get() = value("localTagSave")
    val localTagSaving: String get() = value("localTagSaving")
    val localTagSaved: String get() = value("localTagSaved")
    val localTagWriteFailed: String get() = value("localTagWriteFailed")
    val localTagUnsupported: String get() = value("localTagUnsupported")
    val localTagTooLarge: String get() = value("localTagTooLarge")
    val localTagPermissionDenied: String get() = value("localTagPermissionDenied")
    val localTagArtwork: String get() = value("localTagArtwork")
    val localTagChangeArtwork: String get() = value("localTagChangeArtwork")
    val localTagRemoveArtwork: String get() = value("localTagRemoveArtwork")
    val localTagLyrics: String get() = value("localTagLyrics")
    val localTagFileMissing: String get() = value("localTagFileMissing")
    val localTagNoSpace: String get() = value("localTagNoSpace")
    val localTagArtworkInvalid: String get() = value("localTagArtworkInvalid")
    fun formatReplayPeriod(days: Int): String {
        val value = NumberFormat.getIntegerInstance(Locale.forLanguageTag(code))
            .format(days.coerceAtLeast(0))
        val unit = pack["core_replay_period_day_unit"]
        val compact = LevyraLanguageCatalog.translationCode(code) in setOf("zh", "ja", "ko")
        return directionalValue(if (compact) "$value$unit" else "$value $unit")
    }

    fun formatPlayCount(count: Int): String {
        val formatted = NumberFormat.getIntegerInstance(Locale.forLanguageTag(code))
            .format(count.coerceAtLeast(0))
        return directionalValue("$formatted×")
    }

    fun formatTrackCount(count: Int): String {
        val value = count.coerceAtLeast(0)
        val formattedValue = NumberFormat
            .getIntegerInstance(Locale.forLanguageTag(code))
            .format(value)
        return pack.plural("core_track_count", value).replace("%1\$s", formattedValue)
    }

    fun formatArtists(value: String): String = "$artistsLabelPlural: ${directionalValue(value)}"

    fun formatAlbumMood(value: String): String = "$albumMood: ${directionalValue(value)}"

    fun formatPlayingFrom(source: String): String = "$playingFrom ${directionalValue(source)}"

    fun formatQueueSummary(queueSize: Int, historyCount: Int): String = "${formatTrackCount(queueSize)} · ${historyCount.coerceAtLeast(0)} $historyLabel"

    fun formatQueueSpaceSwitched(name: String): String =
        String.format(value("queueSpaceSwitched"), directionalValue(name))

    fun formatLocalScanSummary(added: Int, updated: Int, unavailable: Int): String = String.format(
        value("localScanSummary"),
        added.coerceAtLeast(0),
        updated.coerceAtLeast(0),
        unavailable.coerceAtLeast(0)
    )

    fun formatLyricsAnalysis(lineCount: Int, wordCount: Int): String = "$linesLabel: ${lineCount.coerceAtLeast(0)} · $wordsLabel: ${wordCount.coerceAtLeast(0)} · $localAnalysis"

    fun formatCancelDownload(title: String): String = "$cancelDownload ${directionalValue(title)}"

    fun formatLatestVersionReady(version: String): String = "${directionalValue("LEVYRA $version")} $latestVersionReady"

    fun formatInstalledVersion(version: String): String = "$installedVersion: ${directionalValue(version)}"

    fun formatDownloadProgress(progress: Int): String =
        String.format(Locale.ROOT, pack["core_download_progress_format"], progress.coerceIn(0, 100))

    fun formatDownloadedTrackCount(count: Int): String {
        val value = count.coerceAtLeast(0)
        val formatted = if (translationKey(code, regional = true) in setOf("pl", "cs", "uk", "ru")) {
            NumberFormat.getIntegerInstance(Locale.forLanguageTag(code)).format(value)
        } else {
            value.toString()
        }
        return pack.plural("core_downloaded_track_count", value).replace("%1\$s", formatted)
    }

    val loadingSharedPlaylist: String get() = pack["core_loading_shared_playlist"]
    val loadingSharedAlbum: String get() = pack["core_loading_shared_album"]
    val loadingSharedArtist: String get() = pack["core_loading_shared_artist"]
    val openingSharedContent: String get() = pack["core_opening_shared_content"]
    val sharedContentUnavailable: String get() = pack["core_shared_content_unavailable"]
    val searchFailed: String get() = pack["core_search_failed"]
    val operationFailed: String get() = pack["core_operation_failed"]

    fun formatNoSearchResults(query: String): String =
        pack["core_no_search_results_format"].replace("%1\$s", directionalValue(query))

    fun formatOfflineExportSaved(
        fileName: String,
        embeddedMetadata: Boolean,
        destination: String = "",
        quality: String = ""
    ): String {
        val prefix = if (destination.isBlank()) {
            offlineSavedForListening
        } else {
            downloadSavedIn.replace("{destination}", directionalValue(destination))
        }
        val named = if (fileName.isBlank()) prefix else "$prefix: ${directionalValue(fileName)}"
        val saved = if (quality.isBlank()) named else "$named · ${directionalValue(quality)}"
        return if (embeddedMetadata) "$saved ($coverAndTags)" else saved
    }

    fun localizeUserError(rawMessage: String?, youtubePlayback: Boolean = false): String {
        val raw = rawMessage?.trim().orEmpty()
        return when {
            raw == DOWNLOAD_QUALITY_UNAVAILABLE -> downloadQuality.qualityLost
            youtubePlayback && (raw.contains("Timed out waiting", ignoreCase = true) ||
                raw.contains("sto aspettando lo stream", ignoreCase = true)) -> pack["core_error_youtube_slow"]
            raw.contains("EXTM3U", ignoreCase = true) ||
                raw.contains("contentIsMalformed", ignoreCase = true) -> pack["core_error_invalid_audio_source"]
            raw.contains("timeout", ignoreCase = true) -> pack["core_error_slow_connection"]
            youtubePlayback && raw.contains("429", ignoreCase = true) -> pack["core_error_youtube_rate_limited"]
            youtubePlayback && (raw.contains("403", ignoreCase = true) ||
                raw.contains("410", ignoreCase = true) ||
                raw.contains("Source error", ignoreCase = true)) -> pack["core_error_youtube_rejected"]
            raw == "offline_storage_full" -> offlineStorageFull
            else -> operationFailed
        }
    }

    fun formatSavedTrackCount(count: Int): String {
        val value = count.coerceAtLeast(0)
        val formatted = if (translationKey(code, regional = true) in setOf("pl", "cs", "uk", "ru")) {
            NumberFormat.getIntegerInstance(Locale.forLanguageTag(code)).format(value)
        } else {
            value.toString()
        }
        return pack.plural("core_saved_track_count", value).replace("%1\$s", formatted)
    }

    fun formatSearchResults(count: Int): String {
        val value = count.coerceAtLeast(0)
        return pack.plural("core_search_results", value).replace("%1\$s", value.toString())
    }

    fun formatGreeting(userName: String, hour: Int): String {
        val dayPart = greetingDayPart(hour)
        val name = userName.trim()
        if (name.isBlank()) return dayPart
        val directionalName = directionalValue(name)
        return when (translationKey(code)) {
            "ar", "ur" -> "$dayPart، $directionalName"
            "he" -> "$dayPart, $directionalName"
            "zh" -> "$dayPart，$directionalName"
            "ja" -> "$directionalName、$dayPart"
            "ko" -> "${directionalName}님, $dayPart"
            else -> "$dayPart, $directionalName"
        }
    }

    fun greetingName(userName: String): String {
        val name = userName.trim()
        if (name.isBlank()) return ""
        val directionalName = directionalValue(name)
        return if (code == "ko") "${directionalName}님" else directionalName
    }

    fun greetingDayPart(hour: Int): String = when (hour.coerceIn(0, 23)) {
        in 5..11 -> pack["core_greeting_morning"]
        in 12..17 -> pack["core_greeting_afternoon"]
        in 18..22 -> pack["core_greeting_evening"]
        else -> pack["core_greeting_night"]
    }

    fun localizeDownloadState(state: String): String {
        val normalized = state.trim().uppercase()
        return when (normalized) {
            "PENDING", "QUEUED", "ENQUEUED" -> pack["core_download_state_queued"]
            "RUNNING", "DOWNLOADING" -> pack["core_download_state_downloading"]
            "PAUSED" -> pack["core_download_state_paused"]
            "FAILED" -> pack["core_download_state_failed"]
            "COMPLETED", "SUCCEEDED", "DONE" -> pack["core_download_state_completed"]
            "CANCELLED", "CANCELED" -> pack["core_download_state_cancelled"]
            else -> normalized.lowercase().replaceFirstChar { it.titlecase() }
        }
    }

    fun formatResumeDownload(title: String): String = "$resumeDownload ${directionalValue(title)}"

    fun formatPauseDownload(title: String): String = "$pauseDownload ${directionalValue(title)}"

    companion object {
        private val requiredKeys = setOf("welcomeBadge", "welcomeTitle", "languageQuestion", "nameQuestion", "namePlaceholder", "tasteQuestion", "skipAndContinue", "startListening", "settings", "settingsSubtitle", "design", "playback", "preferences", "app", "animations", "animationsSubtitle", "dynamicColor", "dynamicColorSubtitle", "sponsorBlock", "sponsorBlockSubtitle", "skipSilence", "skipSilenceSubtitle", "redoQuestionnaire", "redoQuestionnaireSubtitle", "language", "languageSubtitle", "home", "search", "library", "player", "queue", "lyrics", "related", "song", "video", "nowPlaying", "emptyPlayer", "phoneSpeaker", "connected", "volume", "audioQuality", "done", "queueEmpty", "lyricsUnavailable", "synced", "libraryTitle", "librarySubtitle", "playlists", "newItem", "downloads", "favorites", "recent", "quickPicks", "play", "newReleases", "albumsForYou", "top50Unavailable", "artists", "albumsAndSingles", "songs", "searchPlaceholder", "back", "clear", "voice", "createPlaylistHint", "selectLanguagePrompt", "explore", "exploreTitle", "exploreSubtitle", "exploreMoods", "exploreSamples", "exploreSamplesSubtitle", "exploreSamplesError", "exploreSamplesRetry", "exploreFresh", "exploreNewVideos", "exploreEmpty", "localWaveName", "localWaveEmoji", "localWaveQuery", "exploreNewReleases", "exploreRapDrill", "exploreElectronic", "explorePopGlobal", "exploreRnbSoul", "exploreRockAlt", "exploreLatino", "exploreLofiChill", "exploreJpopAnime", "followArtist", "followingArtist", "releaseRadar", "similarArtists", "similarToFollowed", "theme", "themeSubtitle", "personalOrbitTitle", "personalOrbitSubtitle", "voicesTitle", "voicesSubtitle", "totalComments", "engagement", "audioEngine", "audioEngineSubtitle", "equalizer", "equalizerSubtitle", "preset", "bassBoost", "virtualizer", "crossfade", "djSoft", "replayGain", "tempo", "pitch", "gapless", "restartRequiredTitle", "restartRequiredBody", "restartNow", "later", "audioQualityAuto", "audioQualityHigh", "audioQualityLow", "pulseSectionBand", "pulseTitle", "pulseSubtitle", "followedArtistsTitle", "followedArtistsSubtitle", "listeningHistoryEmptyTitle", "listeningHistoryEmptyDetail", "pulseMinutes", "pulseMinuteShort", "pulsePlays", "pulseStreak", "pulseCompletion", "pulseTopArtists", "pulseWeek", "pulsePeakHour", "pulseEmpty", "listeningHistory", "listeningHistorySubtitle", "listeningPrompt", "voiceSearchUnsupported", "musicFiltersComingSoon", "recentSearches", "actions", "removeFromFavorites", "addToFavorites", "playNext", "addToQueue", "addToPlaylist", "alreadyOffline", "download", "openArtist", "openAlbum", "deleteDownload", "share", "shareSong", "removeFromRecentSearches", "songOptions", "goToPlayer", "saveOffline", "favorite", "downloaded", "remove", "youMightAlsoLike", "topResult", "currentlyPlaying", "artistLabel", "playNow", "biography", "newUpdate", "updateDescription", "whatsNew", "update", "updateRetry", "updateDownloading", "updatePreparing", "updateInstalling", "updateReadyToInstall", "updateFailed", "updateAllowInstalls", "updateLinkUnavailable", "cannotOpenDownload", "externalLinkUnavailable", "cannotOpenExternalLink", "continuousRadio", "continuousRadioSubtitle", "artistsLabelPlural", "albumMood", "openLyricsAnalysis", "closeLyrics", "lyricsDuet", "lyricsCinema", "lyricsPage", "lyricsRomanization", "lyricsCompact", "changeLyrics", "automaticLyrics", "selectVerses", "copyVerses", "shareVerses", "lyricsVersions", "lyricsSections", "lyricsSectionIntro", "lyricsSectionVerse", "lyricsSectionPreChorus", "lyricsSectionChorus", "lyricsSectionBridge", "lyricsSectionInstrumental", "lyricsSectionOutro", "automaticTranslation", "automaticTranslationSubtitle", "atmosphere", "themes", "chorusDetected", "goToChorus", "close", "complete", "delete", "newPlaylist", "playlistName", "create", "cancel", "newPlaylistName", "createNewPlaylist", "createAndAdd", "downloadPlaylist", "playAll", "playingFrom", "closePlayer", "options", "showLyrics", "shuffle", "previous", "next", "repeat", "persistentQueue", "continueListening", "favoritesPlain", "offline", "more", "mix", "mixForYou", "genres", "smartMusicProfile", "flow", "pictureInPicture", "discoveryFlow", "shareDiagnostics", "albumUnavailable", "albumTracksUnavailable", "albumTracksLoadFailed", "showLess", "showMore", "playing", "artistProfileUnavailable", "popularTracks", "showAll", "versionLabel", "generalImprovements", "historyLabel", "undoRemoval", "lyricsAnalysis", "linesLabel", "wordsLabel", "localAnalysis", "open", "newRelease", "newReleaseSubtitle", "saved", "save", "noOfflineDownloads", "createFirstPlaylist", "createFirstPlaylistSubtitle", "downloadTrackHint", "savedTracks", "favoritesEmpty", "playlistEmpty", "showPersonalListening", "showRecentReleases", "showRecommendedAlbums", "showDiscoveredArtists", "showChartsCountry", "partialDownloadResume", "lyricsAnalysisSection", "lyricsAnalysisCompact", "lyricsAnalysisCompactSubtitle", "createDataBackup", "createDataBackupSubtitle", "updateAvailable", "updates", "checkingLatestVersion", "latestVersionReady", "latestInstalled", "checkNewVersions", "releasePageReady", "installedVersion", "openPlayer", "searchSongsArtists", "songsPlain", "shareVia", "emptySearchPrompt", "cancelDownload", "readAll", "singlesAndEps", "tapHeartToAdd", "all", "automaticResume", "simultaneousDownloads", "simultaneousDownloadsSubtitle", "backupRestoreSection", "restoreBackup", "restoreBackupSubtitle", "playbackResilienceSection", "exportSafeDiagnostics", "generateResolverTrace", "safeDiagnosticsSubtitle", "check", "checking", "dragToReorder", "homeInterfaceSection", "compactHome", "compactHomeSubtitle", "yourOrbitSetting", "voicesSetting", "voicesSettingSubtitle", "newReleasesSetting", "albumsForYouSetting", "trendingArtists", "top50Charts", "mobilePlayerSection", "advancedGestures", "advancedGesturesSubtitle", "pureBlack", "pureBlackSubtitle", "hapticFeedback", "hapticFeedbackSubtitle", "doubleTapSeek", "doubleTapSeekSubtitle", "longPress", "longPressSubtitle", "downloadEngineSection", "wifiOnly", "wifiOnlySubtitle", "chargingOnly", "chargingOnlySubtitle", "resumeDownload", "pauseDownload", "signedApkReady", "downloadsInProgress", "downloadInProgress", "newAlbums", "newSingles", "newAlbum", "downloadsFolder", "offlineDownloadsPlain", "personalPlaylists", "searchingYouTubeMusic", "searchingLyrics", "pause", "newSingle", "albumsPlain", "albumPlain", "singlePlain", "playlistsPlain", "profileActive", "profileLearning", "newBadge", "brightness", "timer", "normalizationShort", "coverAndTags", "madeWithBy", "activeIndicator", "batteryUnrestricted", "batteryUnrestrictedSubtitle", "batteryUnrestrictedActive", "levyraSelection", "releasedToday", "justReleased", "chartTrending", "selectedForYou", "availableToday", "releasedThisWeek", "popularInCharts", "collectionsTitle", "collectionsSubtitle", "collectionFresh", "collectionLocal", "collectionWorkout", "collectionChill", "collectionFocus", "collectionParty", "collectionRap", "collectionPop", "collectionDiscovery", "collectionUpdatedToday", "collectionEditorial", "collectionCharts", "collectionRepeat", "collectionThrowback", "collectionGems", "downloadQualityPreset", "downloadQualityPresetSubtitle", "downloadPresetAutomatic", "downloadPresetHighQuality", "downloadPresetDataSaver", "downloadFolderOrganization", "downloadFolderOrganizationSubtitle", "downloadFolderArtist", "downloadFolderArtistAlbum", "downloadSpeedLimit", "downloadSpeedLimitSubtitle", "downloadSpeedUnlimited", "downloadEmbedMetadata", "downloadEmbedMetadataSubtitle", "downloadEmbedArtwork", "downloadEmbedArtworkSubtitle", "downloadVerifyFile", "downloadVerifyFileSubtitle", "downloadSkipDuplicates", "downloadSkipDuplicatesSubtitle", "trailTitle", "trailPlays", "trailUnique", "trailLastPlayed", "statPlays", "statArtists", "statTracks", "introHeadline", "introBody", "introFeatureSound", "introFeatureLyrics", "introFeatureOffline", "introStart", "expandPlayer", "collapsePlayer", "lyricsFocus")
        private val motionArtworkKeys = setOf("motionArtwork", "motionArtworkSubtitle")
        private val exploreSectionKeys = setOf("exploreMoodSection", "exploreAfrobeats")
        private val freshCurrentsKeys = setOf("freshScopeWorld", "freshMomentTitle")
        private val audioOutputKeys = setOf("audioOutputAaudio", "audioOutputAaudioSubtitle")
        private val audioKeys = setOf(
            "audioSectionQuality",
            "audioSectionEqualizer",
            "audioSectionSpatial",
            "audioSectionDynamics",
            "audioSectionPlayback",
            "audioResetEqualizer",
            "audioPresetCustom",
            "audioBands"
        )
        private val autoEqKeys = setOf(
            "autoEqImport",
            "autoEqImportHint",
            "autoEqPickFile",
            "autoEqApply",
            "autoEqSavePreset",
            "autoEqPresetName",
            "autoEqInvalidProfile",
            "autoEqInputTooLarge",
            "autoEqAdjustedNotice",
            "autoEqCatalog",
            "autoEqCatalogHint",
            "autoEqCatalogSearch",
            "autoEqCatalogLoading",
            "autoEqCatalogEmpty",
            "autoEqCatalogUnavailable",
            "autoEqCatalogProfileFailed",
            "autoEqCatalogRetry",
            "autoEqCatalogAttribution"
        )
        private val insightKeys = setOf(
            "artworkPreview",
            "saveArtwork",
            "artworkSaved",
            "artworkSaveFailed",
            "pulseRhythm",
            "lyricsCalibrate"
        )

        private val lyricsOffsetKeys = setOf(
            "lyricsOffsetEarlier",
            "lyricsOffsetLater",
            "lyricsOffsetReset"
        )

        private val lyricsTranslationStatusKeys = setOf(
            "lyricsTranslationWorking",
            "lyricsTranslationDownloadRequired",
            "lyricsTranslationDownloading",
            "lyricsTranslationUnavailable",
            "lyricsTranslationFailed"
        )

        private val playbackTileKeys = setOf(
            "playbackTileLabel",
            "playbackPaused",
            "playbackTileIdle"
        )

        private val canvasKeys = setOf(
            "canvasQuality",
            "canvasQualitySubtitle",
            "canvasSource",
            "canvasSourceSubtitle",
            "canvasSourceCommunity",
            "motionArtworkWifiOnly",
            "motionArtworkWifiOnlySubtitle",
            "sharePlaylist",
            "enhanceVideoMetadata",
            "enhanceVideoMetadataSubtitle",
            "recognizeMusic"
        )

        private val systemActionKeys = setOf(
            "sleepTimer",
            "sleepTimerEndOfTrack",
            "sleepTimerCancel",
            "sleepTimerCancelled",
            "sleepTimerRemaining",
            "recognitionListening",
            "recognitionProcessing",
            "recognitionTapToListen"
        )

        private val recognitionKeys = setOf(
            "recognitionTitle",
            "recognitionSubtitle",
            "recognitionListenMicrophone",
            "recognitionListenDevice",
            "recognitionCancelAction",
            "recognitionNoMatch",
            "recognitionFailed",
            "recognitionPermissionRequired",
            "recognitionUnavailable",
            "recognitionHistoryEmpty",
            "recognitionClearHistory",
            "recognitionCatalogMatch",
            "recognitionCatalogMissing"
        )

        private val jamKeys = setOf(
            "jamTitle",
            "jamSubtitle",
            "jamCreate",
            "jamJoin",
            "jamLeave",
            "jamEnd",
            "jamSessionCode",
            "jamCodeHint",
            "jamParticipants",
            "jamPermissions",
            "jamPermissionHostOnly",
            "jamPermissionAddSongs",
            "jamPermissionCollaborative",
            "jamDisplayName",
            "jamRoleHost",
            "jamRoleGuest",
            "jamConnecting",
            "jamDisconnected",
            "jamInvalidCode",
            "jamConnectionFailed",
            "jamNotAuthorized",
            "jamHostEnded",
            "jamLocalNetworkOnly"
        )

        private val networkKeys = setOf(
            "networkTitle",
            "networkSubtitle",
            "networkDns",
            "networkDnsSystem",
            "networkDnsCustom",
            "networkCustomDohUrl",
            "networkProxy",
            "networkProxyDisabled",
            "networkProxyHost",
            "networkProxyPort",
            "networkProxyAuthentication",
            "networkProxyUsername",
            "networkProxyPassword",
            "networkBypassStreams",
            "networkBypassStreamsSubtitle",
            "networkRestrictedCompatibility",
            "networkRestrictedCompatibilitySubtitle",
            "networkByeDpi",
            "networkByeDpiSubtitle",
            "networkYoutubeRegionProfile",
            "networkYoutubeRegionProfileSubtitle",
            "networkTest",
            "networkTestSuccess",
            "networkTestDnsFailed",
            "networkTestProxyAuthFailed",
            "networkTestTimeout",
            "networkTestRefused",
            "networkTestTls",
            "networkTestInvalid",
            "networkTestUnknown",
            "networkErrorProxyHost",
            "networkErrorProxyPort",
            "networkErrorProxyCredentials",
            "networkErrorDohUrl",
            "networkApplied"
        )

        private val recapKeys = setOf(
            "listeningRecap",
            "recapSubtitle",
            "recapPeriod7Days",
            "recapPeriod30Days",
            "recapPeriod365Days",
            "recapPeriodAllTime",
            "topTracksTitle",
            "topArtistsTitle",
            "topAlbumsTitle",
            "highlightsTitle",
            "streakHighlight",
            "favoriteTimeHighlight",
            "mostActiveDayHighlight",
            "replayHighlight",
            "discoveryHighlight",
            "emptyRecapTitle",
            "emptyRecapSubtitle",
            "openRecap",
            "pulseProPeak",
            "pulseProAverage",
            "pulseProActivity",
            "daypartMorning",
            "daypartAfternoon",
            "daypartEvening",
            "daypartNight",
            "recapStreakMax",
            "recapUnitDays",
            "recapUnitHours",
            "recapUnitMinutes",
            "recapRecentActivity",
            "recapActivityLast30Days",
            "recapCompletionRate",
            "recapRepeatLabel"
        )

        private val integrationKeys = setOf(
            "integrations",
            "apiKeyLabel",
            "sharedSecretLabel",
            "credentialTokenLabel",
            "lastFmApprovalHint",
            "lastFmConnected",
            "subtitlesOff",
            "subtitlesLabel"
        )

        private val allRequiredKeys: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            requiredKeys + "removeFromPlaylist" + profileKeys + motionArtworkKeys + exploreSectionKeys + freshCurrentsKeys + canvasKeys + audioKeys + audioOutputKeys + alternativeAudioKeys + autoEqKeys + experienceKeys + insightKeys + systemActionKeys + integrationKeys + recognitionKeys + recognitionHistoryKeys + jamKeys + jamModerationKeys + jamQrKeys + relayKeys + ambientModeKeys + themeStudioKeys + lyricsStudioKeys + lyricsFontKeys + vaultKeys + networkKeys + resonanceKeys + organizationKeys + downloadLocationKeys + downloadDestinationKeys + offlineStorageKeys + keepScreenOnKeys + customLyricsKeys + similarSongsKeys + playerVisualKeys + playerDeckKeys + playerGestureKeys + playlistStudioKeys + queueSelectionKeys + librarySortKeys + offlineHomeKeys + recapKeys + listeningInsightsKeys + queueSpaceKeys + localLibraryKeys + localTagKeys + lyricsOffsetKeys + lyricsTranslationStatusKeys + playbackTileKeys + visualPerformanceKeys + liquidGlassKeys + immersiveModeKeys + musicVideoPreferenceKeys + videoQualityKeys + lyricsProviderPriorityKeys + mixLabKeys + chartMarketKeys + homeSoundtrackKeys + lyricsShareKeys + listeningReceiptKeys + settingsSearchKeys + smartOfflineLocalizationKeys + appUpdateKeys
        }

        private val xmlKeyCache: Map<String, String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            HashMap<String, String>(allRequiredKeys.size * 2).apply {
                for (key in allRequiredKeys) {
                    put(key, LevyraL10n.camelToXmlKey("core", key))
                }
            }
        }

        private fun xmlKeyFor(key: String): String =
            xmlKeyCache[key] ?: LevyraL10n.camelToXmlKey("core", key)

        private val builtBundles = java.util.concurrent.ConcurrentHashMap<String, LevyraStrings>()

        fun cachedOrNull(code: String): LevyraStrings? {
            val normalized = LevyraLanguageCatalog.normalize(code)
            return builtBundles[normalized]
        }

        fun isLoaded(code: String): Boolean =
            cachedOrNull(code) != null && LevyraL10n.isAppLoaded(code)

        fun preload(code: String): LevyraStrings = forCode(code)

        fun forCode(code: String): LevyraStrings {
            val normalized = LevyraLanguageCatalog.normalize(code)
            builtBundles[normalized]?.let { return it }
            val built = LevyraStrings(normalized, LevyraL10n.app(normalized))
            return builtBundles.putIfAbsent(normalized, built) ?: built
        }

        fun all(): List<LevyraStrings> = LevyraLanguageCatalog.selectableLanguages.map { forCode(it.code) }

        fun supportedCodes(): Set<String> = LevyraL10n.appLocales()
    }
}

@Composable
fun rememberLevyraStrings(languageCode: String): LevyraStrings? {
    val normalized = LevyraLanguageCatalog.normalize(languageCode)
    var loaded by remember { mutableStateOf(LevyraStrings.cachedOrNull(normalized)) }
    LaunchedEffect(normalized) {
        if (loaded?.code != normalized) {
            loaded = withContext(Dispatchers.IO) {
                LevyraStrings.preload(normalized)
            }
        }
    }
    return loaded
}

val LocalLevyraStrings = compositionLocalOf { LevyraStrings.forCode("en") }
