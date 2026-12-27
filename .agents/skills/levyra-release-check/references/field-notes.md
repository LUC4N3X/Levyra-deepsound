# Levyra device and emulator field notes

Procedures that worked, and traps that cost time.

## Physical phone (wireless adb)
- Always wireless: find the phone with `adb mdns services`; IP and port change.
  If mDNS is empty but wireless debugging is on, scan ports 30000-49999 and keep
  the one that accepts `adb connect`.
- Install with `--user 0`: the test phone has a Secure Folder user.
- Git Bash: set `MSYS_NO_PATHCONV=1` for device paths; pull binaries with
  `adb exec-out`; pull `.db-wal` with `.db`.
- Before tapping, confirm `mCurrentFocus` is the Levyra package.
- Never use `input keycombination` (it typed stray characters). Clear fields with
  MOVE_END plus repeated DEL. Close the IME and confirm `mInputShown=false`
  before any swipe, or glide typing corrupts the query.
- Editing app SharedPreferences through `run-as`: force-stop the app first, or
  the running process keeps its in-memory copy and overwrites the file.
- Offline checks without losing wireless adb (Android 17):
  `cmd connectivity set-chain3-enabled true` and
  `cmd connectivity set-package-networking-enabled false <package>` make
  `activeNetwork` null for that app only. Set the package back to `true` and
  the chain to `false` afterwards.
- Debug builds can open the system 16 KB compatibility dialog over the app and
  make UI tests fail with "Could not tap". When `mCurrentFocus` is `android`,
  wait for the dialog to draw, tap Ok, then rerun.
- Cleanup: restore `stay_on_while_plugged_in` 0 and `screen_off_timeout` 30000,
  remove port forwards and temp files.
- The `prdiagnostics` build is CI-signed and not debuggable; never install a
  locally signed one over it. Use the debug build for logs.

## Android Auto (DHU)
- Enable Android Auto developer mode and "Start head unit server" on the
  phone, `adb forward tcp:5277 tcp:5277`, then run `desktop-head-unit.exe` with
  stdin fed from a file so commands (`tap x y`, `keycode back`,
  `screenshot <path>`) can be scripted.
- The DHU has no swipe command and the rotary does not scroll the touch grid;
  drag with real mouse input on the DHU window.
- First connection shows the Android Auto consent screen; only the owner
  accepts it.
- Debug builds appear only with "Unknown sources" enabled in Android Auto
  developer settings.

## Emulator
- Default AVD `Levyra_Pixel8_API37`, visible window (never headless), one
  emulator at a time, kill it when done. Drive the `.debug` package.
- An AVD below API 31 that stays black may need `-wipe-data`. It erases that
  AVD's apps and data: use it only on a disposable AVD, otherwise back it up
  and ask the owner first.
- Landscape: `wm user-rotation lock 1`. Tablet: `wm size 1600x2560` and
  `wm density 320`. Reset everything afterwards. Large-font checks: font scale
  1.3 with density 480-560.
- `uiautomator dump` can return stale XML: delete the dump first, fall back to
  coordinates.
- Playback stuck with `UnknownHostException` while `ping 8.8.8.8` works: the
  Wi-Fi has no DNS (`dumpsys connectivity` shows `DnsAddresses: [ ]`). Run
  `svc wifi disable`, then `svc wifi enable`.
- The snapshot has "Don't keep activities" on
  (`settings get global always_finish_activities` returns 1), so coming back from
  a system screen restarts the app on Home. Set it to 0 before a navigation test.
- Android Settings hides overlay windows. Test them over the launcher or Clock.
- Instrumented tests that need the installed app: `am instrument` with a class
  filter; `connectedAndroidTest` uninstalls the app.

## Release notes and updates
- `docs/RELEASE_NOTES.md` lists only what changed and was fixed; no untested
  caveats, no emoji. The `levyra-highlights` JSON block must include every
  language (`UpdateReleaseLocalizationTest`).
- One checkout runs one Gradle build at a time. Android and desktop both write
  `providers/youtube/extractor/extractor/build`, and parallel runs fail in
  `:LevyraExtractor:extractor` with "Unable to delete directory".
- Local release-like builds need the public InnerTube key, a placeholder canvas
  URL and a throwaway keystore.

## Instrumented tests without touching saved data

- Start the AVD with `-read-only -no-snapshot-save` and keep its window. Install
  both debug APKs with `install -r` over the old build: this also checks the
  real database upgrade, and every change is gone when the emulator closes.
