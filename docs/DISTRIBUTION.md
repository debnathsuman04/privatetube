# PrivateTube — Release, Obtainium & Distribution Guide

This guide covers everything needed to build signed APKs, receive updates on your Android phone with Obtainium, recover signing keys, and stay compliant with Android's developer verification rollout.

---

## 1. Cutting a Signed Release (`vX.Y.Z`)

Never tag a commit before GitHub Actions CI (`ci.yml`) shows a green tick on `main`.

1. Verify the latest commit on `main` has a green check in the **Actions** tab (`lintDebug`, `testDebugUnitTest`, `assembleDebug`).
2. Update `docs/PROGRESS.md` if needed, commit, and push to `main`.
3. Tag and push the release version (e.g., `v6.1.0`):
   ```bash
   git tag -a v6.1.0 -m "PrivateTube v6.1.0"
   git push origin v6.1.0
   ```
4. GitHub Actions (`release.yml`) will automatically build the R8-minified, keystore-signed APK (`PrivateTube-v6.1.0.apk`) and attach it to the GitHub Release.

---

## 2. Tracking Updates with Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) checks your GitHub Releases directly without any background polling inside PrivateTube.

1. Install **Obtainium** on your Android phone.
2. Tap **Add App** and enter your repository URL:
   `https://github.com/debnathsuman04/privatetube`
3. Under **APK filter (RegEx)**, set:
   ```text
   PrivateTube-v.*\.apk$
   ```
4. **Private repository note**: Because `debnathsuman04/privatetube` is a private repo, open Obtainium **Settings -> GitHub Personal Access Token** and paste a fine-grained GitHub PAT with **Contents: Read-only** permission for `privatetube`.
5. Tap **Add** — Obtainium will detect new signed releases whenever you push a `vX.Y.Z` tag and install updates in place while preserving your Room database (subscriptions, history, playlists, and downloads).

---

## 3. Automated Dependency & Extractor Maintenance

- **Dependabot** (`.github/dependabot.yml`): Opens weekly PRs for Gradle dependencies and GitHub Actions. Always wait for `ci.yml` to pass green before merging a Dependabot PR.
- **NewPipeExtractor Watch** (`.github/workflows/check-extractor.yml`): Checks upstream [NewPipeExtractor releases](https://github.com/TeamNewPipe/NewPipeExtractor/releases). If YouTube changes break playback (`HTTP 403` or bot check), bump `newpipeExtractor` in `gradle/libs.versions.toml`, verify CI is green, and cut a patch tag (e.g., `v6.1.1`).

---

## 4. Signing Keystore Recovery

Your release signing secrets live in **GitHub Repository Settings -> Secrets and variables -> Actions**:

- `KEYSTORE_BASE64` — Base64-encoded JKS/PKCS12 keystore
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS` (`privatetube`)
- `KEY_PASSWORD`

**Important**: Keep an offline copy of your keystore file and passwords in a password manager. If the keystore is ever lost, Android will reject in-place updates; you would need to export a **Full PrivateTube Backup** from the app first, uninstall, install an APK signed with a new key, and restore your backup.

---

## 5. Android Developer Verification (2026–2027 Rollout)

Starting September 30, 2026 (in select regions) and expanding globally in 2027, certified Android devices verify package IDs and signing certificates for sideloaded apps:

1. **Recommended — Free Limited Distribution Account**:
   - Register for Google's free **Limited Distribution** developer account (covers up to **20 devices**, no government ID required).
   - Register package name `com.privatetube.app` and your release signing certificate's **SHA-256 fingerprint**.
   - To print your SHA-256 fingerprint from your keystore in Codespaces:
     ```bash
     keytool -list -v -keystore privatetube-release.jks -alias privatetube | grep SHA256
     ```
2. **Fallback — Advanced Flow**:
   - On supported devices, enable Developer Options / Advanced sideloading flow (requires device restart and a 24-hour cooling-off confirmation).
3. **Fallback — ADB Install**:
   - Local USB/Wireless debugging (`adb install -r PrivateTube-v6.1.0.apk`) remains available for personal testing and development.
