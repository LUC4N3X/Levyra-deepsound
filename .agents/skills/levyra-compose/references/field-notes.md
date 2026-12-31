# Levyra Compose field notes

Hard limits and traps found in Levyra Compose code.

## JVM and ART limits
- `LevyraAppKt` is at the JVM "Class too large" limit. New composables go in new
  files under `ui/`; move code out before adding.
- `LevyraUiState` is at the 255-slot constructor/register limit. Adding a field
  compiles and then fails at startup with `VerifyError`. Put new state in a
  separate `StateFlow`; `LevyraUiStateRegisterBudgetTest` guards it.
- CodeFactor flags methods above about 15 complexity; split helpers early.

## State and lists
- Many `rememberSaveable` values under one composite key restore by position and
  crash when early returns change the order. Split screens so each branch owns
  its saveables.
- Lazy keys must be unique: deduplicate by the same id the list uses as key.
- The Default skin Home renders through the classic `HomeScreen` builder in
  `LevyraApp.kt` and through `studioHomeSections`; add sections to both.
- In #1597, the release mapping showed a `RememberedCoroutineScope` in the
  Discovery hand's drag `Animatable` slot. The hand now records deltas in a
  `FloatState`. The draggable state coordinates the return animation with
  the next gesture. That change did not stop the crash: #1698 (3.2.13, also
  Android 12) found the next slot, the drag lambda, in place of the
  `FloatState`. Both reports fit a one-slot shift between the spread
  animation and the end of the sway effect, probably on a palette change. The cause
  of the extra slot is unknown: the release bytecode and the x86_64 native code
  are correct, and API 31 x86_64 did not reproduce it. The remembered drag state
  now comes first and the animations and the effect live in child composables.
  Changing the type of the state that crashes only moves this failure.
  A static slot count over the debug bytecode found no unbalanced branch in the
  app's composables, the old hand included, so the compiled groups do not explain
  the shift. The count does not follow calls made through composable lambdas.
- Shadow elevation on concave expressive shapes caused a RenderThread ANR
  (`computeConcaveShadow`); avoid shadows on those shapes.
- Use `absoluteOffset` where the offset must ignore RTL mirroring.

## Platform compatibility
- ICU on API 26-28 rejects `\p{IsLatin}`; use `Character.UnicodeScript`.
- Wallpaper-derived color and glass blur need explicit fallbacks below API 31.

## Localization
- Copy ships in every supported language (41 codes plus explicit pt-BR).
  `require(keys == supportedLocalizationCodes())` checks fail on a missing code.
- Portuguese and Brazilian Portuguese are different languages. Data-class copy
  is not adapted by `LevyraBrazilianPortuguese.adapt`; provide explicit pt-BR
  values (`.forBrazil(code)`).
- UI copy never names the provider a skin resembles.
- `PredictiveBackHandler` cancels its coroutine on `onBackCancelled`, on a new
  `onBackStarted` and on dispose. Never run the commit animation inside that
  coroutine: launch the collapse and the cancel-restore in a scope that outlives
  the gesture (`expansionScope`), or the player can freeze mid-collapse (#1400).
- In activity-compose 1.13, `setBackEnabled(false)` only cleans up an already
  finished job; it does not cancel an active one.
- One-time dialogs ("already done") must `commit` their DataStore flag before
  continuing; `edit` is async and a crash right after the tap loses it (#1397).
- `rememberSaveable` is lost when the user swipes the app away from recents.
  Multi-step flows such as onboarding persist step and input together, and clear
  them on completion and on restart (#1713).
- Category artwork maps (`exploreCategoryArtwork`) must stay distinct: two moods
  can share the same first playlist. Exclude artwork already used by another
  category when resolving, re-check inside the state update, and dedupe
  persisted snapshots on load.
- Audio-reactive visuals must detect beats on the waveform peak with an instant
  attack and a ~170 ms release (fast/slow peak flux), not on the compressed
  mean level: the old Reactive Aura swelled 0.5% on the default preset and
  users read it as static. A beat should move scale by roughly 8-20% and add a
  bloom behind the artwork; a steady level must not fire beats.
- A lazy row fed by two concatenated catalog lists (`homeAlbums +
  exploreNewReleases`) must dedupe with the same expression as its `key`: one
  album present in both lists crashed Settings with "Key ... was already used"
  (#1493, #1494).
- App text lives in Android XML under `l10n/` and ships as build-time packs
  (`gradle/levyra-l10n.gradle.kts`), with Crowdin as the only translation
  source. When migrating a Kotlin table, dump every accessor for all 47
  languages before and after and require zero missing or different values:
  runtime adaptations (Brazilian Portuguese rewrites, lambda templates, enum
  keyed copies) are invisible in the source tables. XML trims leading and
  trailing spaces like aapt, so a suffix such as ` : 5 titres` needs
  `\u0020`. A locale file that lacks a `<plurals>` block must not receive an
  English copy: the English categories would shadow the fallback rule.
- Launcher icons switch through `activity-alias` entries (#1550). Never rename
  or remove the default `.diagnostics.LevyraLauncherActivity` alias: launchers
  and pinned shortcuts resolve it. Alternate aliases stay
  `android:enabled="false"` in the manifest and are toggled at runtime with
  `DONT_KILL_APP`, target first, so the app never has zero launcher entries.
  `LauncherIconReceiver` re-applies the selected alias on
  `MY_PACKAGE_REPLACED` to repair a half-applied switch. `adb shell pm
  enable/default-state` cannot change another app's component state
  (SecurityException), so restore a test device through the Icon Studio
  screen. Regenerate the adaptive and desktop icon assets with
  `scripts/generate_launcher_icons.py`, never by hand. Everything that shows
  the brand follows the chosen icon through `LauncherIconSwitcher.selection`:
  draw the in-app logo with `rememberLevyraLogoPainter` or
  `Modifier.levyraLogoTint` (never `painterResource(R.drawable.levyra_logo)`),
  and the system splash uses `setSplashScreenTheme`, which Android stores per
  package for the next cold start. Tinted logos pick the glyph or background
  colors by surface brightness, so Porcelain stays visible on dark surfaces.

- Settings section labels: `SettingsSectionLabel` lowercases its text in the
  current locale, so acronyms such as "AI", "KI" or "IA" turn into "Ai". Pass
  `preserveCase = true` for a label whose translations keep an acronym, and
  check the rendered label on the emulator, not only the string resource.

- Focus rings and TV mode (#1013). `clickable` creates its indication node the
  first time focus arrives. If that node is a `FocusEventModifierNode`, the
  late attach leaves the focus system invalidated and Compose drops every
  following key event ("Dispatching key event while focus system is
  invalidated"). A ring used as an `Indication` must collect
  `FocusInteraction` from its `InteractionSource`; only a ring placed as a
  normal modifier may observe focus events. Use `LevyraFocusIndication`
  instead of `indication = null` on anything clickable, `levyraPointerOnly()`
  on scrims, and `levyraSliderFocus()` on sliders.
- New full-screen overlays use `LevyraOverlayVisibility` or
  `Modifier.levyraTvOverlay()`, otherwise the TV remote keeps moving focus on
  the screen underneath. Remote navigation can be checked without an emulator
  on the desktop JVM with `ImageComposeScene` and `sendKeyEvent`.
- TV focus layers sort by `zIndex`, not by opening order: pass an overlay's
  z through `levyraTvOverlay(zIndex = ...)` or `LevyraOverlayVisibility(zIndex
  = ...)` instead of a separate `Modifier.zIndex`, or a screen opened later
  underneath steals the remote.
- With the inset focus ring, M3 `Surface`, `Button` and toggles build their
  ripple from the component shape. A focused control whose shape changes gets
  a new indication node that never sees the earlier focus event, so the ring
  disappears. The TV layer re-announces focus shortly after OK/Enter; a shape
  driven by async state still needs a fixed shape on TV.
- On TV a fixed footer under a lazy list is unreachable with the D-pad until
  the list ends. Put the actions beside the content (onboarding side actions)
  so RIGHT reaches them from any row.
- Compose text fields hand D-pad keys to focus search only for non-virtual
  DPAD devices. `adb shell input` events are virtual, so a text field looks
  like a focus trap on the emulator; a real remote moves on.
- Entering a nested focus target also runs `onEnter` of every inactive ancestor.
  A TV overlay composed inside another one must therefore admit focus while it
  is an ancestor of the top layer (`LevyraTvFocusStack.admits`), and the nested
  layer cancels `onExit` so the remote cannot step back to the hidden parent.
- A remote-adjustable value must survive its own callback. If `onValue` rounds
  to whole seconds or tenths, pass that rounding as the minimum key step, or
  slow presses round back to the old value and the control looks stuck.
- An indication node created on a focused control first receives `Unfocus`, so
  its focus counter must not drop below zero. Compose Multiplatform desktop
  keeps the same counter in `InputModeFilterInteractionSource` and drops every
  later `Focus`: on desktop never swap the indication of a focused control.
- A rectangular ring is cut away by a scalloped or cookie clip. Draw the
  outline of the clip shape itself (`LevyraShapedFocusIndication`).
- The app-wide animation speed is a `MotionDurationScale` in the window
  recomposer (`setContent(parent = createLifecycleAwareWindowRecomposer(...))`).
  Passing one replaces the Compose tracker of the system animator scale, so
  `LevyraMotionScale` observes `ANIMATOR_DURATION_SCALE` itself. Dialogs and
  sheets inherit it through the parent composition.
- A small rounded track with a dot at one end reads as a switch, even when it
  is only a decorative preview. On the phone the motion preview, parked at the
  start after its replay, looked like an Off toggle that could not be turned on.
  Keep non-interactive previews out of the trailing slot of a settings row.

## Folder navigation (PR #1679, 2026-12)

- A detail screen that swaps its target in place keeps the old list scroll.
  Wrap the list in `SaveableStateProvider` with one key per target, and remove
  the child state on back. Subfolders then open at the top and the parent
  returns to its previous position.
- Emit the tracks of an expanded folder as single lazy items. One item that
  holds all of them composes the whole folder at once.

## Back gesture and popups (issue #1692, 2026-12)

- A popup or dialog that closes during a back swipe removes its input while the
  system keeps sending progress frames. `navigationevent` before 1.2.0 throws
  "This input is not added to any dispatcher" there. Stable Activity and
  Compose still resolve 1.1.0, so keep the version constraint in
  `app/build.gradle.kts` until they request 1.2.0 themselves.
- Skins with their own lyric screen (Atelier, Qobuz style, Spotify style) do not inherit `KaraokeLyricLine`: any lyric feature (translation, romanization) must be wired into each of them, and Qobuz style has no options sheet, so its toggles sit on its own screen (issue #1700).
- Re-saving a lyric version without network must start from the stored row for the same candidate: the version list holds the untranslated result, and saving it again erases the translation (issue #1700).
- Blur a static cover with `ui/artwork/BlurredArtwork` (desktop: `ui/components/BlurredArtwork`), not `Modifier.blur`: the copy is blurred once on Coil's worker at no more than 256 px and kept in the memory cache, while `Modifier.blur` filters the layer again on every frame and does nothing below API 31. Keep `Modifier.blur` for content that changes each frame (mesh canvases, scroll-driven radius, glass, lyric lines). When the old chain was `.blur(r).graphicsLayer { scale = s }`, pass `r / s`, because `BlurredArtwork` sits inside the caller's layer.
- Box means on premultiplied pixels must round, not truncate: truncating over six passes made the half-transparent edge of an unbounded blur up to 10/255 darker (`ArtworkBlurTest`).
- A blurred copy made at a fraction of the area must shrink the source by area average and clamp the edges at source resolution. Bilinear shrinking and clamping on the small copy missed the platform Gaussian by up to 38/255; the fixed path stays within 8/255 in 9:16, 1:1, 16:9 and 15:4 areas (`BlurredArtworkTest` compares against Skia).
- A Coil request can come from the memory cache on the first frame only with a fixed size and `interceptorCoroutineContext(EmptyCoroutineContext)`: a `ConstraintsSizeResolver` waits for measure, and the app loader's `interceptorCoroutineContext(Dispatchers.Default)` moves the whole interceptor chain, memory lookup included, off the composing frame (checked in the Coil 3.7 bytecode, `RealImageLoader.execute` and `EngineInterceptor.intercept`). Fetch, decode and transformations still run on their own dispatchers, so this is safe only while every app interceptor does string work before `proceed()`; `BlurredArtwork` sets it on its requests.
- `BlurredArtwork` falls back to the old `AsyncImage` + `Modifier.blur` below API 31 and wherever `bitmapTransformationsAllowed` is false (app/AGENTS.md memory gate). Below API 31 that modifier only clips: in Compose UI 1.13.1 `Modifier.blur` is a `graphicsLayer` that sets `renderEffect`, `shape` and `clip`, and `BlurEffect` builds a platform effect only from SDK 31. So those devices keep their old look, and callers keep the decode size they had for that path (player mist: 96 px, 512 px below API 31).
- Inside a lazy item or pager page, pass `area` to `BlurredArtwork` instead of letting it open a `BoxWithConstraints` per item: use the fixed card size (Mono video rail), the design size (deck previews), or the cell computed once at the grid root with `GridCells.calculateCrossAxisCellSizes` (`qobuzGridCellWidth`). A single non-repeated surface such as the Home spotlight keeps the internal `BoxWithConstraints`: it composes during the same measure pass, while a size saved from `onSizeChanged` starts at zero and costs the first frame.

## Fast scrollbar (issue #1715, 2026-12)

- An overlay with `pointerInput` hides the rows below it from touch, even for taps it ignores. `LevyraExpressiveScrollbar` took touches along its full height and swallowed the row menu for 1.4 s after each scroll. Only the thumb takes touches now (`LevyraFastScrollbarTouchTest`).
- A drag to the bottom must target the last item: the estimate from row sizes ignores the bottom `contentPadding` and stopped short of the end.
- Estimate visible rows from the median item size. A tall hero in the average makes a short playlist look long, so the bar shows near the top and then disappears.
- Late rows above the first item (#1736): a lazy list keeps its first visible
  key in place, so search suggestions that arrived after the results were
  inserted off screen, under the search bar. Keep a row that can appear late
  as an always present item (a 1 dp spacer while empty), and call
  `requestScrollToItem(0)` when the user edits the query. Android Default skin
  in tablet landscape: 2 of 8 searches hid the row before, 0 of 8 after.
  Mono and Atelier got the same stable top item, not run on a device.

## Full-screen overlays and touches (issue #1725, 2026-12)

- An overlay that must stop touches from reaching the screen behind it uses
  `blockTouchesBehind()` from `OverlayTouches.kt`, an empty `pointerInput`.
  Being hit is enough, so it must never consume events. The `Final` pass runs
  from parent to child: a parent that consumes there makes `clickable` cancel
  the press on the first `MOVE`, and lists drop drags that have not passed the
  touch slop. A finger almost always produces a `MOVE`, `adb shell input tap`
  does not, so test with `input swipe x y x+3 y+3 80`.

## Playlist picker (issue #1743, 2026-12)

- `PlaylistDao.allPlaylists` sorts by `updatedAt DESC` and every add touches the
  playlist, so a list that stays open while songs are added would move the row
  just tapped to the top. `AddTracksToPlaylistDialog` keeps the order it had
  when it opened through `orderedLike`, with playlists created meanwhile first.
- The picker is a sheet in its own file, `ui/library/AddTracksToPlaylistDialog.kt`.
  Skins get their look from `HomeStudioSkinTokens.current()`, so a new skin needs
  no code there. The desktop dialog is `ui/screens/AddToPlaylistDialog.kt`.
- A button pinned under a sheet list keeps its height when the keyboard opens. On
  a phone in landscape it took all the room left and the list, with the focused
  field inside, shrank to nothing. The picker hides the button while
  `WindowInsets.isImeVisible`.
- Every add reloads all playlists. `loadPlaylists` cancels the reload before it,
  or a slow old one publishes last and the row loses its check. Mockito leaves the
  continuation out of `arguments` for suspend functions, so a double that has to
  suspend reads it from `rawArguments` (`PlaylistReloadOrderTest`).
- A playlist hidden from Home is stored by `PlaylistHit.catalogId`, never by title
  or by browse id, because the same list arrives as `VL…` from one feed and as `PL…`
  from another. Every new Home rail has to filter with `withoutHiddenPlaylists`,
  read `LocalHiddenHomePlaylistIds`, and pass `homePlaylistLongClick(item)` to its
  card. A rail that skips the filter brings the hidden list back in that skin only.
- Editorial collections share that hidden list through `homeCollectionKey`, which drops
  the trailing position from ids such as `editorial-<hash>-<index>`, because the index
  moves on every refresh. Their cards use `CollectionQuickActions.homeCollection`.
- A frozen Home restarts from `HomeRenderSnapshot.unfiltered`. Freezing from the already
  filtered `state` lost unblocked songs until the next refresh. `toHomeRenderState`
  reuses the previous filtered list when its source is the same instance, otherwise each
  player tick rebuilds the derived content.
- A Home load that depends on the content country needs `LocalMusicRegionId` in its
  `LaunchedEffect` keys and the region in its cache key. Keyed on the language
  alone, changing the country kept the old rows until the app restarted.
  `LevyraMusicRegion.cacheScope` returns the plain language when the country is that
  language's default, so the editorial picks compare the raw region instead.
- Blocked songs reach Home through `ArtistExclusions.blockedTrackKeys`, added only to
  the Home snapshot. Put in the root state, they would make `excludesTrack` answer
  yes in the song sheet and show the artist as excluded.
  Home charts drop blocked songs but keep excluded artists, and the title count reads
  `HomeRenderSnapshot.chartTitleCount`, or a Top 50 turns into a Top 49.
  Rows with a source of their own (feed skin shelves, community previews, new and
  trending videos) do not pass through that snapshot and filter with the same
  `ArtistExclusions`.
