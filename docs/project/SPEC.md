# Levyra Product and Engineering Specification

## Purpose

This document defines Levyra's durable product behavior, engineering boundaries,
and acceptance criteria. It complements [`../ARCHITECTURE.md`](../ARCHITECTURE.md):
the specification states what must remain true, while the architecture document
describes how the current repository implements it.

Current implementation, tests, build files, workflows, and the nearest
`AGENTS.md` always override stale assumptions. Proposed behavior belongs here
only after the owner has approved it as a project requirement.

## Product scope

Levyra provides independent Android and Windows Desktop music clients.

The Android client is a Kotlin application built around Jetpack Compose,
AndroidX Media3, Room, WorkManager, OkHttp, Coil, and repository-owned playback
and persistence layers.

The Windows Desktop client is an independent Compose Multiplatform application
with its own playback, packaging, versioning, and release lifecycle.

## Required product behavior

### Playback

- A direct user playback request has priority over artwork, lyrics, refresh,
  diagnostics, metadata enrichment, prefetch, and animation.
- Android users retain an explicit choice between song/audio mode and native
  video mode. The application must not silently merge, remove, or override that
  choice.
- Audible playback, queue state, MediaSession, notification, Android Auto, and
  background service state remain synchronized.
- Static artwork is always a valid fallback. Decorative motion artwork is
  muted, optional, limited to song/audio mode, and must never delay playback.
- Stream resolution, fallback, retry, cache, and cancellation behavior must be
  bounded and observable. An inconclusive failure must not be stored as a
  conclusive negative result.
- Older asynchronous work must not publish over newer user intent.
- Audio-mode crossfade uses overlapping players and an equal-power transition;
  it must remain disabled for native-video mode, repeat-one, and low-RAM
  devices. AutoMix may adapt timing only from bounded local track metadata.
- Android Auto keeps the classic MediaBrowser surface and may add a templated
  Car App interface, but both surfaces must use the same MediaSession, queue,
  playback service, and browse catalog.
- Explore exposes Live Radio as a separate Internet-stream mode. It uses the
  existing MediaSession and service but never enters Song Radio, the durable
  music queue, seek, repeat, download, lyrics, or video flows.
- Live Radio playback exposes live state, play/pause, stop, notification and
  background playback, best-effort ICY metadata, and bounded reconnection.

### User data and settings

- Downloads, favorites, playlists, queues, lyrics, history, settings,
  localization, onboarding state, sessions, and backups are preserved unless a
  change explicitly targets them.
- Persistent schema changes require explicit, non-destructive migrations and
  regression coverage.
- Durable identity must not depend on mutable display text.
- Backup and restore behavior must remain backward compatible when new settings
  are introduced.
- Local smart playlists are derived from on-device library and listening data;
  they do not require an account, telemetry, or a second persistent catalog.
- Live Radio favorites and a bounded recent-station list are stored locally
  without an account or a Room schema change.
- Listening Insights is an on-device projection of the existing listening
  event and lifetime stores. It uses `ListenPlayPolicy` for counted plays,
  remains useful without an account, and does not introduce parallel tracking.
  A song without a genre may be looked up on Apple's public catalog, at most once
  each time it is played and never in local mode.
- Automatic backups are opt-in, atomic, checksum-protected, bounded by an
  explicit retention count, and exclude downloaded audio files.

### Interface and accessibility

- Compose state follows unidirectional data flow and keeps screen projections
  stable and appropriately scoped.
- Network, database, parsing, decoding, file, metadata, and blocking native work
  remain off the UI thread.
- Lists use stable unique identity and avoid unnecessary recomposition.
- User-facing text is localized through the existing localization system.
- Accessibility, RTL behavior, reduced-motion choices, lifecycle, and
  configuration changes are considered for visible changes.
- Cached usable content remains visible while secondary refresh work runs.
- Live Radio discovery follows Levyra's selected language, while country and
  radio-language controls continue to allow worldwide manual exploration.
- Listening Insights presents 24-hour, 7-day, 30-day, 6-month, and all-time
  listening periods with aggregate metrics, activity, rhythm, sessions, genres,
  discovery, top music, and paginated searchable history. It must remain responsive with a
  large local event store and keep existing Library, Pulse, Recap, and playback
  behavior intact.

### Offline and network behavior

- Offline content remains usable without requiring remote enrichment.
- Retries, timeouts, response sizes, concurrency, caches, storage growth,
  downloads, and prefetch are bounded.
- Provider-controlled URLs and redirects are treated as untrusted input.
- Live Radio accepts only validated HTTP or HTTPS station URLs, bounds catalog
  responses and retries, and bypasses the finite music playback cache.
- Cancellation is not reported, cached, or counted as an ordinary failure.
- Users may select system DNS, one of the shipped DNS-over-HTTPS presets, or a
  validated custom HTTPS DNS endpoint. HTTP and SOCKS proxies are explicit,
  credential storage is keystore-backed, and stream bypass remains a visible
  user choice. Levyra must never rotate through public or random proxies.

### Music recognition

- Android music recognition uses bounded microphone or consent-based device
  playback capture, a credential-free Shazam-compatible primary provider, and
  an optional AudD fallback configured by the user.
- Raw audio remains on the device. Providers receive only the derived
  fingerprint or the explicit AudD fallback payload when its fallback policy
  permits it.
- Recognition must remain cancellable through UI, notification, service, and
  quick-settings entry points; every capture, provider call, response, and
  history collection is bounded.
- Successful results are matched back to the existing Levyra catalog and saved
  in a non-destructive, bounded local history.

### Levyra Jam

- Android users may create or join one local-network listening session through
  a private IPv4 session code or `levyra://jam/` deep link.
- The host is authoritative for queue, playback position, participant list,
  permission mode, and monotonic revision. Guests never publish canonical
  state and remote updates must not echo back into the session.
- Guest permissions are exactly host-only, add-songs, or collaborative. Every
  incoming message, identity, queue, participant list, URL, and frame size is
  bounded and validated before use.
- Jam uses the existing player and queue as its only playback source of truth,
  performs bounded reconnect attempts, and releases sockets and jobs when the
  session or owning ViewModel ends.

### Settled product decisions

- Adding songs to an existing playlist skips the ones already there, and the import screen offers an explicit choice to add duplicates.
- When a song cannot be played on Android, try the other available providers, then stop on it with an error. Skipping to the next song is an opt-in setting, off by default, that stops after 3 skips in a row. A song restored as paused is never skipped. Two Android paths skip without the setting. A missing local file is skipped up to 8 times in a row, even when it was restored as paused, and an unavailable song from a personal collection up to 8 times within 60 seconds. Desktop has no such setting yet. It moves to the next song and stops when every song in the queue has failed, or when the failed song is the last one and repeat is off. It also stops on a rate-limit error without a saved copy, and when content filters leave no next song.
- When a store of user data cannot be read, the action that would write it fails and the original content is kept. Never treat an unreadable store as empty. Desktop does not meet this yet. A JSON store that cannot be decoded is moved aside, kept as a copy, and the app goes on from defaults that later writes save.
- Legal terms are the exception to "an update never changes": existing users accept them too, and playback stays blocked on every surface until they do.
- The donation sheet may open by itself once after an update, never on a fresh install and never next to another prompt. It may read a public total from a server run by the project, only while the sheet or the support card in Settings is on screen and without sending user data. The separate Android request for a GitHub star follows `SupportPromptSchedule`, which allows opens 1, 11, 21, 31, 41, and 51 of each version until the user answers it.

## Architecture boundaries

- Preserve the current unidirectional flow:
  `user intent -> controller/ViewModel -> repository/player operation ->
  immutable state -> UI`.
- Reuse existing clients, stores, caches, dispatchers, scopes, queues, lifecycle
  owners, players, extractors, and persistence.
- Do not create a second source of truth for playback, queue, persistence,
  localization, update state, or release state.
- Resource ownership must be explicit for coroutines, callbacks, receivers,
  surfaces, native handles, decoders, players, files, caches, and in-flight
  requests.
- Shared work must outlive any one caller when other callers still require it.
- Android and Desktop modules must not acquire accidental release or version
  coupling.

## Security and privacy

- Levyra does not add telemetry, tracking, or unrelated data collection
  without explicit approval.
- Secrets, signing material, keystores, private URLs, `.env`, and
  `local.properties` never enter the repository.
- Remote URLs are validated across scheme, host, port, user info, DNS/IP
  destination, redirect hops, MIME, timeout, filename/path, and response size
  where applicable.
- Android permissions and GitHub Actions permissions follow least privilege.
- Transport, redirect, MIME, checksum, signature, or host validation must not be
  weakened to make one provider response pass.
- Fork code, workflow inputs, downloaded artifacts, deep links, update
  metadata, filenames, and local IPC are untrusted at their relevant boundary.

## Platform and release boundaries

- Android and Desktop version values, packages, tags, artifacts, signing,
  installers, and releases are independent.
- Version values change only as part of an explicitly authorized release task.
- Publishing, merging, tagging, releasing, changing repository settings, and
  uploading store metadata require explicit owner authorization.
- Source builds intended for F-Droid preserve their separate unsigned and
  reproducible-build requirements.

## Engineering process requirements

- Read applicable `AGENTS.md` files, this specification, the active roadmap and
  task phase, relevant native skills, current code, and nearby tests before
  editing.
- Identify the verified current behavior and root cause before implementing a
  defect fix.
- Prefer the smallest coherent change that preserves unrelated behavior.
- Avoid drive-by refactors, dependency churn, version changes, formatting
  noise, speculative abstraction, and parallel infrastructure.
- Add or update regression coverage for defects, migrations, matching,
  security boundaries, lifecycle, and concurrency when applicable.
- Run focused validation first, then the applicable broader repository checks.
- Treat a blocked check as blocked, never as passed.
- Use a dedicated branch and draft pull request by default when publication is
  authorized.

## Non-goals

- Replacing current architecture with a generic framework because an agent
  prefers a different pattern.
- Making Android and Desktop feature-identical at the cost of platform
  reliability.
- Allowing artwork, animation, lyrics, or enrichment to own the playback
  critical path.
- Adding broad autonomous publication or release permissions to an AI agent.
- Treating generated code or an agent report as validation evidence.
- Copying external agent instructions without adapting them to Levyra's current
  repository and risks.

## Acceptance criteria for any change

A change is ready for review only when:

1. its requirement and scope are explicit;
2. behavior that must remain unchanged is identified;
3. the implementation matches current architecture and ownership;
4. relevant focused tests pass or are truthfully reported as blocked;
5. applicable Android, Desktop, documentation, CI, security, or release checks
   are defined and run where the environment supports them;
6. the complete diff contains no unrelated edits, generated artifacts, secrets,
   conflict markers, or accidental version changes;
7. manual checks are listed and left unverified until actually performed;
8. `docs/project/SPEC.md`, `docs/project/ROADMAP.md`,
   `docs/project/TASKS.md`, architecture, and user documentation are
   synchronized when the change affects them;
9. review findings are fixed or explicitly explained against the latest commit;
10. merge and release remain separate owner-controlled actions.
