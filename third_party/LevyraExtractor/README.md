<div align="center">

# LevyraExtractor

**Media metadata and stream extraction library for Levyra.**

[![Release](https://img.shields.io/github/v/release/LUC4N3X/LevyraExtractor?style=flat-square&logo=github)](https://github.com/LUC4N3X/LevyraExtractor/releases)
[![JitPack](https://img.shields.io/jitpack/version/com.github.LUC4N3X/LevyraExtractor?style=flat-square)](https://jitpack.io/#LUC4N3X/LevyraExtractor)
[![Java 17](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/17/)
[![GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square)](LICENSE)

</div>

---

## Overview

LevyraExtractor is the media extraction library behind **Levyra** on Android, Windows and Linux. It forks [InfinityLoop1308/PipePipeExtractor](https://github.com/InfinityLoop1308/PipePipeExtractor) on top of the NewPipe extractor architecture and adds multi-client stream resolution, structured failure diagnostics and fallback handling for Levyra's player.

For YouTube playback, LevyraExtractor queries the Android VR, Safari and TVHTML5 clients independently, keeps each client's generated CPN intact, batches URL deobfuscation in a single pass and merges direct audio, muxed video and video-only formats. It falls back to SABR or HLS only when no direct stream is available, and a failure on one client never discards a valid response from another.

This is an independent downstream fork and is not an official NewPipe, PipePipe, Metrolist, Google or YouTube project.

## Features

- Multi-client YouTube stream resolution across Android VR, Safari and TVHTML5 with per-client CPN preservation
- Cross-client direct stream aggregation with single-pass batched URL deobfuscation, plus SABR and HLS fallback
- Format selection, short-lived response caching and in-flight duplicate request sharing
- Structured playback and fallback diagnostics instead of silent empty results
- SponsorBlock skip segments and Return YouTube Dislike ratings
- Service extractors for YouTube, SoundCloud, Bandcamp, PeerTube, media.ccc.de, BiliBili and NicoNico

## Requirements

LevyraExtractor targets **Java 17** and publishes builds through [GitHub Releases](https://github.com/LUC4N3X/LevyraExtractor/releases) and [JitPack](https://jitpack.io/#LUC4N3X/LevyraExtractor). Host applications supply the HTTP downloader implementation and own network timeouts, retries, cancellation and response cleanup.

## Credits

- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) and [NewPipe](https://github.com/TeamNewPipe/NewPipe) created the upstream extractor architecture, service implementations and application ecosystem.
- [PipePipeExtractor](https://github.com/InfinityLoop1308/PipePipeExtractor) and [PipePipe](https://codeberg.org/NullPointerException/PipePipe) form the direct downstream lineage this fork builds on.
- [MetrolistExtractor](https://github.com/MetrolistGroup/MetrolistExtractor) and [Metrolist](https://github.com/MetrolistGroup/Metrolist) were references for modern YouTube playback handling.
- [SponsorBlock](https://github.com/ajayyy/SponsorBlock) supplies community skip-segment data, and [Return YouTube Dislike](https://github.com/Anarios/return-youtube-dislike) supplies community rating data.

Thanks to **Christian Schabesberger**, **Team NewPipe** and every NewPipe, PipePipe, Metrolist and downstream contributor whose work lives in this codebase.

The library also uses open-source dependencies including jsoup, OkHttp, Wire, Protocol Buffers, nanojson, Java-WebSocket, Brotli, Apache Commons and SpotBugs Annotations. Original copyright notices and licenses stay in the source tree, and all names and trademarks belong to their respective owners.

## Disclaimer & license

Online services change without notice, so extractors occasionally need updates to stay compatible. Use this library responsibly and follow copyright law and each service's terms.

LevyraExtractor is licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE) for the full text.

---

<div align="center">

Built for **Levyra** by [LUC4N3X](https://github.com/LUC4N3X)

</div>
