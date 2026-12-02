# Esperimenti su estrazione e riproduzione

La baseline A è il commit `28266bfb461bc156cc6b5fcf050123ffdcbfe1d2` di
`origin/main`. Il candidato B è il branch `experiment/adaptive-playback-recovery`. La revisione
sperimentale QuickJS/EJS chiusa per regressioni di riproduzione è un riferimento
storico e resta esclusa dal confronto.

## Percorsi verificati nel codice

| Area | Implementazione della baseline e decisione |
|---|---|
| JavaScript | `YoutubeLocalDecoder` riusa il runtime WebView attraverso un mutex, con cache e invalidazione della configurazione. Il branch chiuso usava QuickJS-KT con Bellard QuickJS. QuickJS-NG richiede un binding distinto e serializza l'accesso a ciascun runtime. Nessun cambio di runtime nel candidato. |
| Sessioni e token | `YoutubePlaybackSecurity` possiede sessione guest, generazione, cache e inizializzazione condivisa dei token. `YoutubeMusicSessionStore` possiede la sessione account. EJS riguarda le trasformazioni JavaScript del player, mentre l'attestazione passa dal gestore dei token. |
| Prefetch | Android ha già budget, profondità e limiti adattivi per rete, batteria e memoria. Il resolver ha già single-flight. Desktop ha un planner e un job per il prefetch della coda. |
| Recovery | Android distingue errori di stream e di trasporto. Media3 applica già backoff fino a 5 s e al massimo otto retry di rete. Il servizio e il player coordinano l'intento di pausa e la ripresa. |
| SABR | Il lettore UMP condiviso alimenta `YoutubeSabrProbe`. Android legge il media attraverso un `SabrDataSource` dedicato. Il benchmark host riguarda il lettore condiviso. |

Fonti upstream consultate. [QuickJS-NG](https://quickjs-ng.github.io/quickjs/developer-guide/intro/),
[EJS](https://github.com/yt-dlp/ejs), [GoogleVideo UMP/SABR](https://ytjs.dev/googlevideo/),
[Media3 load policy](https://developer.android.com/reference/androidx/media3/exoplayer/upstream/DefaultLoadErrorHandlingPolicy)
e [Media3 preloading](https://developer.android.com/media/media3/exoplayer/preloading-media/preloadmanager/create).

## Esperimenti verificabili su host

1. **Lettura di configurazioni e script.** Il limite del decoder veniva
   applicato dopo la lettura delle risposte di dimensione sconosciuta. Una
   risposta sintetica di 600.000 byte ha riprodotto il problema. Il candidato
   controlla la dimensione nel buffer della risposta, conserva la verifica
   della lunghezza dichiarata e chiude la risposta prima di pubblicare l'esito.
   Il test controlla l'arresto della lettura e l'integrità della configurazione
   precedente. Il corpo letto è sceso da 600.000 a non oltre 520.192 byte
   nel limite verificato dal test.
2. **Control part SABR.** Il lettore allocava un buffer di 8 KiB e due array
   per parte di controllo. Il candidato riusa la lettura esatta UMP verso
   l'array definitivo e conserva la dimensione massima delle singole letture.
   La gestione dei payload media e delle interruzioni rimane nello stesso
   lettore.

### Risultati SABR su Windows

Temurin 17.0.21.1, quattro processi JVM di test per variante, 124 campioni
per scenario e variante. Durate e allocazioni si riferiscono a un campione
da 1.024 parti di controllo.

| Scenario e metrica | A | B | Variazione |
|---|---:|---:|---:|
| 8 parti, allocazione mediana | 15.140.864 B | 6.653.952 B | −56,1% |
| 8 parti, mediana | 8,18 ms | 7,52 ms | −8,0% |
| 8 parti, p95 | 9,12 ms | 8,17 ms | −10,4% |
| 64 parti frammentate, allocazione mediana | 15.078.912 B | 6.592.000 B | −56,3% |
| 64 parti frammentate, mediana | 8,13 ms | 7,45 ms | −8,4% |
| 64 parti frammentate, p95 | 10,54 ms | 8,61 ms | −18,3% |

Il coefficiente di variazione della durata è 5,2% per entrambe le versioni
nella prima fixture e scende da 11,0% a 8,5% nella seconda. La CPU media
del thread per campione è 8,19 → 7,18 ms e 8,44 → 7,43 ms. Il contatore
CPU su questo host avanza a scatti di 15,625 ms, quindi le sue mediane e i
suoi p95 per campione hanno risoluzione insufficiente per stimare il guadagno.
I risultati della prima serie confermavano il calo di allocazioni ma
mostravano alta variabilità e un p95 peggiore nella prima fixture. La serie
in tabella usa più riscaldamento e scrive i campioni dopo le misurazioni.
Restano aperte le misure di playback, CPU e memoria dell'app.

### Riprodurre il benchmark SABR

Copiare `SabrResponseReaderBenchmarkTest.java` nello stesso percorso del
worktree A. Usare lo stesso JDK HotSpot, la stessa macchina e lo stesso file di
test nei due worktree. Eseguire ogni volta in un JVM di test nuovo, in ordine
A-B-B-A-A-B-B-A. Per ogni run salvare l'XML del test prima del run successivo.

```powershell
$env:LEVYRA_BENCHMARK_SABR = '1'
.\gradlew.bat -p third_party/LevyraExtractor :extractor:test --tests '*SabrResponseReaderBenchmarkTest' --rerun --console=plain
```

Il test usa due fixture sintetiche di parti da 64 byte. La prima contiene
8 parti e 128 risposte per campione. La seconda contiene 64 parti e 16
risposte per campione, con letture limitate a 11 byte. Ogni campione elabora
1.024 parti. Ogni JVM scarta 60 campioni di riscaldamento e registra 31
campioni per fixture. Le righe `SABR_SAMPLE` nel campo `system-out` dell'XML
hanno durata, CPU del thread e byte allocati. Calcolare mediana, p95 per rango
superiore e deviazione standard divisa per la media dai 124 campioni per
variante e fixture.

## Confronto di riproduzione Android

`PlaybackCorpusTest` usa il ViewModel di `MainActivity`, le azioni reali di
riproduzione della coda, il renderer e il MediaController del servizio.
Misura il primo evento `onAudioPositionAdvancing` per il brano atteso,
poi conferma dal controller almeno 250 ms di avanzamento con la traccia
audio selezionata. L'avanzamento viene campionato ogni 50 ms.

Compilare il test nei due worktree. Dopo l'autorizzazione, usare un profilo di
prova sullo stesso dispositivo, senza download o corrispondenze locali.
Fissare un file di 150 ID distinti per contenuti autorizzati, un ID per riga,
e tenerne ordine e condizioni di rete uguali tra A e B. Dividere il file in
tre blocchi di 50. Alternare quale build parte per prima su ciascun blocco e
salvare l'impronta SHA-256 che il test stampa per quel blocco.

Su un AVD dedicato, ripartire dallo stesso snapshot di prova prima di ogni
blocco della prima percorrenza. Creare lo snapshot dopo la configurazione
iniziale del profilo e prima della risoluzione dei brani del corpus.
Installare i due APK dello stesso worktree, app e test, dopo ogni ripristino.
Il secondo passaggio ripete la coda nello stesso processo. Il prefetch può
servire un brano già nel primo passaggio e la cache può risultare scaduta
nel secondo. Per confrontare hit e miss, registrare gli eventi di cache
oppure usare una prova isolata per traccia con prefetch disabilitato.
Un errore dopo aver fissato il corpus resta nel risultato.

```powershell
$allIds = Get-Content -LiteralPath 'authorized-video-ids.txt'
if ($allIds.Count -ne 150 -or ($allIds | Sort-Object -CaseSensitive -Unique).Count -ne 150) { throw 'Expected 150 distinct IDs' }
$ids = $allIds[0..49] -join ','
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb -s $serial install -r app/build/outputs/apk/debug/app-debug.apk
adb -s $serial install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s $serial shell am instrument -w -e class com.luc4n3x.levyra.player.PlaybackCorpusTest -e levyraPlaybackVideoIds $ids -e levyraPlaybackPasses 2 com.luc4n3x.levyra.debug.test/androidx.test.runner.AndroidJUnitRunner
```

`$ids` contiene gli ID del blocco separati da virgola. Raccogliere le righe
`LevyraPlaybackAB` di ogni run con `adb logcat`, indicando build e blocco nel
nome del risultato. Un avvio riuscito su A e fallito su B blocca la promozione.
L'obiettivo del corpus è 150 avvii su 150.

| Metrica end-to-end | Versione attuale | Versione modificata | Variazione | Esito |
|---|---|---|---|---|
| Avvio riproduzione | Da misurare | Da misurare | — | UNRUN |
| Risoluzione audio | Da misurare | Da misurare | — | UNRUN |
| Latenza JavaScript | Da misurare | Da misurare | — | UNRUN |
| Cambio traccia | Da misurare | Da misurare | — | UNRUN |
| Success rate | Da misurare | Da misurare | — | UNRUN |
| Errori di riproduzione, inclusi HTTP 403 | Da misurare | Da misurare | — | UNRUN |
| RAM/PSS | Da misurare | Da misurare | — | UNRUN |
| CPU | Da misurare | Da misurare | — | UNRUN |
| Richieste di rete | Da misurare | Da misurare | — | UNRUN |
| Stabilità | Da misurare | Da misurare | — | UNRUN |

La matrice sul dispositivo include seek, cambi rapidi, coda lunga, background,
perdita e ritorno della rete, pausa intenzionale durante il recupero, sessione
prolungata con PSS/RSS e verifica delle altre sorgenti. Il test raccoglie
avvio e successo. Risoluzione, HTTP, richieste e cache richiedono i contatori
diagnostici del resolver e del trasporto. CPU, PSS e RSS richiedono misure
di processo con Perfetto o strumenti Android su intervalli equivalenti.
La latenza JavaScript va misurata sul percorso effettivamente selezionato,
distinguendo download, inizializzazione, chiamata e cache hit.

## Evidenza locale e stato di consegna

| Verifica | Risultato |
|---|---|
| Gate rapido e script del repository | PASS con Git Bash in PATH. 317 test degli script. |
| Gate completo | Interrotto su richiesta. |
| Core di estrazione JVM | 75 test superati. |
| LevyraExtractor JVM | 163 test superati e un benchmark opzionale saltato nella suite ordinaria. |
| Suite Android host | 6.183 superati, 1 saltato, 1 fallito. `UpdateReleaseLocalizationTest.releaseNotesShipHighlightsForEveryLanguage` fallisce anche sulla baseline. Il blocco JSON in `docs/RELEASE_NOTES.md` ha una virgola finale. |
| Compilazione APK debug A/B | `assembleDebug` e `assembleDebugAndroidTest` superati in entrambi i worktree. |
| Desktop Windows | Due test di risoluzione diretta e uno smoke test libVLC superati. WAV locale con avanzamento, seek, pausa, ripresa, stop e chiusura ripetuta. |
| Revisione del diff | Revisione di correttezza e verifica rispetto ai requisiti. Il test UMP di troncamento ora esercita l'API di lettura. Il test del corpus verifica l'evento del renderer e l'identità di ogni blocco. |
| Linux nativo e Android su dispositivo | UNRUN. |

Il candidato conserva le due modifiche per la verifica A/B perché le prove
host mostrano un limite di lettura effettivo e un calo misurato delle
allocazioni SABR. La PR è una bozza per la revisione del candidato.
La selezione finale resta aperta fino alla verifica sui contenuti reali
e al confronto per sorgente.
