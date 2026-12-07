# Context-efficient execution

The root "Always-on context budget" applies first. Prefer project jCodeMunch for non-trivial symbol discovery, then available LSP/AST tooling, then bounded Claude native Read/Grep/Glob/Bash when broader evidence is needed.

Invoke `levyra-context-efficiency` for noisy builds, tests, lint, logs, broad searches, dependency/Git/GitHub/CI output, or other high-volume work. Project RTK filters remain in `.rtk/filters.toml`. Use RTK only when filtered output is sufficient. Rerun the exact command raw for exact failures, stack traces, security/signing evidence, Perfetto/R8 evidence, or ambiguous results.

For Android device diagnostics, prefer bounded textual output before compression: use `rtk adb logcat -d -t 400` or `rtk adb -s <serial> logcat -d -t 400` for routine logcat inspection, and `rtk summary adb shell dumpsys <service>` for a large textual adb command without a dedicated filter. Keep tiny deterministic adb queries raw. Never route binary capture/transfer such as `adb exec-out screencap -p`, redirected screenshots, or exact device evidence through a text filter.

The RTK hook rewrites standalone commands and `&&` chains, but leaves any command that pipes into another one raw. Bound output with the command's own flags (`git log -n 20`, `git status --short`, `rtk grep`, `rtk find`) instead of `| head`. When a pipe is genuinely needed, prefix the first stage explicitly, for example `rtk git log -n 20 --stat | head -40`.

Root retry and session rules, restated for the hook-enforced runtime: never retry a materially unchanged approach more than twice; then switch to a materially different strategy or report the blocker, and cosmetic command or prompt changes do not reset the count. When old context no longer helps, suggest a fresh session at the next natural task boundary with a compact verified handoff, without abandoning an active deliverable.

Token savings never override correctness, validation, or publication controls.
