package com.luc4n3x.levyra.desktop.core.model

import com.luc4n3x.levyra.domain.boundedPlaylistTrackSorts
import java.util.Locale
import kotlinx.serialization.Serializable

enum class AudioQuality {
    LOW,
    BALANCED,
    HIGH
}

enum class PreferredCodec {
    AUTO,
    OPUS,
    AAC
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class SidebarMode {
    COMPACT,
    EXPANDED,
    FOLLOW_WINDOW;

    fun isCompact(narrowWindow: Boolean): Boolean = this == COMPACT || this == FOLLOW_WINDOW && narrowWindow

    fun toggled(narrowWindow: Boolean): SidebarMode = if (isCompact(narrowWindow)) EXPANDED else COMPACT
}

enum class AppLanguage(
    val tag: String,
    val flag: String,
    val nativeName: String,
    val englishName: String,
    val defaultCountry: String,
    val isRtl: Boolean = false
) {
    ENGLISH("en", "🇬🇧", "English", "English", "GB"),
    ITALIAN("it", "🇮🇹", "Italiano", "Italian", "IT"),
    SPANISH("es", "🇪🇸", "Español", "Spanish", "ES"),
    FRENCH("fr", "🇫🇷", "Français", "French", "FR"),
    GERMAN("de", "🇩🇪", "Deutsch", "German", "DE"),
    PORTUGUESE("pt", "🇵🇹", "Português (Portugal)", "Portuguese (Portugal)", "PT"),
    DUTCH("nl", "🇳🇱", "Nederlands", "Dutch", "NL"),
    POLISH("pl", "🇵🇱", "Polski", "Polish", "PL"),
    ROMANIAN("ro", "🇷🇴", "Română", "Romanian", "RO"),
    GREEK("el", "🇬🇷", "Ελληνικά", "Greek", "GR"),
    SWEDISH("sv", "🇸🇪", "Svenska", "Swedish", "SE"),
    DANISH("da", "🇩🇰", "Dansk", "Danish", "DK"),
    CZECH("cs", "🇨🇿", "Čeština", "Czech", "CZ"),
    UKRAINIAN("uk", "🇺🇦", "Українська", "Ukrainian", "UA"),
    RUSSIAN("ru", "🇷🇺", "Русский", "Russian", "RU"),
    TURKISH("tr", "🇹🇷", "Türkçe", "Turkish", "TR"),
    ARABIC("ar", "🇸🇦", "العربية", "Arabic", "SA", true),
    CHINESE("zh", "🇨🇳", "简体中文", "Chinese (Simplified)", "CN"),
    JAPANESE("ja", "🇯🇵", "日本語", "Japanese", "JP"),
    KOREAN("ko", "🇰🇷", "한국어", "Korean", "KR"),
    HINDI("hi", "🇮🇳", "हिन्दी", "Hindi", "IN"),
    INDONESIAN("id", "🇮🇩", "Bahasa Indonesia", "Indonesian", "ID"),
    VIETNAMESE("vi", "🇻🇳", "Tiếng Việt", "Vietnamese", "VN"),
    THAI("th", "🇹🇭", "ไทย", "Thai", "TH"),
    FILIPINO("fil", "🇵🇭", "Filipino", "Filipino", "PH"),
    HEBREW("he", "🇮🇱", "עברית", "Hebrew", "IL", true),
    FINNISH("fi", "🇫🇮", "Suomi", "Finnish", "FI"),
    ESTONIAN("et", "🇪🇪", "Eesti", "Estonian", "EE"),
    BRAZILIAN_PORTUGUESE("pt-BR", "🇧🇷", "Português (Brasil)", "Portuguese (Brazil)", "BR"),
    TRADITIONAL_CHINESE("zh-Hant", "🇹🇼", "繁體中文", "Chinese (Traditional)", "TW"),
    HUNGARIAN("hu", "🇭🇺", "Magyar", "Hungarian", "HU"),
    BULGARIAN("bg", "🇧🇬", "Български", "Bulgarian", "BG"),
    NORWEGIAN("nb", "🇳🇴", "Norsk bokmål", "Norwegian Bokmål", "NO"),
    CATALAN("ca", "🇪🇸", "Català", "Catalan", "ES"),
    BENGALI("bn", "🇧🇩", "বাংলা", "Bengali", "BD"),
    KAZAKH("kk", "🇰🇿", "Қазақша", "Kazakh", "KZ"),
    SERBIAN("sr", "🇷🇸", "Српски", "Serbian", "RS"),
    ALBANIAN("sq", "🇦🇱", "Shqip", "Albanian", "AL"),
    CROATIAN("hr", "🇭🇷", "Hrvatski", "Croatian", "HR"),
    SLOVAK("sk", "🇸🇰", "Slovenčina", "Slovak", "SK"),
    MALAY("ms", "🇲🇾", "Bahasa Melayu", "Malay", "MY"),
    PERSIAN("fa", "🇮🇷", "فارسی", "Persian", "IR", true),
    URDU("ur", "🇵🇰", "اردو", "Urdu", "PK", true),
    TAMIL("ta", "🇮🇳", "தமிழ்", "Tamil", "IN"),
    TELUGU("te", "🇮🇳", "తెలుగు", "Telugu", "IN"),
    MARATHI("mr", "🇮🇳", "मराठी", "Marathi", "IN"),
    GUJARATI("gu", "🇮🇳", "ગુજરાતી", "Gujarati", "IN");

    val displayLabel: String get() = "$flag $nativeName"

    companion object {
        fun fromTag(tag: String): AppLanguage {
            val rawTag = tag.trim().replace('_', '-').replace("-r", "-")
            val locale = Locale.forLanguageTag(rawTag)
            if (locale.language == "pt" && locale.country == "BR") return BRAZILIAN_PORTUGUESE
            if (locale.language == "zh" && (locale.script == "Hant" || locale.country in setOf("TW", "HK", "MO"))) {
                return TRADITIONAL_CHINESE
            }
            val normalized = rawTag
                .trim()
                .replace('_', '-')
                .substringBefore('-')
                .lowercase(Locale.ROOT)
            val canonical = when (normalized) {
                "in" -> "id"
                "tl" -> "fil"
                "iw" -> "he"
                else -> normalized
            }
            return entries.firstOrNull { it.tag == canonical } ?: ENGLISH
        }

        fun deviceDefault(): AppLanguage = fromTag(Locale.getDefault().toLanguageTag())
    }
}

@Serializable
data class EqualizerSettings(
    val enabled: Boolean = false,
    val preamp: Float = 0f,
    val amps: List<Float> = emptyList()
) {
    fun sanitized(): EqualizerSettings = copy(
        preamp = preamp.coerceIn(MIN_GAIN, MAX_GAIN),
        amps = amps.map { it.coerceIn(MIN_GAIN, MAX_GAIN) }
    )

    fun ampAt(index: Int): Float = amps.getOrElse(index) { 0f }

    fun withAmp(index: Int, value: Float): EqualizerSettings {
        val updated = MutableList(BAND_FREQUENCIES.size) { position -> ampAt(position) }
        if (index in updated.indices) {
            updated[index] = value.coerceIn(MIN_GAIN, MAX_GAIN)
        }
        return copy(amps = updated)
    }

    fun flattened(): EqualizerSettings = copy(preamp = 0f, amps = emptyList())

    fun toGraphicEq(): String = BAND_FREQUENCIES.indices.joinToString(
        separator = "; ",
        prefix = "GraphicEQ: ",
        postfix = "\n"
    ) { index ->
        val gain = String.format(Locale.ROOT, "%.1f", preamp + ampAt(index))
        "${BAND_FREQUENCIES[index].toInt()} ${if (gain == "-0.0") "0.0" else gain}"
    }

    companion object {
        const val MIN_GAIN = -20f
        const val MAX_GAIN = 20f

        val BAND_FREQUENCIES = listOf(60f, 170f, 310f, 600f, 1_000f, 3_000f, 6_000f, 12_000f, 14_000f, 16_000f)

        fun bandLabel(frequency: Float): String =
            if (frequency >= 1_000f) "${(frequency / 1_000f).toInt()}k" else frequency.toInt().toString()
    }
}

@Serializable
data class DesktopSettings(
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val preferredCodec: PreferredCodec = PreferredCodec.AUTO,
    val highQualityAudioMode: String = com.luc4n3x.levyra.domain.HighQualityAudioMode.DEFAULT.storageValue,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.deviceDefault(),
    val contentCountry: String = AppLanguage.deviceDefault().defaultCountry,
    val displayName: String = "",
    val selectedTasteIds: Set<String> = emptySet(),
    val onboardingCompleted: Boolean = false,
    val onboardingStep: String = "",
    val termsAcceptedVersion: Int = 0,
    val donationPromptVersion: String = "",
    val newYearDonationSeen: Boolean = false,
    val volume: Int = 80,
    val autoplayRadio: Boolean = true,
    val resumeOnStartup: Boolean = true,
    val minimizeToTray: Boolean = true,
    val preloadNextTrack: Boolean = true,
    val preferLocalAudio: Boolean = false,
    val preferOnlineAudio: Boolean = false,
    val highestQualityAudio: Boolean = false,
    val sponsorBlock: Boolean = true,
    val crossfadeMs: Int = 0,
    val smartCrossfade: Boolean = true,
    val globalMediaKeys: Boolean = true,
    val customTitleBar: Boolean = true,
    val waveformSeekBar: Boolean = false,
    val playbackSpeed: Float = DEFAULT_SPEED,
    val vlcDirectory: String = "",
    val audioOutputDeviceId: String = "",
    val headphoneSpatializationEnabled: Boolean = false,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val chartCountry: String = "",
    val outputLatencyOffsetMs: Int = 0,
    val relayActivated: Boolean = false,
    val relayVisible: Boolean = true,
    val relayDeviceName: String = "",
    val playlistTrackSorts: Map<String, String> = emptyMap(),
    val appIcon: String = "",
    val listEntrance: String = com.luc4n3x.levyra.domain.ListEntranceStyle.Default.storageValue,
    val listEntranceOnlyFirst: Boolean = false,
    val animationsEnabled: Boolean = true,
    val animationSpeed: Float = com.luc4n3x.levyra.domain.DEFAULT_ANIMATION_SPEED,
    val sidebarMode: SidebarMode = SidebarMode.COMPACT
) {
    val effectiveChartCountry: String get() = chartCountry.ifBlank { contentCountry }

    fun withLanguage(language: AppLanguage): DesktopSettings =
        if (language == this.language) this else copy(
            language = language,
            chartCountry = if (language == AppLanguage.ENGLISH) "US" else language.defaultCountry
        )

    fun sanitized(): DesktopSettings = copy(
        highQualityAudioMode = com.luc4n3x.levyra.domain.HighQualityAudioMode.fromStorage(highQualityAudioMode).storageValue,
        contentCountry = contentCountry.trim().uppercase(Locale.ROOT).take(2).ifBlank { language.defaultCountry },
        chartCountry = chartCountry.trim().uppercase(Locale.ROOT).takeIf { it.matches(Regex("[A-Z]{2}")) }.orEmpty(),
        displayName = displayName.trim().take(MAX_DISPLAY_NAME_LENGTH),
        selectedTasteIds = selectedTasteIds.map { it.trim().lowercase(Locale.ROOT) }
            .filter { it in VALID_TASTE_IDS }
            .toSet(),
        volume = volume.coerceIn(0, 100),
        playbackSpeed = normalizeSpeed(playbackSpeed),
        crossfadeMs = normalizeCrossfade(crossfadeMs),
        vlcDirectory = vlcDirectory.trim(),
        audioOutputDeviceId = audioOutputDeviceId.trim().take(MAX_OUTPUT_DEVICE_ID_LENGTH),
        equalizer = equalizer.sanitized(),
        outputLatencyOffsetMs = outputLatencyOffsetMs.coerceIn(-MAX_OUTPUT_LATENCY_OFFSET_MS, MAX_OUTPUT_LATENCY_OFFSET_MS),
        playlistTrackSorts = playlistTrackSorts.boundedPlaylistTrackSorts(),
        appIcon = appIcon.trim().take(MAX_APP_ICON_ID_LENGTH),
        listEntrance = com.luc4n3x.levyra.domain.ListEntranceStyle.fromStorage(listEntrance).storageValue,
        animationSpeed = com.luc4n3x.levyra.domain.normalizeAnimationSpeed(animationSpeed)
    )

    companion object {
        const val MAX_DISPLAY_NAME_LENGTH = 40
        const val MAX_APP_ICON_ID_LENGTH = 32
        const val MAX_OUTPUT_LATENCY_OFFSET_MS = 5_000
        const val MAX_OUTPUT_DEVICE_ID_LENGTH = 512
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2f
        const val DEFAULT_SPEED = 1f

        const val MAX_CROSSFADE_MS = 12_000

        val SPEED_STEPS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
        val CROSSFADE_STEPS_MS = listOf(0, 2_000, 4_000, 6_000, 8_000, 12_000)

        fun normalizeCrossfade(value: Int): Int =
            CROSSFADE_STEPS_MS.minByOrNull { kotlin.math.abs(it - value.coerceIn(0, MAX_CROSSFADE_MS)) }
                ?: 0

        fun normalizeSpeed(value: Float): Float =
            if (value.isNaN()) DEFAULT_SPEED else value.coerceIn(MIN_SPEED, MAX_SPEED)
        val VALID_TASTE_IDS = setOf(
            "hits",
            "rap",
            "local",
            "pop",
            "gym",
            "chill",
            "focus",
            "sad",
            "party",
            "rock",
            "electro",
            "rnb"
        )
    }
}
