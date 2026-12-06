package com.luc4n3x.levyra.ui.i18n

internal val relayKeyOrder = listOf(
    "relayTitle", "relaySubtitle", "relayThisDevice", "relayPlayingHere", "relayPlayingOn", "relayNearby",
    "relaySearching", "relayNoDevices", "relayOffline", "relayConnecting", "relayReconnecting", "relayConnected",
    "relayControl", "relayTransfer", "relayTakeHere", "relayDisconnect", "relayPairingTitle", "relayPairingBody",
    "relayPairingCode", "relayAllow", "relayDeny", "relayPairingWaiting", "relayPairingWaitingBody", "relayVisible",
    "relayVisibleBody", "relayDeviceName", "relayTrusted", "relayRevoke", "relayNoTrusted", "relayControllers",
    "relayLibrary", "relayLibrarySearch", "relayLibraryEmpty", "relayQueue", "relayVolume", "relayNothingPlaying",
    "relayNoticeTransferFailed", "relayNoticeSkipped", "relayNoticeNothing", "relayNoticeDenied", "relayNoticeBusy",
    "relayNoticeIdentity", "relayNoticeRevoked", "relayNoticeLost", "relayLoadMore", "relayPermissionBody", "relayPermissionAction"
)

internal val relayKeys: Set<String> = relayKeyOrder.toSet()

private fun relay(vararg values: String): Map<String, String> {
    check(values.size == relayKeyOrder.size)
    return relayKeyOrder.zip(values).toMap()
}

private val relayBundles = mapOf(
    "en" to relay(
        "Relay", "Move and control playback across your devices", "This device", "Playing here", "Playing on {device}", "Nearby devices",
        "Looking for devices on this network…", "No devices found. Open Levyra on another phone or computer connected to the same network.", "Offline", "Connecting…", "Reconnecting…", "Connected",
        "Control", "Move playback", "Bring playback here", "Disconnect", "Pair with {device}?", "{device} wants to control playback on this device. Allow it only if the code below matches the one shown on {device}.",
        "Pairing code", "Allow", "Deny", "Confirm on {device}", "Check that {device} shows this code, then allow it there.", "Visible to my devices",
        "Lets devices on this network find this one. Control always needs your approval.", "Device name", "Paired devices", "Remove access", "No paired devices yet.", "Controlling this device",
        "Library", "Search the library", "Nothing found", "Queue", "Volume", "Nothing playing",
        "Couldn't move playback to {device}. It keeps playing here.", "{count} local tracks aren't available on {device} and were skipped.", "Nothing is playing to move.", "{device} didn't allow pairing.", "{device} is answering another pairing request. Try again in a moment.",
        "{device} has a different identity than before. Remove it and pair again.", "{device} removed access for this device.", "Lost connection to {device}.", "Load more", "Relay needs access to devices on your local network to find and control them.", "Allow access"
    ),
    "it" to relay(
        "Relay", "Sposta e controlla la riproduzione tra i tuoi dispositivi", "Questo dispositivo", "In riproduzione qui", "In riproduzione su {device}", "Dispositivi vicini",
        "Ricerca dei dispositivi su questa rete…", "Nessun dispositivo trovato. Apri Levyra su un altro telefono o computer collegato alla stessa rete.", "Offline", "Connessione…", "Riconnessione…", "Connesso",
        "Controlla", "Sposta la riproduzione", "Porta la riproduzione qui", "Disconnetti", "Associare {device}?", "{device} vuole controllare la riproduzione su questo dispositivo. Consenti solo se il codice qui sotto corrisponde a quello mostrato su {device}.",
        "Codice di associazione", "Consenti", "Rifiuta", "Conferma su {device}", "Verifica che {device} mostri questo codice, poi consenti l’accesso da lì.", "Visibile ai miei dispositivi",
        "Permette ai dispositivi su questa rete di trovare questo. Il controllo richiede sempre la tua approvazione.", "Nome del dispositivo", "Dispositivi associati", "Revoca accesso", "Nessun dispositivo associato.", "Stanno controllando questo dispositivo",
        "Libreria", "Cerca nella libreria", "Nessun risultato", "Coda", "Volume", "Niente in riproduzione",
        "Impossibile spostare la riproduzione su {device}. Continua qui.", "{count} brani locali non sono disponibili su {device} e sono stati saltati.", "Non c’è niente in riproduzione da spostare.", "{device} non ha consentito l’associazione.", "{device} sta rispondendo a un’altra richiesta. Riprova tra poco.",
        "{device} ha un’identità diversa da prima. Rimuovilo e associalo di nuovo.", "{device} ha revocato l’accesso a questo dispositivo.", "Connessione con {device} persa.", "Carica altri", "Relay ha bisogno dell’accesso ai dispositivi della rete locale per trovarli e controllarli.", "Consenti accesso"
    ),
    "es" to relay(
        "Relay", "Mueve y controla la reproducción entre tus dispositivos", "Este dispositivo", "Reproduciendo aquí", "Reproduciendo en {device}", "Dispositivos cercanos",
        "Buscando dispositivos en esta red…", "No se encontraron dispositivos. Abre Levyra en otro teléfono u ordenador conectado a la misma red.", "Sin conexión", "Conectando…", "Reconectando…", "Conectado",
        "Controlar", "Mover reproducción", "Traer la reproducción aquí", "Desconectar", "¿Vincular {device}?", "{device} quiere controlar la reproducción en este dispositivo. Permítelo solo si el código coincide con el que muestra {device}.",
        "Código de vinculación", "Permitir", "Rechazar", "Confirma en {device}", "Comprueba que {device} muestra este código y permítelo allí.", "Visible para mis dispositivos",
        "Permite que los dispositivos de esta red encuentren este. El control siempre requiere tu aprobación.", "Nombre del dispositivo", "Dispositivos vinculados", "Quitar acceso", "Aún no hay dispositivos vinculados.", "Controlan este dispositivo",
        "Biblioteca", "Buscar en la biblioteca", "Sin resultados", "Cola", "Volumen", "No se está reproduciendo nada",
        "No se pudo mover la reproducción a {device}. Sigue sonando aquí.", "{count} canciones locales no están disponibles en {device} y se omitieron.", "No hay nada reproduciéndose para mover.", "{device} no permitió la vinculación.", "{device} está respondiendo a otra solicitud. Inténtalo de nuevo en un momento.",
        "{device} tiene una identidad distinta. Quítalo y vincúlalo de nuevo.", "{device} quitó el acceso a este dispositivo.", "Se perdió la conexión con {device}.", "Cargar más", "Relay necesita acceso a los dispositivos de tu red local para encontrarlos y controlarlos.", "Permitir acceso"
    ),
    "fr" to relay(
        "Relay", "Déplacez et contrôlez la lecture entre vos appareils", "Cet appareil", "Lecture ici", "Lecture sur {device}", "Appareils à proximité",
        "Recherche d’appareils sur ce réseau…", "Aucun appareil trouvé. Ouvrez Levyra sur un autre téléphone ou ordinateur connecté au même réseau.", "Hors ligne", "Connexion…", "Reconnexion…", "Connecté",
        "Contrôler", "Déplacer la lecture", "Reprendre la lecture ici", "Déconnecter", "Associer {device} ?", "{device} souhaite contrôler la lecture sur cet appareil. Autorisez-le seulement si le code ci-dessous correspond à celui affiché sur {device}.",
        "Code d’association", "Autoriser", "Refuser", "Confirmez sur {device}", "Vérifiez que {device} affiche ce code, puis autorisez-le là-bas.", "Visible par mes appareils",
        "Permet aux appareils de ce réseau de trouver celui-ci. Le contrôle nécessite toujours votre accord.", "Nom de l’appareil", "Appareils associés", "Retirer l’accès", "Aucun appareil associé pour le moment.", "Contrôlent cet appareil",
        "Bibliothèque", "Rechercher dans la bibliothèque", "Aucun résultat", "File d’attente", "Volume", "Aucune lecture",
        "Impossible de déplacer la lecture vers {device}. Elle continue ici.", "{count} titres locaux ne sont pas disponibles sur {device} et ont été ignorés.", "Rien n’est en lecture.", "{device} a refusé l’association.", "{device} répond à une autre demande. Réessayez dans un instant.",
        "L’identité de {device} a changé. Retirez-le et associez-le à nouveau.", "{device} a retiré l’accès à cet appareil.", "Connexion avec {device} perdue.", "Charger plus", "Relay a besoin d’accéder aux appareils de votre réseau local pour les trouver et les contrôler.", "Autoriser l’accès"
    ),
    "de" to relay(
        "Relay", "Wiedergabe zwischen deinen Geräten verschieben und steuern", "Dieses Gerät", "Wird hier abgespielt", "Wird auf {device} abgespielt", "Geräte in der Nähe",
        "Suche nach Geräten in diesem Netzwerk…", "Keine Geräte gefunden. Öffne Levyra auf einem anderen Telefon oder Computer im selben Netzwerk.", "Offline", "Verbinden…", "Neu verbinden…", "Verbunden",
        "Steuern", "Wiedergabe verschieben", "Wiedergabe hierher holen", "Trennen", "{device} koppeln?", "{device} möchte die Wiedergabe auf diesem Gerät steuern. Erlaube es nur, wenn der Code unten mit dem auf {device} übereinstimmt.",
        "Kopplungscode", "Erlauben", "Ablehnen", "Auf {device} bestätigen", "Prüfe, ob {device} diesen Code zeigt, und erlaube es dort.", "Für meine Geräte sichtbar",
        "Geräte in diesem Netzwerk können dieses finden. Steuerung braucht immer deine Zustimmung.", "Gerätename", "Gekoppelte Geräte", "Zugriff entfernen", "Noch keine gekoppelten Geräte.", "Steuern dieses Gerät",
        "Mediathek", "Mediathek durchsuchen", "Nichts gefunden", "Warteschlange", "Lautstärke", "Keine Wiedergabe",
        "Wiedergabe konnte nicht auf {device} verschoben werden. Sie läuft hier weiter.", "{count} lokale Titel sind auf {device} nicht verfügbar und wurden übersprungen.", "Es läuft nichts, das verschoben werden kann.", "{device} hat die Kopplung abgelehnt.", "{device} beantwortet gerade eine andere Anfrage. Versuche es gleich noch einmal.",
        "{device} hat eine andere Identität als zuvor. Entferne es und kopple es neu.", "{device} hat den Zugriff für dieses Gerät entfernt.", "Verbindung zu {device} verloren.", "Mehr laden", "Relay braucht Zugriff auf Geräte in deinem lokalen Netzwerk, um sie zu finden und zu steuern.", "Zugriff erlauben"
    ),
    "pt-BR" to relay(
        "Relay", "Mova e controle a reprodução entre seus dispositivos", "Este dispositivo", "Tocando aqui", "Tocando em {device}", "Dispositivos próximos",
        "Procurando dispositivos nesta rede…", "Nenhum dispositivo encontrado. Abra o Levyra em outro celular ou computador conectado à mesma rede.", "Offline", "Conectando…", "Reconectando…", "Conectado",
        "Controlar", "Mover reprodução", "Trazer a reprodução para cá", "Desconectar", "Parear com {device}?", "{device} quer controlar a reprodução neste dispositivo. Permita apenas se o código abaixo for igual ao exibido em {device}.",
        "Código de pareamento", "Permitir", "Recusar", "Confirme em {device}", "Verifique se {device} mostra este código e permita lá.", "Visível para meus dispositivos",
        "Permite que dispositivos desta rede encontrem este. O controle sempre exige sua aprovação.", "Nome do dispositivo", "Dispositivos pareados", "Remover acesso", "Nenhum dispositivo pareado ainda.", "Controlando este dispositivo",
        "Biblioteca", "Buscar na biblioteca", "Nada encontrado", "Fila", "Volume", "Nada tocando",
        "Não foi possível mover a reprodução para {device}. Ela continua aqui.", "{count} faixas locais não estão disponíveis em {device} e foram ignoradas.", "Nada está tocando para mover.", "{device} não permitiu o pareamento.", "{device} está respondendo a outro pedido. Tente novamente em instantes.",
        "{device} tem uma identidade diferente. Remova e pareie novamente.", "{device} removeu o acesso deste dispositivo.", "Conexão com {device} perdida.", "Carregar mais", "O Relay precisa de acesso aos dispositivos da sua rede local para encontrá-los e controlá-los.", "Permitir acesso"
    ),
    "ur" to relay(
        "Relay", "اپنے آلات کے درمیان پلے بیک منتقل اور کنٹرول کریں", "یہ آلہ", "یہاں چل رہا ہے", "{device} پر چل رہا ہے", "قریبی آلات",
        "اس نیٹ ورک پر آلات تلاش کیے جا رہے ہیں…", "کوئی آلہ نہیں ملا۔ اسی نیٹ ورک سے جڑے کسی دوسرے فون یا کمپیوٹر پر Levyra کھولیں۔", "آف لائن", "جڑ رہا ہے…", "دوبارہ جڑ رہا ہے…", "جڑا ہوا",
        "کنٹرول کریں", "پلے بیک منتقل کریں", "پلے بیک یہاں لائیں", "منقطع کریں", "{device} سے جوڑیں؟", "{device} اس آلے پر پلے بیک کنٹرول کرنا چاہتا ہے۔ صرف اسی صورت اجازت دیں جب نیچے والا کوڈ {device} پر دکھائے گئے کوڈ سے ملتا ہو۔",
        "جوڑنے کا کوڈ", "اجازت دیں", "مسترد کریں", "{device} پر تصدیق کریں", "دیکھیں کہ {device} یہی کوڈ دکھا رہا ہے، پھر وہاں اجازت دیں۔", "میرے آلات کو نظر آئے",
        "اس نیٹ ورک کے آلات اسے تلاش کر سکیں گے۔ کنٹرول کے لیے ہمیشہ آپ کی منظوری درکار ہے۔", "آلے کا نام", "جڑے ہوئے آلات", "رسائی ختم کریں", "ابھی کوئی جڑا ہوا آلہ نہیں۔", "اس آلے کو کنٹرول کر رہے ہیں",
        "لائبریری", "لائبریری میں تلاش کریں", "کچھ نہیں ملا", "قطار", "آواز", "کچھ نہیں چل رہا",
        "{device} پر پلے بیک منتقل نہیں ہو سکا۔ یہ یہیں چلتا رہے گا۔", "{count} مقامی ٹریکس {device} پر دستیاب نہیں تھے اس لیے چھوڑ دیے گئے۔", "منتقل کرنے کے لیے کچھ نہیں چل رہا۔", "{device} نے جوڑنے کی اجازت نہیں دی۔", "{device} کسی اور درخواست کا جواب دے رہا ہے۔ تھوڑی دیر بعد کوشش کریں۔",
        "{device} کی شناخت بدل گئی ہے۔ اسے ہٹا کر دوبارہ جوڑیں۔", "{device} نے اس آلے کی رسائی ختم کر دی۔", "{device} سے رابطہ ٹوٹ گیا۔", "مزید لوڈ کریں", "آلات تلاش اور کنٹرول کرنے کے لیے Relay کو آپ کے مقامی نیٹ ورک تک رسائی درکار ہے۔", "رسائی کی اجازت دیں"
    ),
    "ta" to relay(
        "Relay", "உங்கள் சாதனங்களுக்கு இடையே இசையை நகர்த்தி கட்டுப்படுத்துங்கள்", "இந்தச் சாதனம்", "இங்கே இயங்குகிறது", "{device} இல் இயங்குகிறது", "அருகிலுள்ள சாதனங்கள்",
        "இந்த நெட்வொர்க்கில் சாதனங்களைத் தேடுகிறது…", "சாதனங்கள் எதுவும் இல்லை. அதே நெட்வொர்க்கில் உள்ள மற்றொரு போன் அல்லது கணினியில் Levyra-வைத் திறக்கவும்.", "ஆஃப்லைன்", "இணைக்கிறது…", "மீண்டும் இணைக்கிறது…", "இணைக்கப்பட்டது",
        "கட்டுப்படுத்து", "இசையை நகர்த்து", "இசையை இங்கே கொண்டு வா", "துண்டி", "{device} உடன் இணைக்கவா?", "{device} இந்தச் சாதனத்தில் இசையைக் கட்டுப்படுத்த விரும்புகிறது. கீழே உள்ள குறியீடு {device} இல் காட்டப்படுவதுடன் பொருந்தினால் மட்டும் அனுமதிக்கவும்.",
        "இணைப்புக் குறியீடு", "அனுமதி", "மறு", "{device} இல் உறுதிசெய்யவும்", "{device} இதே குறியீட்டைக் காட்டுகிறதா என்று பார்த்து அங்கே அனுமதிக்கவும்.", "என் சாதனங்களுக்குத் தெரியும்",
        "இந்த நெட்வொர்க்கில் உள்ள சாதனங்கள் இதைக் கண்டறியலாம். கட்டுப்பாட்டிற்கு எப்போதும் உங்கள் ஒப்புதல் தேவை.", "சாதனப் பெயர்", "இணைக்கப்பட்ட சாதனங்கள்", "அணுகலை நீக்கு", "இணைக்கப்பட்ட சாதனங்கள் இல்லை.", "இந்தச் சாதனத்தைக் கட்டுப்படுத்துகின்றன",
        "நூலகம்", "நூலகத்தில் தேடு", "எதுவும் கிடைக்கவில்லை", "வரிசை", "ஒலியளவு", "எதுவும் இயங்கவில்லை",
        "{device} க்கு இசையை நகர்த்த முடியவில்லை. இங்கேயே தொடர்கிறது.", "{count} உள்ளூர் பாடல்கள் {device} இல் இல்லாததால் தவிர்க்கப்பட்டன.", "நகர்த்த எதுவும் இயங்கவில்லை.", "{device} இணைப்பை அனுமதிக்கவில்லை.", "{device} வேறொரு கோரிக்கைக்குப் பதிலளிக்கிறது. சிறிது நேரத்தில் முயலவும்.",
        "{device} இன் அடையாளம் மாறியுள்ளது. அதை நீக்கி மீண்டும் இணைக்கவும்.", "{device} இந்தச் சாதனத்தின் அணுகலை நீக்கியது.", "{device} உடனான இணைப்பு துண்டிக்கப்பட்டது.", "மேலும் ஏற்று", "சாதனங்களைக் கண்டறிந்து கட்டுப்படுத்த Relay-க்கு உங்கள் உள்ளூர் நெட்வொர்க் அணுகல் தேவை.", "அணுகலை அனுமதி"
    ),
    "te" to relay(
        "Relay", "మీ పరికరాల మధ్య ప్లేబ్యాక్‌ను తరలించి నియంత్రించండి", "ఈ పరికరం", "ఇక్కడ ప్లే అవుతోంది", "{device}లో ప్లే అవుతోంది", "సమీప పరికరాలు",
        "ఈ నెట్‌వర్క్‌లో పరికరాల కోసం వెతుకుతోంది…", "పరికరాలు కనబడలేదు. అదే నెట్‌వర్క్‌లోని మరో ఫోన్ లేదా కంప్యూటర్‌లో Levyra తెరవండి.", "ఆఫ్‌లైన్", "కనెక్ట్ అవుతోంది…", "మళ్లీ కనెక్ట్ అవుతోంది…", "కనెక్ట్ అయింది",
        "నియంత్రించు", "ప్లేబ్యాక్‌ను తరలించు", "ప్లేబ్యాక్‌ను ఇక్కడికి తీసుకురా", "డిస్‌కనెక్ట్", "{device}తో జత చేయాలా?", "{device} ఈ పరికరంలో ప్లేబ్యాక్‌ను నియంత్రించాలనుకుంటోంది. కింది కోడ్ {device}లో చూపిన కోడ్‌తో సరిపోతేనే అనుమతించండి.",
        "జత కోడ్", "అనుమతించు", "తిరస్కరించు", "{device}లో నిర్ధారించండి", "{device} ఇదే కోడ్ చూపుతోందో చూసి అక్కడ అనుమతించండి.", "నా పరికరాలకు కనిపించు",
        "ఈ నెట్‌వర్క్‌లోని పరికరాలు దీన్ని కనుగొనగలవు. నియంత్రణకు ఎల్లప్పుడూ మీ ఆమోదం అవసరం.", "పరికరం పేరు", "జత చేసిన పరికరాలు", "యాక్సెస్ తొలగించు", "ఇంకా జత చేసిన పరికరాలు లేవు.", "ఈ పరికరాన్ని నియంత్రిస్తున్నాయి",
        "లైబ్రరీ", "లైబ్రరీలో వెతుకు", "ఏమీ దొరకలేదు", "క్యూ", "వాల్యూమ్", "ఏమీ ప్లే కావడం లేదు",
        "{device}కి ప్లేబ్యాక్‌ను తరలించలేకపోయాం. ఇక్కడే కొనసాగుతుంది.", "{count} లోకల్ పాటలు {device}లో అందుబాటులో లేనందున దాటవేయబడ్డాయి.", "తరలించడానికి ఏమీ ప్లే కావడం లేదు.", "{device} జత చేయడానికి అనుమతించలేదు.", "{device} మరో అభ్యర్థనకు స్పందిస్తోంది. కాసేపట్లో మళ్లీ ప్రయత్నించండి.",
        "{device} గుర్తింపు మారింది. దాన్ని తొలగించి మళ్లీ జత చేయండి.", "{device} ఈ పరికరానికి యాక్సెస్ తొలగించింది.", "{device}తో కనెక్షన్ పోయింది.", "మరిన్ని లోడ్ చేయి", "పరికరాలను కనుగొని నియంత్రించడానికి Relayకి మీ లోకల్ నెట్‌వర్క్ యాక్సెస్ అవసరం.", "యాక్సెస్ అనుమతించు"
    ),
    "mr" to relay(
        "Relay", "तुमच्या डिव्हाइसेसमध्ये प्लेबॅक हलवा आणि नियंत्रित करा", "हे डिव्हाइस", "इथे वाजत आहे", "{device} वर वाजत आहे", "जवळची डिव्हाइसेस",
        "या नेटवर्कवर डिव्हाइसेस शोधत आहे…", "डिव्हाइस सापडले नाही. त्याच नेटवर्कवरील दुसऱ्या फोन किंवा संगणकावर Levyra उघडा.", "ऑफलाइन", "कनेक्ट होत आहे…", "पुन्हा कनेक्ट होत आहे…", "कनेक्ट झाले",
        "नियंत्रित करा", "प्लेबॅक हलवा", "प्लेबॅक इथे आणा", "डिस्कनेक्ट करा", "{device} सोबत जोडायचे?", "{device} या डिव्हाइसवरील प्लेबॅक नियंत्रित करू इच्छिते. खालील कोड {device} वर दिसणाऱ्या कोडशी जुळत असेल तरच परवानगी द्या.",
        "जोडणी कोड", "परवानगी द्या", "नाकारा", "{device} वर पुष्टी करा", "{device} हाच कोड दाखवत आहे का ते तपासा आणि तिथे परवानगी द्या.", "माझ्या डिव्हाइसेसना दिसेल",
        "या नेटवर्कवरील डिव्हाइसेस हे शोधू शकतात. नियंत्रणासाठी नेहमी तुमची मंजुरी लागते.", "डिव्हाइसचे नाव", "जोडलेली डिव्हाइसेस", "प्रवेश काढा", "अद्याप जोडलेली डिव्हाइसेस नाहीत.", "हे डिव्हाइस नियंत्रित करत आहेत",
        "लायब्ररी", "लायब्ररीत शोधा", "काहीही सापडले नाही", "रांग", "आवाज", "काहीही वाजत नाही",
        "{device} वर प्लेबॅक हलवता आला नाही. तो इथेच सुरू राहील.", "{count} स्थानिक गाणी {device} वर उपलब्ध नसल्याने वगळली.", "हलवण्यासाठी काहीही वाजत नाही.", "{device} ने जोडणीला परवानगी दिली नाही.", "{device} दुसऱ्या विनंतीला उत्तर देत आहे. थोड्या वेळाने पुन्हा प्रयत्न करा.",
        "{device} ची ओळख बदलली आहे. ते काढून पुन्हा जोडा.", "{device} ने या डिव्हाइसचा प्रवेश काढला.", "{device} शी कनेक्शन तुटले.", "आणखी लोड करा", "डिव्हाइसेस शोधण्यासाठी आणि नियंत्रित करण्यासाठी Relay ला तुमच्या स्थानिक नेटवर्कचा प्रवेश हवा आहे.", "प्रवेशास परवानगी द्या"
    ),
    "gu" to relay(
        "Relay", "તમારા ઉપકરણો વચ્ચે પ્લેબેક ખસેડો અને નિયંત્રિત કરો", "આ ઉપકરણ", "અહીં વાગી રહ્યું છે", "{device} પર વાગી રહ્યું છે", "નજીકના ઉપકરણો",
        "આ નેટવર્ક પર ઉપકરણો શોધી રહ્યા છીએ…", "કોઈ ઉપકરણ મળ્યું નથી. એ જ નેટવર્ક સાથે જોડાયેલા બીજા ફોન કે કમ્પ્યુટર પર Levyra ખોલો.", "ઑફલાઇન", "કનેક્ટ થઈ રહ્યું છે…", "ફરી કનેક્ટ થઈ રહ્યું છે…", "કનેક્ટ થયું",
        "નિયંત્રિત કરો", "પ્લેબેક ખસેડો", "પ્લેબેક અહીં લાવો", "ડિસ્કનેક્ટ કરો", "{device} સાથે જોડવું છે?", "{device} આ ઉપકરણ પર પ્લેબેક નિયંત્રિત કરવા માંગે છે. નીચેનો કોડ {device} પર દેખાતા કોડ સાથે મેળ ખાય તો જ મંજૂરી આપો.",
        "જોડાણ કોડ", "મંજૂરી આપો", "નકારો", "{device} પર પુષ્ટિ કરો", "{device} આ જ કોડ બતાવે છે તે તપાસો અને ત્યાં મંજૂરી આપો.", "મારા ઉપકરણોને દેખાય",
        "આ નેટવર્કના ઉપકરણો આને શોધી શકશે. નિયંત્રણ માટે હંમેશા તમારી મંજૂરી જરૂરી છે.", "ઉપકરણનું નામ", "જોડાયેલા ઉપકરણો", "ઍક્સેસ દૂર કરો", "હજી કોઈ જોડાયેલું ઉપકરણ નથી.", "આ ઉપકરણને નિયંત્રિત કરે છે",
        "લાઇબ્રેરી", "લાઇબ્રેરીમાં શોધો", "કંઈ મળ્યું નથી", "કતાર", "વોલ્યુમ", "કંઈ વાગતું નથી",
        "{device} પર પ્લેબેક ખસેડી શકાયું નહીં. તે અહીં ચાલુ રહેશે.", "{count} સ્થાનિક ગીતો {device} પર ઉપલબ્ધ ન હોવાથી છોડી દેવાયા.", "ખસેડવા માટે કંઈ વાગતું નથી.", "{device} એ જોડાણની મંજૂરી ન આપી.", "{device} બીજી વિનંતીનો જવાબ આપી રહ્યું છે. થોડી વારમાં ફરી પ્રયાસ કરો.",
        "{device} ની ઓળખ બદલાઈ ગઈ છે. તેને દૂર કરીને ફરી જોડો.", "{device} એ આ ઉપકરણનો ઍક્સેસ દૂર કર્યો.", "{device} સાથેનું જોડાણ તૂટ્યું.", "વધુ લોડ કરો", "ઉપકરણો શોધવા અને નિયંત્રિત કરવા Relay ને તમારા સ્થાનિક નેટવર્કની ઍક્સેસ જોઈએ.", "ઍક્સેસની મંજૂરી આપો"
    )
)

internal fun relayLocalizationEntries(code: String): Map<String, String> = localizedBundleOrEnglish(relayBundles, code)

internal fun relayText(template: String, device: String = "", count: Int = 0): String =
    template.replace("{device}", device).replace("{count}", count.toString())

internal val LevyraStrings.relayTitle: String get() = value("relayTitle")
internal val LevyraStrings.relaySubtitle: String get() = value("relaySubtitle")
internal val LevyraStrings.relayThisDevice: String get() = value("relayThisDevice")
internal val LevyraStrings.relayPlayingHere: String get() = value("relayPlayingHere")
internal val LevyraStrings.relayPlayingOn: String get() = value("relayPlayingOn")
internal val LevyraStrings.relayNearby: String get() = value("relayNearby")
internal val LevyraStrings.relaySearching: String get() = value("relaySearching")
internal val LevyraStrings.relayNoDevices: String get() = value("relayNoDevices")
internal val LevyraStrings.relayOffline: String get() = value("relayOffline")
internal val LevyraStrings.relayConnecting: String get() = value("relayConnecting")
internal val LevyraStrings.relayReconnecting: String get() = value("relayReconnecting")
internal val LevyraStrings.relayConnected: String get() = value("relayConnected")
internal val LevyraStrings.relayControl: String get() = value("relayControl")
internal val LevyraStrings.relayTransfer: String get() = value("relayTransfer")
internal val LevyraStrings.relayTakeHere: String get() = value("relayTakeHere")
internal val LevyraStrings.relayDisconnect: String get() = value("relayDisconnect")
internal val LevyraStrings.relayPairingTitle: String get() = value("relayPairingTitle")
internal val LevyraStrings.relayPairingBody: String get() = value("relayPairingBody")
internal val LevyraStrings.relayPairingCode: String get() = value("relayPairingCode")
internal val LevyraStrings.relayAllow: String get() = value("relayAllow")
internal val LevyraStrings.relayDeny: String get() = value("relayDeny")
internal val LevyraStrings.relayPairingWaiting: String get() = value("relayPairingWaiting")
internal val LevyraStrings.relayPairingWaitingBody: String get() = value("relayPairingWaitingBody")
internal val LevyraStrings.relayVisible: String get() = value("relayVisible")
internal val LevyraStrings.relayVisibleBody: String get() = value("relayVisibleBody")
internal val LevyraStrings.relayDeviceName: String get() = value("relayDeviceName")
internal val LevyraStrings.relayTrusted: String get() = value("relayTrusted")
internal val LevyraStrings.relayRevoke: String get() = value("relayRevoke")
internal val LevyraStrings.relayNoTrusted: String get() = value("relayNoTrusted")
internal val LevyraStrings.relayControllers: String get() = value("relayControllers")
internal val LevyraStrings.relayLibrary: String get() = value("relayLibrary")
internal val LevyraStrings.relayLibrarySearch: String get() = value("relayLibrarySearch")
internal val LevyraStrings.relayLibraryEmpty: String get() = value("relayLibraryEmpty")
internal val LevyraStrings.relayQueue: String get() = value("relayQueue")
internal val LevyraStrings.relayVolume: String get() = value("relayVolume")
internal val LevyraStrings.relayNothingPlaying: String get() = value("relayNothingPlaying")
internal val LevyraStrings.relayNoticeTransferFailed: String get() = value("relayNoticeTransferFailed")
internal val LevyraStrings.relayNoticeSkipped: String get() = value("relayNoticeSkipped")
internal val LevyraStrings.relayNoticeNothing: String get() = value("relayNoticeNothing")
internal val LevyraStrings.relayNoticeDenied: String get() = value("relayNoticeDenied")
internal val LevyraStrings.relayNoticeBusy: String get() = value("relayNoticeBusy")
internal val LevyraStrings.relayNoticeIdentity: String get() = value("relayNoticeIdentity")
internal val LevyraStrings.relayNoticeRevoked: String get() = value("relayNoticeRevoked")
internal val LevyraStrings.relayNoticeLost: String get() = value("relayNoticeLost")
internal val LevyraStrings.relayLoadMore: String get() = value("relayLoadMore")
internal val LevyraStrings.relayPermissionBody: String get() = value("relayPermissionBody")
internal val LevyraStrings.relayPermissionAction: String get() = value("relayPermissionAction")
