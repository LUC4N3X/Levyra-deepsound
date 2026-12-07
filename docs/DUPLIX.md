# DupliX Duplicate Issue Detection

DupliX is Levyra's autonomous, zero-API duplicate issue detection system. It runs in GitHub Actions and local maintainer CLI sessions without touching Android (`app/`), Desktop (`desktop/`), or packaged APK and installer assets.

## Architecture and ownership

| Path | Responsibility |
|---|---|
| `tools/duplix/duplix/` | Portable Python 3.11+ standard-library engine (normalization, crash/ANR/R8 diagnostics, multilingual lexicon, sparse IDF scorer, ETag cache, REST client, CLI) |
| `tools/duplix/action.yml` | Reusable composite GitHub Action for standalone adoption in any repository |
| `tools/duplix/tests/test_duplix.py` | Unit, regression, multilingual, portability, and security test suite |
| `scripts/tests/test_duplix.py` | Bridge wiring DupliX tests into `scripts/ai_quality_gate.py` |
| `.github/duplix.toml` | Centralized Levyra thresholds, exclusions, history depth, comment rules, and template stripping |
| `.github/workflows/duplix.yml` | Event-driven (`issues: [opened, edited, reopened]`) and manual (`workflow_dispatch`) triage workflow |
| `.github/workflows/issue-labels.yml` | Provisions the `possible duplicate` label alongside standard repository labels |

## Detection pipeline

1. `duplix/security.py` and `duplix/normalizer.py` clamp input sizes (`512` title chars, `128 KiB` body chars), strip Unicode format/bidirectional control characters and ANSI sequences, remove internal `<!-- duplix:... -->` markers from untrusted text, and split Markdown sections and fenced blocks (`3+` backticks or tildes, including nested 4-backtick crash exports) in linear time. Platform metadata (`android`, `windows`, `linux`, `shared`) is extracted before discarding boilerplate from `.github/ISSUE_TEMPLATE/bug_report.yml`, `feature_request.yml`, `puredirect_usb_dac.yml`, and `:diagnostics` crash-report headers.
2. `duplix/diagnostics.py` extracts exception chains (`Caused by:` prioritized as root cause), normalized exception messages (replacing dynamic quoted keys, hex pointers, and numbers while filtering generic ART OOM allocation text), R8 frames scoped by `R8 map id`, framework boundary frames, Android ANR `"main"` and `"RenderThread"` stacks, and HTTP or playback error codes. When two reports share a generic wrapper (`IllegalArgumentException`, `OutOfMemoryError`, `ANR`) or truncated exit preview without shared culprit frames or messages, an explicit divergence penalty caps the score below threshold.
3. `duplix/multilingual.py` and `duplix/scorer.py` combine title and body unigram+bigram sparse IDF vectors, character 4-grams, and a cross-lingual software/playback concept lexicon spanning 15+ languages, with platform-mismatch dampening when explicit OS targets conflict without a shared extractor trace.
4. `duplix/comments.py` and `duplix/engine.py` manage the `possible duplicate` label and maintain at most one concise English comment listing up to 3 candidate issues (`#number` with state and evidence summary). A 16-character digest (`<!-- duplix-digest:... -->`) prevents redundant edits; changed match sets patch the existing bot comment in place; edits that drop below threshold remove `possible duplicate` and retract the note. DupliX never closes issues.

## Dry-run validation and manual execution

### Local dry-run historical audit

Verify precision against real repository issues without modifying labels or comments:

```bash
PYTHONPATH=tools/duplix GITHUB_TOKEN="example_github_token" \
  python3 -m duplix --config .github/duplix.toml \
  audit --repo LUC4N3X/Levyra-deepsound --max-issues 80 --report-dir .report/duplix
```

### Single-issue or open-queue manual dispatch

In GitHub Actions -> **DupliX Issue Triage** -> **Run workflow**:

- `mode = audit` (`dry_run = true`) evaluates historical issues and publishes a Markdown table to `$GITHUB_STEP_SUMMARY` plus a downloadable `duplix-evaluation-<run>` artifact (`summary.md` and `report.json`).
- `mode = single` with `issue_number` evaluates one specific issue (`dry_run = true` by default until unchecked).
- `mode = open` scans open issues in bulk, bounded by `max_issues` and `comments.max_comments_per_run`.

Repository variables `DUPLIX_DRY_RUN` (`true` or `false`), `DUPLIX_COMMENT_THRESHOLD`, and `DUPLIX_CLOSED_DAYS` override `.github/duplix.toml` at runtime without requiring a commit.
When the effective configuration enables dry-run, manual dispatches also stay read-only.
Automatic and manual runs that can write share a queue across the repository. Explicit dry-runs and audits can run alongside them.

## Security and rate-limit controls

- `.github/workflows/duplix.yml` reads `$GITHUB_EVENT_PATH` directly in Python and passes dispatch inputs exclusively through environment variables, avoiding shell interpolation of untrusted issue content.
- Checkout runs with `persist-credentials: false`, `contents: read` at workflow root, and `issues: write` scoped to the triage job.
- Only comments authored by trusted bot accounts (`Bot` user type or `security.trusted_bot_logins`) are recognized as existing DupliX comments.
- DupliX checks up to 1,000 comments for an existing note. If GitHub still reports more pages, the lookup fails before any comment or label change on that issue.
- Candidate references use `#<number>` by default instead of echoing untrusted issue titles; if `include_candidate_titles` is enabled, URLs, HTML tags, `@mentions`, `#refs`, and Markdown control characters are stripped.
- `DuplixCache` stores SHA-256-verified, secret-redacted JSON snapshots and HTTP `ETag` values under `${RUNNER_TEMP}/duplix-cache` so unchanged issue pages return `304 Not Modified` without consuming GitHub REST quota. `GitHubRestClient` honors `Retry-After` and `X-RateLimit-Reset` and exits cleanly when rate-limited.
