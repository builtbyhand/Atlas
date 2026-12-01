# Milestone Report

## M0: Foundations (Commit `10cad36`, updated in follow-up cleanup)

### What Was Built
- **Docs and Governance:** `PROJECT_BRIEF.md`, `README.md`, `DECISIONS.md`, `OPEN_QUESTIONS.md`, `ATTRIBUTION.md`, `.gitignore`, `openapi.yaml`.
- **Fixtures (`fixtures/`):** Real saved responses for USGS earthquakes, US NWS alerts, Open-Meteo forecast, GDACS RSS, IODA v2 outage alerts, OpenFreeMap Liberty style, and all 13 RSS feeds in `feeds.json`. GDELT DOC 2.0 is not yet saved because `api.gdeltproject.org` returned `HTTP 429` ("Please limit requests to one every 5 seconds...") on this shared egress IP; it will be fetched and tested before M3 news implementation.
- **Cloudflare Worker (`worker/`):** `package.json`, `tsconfig.json`, `wrangler.toml`, `src/index.ts` (`GET /v1/manifest` + 404/405 JSON errors), `test/manifest.contract.test.ts` (contract test against `openapi.yaml`).
- **Android App (`app/`):** Single-module Gradle setup (`gradle/libs.versions.toml`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `detekt.yml`, `app/build.gradle.kts`, `app/proguard-rules.pro`), `AtlasApplication.kt` (Hilt + debug `StrictMode`), `MainActivity.kt` (edge-to-edge), `ui/theme/Tokens.kt`, `ui/theme/Motion.kt`, `ui/theme/Theme.kt`, `ui/components/UiState.kt`, `ui/components/StateHost.kt`, `ui/AtlasApp.kt` (`NavigationSuiteScaffold` + type-safe routes + Jetpack WindowManager fold posture + Compact/Medium/Expanded Light/Dark `@Preview`s), and `app/src/test/java/com/mizan/atlas/ui/theme/MotionAndTokensTest.kt`.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
npm notice run atlas-worker@0.1.0 typecheck
npm notice run tsc --noEmit
npm notice run atlas-worker@0.1.0 test
npm notice run vitest run

 RUN  v5.1.2 <repo>/worker

 ✓ test/manifest.contract.test.ts (2 tests) 113ms
   ✓ GET /v1/manifest contract (2)
     ✓ matches openapi.yaml ManifestResponse schema 108ms
     ✓ returns 404 ErrorResponse for unknown routes 2ms

 Test Files  1 passed (1)
      Tests  2 passed (2)
   Duration  599ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 28s
36 actionable tasks: 36 executed
```
- **Unit test counts (`MotionAndTokensTest`):** `tests="2" skipped="0" failures="0" errors="0"` (`severityColorClampsOutOfRangeLevels`, `motionDurationsAreOrdered`).
- **Release build (`./gradlew :app:assembleDebug :app:assembleRelease`):** `BUILD SUCCESSFUL in 1m 39s`.
- **APK sizes (informational):** `app-debug.apk` = 74M, `app-release.apk` = 50M.
  - In `app-release.apk`, `lib/` accounts for 47.39 MiB (compressed) across all 4 ABIs (`x86_64/libmaplibre.so`: 12.98 MiB, `x86/libmaplibre.so`: 12.77 MiB, `arm64-v8a/libmaplibre.so`: 12.42 MiB, `armeabi-v7a/libmaplibre.so`: 9.16 MiB), with `classes.dex` at 1.34 MiB (R8-minified) and `resources.arsc` at 0.23 MiB. Play Store AAB with ABI splits delivers one ABI per device.

### Unverified at Runtime
- Android app launch, `NavigationSuiteScaffold` rendering across Compact/Medium/Expanded widths, Jetpack WindowManager fold posture detection, `StrictMode` behavior, and `Motion` reduced-motion behavior are **unverified at runtime** (per Section 20/21, no emulator or device run).
- `wrangler dev` live HTTP serving and Cloudflare deployment are **unverified at runtime** (Worker handler tested in Vitest).

### Decisions and Open Questions
- Recorded in `DECISIONS.md` and `OPEN_QUESTIONS.md`.
