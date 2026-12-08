# Levyra design field notes

Owner rulings collected across skin and Default-skin work. Apply them before
calling any visual change done.

## Taste
- Professional, Material 3 Expressive, never "AI-looking" or tacky: no drifting
  blobs, glow rings, fanned or tilted card stacks, sine waves, carnival colors,
  fake skeleton UI, playful medallions or numbered step badges.
- Calm neutral surfaces, one soft accent, color from artwork. Colored section
  medallions stay. "Blue yes, but not everything blue."
- Big, flat, full-width cards beat decorated small ones. Honest empty states.
- No label may wrap or truncate in any language: use the shared single-line
  autosize tab label, adaptive section headers and slow, staggered marquee only
  when text overflows.
- Motion is delicate and single-language across rails; one shared motion per
  surface type, not per row.

## Skins
- Skin names never contain "Levyra" (except the Default skin) and no
  description says "inspired by".
- Each skin is its own design system on every surface (Home, Explore, Search,
  Library, Settings, album, artist, player, mini player, navigation). A recolored
  shared layout is rejected.
- While a skin is active, Customize Home and Player Deck styles stay locked.
- Prism: deep black, fixed raspberry/fuchsia, never artwork color, never blue.
  Torque: graphite, sharp diagonals, cover accent. Glacier is the user-facing
  name of `LevyraSkin.Mono`. Atelier: vintage-modern paper, serif, carbon with
  cover accent.
- Collection covers must not repeat the same artist across cards. Motion
  artwork must keep working in every skin player.
- Provider-style skins: do not change their players unless asked.

## Home and navigation
- Home keeps one row of chips. No browse cards and no second chip row on Home;
  decades and moods live in Search and "Show all".
- Artwork priority is Apple, then Spotify, then YouTube and others. Explicit
  badges must always be correct.
- "PLAY"/"SHUFFLE" labels, marquee loops (3 in lists, 1 in the player) and
  `contentType` on lazy lists are intentional; keep them when reviewers object.
- Settings and studio screens reuse `LevyraStudioTopBar`, grouped rows and
  `LevyraStudioTheme`.
- Default Explore headers pair the colored medallion with the uppercase
  overline; selected Explore filter chips keep the accent fill and a check.
  Default Home keeps the main look: no medallions, calm chips and plain "Show
  all". Gate Explore-only chrome on `LocalLevyraExploreSections` (desktop:
  `LocalExploreSectionHeader`), never on `levyraCalmHome`, which is true on
  both screens (owner, 2026-12-08).
- Default Explore news is one section: header, source chips, a tonal lead card
  and a grouped list. Corners match the Top 100 and city cards; there is no
  second "More stories" header.

## Updates
- An update must never change what existing users see or hear: new behavior is
  opt-in or applies only to new interactions, with a legacy-path test.
