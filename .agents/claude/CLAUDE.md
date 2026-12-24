# Levyra Claude Code Runtime

Root `CLAUDE.md` is Claude Code's native startup bridge and imports root `AGENTS.md`, the cross-runtime source of truth. Its Levyra Engineering Protocol, quality gate, publication rules, and Result Card already apply in full. This file adds only Claude-specific runtime mechanics; never restate the contract here and never preload `docs/ai/` playbooks wholesale. `docs/ai/EVIDENCE_GATED_COMPLETION.md` stays always active for completion evidence; read `docs/ai/AI_ENGINEERING_GUARDRAILS.md` when its detailed procedure is needed. The root rule "Do not add explanatory source-code comments" also covers code Claude writes for hooks and scripts.

The generated `.claude/` projection may load this file, hooks, rules, agents, and skills after `scripts/sync_agent_runtime.py` runs; the tracked root bridge keeps the contract active even before projection.

## Immediate context budget

Apply the root "Always-on context budget" with Claude tools:

- Use native Glob/Grep for bounded path/text discovery and Read for source ranges; when `graphify-out/` exists and the trusted launcher passes verification, run `python3 scripts/resolve_managed_graphify.py --run -- query "<question>"` (Windows: `py -3.14`) instead of bare `graphify`, and expand to native tools when broader flow matters.
- Batch independent searches and checks in one tool turn; keep dependent edits, validation, and publication sequential.
- Avoid shell pipelines that truncate failure evidence and track the exit status of each command; a successful final command does not prove an earlier test passed.
- Use the existing RTK routes for noisy output and rerun raw when exact diagnostics, security/signing, Perfetto, or R8 evidence matters. Load `levyra-context-efficiency` only when its extended procedure is useful.
- Before editing, state the intended observable result and the narrowest check that proves it; run that check after the latest material edit.
- After compaction, recover the active outcome, requirement list, changed paths, validation state, blocker, and next action, then verify current Git/file state before continuing. Keep working on the active deliverable when a new user message adds a constraint or asks for status.

## Deterministic skill loading

`UserPromptSubmit` runs the shared router. Every item reported under **Mandatory skill load** must be loaded before broad repository reading, editing, or shell work. The owner never needs to name a skill. Do not scan or preload the whole skill tree; invoke only the routed skill bodies.

Compatibility inventory for automatic routes: `levyra-real-engineering`, `levyra-compose`, `levyra-design-taste`, `levyra-android-performance`, `levyra-r8-proguard`, `levyra-ci-workflows`, `levyra-context-efficiency`, `levyra-pr-review`, `levyra-release-check`. The shared router may additionally select `levyra-player`, `levyra-extractor`, `levyra-database`, `levyra-desktop`, `levyra-security-review`, `levyra-project-manager`, `inkblood`, and other focused Levyra skills.

## Subagent token discipline

Subagents already receive project context. Delegate with only the goal, current verified evidence, affected files/symbols, task-specific invariants, acceptance checks, and real blockers. Do not paste the parent transcript, entire files, broad repository summaries, or unused skill bodies into subagent prompts. A subagent report is a claim, not evidence: verify it before relying on it.

Use built-in Explore for broad read-only discovery when appropriate. Use custom implementation/review agents only when isolated context materially improves the work; do not spawn them ceremonially for tiny edits.

## Hooks and resilience

Claude lifecycle hooks are a second enforcement layer, not the only source of instructions:

- `SessionStart` refreshes optional runtime projection/tooling and re-anchors active state;
- `UserPromptSubmit` injects the compact Levyra hard-contract reminder and deterministic skill routing on every user turn;
- mutation hooks enforce scoped-instruction/current-file freshness where supported;
- compaction hooks re-anchor open task state;
- the Stop audit checks evidence before completion.

If optional RTK, memory, or projection setup fails, continue with native tools and report the limitation once. Never weaken safety or validation to make optional tooling work.

## Review and PRs

The protocol's independent final audit runs through `/code-review` when available, otherwise through the repository review stage. PR text follows the root publication rule: the Owner rules body format, else the complete `.github/pull_request_template.md` with unperformed checks left unmarked, and one prose pass with `inkblood`.
