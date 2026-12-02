# Build Progress

## Phase 1 — Repo, Signing & CI/CD
- **Status:** Complete (`v0.1.0`)

## Phase 2 — Extractor Bridge
- **Status:** Complete (`v0.2.0`)

## Phase 3 — Playback, Background Audio, Queue, PiP & About Page
- **Status:** Complete (`v0.3.0` — verified on device)

## Phase 4 — Local-First Storage & Backups
- **Status:** In Progress — Implemented with all 6 corrections + adaptive app icon; awaiting push & green CI before tagging `v0.4.0`
- **Implemented:**
  - Room `PrivateTubeDatabase` v1 (`exportSchema = true`, zero `@Parcelize`): `subscriptions`, `history`, `local_playlists`, `playlist_items` (FK CASCADE + unique index).
  - Atomic validate-before-wipe restore (`BackupSerializer` -> `ParsedBackup` -> `BackupRestoreManager` -> scoped `@Transaction` DAO `replaceSubscriptions` vs `replaceFullLibrary`).
  - Full Backup confirmation dialog before destructive restore; NewPipe import scoped to `subscriptions` only + filters `service_id != 0` with imported/skipped counts.
  - SAF `SafBackupHelper` silent no-op on cancelled/null URI.
  - Throttled 5-second watch-position writes in `PlaybackService` + immediate flush on pause/skip/destroy + automatic resume from `lastPositionMs`.
  - Custom adaptive AMOLED + Warm Amber app icon (`ic_launcher`) and horizontally scrollable player utility chips.
  - Unit tests: `BackupSerializerTest`, `LocalLibraryStoreTest`.
- **Gate Remaining:** Push to `main` (no tag yet), confirm green `CI` (`lintDebug`, `testDebugUnitTest`, `assembleDebug`), then run phone manual checklist before tagging `v0.4.0`.
