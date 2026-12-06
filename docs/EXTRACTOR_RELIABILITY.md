# Extractor reliability and measured UMP allocation

## Ownership and scope

Both Android in `:app` and Desktop in `desktop/` build against the local `providers/youtube/extractor` composite build, whose Java sources target Java 17. On Android, `:app` owns client selection policy, health tracking, PO Token handling, the WebView cipher runtime and Media3's `SabrDataSource`. On Desktop, `desktop:core` resolves extractor audio candidates and hands verified direct streams to `libVLC`. Offline download selection stays separate from Android's playback-only reduced-quality recovery path.

## Client recovery contract

Android's normal audio hedge runs at the user's requested quality in client-health order. Only after every normal attempt reports conclusive absence of playable audio can one temporarily cooling-down client run a single reduced-quality retry. To qualify, that client must remain on the active playback policy allowlist and must be in cooldown for an invalid stream URL instead of a hard HTTP or access error. The resolver consumes the recovery permit atomically even if the recovered stream later fails verification.

Network errors, HTTP status failures, content restrictions, cipher errors, parse failures and ambiguous verification results all skip recovery. A `null` attempt result counts as inconclusive, a normal success never triggers recovery, and coroutine cancellation stops the entire hedge and propagates to the caller. Video mode, offline export and Desktop stream selection do not use this reduced-quality retry, and an empty policy allowlist stays empty.

Conclusive absence of a format on one video does not penalize global client health for other videos. Reduced quality applies to that single playback request only and never alters the stored user quality setting.

## Cipher and player discovery

Shared `n` parameter transformation updates only the target query parameter and leaves all other query parameters, the URL path and any fragment untouched. Local Java cancellation propagates right away without falling back to remote decoding, and Android separates decoder timeouts from coroutine cancellation and thread interrupts.

Batch URL inputs deduplicate before running the decoder. Every batch still goes through the Android local decoder because it owns epoch-aware caching and caller provenance, while partial batch successes remain available when falling back to remote config sources.

The legacy Java player-discovery helper accepts IAS and ES6 player paths, parses the hash from the embed page and fetches that exact player script over standard YouTube HTTPS paths instead of a hardcoded hash. No production caller invokes that helper today, so its unit tests are maintenance coverage only and do not establish live player-script support on Android or Desktop.

Android runs against an IAS script source inside its WebView JavaScript engine. The instrumented synthetic cipher test covers ES6 arrow functions and `Math.pow` across concurrent signature and `n` requests, and does not claim compatibility with every live YouTube player script.

## SABR and UMP framing

The shared incremental UMP reader reuses one lazily allocated drain buffer per response and allocates zero drain bytes when callers consume each part in full. Zero-progress bulk reads fall back to single-byte reads, truncation and thread interruption surface as errors, and part payload streams honor zero-length reads at part boundaries.

On Android, `SabrDataSource` keeps a bounded reusable UMP buffer, enforces part-size caps, handles zero-progress bulk reads and interrupts, and rejects media-range overflows before advancing reader state. When the segment assembler hits header capacity, it evicts only the oldest header instead of wiping all active headers, and replacing one header leaves unrelated segments intact. Seek, continuation, redirect and endpoint failover stay in `SabrDataSource`.

## Reproducing the UMP allocation benchmark

Run from the repository root on Windows with Java 17:

```powershell
.\gradlew.bat -p providers/youtube/extractor :extractor:testClasses
java -cp 'providers/youtube/extractor/extractor/build/classes/java/main;providers/youtube/extractor/extractor/build/classes/java/test' org.schabi.newpipe.extractor.services.youtube.sabr.UmpReaderBenchmark
```

`UmpReaderBenchmark` streams 10,000 synthetic 64-byte payloads through the production reader offline, runs five warm-up passes per mode and reports the median across seven measured runs. `ThreadMXBean` records current-thread byte allocations, and a consumer checksum keeps the JIT from dead-code eliminating reads.

Results recorded on Windows with Temurin 17.0.20 on the same fixture before and after buffer reuse:

| Mode | Before allocated bytes | After allocated bytes | Before median ns | After median ns |
|:---|---:|---:|---:|---:|
| Consume every payload | 83,120,048 | 1,040,048 | 5,472,900 | 685,400 |
| Discard payloads | 82,080,048 | 248,256 | 11,919,900 | 503,700 |

Byte-allocation drops are deterministic on this fixture, whereas wall-clock nanoseconds vary with JIT state, GC activity and machine load. These figures measure the standalone UMP reader loop only, not app startup, network throughput, device RAM, audio quality or end-to-end playback.

## Optional Windows libVLC smoke test

`VlcAudioPlayerNativeSmokeTest` drives the Desktop `libVLC` player against a generated silent PCM WAV file across play, forward seek, pause, resume, stop and repeated close calls. The test is opt-in and expects 64-bit VLC installed at `C:/Program Files/VideoLAN/VLC`:

```powershell
$env:LEVYRA_NATIVE_SMOKE = '1'
.\desktop\gradlew.bat -p desktop :player:test --tests '*VlcAudioPlayerNativeSmokeTest' --rerun-tasks
```

Without `LEVYRA_NATIVE_SMOKE=1` Gradle skips the test. Passing this local WAV check does not verify online YouTube stream resolution.

## Verification boundaries

These regression tests and microbenchmarks cover local parser, reader and hedge invariants only. Live playback reliability, startup latency, cross-request decoder single-flight, Desktop adaptive client recovery, future YouTube player-script revisions, online download stability and sustained physical-device memory use require separate runtime measurements.
