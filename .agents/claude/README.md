# Levyra Claude Code Configuration

Levyra keeps Claude-specific tracked runtime sources under `.agents/claude/` and
shared project skills under `.agents/skills/`.

A tiny tracked root `CLAUDE.md` is intentionally present because Claude Code
natively reads `CLAUDE.md`, not `AGENTS.md`. The root bridge imports `AGENTS.md`
so the essential Levyra contract is available immediately in a fresh clone,
before any generated `.claude/` projection exists.

## Canonical structure

```text
CLAUDE.md                      native startup bridge -> @AGENTS.md
AGENTS.md                      compact cross-runtime contract

.agents/
├── claude/
│   ├── CLAUDE.md              Claude-specific runtime guidance
│   ├── README.md
│   ├── settings.json
│   ├── agents/
│   ├── hooks/
│   └── rules/
└── skills/
    └── */SKILL.md
```

The generated `.claude/` directory remains local and ignored. There is still no
tracked duplicate `.agents/claude/skills/` tree.

## Native Claude projection

Runtime setup materializes the optional native surface:

```text
.claude/
├── CLAUDE.md        <- .agents/claude/CLAUDE.md
├── settings.json    <- .agents/claude/settings.json
├── agents/          <- .agents/claude/agents/
├── rules/           <- .agents/claude/rules/
└── skills/          <- .agents/skills/
```

The projected `.claude/CLAUDE.md` contains Claude-specific runtime guidance only;
root `CLAUDE.md` + imported `AGENTS.md` remain the reliable startup contract.

After a fresh clone, a new worktree, or agent-infrastructure changes, project
and check the checkout-local Claude and Codex files without changing user-wide
tools:

```bash
python3 scripts/sync_agent_runtime.py --runtime all --quiet
python3 scripts/sync_agent_runtime.py --runtime all --check
```

On Windows without `python3`, use `py -3.14`:

```powershell
py -3.14 scripts/sync_agent_runtime.py --runtime all --quiet
py -3.14 scripts/sync_agent_runtime.py --runtime all --check
```

Pass `--runtime claude` when you only want to refresh or check `.claude/`.
SessionStart/resume refreshes the projection again once native project settings
are active.

On a machine that has not been set up yet, offer full setup and run it only
after the user agrees, because it installs RTK (with `-InstallRtk` /
`--install-rtk`), graphify, pstack, and global Codex skills at user scope in
addition to running `sync_agent_runtime.py`:

```powershell
.\scripts\setup-ai.ps1 -InstallRtk
```

or:

```bash
./scripts/setup-ai.sh --install-rtk
```

## Automatic instruction and skill loading

The reliability chain is deliberately layered:

1. root `CLAUDE.md` loads natively at startup and imports `AGENTS.md`;
2. generated `.claude/CLAUDE.md` adds only Claude-specific runtime guidance;
3. `UserPromptSubmit` re-anchors a compact hard contract on every prompt;
4. the shared router selects only matching Levyra skills;
5. path-scoped rules/instructions load when relevant files are touched.

This avoids depending on Claude voluntarily searching for repository rules and
also avoids stuffing every specialized procedure into startup context.

`.agents/skills/` remains the only tracked Levyra skill tree. Claude discovers
the generated `.claude/skills/` view; Codex reads the canonical tree directly.

## Settings and hooks

Tracked settings live at `.agents/claude/settings.json`; generated
`.claude/settings.json` is what Claude Code consumes locally.

The settings preserve permission guardrails, project plugins, SessionStart
environment checks, prompt routing, always-on harness,
checkpointing, comment guard, compaction re-anchoring, and completion audit.

`UserPromptSubmit` must always inject the compact hard contract even if skill
routing returns no specialized match. If Python is unavailable, the hook emits a
minimal static fallback rather than silently providing no context.

Optional tooling is fail-open: unavailable RTK or memory tooling
must not block normal coding. Validation claims remain evidence-based.

## Ponytail coding mode

The repository skill at `.agents/skills/ponytail/SKILL.md` is the default
Ponytail mode for every runtime. Root `AGENTS.md` makes it mandatory for every
code edit, and the `UserPromptSubmit` hook repeats that rule on each prompt, so
the owner never has to ask for it. The canonical `.agents/claude/settings.json`
also registers the upstream
[DietrichGebert/ponytail](https://github.com/DietrichGebert/ponytail)
marketplace and enables the optional `ponytail@ponytail` plugin (5.4.0 or
newer).

How each Ponytail skill fits Levyra (the extra `ponytail:*` commands apply when
the optional plugin is installed):

| Skill | When |
|-------|------|
| `.agents/skills/ponytail/SKILL.md` (level `full`; optional plugin equivalent: `ponytail:ponytail`) | Read it before the first code edit of every task: production code, tests, scripts, hooks, build files. It sits outside the two-skill cap. |
| `ponytail:ponytail-review` | Part of the independent final audit, next to `/code-review`, on the complete diff. |
| `ponytail:ponytail-audit`, `ponytail:ponytail-debt` | Only when the owner asks for a codebase or debt audit. |
| `ponytail:ponytail-task-to-pr` | Only when the owner types `/ponytail-task-to-pr`. It runs inside Levyra's rules: worktree from `origin/main`, draft PR with the body format in the root `AGENTS.md` owner rules, fast quality gate before each push, and the owner's no-subagent rule unless the owner allows review agents for that run. |
| `ponytail:ponytail-gain`, `ponytail:ponytail-help` | On request. |

Because the core skill ships in `.agents/skills/ponytail/SKILL.md`, installing
the plugin is optional. To add the plugin for its extra commands, run these
commands separately and start a new session:

```text
/plugin marketplace add DietrichGebert/ponytail
/plugin install ponytail@ponytail
```

Update an existing install with `claude plugin marketplace update ponytail`
followed by `claude plugin update ponytail@ponytail --scope <scope>` once for
each scope that `claude plugin list` shows for Ponytail. The new version
loads in the next session.

The plugin uses Node.js for its lifecycle hooks; if Node.js is unavailable or
the plugin fails to load, read `.agents/skills/ponytail/SKILL.md` instead.
Project settings declare the plugin but do not prove it is installed on a given
machine.

Levyra's root/scoped `AGENTS.md`, product invariants, validation gates, and
owner-controlled publication take precedence over Ponytail advice. Its
`shortcut:` code comment conflicts with the no-comment rule, so the limit goes
in the PR text instead. Update the vendored copy from upstream instead of editing
its rules, and never use shorter code as a
reason to skip validation, error handling, security, accessibility, or tests.

## Personal local overrides

Generated `.claude/` is ignored by Git. The synchronizer owns only files listed
in its runtime manifest and preserves unrelated machine-specific local files.

## Maintenance

- keep root `CLAUDE.md` tiny and importing `@AGENTS.md`;
- keep `AGENTS.md` concise enough for reliable startup adherence;
- edit Claude runtime sources under `.agents/claude/`;
- edit Levyra skills only under `.agents/skills/`;
- never commit generated `.claude/`, `.codex/`, or
  `.agents/claude/skills/` trees;
- keep `scripts/sync_agent_runtime.py` idempotent and non-destructive;
- keep prompt-hook fallback behavior and validators in sync with discovery;
- run the AI quality gate after structural agent changes.
