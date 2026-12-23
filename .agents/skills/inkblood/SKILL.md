---
name: inkblood
description: "Write like the person who did the work: supplied facts only, no AI tells, the human unevenness left in. Use for PR titles and bodies, commit messages, release notes, issue and bot-review replies, and any text for the owner or for publication."
license: MIT
---

# Inkblood

Get it right in the first draft, for one reader who already has the context. Read `references/anti-ai-patterns.md` for the banned patterns, the Italian rules and the final scan. Fix what fails in one pass, then stop.

## Only what you were told

Trace every clause to a supplied fact. Delete guessed benefits, feelings, audiences, dates and advice, a cause made by joining two facts, a detail sharper than the source ("the settings screen" for "the screen"), and a verdict that rounds off the notes. Leave out a slot nobody gave you the fact for, with no placeholder. Say each fact once, title included. Short is the correct result.

Keep every number, path, version, check result, checkbox, limitation and risk. Never turn `UNRUN`, `BLOCKED` or `FAIL` into a stronger claim. Templates, code, identifiers and quotes stay as they are.

## Shapes

The house format wins. Inside it:

| Text | Shape |
|---|---|
| PR first line | One whole sentence on what the product does now and where: "Alarms can now repeat weekly, under Alarm > Repeat." A fix: "Fixes the alarm ringing twice after a time zone change." |
| PR paragraph | New information only: how it behaves, its limits, what stays as it was. |
| Release note | The behavior after the change: "The alarm no longer rings twice after a time zone change." |
| Issue, bug | One thanks. The cause, with the part that failed as subject. What the reporter saw because of it. Then "Fixed in #12." or "La #12 corregge il problema.", with the release status if known. |
| Issue, not a bug | The answer and its reason, then what the reporter can do. |
| Review bot | The fix and its commit, or the evidence. The first word is content. |

A platform or version stands next to what it limits. If it covers the whole change, put it in the first line or give it its own verb ("It works on iPad and web"). A finished fix is finished: "no longer rings", not "should no longer".

## Leave the human in

- Give the room to what this reader needs. The rest gets a flat line, so sentences and bullets don't match in size.
- Join facts that belong together. Three sentences that start alike are an inventory.
- Say plainly what you didn't check or don't know.
- A clear sentence that is a little clumsy stays. Repeat the right word.
- Use contractions in English. Write "I" about work you did.
- Text a person clearly wrote stays as it is, missing comma included, unless they asked for corrections.
- Stop when the information stops.
- Two full sentences never share a comma: "Il file era aperto, per questo non si salvava" needs a period or "quindi".
- "There" and "lì" need a place named before them.
- Never plant typos or slang.

Read it aloud. Fix the sentence nobody would say.

Adapted from MIT-licensed work, credited in `LICENSE` and `REUSE.toml`.
