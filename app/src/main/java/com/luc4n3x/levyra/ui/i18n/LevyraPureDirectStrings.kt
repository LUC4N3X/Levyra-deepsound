package com.luc4n3x.levyra.ui.i18n

import androidx.compose.runtime.Composable
import java.util.Locale

internal data class PureDirectActions(val enable: String, val disable: String)

internal val pureDirectActionStrings = mapOf(
    "en" to PureDirectActions("Enable PureDirect", "Disable PureDirect"),
    "it" to PureDirectActions("Abilita PureDirect", "Disabilita PureDirect"),
    "es" to PureDirectActions("Activar PureDirect", "Desactivar PureDirect"),
    "fr" to PureDirectActions("Activer PureDirect", "Désactiver PureDirect"),
    "de" to PureDirectActions("PureDirect aktivieren", "PureDirect deaktivieren"),
    "pt" to PureDirectActions("Ativar PureDirect", "Desativar PureDirect"),
    "pt-BR" to PureDirectActions("Ativar PureDirect", "Desativar PureDirect"),
    "nl" to PureDirectActions("PureDirect inschakelen", "PureDirect uitschakelen"),
    "pl" to PureDirectActions("Włącz PureDirect", "Wyłącz PureDirect"),
    "ro" to PureDirectActions("Activează PureDirect", "Dezactivează PureDirect"),
    "el" to PureDirectActions("Ενεργοποίηση PureDirect", "Απενεργοποίηση PureDirect"),
    "sv" to PureDirectActions("Aktivera PureDirect", "Inaktivera PureDirect"),
    "da" to PureDirectActions("Aktivér PureDirect", "Deaktivér PureDirect"),
    "cs" to PureDirectActions("Zapnout PureDirect", "Vypnout PureDirect"),
    "sk" to PureDirectActions("Zapnúť PureDirect", "Vypnúť PureDirect"),
    "hr" to PureDirectActions("Uključi PureDirect", "Isključi PureDirect"),
    "sr" to PureDirectActions("Укључи PureDirect", "Искључи PureDirect"),
    "sq" to PureDirectActions("Aktivizo PureDirect", "Çaktivizo PureDirect"),
    "bg" to PureDirectActions("Включване на PureDirect", "Изключване на PureDirect"),
    "hu" to PureDirectActions("PureDirect bekapcsolása", "PureDirect kikapcsolása"),
    "fi" to PureDirectActions("Ota PureDirect käyttöön", "Poista PureDirect käytöstä"),
    "et" to PureDirectActions("Lülita PureDirect sisse", "Lülita PureDirect välja"),
    "nb" to PureDirectActions("Aktiver PureDirect", "Deaktiver PureDirect"),
    "ca" to PureDirectActions("Activa PureDirect", "Desactiva PureDirect"),
    "uk" to PureDirectActions("Увімкнути PureDirect", "Вимкнути PureDirect"),
    "ru" to PureDirectActions("Включить PureDirect", "Выключить PureDirect"),
    "kk" to PureDirectActions("PureDirect режимін қосу", "PureDirect режимін өшіру"),
    "tr" to PureDirectActions("PureDirect’i etkinleştir", "PureDirect’i devre dışı bırak"),
    "ar" to PureDirectActions("تفعيل PureDirect", "إيقاف PureDirect"),
    "fa" to PureDirectActions("فعال‌کردن PureDirect", "غیرفعال‌کردن PureDirect"),
    "zh" to PureDirectActions("启用 PureDirect", "停用 PureDirect"),
    "zh-Hant" to PureDirectActions("啟用 PureDirect", "停用 PureDirect"),
    "ja" to PureDirectActions("PureDirect を有効にする", "PureDirect を無効にする"),
    "ko" to PureDirectActions("PureDirect 켜기", "PureDirect 끄기"),
    "hi" to PureDirectActions("PureDirect चालू करें", "PureDirect बंद करें"),
    "bn" to PureDirectActions("PureDirect চালু করুন", "PureDirect বন্ধ করুন"),
    "ur" to PureDirectActions("PureDirect فعال کریں", "PureDirect غیر فعال کریں"),
    "ta" to PureDirectActions("PureDirect-ஐ இயக்கவும்", "PureDirect-ஐ முடக்கவும்"),
    "te" to PureDirectActions("PureDirectను ప్రారంభించండి", "PureDirectను నిలిపివేయండి"),
    "mr" to PureDirectActions("PureDirect सुरू करा", "PureDirect बंद करा"),
    "gu" to PureDirectActions("PureDirect ચાલુ કરો", "PureDirect બંધ કરો"),
    "id" to PureDirectActions("Aktifkan PureDirect", "Nonaktifkan PureDirect"),
    "ms" to PureDirectActions("Dayakan PureDirect", "Nyahdayakan PureDirect"),
    "vi" to PureDirectActions("Bật PureDirect", "Tắt PureDirect"),
    "th" to PureDirectActions("เปิดใช้ PureDirect", "ปิดใช้ PureDirect"),
    "fil" to PureDirectActions("I-on ang PureDirect", "I-off ang PureDirect"),
    "he" to PureDirectActions("הפעלת PureDirect", "כיבוי PureDirect")
)

internal enum class PureDirectCopy(val english: String, val italian: String) {
    TITLE("PureDirect · Experimental", "PureDirect · Sperimentale"),
    CONNECTED("USB DAC", "DAC USB"),
    NO_DAC("Connect a USB DAC to use PureDirect.", "Collega un DAC USB per usare PureDirect."),
    PERMISSION("Waiting for USB permission", "In attesa del permesso USB"),
    PROBING("Reading USB audio capabilities", "Lettura delle capacità audio USB"),
    REQUESTED("Direct output requested", "Uscita diretta richiesta"),
    DENIED("USB permission denied", "Permesso USB negato"),
    DISCONNECTED("DAC disconnected. Playback paused.", "DAC scollegato. Riproduzione in pausa."),
    INCOMPATIBLE("No supported USB audio profile", "Nessun profilo audio USB supportato"),
    FAILED("PureDirect stopped", "PureDirect interrotto"),
    DIAGNOSTICS("Running USB tests", "Test USB in corso"),
    STANDARD("Standard output", "Uscita standard"),
    DIRECT("Direct USB PCM", "PCM diretto via USB"),
    REFRESH("Detect DACs", "Rileva DAC"),
    TEST_RATES("Test USB configuration and rates", "Verifica configurazione e frequenze USB"),
    TONE("Play reference signal", "Riproduci segnale di riferimento"),
    TONE_CONFIRM("Set a low volume on the DAC or amplifier before continuing. This plays a two-second 997 Hz signal at −36 dBFS.", "Abbassa il volume del DAC o amplificatore prima di continuare. Verrà riprodotto un segnale a 997 Hz di due secondi a −36 dBFS."),
    CANCEL("Cancel", "Annulla"),
    REPORT("Export diagnostic report", "Esporta report diagnostico"),
    GITHUB("Copy report and open GitHub", "Copia il report e apri GitHub"),
    REPORT_FAILED("Could not write the diagnostic report.", "Impossibile scrivere il report diagnostico."),
    REPORT_EXPORTED("Diagnostic report saved.", "Report diagnostico salvato."),
    REPORT_CLIPBOARD("Diagnostic report copied.", "Report diagnostico copiato."),
    VERSION("USB Audio Class", "USB Audio Class"),
    SOURCE("Source format", "Formato sorgente"),
    OUTPUT("Audio path", "Percorso audio"),
    DECODED("Decoded PCM", "PCM decodificato"),
    EFFECTIVE("USB PCM", "PCM USB"),
    HZ("%1\$d Hz", "%1\$d Hz"),
    BITS("%1\$d bit", "%1\$d bit"),
    JOIN("%1\$s · %2\$s", "%1\$s · %2\$s"),
    RANGE("%1\$d–%2\$d Hz", "%1\$d–%2\$d Hz"),
    RATES("Declared frequency ranges", "Intervalli di frequenza dichiarati"),
    CLOCK("Clock", "Clock"),
    FEEDBACK_LOCKED("USB feedback synchronized", "Feedback USB sincronizzato"),
    FEEDBACK_PENDING("Waiting for USB feedback", "In attesa del feedback USB"),
    NOMINAL("Nominal USB packet timing", "Temporizzazione nominale dei pacchetti USB"),
    BUFFER("Buffer", "Buffer"),
    FRAMES("%1\$d / %2\$d frames", "%1\$d / %2\$d frame"),
    UNDERRUNS("Underruns", "Underrun"),
    PACKETS("USB packets completed", "Pacchetti USB completati"),
    TIMEOUTS("Timeouts", "Timeout"),
    FEEDBACK_REJECTED("Rejected feedback packets", "Pacchetti di feedback scartati"),
    PCM("PCM integrity", "Integrità PCM"),
    VERIFIED("Verified internally up to USB packets", "Verificata internamente fino ai pacchetti USB"),
    UNVERIFIED("Unverified", "Non verificata"),
    HARDWARE("Hardware bit-perfect verification", "Verifica hardware bit-perfect"),
    DRIVER("Driver", "Driver"),
    ERROR("USB error %1\$d", "Errore USB %1\$d"),
    VOLUME("Hardware volume", "Volume hardware"),
    READ_VOLUME("Read DAC volume", "Leggi volume del DAC"),
    VOLUME_VALUE("%1\$.1f dB", "%1\$.1f dB"),
    NOT_AVAILABLE("Unavailable", "Non disponibile"),
    INCREASE("Increase", "Aumenta"),
    DECREASE("Decrease", "Riduci"),
    RATE_PASS("%1\$d Hz · configured", "%1\$d Hz · configurata"),
    RATE_FAILED("%1\$d Hz · USB error %2\$d", "%1\$d Hz · errore USB %2\$d"),
    TONE_PASS("Reference signal transferred", "Segnale di riferimento trasferito"),
    TONE_FAILED("Reference signal test failed", "Test del segnale di riferimento fallito"),
    PENDING_FORMAT("Waiting for decoded PCM", "In attesa del PCM decodificato"),
    GITHUB_UNAVAILABLE("Report copied. Could not open GitHub.", "Report copiato. Impossibile aprire GitHub.")
}

internal val universalPureDirectCopy = setOf(
    PureDirectCopy.HZ, PureDirectCopy.BITS, PureDirectCopy.JOIN, PureDirectCopy.RANGE,
    PureDirectCopy.VERSION, PureDirectCopy.VOLUME_VALUE
)

internal val translatablePureDirectCopy = PureDirectCopy.entries.filterNot { it in universalPureDirectCopy }

internal fun localizedPureDirectCopy(copy: PureDirectCopy, language: String): String = when (language) {
    "en" -> copy.english
    "it" -> copy.italian
    else -> translatablePureDirectCopy.indexOf(copy).takeIf { it >= 0 }
        ?.let { index -> pureDirectCopyTranslations[language]?.getOrNull(index) }
        ?: copy.english
}

@Composable
internal fun pureDirectString(copy: PureDirectCopy, vararg arguments: Any): String {
    val language = LocalLevyraStrings.current.code
    val value = localizedPureDirectCopy(copy, language)
    return if (arguments.isEmpty()) value else String.format(Locale.forLanguageTag(language), value, *arguments)
}
