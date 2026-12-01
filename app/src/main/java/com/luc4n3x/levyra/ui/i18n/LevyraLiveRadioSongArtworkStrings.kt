package com.luc4n3x.levyra.ui.i18n

internal data class LiveRadioSongArtworkCopy(
    val title: String,
    val subtitle: String
)

internal fun liveRadioSongArtworkCopy(code: String): LiveRadioSongArtworkCopy =
    localizedValueOrEnglish(liveRadioSongArtworkCopies, code)

internal fun liveRadioSongArtworkLocalizationCodes(): Set<String> = liveRadioSongArtworkCopies.keys

private val liveRadioSongArtworkCopies: Map<String, LiveRadioSongArtworkCopy> = mapOf(
    "en" to LiveRadioSongArtworkCopy(
        "Song artwork on live radio",
        "Shows the cover of the song on air in Android Auto, notifications and the lock screen instead of the station logo."
    ),
    "it" to LiveRadioSongArtworkCopy(
        "Copertina del brano in radio",
        "Mostra la copertina del brano in onda in Android Auto, nelle notifiche e nella schermata di blocco al posto del logo della stazione."
    ),
    "es" to LiveRadioSongArtworkCopy(
        "Portada de la canción en la radio",
        "Muestra la portada de la canción en antena en Android Auto, las notificaciones y la pantalla de bloqueo en lugar del logotipo de la emisora."
    ),
    "fr" to LiveRadioSongArtworkCopy(
        "Pochette du titre à la radio",
        "Affiche la pochette du titre diffusé dans Android Auto, les notifications et l'écran de verrouillage à la place du logo de la station."
    ),
    "de" to LiveRadioSongArtworkCopy(
        "Song-Cover im Live-Radio",
        "Zeigt in Android Auto, in Benachrichtigungen und auf dem Sperrbildschirm das Cover des laufenden Songs statt des Senderlogos."
    ),
    "pt" to LiveRadioSongArtworkCopy(
        "Capa da música na rádio",
        "Mostra a capa da música em emissão no Android Auto, nas notificações e no ecrã de bloqueio em vez do logótipo da estação."
    ),
    "nl" to LiveRadioSongArtworkCopy(
        "Albumhoes op live radio",
        "Toont in Android Auto, meldingen en het vergrendelscherm de hoes van het nummer dat nu speelt in plaats van het zenderlogo."
    ),
    "pl" to LiveRadioSongArtworkCopy(
        "Okładka utworu w radiu",
        "Pokazuje okładkę granego utworu w Android Auto, powiadomieniach i na ekranie blokady zamiast logo stacji."
    ),
    "ro" to LiveRadioSongArtworkCopy(
        "Coperta piesei la radio",
        "Afișează coperta piesei difuzate în Android Auto, notificări și pe ecranul de blocare în locul siglei postului."
    ),
    "el" to LiveRadioSongArtworkCopy(
        "Εξώφυλλο τραγουδιού στο ραδιόφωνο",
        "Εμφανίζει το εξώφυλλο του τραγουδιού που παίζει στο Android Auto, στις ειδοποιήσεις και στην οθόνη κλειδώματος αντί για το λογότυπο του σταθμού."
    ),
    "sv" to LiveRadioSongArtworkCopy(
        "Låtomslag i liveradio",
        "Visar omslaget till låten som spelas i Android Auto, aviseringar och på låsskärmen i stället för stationens logotyp."
    ),
    "da" to LiveRadioSongArtworkCopy(
        "Sangcover i live radio",
        "Viser coveret til den sang, der spiller, i Android Auto, notifikationer og på låseskærmen i stedet for stationens logo."
    ),
    "cs" to LiveRadioSongArtworkCopy(
        "Obal skladby v rádiu",
        "Zobrazuje obal právě hrané skladby v Android Auto, oznámeních a na zamykací obrazovce místo loga stanice."
    ),
    "sk" to LiveRadioSongArtworkCopy(
        "Obal skladby v rádiu",
        "Zobrazuje obal práve hranej skladby v Android Auto, upozorneniach a na uzamknutej obrazovke namiesto loga stanice."
    ),
    "hr" to LiveRadioSongArtworkCopy(
        "Omot pjesme na radiju",
        "Prikazuje omot pjesme koja se upravo emitira u Android Autu, obavijestima i na zaključanom zaslonu umjesto logotipa postaje."
    ),
    "sr" to LiveRadioSongArtworkCopy(
        "Омот песме на радију",
        "Приказује омот песме која се управо емитује у Android Auto-у, обавештењима и на закључаном екрану уместо логотипа станице."
    ),
    "sq" to LiveRadioSongArtworkCopy(
        "Kopertina e këngës në radio",
        "Shfaq kopertinën e këngës që po transmetohet në Android Auto, njoftime dhe ekranin e kyçjes në vend të logos së stacionit."
    ),
    "bg" to LiveRadioSongArtworkCopy(
        "Обложка на песента в радиото",
        "Показва обложката на звучащата песен в Android Auto, известията и заключения екран вместо логото на станцията."
    ),
    "hu" to LiveRadioSongArtworkCopy(
        "Dalborító az élő rádióban",
        "Az állomás logója helyett a most szóló dal borítóját mutatja az Android Autóban, az értesítésekben és a lezárási képernyőn."
    ),
    "fi" to LiveRadioSongArtworkCopy(
        "Kappaleen kansikuva radiossa",
        "Näyttää soivan kappaleen kansikuvan Android Autossa, ilmoituksissa ja lukitusnäytöllä aseman logon sijaan."
    ),
    "et" to LiveRadioSongArtworkCopy(
        "Loo kaanepilt raadios",
        "Näitab Android Autos, teavitustes ja lukustuskuval jaama logo asemel parajasti mängiva loo kaanepilti."
    ),
    "nb" to LiveRadioSongArtworkCopy(
        "Sangomslag på direkteradio",
        "Viser omslaget til sangen som spilles i Android Auto, varsler og på låseskjermen i stedet for stasjonslogoen."
    ),
    "ca" to LiveRadioSongArtworkCopy(
        "Portada de la cançó a la ràdio",
        "Mostra la portada de la cançó en antena a Android Auto, a les notificacions i a la pantalla de bloqueig en lloc del logotip de l'emissora."
    ),
    "uk" to LiveRadioSongArtworkCopy(
        "Обкладинка пісні на радіо",
        "Показує обкладинку пісні в ефірі в Android Auto, сповіщеннях і на екрані блокування замість логотипа станції."
    ),
    "ru" to LiveRadioSongArtworkCopy(
        "Обложка трека на радио",
        "Показывает обложку трека в эфире в Android Auto, уведомлениях и на экране блокировки вместо логотипа станции."
    ),
    "kk" to LiveRadioSongArtworkCopy(
        "Радиодағы ән мұқабасы",
        "Android Auto-да, хабарландыруларда және құлып экранында станция логотипінің орнына эфирдегі әннің мұқабасын көрсетеді."
    ),
    "tr" to LiveRadioSongArtworkCopy(
        "Radyoda şarkı kapağı",
        "Android Auto'da, bildirimlerde ve kilit ekranında istasyon logosu yerine çalan şarkının kapağını gösterir."
    ),
    "ar" to LiveRadioSongArtworkCopy(
        "غلاف الأغنية في الراديو",
        "يعرض غلاف الأغنية المذاعة في Android Auto والإشعارات وشاشة القفل بدلاً من شعار المحطة."
    ),
    "fa" to LiveRadioSongArtworkCopy(
        "کاور آهنگ در رادیو",
        "کاور آهنگ در حال پخش را در Android Auto، اعلان‌ها و صفحه قفل به‌جای لوگوی ایستگاه نشان می‌دهد."
    ),
    "zh" to LiveRadioSongArtworkCopy(
        "电台歌曲封面",
        "在 Android Auto、通知和锁屏上显示正在播放歌曲的封面，而不是电台标志。"
    ),
    "zh-Hant" to LiveRadioSongArtworkCopy(
        "電台歌曲封面",
        "在 Android Auto、通知和鎖定畫面上顯示正在播放歌曲的封面，而不是電台標誌。"
    ),
    "ja" to LiveRadioSongArtworkCopy(
        "ラジオの曲のジャケット",
        "Android Auto、通知、ロック画面で、局のロゴの代わりに放送中の曲のジャケットを表示します。"
    ),
    "ko" to LiveRadioSongArtworkCopy(
        "라디오 곡 커버",
        "Android Auto, 알림, 잠금 화면에 방송국 로고 대신 재생 중인 곡의 커버를 표시합니다."
    ),
    "hi" to LiveRadioSongArtworkCopy(
        "रेडियो पर गाने का कवर",
        "Android Auto, सूचनाओं और लॉक स्क्रीन पर स्टेशन लोगो की जगह चल रहे गाने का कवर दिखाता है।"
    ),
    "bn" to LiveRadioSongArtworkCopy(
        "রেডিওতে গানের কভার",
        "Android Auto, বিজ্ঞপ্তি ও লক স্ক্রিনে স্টেশনের লোগোর বদলে বাজতে থাকা গানের কভার দেখায়।"
    ),
    "id" to LiveRadioSongArtworkCopy(
        "Sampul lagu di radio",
        "Menampilkan sampul lagu yang sedang diputar di Android Auto, notifikasi, dan layar kunci, bukan logo stasiun."
    ),
    "ms" to LiveRadioSongArtworkCopy(
        "Kulit lagu di radio",
        "Memaparkan kulit lagu yang sedang dimainkan dalam Android Auto, pemberitahuan dan skrin kunci, bukan logo stesen."
    ),
    "vi" to LiveRadioSongArtworkCopy(
        "Ảnh bìa bài hát trên radio",
        "Hiển thị ảnh bìa bài hát đang phát trên Android Auto, thông báo và màn hình khóa thay cho logo của đài."
    ),
    "th" to LiveRadioSongArtworkCopy(
        "ปกเพลงในวิทยุ",
        "แสดงปกเพลงที่กำลังออกอากาศใน Android Auto การแจ้งเตือน และหน้าจอล็อก แทนโลโก้สถานี"
    ),
    "fil" to LiveRadioSongArtworkCopy(
        "Cover ng kanta sa radyo",
        "Ipinapakita ang cover ng kantang tumutugtog sa Android Auto, mga notification at lock screen sa halip na logo ng istasyon."
    ),
    "he" to LiveRadioSongArtworkCopy(
        "עטיפת השיר ברדיו",
        "מציג את עטיפת השיר המשודר ב-Android Auto, בהתראות ובמסך הנעילה במקום הלוגו של התחנה."
    ),
    "ur" to LiveRadioSongArtworkCopy(
        "ریڈیو پر گانے کا کور",
        "Android Auto، اطلاعات اور لاک اسکرین پر اسٹیشن کے لوگو کی جگہ چلنے والے گانے کا کور دکھاتا ہے۔"
    ),
    "ta" to LiveRadioSongArtworkCopy(
        "வானொலியில் பாடல் அட்டைப்படம்",
        "Android Auto, அறிவிப்புகள் மற்றும் பூட்டுத் திரையில் நிலைய லோகோவுக்குப் பதிலாக ஒலிக்கும் பாடலின் அட்டைப்படத்தைக் காட்டும்."
    ),
    "te" to LiveRadioSongArtworkCopy(
        "రేడియోలో పాట కవర్",
        "Android Auto, నోటిఫికేషన్‌లు మరియు లాక్ స్క్రీన్‌లో స్టేషన్ లోగోకు బదులుగా ప్రసారమవుతున్న పాట కవర్‌ను చూపుతుంది."
    ),
    "mr" to LiveRadioSongArtworkCopy(
        "रेडिओवर गाण्याचे कव्हर",
        "Android Auto, सूचना आणि लॉक स्क्रीनवर स्टेशनच्या लोगोऐवजी सुरू असलेल्या गाण्याचे कव्हर दाखवते."
    ),
    "gu" to LiveRadioSongArtworkCopy(
        "રેડિયો પર ગીતનું કવર",
        "Android Auto, સૂચનાઓ અને લૉક સ્ક્રીન પર સ્ટેશનના લોગોને બદલે વાગી રહેલા ગીતનું કવર બતાવે છે."
    ),
    "pt-BR" to LiveRadioSongArtworkCopy(
        "Capa da música na rádio",
        "Mostra a capa da música no ar no Android Auto, nas notificações e na tela de bloqueio em vez do logotipo da estação."
    )
)
