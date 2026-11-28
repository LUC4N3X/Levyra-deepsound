# Levyra Canvas catalog

Levyra's `community-canvas` provider supplies optional, read-only motion artwork for Now Playing. It maps a recording to a short looping video and runs every candidate URL through a shared track matcher and URL verifier before playback. Every media URL must use HTTPS on port 443, resolve to an approved host and end in `.mp4` or `.m3u8`.

## Runtime lookup order

`CommunityCanvasProvider` checks up to three layers in order:

| Order | Source | Role |
|:--:|:--|:--|
| 1 | `canvas-data/catalog/index/v2` | Hash-sharded index on the repository's `canvas-data` branch |
| 2 | `canvas-data/catalog/community-canvas.json` | Bounded flat snapshot used only when the index is unreachable or a track has no index keys |
| 3 | `OnDemandCanvasResolver` | Optional bounded live lookup when `CANVAS_RESOLVER_URL` and `CANVAS_CLIENT_KEY` are configured and local candidates fall below confidence |

When the sharded index responds, the app never downloads the full catalog, and a miss in a healthy index is final for the static mirror without falling back to `community-canvas.json`. If one shard request fails while another shard returns a valid match, Levyra keeps that match. Builds without `CANVAS_RESOLVER_URL` and `CANVAS_CLIENT_KEY`, including F-Droid and local source builds, skip `OnDemandCanvasResolver` without making a network request.

In automatic motion-artwork mode, Levyra checks Apple Music motion artwork first, then provider video covers, then `community-canvas`, and finally local animated cover art. Android never fetches raw third-party catalog lists directly and reads static catalog files only from the sanitized `canvas-data` branch.

In the stacked fullscreen player, a verified Canvas plays muted edge to edge behind the transport controls through a dedicated audio-disabled Media3 player, while side-by-side and native video modes keep their normal layouts.

## Sharded index format

The hash-sharded layout lets the catalog grow without enlarging the APK or parsing a large JSON catalog on the phone. For the active track, Android derives up to three lookup keys:

- `i|<ISRC>` when a valid ISRC is present
- `t|<normalized title>|<normalized artists>|<normalized album>`
- `a|<normalized artists>|<normalized album>`

Python build scripts and the Android client share identical artist separators, text normalization, SHA-256 hashing and unpadded URL-safe Base64 encoding, verified in CI against shared test vectors before any index publish.

Each key hashes with SHA-256 into an unpadded URL-safe Base64 digest, while its leading hex characters pick the shard file. A normal lookup downloads:

1. One small manifest cached for 6 hours
2. Zero to three candidate shards matching the track's prefixes
3. No other catalog files

The manifest carries a prefix bitset to skip 404 requests on empty shards, a `contentDigest` for the generation, an immutable `shardDirectory` such as `g8fac2af10c9a06ad/p2`, entry counts and the largest shard size. An 8-entry in-memory LRU caches downloaded shards for 6 hours under keys scoped to `contentDigest` and `shardDirectory`, so album playback reuses shards and manifest updates never mix rows across generations.

`scripts/build_community_canvas_index.py` picks a 2- to 5-character hex prefix depth so every shard stays under the 96 KiB target and within the 192 KiB hard cap. Adding more tracks creates more shards on `canvas-data` instead of bigger client downloads. Compact shard rows store only the digest, media URL, scope and optional ISRC and dimensions, and omit raw title, artist and album strings because the client verifies matches against the active track.

## Local cover motion fallback

When no Canvas matches, the device is offline or a video does not render its first frame within 6 seconds, the player animates the loaded album cover locally with a 12-second reversible pan, zoom and slight tilt cycle. The animation runs only during active playback, pauses right away when playback stops, turns off in Android Battery Saver and on low-RAM devices, and uses the bitmap already in memory without downloading or caching extra files.

## Immutable generation publishing

Each index build writes to its own content-addressed path:

```text
catalog/index/v2/g<first-16-hex-of-contentDigest>/p<prefixChars>/shards/<prefix>.json
```

The manifest requires its `shardDirectory` prefix to match `contentDigest`, and new publishes commit the new shard folder and updated manifest pointer together without overwriting older generations. Clients holding a cached manifest can finish fetching shards from that generation until their 6-hour manifest TTL expires.

## Editorial source ingestion

`catalog/community-canvas-sources.json` lists the upstream catalog inputs, currently the sanitized `spotify-editorial-canvas` feed built in GitHub Actions.

Inside the editorial collector workflow, the script tries its web-player Canvas resolver first and falls back to a PaxSenix-compatible request profile for unresolved track IDs. Both paths mint a short-lived token from `LEVYRA_EDITORIAL_SP_DC` inside the workflow runner and never send the cookie to Canvas endpoints or external services. No cookies or tokens ever reach published JSON, Android builds or logs. Published entries carry only track metadata, optional ISRC and an allowlisted `canvaz.scdn.co` URL. If credentials expire or both resolvers fail, the workflow keeps the previous valid catalog intact.

Exact duplicate rows collapse across sources, while distinct approved URLs for the same recording stay separate so the client verifier can pick a working stream. Any URL outside the host allowlist aborts the workflow run.

## Compatibility snapshot

CI generates the full normalized catalog only as a temporary workspace file to feed shard generation and does not commit it to `canvas-data`. Alongside the sharded index, the workflow writes `catalog/community-canvas.json` under schema version 1 with a 900 KiB ceiling, a 100-entry minimum and an explicit `fullEntryCount` field:

```json
{
  "version": 1,
  "generatedAt": "2026-08-01T04:37:00Z",
  "sources": [
    {
      "name": "spotify-editorial-canvas",
      "location": "https://raw.githubusercontent.com/LUC4N3X/Levyra-deepsound/editorial-data/catalog/spotify-canvas.json",
      "required": false,
      "entries": 187,
      "status": "ok"
    }
  ],
  "fullEntryCount": 187,
  "items": [
    {
      "song": "Dracula",
      "artist": "Tame Impala",
      "album": "Deadbeat",
      "url": "https://canvaz.scdn.co/upload/artist/video/example.cnvs.mp4"
    }
  ]
}
```

## Source entry schema

| Field | Required | Validation rules |
|:--|:---:|:--|
| `song` | yes | Non-blank recording title |
| `artist` | yes | Split with the shared Android and Python artist separators before hashing |
| `album` | yes | Non-blank release title |
| `url` | yes | HTTPS on port 443, allowlisted host, `.mp4` or `.m3u8` path |
| `scope` | no | `track`, `song` or `album`. Other values are ignored |
| `isrc` | no | Matches `^[A-Z]{2}[A-Z0-9]{3}[0-9]{7}$` |
| `width` / `height` | no | Positive integers published as a pair |

Parsers ignore unknown fields, and breaking index changes must increment the index path version so older app releases fall back cleanly.

## Scope inference

An album Canvas applies across an entire release, while a track Canvas applies to one song. The builder assigns scope in three steps:

1. An explicit `track`, `song` or `album` value in `scope` wins.
2. When `scope` is absent, `/Album/` or `/Song/` segments in the media URL path set the scope, and `/Album/` entries emit both an exact track key and an album key.
3. All remaining entries default to track scope, except when the same media URL appears on two or more tracks from the same artist and album, which also emits an album key.

## Security and size caps

Both `COMMUNITY_MEDIA_HOSTS` in `CommunityCanvasProvider.kt` and `ALLOWED_HOSTS` in `scripts/sync_community_canvas.py` lock media URLs to the exact host `canvaz.scdn.co`. Subdomains, userinfo credentials, query parameters, URL fragments and custom ports fail validation before publication and before playback.

Runtime and build caps:

- CI ingestion caps each configured source at 256 MiB
- `community-canvas.json` stays under 900 KiB on publish, with a 1 MiB read ceiling on Android
- Index manifests cap at 256 KiB, and index shards cap at 192 KiB with a 96 KiB target
- Indexed lookups time out at 4.5 seconds or less to leave room for fallback
- Negative misses expire after 10 minutes
- All OkHttp calls cancel immediately with their owning coroutine

## Mirror workflow

`.github/workflows/community-canvas-mirror.yml` runs validation on pull requests without secrets or write permissions, and publishes from `main` daily at 04:37 UTC or via `workflow_dispatch`. Each publish run checks the Python/Android hash vectors, ingests and normalizes configured sources, writes `community-canvas.json`, builds the sharded index, verifies the manifest and shard caps, and commits the new generation and manifest atomically to `canvas-data`.

## Local commands

Normalize configured sources, write the compatibility snapshot and build the sharded index:

```bash
python3 scripts/sync_community_canvas.py \
  --sources-file catalog/community-canvas-sources.json \
  --output build/canvas/community-canvas-full.json \
  --compat-output build/canvas/community-canvas.json

python3 scripts/build_community_canvas_index.py --self-test

python3 scripts/build_community_canvas_index.py \
  --input build/canvas/community-canvas-full.json \
  --output-dir build/canvas/index
```

Normalize a single local fixture file:

```bash
python3 scripts/sync_community_canvas.py \
  --input canvas.json \
  --output build/canvas/community-canvas-full.json \
  --compat-output build/canvas/community-canvas.json \
  --min-entries 1 \
  --compat-min-entries 1
```

Run the Android motion-artwork unit tests and release checks:

```bash
./gradlew --no-daemon :app:testDebugUnitTest \
  --tests 'com.luc4n3x.levyra.feature.motion.*'
./gradlew --no-daemon :app:lintRelease :app:assembleRelease
```
