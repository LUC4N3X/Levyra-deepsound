---
name: unslop
description: "Cut AI tells from writing and keep the small irregularities a person leaves. Use for PR titles and bodies, commit messages, release notes, issue and bot-review replies, and any text for the owner or for publication."
license: MIT
---

# Unslop

Edit text to remove AI patterns. Scan for the patterns below, then rewrite. Preserve meaning and match the intended tone. Make one pass over drafted text, then stop.

Rule numbers are stable ids that other skills cite. A removed rule leaves a gap.

3. No trailing "-ing" phrases that add no fact ("highlighting...", "ensuring...").
5. No vague attributions ("experts believe"). Name the source or delete.
7. No AI vocabulary: additionally, crucial, delve, enhance, foster, landscape, pivotal, showcase, testament, underscore, vibrant.
8. Say "is" or "has", not "serves as", "stands as", "boasts", "features".
9. No "not just X, but Y". State the point.
10. Don't force ideas into threes.
11. One name per thing. Repeat it.
12. No "from X to Y" unless X and Y sit on a real scale.
13. No em dashes, en dashes, or hyphens used as dashes, and no parentheses in their place. Use a period or a comma.
14. A colon goes before a list or an example, never mid-sentence as a connector.
15. Don't bold every proper noun or acronym.
16. No bold label and colon that restates its line ("**Performance:** Performance improved..."). A bold lead-in that ends in a period and adds new detail is fine.
17. Sentence case headings.
18. No decorative emojis.
19. Straight quotes.
20. No chatbot phrases ("I hope this helps!", "Let me know if...").
22. No praise or agreement openers. Respond directly.
23. Cut filler. "In order to" becomes "to". Delete "it is important to note that".
24. One hedge at most: "may".
25. No generic conclusions. State specific plans or facts.
26. No abstract metaphor nouns: substrate, wedge, vector, nexus, primitive, harness, surface, scaffolding, paradigm, ratchet, north star, flywheel. Use the concrete word.
27. Say what it does, not how it feels. Name the mechanism or the number. Cut a sentence that could appear unchanged in another project's docs.
28. One idea per sentence. Split a sentence the reader has to reread.
29. Active voice. Name the actor unless it is unknown or doesn't matter.
30. Cut adverbs or use a stronger verb. Give the number.
31. Use the plain word: "use", not "utilize" or "leverage".
32. No metaphor, aphorism, personified code, or figurative verb where a literal phrase exists.
33. Write whole sentences with their articles and verbs. Spell out arrows and abbreviations.

## Levyra

Keep every fact, number, path, version, check result, checkbox, limitation and risk. Never turn `UNRUN`, `BLOCKED` or `FAIL` into a stronger claim. Keep templates, headings, code blocks and identifiers as they are. Read `references/anti-ai-patterns.md` for the L rules, the Italian rules and the final scan.

## Human imperfection

Text where every sentence has the same shape reads as generated. Leave the irregularities a careful engineer leaves.

- Mix sentence lengths. A four-word sentence after a long one is fine.
- Use contractions in English. Start a sentence with "And", "But" or "So" when that's how you'd say it.
- Bullets don't need matching shapes. Two bullets can be enough.
- Write in first person about work you did: "I couldn't reproduce it on 3.2.11."
- Say plainly what you didn't check or don't know yet.
- Keep the writer's own plain wording, even when it isn't elegant.
- Stop when the information stops. A one-line last paragraph is fine.
- Short replies stay short: one or two sentences, no headings, no bullets.
- Never plant typos or grammar mistakes, and never touch facts, numbers or identifiers for effect. The imperfection lives in rhythm and voice.

Upstream: pstack `unslop` by Lauren Tan (MIT). Levyra adds the sections above and the reference file.
