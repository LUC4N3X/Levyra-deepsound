---
name: levyra-code-map
description: "Orient in the Levyra codebase with the graphify code map before broad searches. It finds owners, callers, and dependency paths in far fewer tokens than Grep or Read sweeps. Use it at the start of any task that has to locate code, trace callers, or understand a module."
---

# Levyra code map

graphify turns the repository into an AST graph at `graphify-out/graph.json`. It reads code only and calls no model (`GRAPHIFY_BACKEND=none`). Query the graph first, then read only the files and lines it names.

## Commands

- `graphify query "<question>"` returns the files and relations that answer a question.
- `graphify explain "<Symbol>"` lists the file a symbol lives in, its callers, and its callees.
- `graphify path "A" "B"` gives the shortest dependency path between two symbols.
- `graphify section "docs/file.md#Heading"` prints one Markdown section without reading the whole file.
- Exit code 3 means the name is ambiguous. Ask again with a more specific name.

## Keeping it fresh

- `scripts/setup-ai.sh` installs the pinned `graphifyy` package and the git hooks that rebuild the graph after commit, checkout, merge, and rewrite. It also builds the first graph.
- The Claude session-start hook builds the graph in the background when a checkout has none.
- After `git pull` or large uncommitted edits, run `GRAPHIFY_BACKEND=none graphify update .`.

## Limits

- The graph shows structure, not behavior. Confirm what you need in the source before you edit.
- Use Grep for exact text inside the files the graph named, not across the whole tree.
- If graphify is missing or fails, use bounded native search and say so once.
- Never commit `graphify-out/`.
