# DupliX

Autonomous, zero-API, crash-aware, and multilingual duplicate issue detection for GitHub repositories.

DupliX runs on Python 3.11+ standard-library modules with zero external runtime packages, zero paid LLM or translation APIs, and zero third-party services. It works in any GitHub repository as a composite GitHub Action or standalone CLI.

## Capabilities

- Strips GitHub Issue Form headings, preflight checkboxes, environment metadata sections, `_No response_` placeholders, and configurable project boilerplate before comparison.
- Extracts Java/Kotlin exception chains, normalized root-cause messages, app and boundary stack frames, R8 `r8-map-id` scoped frames, native tombstones, Android ANR `"main"` and `"RenderThread"` stacks, and HTTP or player error codes.
- Separates reports that share a generic wrapper (`IllegalArgumentException`, `OutOfMemoryError`, `ANR`) when their culprit frames, normalized messages, threads, or error codes point to different causes.
- Matches duplicate reports across languages using diacritic folding, multilingual stopword filtering, character n-grams, and a cross-lingual software and media concept lexicon spanning 15+ languages.
- Applies and reconciles the `possible duplicate` label and updates its English comment in place when the visible text changes. Each comment lists up to 3 matches. DupliX never closes issues automatically.
- Enforces input length bounds, linear-time fence parsing, trusted-bot comment verification, credential redaction, HTTPS host allowlisting, cross-origin redirect blocking, and SHA-256-verified ETag caching.

## Quick start in any GitHub repository

Create `.github/workflows/duplix.yml`:

```yaml
name: DupliX Issue Triage

on:
  issues:
    types: [opened, edited, reopened, labeled, unlabeled]
  workflow_dispatch:
    inputs:
      mode:
        type: choice
        default: audit
        options: [audit, single, open]
      issue_number:
        type: string
        default: ""
      dry_run:
        type: boolean
        default: true

permissions:
  contents: read

jobs:
  triage:
    if: >-
      github.event_name == 'workflow_dispatch' ||
      (
        github.event.issue.state == 'open' &&
        github.event.issue.user.type != 'Bot' &&
        (
          (github.event.action != 'labeled' && github.event.action != 'unlabeled') ||
          contains(fromJSON('["bug", "feature request", "enhancement"]'), github.event.label.name)
        )
      )
    runs-on: ubuntu-latest
    permissions:
      contents: read
      issues: write
    steps:
      - uses: actions/checkout@v7
        with:
          persist-credentials: false
      - uses: ./tools/duplix
        with:
          config-path: .github/duplix.toml
          mode: ${{ github.event_name == 'workflow_dispatch' && inputs.mode || 'event' }}
          issue-number: ${{ inputs.issue_number }}
          dry-run: ${{ github.event_name == 'workflow_dispatch' && inputs.dry_run || false }}
          github-token: ${{ secrets.GITHUB_TOKEN }}
```

When extracted into a standalone repository (`owner/duplix`), replace `uses: ./tools/duplix` with `uses: owner/duplix@v1`.

## Command-line usage

Install locally or invoke directly with `PYTHONPATH=tools/duplix`:

```bash
GITHUB_TOKEN="example_github_token" python3 -m duplix --config .github/duplix.toml \
  audit --repo owner/repo --max-issues 100 --report-dir ./duplix-report

GITHUB_TOKEN="example_github_token" python3 -m duplix --config .github/duplix.toml \
  check --repo owner/repo --issue 123 --dry-run

GITHUB_TOKEN="example_github_token" python3 -m duplix --config .github/duplix.toml \
  scan --repo owner/repo --max-issues 50 --dry-run
```

## Configuration (`.github/duplix.toml`)

All thresholds, exclusions, lookback windows, comment phrasing, and repository template rules live in one TOML (or JSON) file:

| Section | Key | Default | Purpose |
|---|---|---|---|
| `thresholds` | `comment_confidence` | `0.68` | Minimum confidence required to flag an issue |
| `thresholds` | `related_confidence` | `0.58` | Minimum confidence for 2nd and 3rd matches |
| `thresholds` | `min_meaningful_terms` | `5` | Minimum distinct terms required when no crash culprit exists |
| `thresholds` | `max_matches` | `3` | Maximum candidate issues listed in a comment (`1..3`) |
| `history` | `closed_lookback_days` | `120` | Lookback window for recently closed candidate issues |
| `history` | `max_open_issues` | `500` | Maximum open issues fetched per run |
| `history` | `max_closed_issues` | `400` | Maximum closed issues fetched per run |
| `history` | `only_match_older` | `true` | Only match candidates with lower issue numbers |
| `exclusions` | `ignore_labels` | `["not a duplicate", ...]` | Labels that exempt an issue from duplicate triage |
| `exclusions` | `skip_candidate_labels` | `["duplicate", ...]` | Labels excluded as canonical match targets |
| `exclusions` | `ignore_bots` | `true` | Skip issues opened by bot accounts |
| `comments` | `duplicate_label` | `"possible duplicate"` | Label added on match and removed on retraction |
| `comments` | `update_existing` | `true` | Patch existing DupliX comment in place instead of posting new ones |
| `comments` | `remove_label_when_unmatched` | `true` | Remove `possible duplicate` if a re-evaluated issue no longer matches |
| `comments` | `include_candidate_titles` | `false` | Reference `#number` only by default to eliminate title injection |
| `comments` | `max_comments_per_run` | `15` | Per-run write ceiling during bulk scans |
| `comments` | `dry_run` | `false` | Global dry-run switch. `DUPLIX_DRY_RUN` can set it, and action inputs can request an additional dry-run. |
| `templates` | `extra_ignored_sections` | `[]` | Additional Issue Form headings to strip |
| `templates` | `extra_boilerplate_phrases` | `[]` | Additional template sentences to strip |
| `templates` | `app_package_prefixes` | `[]` | Package prefixes treated as primary culprit frames |
| `cache` | `enabled` | `true` | Enable SHA-256-verified JSON ETag and corpus caching |

## Running tests

```bash
python3 -m unittest discover -s tools/duplix/tests -p "test_*.py" -v
```
