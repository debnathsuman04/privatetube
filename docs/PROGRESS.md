# Build Progress

## Phase 1 — Repo, Signing & CI/CD
- **Status:** Complete (`v0.1.0` green CI, signed APK verified on phone)
- **Notes:** Bumped `compileSdk` to `37`, Kotlin to `2.4.21`, and added R8 `-dontwarn` rules for Rhino desktop JDK refs.

## Phase 2 — Extractor Bridge
- **Status:** Built & ready for CI + on-device search test (`v0.2.0`)
- **Built:**
  - `OkHttpDownloader` (30s timeouts, localization headers, HTTP 429 -> `ReCaptchaException`).
  - `ExtractorInitializer` (configurable country/language `NewPipe.init`).
  - `YouTubeModels` (clean domain models + sealed `ExtractorResult` / `ExtractorError`).
  - `ExtractorErrorMapper` (Network, BotCheck, AgeRestricted, Unavailable, Unknown).
  - `NewPipeYouTubeDataSource` + `YouTubeRepository` (Search, StreamInfo, Channel videos tab, Playlist, Related items on `Dispatchers.IO`).
  - Phase 2 AMOLED Search & Stream Inspector screen in `MainActivity.kt` for live phone testing.
  - Unit tests (`OkHttpDownloaderTest`, `YouTubeRepositoryTest`) + updated `ExtractorSmokeTest`.
- **Next:** Phase 3 — Playback & Background Audio (Media3 + `PlaybackService` + `StreamResolver` + PiP + Queue).
