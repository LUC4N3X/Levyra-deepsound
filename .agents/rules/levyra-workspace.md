# Levyra workspace rule

@../../AGENTS.md

This is a thin Antigravity-specific bridge. The imported root `AGENTS.md` is
authoritative for the instruction hierarchy, the Levyra Engineering Protocol,
the "Automatic skill routing" section, the work method, the quality gate,
publication boundaries, and the Result Card — do not restate that content
here. Apply
`../../docs/ai/AI_ENGINEERING_GUARDRAILS.md` before production-code
implementation or broad review, apply
`../../docs/ai/EVIDENCE_GATED_COMPLETION.md` to non-trivial work, and apply
`../../docs/ai/ALWAYS_ON_AGENT_GUARDS.md` to every engineering task.

Inside this repository, root `AGENTS.md`, this rule, and the owner decision
file named in `AGENTS.md` take precedence over conflicting global user rules such as
`~/.gemini/GEMINI.md`. Antigravity has no lifecycle hooks, so apply the
Levyra Engineering Protocol and end significant work with its Result Card
without waiting for a reminder.

## Non-optional harness contract

The always-on guard document is not a skill and must never depend on Gemini or
Antigravity deciding whether it is relevant. Keep this workspace rule **Always
On**. Root/scoped instructions, automatic matching-skill routing,
current-file-before-mutation, acceptance gates, final-diff review,
anti-AI-comment discipline, structural navigation ordering, and
compaction/resume re-anchoring apply continuously.

When the runtime exposes lifecycle enforcement equivalent to pre/post tool,
compaction, or stop hooks, use the checked-in Levyra harness rather than
reimplementing the policy from memory. When it does not, follow the same
contract directly and treat repository validators/CI as the enforcement
backstop.

## Antigravity-specific automation

Ensure the owner-authorized pinned RTK build before the first noisy
shell-capable command, without asking the owner to run setup:

- Windows PowerShell: `./scripts/ensure-rtk.ps1 -Quiet`;
- Bash/WSL/Linux/macOS: `./scripts/ensure-rtk.sh --quiet`.

These scripts are idempotent: they only install `rtk-ai/rtk` when
`rtk --version` and `rtk gain` do not already prove the tool is ready. If Cargo
is unavailable or installation fails, continue with raw commands and report the
limitation once. Never weaken sandboxing or approval controls to make RTK
install.

For any other task-required tool, follow the narrow installation authorization
in `ALWAYS_ON_AGENT_GUARDS.md`: verify it is missing, install only that useful
dependency from a trusted upstream, prefer user/project scope, verify it after
installation, and never turn this into a broad package upgrade or admin/root
escalation.

When prior-session context is materially useful and claude-mem tools are
absent, run the pinned dedicated claude-mem setup once automatically, then
retry the focused lookup. If setup or health checks fail, continue without
memory. See `../../docs/ai/CLAUDE_MEM.md`.

## Skills discovered here

Antigravity reads skills from `.agents/skills/<skill-name>/SKILL.md`; open the
repository root as the workspace so discovery is complete, and keep this rule
**Always On** when an activation control is available.

Select every matching skill automatically from the task itself using root
`AGENTS.md`'s "Automatic skill routing" section. Never require the owner to name a
skill. When shell execution is appropriate, `scripts/agent_skill_router.py` is
the shared deterministic reference used by Claude and Codex; Antigravity should
produce equivalent matches. Follow each referenced
`.agents/skills/*/SKILL.md` procedure directly rather than reconstructing it
from memory.

The shared automatic routes include `levyra-real-engineering`, `levyra-compose`,
`levyra-design-taste`, `levyra-android-performance`, `levyra-r8-proguard`,
`levyra-android-intent-security`, `levyra-ci-workflows`,
`levyra-context-efficiency`, `levyra-pr-review`, and `levyra-release-check`.

This includes `levyra-android-reverse-engineering` for APK/XAPK/AAB/DEX/JAR/AAR,
jadx/smali, compiled API extraction, binary call-flow, or Kotlin/R8 metadata
analysis; pair it with `levyra-security-review` and with `levyra-r8-proguard`
when obfuscation/shrinker behavior matters. The canonical
`levyra-real-engineering`, `levyra-design-taste`, and reverse-engineering adapters
remain authoritative over upstream packages.

For security-sensitive work, load `levyra-security-review` (paired with
`levyra-android-intent-security` for Android component-boundary work) and
follow the shared cycle: threat model, identification, safe validation, minimal
remediation, human review, revalidation. RTK reduces command output; it is not
validation authority — rerun the exact command raw whenever compact output
hides required evidence. Keep exploit evidence, hashes, signatures, secret
scans, and signing evidence raw.

Without lifecycle hooks, run the root quality gate yourself:
`python3 scripts/ai_quality_gate.py --profile fast` before commit and before push or PR. It is the only
mandatory local gate; `python3 scripts/ai_quality_gate.py --profile full` runs only when
the owner explicitly asks.
