# Levyra database field notes

- Every Room version bump ships an additive migration, the exported schema JSON
  and a migration androidTest run on the API 37 emulator against real data.
- Never reuse a retired SharedPreferences key with a new meaning; add a new key
  (for example `audio_language_choice_v2`).
- Changes to persisted settings or profiles keep old data byte-identical and add
  a test built with the old data.
- When pulling a database from a device, pull the `-wal` file too, or recent
  writes look missing.
- The #1604 stack points to `LocalMediaDao.observeAvailable()`. The catalog
  and Speed Dial cleanup collected it separately at startup, so Room
  materialized the full rows twice. The repository shares one observation
  with one replayed snapshot. Playlist import reads Room directly for a
  fresh snapshot.
- Never sort files with `sortedBy { it.lastModified() }` (#1558): the selector
  runs on every comparison and reads the disk again, so a concurrent write
  changes the keys mid-sort and TimSort throws `Comparison method violates its
  general contract!`. Read each `lastModified()` once into pairs, then sort.
- Rolling a media write back is only safe once the target was truncated. A
  failure while opening or comparing it must skip the save, or the backup
  overwrites a change another app made (PR #1674).
- Before recovery deletes a backup, take the marker from the directory listing. `File.isFile` and `exists()` return false on stat errors too, so they cannot prove a file is absent (PR #1674).

## Hidden local folders (PR #1679, 2026-12)

- A track that is absent from `availableMedia` can be hidden, not deleted.
  Never delete user data such as Speed Dial pins while a folder is excluded.
- The scan status and the Room flow are separate. The status can say the scan
  finished before the flow emits the new rows. Read the ids again after the
  scan before deleting anything, as `confirmedLocalTrackIds` does. Query only
  the ids there, because full rows would bring back the #1604 memory use.
- A write that enriches a stored row after a network call must compare the row and replace it inside one Room transaction, and return the newer row when the comparison fails (lyrics selections, issue #1700).

## Listening genres (2026-12)

- `Track.genre` is empty on a track restored from the queue, a playlist or
  favorites. `ListeningPulseStore` fills it from the session, the last event of
  that track, then the local library, so the saved track formats stay unchanged.
- Apple search translates `primaryGenreName` to the storefront language. Send
  `lang=en_us`, or one genre is stored under several names. Titles, artists and
  albums stay the same.
- A lookup that starts from listening history must skip local mode and
  podcasts. `needsGenreLookup` holds the rule. Local mode can also turn on
  while the lookup waits: a backup restore publishes the policy long before
  `enterLocalMode` runs. Watch `LocalModePolicy.enabled` around the request.
