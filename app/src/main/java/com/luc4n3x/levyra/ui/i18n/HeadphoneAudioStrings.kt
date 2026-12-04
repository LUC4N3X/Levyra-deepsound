package com.luc4n3x.levyra.ui.i18n

object HeadphoneAudioStrings {
    fun title(languageCode: String): String = localizedValueOrEnglish(copy, languageCode).first
    fun subtitle(languageCode: String): String = localizedValueOrEnglish(copy, languageCode).second
    fun localizationCodes(): Set<String> = copy.keys

    private val copy = mapOf(
        "en" to ("Headphone space" to "Virtual speakers for headphones. Optional; original sound when off."),
        "it" to ("Spazio in cuffia" to "Diffusori virtuali per le cuffie. Facoltativo; suono originale se disattivato."),
        "es" to ("Espacio en auriculares" to "Altavoces virtuales para auriculares. Opcional; sonido original al desactivarlo."),
        "fr" to ("Espace au casque" to "Enceintes virtuelles pour casque. Facultatif ; son original si désactivé."),
        "de" to ("Kopfhörer-Raumklang" to "Virtuelle Lautsprecher für Kopfhörer. Optional; ausgeschaltet bleibt der Originalklang."),
        "pt" to ("Espaço nos auscultadores" to "Colunas virtuais para auscultadores. Opcional; som original quando desligado."),
        "pt-BR" to ("Espaço nos fones" to "Caixas virtuais para fones. Opcional; som original quando desativado."),
        "nl" to ("Hoofdtelefoonruimte" to "Virtuele luidsprekers voor hoofdtelefoons. Optioneel; oorspronkelijk geluid indien uit."),
        "pl" to ("Przestrzeń w słuchawkach" to "Wirtualne głośniki dla słuchawek. Opcjonalne; oryginalny dźwięk po wyłączeniu."),
        "ro" to ("Spațiu în căști" to "Difuzoare virtuale pentru căști. Opțional; sunet original când este oprit."),
        "el" to ("Χώρος ακουστικών" to "Εικονικά ηχεία για ακουστικά. Προαιρετικό· αρχικός ήχος όταν είναι ανενεργό."),
        "sv" to ("Hörlursrymd" to "Virtuella högtalare för hörlurar. Valfritt; originalljud när det är avstängt."),
        "da" to ("Hovedtelefonrum" to "Virtuelle højttalere til hovedtelefoner. Valgfrit; originallyd når slået fra."),
        "cs" to ("Prostor ve sluchátkách" to "Virtuální reproduktory pro sluchátka. Volitelné; původní zvuk při vypnutí."),
        "sk" to ("Priestor v slúchadlách" to "Virtuálne reproduktory pre slúchadlá. Voliteľné; pôvodný zvuk pri vypnutí."),
        "hr" to ("Prostor u slušalicama" to "Virtualni zvučnici za slušalice. Neobavezno; izvorni zvuk kad je isključeno."),
        "sr" to ("Простор у слушалицама" to "Виртуелни звучници за слушалице. Опционо; изворни звук када је искључено."),
        "sq" to ("Hapësira në kufje" to "Altoparlantë virtualë për kufje. Opsionale; tingulli origjinal kur është çaktivizuar."),
        "bg" to ("Пространство в слушалки" to "Виртуални говорители за слушалки. По избор; оригинален звук при изключване."),
        "hu" to ("Fejhallgatótér" to "Virtuális hangszórók fejhallgatóhoz. Választható; kikapcsolva eredeti hang."),
        "fi" to ("Kuuloketila" to "Virtuaalikaiuttimet kuulokkeille. Valinnainen; alkuperäinen ääni pois käytöstä."),
        "et" to ("Kõrvaklapiruum" to "Virtuaalsed kõlarid kõrvaklappidele. Valikuline; väljalülitatult algne heli."),
        "nb" to ("Hodetelefonrom" to "Virtuelle høyttalere for hodetelefoner. Valgfritt; original lyd når det er av."),
        "ca" to ("Espai als auriculars" to "Altaveus virtuals per a auriculars. Opcional; so original quan es desactiva."),
        "uk" to ("Простір у навушниках" to "Віртуальні колонки для навушників. Необов’язково; оригінальний звук після вимкнення."),
        "ru" to ("Пространство в наушниках" to "Виртуальные колонки для наушников. По желанию; исходный звук при отключении."),
        "kk" to ("Құлаққап кеңістігі" to "Құлаққапқа арналған виртуалды динамиктер. Міндетті емес; өшірілсе бастапқы дыбыс."),
        "tr" to ("Kulaklık alanı" to "Kulaklıklar için sanal hoparlörler. İsteğe bağlı; kapalıyken özgün ses."),
        "ar" to ("مساحة سماعات الرأس" to "مكبرات افتراضية لسماعات الرأس. اختياري؛ الصوت الأصلي عند الإيقاف."),
        "fa" to ("فضای هدفون" to "بلندگوهای مجازی برای هدفون. اختیاری؛ صدای اصلی هنگام خاموش بودن."),
        "zh" to ("耳机声场" to "为耳机提供虚拟扬声器。可选功能；关闭后保留原始声音。"),
        "zh-Hant" to ("耳機聲場" to "為耳機提供虛擬喇叭。選用功能；關閉後保留原始聲音。"),
        "ja" to ("ヘッドホン空間" to "ヘッドホン用の仮想スピーカー。任意機能で、オフ時は元の音です。"),
        "ko" to ("헤드폰 공간" to "헤드폰용 가상 스피커입니다. 선택 기능이며 끄면 원래 소리로 재생합니다."),
        "hi" to ("हेडफ़ोन स्पेस" to "हेडफ़ोन के लिए वर्चुअल स्पीकर। वैकल्पिक; बंद होने पर मूल ध्वनि।"),
        "bn" to ("হেডফোন স্পেস" to "হেডফোনের জন্য ভার্চুয়াল স্পিকার। ঐচ্ছিক; বন্ধ থাকলে মূল শব্দ।"),
        "id" to ("Ruang headphone" to "Speaker virtual untuk headphone. Opsional; suara asli saat dimatikan."),
        "ms" to ("Ruang fon kepala" to "Pembesar suara maya untuk fon kepala. Pilihan; bunyi asal apabila dimatikan."),
        "vi" to ("Không gian tai nghe" to "Loa ảo dành cho tai nghe. Tùy chọn; âm thanh gốc khi tắt."),
        "th" to ("พื้นที่เสียงหูฟัง" to "ลำโพงเสมือนสำหรับหูฟัง เลือกเปิดได้ ปิดเพื่อใช้เสียงต้นฉบับ"),
        "fil" to ("Espasyo sa headphone" to "Mga virtual speaker para sa headphone. Opsyonal; orihinal na tunog kapag naka-off."),
        "he" to ("מרחב אוזניות" to "רמקולים וירטואליים לאוזניות. אופציונלי; הצליל המקורי כשהאפשרות כבויה."),
        "ur" to ("ہیڈفون کی وسعت" to "ہیڈفون کے لیے ورچوئل اسپیکر۔ اختیاری؛ بند ہونے پر اصل آواز۔"),
        "ta" to ("ஹெட்ஃபோன் வெளி" to "ஹெட்ஃபோனுக்கான மெய்நிகர் ஸ்பீக்கர்கள். விருப்பமானது; அணைத்தால் அசல் ஒலி."),
        "te" to ("హెడ్‌ఫోన్ స్థలం" to "హెడ్‌ఫోన్ల కోసం వర్చువల్ స్పీకర్లు. ఐచ్ఛికం; ఆఫ్ చేస్తే అసలు ధ్వని."),
        "mr" to ("हेडफोन अवकाश" to "हेडफोनसाठी आभासी स्पीकर. ऐच्छिक; बंद केल्यावर मूळ आवाज."),
        "gu" to ("હેડફોન અવકાશ" to "હેડફોન માટે વર્ચ્યુઅલ સ્પીકર. વૈકલ્પિક; બંધ હોય ત્યારે મૂળ અવાજ.")
    )
}
