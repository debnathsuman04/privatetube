# Build Progress

## Phase 1 — Repo, Signing & CI/CD
- **Status:** Ready for GitHub upload & first CI run
- **Decisions:**
  - Package ID set to `com.privatetube.app` (can be changed before first release).
  - Pinned AGP `9.5.0` (built-in Kotlin `2.2.10`), Gradle `9.6.0`, Compose BOM `2026.09.00`, Media3 `1.11.1`, Room `2.8.5`, DataStore `1.3.0`, OkHttp `5.5.1`, Coil `3.6.3`, `NewPipeExtractor v0.26.5`, and `desugar_jdk_libs_nio 2.1.5`.
  - Added `check-extractor.yml` as a weekly fallback because Dependabot does not always resolve JitPack-hosted GitHub tags reliably.
  - Initialized `ui/theme/` with blended 3-style tokens (`#000000` AMOLED, `#141414` glass cards, `#F5A623` Warm Amber).
- **Known Issues / Next:**
  - Upload to GitHub, add the 4 signing secrets, push tag `v0.1.0`, and verify green CI + signed APK installation on phone.
