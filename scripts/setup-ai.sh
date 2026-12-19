#!/usr/bin/env bash
set -euo pipefail

DRY_RUN=0
INSTALL_RTK=0
GRAPHIFY_VERSION="0.9.125"
GRAPHIFY_PACKAGE="graphifyy==$GRAPHIFY_VERSION"
INSTALL_PLUGINS=0
INSTALL_CLAUDE_MEM=0
ENABLE_HEADROOM=0
DISABLE_HEADROOM=0
SKIP_HOOKS=0
SKIP_MATT_SKILLS=0
SKIP_EXTERNAL_SKILLS=0

usage() {
  cat <<'EOF'
Usage: ./scripts/setup-ai.sh [options]

Options:
  --dry-run           Print planned actions without changing the machine
  --install-rtk       Install RTK through Cargo when it is missing
  --plugins           Install plugins listed in .agents/config/codex-plugins.txt
  --claude-mem        Explicitly install pinned claude-mem for detected supported runtimes
  --headroom          Enable optional Headroom context integration
  --disable-headroom  Disable optional Headroom context integration
  --skip-hooks        Do not initialize RTK instructions/hooks/integrations
  --skip-matt-skills  Do not install Matt Pocock engineering skills for Codex
  --skip-external-skills  Do not install Kotlin footguns / Material 3 skills for Codex or graphify
  -h, --help          Show this help
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run) DRY_RUN=1 ;;
    --install-rtk) INSTALL_RTK=1 ;;
    --plugins) INSTALL_PLUGINS=1 ;;
    --claude-mem) INSTALL_CLAUDE_MEM=1 ;;
    --headroom) ENABLE_HEADROOM=1 ;;
    --disable-headroom) DISABLE_HEADROOM=1 ;;
    --skip-hooks) SKIP_HOOKS=1 ;;
    --skip-matt-skills) SKIP_MATT_SKILLS=1 ;;
    --skip-external-skills) SKIP_EXTERNAL_SKILLS=1 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
  shift
done

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd)"
PLUGIN_MANIFEST="$REPO_ROOT/.agents/config/codex-plugins.txt"
RTK_GIT_REVISION="b34be37caf3796b69a50952a28e60e32b5daad43"
MATT_SKILL_SOURCE="mattpocock/skills"
MATT_SKILLS=(
  setup-matt-pocock-skills
  grill-with-docs
  wayfinder
  to-spec
  to-tickets
  implement
  tdd
  diagnosing-bugs
  code-review
  domain-modeling
)

has_command() {
  command -v "$1" >/dev/null 2>&1
}

is_token_killer_rtk() {
  has_command rtk && rtk gain >/dev/null 2>&1
}

run_step() {
  local label="$1"
  shift
  if [[ "$DRY_RUN" -eq 1 ]]; then
    printf '[dry-run] %s:' "$label"
    printf ' %q' "$@"
    printf '\n'
    return 0
  fi
  echo "[run] $label"
  "$@"
}

echo "Levyra AI efficiency setup"
echo "Repository: $REPO_ROOT"

if [[ "$INSTALL_CLAUDE_MEM" -eq 1 ]]; then
  claude_mem_args=()
  if [[ "$DRY_RUN" -eq 1 ]]; then
    claude_mem_args+=(--dry-run)
  fi
  if ! "$SCRIPT_DIR/setup-claude-mem.sh" "${claude_mem_args[@]}"; then
    echo "[warn] claude-mem setup did not complete; continuing Levyra AI setup without persistent memory." >&2
  fi
fi

if ! is_token_killer_rtk; then
  if [[ "$INSTALL_RTK" -ne 1 ]]; then
    echo "[warn] The official RTK Token Killer is missing. Re-run with --install-rtk to install the pinned build through Cargo." >&2
  elif ! has_command cargo; then
    echo "Cargo is required for --install-rtk. Install Rust/Cargo or install an official RTK binary manually." >&2
    exit 1
  else
    run_step "Install RTK from rtk-ai/rtk" cargo install --git https://github.com/rtk-ai/rtk --rev "$RTK_GIT_REVISION" --force
  fi
fi

if is_token_killer_rtk; then
  run_step "Verify RTK" rtk --version
  run_step "Verify RTK Token Killer commands" rtk gain

  if [[ "$SKIP_HOOKS" -ne 1 ]]; then
    if has_command codex; then
      run_step "Install global RTK instructions for Codex" rtk init -g --codex
    else
      echo "[skip] Codex command not detected"
    fi

    if has_command claude; then
      run_step "Configure the global RTK hook for Claude Code" rtk init -g
    else
      echo "[skip] Claude Code command not detected"
    fi

    if has_command opencode; then
      run_step "Configure the global RTK integration for OpenCode" rtk init -g --opencode
    else
      echo "[skip] OpenCode command not detected"
    fi

    if [[ "$DRY_RUN" -eq 1 ]]; then
      echo "[dry-run] Configure the repository-local RTK integration for Antigravity: (cd '$REPO_ROOT' && rtk init --agent antigravity)"
    else
      echo "[run] Configure the repository-local RTK integration for Antigravity"
      (cd "$REPO_ROOT" && rtk init --agent antigravity)
    fi
  fi

  run_step "Show the active RTK configuration" rtk init --show
fi

if [[ "$SKIP_MATT_SKILLS" -ne 1 ]]; then
  if ! has_command codex; then
    echo "[skip] Codex command not detected; Matt Pocock Codex skills were not installed"
  elif ! has_command npx; then
    echo "[warn] Codex is installed but npx is unavailable. Matt Pocock skills bootstrap is blocked; install Node.js/npm or re-run with --skip-matt-skills." >&2
  else
    matt_args=(skills@latest add "$MATT_SKILL_SOURCE" -g -a codex -y)
    for skill in "${MATT_SKILLS[@]}"; do
      matt_args+=(-s "$skill")
    done
    run_step "Install focused Matt Pocock engineering skills for Codex" npx "${matt_args[@]}"
  fi
fi

if [[ "$SKIP_EXTERNAL_SKILLS" -ne 1 ]]; then
  if ! has_command codex; then
    echo "[skip] Codex command not detected; upstream Kotlin/Material skills were not installed"
  elif ! has_command npx; then
    echo "[warn] Codex is installed but npx is unavailable; upstream Kotlin/Material skills were not installed." >&2
  else
    run_step "Install Kotlin footguns skills for Codex" npx skills@latest add maxrave-dev/kotlin-footguns -g -a codex -y
    run_step "Install Material 3 skill for Codex" npx skills@latest add hamen/material-3-skill -g -a codex -y -s material-3
  fi
fi

if [[ "$INSTALL_PLUGINS" -eq 1 ]]; then
  if [[ ! -f "$PLUGIN_MANIFEST" ]]; then
    echo "Plugin manifest not found: $PLUGIN_MANIFEST" >&2
    exit 1
  fi
  if ! has_command codex; then
    echo "Codex is required when using --plugins." >&2
    exit 1
  fi

  while IFS= read -r line || [[ -n "$line" ]]; do
    plugin="${line#"${line%%[![:space:]]*}"}"
    plugin="${plugin%"${plugin##*[![:space:]]}"}"
    [[ -z "$plugin" || "$plugin" == \#* ]] && continue
    run_step "Install Codex plugin $plugin" codex plugin add "$plugin"
  done < "$PLUGIN_MANIFEST"
fi

PYTHON_COMMAND=""
if has_command python3; then
  PYTHON_COMMAND="python3"
elif has_command python; then
  PYTHON_COMMAND="python"
elif has_command py; then
  PYTHON_COMMAND="py"
fi

if [[ -z "$PYTHON_COMMAND" ]]; then
  echo "[blocked] Python is required to materialize and verify Levyra agent runtime configuration." >&2
  exit 1
fi

if [[ "$SKIP_EXTERNAL_SKILLS" -ne 1 ]] && has_command claude; then
  if [[ "$DRY_RUN" -ne 1 ]] && (cd "$REPO_ROOT" && "$PYTHON_COMMAND" scripts/pstack_auto_route.py --check-installed >/dev/null 2>&1); then
    echo "[skip] Official pstack plugin is already installed for Claude Code"
  elif [[ "$DRY_RUN" -eq 1 ]]; then
    echo "[dry-run] Register pstack marketplace: claude plugin marketplace add cursor/plugins"
    echo "[dry-run] Install official pstack: claude plugin install pstack@cursor-plugins --scope user"
  else
    claude plugin marketplace add cursor/plugins || echo "[warn] pstack marketplace registration unavailable; trying direct install" >&2
    if ! claude plugin install pstack@cursor-plugins --scope user; then
      echo "[warn] pstack installation unavailable; continuing with existing Levyra skills" >&2
    fi
  fi
fi

if [[ "$ENABLE_HEADROOM" -eq 1 ]]; then
  run_step "Enable optional Headroom integration" "$PYTHON_COMMAND" scripts/headroom_adapter.py enable
elif [[ "$DISABLE_HEADROOM" -eq 1 ]]; then
  run_step "Disable optional Headroom integration" "$PYTHON_COMMAND" scripts/headroom_adapter.py disable
fi

resolve_managed_graphify() {
  local uv_tools_dir=""
  local -a resolver_args=("--version" "$GRAPHIFY_VERSION" "--format" "trust")
  if has_command uv; then
    uv_tools_dir="$(uv tool dir 2>/dev/null | tr -d '\015' | head -n 1 || true)"
    if [[ -n "$uv_tools_dir" ]]; then
      resolver_args+=("--uv-tools-dir" "$uv_tools_dir")
    fi
  fi
  "$PYTHON_COMMAND" "$REPO_ROOT/scripts/resolve_managed_graphify.py" "${resolver_args[@]}" 2>/dev/null || true
}

write_graphify_trust() {
  local trust_entry="$1"
  local hash_value="${trust_entry%%  *}"
  local resolved_path="${trust_entry#*  }"
  local trust_dir trust_path
  [[ "$hash_value" != "$trust_entry" && "$hash_value" =~ ^[0-9a-f]{64}$ && -n "$resolved_path" ]] || return 1
  trust_dir="${XDG_CONFIG_HOME:-$HOME/.config}/levyra"
  trust_path="$trust_dir/graphify.trusted"
  if [[ -L "$trust_dir" || -L "$trust_path" ]]; then
    echo "[warn] Refusing symlinked graphify trust path: $trust_path. Remove the symlink and re-run setup." >&2
    return 1
  fi
  mkdir -p "$trust_dir" || return 1
  if [[ -L "$trust_dir" || -L "$trust_path" ]]; then
    echo "[warn] Refusing symlinked graphify trust path: $trust_path. Remove the symlink and re-run setup." >&2
    return 1
  fi
  printf '%s\n' "$trust_entry" > "$trust_path" || return 1
  echo "[ok] Trusted graphify executable: $resolved_path (sha256: $hash_value)"
}

if [[ "$SKIP_EXTERNAL_SKILLS" -ne 1 ]]; then
  trust_entry="$(resolve_managed_graphify)"
  managed_graphify=""
  if [[ "$trust_entry" =~ ^[0-9a-f]{64}\ \ (.+)$ ]]; then
    managed_graphify="${BASH_REMATCH[1]}"
  fi
  if [[ -n "$managed_graphify" ]]; then
    echo "[skip] graphify $GRAPHIFY_VERSION is already installed at $managed_graphify"
  elif has_command uv; then
    run_step "Install the graphify code map" uv tool install --force "$GRAPHIFY_PACKAGE" || echo "[warn] graphify install failed; agents fall back to native search" >&2
  else
    run_step "Install the graphify code map" "$PYTHON_COMMAND" -m pip install --user --upgrade --force-reinstall "$GRAPHIFY_PACKAGE" || echo "[warn] graphify install failed; agents fall back to native search" >&2
  fi
  if [[ "$DRY_RUN" -eq 0 && -z "$managed_graphify" ]]; then
    trust_entry="$(resolve_managed_graphify)"
    if [[ "$trust_entry" =~ ^[0-9a-f]{64}\ \ (.+)$ ]]; then
      managed_graphify="${BASH_REMATCH[1]}"
    fi
  fi
  if [[ -n "$managed_graphify" ]]; then
    can_index=1
    if [[ "$DRY_RUN" -eq 0 ]]; then
      if ! write_graphify_trust "$trust_entry"; then
        echo "[warn] graphify trust record was not written; git hooks and indexing skipped." >&2
        can_index=0
      fi
    fi
    if [[ "$can_index" -eq 1 ]]; then
      (cd "$REPO_ROOT" && run_step "Install graphify git hooks" "$managed_graphify" hook install) || echo "[warn] graphify git hooks were not installed" >&2
      (cd "$REPO_ROOT" && GRAPHIFY_BACKEND=none run_step "Build the graphify code map" "$managed_graphify" update .) || echo "[warn] graphify could not build the code map" >&2
    fi
  elif [[ "$DRY_RUN" -eq 1 ]]; then
    (cd "$REPO_ROOT" && run_step "Install graphify git hooks" graphify hook install) || echo "[warn] graphify git hooks were not installed" >&2
    (cd "$REPO_ROOT" && GRAPHIFY_BACKEND=none run_step "Build the graphify code map" graphify update .) || echo "[warn] graphify could not build the code map" >&2
  else
    echo "[warn] graphify executable could not be verified against package metadata; automatic indexing skipped." >&2
  fi
fi

run_step "Verify Levyra Context Optimizer" "$PYTHON_COMMAND" scripts/levyra_context_optimizer.py stats

if [[ "$DRY_RUN" -eq 1 ]]; then
  echo "[dry-run] Refresh Claude Code and Codex native runtime projections: (cd '$REPO_ROOT' && $PYTHON_COMMAND scripts/sync_agent_runtime.py --runtime all --quiet)"
else
  echo "[run] Refresh Claude Code and Codex native runtime projections from .agents"
  (cd "$REPO_ROOT" && "$PYTHON_COMMAND" scripts/sync_agent_runtime.py --runtime all --quiet)
fi

for validation_script in \
  scripts/validate_agent_config.py \
  scripts/validate_ai_efficiency.py \
  scripts/validate_matt_skills.py \
  scripts/validate_upstream_android_skills.py \
  scripts/validate_claude_mem.py
do
  if [[ "$DRY_RUN" -eq 1 ]]; then
    echo "[dry-run] Validate with $validation_script: (cd '$REPO_ROOT' && $PYTHON_COMMAND $validation_script)"
  else
    echo "[run] Validate with $validation_script"
    (cd "$REPO_ROOT" && "$PYTHON_COMMAND" "$validation_script")
  fi
done

echo
echo "Setup complete."
echo "The tracked source of truth is .agents/. Native .claude/ and .codex/ directories are generated locally, ignored by Git, and refreshed from .agents."
echo "Restart each detected coding agent or start a new conversation so newly projected settings, hooks, rules, and skills are loaded."
echo "Claude Code discovers Levyra skills from the generated .claude/skills projection of canonical .agents/skills."
echo "Codex discovers canonical .agents/skills directly; its generated .codex projection supplies project config and hooks."
echo "Use --claude-mem once when you explicitly want the pinned claude-mem integration for detected Claude Code, Codex CLI, and Antigravity runtimes."
echo "ChatGPT uses claude-mem only when a compatible MCP app is connected; see docs/ai/CLAUDE_MEM.md."
echo "Antigravity and ChatGPT use the repository-native levyra-real-engineering adapter; see docs/ai/MATT_POCOCK_SKILLS.md."
echo 'Use `rtk gain` and `rtk discover --all --since 7` to measure real command-output savings.'
