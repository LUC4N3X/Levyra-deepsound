# Anti-AI writing patterns

Apply every rule to the drafted text, then run the final scan. Numbers are stable ids, so a removed rule leaves a gap. `L` rules are Levyra additions. No rule overrides claim parity, a required template, a code block, a quoted string, an identifier, or a technical term.

## Content

3. Cut a trailing "-ing" clause that adds commentary instead of a fact ("..., highlighting the need for", "..., ensuring stability"). Keep it only when it states something checkable.
5. "Experts say", "it is widely known", and "users report" need a named source. Otherwise cut them.
25. Replace an ending that predicts, praises, or sums up ("this lays the groundwork", "the future looks bright") with the next concrete step, or end without it.
27. Every sentence names a mechanism, a behavior, or a number. A sentence that could appear unchanged in another project's text says nothing about this one, so cut it.
L1. Claim strength matches the evidence. "Fixes", "no regressions", "fully", "every case", and "seamless" need the check that proves them. Without it, state what was checked.
L2. No meta narration ("This PR introduces", "Below you will find", "In this section", "Here is a summary"). Start with the change itself.
L3. No closing recap that repeats the body ("In summary", "Overall", "In short").

## Words

7. Replace sales and AI vocabulary with a plain word, or delete it: additionally, crucial, delve, enduring, enhance, foster, garner, interplay, intricate, landscape, pivotal, showcase, tapestry, testament, underscore, vibrant, robust, seamless, comprehensive, streamline, empower, unlock, elevate, holistic, meticulous, cutting-edge, game-changer.
8. "Serves as", "stands as", "acts as", "boasts", and "features" become "is" or "has".
11. Give each thing one name and repeat it. Do not rotate synonyms for variety.
26. Replace abstract metaphor nouns with the concrete word: substrate (base), vector (way), surface (the set of calls), harness, scaffolding, primitive, nexus, locus, vantage, bedrock, paradigm, modality, ratchet, wedge, north star, flywheel, endgame, gold-plating.
30. Delete an adverb that props up a weak verb. "Significantly faster" becomes the measured number, and "quickly" becomes the time.
31. Use the plain word: use, help, many, if, start, show, need. Not utilize, leverage, facilitate, numerous, in the event that, commence, demonstrate, necessitate.
32. Write the literal phrase. No aphorisms, personified code ("the queue knows"), figurative verbs ("rides along", "sits on top of"), or flourishes.

## Sentences

9. State the point directly instead of "not just X, but Y", "it's not X, it's Y", or a "X? Y." reveal.
10. Use the natural number of items, not a reflexive three.
12. Write "from X to Y" only when X and Y sit on a real scale.
23. Cut filler. "In order to" becomes "to", "due to the fact that" becomes "because", and "it is important to note that" and "it's worth noting" disappear.
24. Use at most one hedge per claim. "Could potentially perhaps" becomes "may".
28. Put one idea in each sentence. Split any sentence the reader has to parse twice.
29. Use active voice and name the actor, unless the actor is unknown or does not matter.
33. Write whole sentences with their articles and verbs. Spell out arrows, symbols, and private abbreviations.
L4. No rhetorical questions as transitions ("The result?", "Why does this matter?").
L5. Let sentence and paragraph length follow the content. Identical bullet shapes and symmetrical paragraphs are a tell.
L6. No exclamation marks in technical text.

## Format

13. No em dashes, no en dashes, and no hyphens or parentheses standing in for them. Use a period or a comma. Write number ranges with "to".
14. A colon introduces a list or an example. It never joins two clauses in the middle of a sentence.
15. Bold only what the reader must not miss, never every name or acronym.
16. No bold label and colon that restates its own line. A bold lead-in that ends in a period and adds new detail is fine.
17. Use sentence-case headings.
18. No decorative emoji or symbols (such as check marks, sparkles, rockets, or arrows) in headings, bullets, or release notes.
19. Use straight quotes and apostrophes.
L7. Let structure follow content. No headings or bullets for three sentences, no table for two items, and no nested bullets for one idea.

## Conversation residue

20. No chatbot phrases: "I hope this helps", "let me know if", "certainly", "of course", "great catch", "found it", "not an issue".
22. No praise or agreement openers. Answer directly.
L8. No announcing hooks: "Here's the thing", "Let's dive in", "The short answer is", "Spoiler".

## Italian

Italian text follows every rule above, plus these.

L9. Replace bureaucratic Italian with the direct form: "al fine di" becomes "per", "effettuare" becomes "fare" or the specific verb, "risulta essere" becomes "è", and "in un'ottica di", "nell'ambito di", and "procedere a" give way to the verb itself.
L10. No "andare a" plus infinitive: "andiamo a modificare" becomes "modifichiamo".
L11. Replace Italian sales words with plain ones or delete them: fondamentale, cruciale, robusto, a 360 gradi, valorizzare, approfondire, senza soluzione di continuità, and "garantire" for anything not proven.
L12. Use natural Italian word order and agreement, not sentences calqued from English.
L13. No report voice: "abbiamo riscontrato un problema" becomes "c'è un problema".
L14. Keep the technical terms the team already uses in English (build, commit, crash, playback). Do not force awkward translations.

## Final scan

Before returning the text, search it for em dashes, en dashes, curly quotes, exclamation marks, emoji, the word lists in rules 7, 26, and L11, the discouraged words in rule 31 (not its recommended ones), "-ing" clauses after a comma, and openers such as "This PR", "Overall", or "In summary". Fix every hit outside code, quotes, identifiers, and required template text. Then reread the text once to confirm claim parity.
