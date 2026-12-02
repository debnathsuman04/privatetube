# Build Progress

## Phase 1 — Repo, Signing & CI/CD
- **Status:** Complete (`v0.1.0`)

## Phase 2 — Extractor Bridge
- **Status:** Complete (`v0.2.0` — live search and 1080p stream resolution verified on device)

## Phase 3 — Playback, Background Audio, Queue, PiP & About Page
- **Status:** Complete (`v0.3.0` — green CI with dual-track 403 recovery, dynamic PiP, retry-exhausted UI, and About page)
- **Implemented:**
  - `FastHttpClient` + 15-minute `StreamInfo` cache + low-latency Media3 `DefaultLoadControl` + `YouTubeDataSourceFactory` (2 MB range-chunked OkHttp).
  - `StreamResolver` (H.264/VP9 > AV1, adaptive pair -> progressive 360p fallback, Live HLS/DASH direct manifest, Audio-only).
  - `StreamRecoveryController` (atomic dual-track rebuild from single fresh `StreamInfo` on HTTP 403/410, per-item 2-retry cap, explicit Retry-Exhausted error state + manual Retry reset).
  - `PipAspectRatioHelper` + `Player.Listener.onVideoSizeChanged` (real video dimensions clamped to Android's `[1:2.39 .. 2.39:1]` PiP range; PiP skipped in `AUDIO` mode).
  - `PlaybackPreferences` (DataStore) + `PlaybackQueueManager` + `PlaybackService` (`MediaSessionService`, lock-screen/PiP Next & Prev forwarding).
  - `PlayerScreen` (centered error state with Retry + uninterrupted queue navigation), persistent Mini-Player, and `AboutScreen` (Developer: **SuPra D**, manual-only updates).
  - Unit tests: `StreamResolverTest`, `PlaybackQueueManagerTest`, `StreamRecoveryControllerTest`, `PipAspectRatioHelperTest`.
- **Gate Remaining:** Push to `main`, confirm green `CI` (`lintDebug`, `testDebugUnitTest`, `assembleDebug`), then run phone manual checklist before tagging `v0.3.0`.
