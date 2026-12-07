---
name: levyra-humanizer
description: Apply a compact final prose pass to Levyra pull request descriptions, release notes, and owner-facing writing so it reads as plain human writing without changing facts, evidence, structure, or validation state.
license: MIT
metadata:
  version: "2.12.0-levyra-compact"
  upstream: "blader/humanizer@e2e92e7b4b8229253ed5c8e81dc65463fdeddda5"
---

# Levyra humanizer

## Goal

Make finished prose read as if a careful engineer wrote it, while preserving
every factual claim. This is a final writing pass, not a research, review, or
reasoning stage. Do not reopen the codebase or load extra evidence merely to
humanize text.

## Non-negotiable claim parity

- Keep every fact, number, date, path, version, test result, checkbox, citation, limitation, and risk state unchanged unless the source itself requires correction.
- Never turn `UNRUN`, `BLOCKED`, `FAIL`, uncertainty, or missing evidence into a stronger claim.
- Preserve required templates, headings, Markdown structure, code blocks, YAML, links, and release-note schema.
- Do not invent context, praise, motives, benefits, sources, or validation.

## Anti-AI pass

Read `references/anti-ai-patterns.md` and apply every rule in it to the drafted
text. It covers content, words, sentences, format, conversation residue, and
Italian. The rules that catch the most:

- name the mechanism, behavior, or number; cut a sentence that could sit unchanged in another project's text;
- one idea per sentence, in active voice, written as whole sentences with articles and verbs;
- plain words over sales, AI, and metaphor vocabulary, and measured numbers over adverbs;
- claim strength equal to the evidence, with no meta narration, recap, or chatbot residue;
- no em or en dashes, curly quotes, decorative emoji, exclamation marks, bold label-and-colon lines, or mid-sentence colons.

Match the writer's tone and vocabulary when a real sample exists. Keep technical
language technical and never simplify a term when precision would be lost. Code
blocks, quoted strings, identifiers, and required template text are exempt.

## Embedded PR/release mode

For PR descriptions, release notes, commit-adjacent prose, and other embedded
uses:

1. work only from the already-drafted text and its verified evidence;
2. make one concise rewrite pass;
3. preserve all required Levyra template sections and unperformed checkboxes;
4. return only the final text unless the caller explicitly needs a change summary.

The final prose pass should cost much less than the engineering work it
describes.

## Final check

Run the reference's final scan, then verify the same claims, the same validation
truth, the same required structure, no invented facts, and no lost limitation.

## Provenance

This compact Levyra adaptation keeps the useful principles of the MIT-licensed
`blader/humanizer` method. The pattern catalog uses Levyra's own wording; rule
ids 3 to 33 match pstack `unslop` so both skills cite the same rule.
