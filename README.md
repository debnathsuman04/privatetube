# PrivateTube

A lightweight, ad-free, privacy-first YouTube client for Android built with Kotlin, Jetpack Compose, AndroidX Media3, and NewPipeExtractor.

## Privacy & Permissions
- Zero Google Play Services, Firebase, analytics, or ad SDKs.
- `android:allowBackup="false"`
- Minimal permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `WAKE_LOCK`.

## Legal & Risk Notes
- Using YouTube through an unofficial client may breach YouTube's Terms of Service; intended for personal use only.
- Licensed under **GPL-3.0** (matching NewPipeExtractor). If you distribute compiled APKs, you must publish the corresponding source code under GPL-3.0.
- `"Sign in to confirm you're not a bot"` or HTTP 403 errors can occur due to IP reputation or upstream YouTube changes; toggling mobile data for a fresh IP or bumping `NewPipeExtractor` typically resolves it.
