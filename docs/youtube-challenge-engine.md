# LevyraExtractor: motore dinamico JavaScript

Report del 30 novembre 2026. Baseline analizzata: `186cac857cfc15627751bd0523c0ba8602242892`.
Il controllo successivo di `main` a `fbb02dd6753b13f8989e55d58d75bfcff657ba18` ha mostrato soltanto aggiornamenti degli SVG dei badge; nessun cambiamento al codice analizzato.

## Risultato e perimetro

Il decoder locale usa un runtime condiviso Android/Desktop con preparazione leggera del programma, selezione semantica e scoperta AST dinamica limitata alle porzioni candidate. Il codice è implementato, integrato e revisionato; la verifica completa sui dispositivi resta aperta. Nessuna modifica a UI, skin, navigazione, fonti diverse da YouTube, versioni dell'app, sessioni, token o regole di accesso.

## Pipeline ricostruita

Android: `PlaybackResolver` → extractor multi-client → `YoutubeJavaScriptPlayerManager` → `YoutubeApiDecoder` → `YoutubeLocalDecoder`. Il decoder conserva gli attuali proprietari di configurazioni verificate, sorgente player, epoche, cache e provenienza. Il player viene individuato da iframe/embed, scaricato con limiti esistenti e associato alla sua versione. Il runtime selezionato viene verificato con le probe esistenti prima della pubblicazione. La verifica dello stream e il feedback di rifiuto restano nei proprietari attuali.

`YoutubePlaybackSecurity` gestisce separatamente sessione ospite, attestazione e attribuzione degli errori del servizio. Non viene modificato: decifrare firma/parametro `n` non trasforma un contenuto privato, a pagamento o limitato in uno autorizzato.

Desktop: il percorso diretto e la verifica degli stream mantengono l'ordine esistente. `ExtractorRuntime` installa ora `DesktopYoutubeLocalDecoder`; metadata e challenge passano allo stesso runtime condiviso. Il caricamento della sorgente è deduplicato, limitato, cancellabile e senza redirect; l'identità del player scade dopo sei ore. I fallback remoti già presenti rimangono opzionali e invariati.

## Debolezze originali e interventi

| Evidenza | Intervento effettivo |
|---|---|
| L'analizzatore proseguiva nella scansione semantica globale anche con una factory completa e univoca | Ritorno rapido del piano forte; analisi completa disponibile con `analyzeFallbacks`, invocata su Android solo dopo il fallimento dei candidati primari |
| Dipendenza da forma testuale della factory e nomi letterali delle proprietà | AST sui candidati, dichiarazioni di funzione e pool di stringhe; dipendenze e helper dei prototipi conservati |
| Android eseguiva il player nella WebView; Desktop non installava quel decoder locale | Esecuzione comune con QuickJS; adapter Desktop effettivamente installato |
| Il percorso Java singolo poteva saltare il decoder locale dopo un cambio di generazione | La cache Java conserva soltanto risultati remoti; la cache locale rimane sotto il proprio proprietario di generazione |
| La WebView caricava un file con accesso ai file abilitato | Compatibilità servita dalla memoria su origine HTTPS sintetica, file/content/network load disabilitati |
| Riuso del runtime non vincolato all'identità esatta della configurazione | Identità del produttore conservata e controllata prima del riuso; candidati rifiutati esclusi |

Le ultime verifiche hanno inoltre corretto: espulsione di una voce ancora richiesta in un batch misto cache hit/miss; candidato AST che lancia un errore e nasconde un candidato valido; cleanup del runtime quando una cancellazione scarta il risultato di `withContext` durante il ritorno; compatibilità WebView per inizializzazioni che richiedono API del browser. I limiti di memoria, timeout e cancellazione non attivano il fallback browser.

## Confronto upstream e scelta del runtime

Sono stati studiati [EJS](https://github.com/yt-dlp/ejs/tree/09951307c20889b03f2c1761c7ca9c17ee04db0d), il direttore/provider JSC di [yt-dlp](https://github.com/yt-dlp/yt-dlp/tree/master/yt_dlp/extractor/youtube/jsc) e [QuickJS-NG](https://github.com/quickjs-ng/quickjs).

Da EJS sono riutilizzati identificazione delle factory, supporto dei pool e consenso fra risultati riusciti: i candidati che lanciano errori vengono ignorati, risultati riusciti discordanti vengono rifiutati. Le dipendenze rimangono nel loro scope originale. I sorgenti upstream, le estrazioni locali di helper, il commit e gli hash originali/locali sono in `third_party/youtube-ejs/UPSTREAM.json`; licenze e ricostruzione sono in `NOTICE.md`.

La costruzione dell'AST dell'intero player è stata provata e scartata: sul player da circa 3 MB superava 128 MiB; alzando il limite arrivava al timeout di 5 secondi. La soluzione finale non costruisce quell'AST. La scansione Kotlin conserva definizioni/helper e rimuove chiamate isolate di avvio; il parser vede al massimo 128.000 caratteri selezionati.

| Opzione | Compatibilità, risorse e manutenzione | Decisione |
|---|---|---|
| WebView esistente | JavaScript e API browser; Android; nessun limite di heap per istanza equivalente a quello nativo; tempi/RAM sul dispositivo non misurati qui | Conservata solo come compatibilità per i casi supportati dal percorso precedente |
| QuickJS-NG | Core MIT con API per limiti e interruzione; richiede binding/build Android e Windows da mantenere | Valutato, non integrato; nessun benchmark inventato |
| QuickJS-KT 1.1.0 con Bellard QuickJS | Binding Apache-2.0 e core MIT; Android minSdk 23, quattro ABI, DLL Windows x64 e Linux incluse negli artefatti; limiti e cancellazione disponibili | Scelto e provato su JVM/Linux; **non è QuickJS-NG** |

Il costruttore `MemoryUsage`, risolto per nome dal JNI ma assente dalle consumer rules della dipendenza, è protetto da una regola R8 mirata in `app/proguard-rules.pro`. La verifica APK minificata resta bloccata dall’SDK assente.

Le API necessarie sono state confrontate fra gli artefatti JVM e Android. L'unica differenza osservata in `QuickJs` riguarda il nome interno di una funzione per binding asincroni, che questa integrazione non usa. La presenza della DLL verifica il packaging Windows, non la sua esecuzione.

## Limiti applicati e diagnostica

- Heap nativo QuickJS: 64 MiB; stack: 512 KiB. Inizializzazione/scoperta: 5 secondi; batch: 1,5 secondi. Le chiamate sincrone Android mantengono il budget complessivo di 7 secondi; Desktop usa 10 secondi.
- Sorgente: massimo 6.000.000 caratteri; preparatore: massimo 30.000 statement; AST: massimo 128.000 caratteri, con candidati individuali fino a 64.000.
- Batch: massimo 64 ingressi, ciascuno fino a 2.048 caratteri. Cache del runtime: 256 elementi con eviction; nessuna pubblicazione parziale dopo errori/cancellazione.
- Nessun binding fornito al JavaScript per filesystem, rete, credenziali, Java/API native o caricamento di moduli. Lo script e i solver sono locali.
- Errori tipizzati: analisi, runtime, configurazione obsoleta, timeout, memoria, risultato invalido, rete, restrizione d'accesso e runtime non disponibile. Causa/fase vengono conservate negli adapter. Gli errori di verifica dello stream e l'attribuzione delle restrizioni di contenuto mantengono i tipi/identificatori già esistenti nei resolver.

Il limite nativo non include tutte le allocazioni JVM, né rappresenta un limite della WebView di compatibilità. Non è quindi una certificazione della RAM totale dell'app su telefoni da 4 GB.

## Test eseguiti

| Verifica | Esito osservato |
|---|---|
| Baseline condivisa originale | 75 test, 0 errori/fallimenti |
| Modulo condiviso aggiornato | 92 test, 0 errori/fallimenti; inclusi i due vettori reali opzionali |
| Extractor Java completo | 164 test, 0 errori/fallimenti |
| Assembly JVM Desktop app/core/player | PASS sul codice finale; nessuna prova di installer Windows |
| Integrazione decoder Desktop | 4 test superati: metadata/decode, concorrenza, cambio player, diagnostica di restrizione |
| Suite Desktop core completa | 764 test: 1 fallimento, 1 saltato. Il test invariato `LinkQrTest.styledCodeStillScans` richiede una LAN raggiungibile: nell'ambiente lo stato è `NoNetwork`, poi il test forza il cast a `Waiting` |
| Suite Desktop player | 62 test, 0 fallimenti, 5 saltati |
| Gate rapido | PASS; include 317 test degli script e validatori del repository |
| Contratto F-Droid e compatibilità regex Android | PASS |
| Gate completo | Eseguito, **non verde**: i tre controlli Android si fermano con `SDK location not found`; suite Desktop con il fallimento LAN descritto sopra |
| Build/unit test/lint/APK Android | BLOCKED, SDK assente |
| Emulatore già avviato / dispositivo da 4 GB | BLOCKED, non disponibile |
| Windows nativo / installer / riproduzione prolungata | UNRUN, ambiente non disponibile |
| Diff e revisione | `git diff --check` superato; revisione interna indipendente, sei difetti rilevati e corretti |
| Revisione Codex CLI | BLOCKED dal controllo automatico: possibile invio del diff a un servizio esterno non autorizzato; non aggirato |

Copertura del modulo: dichiarazioni e alias, dipendenze con proprietà computate annidate, pool di stringhe, candidato valido insieme a un candidato che lancia errori, cache fredda/calda ed eviction, richieste concorrenti, loop infinito, cancellazione, allocazione eccessiva, JavaScript malformato e risultati invariati/sentinella di errore. Il cambio versione e le restrizioni sono verificati anche tramite adapter Desktop. I due player reali sono fixture JavaScript registrate, non prove di riproduzione audio continua.

## Benchmark e dimensioni

Misura su Linux x64/JDK, stesso player `f9c6b6bd` da 3.043.222 caratteri. Il vecchio analizzatore viene caricato dal JAR della baseline in un classloader separato nello stesso processo. Il benchmark esclude rete e download; la creazione del runtime è fredda dentro una JVM già avviata. Sono osservazioni locali, non una distribuzione statistica né misure dell'APK su ARM.

| Misura | Prima | Dopo |
|---|---:|---:|
| Analisi del player, tempo trascorso | 2357.66 ms | 189.57 ms |
| CPU del processo durante l'analisi, include JIT/GC | 3030.00 ms | 540.00 ms |
| Creazione runtime + prima challenge | WebView non misurata | 739.72 ms |
| CPU durante creazione/prima challenge | Non misurata | 890.00 ms |
| Cache calda, media di 100 richieste | Non misurata | 0.15 ms |
| Heap nativo vivo dopo caricamento | Non misurato | 9,373,833 byte |
| RSS dell'intero worker JVM prima/dopo creazione | Non comparabile alla WebView | 237,924 → 246,004 KiB |

In questa osservazione il tempo di analisi diminuisce del 92.0%. I candidati forti restano due; gli altri sono ancora disponibili sul percorso di errore. I vettori `n` attesi sono `FGCrdHZnN1fPu` per `f9c6b6bd` e `9KH_qoCyDcUT2aK` per `907ce1cd`, con ingresso `rYKKd90cGmViBQaX`.

Il bundle del solver pesa 210,222 byte non compressi. Le librerie dell'AAR Android pesano: arm64 989.472 byte, armv7 726.336, x86 973.728, x86_64 982.504. Questi sono pesi degli artefatti, **non** un delta APK: R8, compressione e allineamento richiedono una build Android effettiva. Nessuna misura di CPU, RAM/PSS, batteria o latenza dell'intera app su Android/Windows viene dichiarata.

Per riprodurre i vettori registrati, fornire i player ufficiali come file locali e impostare `LEVYRA_RECORDED_PLAYER` e `LEVYRA_SECOND_RECORDED_PLAYER`; per il confronto con il vecchio analizzatore impostare anche `LEVYRA_BASELINE_EXTRACTION_JAR`. Eseguire il wrapper del repository:

```sh
./gradlew -p levyra-extraction test
./gradlew -p third_party/LevyraExtractor :extractor:test
./desktop/gradlew -p desktop :core:test --tests '*DesktopYoutubeLocalDecoderTest'
python3 scripts/ai_quality_gate.py --profile fast
python3 scripts/ai_quality_gate.py --profile full
```

## Limiti residui e verifica successiva

Il preparatore riconosce la forma `_yt_player` corrente; rifiuta forme sconosciute e template con interpolazione. La selezione limitata di pool/funzioni non copre ogni possibile offuscamento di EJS: pool tardivi, funzioni grandi o call-site numerici non inclusi possono richiedere nuove fixture. La firma e la validazione dello stream restano necessarie anche dopo una trasformazione riuscita.

Prima del merge: eseguire build Android minificata e prove sul dispositivo/emulatore da 4 GB, confrontare PSS/RSS prima e dopo, provare 20–30 minuti di riproduzione con cambi traccia e passaggi background/foreground, verificare timeout/cancellazione sul native Android e avvio effettivo su Windows. Verificare il fallback WebView con un player che richiede API browser. Il limite per istanza di tale fallback resta quello della WebView del sistema. Nessuna di queste verifiche è dichiarata superata qui.

## File modificati

- `app/build.gradle.kts`
- `app/proguard-rules.pro`
- `app/src/main/java/com/luc4n3x/levyra/data/YoutubeLocalDecoder.kt`
- `desktop/core/build.gradle.kts`
- `desktop/core/src/main/kotlin/com/luc4n3x/levyra/desktop/core/extractor/DesktopYoutubeLocalDecoder.kt`
- `desktop/core/src/main/kotlin/com/luc4n3x/levyra/desktop/core/extractor/ExtractorRuntime.kt`
- `desktop/core/src/test/kotlin/com/luc4n3x/levyra/desktop/core/extractor/DesktopYoutubeLocalDecoderTest.kt`
- `desktop/settings.gradle.kts`
- `docs/ARCHITECTURE.md`
- `docs/THIRD_PARTY_NOTICES.md`
- `docs/youtube-challenge-engine.md`
- `gradle/libs.versions.toml`
- `levyra-extraction/build.gradle.kts`
- `levyra-extraction/src/main/kotlin/com/luc4n3x/levyra/extraction/youtube/YoutubeChallengeRuntime.kt`
- `levyra-extraction/src/main/kotlin/com/luc4n3x/levyra/extraction/youtube/YoutubePlayerAnalyzer.kt`
- `levyra-extraction/src/main/kotlin/com/luc4n3x/levyra/extraction/youtube/YoutubePlayerProgram.kt`
- `levyra-extraction/src/main/resources/youtube-ejs/licenses/astring.txt`
- `levyra-extraction/src/main/resources/youtube-ejs/licenses/ejs.txt`
- `levyra-extraction/src/main/resources/youtube-ejs/licenses/meriyah.txt`
- `levyra-extraction/src/main/resources/youtube-ejs/licenses/quickjs-kt.txt`
- `levyra-extraction/src/main/resources/youtube-ejs/licenses/quickjs.txt`
- `levyra-extraction/src/main/resources/youtube-ejs/solver.js`
- `levyra-extraction/src/test/kotlin/com/luc4n3x/levyra/extraction/youtube/YoutubeChallengeRecordedPlayerTest.kt`
- `levyra-extraction/src/test/kotlin/com/luc4n3x/levyra/extraction/youtube/YoutubeChallengeRuntimeTest.kt`
- `levyra-extraction/src/test/kotlin/com/luc4n3x/levyra/extraction/youtube/YoutubePlayerUrlFactoryAnalyzerTest.kt`
- `levyra-extraction/src/test/resources/youtube-challenges/declaration.js`
- `scripts/validate_fdroid_review_contract.py`
- `third_party/LevyraExtractor/extractor/src/main/java/org/schabi/newpipe/extractor/services/youtube/YoutubeApiDecoder.java`
- `third_party/LevyraExtractor/extractor/src/test/java/org/schabi/newpipe/extractor/services/youtube/YoutubeApiDecoderLocalFallbackTest.java`
- `third_party/youtube-ejs/.gitignore`
- `third_party/youtube-ejs/LICENSE`
- `third_party/youtube-ejs/NOTICE.md`
- `third_party/youtube-ejs/UPSTREAM.json`
- `third_party/youtube-ejs/build.mjs`
- `third_party/youtube-ejs/entry.ts`
- `third_party/youtube-ejs/package-lock.json`
- `third_party/youtube-ejs/package.json`
- `third_party/youtube-ejs/src/types.ts`
- `third_party/youtube-ejs/src/utils.ts`
- `third_party/youtube-ejs/src/yt/solver/nsig.ts`
- `third_party/youtube-ejs/src/yt/solver/setup.ts`
- `third_party/youtube-ejs/src/yt/solver/solvers.ts`
