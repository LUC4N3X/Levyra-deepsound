# Levyra database field notes

- Every Room version bump ships an additive migration, the exported schema JSON
  and a migration androidTest run on the API 37 emulator against real data.
- Never reuse a retired SharedPreferences key with a new meaning; add a new key
  (for example `audio_language_choice_v2`).
- Changes to persisted settings or profiles keep old data byte-identical and add
  a test built with the old data.
- When pulling a database from a device, pull the `-wal` file too, or recent
  writes look missing.
