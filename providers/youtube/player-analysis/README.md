# Levyra extraction core

`levyra-extraction` is a pure Kotlin/JVM module that handles YouTube player JavaScript analysis and hedged audio-stream resolution. It covers semantic transform discovery, URL-factory discovery, legacy pattern fallbacks and concurrent client hedging with a single bounded recovery pass. The Android app wires it in through `YoutubePlayerJsAnalyzer` and `hedgedAudioWithRecovery`.

On Android, the app checks its bundled and last-known-good player registry first, synced from Zemer as primary source and Faraday as fallback. Local JavaScript analysis runs only when no verified configuration is ready. The Android decoder owns the registry, remote-source trust rules and runtime verification.

Runtime dependencies stay limited to the Kotlin standard library and the pinned `kotlinx-coroutines-core` version shared with `:app`. Host apps own HTTP transport, JavaScript execution, config storage and media playback. The module targets Kotlin/JVM only, with no native or iOS targets.

```kotlin
when (val analysis = YoutubePlayerAnalyzer.analyze(playerJavascript)) {
    is YoutubePlayerAnalysis.Candidates -> {
        val timestamp = analysis.signatureTimestamp
        val transforms = analysis.transforms
    }
    is YoutubePlayerAnalysis.Unavailable -> {
        val reason = analysis.reason
    }
}
```

Each candidate carries signature and `n` expressions along with a confidence rank. Hosts must verify candidates before use, since finding a transform in player code does not prove a stream will play. Ambiguous pairs stay separate in deterministic priority order, capped at six results. The analyzer rejects inputs above 6,000,000 UTF-16 code units, and the Android downloader enforces its own byte limit before passing scripts in.

## Audio resolution

`AudioStreamResolver.resolve` takes ordered tiers of suspending client attempts. Each attempt returns a host-verified stream or `null` when inconclusive. The host flags definitive missing-stream errors through `isNoPlayableStream`, and runs URL, expiry, MIME, redirect and transport checks before returning a stream from an attempt.

Without a `StreamQuality` policy, the first valid stream wins. When `StreamQuality` is set and the first valid stream scores below `sufficientRank`, the resolver opens a bounded grace window so in-flight attempts can replace it with a strictly higher-ranked stream. The window closes early as soon as a stream meets `sufficientRank` or all in-flight attempts finish. It never starts later tiers, and if another attempt fails during the window, the resolver keeps the stream it already found.

Tiers run in input order with their configured hedge delay, and the resolver cancels and joins losing attempts before returning. It runs the optional recovery step only when every normal attempt reports `isNoPlayableStream`. Any inconclusive `null`, network, HTTP or verification failure, or coroutine cancellation skips recovery. Outcomes map to `Resolved`, `NoPlayableStream` and `Inconclusive`, and diagnostic formatting redacts stream payloads by default.

Plans allow up to 32 normal attempts across up to 32 tiers, followed by at most one recovery attempt. Plans above those limits or with negative hedge delays fail up front before running any attempt. Android configures up to eight client profiles with health-based ordering, hedge delays, per-client network timeouts, stream verification and an atomic recovery permit. The resolver checks coroutine cancellation before returning a result, even when a client completes without suspending.

## Testing

Run the module test suite from the repository root:

```bash
./gradlew -p providers/youtube/player-analysis test
```

This uses the root Gradle wrapper and version catalog without configuring `:app` or needing an Android SDK. The suite replays synthetic legacy, renamed and unsupported player scripts, guards semantic and URL-factory regressions, and exercises client hedging, recovery and cancellation offline without network calls.

`levyra-extraction` covers script analysis and client-attempt scheduling, not a full standalone YouTube extractor. HTTP fetching, JavaScript execution, decoding, live playback and performance checks live in the host app.
