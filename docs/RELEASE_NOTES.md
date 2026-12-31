# Levyra 3.3.0

## Highlights

Levyra runs on the Mac now, both Apple silicon and Intel. On Android it can stay over your other apps as a small floating player, and on every platform you can hide the Home playlists you never open.

Playback got a lot of work too. When YouTube refuses a song, Levyra changes the guest ID it uses and tries that same song again.

<!-- levyra-highlights
{
"en": ["On Android, a small floating player can stay on top of your other apps.", "Hide the Home playlists you don't want, and add a song to several playlists in one go.", "When YouTube refuses a song, Levyra tries the same one again. Search puts the original above its covers.", "Downloaded songs keep their lyrics offline, and Levyra now runs on Mac too."],
"it": ["Su Android un piccolo player può restare sopra le altre app.", "Puoi nascondere dalla Home le playlist che non ti interessano e aggiungere un brano a più playlist in una volta sola.", "Quando YouTube rifiuta un brano, Levyra riprova con lo stesso. La ricerca mette l'originale sopra le cover.", "I brani scaricati tengono i testi anche offline, e Levyra ora c'è anche per Mac."],
"es": ["En Android, un pequeño reproductor flotante puede quedarse encima de tus otras apps.", "Oculta de Inicio las listas que no te interesan y añade una canción a varias listas de una vez.", "Cuando YouTube rechaza una canción, Levyra vuelve a intentarlo con la misma. La búsqueda pone la original por encima de las versiones.", "Las canciones descargadas conservan la letra sin conexión, y Levyra ya funciona también en Mac."],
"fr": ["Sur Android, un petit lecteur flottant peut rester au-dessus de vos autres applis.", "Masquez de l'accueil les playlists qui ne vous intéressent pas, et ajoutez un titre à plusieurs playlists en une seule fois.", "Quand YouTube refuse un titre, Levyra réessaie avec le même. La recherche place l'original au-dessus des reprises.", "Les titres téléchargés gardent leurs paroles hors ligne, et Levyra fonctionne désormais aussi sur Mac."],
"de": ["Auf Android kann ein kleiner schwebender Player über deinen anderen Apps bleiben.", "Blende Playlists auf der Startseite aus, die du nicht willst, und füge einen Song in einem Rutsch mehreren Playlists hinzu.", "Wenn YouTube einen Song ablehnt, versucht Levyra denselben noch einmal. Die Suche zeigt das Original über den Coverversionen.", "Heruntergeladene Songs behalten ihre Texte auch offline, und Levyra läuft jetzt auch auf dem Mac."],
"pt": ["No Android, um pequeno leitor flutuante pode ficar por cima das outras apps.", "Esconde do Início as listas que não queres e adiciona uma música a várias listas de uma só vez.", "Quando o YouTube recusa uma música, o Levyra tenta outra vez a mesma. A pesquisa põe a original acima das versões.", "As músicas transferidas mantêm a letra offline, e o Levyra já funciona também no Mac."],
"pt-BR": ["No Android, um pequeno player flutuante pode ficar por cima dos seus outros apps.", "Oculte do Início as playlists que você não quer e adicione uma música a várias playlists de uma vez só.", "Quando o YouTube recusa uma música, o Levyra tenta a mesma de novo. A busca coloca a original acima dos covers.", "As músicas baixadas mantêm a letra offline, e o Levyra agora também roda no Mac."],
"nl": ["Op Android kan een kleine zwevende speler boven je andere apps blijven staan.", "Verberg afspeellijsten die je niet wilt op Home en voeg een nummer in één keer aan meerdere afspeellijsten toe.", "Als YouTube een nummer weigert, probeert Levyra hetzelfde nummer opnieuw. Zoeken zet het origineel boven de covers.", "Gedownloade nummers houden offline hun songtekst, en Levyra werkt nu ook op de Mac."],
"pl": ["Na Androidzie mały pływający odtwarzacz może zostać nad innymi aplikacjami.", "Ukryj na stronie głównej playlisty, których nie chcesz, i dodaj utwór do kilku playlist za jednym razem.", "Gdy YouTube odrzuci utwór, Levyra próbuje jeszcze raz z tym samym. Wyszukiwarka pokazuje oryginał nad coverami.", "Pobrane utwory zachowują tekst także offline, a Levyra działa teraz również na Macu."],
"ro": ["Pe Android, un mic player flotant poate rămâne deasupra celorlalte aplicații.", "Ascunde de pe pagina principală listele de redare pe care nu le vrei și adaugă o melodie în mai multe liste dintr-o singură mișcare.", "Când YouTube refuză o melodie, Levyra o încearcă din nou pe aceeași. Căutarea pune originalul deasupra coverurilor.", "Melodiile descărcate își păstrează versurile și offline, iar Levyra merge acum și pe Mac."],
"el": ["Στο Android, ένας μικρός αιωρούμενος player μπορεί να μένει πάνω από τις άλλες εφαρμογές.", "Κρύψε από την Αρχική τις playlist που δεν θέλεις και πρόσθεσε ένα τραγούδι σε πολλές playlist με τη μία.", "Όταν το YouTube αρνείται ένα τραγούδι, το Levyra δοκιμάζει ξανά το ίδιο. Η αναζήτηση βάζει το πρωτότυπο πάνω από τις διασκευές.", "Τα τραγούδια που έχεις κατεβάσει κρατούν τους στίχους και εκτός σύνδεσης, και το Levyra τρέχει πλέον και σε Mac."],
"sv": ["På Android kan en liten flytande spelare ligga kvar ovanpå dina andra appar.", "Dölj spellistor du inte vill ha på startsidan och lägg till en låt i flera spellistor på en gång.", "När YouTube nekar en låt försöker Levyra med samma låt igen. Sökningen visar originalet ovanför covers.", "Nedladdade låtar behåller sin text offline, och Levyra finns nu även för Mac."],
"da": ["På Android kan en lille flydende afspiller blive liggende oven på dine andre apps.", "Skjul de afspilningslister på forsiden, du ikke vil have, og føj en sang til flere afspilningslister på én gang.", "Når YouTube afviser en sang, prøver Levyra den samme igen. Søgningen viser originalen over coverversionerne.", "Downloadede sange beholder deres tekst offline, og Levyra kører nu også på Mac."],
"cs": ["Na Androidu může malý plovoucí přehrávač zůstat nad ostatními aplikacemi.", "Skryj na domovské stránce playlisty, které nechceš, a přidej skladbu do několika playlistů najednou.", "Když YouTube skladbu odmítne, Levyra zkusí znovu tu samou. Vyhledávání řadí originál nad covery.", "Stažené skladby si nechávají text i offline a Levyra teď běží i na Macu."],
"sk": ["Na Androide môže malý plávajúci prehrávač zostať nad ostatnými aplikáciami.", "Skry na domovskej stránke playlisty, ktoré nechceš, a pridaj skladbu do viacerých playlistov naraz.", "Keď YouTube skladbu odmietne, Levyra skúsi znova tú istú. Vyhľadávanie radí originál nad covery.", "Stiahnuté skladby si nechávajú text aj offline a Levyra teraz beží aj na Macu."],
"bn": ["Android-এ একটি ছোট ভাসমান প্লেয়ার আপনার অন্য অ্যাপের উপরে থাকতে পারে।", "যে প্লেলিস্ট চান না সেগুলো হোম থেকে লুকিয়ে রাখুন, আর একবারেই একটি গান কয়েকটি প্লেলিস্টে যোগ করুন।", "YouTube কোনো গান ফিরিয়ে দিলে Levyra সেই একই গান আবার চেষ্টা করে। সার্চে আসল গানটি কভারের উপরে থাকে।", "ডাউনলোড করা গানের লিরিক্স অফলাইনেও থাকে, আর Levyra এখন Mac-এও চলে।"],
"kk": ["Android-та шағын қалқымалы ойнатқыш басқа қолданбалардың үстінде тұра алады.", "Басты беттен қажет емес ойнату тізімдерін жасырып, әнді бірден бірнеше тізімге қосыңыз.", "YouTube әннен бас тартса, Levyra сол әнді қайта қосып көреді. Іздеу түпнұсқаны каверлерден жоғары қояды.", "Жүктелген әндердің мәтіні офлайн да сақталады, ал Levyra енді Mac-та да жұмыс істейді."],
"sr": ["На Android-у мали плутајући плејер може да остане преко других апликација.", "Сакриј са почетне плејлисте које не желиш и додај песму у више плејлиста одједном.", "Када YouTube одбије песму, Levyra поново покушава са истом. Претрага ставља оригинал изнад обрада.", "Преузете песме задржавају текст и офлајн, а Levyra сада ради и на Mac-у."],
"sq": ["Në Android, një luajtës i vogël pluskues mund të qëndrojë mbi aplikacionet e tjera.", "Fshih nga Kreu listat që nuk i do dhe shto një këngë në disa lista njëherësh.", "Kur YouTube refuzon një këngë, Levyra provon sërish të njëjtën. Kërkimi e vendos origjinalin mbi kover-at.", "Këngët e shkarkuara i ruajnë tekstet edhe jashtë linje, dhe Levyra tani punon edhe në Mac."],
"hr": ["Na Androidu mali plutajući player može ostati iznad drugih aplikacija.", "Sakrij s početne stranice popise koje ne želiš i dodaj pjesmu na više popisa odjednom.", "Kada YouTube odbije pjesmu, Levyra ponovno pokušava s istom. Pretraživanje stavlja original iznad obrada.", "Preuzete pjesme zadržavaju tekst i izvan mreže, a Levyra sada radi i na Macu."],
"bg": ["На Android малък плаващ плейър може да остане над другите приложения.", "Скрий от началната страница плейлистите, които не искаш, и добави песен в няколко плейлиста наведнъж.", "Когато YouTube откаже песен, Levyra опитва отново със същата. Търсенето поставя оригинала над кавърите.", "Изтеглените песни пазят текста си и офлайн, а Levyra вече работи и на Mac."],
"hu": ["Androidon egy kis lebegő lejátszó a többi alkalmazás felett maradhat.", "Rejtsd el a Kezdőlapról a nem kívánt lejátszási listákat, és adj hozzá egy dalt egyszerre több listához.", "Ha a YouTube visszautasít egy dalt, a Levyra újra megpróbálja ugyanazt. A keresés az eredetit a feldolgozások fölé teszi.", "A letöltött dalok szövege offline is megmarad, és a Levyra már Macen is fut."],
"fi": ["Androidissa pieni kelluva soitin voi pysyä muiden sovellusten päällä.", "Piilota etusivulta soittolistat, joita et halua, ja lisää kappale usealle soittolistalle kerralla.", "Kun YouTube torjuu kappaleen, Levyra yrittää samaa uudelleen. Haku näyttää alkuperäisen coverien yläpuolella.", "Ladattujen kappaleiden sanat säilyvät offline-tilassakin, ja Levyra toimii nyt myös Macilla."],
"et": ["Androidis võib väike hõljuv pleier jääda teiste rakenduste peale.", "Peida avalehelt esitusloendid, mida sa ei soovi, ja lisa lugu korraga mitmesse esitusloendisse.", "Kui YouTube loost keeldub, proovib Levyra sama lugu uuesti. Otsing paneb originaali kaveritest ettepoole.", "Allalaaditud lugude sõnad jäävad alles ka võrguühenduseta ning Levyra töötab nüüd ka Macis."],
"nb": ["På Android kan en liten flytende spiller bli liggende over de andre appene.", "Skjul spillelistene du ikke vil ha på Hjem, og legg en låt til i flere spillelister på én gang.", "Når YouTube avviser en låt, prøver Levyra den samme på nytt. Søket viser originalen over coverversjonene.", "Nedlastede låter beholder teksten uten nett, og Levyra kjører nå også på Mac."],
"ca": ["A Android, un petit reproductor flotant es pot quedar per sobre de les altres apps.", "Amaga d'Inici les llistes que no vols i afegeix una cançó a diverses llistes d'una sola vegada.", "Quan YouTube rebutja una cançó, Levyra ho torna a provar amb la mateixa. La cerca posa l'original per sobre de les versions.", "Les cançons baixades conserven la lletra sense connexió, i Levyra ara també funciona al Mac."],
"uk": ["На Android невеликий плаваючий плеєр може залишатися поверх інших застосунків.", "Приховай з головної плейлисти, які тобі не потрібні, і додавай пісню одразу до кількох плейлистів.", "Коли YouTube відхиляє пісню, Levyra пробує ту саму ще раз. Пошук ставить оригінал вище за кавери.", "Завантажені пісні зберігають текст і офлайн, а Levyra тепер працює і на Mac."],
"ru": ["На Android небольшой плавающий плеер может оставаться поверх других приложений.", "Скрывайте с главной ненужные плейлисты и добавляйте песню сразу в несколько плейлистов.", "Когда YouTube отклоняет песню, Levyra пробует ту же ещё раз. Поиск ставит оригинал выше каверов.", "У скачанных песен текст остаётся и офлайн, а Levyra теперь работает и на Mac."],
"tr": ["Android'de küçük bir kayan oynatıcı diğer uygulamalarının üzerinde kalabiliyor.", "İstemediğin çalma listelerini Ana Sayfa'dan gizle ve bir şarkıyı tek seferde birkaç listeye ekle.", "YouTube bir şarkıyı reddettiğinde Levyra aynı şarkıyı yeniden deniyor. Arama, orijinali cover'ların üstüne koyuyor.", "İndirilen şarkıların sözleri çevrimdışıyken de duruyor ve Levyra artık Mac'te de çalışıyor."],
"ar": ["على Android، يمكن لمشغّل عائم صغير أن يبقى فوق تطبيقاتك الأخرى.", "أخفِ من الصفحة الرئيسية قوائم التشغيل التي لا تريدها، وأضف أغنية إلى عدة قوائم دفعة واحدة.", "عندما يرفض YouTube أغنية، يعيد Levyra المحاولة مع الأغنية نفسها. ويضع البحث النسخة الأصلية فوق الأغلفة الغنائية.", "تحتفظ الأغاني المنزّلة بكلماتها بلا اتصال، ويعمل Levyra الآن على Mac أيضاً."],
"fa": ["در Android، یک پخش‌کننده‌ی شناور کوچک می‌تواند روی برنامه‌های دیگر بماند.", "پلی‌لیست‌هایی را که نمی‌خواهید از خانه پنهان کنید و یک آهنگ را یک‌باره به چند پلی‌لیست اضافه کنید.", "وقتی YouTube آهنگی را رد می‌کند، Levyra همان آهنگ را دوباره امتحان می‌کند. جستجو نسخه‌ی اصلی را بالاتر از کاورها نشان می‌دهد.", "متن آهنگ‌های دانلودشده در حالت آفلاین هم می‌ماند و Levyra حالا روی Mac هم اجرا می‌شود."],
"zh": ["在 Android 上，小巧的悬浮播放器可以停留在其他应用上方。", "可以在首页隐藏不想看到的播放列表，也可以一次把一首歌加入多个播放列表。", "当 YouTube 拒绝播放某首歌时，Levyra 会重新尝试同一首歌。搜索结果会把原唱排在翻唱前面。", "已下载的歌曲离线时也保留歌词，Levyra 现在也支持 Mac。"],
"zh-Hant": ["在 Android 上，小巧的懸浮播放器可以停留在其他應用程式上方。", "可以在首頁隱藏不想看到的播放清單，也可以一次把一首歌加入多個播放清單。", "當 YouTube 拒絕播放某首歌時，Levyra 會重新嘗試同一首歌。搜尋結果會把原唱排在翻唱前面。", "已下載的歌曲離線時也保留歌詞，Levyra 現在也支援 Mac。"],
"ja": ["Android では、小さなフローティングプレーヤーをほかのアプリの上に表示しておけます。", "見たくないプレイリストをホームから隠せます。1 曲を複数のプレイリストに一度に追加することもできます。", "YouTube が曲を拒否したときは、Levyra が同じ曲をもう一度試します。検索ではオリジナルがカバーより上に表示されます。", "ダウンロードした曲の歌詞がオフラインでも表示されます。Levyra は Mac でも使えるようになりました。"],
"ko": ["Android에서 작은 플로팅 플레이어를 다른 앱 위에 띄워 둘 수 있습니다.", "원하지 않는 재생목록을 홈에서 숨기고, 한 곡을 여러 재생목록에 한 번에 추가할 수 있습니다.", "YouTube가 곡을 거부하면 Levyra가 같은 곡을 다시 시도합니다. 검색에서는 원곡이 커버보다 위에 나옵니다.", "다운로드한 곡은 오프라인에서도 가사가 유지되고, Levyra를 이제 Mac에서도 쓸 수 있습니다."],
"hi": ["Android पर एक छोटा फ़्लोटिंग प्लेयर आपके दूसरे ऐप्स के ऊपर रह सकता है।", "जो प्लेलिस्ट नहीं चाहिए उन्हें होम से छिपाएँ, और एक गाना एक ही बार में कई प्लेलिस्ट में जोड़ें।", "YouTube किसी गाने को मना करे तो Levyra उसी गाने को फिर से आज़माता है। खोज में असली गाना कवर से ऊपर आता है।", "डाउनलोड किए गए गानों के बोल ऑफ़लाइन भी रहते हैं, और Levyra अब Mac पर भी चलता है।"],
"id": ["Di Android, pemutar mengambang kecil bisa tetap berada di atas aplikasi lain.", "Sembunyikan playlist yang tidak kamu mau dari Beranda, dan tambahkan satu lagu ke beberapa playlist sekaligus.", "Saat YouTube menolak sebuah lagu, Levyra mencoba lagu yang sama lagi. Pencarian menaruh versi asli di atas cover.", "Lagu yang diunduh tetap punya lirik saat offline, dan Levyra kini juga berjalan di Mac."],
"ur": ["Android پر ایک چھوٹا فلوٹنگ پلیئر آپ کی دوسری ایپس کے اوپر رہ سکتا ہے۔", "جو پلے لسٹس نہیں چاہئیں انہیں ہوم سے چھپائیں، اور ایک گانا ایک ہی بار میں کئی پلے لسٹس میں شامل کریں۔", "جب YouTube کوئی گانا رد کر دے تو Levyra اسی گانے کو دوبارہ آزماتا ہے۔ تلاش میں اصل گانا کورز سے اوپر آتا ہے۔", "ڈاؤن لوڈ کیے گئے گانوں کے بول آف لائن بھی رہتے ہیں، اور Levyra اب Mac پر بھی چلتا ہے۔"],
"ta": ["Android-இல் ஒரு சிறிய மிதக்கும் பிளேயர் மற்ற செயலிகளின் மேல் இருக்க முடியும்.", "வேண்டாத பிளேலிஸ்ட்களை முகப்பிலிருந்து மறைக்கலாம், ஒரு பாடலை ஒரே முறையில் பல பிளேலிஸ்ட்களில் சேர்க்கலாம்.", "YouTube ஒரு பாடலை மறுத்தால், Levyra அதே பாடலை மீண்டும் முயல்கிறது. தேடலில் அசல் பாடல் கவர்களுக்கு மேலே வரும்.", "பதிவிறக்கிய பாடல்களின் வரிகள் ஆஃப்லைனிலும் இருக்கும், Levyra இப்போது Mac-இலும் இயங்குகிறது."],
"te": ["Androidలో ఒక చిన్న ఫ్లోటింగ్ ప్లేయర్ మీ ఇతర యాప్‌ల పైన ఉండగలదు.", "మీకు వద్దనుకున్న ప్లేలిస్ట్‌లను హోమ్ నుంచి దాచండి, ఒక పాటను ఒకేసారి అనేక ప్లేలిస్ట్‌లకు జోడించండి.", "YouTube ఒక పాటను తిరస్కరిస్తే, Levyra అదే పాటను మళ్లీ ప్రయత్నిస్తుంది. వెతుకులాటలో అసలు పాట కవర్‌ల కంటే పైన వస్తుంది.", "డౌన్‌లోడ్ చేసిన పాటల సాహిత్యం ఆఫ్‌లైన్‌లోనూ ఉంటుంది, Levyra ఇప్పుడు Macలో కూడా పనిచేస్తుంది."],
"mr": ["Android वर एक छोटा फ्लोटिंग प्लेयर तुमच्या इतर अ‍ॅप्सच्या वर राहू शकतो.", "नको असलेल्या प्लेलिस्ट होमवरून लपवा, आणि एक गाणे एकाच वेळी अनेक प्लेलिस्टमध्ये जोडा.", "YouTube ने एखादे गाणे नाकारले तर Levyra तेच गाणे पुन्हा वापरून पाहतो. शोधात मूळ गाणे कव्हरच्या वर दिसते.", "डाउनलोड केलेल्या गाण्यांचे बोल ऑफलाइनही राहतात, आणि Levyra आता Mac वरही चालतो."],
"gu": ["Android પર એક નાનું ફ્લોટિંગ પ્લેયર તમારી બીજી ઍપની ઉપર રહી શકે છે.", "ન જોઈતી પ્લેલિસ્ટ હોમ પરથી છુપાવો, અને એક ગીત એકસાથે ઘણી પ્લેલિસ્ટમાં ઉમેરો.", "YouTube કોઈ ગીત નકારે ત્યારે Levyra એ જ ગીત ફરી અજમાવે છે. શોધમાં મૂળ ગીત કવરની ઉપર આવે છે.", "ડાઉનલોડ કરેલાં ગીતોના શબ્દો ઓફલાઇન પણ રહે છે, અને Levyra હવે Mac પર પણ ચાલે છે."],
"ms": ["Di Android, pemain terapung kecil boleh kekal di atas apl lain.", "Sembunyikan senarai main yang anda tidak mahu dari Laman Utama, dan tambah satu lagu ke beberapa senarai main sekali gus.", "Apabila YouTube menolak sesebuah lagu, Levyra mencuba lagu yang sama sekali lagi. Carian meletakkan lagu asal di atas versi cover.", "Lagu yang dimuat turun mengekalkan lirik di luar talian, dan Levyra kini berfungsi di Mac juga."],
"vi": ["Trên Android, một trình phát nổi nhỏ có thể nằm trên các ứng dụng khác.", "Ẩn khỏi Trang chủ những playlist bạn không muốn thấy, và thêm một bài hát vào nhiều playlist cùng lúc.", "Khi YouTube từ chối một bài hát, Levyra thử lại đúng bài đó. Tìm kiếm đặt bản gốc lên trên các bản cover.", "Bài hát đã tải xuống vẫn giữ lời khi ngoại tuyến, và Levyra giờ chạy được trên cả Mac."],
"th": ["บน Android เครื่องเล่นแบบลอยขนาดเล็กอยู่เหนือแอปอื่นได้", "ซ่อนเพลย์ลิสต์ที่ไม่ต้องการจากหน้าหลัก และเพิ่มเพลงหนึ่งลงในหลายเพลย์ลิสต์ได้ในครั้งเดียว", "เมื่อ YouTube ปฏิเสธเพลงใด Levyra จะลองเพลงเดิมอีกครั้ง ส่วนการค้นหาจะแสดงต้นฉบับไว้เหนือเพลงคัฟเวอร์", "เพลงที่ดาวน์โหลดไว้ยังมีเนื้อเพลงเมื่อออฟไลน์ และตอนนี้ Levyra ใช้บน Mac ได้แล้ว"],
"fil": ["Sa Android, puwedeng manatili ang maliit na floating player sa ibabaw ng iba mong app.", "Itago sa Home ang mga playlist na ayaw mo, at magdagdag ng isang kanta sa ilang playlist nang sabay-sabay.", "Kapag tinanggihan ng YouTube ang isang kanta, sinusubukan ulit ng Levyra ang mismong kantang iyon. Inuuna ng search ang orihinal kaysa sa mga cover.", "May lyrics pa rin offline ang mga na-download na kanta, at gumagana na rin ang Levyra sa Mac."],
"he": ["ב-Android, נגן צף קטן יכול להישאר מעל האפליקציות האחרות.", "אפשר להסתיר ממסך הבית רשימות השמעה שלא רוצים, ולהוסיף שיר לכמה רשימות בבת אחת.", "כש-YouTube מסרב לשיר, Levyra מנסה שוב את אותו השיר. החיפוש מציג את המקור מעל הקאברים.", "שירים שהורדת שומרים על המילים גם ללא חיבור, ו-Levyra פועל עכשיו גם ב-Mac."]
}
-->

## New

- Levyra for macOS, as a DMG for Apple silicon (`arm64`) and one for Intel (`x64`). It's the same app as on Windows and Linux, with media keys, Now Playing and in-app updates. You need VLC in Applications, and since the app isn't notarized, the first launch goes through System Settings > Privacy & Security > Open Anyway (#1708)
- Floating player on Android, in Settings > Player > Floating player. When you leave Levyra, a small pill with the cover, a seek bar and play/pause stays over the other apps. Drag it where you want, or tap the cover to shrink it. It's off by default and needs the permission to display over other apps (#1718)
- Hide playlists from Home one by one. Long press a playlist on Android, or open the menu on its card on desktop. If you change your mind there's an undo, and later you'll find it in Customize Home on Android or Settings > Interface on desktop (#1739)
- Two new options if you download a lot. "Prefer online audio" streams at your chosen quality even when you have the file, and "Play the highest quality" picks whichever of the two is better. The saved copy still plays when you're offline. Both are off by default (#1721, #1735)
- Tap the artist names in the player to see everyone on the song and open the page you want (#1701)
- Your statistics now have listening sessions and top genres. On Android, a song without a genre is looked up in Apple's public catalog when you play it, never in Local Mode (#1707)
- Long playlists on Android have a scroll bar you can drag. Sorted by title, it shows the letter you're on (#1715)
- You can turn off the comments line in the Android player, in Settings > Player > Comments (#1744)
- The first time you open this version you'll find a New Year message from me. It asks for a donation, and you can say no

## Improved

- "Add to playlist" stays open until you close it and marks the playlists that already have the song, so one song can go into several of them in a single visit (#1743)
- Search for a song with its artist and the original comes before covers and karaoke, in Android Auto too. If a search fails, Levyra says so instead of telling you there are no results (#1748)
- Artist pages open as soon as the first songs and albums arrive, and the photo and the other sections fill in while you browse. On desktop, Play, Shuffle and Download on an artist now take the whole song list, up to 500 songs (#1714)
- Home playlists follow the Content country you picked, even with the app in another language, and songs you blocked stay out of the Home lists and charts (#1739)
- Lyrics translation works in every lyrics screen on Android. Three skins used to show only the original (#1700)
- If YouTube asks for a protected link to be decoded and the remote decoder is down, Windows and Linux can now do it on the computer (#1709)
- Blurred covers are computed once and reused instead of being blurred again on every frame, on desktop and on Android 12 or later (#1706)
- Close the app halfway through the first setup and it reopens at the same step (#1713)
- Android tablets in landscape have a search box at the top of the Default Home (#1739)
- You can drag the progress bar in the desktop mini player to seek (#1718)
- Playback diagnostics on Android list the sources each song really went through, which helps a lot when you attach them to an issue (#1727)

## Fixed

- YouTube sometimes gave Levyra only the first part of almost every song, because it had blocked the guest ID the app kept using. The ID is now replaced and the song is tried again, on Android and desktop (#1710, #1734)
- Age-restricted videos were taken for a bot check when the app wasn't in English, and that held back the songs after them (#1728)
- Downloaded songs had no lyrics offline. On Android this also fixes songs you already downloaded, if their lyrics are still in the cache or inside the file. Smart Offline also stops bringing back songs you deleted (#1752)
- The buttons on the Android lyrics screen ignored a tap if your finger moved even a little. When the song changed from the notification or a headset, the old lyrics could also stay on screen (#1725)
- Artists with the same name got each other's photo, video and biography (#1746)
- Opening Levyra from the notification added another copy of the app screen every time, until a long session ran out of memory and crashed (#1741). The library could also stay in memory after Android had closed the screen (#1711)
- The Discover card on Home could close the app in 3.2.13 (#1698)
- Search suggestions on Android ended up behind the search bar, where you couldn't tap them (#1736)
- Desktop search could stop with "Got HTML document, expected JSON response". It now tries a second address, and if YouTube Music refuses that one too, it tells you in plain words (#1756)
- SponsorBlock could cut a piece of a song when the audio came from a source other than YouTube (#1738)
- On desktop, a song paused right after a seek could show as loading or playing (#1737)
- On Linux, Levyra could stay running in the background after you quit (#1740)

## Contributors

Thanks to [@Boy-Offi9](https://github.com/Boy-Offi9) for "Play the highest quality".

Many of these changes started as an issue. Thanks to [@smbd-az](https://github.com/smbd-az), [@rodolfomusic-beep](https://github.com/rodolfomusic-beep), [@FlintsXzzz](https://github.com/FlintsXzzz), [@Gopinathmpg](https://github.com/Gopinathmpg), [@RaeonAction](https://github.com/RaeonAction), [@plenus81](https://github.com/plenus81), [@tej787](https://github.com/tej787), [@growvv](https://github.com/growvv), [@gamerplay545](https://github.com/gamerplay545), [@vp-2022](https://github.com/vp-2022), [@windex-paster](https://github.com/windex-paster) and [@ar9431242-afk](https://github.com/ar9431242-afk) for writing them, and to everyone who translates Levyra on Crowdin.

## Validation

These notes cover the Android and desktop changes since 3.2.13. The fast quality gate passed on the release commit.

## Versioning

- Version name: `3.3.0`
- Version code: `3030000`

Android, Windows, Linux and macOS are built from the same commit and share this version.

## Upgrade notes

Install the update from the same channel you use now, such as GitHub or F-Droid. No manual migration is required. Your settings, favorites, playlists and downloads stay as they are, and the new playback options stay off until you turn them on.

## Final note

This is the last Levyra release of 2026. Thanks for listening with it this year, and for every bug you took the time to report. Happy New Year.
