# Milestone Report

## M0: Foundations (Commit `10cad36`)

### What Was Built
- **Docs and Governance:** `PROJECT_BRIEF.md`, `README.md`, `DECISIONS.md`, `OPEN_QUESTIONS.md`, `ATTRIBUTION.md`, `.gitignore`, `openapi.yaml`.
- **Fixtures (`fixtures/`):** Real saved responses for USGS earthquakes, US NWS alerts, Open-Meteo forecast, GDACS RSS, IODA v2 outage alerts, OpenFreeMap Liberty style, and all 13 RSS feeds in `feeds.json`.
- **Cloudflare Worker (`worker/`):** `package.json`, `tsconfig.json`, `wrangler.toml`, `src/index.ts` (`GET /v1/manifest` + 404/405 JSON errors), `test/manifest.contract.test.ts` (contract test against `openapi.yaml`).
- **Android App (`app/`):** Single-module Gradle setup (`gradle/libs.versions.toml`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `detekt.yml`, `app/build.gradle.kts`, `app/proguard-rules.pro`), `AtlasApplication.kt` (Hilt + debug `StrictMode`), `MainActivity.kt` (edge-to-edge), `ui/theme/Tokens.kt`, `ui/theme/Motion.kt`, `ui/theme/Theme.kt`, `ui/components/UiState.kt`, `ui/components/StateHost.kt`, `ui/AtlasApp.kt` (`NavigationSuiteScaffold` + type-safe routes + Jetpack WindowManager fold posture + Compact/Medium/Expanded Light/Dark `@Preview`s), and `app/src/test/java/com/mizan/atlas/ui/theme/MotionAndTokensTest.kt`.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
npm notice run atlas-worker@0.1.0 typecheck
npm notice run tsc --noEmit
npm notice run atlas-worker@0.1.0 test
npm notice run vitest run

 RUN  v5.1.2 /home/mizan/Android Projects/Atlas/worker

 ✓ test/manifest.contract.test.ts (2 tests) 113ms
   ✓ GET /v1/manifest contract (2)
     ✓ matches openapi.yaml ManifestResponse schema 108ms
     ✓ returns 404 ErrorResponse for unknown routes 2ms

 Test Files  1 passed (1)
      Tests  2 passed (2)
   Start at  18:49:45
   Duration  599ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease`)
```text
> Task :app:testDebugUnitTest UP-TO-DATE
> Task :app:detekt UP-TO-DATE
> Task :app:assembleDebug UP-TO-DATE
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalAnalyzeRelease
> Task :app:lintVitalReportRelease
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 1m 39s
111 actionable tasks: 12 executed, 99 up-to-date
```
- **APK sizes (informational):** `app-debug.apk` = 74M, `app-release.apk` = 50M.

### Unverified at Runtime
- Android app launch, `NavigationSuiteScaffold` rendering across Compact/Medium/Expanded widths, Jetpack WindowManager fold posture detection, `StrictMode` behavior, and `Motion` reduced-motion behavior are **unverified at runtime** (per Section 20/21, no emulator or device run).
- `wrangler dev` live HTTP serving and Cloudflare deployment are **unverified at runtime** (Worker handler tested in Vitest).

### Decisions and Open Questions
- Recorded in `DECISIONS.md` and `OPEN_QUESTIONS.md`.
