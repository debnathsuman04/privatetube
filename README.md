# PrivateTube

A peaceful, ad-free, privacy-first YouTube & ambient music client for Android built with Kotlin, Jetpack Compose, AndroidX Media3, Room, and [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor).

*Made with love by Suman ❤️ Pragati*

## Philosophy & Experience

PrivateTube is designed so you never feel like you are operating a cluttered media utility—you step directly into the atmosphere of the music:

- **Dynamic Artwork-Driven Visual Identity**: Real-time colour extraction from the currently playing track's artwork (or active screen artwork when idle) with smooth crossfading transitions, subtle time-of-day atmospheric lighting, frosted glass surfaces, and WCAG-verified dark contrast.
- **Dynamic Collapsible Immersive Player**: Full-screen Gaussian-blurred album art backdrop with swipe-down collapse into a frosted mini-player so you can browse related tracks, playlists, and ambient moods without interrupting playback.
- **Local-First & Private**: Zero Google Play Services, zero Firebase, zero analytics, zero ad SDKs, and `android:allowBackup="false"`. Subscriptions, watch history, playlists, and offline downloads live exclusively on your device.
- **Live Synced Lyrics**: Optional Spotify-style synced lyrics via [LRCLIB](https://lrclib.net/docs) with a privacy toggle in Settings.
- **Offline Audio & Video Downloads**: Native `.m4a`/`.opus` audio and `MediaMuxer` `.mp4` video downloads saved to `Download/PrivateTube/`, plus an Audio Equalizer, Data Saver mode, and selectable audio bitrate.
- **NewPipe-Compatible Backups**: Atomic, validate-before-wipe subscription and full-library JSON import/export via Android's Storage Access Framework (SAF).

## Permissions

Only the minimum permissions required for playback and offline downloads are declared:

- `INTERNET`, `ACCESS_NETWORK_STATE`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `FOREGROUND_SERVICE_DATA_SYNC`
- `POST_NOTIFICATIONS`, `WAKE_LOCK`
- `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="28"` only)

## Updates & Distribution

Signed release APKs are built automatically by GitHub Actions whenever a `vX.Y.Z` tag is pushed. See [`docs/DISTRIBUTION.md`](docs/DISTRIBUTION.md) for:

- Cutting new releases (`vX.Y.Z`)
- Automatic release tracking via [Obtainium](https://github.com/ImranR98/Obtainium)
- Signing keystore backup & recovery
- Android Developer Verification (2026–2027 limited distribution registration)

## License

Licensed under **GPL-3.0** (matching NewPipeExtractor). See [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE).
