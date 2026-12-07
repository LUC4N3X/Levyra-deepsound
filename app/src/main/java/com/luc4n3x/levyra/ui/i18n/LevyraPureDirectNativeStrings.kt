package com.luc4n3x.levyra.ui.i18n

import androidx.compose.runtime.Composable
import java.util.Locale

internal enum class PureDirectNativeCopy(val english: String, val italian: String) {
    NO_OUTPUT("Connect a USB DAC or wired headphones to use PureDirect.", "Collega un DAC USB o cuffie cablate per usare PureDirect."),
    NO_WIRED("Connect wired headphones to use PureDirect.", "Collega cuffie cablate per usare PureDirect."),
    OUTPUT_DEVICE("Output", "Uscita"),
    OUTPUT_WIRED("Wired headphones", "Cuffie cablate"),
    OUTPUT_LINE("Line output", "Uscita di linea"),
    REQUESTED_PATH("Requested path", "Percorso richiesto"),
    OBTAINED_PATH("Obtained path", "Percorso ottenuto"),
    OBTAINED_BIT_PERFECT("Bit-perfect mixer confirmed by Android", "Mixer bit-perfect confermato da Android"),
    OBTAINED_DIRECT("Direct output expected, not verifiable", "Uscita diretta prevista, non verificabile"),
    OBTAINED_MIXER("Android mixer (Android Relay)", "Mixer di Android (Android Relay)"),
    OBTAINED_UNKNOWN("Not verifiable", "Non verificabile"),
    DIRECT_PROFILE("Direct profile for this format", "Profilo diretto per questo formato"),
    DECLARED("Declared", "Dichiarato"),
    NOT_DECLARED("Not declared", "Non dichiarato"),
    UNKNOWN("Not detectable on this Android version", "Non rilevabile su questa versione di Android"),
    BIT_PERFECT("Bit-perfect mixer", "Mixer bit-perfect"),
    BIT_PERFECT_APPLIED("Applied", "Applicato"),
    BIT_PERFECT_NOT_OFFERED("Not offered for this output", "Non offerto per questa uscita"),
    BIT_PERFECT_REJECTED("Rejected by Android", "Rifiutato da Android"),
    BIT_PERFECT_REQUIRES("Requires Android 14", "Richiede Android 14"),
    RESAMPLING("Resampling", "Ricampionamento"),
    RESAMPLING_NONE("None in the Android framework", "Nessuno nel framework Android"),
    RESAMPLING_LIKELY("Likely: Android mixer at %1\$d Hz", "Probabile: mixer di Android a %1\$d Hz"),
    RESAMPLING_MATCH(
        "Same rate as the Android mixer (%1\$d Hz); mixing not excluded",
        "Stessa frequenza del mixer di Android (%1\$d Hz); missaggio non escluso"
    ),
    ROUTED("Device in use", "Dispositivo in uso"),
    ROUTED_OTHER("Different from the requested output", "Diverso dall'uscita richiesta"),
    DSP_BYPASSED(
        "Off: equalizer, normalization, AutoMix and speed are bypassed",
        "Disattivato: equalizzatore, normalizzazione, AutoMix e velocità sono esclusi"
    ),
    FALLBACK_FORMAT("Format not accepted by Android. Standard output restored.", "Formato non accettato da Android. Uscita standard ripristinata."),
    FALLBACK_ERROR("Android output error. Standard output restored.", "Errore dell'uscita Android. Uscita standard ripristinata."),
    FALLBACK_BLOCKED("Unavailable during casting, video or Gentle Wake", "Non disponibile durante casting, video o Gentle Wake"),
    FALLBACK_DISCONNECTED("Output disconnected. Playback paused.", "Uscita scollegata. Riproduzione in pausa."),
    DECLARED_CAPS("Declared capabilities", "Capacità dichiarate"),
    NOT_REPORTED("Not reported", "Non indicate"),
    SYSTEM("Phone and ROM", "Telefono e ROM"),
    HAL_HIDDEN("Not exposed to apps", "Non esposta alle app"),
    FLOAT("32-bit float", "float a 32 bit"),
    NATIVE_NOTE(
        "Experimental. Android chooses the final path; Levyra shows only what it can confirm.",
        "Sperimentale. Android sceglie il percorso finale; Levyra mostra solo ciò che può confermare."
    ),
    PATH_USB("USB Direct", "USB Direct"),
    PATH_NATIVE("Native Direct (Beta)", "Native Direct (Beta)"),
    PATH_RELAY("Android Relay", "Android Relay"),
    DSP("Levyra DSP", "Levyra DSP"),
    HAL("Audio HAL", "Audio HAL"),
    FALLBACK("Fallback", "Fallback")
}

internal val universalPureDirectNativeCopy = setOf(
    PureDirectNativeCopy.PATH_USB, PureDirectNativeCopy.PATH_NATIVE, PureDirectNativeCopy.PATH_RELAY,
    PureDirectNativeCopy.DSP, PureDirectNativeCopy.HAL, PureDirectNativeCopy.FALLBACK
)

internal val translatablePureDirectNativeCopy =
    PureDirectNativeCopy.entries.filterNot { it in universalPureDirectNativeCopy }

internal fun localizedPureDirectNativeCopy(copy: PureDirectNativeCopy, language: String): String = when (language) {
    "en" -> copy.english
    "it" -> copy.italian
    else -> translatablePureDirectNativeCopy.indexOf(copy).takeIf { it >= 0 }
        ?.let { index -> pureDirectNativeTranslations[language]?.getOrNull(index) }
        ?: copy.english
}

@Composable
internal fun pureDirectNativeString(copy: PureDirectNativeCopy, vararg arguments: Any): String {
    val language = LocalLevyraStrings.current.code
    val value = localizedPureDirectNativeCopy(copy, language)
    return if (arguments.isEmpty()) value else String.format(Locale.forLanguageTag(language), value, *arguments)
}
