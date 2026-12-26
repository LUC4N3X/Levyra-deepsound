# Levyra Documentation

Index of Levyra's technical, product, legal and AI-workflow docs.

## Directory layout

```text
docs/
├── README.md                        this index
├── AGENTS.md                        rules for editing documentation
├── ARCHITECTURE.md                  current Android and Desktop architecture
├── DESIGN.md                        product UI and Material 3 Expressive direction
├── COMMUNITY_CANVAS_CATALOG.md      sharded motion-artwork catalog and mirror pipeline
├── EXTRACTOR_RELIABILITY.md         extractor recovery rules and UMP reader benchmarks
├── REMOTE_ANNOUNCEMENTS.md          in-app announcement feed and F-Droid gating
├── SHARED_MEDIA_PROVIDER_DOWNLOAD_ENGINE_3.md  shared links, provider router and download engine
├── DUPLIX.md                        autonomous duplicate issue triage and dry-run audit
├── PUREDIRECT.md                    PureDirect USB DAC engine and diagnostics
├── PUREDIRECT_COMPATIBILITY.md      PureDirect DAC compatibility matrix
├── crash-reporting.md               private `:diagnostics` crash recovery and exports
├── personal-collections.md          M3U/M3U8 and JSON personal collection formats
├── desktop-downloads.md             Windows and Linux download and install guide
├── THIRD_PARTY_NOTICES.md           open-source acknowledgements and license notices
├── RELEASE_NOTES.md                 notes for the current release
├── legal/
│   └── LEGAL.md                     full legal notice and rights-holder contact
├── project/                         durable specs, roadmap and active phase
│   ├── README.md
│   ├── SPEC.md
│   ├── ROADMAP.md
│   └── TASKS.md
├── ai/                              AI-assisted engineering workflows and runbooks
├── agents/                          shared domain terms and issue-tracking notes
├── site/                            public MkDocs documentation site
└── assets/                          README cards, badges and screenshots
```

## Architecture and runtime guides

- [`ARCHITECTURE.md`](ARCHITECTURE.md) covers module boundaries, playback resolution, caching, persistence and data flow across Android and Desktop.
- [`DESIGN.md`](DESIGN.md) covers Levyra's visual language, skins, typography and motion rules.
- [`COMMUNITY_CANVAS_CATALOG.md`](COMMUNITY_CANVAS_CATALOG.md) covers the hash-sharded Canvas index, `canvas-data` mirror workflow and `canvaz.scdn.co` host allowlist.
- [`EXTRACTOR_RELIABILITY.md`](EXTRACTOR_RELIABILITY.md) covers single-shot client recovery, SABR/UMP framing and allocation benchmarks.
- [`crash-reporting.md`](crash-reporting.md) covers private crash capture in `:diagnostics`, redaction and user-initiated exports.
- [`DUPLIX.md`](DUPLIX.md) covers autonomous GitHub duplicate issue detection, `.github/duplix.toml` thresholds, and dry-run historical audits.
- [`personal-collections.md`](personal-collections.md) covers M3U, M3U8 and JSON schemas and network rules for personal HTTP/HTTPS collections.
- [`REMOTE_ANNOUNCEMENTS.md`](REMOTE_ANNOUNCEMENTS.md) covers the remote announcement feed and why F-Droid builds disable it.
- [`SHARED_MEDIA_PROVIDER_DOWNLOAD_ENGINE_3.md`](SHARED_MEDIA_PROVIDER_DOWNLOAD_ENGINE_3.md) covers incoming shared links, the provider router and the download engine.
- [`desktop-downloads.md`](desktop-downloads.md) lists Windows, Linux and macOS packages and install steps, and [`../desktop/README.md`](../desktop/README.md) covers the Desktop app internals and packaging.

- [PureDirect USB DAC engine and diagnostics](PUREDIRECT.md)
- [PureDirect DAC compatibility matrix](PUREDIRECT_COMPATIBILITY.md)

## Product planning and legal

- [`project/SPEC.md`](project/SPEC.md) holds owner-approved product and engineering requirements.
- [`project/ROADMAP.md`](project/ROADMAP.md) orders upcoming engineering phases, risks and exit checks.
- [`project/TASKS.md`](project/TASKS.md) tracks the single active phase and its validation results.
- [`project/README.md`](project/README.md) explains how `SPEC.md`, `ROADMAP.md` and `TASKS.md` fit together.
- [`legal/LEGAL.md`](legal/LEGAL.md) and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) hold the project legal notice and third-party license disclosures.
- [`RELEASE_NOTES.md`](RELEASE_NOTES.md) holds the notes for the current release.
- [`site/`](site/index.md) holds the public user and developer documentation published with MkDocs.

## AI-assisted engineering

- [`ai/README.md`](ai/README.md) indexes all agent and AI workflow guides.
- [`ai/WORKFLOW.md`](ai/WORKFLOW.md) tracks delivery states from implementation through review, CI, merge and release.
- [`ai/RTK.md`](ai/RTK.md) covers RTK setup, output filtering and raw fallback.
- [`ai/CODEX_SECURITY.md`](ai/CODEX_SECURITY.md) covers threat modeling, security review and remediation across Codex, Claude Code, ChatGPT Projects and Antigravity.
- [`ai/ANTIGRAVITY.md`](ai/ANTIGRAVITY.md) covers workspace rules, skill routing and verification in Antigravity.
- [`ai/OPENCLAW.md`](ai/OPENCLAW.md) covers OpenClaw workspace isolation and subagent delegation.
- [`ai/CHATGPT_PROJECT_INSTRUCTIONS.md`](ai/CHATGPT_PROJECT_INSTRUCTIONS.md) holds the prompt text pasted into the Levyra ChatGPT Project.

## Keeping docs in sync

- Give each topic one home and link to it instead of copying sections across files.
- Edit `project/SPEC.md` only when durable requirements or non-goals change, and edit `project/ROADMAP.md` only when phase order, risks or exit checks change.
- Replace completed work in `project/TASKS.md` instead of turning it into a changelog.
- Update `ARCHITECTURE.md` whenever module ownership, data flow, persistence, playback, networking or release structure changes.
- Update `ai/RTK.md`, `.rtk/filters.toml` and the setup scripts together when RTK behavior changes.
- Update `ai/CODEX_SECURITY.md`, `levyra-security-review` and runtime routing bridges together when security review rules change.
- Keep images, SVGs and showcase cards under `assets/`, and follow [`AGENTS.md`](AGENTS.md) on every doc edit.
