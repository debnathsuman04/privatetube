<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="PrivateTube Logo" width="108" height="108" />

# PrivateTube

**Ad-free YouTube & ambient music player for Android — fast, private, and built with zero trackers.**

<p><strong>Crafted by Suman ❤️ Pragati</strong></p>

<p>
  <a href="https://github.com/debnathsuman04/privatetube/releases/latest"><img src="https://img.shields.io/github/v/release/debnathsuman04/privatetube?style=flat-square&color=6750A4&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/debnathsuman04/privatetube/releases/latest"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="GPL-3.0" /></a>
  <a href="#security--privacy"><img src="https://img.shields.io/badge/Trackers-Zero-2E7D32?style=flat-square" alt="Zero Trackers" /></a>
</p>

[Get the App](#get-the-app) • [Why PrivateTube](#why-privatetube) • [How It Compares](#how-it-compares) • [Security](#security--privacy) • [Permissions](#permissions-explained) • [FAQ](#faq)

<br />

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width="15.5%" alt="Home Feed" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="15.5%" alt="Now Playing" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" width="15.5%" alt="Live Lyrics" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg" width="15.5%" alt="Search" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg?v=2" width="15.5%" alt="Library" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.jpg" width="15.5%" alt="Settings" />
</p>

<br />

<a href="https://github.com/debnathsuman04/privatetube/releases/latest">
  <img src="https://img.shields.io/badge/Download_APK-GitHub_Releases-181717?style=for-the-badge&logo=github&logoColor=white" alt="Download from GitHub Releases" height="44" />
</a>
&nbsp;
<a href="https://github.com/ImranR98/Obtainium">
  <img src="https://img.shields.io/badge/Auto_Updates-Obtainium-6750A4?style=for-the-badge&logo=android&logoColor=white" alt="Track with Obtainium" height="44" />
</a>

</div>

---

## At a glance

<table>
  <tr>
    <td width="33%" valign="top">
      <strong>🎨 Living Ambient Theme</strong><br /><br />
      Extracts real artwork colours from whatever you're playing and smoothly shifts the entire app with accessible contrast.
    </td>
    <td width="33%" valign="top">
      <strong>🔒 Zero Accounts, Zero Ads</strong><br /><br />
      No Google sign-in, no Play Services, no Firebase, and no telemetry. Your history, playlists, and subscriptions stay on your phone.
    </td>
    <td width="33%" valign="top">
      <strong>⚡ Smooth &amp; Offline-Ready</strong><br /><br />
      Adaptive prefetch prevents mid-video stalls, while 6-worker parallel downloads save audio and video for offline playback.
    </td>
  </tr>
</table>

---

## Get the app

| Source | How to install | Notes |
| :--- | :--- | :--- |
| **GitHub Releases** | [Download latest APK](https://github.com/debnathsuman04/privatetube/releases/latest) | Android 8.0+ (API 26+). Signed directly by GitHub Actions CI. |
| **Obtainium** | Add `https://github.com/debnathsuman04/privatetube` in [Obtainium](https://github.com/ImranR98/Obtainium) | Recommended for automatic update alerts straight from GitHub Releases. |
| **IzzyOnDroid (F-Droid)** | Submitted ([AppRequest #1024](https://codeberg.org/IzzyOnDroid/repodata/issues/1024)) | Under review — F-Droid install badge will go live once approved. |

---

## Why PrivateTube

<table>
  <tr>
    <td width="50%" valign="top">
      <strong>🎨 Dynamic Context-Aware Colour Engine</strong><br />
      Every track or video reshapes the UI palette in real time using artwork colour quantization, subtle time-of-day mood tuning, and WCAG-checked text contrast.
    </td>
    <td width="50%" valign="top">
      <strong>🚀 Anti-Buffering Video Playback</strong><br />
      Progressive range chunking, 50% background prefetch, and automatic resolution step-down keep playback smooth even on fluctuating mobile data.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>🎧 Background Audio &amp; Fullscreen PiP</strong><br />
      Keep listening with the screen off, swipe gestures to skip or dismiss the mini-player, edge-to-edge landscape fullscreen, Picture-in-Picture, and a built-in Sleep Timer.
    </td>
    <td width="50%" valign="top">
      <strong>🎤 Animated Live Lyrics</strong><br />
      Real-time synced lyrics via <a href="https://lrclib.net/">LRCLIB</a> with smooth spring-zoom highlights and a one-tap privacy toggle in Settings.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <strong>📥 Fast Offline Downloads</strong><br />
      Multi-stream parallel audio &amp; video downloads saved straight to your device, complete with selectable audio bitrate, resolution picker, and Data Saver mode.
    </td>
    <td width="50%" valign="top">
      <strong>📱 Phone &amp; Tablet Ready</strong><br />
      Clean floating frosted-glass dock, 2-column feeds and 3-column playlist grids on larger screens, plus one-tap local JSON backup &amp; restore via Android SAF.
    </td>
  </tr>
</table>

---

## How it compares

| Feature | PrivateTube | Official YouTube App | Mobile Browser |
| :--- | :--- | :--- | :--- |
| **Ads & tracking** | None | Frequent ads & telemetry | Depends on extensions |
| **Background play & PiP** | Built-in, free | Paid subscription | Unreliable |
| **Google account needed** | No | Recommended / required | No |
| **Offline downloads** | Built-in (6-worker parallel) | Paid + DRM-locked | Not built-in |
| **Artwork-reactive UI** | Yes (dynamic colour engine) | No | No |
| **Local offline backups** | Yes (JSON via SAF) | Cloud-only | No |
| **Open source (GPL-3.0)** | Yes | No | Varies |

---

## Security & privacy

- **Strict HTTPS-only:** Cleartext traffic is blocked at the Android manifest and network config level, enforcing TLS 1.2/1.3 (`ConnectionSpec.MODERN_TLS`).
- **Zero proprietary SDKs:** No Google Play Services, Firebase, crash reporters, or ad networks.
- **Clean sharing:** Strips YouTube tracking parameters (`si`, `pp`, `utm_*`) automatically when you share links.
- **No cloud backups:** `android:allowBackup="false"` keeps your watch history and subscriptions strictly on-device unless you export a backup yourself.

---

## Quick fixes

- **Playback stalls or fails on a video?** Tap the **Resolution** pill to step down quality, or check [Releases](https://github.com/debnathsuman04/privatetube/releases/latest) for the latest extractor update.
- **Want to free up space?** Go to **Settings → Clear Cache** to wipe cached thumbnails and temporary download fragments safely.

---

## Permissions explained

PrivateTube asks only for what playback and downloads strictly require — no contacts, location, microphone, camera, or overlay permissions.

| Permission | Why it's needed |
| :--- | :--- |
| **Internet & Network State** | Stream videos, load search results, and detect connection changes for anti-buffering. |
| **Foreground Service (Media & Data Sync)** | Keep background audio, Picture-in-Picture, and offline downloads running smoothly when you switch apps. |
| **Notifications** | Show lock-screen playback controls and download progress. |
| **Wake Lock** | Prevent Android from cutting off audio while the screen is locked. |
| **Storage (Android 8–9 only)** | Save downloaded media on older Android versions (not requested on Android 10+). |

---

## FAQ

<details>
<summary><strong>Do I need a Google account to use PrivateTube?</strong></summary>
<br />
No. Subscriptions, watch history, and playlists are stored locally on your device without signing in.
</details>

<details>
<summary><strong>How do I back up or move my playlists and subscriptions to a new phone?</strong></summary>
<br />
Open <strong>Settings → Backup &amp; Restore</strong> to export a local JSON file anywhere on your phone or SD card, then import it on your new device.
</details>

<details>
<summary><strong>How do I get updates automatically?</strong></summary>
<br />
Add this GitHub repo to <a href="https://github.com/ImranR98/Obtainium">Obtainium</a> for one-tap update alerts, or check <a href="https://github.com/debnathsuman04/privatetube/releases/latest">GitHub Releases</a> anytime. IzzyOnDroid (F-Droid) listing is also under review.
</details>

<details>
<summary><strong>Does PrivateTube work on Android tablets?</strong></summary>
<br />
Yes. It automatically adapts to multi-column feeds, wider playlist grids, and centered controls on tablets and foldables.
</details>

<details>
<summary><strong>Is PrivateTube safe to install?</strong></summary>
<br />
Yes. The entire source code is public under GPL-3.0, every release APK is built and signed transparently by GitHub Actions CI, and zero ad or analytics SDKs are included.
</details>

---

## Feedback & bug reports

Found a bug or have a feature idea? Open an issue on the [GitHub Issues page](https://github.com/debnathsuman04/privatetube/issues).

---

## Credits & license

Crafted with care by **Suman ❤️ Pragati**.  
Powered by [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) and [LRCLIB](https://lrclib.net/).  
Licensed under the [GNU General Public License v3.0](LICENSE).
