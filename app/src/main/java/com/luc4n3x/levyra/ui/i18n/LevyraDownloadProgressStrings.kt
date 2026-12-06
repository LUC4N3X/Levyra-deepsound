package com.luc4n3x.levyra.ui.i18n

import java.util.Locale

internal data class DownloadProgressCopy(
    private val downloadedOfPattern: String,
    private val queuedPattern: String,
    private val totalPattern: String,
    val openDownloads: String,
    val minimize: String,
    val showDetails: String,
    private val failedPattern: String
) {
    fun downloadedOf(done: Int, total: Int): String = String.format(Locale.ROOT, downloadedOfPattern, done, total)

    fun queued(count: Int): String = String.format(Locale.ROOT, queuedPattern, count)

    fun total(percent: Int): String = String.format(Locale.ROOT, totalPattern, percent)

    fun failed(count: Int): String = String.format(Locale.ROOT, failedPattern, count)
}

private val downloadProgressCopies = mapOf(
    "en" to DownloadProgressCopy("%1\$d of %2\$d downloaded", "In queue: %1\$d", "Total %1\$d%%", "Open downloads", "Minimize", "Show download details", "%1\$d failed"),
    "it" to DownloadProgressCopy("Scaricati %1\$d di %2\$d", "In coda: %1\$d", "Totale %1\$d%%", "Apri i download", "Riduci a icona", "Mostra i dettagli dei download", "%1\$d non riusciti"),
    "es" to DownloadProgressCopy("Descargadas %1\$d de %2\$d", "En cola: %1\$d", "Total %1\$d%%", "Abrir descargas", "Minimizar", "Mostrar detalles de las descargas", "%1\$d fallidas"),
    "fr" to DownloadProgressCopy("%1\$d sur %2\$d téléchargés", "En file : %1\$d", "Total %1\$d %%", "Ouvrir les téléchargements", "Réduire", "Afficher le détail des téléchargements", "%1\$d en échec"),
    "de" to DownloadProgressCopy("%1\$d von %2\$d geladen", "In der Warteschlange: %1\$d", "Gesamt %1\$d %%", "Downloads öffnen", "Minimieren", "Download-Details anzeigen", "%1\$d fehlgeschlagen"),
    "pt" to DownloadProgressCopy("%1\$d de %2\$d transferidas", "Em fila: %1\$d", "Total %1\$d%%", "Abrir transferências", "Minimizar", "Mostrar detalhes das transferências", "%1\$d falharam"),
    "pt-BR" to DownloadProgressCopy("%1\$d de %2\$d baixadas", "Na fila: %1\$d", "Total %1\$d%%", "Abrir downloads", "Minimizar", "Mostrar detalhes dos downloads", "%1\$d falharam"),
    "nl" to DownloadProgressCopy("%1\$d van %2\$d gedownload", "In wachtrij: %1\$d", "Totaal %1\$d%%", "Downloads openen", "Minimaliseren", "Downloaddetails tonen", "%1\$d mislukt"),
    "pl" to DownloadProgressCopy("Pobrano %1\$d z %2\$d", "W kolejce: %1\$d", "Łącznie %1\$d%%", "Otwórz pobrane", "Minimalizuj", "Pokaż szczegóły pobierania", "Nieudane: %1\$d"),
    "ro" to DownloadProgressCopy("Descărcate %1\$d din %2\$d", "În coadă: %1\$d", "Total %1\$d%%", "Deschide descărcările", "Minimizează", "Afișează detaliile descărcărilor", "%1\$d eșuate"),
    "el" to DownloadProgressCopy("Λήφθηκαν %1\$d από %2\$d", "Σε αναμονή: %1\$d", "Σύνολο %1\$d%%", "Άνοιγμα λήψεων", "Ελαχιστοποίηση", "Εμφάνιση λεπτομερειών λήψεων", "%1\$d απέτυχαν"),
    "sv" to DownloadProgressCopy("%1\$d av %2\$d nedladdade", "I kö: %1\$d", "Totalt %1\$d %%", "Öppna nedladdningar", "Minimera", "Visa nedladdningsdetaljer", "%1\$d misslyckades"),
    "da" to DownloadProgressCopy("%1\$d af %2\$d downloadet", "I kø: %1\$d", "I alt %1\$d %%", "Åbn downloads", "Minimer", "Vis downloaddetaljer", "%1\$d mislykkedes"),
    "cs" to DownloadProgressCopy("Staženo %1\$d z %2\$d", "Ve frontě: %1\$d", "Celkem %1\$d %%", "Otevřít stažené", "Minimalizovat", "Zobrazit podrobnosti stahování", "Nezdařilo se: %1\$d"),
    "sk" to DownloadProgressCopy("Stiahnuté %1\$d z %2\$d", "V poradí: %1\$d", "Spolu %1\$d %%", "Otvoriť stiahnuté", "Minimalizovať", "Zobraziť podrobnosti sťahovania", "Zlyhalo: %1\$d"),
    "hr" to DownloadProgressCopy("Preuzeto %1\$d od %2\$d", "U redu čekanja: %1\$d", "Ukupno %1\$d %%", "Otvori preuzimanja", "Smanji", "Prikaži pojedinosti preuzimanja", "Neuspjelo: %1\$d"),
    "sr" to DownloadProgressCopy("Преузето %1\$d од %2\$d", "На чекању: %1\$d", "Укупно %1\$d%%", "Отвори преузимања", "Умањи", "Прикажи детаље преузимања", "Неуспело: %1\$d"),
    "sq" to DownloadProgressCopy("Shkarkuar %1\$d nga %2\$d", "Në radhë: %1\$d", "Gjithsej %1\$d%%", "Hap shkarkimet", "Minimizo", "Shfaq detajet e shkarkimeve", "%1\$d dështuan"),
    "bg" to DownloadProgressCopy("Изтеглени %1\$d от %2\$d", "На опашка: %1\$d", "Общо %1\$d%%", "Отвори изтеглянията", "Минимизиране", "Покажи подробности за изтеглянията", "Неуспешни: %1\$d"),
    "hu" to DownloadProgressCopy("%1\$d / %2\$d letöltve", "Sorban: %1\$d", "Összesen %1\$d%%", "Letöltések megnyitása", "Kis méret", "Letöltési részletek megjelenítése", "%1\$d sikertelen"),
    "fi" to DownloadProgressCopy("Ladattu %1\$d/%2\$d", "Jonossa: %1\$d", "Yhteensä %1\$d %%", "Avaa lataukset", "Pienennä", "Näytä lataustiedot", "Epäonnistui: %1\$d"),
    "et" to DownloadProgressCopy("Alla laaditud %1\$d/%2\$d", "Järjekorras: %1\$d", "Kokku %1\$d%%", "Ava allalaadimised", "Minimeeri", "Näita allalaadimise üksikasju", "Ebaõnnestus: %1\$d"),
    "nb" to DownloadProgressCopy("%1\$d av %2\$d lastet ned", "I kø: %1\$d", "Totalt %1\$d %%", "Åpne nedlastinger", "Minimer", "Vis nedlastingsdetaljer", "%1\$d mislyktes"),
    "ca" to DownloadProgressCopy("Baixades %1\$d de %2\$d", "A la cua: %1\$d", "Total %1\$d %%", "Obre les baixades", "Minimitza", "Mostra els detalls de les baixades", "%1\$d amb errors"),
    "uk" to DownloadProgressCopy("Завантажено %1\$d з %2\$d", "У черзі: %1\$d", "Загалом %1\$d%%", "Відкрити завантаження", "Згорнути", "Показати деталі завантажень", "Не вдалося: %1\$d"),
    "ru" to DownloadProgressCopy("Загружено %1\$d из %2\$d", "В очереди: %1\$d", "Всего %1\$d%%", "Открыть загрузки", "Свернуть", "Показать подробности загрузок", "Ошибок: %1\$d"),
    "kk" to DownloadProgressCopy("Жүктелді: %1\$d / %2\$d", "Кезекте: %1\$d", "Барлығы %1\$d%%", "Жүктеулерді ашу", "Кішірейту", "Жүктеу мәліметтерін көрсету", "Сәтсіз: %1\$d"),
    "tr" to DownloadProgressCopy("%2\$d şarkıdan %1\$d indirildi", "Sırada: %1\$d", "Toplam %%%1\$d", "İndirilenleri aç", "Küçült", "İndirme ayrıntılarını göster", "%1\$d başarısız"),
    "ar" to DownloadProgressCopy("تم تنزيل %1\$d من %2\$d", "في قائمة الانتظار: %1\$d", "الإجمالي %1\$d٪", "فتح التنزيلات", "تصغير", "عرض تفاصيل التنزيلات", "تعذّر %1\$d"),
    "fa" to DownloadProgressCopy("%1\$d از %2\$d بارگیری شد", "در صف: %1\$d", "مجموع %1\$d٪", "باز کردن بارگیری‌ها", "کوچک کردن", "نمایش جزئیات بارگیری‌ها", "%1\$d ناموفق"),
    "zh" to DownloadProgressCopy("已下载 %1\$d/%2\$d", "排队中：%1\$d", "总进度 %1\$d%%", "打开下载", "最小化", "显示下载详情", "%1\$d 个失败"),
    "zh-Hant" to DownloadProgressCopy("已下載 %1\$d/%2\$d", "佇列中：%1\$d", "總進度 %1\$d%%", "開啟下載", "最小化", "顯示下載詳細資料", "%1\$d 個失敗"),
    "ja" to DownloadProgressCopy("%2\$d曲中%1\$d曲をダウンロード済み", "待機中：%1\$d", "全体 %1\$d%%", "ダウンロードを開く", "最小化", "ダウンロードの詳細を表示", "%1\$d件失敗"),
    "ko" to DownloadProgressCopy("%2\$d곡 중 %1\$d곡 다운로드됨", "대기 중: %1\$d", "전체 %1\$d%%", "다운로드 열기", "최소화", "다운로드 세부정보 보기", "%1\$d개 실패"),
    "hi" to DownloadProgressCopy("%2\$d में से %1\$d डाउनलोड हुए", "कतार में: %1\$d", "कुल %1\$d%%", "डाउनलोड खोलें", "छोटा करें", "डाउनलोड का विवरण दिखाएं", "%1\$d विफल"),
    "bn" to DownloadProgressCopy("%2\$d-এর মধ্যে %1\$d ডাউনলোড হয়েছে", "সারিতে: %1\$d", "মোট %1\$d%%", "ডাউনলোড খুলুন", "ছোট করুন", "ডাউনলোডের বিবরণ দেখান", "%1\$dটি ব্যর্থ"),
    "id" to DownloadProgressCopy("%1\$d dari %2\$d diunduh", "Dalam antrean: %1\$d", "Total %1\$d%%", "Buka unduhan", "Perkecil", "Tampilkan detail unduhan", "%1\$d gagal"),
    "ms" to DownloadProgressCopy("%1\$d daripada %2\$d dimuat turun", "Dalam baris gilir: %1\$d", "Jumlah %1\$d%%", "Buka muat turun", "Minimumkan", "Tunjukkan butiran muat turun", "%1\$d gagal"),
    "vi" to DownloadProgressCopy("Đã tải %1\$d/%2\$d", "Đang chờ: %1\$d", "Tổng %1\$d%%", "Mở mục tải xuống", "Thu nhỏ", "Hiện chi tiết tải xuống", "%1\$d lỗi"),
    "th" to DownloadProgressCopy("ดาวน์โหลดแล้ว %1\$d จาก %2\$d", "ในคิว: %1\$d", "ทั้งหมด %1\$d%%", "เปิดรายการดาวน์โหลด", "ย่อเล็กสุด", "แสดงรายละเอียดการดาวน์โหลด", "ล้มเหลว %1\$d"),
    "fil" to DownloadProgressCopy("Na-download ang %1\$d sa %2\$d", "Nasa pila: %1\$d", "Kabuuan %1\$d%%", "Buksan ang mga download", "I-minimize", "Ipakita ang detalye ng mga download", "%1\$d ang pumalya"),
    "he" to DownloadProgressCopy("הורדו %1\$d מתוך %2\$d", "בתור: %1\$d", "סה״כ %1\$d%%", "פתיחת ההורדות", "מזעור", "הצגת פרטי ההורדות", "%1\$d נכשלו"),
    "ur" to DownloadProgressCopy("%1\$d از %2\$d ڈاؤن لوڈ ہو گیا۔", "قطار میں: %1\$d", "کل %1\$d%%", "ڈاؤن لوڈز کھولیں۔", "چھوٹا کریں", "ڈاؤن لوڈز کی تفصیل دکھائیں", "%1\$d ناکام"),
    "ta" to DownloadProgressCopy("%2\$d இல் %1\$d பதிவிறக்கப்பட்டது", "வரிசையில்: %1\$d", "மொத்தம் %1\$d%%", "பதிவிறக்கங்களைத் திறக்கவும்", "சிறிதாக்கு", "பதிவிறக்க விவரங்களைக் காட்டு", "%1\$d தோல்வி"),
    "te" to DownloadProgressCopy("%2\$dలో %1\$d డౌన్‌లోడ్ చేయబడింది", "క్యూలో: %1\$d", "మొత్తం %1\$d%%", "డౌన్‌లోడ్‌లను తెరవండి", "కనిష్టీకరించు", "డౌన్‌లోడ్ వివరాలు చూపు", "%1\$d విఫలమయ్యాయి"),
    "mr" to DownloadProgressCopy("%2\$d पैकी %1\$d डाउनलोड केले", "रांगेत: %1\$d", "एकूण %1\$d%%", "डाउनलोड उघडा", "लहान करा", "डाउनलोडचे तपशील दाखवा", "%1\$d अयशस्वी"),
    "gu" to DownloadProgressCopy("%2\$d માંથી %1\$d ડાઉનલોડ કર્યું", "કતારમાં: %1\$d", "કુલ %1\$d%%", "ડાઉનલોડ્સ ખોલો", "નાનું કરો", "ડાઉનલોડની વિગતો બતાવો", "%1\$d નિષ્ફળ")
)

internal fun downloadProgressCopy(code: String): DownloadProgressCopy = localizedValueOrEnglish(downloadProgressCopies, code)

internal fun downloadProgressLocalizationCodes(): Set<String> = downloadProgressCopies.keys
