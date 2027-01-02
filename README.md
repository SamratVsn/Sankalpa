# Sankalpa

Sankalpa is a local-first Android app for capturing intentions, keeping notes and todos, tracking finished work, and writing private notes in an on-device vault. It is built with Kotlin, Jetpack Compose, Material 3, Room, Hilt, and WorkManager.

## What it does

- **Now** — quick one-line intention capture, inline editing, completion, sharing, and undoable delete.
- **Cards** — notes and reference cards with a full-screen block editor, tags, icons/covers, pinning, and a separate Todos section with priorities and due dates.
- **Progress** — a derived report of finished intentions, todos, and learning cards, with a 7-day chart, per-kind breakdown, recent completions, and a shareable PNG card.
- **Settings** — optional Supabase account/sync for Cards, theme, daily nudge notification, default todo priority, and Vault.
- **Vault** — a separate, password-locked, encrypted local database (`FLAG_SECURE`, auto-lock on leaving). Vault data never syncs.

Sankalpa does not use an LLM, telemetry, or analytics. Card sync is opt-in at build time; without Supabase credentials the app is local-only. All core flows work offline.

## Requirements and setup

- Android Studio with a recent Android SDK (the project compiles against API 37, min SDK 24).
- A JDK compatible with the Android Gradle Plugin; Android Studio's bundled JBR works.

Open the project in Android Studio and run the `app` configuration on an emulator or device. On Windows, the command-line build used during development is:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
```

### Optional Card sync

Credentials are read at build time from a gitignored `local.properties` file in the project root:

```properties
sankalpa.supabase.url=https://your-project.supabase.co
sankalpa.supabase.anonKey=your-public-anon-key
# Optional: force local-only even when credentials are present
# sankalpa.sync.enabled=false
```

Equivalent environment variables (`SANKALPA_SUPABASE_URL`, `SANKALPA_SUPABASE_ANONKEY`) are also supported. Only the public anon key belongs in the app; never commit `local.properties` or a service-role key. The forward Supabase schema is in `supabase/migrations/0001_init.sql`.

## Project layout

- `app/src/main/java/com/samratvsn/sankalpa/` — app code (`ui`, `domain`, `data`, `worker`, `core`)
- `app/src/main/res/` — resources and localized strings
- `app/src/test/` — JVM and Robolectric unit tests
- `supabase/migrations/` — forward Postgres schema for optional Card sync

## Data and privacy

- Cards and todos live in a local Room database. They are eligible for Android backup unless excluded by the backup rules; see `app/src/main/res/xml/`.
- Vault notes live in a separate encrypted local database and are excluded from backup and sync.
- When sync is configured and enabled, only Cards (and todos stored as Cards) are pushed to and pulled from Supabase. The Vault never leaves the device.
- There are no analytics, trackers, or hidden network calls.

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE) for details and third-party attribution notes.
