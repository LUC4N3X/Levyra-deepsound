package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.data.editorial.EditorialPick

private data class EditorialPickTitles(
    val viral: String,
    val fresh: String,
    val rising: String,
    val viralLabel: String,
    val freshLabel: String,
    val risingLabel: String,
    val urban: String,
    val urbanLabel: String,
    val happy: String,
    val happyLabel: String
)

private val editorialPickTitles = mapOf(
    "en" to EditorialPickTitles("Viral right now", "Fresh this week", "Rising artists", "Viral hits", "New music", "Emerging", "Rap & R&B", "Urban", "Feeling happy", "Good vibes"),
    "it" to EditorialPickTitles("Virali adesso", "Novità della settimana", "Artisti emergenti", "Hit virali", "Nuova musica", "Emergenti", "Rap e R&B", "Urban", "Di buon umore", "Buonumore"),
    "es" to EditorialPickTitles("Virales ahora", "Novedades de la semana", "Artistas emergentes", "Éxitos virales", "Música nueva", "Emergentes", "Rap y R&B", "Urbano", "De buen humor", "Buen rollo"),
    "fr" to EditorialPickTitles("Viral en ce moment", "Nouveautés de la semaine", "Artistes émergents", "Hits viraux", "Nouveautés", "Émergents", "Rap et R&B", "Urbain", "Bonne humeur", "Feel good"),
    "de" to EditorialPickTitles("Gerade viral", "Neu diese Woche", "Aufstrebende Acts", "Virale Hits", "Neue Musik", "Newcomer", "Rap & R&B", "Urban", "Gute Laune", "Feel-Good"),
    "pt" to EditorialPickTitles("Virais agora", "Novidades da semana", "Artistas em ascensão", "Hits virais", "Música nova", "Revelações", "Rap e R&B", "Urbano", "Bom humor", "Boa vibe"),
    "pt-BR" to EditorialPickTitles("Virais agora", "Novidades da semana", "Artistas em ascensão", "Hits virais", "Música nova", "Revelações", "Rap e R&B", "Urbano", "Bom humor", "Boa vibe"),
    "nl" to EditorialPickTitles("Nu viraal", "Nieuw deze week", "Opkomende artiesten", "Virale hits", "Nieuwe muziek", "Opkomend", "Rap & R&B", "Urban", "Goed gehumeurd", "Feelgood"),
    "pl" to EditorialPickTitles("Viralowe teraz", "Nowości tygodnia", "Wschodzące gwiazdy", "Viralowe hity", "Nowa muzyka", "Debiuty", "Rap i R&B", "Urban", "Dobry humor", "Dobre wibracje"),
    "ro" to EditorialPickTitles("Virale acum", "Noutățile săptămânii", "Artiști în ascensiune", "Hituri virale", "Muzică nouă", "În ascensiune", "Rap și R&B", "Urban", "Bună dispoziție", "Vibrații bune"),
    "el" to EditorialPickTitles("Viral τώρα", "Νέα της εβδομάδας", "Ανερχόμενοι καλλιτέχνες", "Viral επιτυχίες", "Νέα μουσική", "Ανερχόμενοι", "Ραπ και R&B", "Urban", "Καλή διάθεση", "Feel good"),
    "sv" to EditorialPickTitles("Virala just nu", "Nytt den här veckan", "Kommande artister", "Virala hits", "Ny musik", "Nykomlingar", "Rap & R&B", "Urban", "På gott humör", "Feelgood"),
    "da" to EditorialPickTitles("Virale lige nu", "Nyt i denne uge", "Kunstnere på vej frem", "Virale hits", "Ny musik", "Nye navne", "Rap & R&B", "Urban", "I godt humør", "Feelgood"),
    "cs" to EditorialPickTitles("Virální teď", "Novinky týdne", "Nastupující umělci", "Virální hity", "Nová hudba", "Objevy", "Rap a R&B", "Urban", "Dobrá nálada", "Pohodovky"),
    "sk" to EditorialPickTitles("Virálne teraz", "Novinky týždňa", "Nastupujúci umelci", "Virálne hity", "Nová hudba", "Objavy", "Rap a R&B", "Urban", "Dobrá nálada", "Pohodovky"),
    "hr" to EditorialPickTitles("Viralno sada", "Novo ovaj tjedan", "Izvođači u usponu", "Viralni hitovi", "Nova glazba", "Nova imena", "Rap i R&B", "Urban", "Dobro raspoloženje", "Pozitivne vibre"),
    "sr" to EditorialPickTitles("Вирално сада", "Ново ове недеље", "Извођачи у успону", "Вирални хитови", "Нова музика", "Нова имена", "Реп и R&B", "Урбано", "Добро расположење", "Позитивне вибре"),
    "sq" to EditorialPickTitles("Virale tani", "Të rejat e javës", "Artistë në ngritje", "Hite virale", "Muzikë e re", "Në ngritje", "Rap dhe R&B", "Urban", "Humor i mirë", "Vibe pozitive"),
    "bg" to EditorialPickTitles("Вирусни сега", "Новото тази седмица", "Изгряващи изпълнители", "Вирусни хитове", "Нова музика", "Нови имена", "Рап и R&B", "Урбан", "Добро настроение", "Позитивни вибрации"),
    "hu" to EditorialPickTitles("Most virális", "A hét újdonságai", "Feltörekvő előadók", "Virális slágerek", "Új zene", "Feltörekvők", "Rap és R&B", "Urban", "Jó kedvvel", "Jókedv"),
    "fi" to EditorialPickTitles("Viraalit nyt", "Viikon uutuudet", "Nousevat artistit", "Viraalihitit", "Uutta musiikkia", "Nousijat", "Rap & R&B", "Urban", "Hyvällä tuulella", "Hyvän mielen"),
    "et" to EditorialPickTitles("Praegu viraalne", "Nädala uudised", "Tõusvad artistid", "Viraalsed hitid", "Uus muusika", "Tõusjad", "Räpp ja R&B", "Urban", "Hea tuju", "Hea meel"),
    "nb" to EditorialPickTitles("Virale nå", "Nytt denne uken", "Artister på vei opp", "Virale hits", "Ny musikk", "Nye navn", "Rap og R&B", "Urban", "Godt humør", "Feelgood"),
    "ca" to EditorialPickTitles("Virals ara", "Novetats de la setmana", "Artistes emergents", "Èxits virals", "Música nova", "Emergents", "Rap i R&B", "Urbà", "De bon humor", "Bon rotllo"),
    "uk" to EditorialPickTitles("Вірусне зараз", "Новинки тижня", "Нові імена", "Вірусні хіти", "Нова музика", "Нові імена", "Реп і R&B", "Урбан", "Гарний настрій", "Позитив"),
    "ru" to EditorialPickTitles("Вирусное сейчас", "Новинки недели", "Восходящие звёзды", "Вирусные хиты", "Новая музыка", "Новые имена", "Рэп и R&B", "Урбан", "Хорошее настроение", "Позитив"),
    "kk" to EditorialPickTitles("Қазір вирусты", "Апта жаңалықтары", "Жаңа есімдер", "Вирусты хиттер", "Жаңа музыка", "Жаңа есімдер", "Рэп және R&B", "Урбан", "Жақсы көңіл-күй", "Позитив"),
    "tr" to EditorialPickTitles("Şu an viral", "Haftanın yenileri", "Yükselen sanatçılar", "Viral hitler", "Yeni müzik", "Yükselenler", "Rap ve R&B", "Urban", "Keyifli anlar", "İyi hisler"),
    "ar" to EditorialPickTitles("الأكثر انتشارًا الآن", "جديد هذا الأسبوع", "فنانون صاعدون", "أغانٍ رائجة", "موسيقى جديدة", "مواهب صاعدة", "راب وآر أند بي", "أوربان", "مزاج سعيد", "طاقة إيجابية"),
    "fa" to EditorialPickTitles("پرطرفدارهای وایرال", "تازه‌های این هفته", "هنرمندان نوظهور", "آهنگ‌های وایرال", "موسیقی تازه", "نوظهورها", "رپ و آر اند بی", "اربن", "حال خوب", "انرژی مثبت"),
    "zh" to EditorialPickTitles("正在爆红", "本周新歌", "新锐歌手", "热门爆款", "新歌", "新锐", "说唱与 R&B", "都市", "好心情", "正能量"),
    "zh-Hant" to EditorialPickTitles("正在爆紅", "本週新歌", "新銳歌手", "熱門爆款", "新歌", "新銳", "饒舌與 R&B", "都會", "好心情", "正能量"),
    "ja" to EditorialPickTitles("いまバズってる", "今週の新曲", "注目の新人", "バズヒット", "新曲", "ネクスト", "ヒップホップ & R&B", "アーバン", "ハッピー気分", "フィールグッド"),
    "ko" to EditorialPickTitles("지금 바이럴", "이번 주 신곡", "떠오르는 아티스트", "바이럴 히트", "신곡", "라이징", "랩 & R&B", "어반", "기분 좋은 날", "필굿"),
    "hi" to EditorialPickTitles("अभी वायरल", "इस हफ़्ते के नए गाने", "उभरते कलाकार", "वायरल हिट्स", "नया संगीत", "उभरते सितारे", "रैप और R&B", "अर्बन", "खुशनुमा मूड", "फील गुड"),
    "bn" to EditorialPickTitles("এখন ভাইরাল", "এই সপ্তাহের নতুন গান", "উদীয়মান শিল্পী", "ভাইরাল হিট", "নতুন গান", "উদীয়মান", "র‍্যাপ ও R&B", "আরবান", "খুশির মেজাজ", "ফিল গুড"),
    "ur" to EditorialPickTitles("ابھی وائرل", "اس ہفتے کے نئے گانے", "ابھرتے فنکار", "وائرل ہٹس", "نئی موسیقی", "ابھرتے فنکار", "ریپ اور R&B", "اربن", "خوشگوار موڈ", "فیل گڈ"),
    "ta" to EditorialPickTitles("இப்போது வைரல்", "இந்த வார புதியவை", "வளர்ந்து வரும் கலைஞர்கள்", "வைரல் ஹிட்ஸ்", "புதிய இசை", "வளரும் கலைஞர்கள்", "ராப் & R&B", "அர்பன்", "மகிழ்ச்சியான மனநிலை", "ஃபீல் குட்"),
    "te" to EditorialPickTitles("ఇప్పుడు వైరల్", "ఈ వారం కొత్తవి", "ఎదుగుతున్న కళాకారులు", "వైరల్ హిట్స్", "కొత్త సంగీతం", "ఎదుగుతున్నవారు", "ర్యాప్ & R&B", "అర్బన్", "సంతోషకరమైన మూడ్", "ఫీల్ గుడ్"),
    "mr" to EditorialPickTitles("आत्ता व्हायरल", "या आठवड्यातील नवीन", "उदयोन्मुख कलाकार", "व्हायरल हिट्स", "नवीन संगीत", "उदयोन्मुख", "रॅप आणि R&B", "अर्बन", "आनंदी मूड", "फील गुड"),
    "gu" to EditorialPickTitles("અત્યારે વાયરલ", "આ અઠવાડિયાના નવા ગીતો", "ઉભરતા કલાકારો", "વાયરલ હિટ્સ", "નવું સંગીત", "ઉભરતા", "રેપ અને R&B", "અર્બન", "ખુશનુમા મૂડ", "ફીલ ગુડ"),
    "id" to EditorialPickTitles("Lagi viral", "Rilisan baru minggu ini", "Artis pendatang baru", "Hit viral", "Musik baru", "Pendatang baru", "Rap & R&B", "Urban", "Suasana ceria", "Good vibes"),
    "ms" to EditorialPickTitles("Tular sekarang", "Baharu minggu ini", "Artis sedang meningkat", "Hit tular", "Muzik baharu", "Bakat baharu", "Rap & R&B", "Urban", "Rasa gembira", "Good vibes"),
    "vi" to EditorialPickTitles("Đang viral", "Mới trong tuần", "Nghệ sĩ đang lên", "Hit viral", "Nhạc mới", "Tài năng mới", "Rap & R&B", "Urban", "Tâm trạng vui", "Good vibes"),
    "th" to EditorialPickTitles("กำลังไวรัล", "ใหม่สัปดาห์นี้", "ศิลปินดาวรุ่ง", "เพลงไวรัล", "เพลงใหม่", "ดาวรุ่ง", "แร็ปและ R&B", "เออร์เบิน", "อารมณ์ดี", "ฟีลกู๊ด"),
    "fil" to EditorialPickTitles("Viral ngayon", "Bago ngayong linggo", "Mga sumisikat na artist", "Viral na hit", "Bagong musika", "Sumisikat", "Rap at R&B", "Urban", "Masayang mood", "Good vibes"),
    "he" to EditorialPickTitles("ויראלי עכשיו", "חדש השבוע", "אמנים עולים", "להיטים ויראליים", "מוזיקה חדשה", "כוכבים עולים", "ראפ ו־R&B", "אורבן", "מצב רוח טוב", "אנרגיות טובות")
)

internal fun editorialPickTitle(pick: EditorialPick, code: String): String {
    val titles = localizedValueOrEnglish(editorialPickTitles, code)
    return when (pick) {
        EditorialPick.Happy -> titles.happy
        EditorialPick.Viral -> titles.viral
        EditorialPick.Fresh -> titles.fresh
        EditorialPick.Rising -> titles.rising
        EditorialPick.Urban -> titles.urban
    }
}

internal fun editorialPickLabel(pick: EditorialPick, code: String): String {
    val titles = localizedValueOrEnglish(editorialPickTitles, code)
    return when (pick) {
        EditorialPick.Happy -> titles.happyLabel
        EditorialPick.Viral -> titles.viralLabel
        EditorialPick.Fresh -> titles.freshLabel
        EditorialPick.Rising -> titles.risingLabel
        EditorialPick.Urban -> titles.urbanLabel
    }
}
