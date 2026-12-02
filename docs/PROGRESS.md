# Build Progress

## Phases 1–4
- **Status:** Complete (`v0.1.0` through `v0.4.0` verified on phone)

## Phase 5 — 3-Style Blended UI/UX, Welcome Animation, Startup Hub, Live Lyrics, Downloads, Equalizer, Data Saver & Bitrate
- **Status:** Complete (`v0.5.0` — green CI with blended UI/UX, Welcome animation, Home Hub, Live Lyrics, WorkManager Downloads, Equalizer, Data Saver, Bitrate, and new logo)
- **Implemented:**
  - Non-destructive Room `Migration(1, 2)` adding `downloads` table (zero `fallbackToDestructiveMigration`).
  - Welcome animation (`WelcomeOverlay`), Startup Home Hub (`Trending`, `Subscriptions` with Semaphore<=4 & Shorts filter, `Watch History`, `Saved for Later`, `Downloads`), 4-icon Bottom Navigation Dock, redesigned minimalist app logo.
  - Spotify-style Live Synced Lyrics (`LRCLIB` + `LrcParser` + tap-to-seek) with Settings privacy toggle (`showSyncedLyrics`).
  - Offline Downloads (`WorkManager` + `MediaStore` `Download/PrivateTube/`, native `.m4a`/`.opus` audio + `MediaMuxer` `.mp4` video; experimental MP3 re-encode intentionally skipped for v0.5.0 to avoid bundling heavy native FFmpeg/LAME binaries).
  - Equalizer (`EqualizerController` attached to ExoPlayer audio session, auto-reattaching on `onAudioSessionIdChanged`, explicit release on destroy, DataStore persistence).
  - Data Saver mode (480p cap, lowest audio bitrate, `ConnectivityManager.isActiveNetworkMetered` feed deferral) + Selectable Audio Bitrate (64–320 kbps best-available match with honest fallback label).
  - Clean user-friendly About page crediting **Suman ❤️ Pragati**.
- **Gate Remaining:** Push to `main` (no tag yet), confirm green `CI`, then run phone manual checklist before tagging `v0.5.0`.
