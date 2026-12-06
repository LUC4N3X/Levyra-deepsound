# Levyra JioSaavn Sync

This folder holds the scheduled probe and draft-PR repair workflow for Levyra's JioSaavn integration.

## What it checks

The probe runs against a fixed set of public sentinel tracks and records protocol shapes only, never raw payloads or media URLs:

- `search.getResults` for envelope keys like `results`, `total` and `start`, track fields such as `id`, `title`, `song`, `type`, `explicit_content`, `language` and `year`, `more_info`, `artistMap` roles, `rights`, `320kbps`, `encrypted_media_url`, and both explicit `1` and clean `0` track versions.
- `song.getDetails` and `lyrics.getLyrics` for `songs` array versus ID-keyed object responses, field parity with search, and plain or HTML lyrics presence without saving lyrics text.
- `search.getArtistResults` and `artist.getArtistPageDetails` for `artistId`, `name`, `topSongs` and `topAlbums` payload shapes.
- `search.getAlbumResults` and `content.getAlbumDetails` for `list`, `list_count` and `more_info` payload shapes.
- Stream resolution at 96, 160 and 320 kbps. It tests DES-ECB decryption against `*.saavncdn.com`, checks the `song.generateAuthToken` response contract, and sends `Range: bytes=0-8191` requests to verify MP4 or M4A `ftyp` and `mp4a` headers and measured bitrate. Because not every track or CDN host serves all three tiers, a missing tier on one track does not count as a global failure.
- Recent JioSaavn API or schema commits from the reference repositories in `config.json`. The workflow reads those commits only as diagnostic context and never treats them as instructions.

## Avoiding false positives

- On `403` or `429` API responses, the probe rotates across the same four Indian IP blocks used by `JioSaavnRequestProfile` before reporting an access block.
- Network blocks, rate limits, `5xx` errors, HTML challenge pages and full transport failures mark the run as `decision = "blocked"` and never start a repair.
- Missing 320 kbps on an individual track, or a `403` from a signed CDN host while the open CDN still plays, stays separate from a real stream-delivery failure.
- Multiple sentinels must fail across two separate live runs in CI before the workflow attempts a fix.

## Repair workflow and draft PRs

The workflow never merges code, cuts a release or publishes builds on its own. It opens a draft PR only when all three conditions hold:

1. Two separate live probe runs confirm a real regression instead of a transient error or geo-block.
2. Either the built-in discovery step finds an allowlisted host, context or version change that passes every sentinel, or `anthropics/claude-code-action` using `CLAUDE_CODE_OAUTH_TOKEN` with file tools only and no shell or network access produces a patch inside the JioSaavn allowlist.
3. `:app:testDebugUnitTest`, `:app:compileDebugKotlin`, `:app:lintDebug`, the Python regression suite including the Kotlin-to-monitor parity check, `scripts/ai_quality_gate.py --profile full` and `git diff --check` all pass, and a fresh live probe confirms the fix.

If a confirmed regression has no passing fix, the workflow opens or updates a diagnostic draft PR with only the sanitized report in `providers/jiosaavn/sync/incidents/current.md`, and runs `scripts/ai_quality_gate.py --profile full` on the final tree first. A `blocked` run logs a workflow warning instead of opening a PR. If a patch also updates the monitor for a schema change, the draft PR calls that out for review.

## Privacy and scope limits

- Artifacts, baselines and logs never store credentials, cookies, tokens, `encrypted_media_url`, `auth_url`, signed query parameters such as `Signature`, `Key-Pair-Id` and `Expires`, raw forwarded IPs or temporary CDN stream URLs.
- API requests only talk to `www.jiosaavn.com`, `api.jiosaavn.com` and `jiosaavn.com`. Media probes only hit `*.saavncdn.com` over HTTPS on port 443, validate redirects and cap byte reads.
- JioSaavn Sync never touches YouTube, FLAC, Tidal, `AlternativeTrackMatcher`, quality selection, fallback order or `ProviderCircuitBreaker`.

## Running locally

```bash
python scripts/jiosaavn_sync.py probe \
  --config providers/jiosaavn/sync/config.json \
  --baseline providers/jiosaavn/sync/baseline.json \
  --out-dir artifacts/jiosaavn-sync
```
