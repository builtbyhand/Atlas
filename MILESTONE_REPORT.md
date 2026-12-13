# Milestone Report

## Logo Design & Adaptive Icon: Magnetosphere (2026-12-13)

### Summary of Changes
- **Approved Concept (Concept 17 — Magnetosphere)**: Zero-alphabet geometric Earth core (`r = 9.5`) flanked by two symmetric dipole field-line arcs (`150°` spans) on a `108×108` `VectorDrawable` viewport, bounded within `[25.00, 83.00] × [34.20, 73.80]` inside the `66×66` (`[21, 87]`) safe zone.
- **Adaptive Icon XMLs (no raster PNG/JPG/WebP/SVG in repo)**:
  - `app/src/main/res/drawable/ic_launcher_background.xml` (`#0B0E11`)
  - `app/src/main/res/drawable/ic_launcher_foreground.xml` (`#4DA3FF`)
  - `app/src/main/res/drawable/ic_launcher_monochrome.xml` (single flat `#000000` `<path>` for Android 13+ themed icons)
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`
- **Manifest & Lint Fix**: Restored `android:icon="@mipmap/ic_launcher"` and `android:roundIcon="@mipmap/ic_launcher_round"` in `AndroidManifest.xml`; fixed `ContextCastToActivity` in `AtlasApp.kt` (`LocalActivity.current`). Kept `ic_atlas_notification.xml` untouched.
- **Documentation (`LOGO_DESIGN.md`)**: Documented concept rationale, colours, safe-zone math, monochrome design, and unverified on-device launcher/themed-icon scope.

### Verification (Observed Output)
- `./gradlew :app:lintDebug :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`: **BUILD SUCCESSFUL in 2m 27s** (117 actionable tasks: 33 executed, 84 up-to-date, exit code 0).
- `:app:lintDebug`: Passed (0 errors).
- `:app:detekt`: Passed (0 issues).
- `:app:testDebugUnitTest`: **58 tests, 0 failures, 0 errors, 0 skipped across 18 suites**.
- `:app:assembleDebug` and `:app:assembleRelease`: Passed.

### Unverified at Runtime
- Real OEM launcher shape masks and Android 13+ wallpaper-tinted monochrome icon rendering remain unverified without a physical device or emulator.

## Accessibility Follow-up: Non-Text Contrast & Disabled States (2026-12-10)

### Summary of Changes
1. **WCAG 1.4.11 Non-Text Contrast Tokens (`Tokens.kt`, `ACCESSIBILITY.md`)**:
   - Raised `DarkOutline` (`#2A333E` → `#758393`), `LightOutline` (`#CFD7E0` → `#74808D`), `DarkOutlineVariant` (`#212832` → `#627080`), and `LightOutlineVariant` (`#DCE2E9` → `#798592`).
   - Added Section 2 (Non-Text Contrast Table) to `ACCESSIBILITY.md` covering switch tracks (off/on), outlined/unselected chips, text-field outlines (unfocused/focused), meaningful dividers, focus indicators, slider track tokens, and segmented-button borders (inactive/active) in both themes (`>= 3.10:1`).
2. **Disabled State Clarity (`AlertRegionsAndDigestCards.kt`, `strings.xml`)**:
   - Added `alerts_regions_map_view_unavailable` (`"Open the Map tab first to capture a view."`) beneath the disabled `Use current map view` button when `hasLastMapViewport == false` so disabled state does not rely on faded contrast alone.
3. **Unit Test (`MotionAndTokensTest.kt`)**:
   - Added `wcagNonTextContrastForComponentBoundariesAndStates` verifying 18 non-text boundary/state pairs across Dark and Light themes pass `>= 3.0`.

### Verification (Observed Output)
- `./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`: **BUILD SUCCESSFUL in 2m 49s** (109 actionable tasks: 28 executed, 81 up-to-date, exit code 0).
- `:app:detekt`: Passed (0 issues).
- `:app:testDebugUnitTest`: **58 tests, 0 failures, 0 errors, 0 skipped across 18 suites** (`MotionAndTokensTest`: 4 tests).
- `:app:assembleDebug` and `:app:assembleRelease`: Passed.

### Unverified at Runtime
- On-device visual rendering of updated `outline`/`outlineVariant` tokens and disabled-button helper text remains unverified without a physical device or emulator.

## Accessibility Pass (2026-12-10)

### Summary of Changes
- **Contrast & Color-Independent Status (`Tokens.kt`, `AtlasWidgetTheme.kt`, `AtlasWidget.kt`, `AlertsTelemetryCards.kt`, `MarketsScreen.kt`)**:
  - Darkened `LightPrimary` (`#0F62FE` → `#0052E0`, raising `LightPrimary` on `LightSurfaceVariant` from `4.32:1` to `5.53:1`) and `Severity0` (`#6E7B88` → `#5B6773`, raising white-on-S0 from `4.33:1` to `5.78:1`).
  - Added `AtlasColors.severityOnColor` (`#11161C` on S1/S2/S3, `#FFFFFF` on S0/S4) and applied it to `AtlasWidget` severity badges and `AlertsTelemetryCards.ScaleBadge` (fixing S0–S3 badge contrast from `2.42:1`–`4.33:1` to `4.63:1`–`7.50:1`).
  - Added `AtlasColors.marketChangeColor` (`DarkPositive #4ADE80`, `DarkNegative #FF6B6B`, `LightPositive #137333`, `LightNegative #C5221F`) for Markets gain/loss text (`5.01:1`–`9.41:1`).
- **TalkBack Semantics, Roles, Headings & Live Regions**:
  - Added `heading()` on `AtlasTopBar` title; `Role.Switch` + unified `Modifier.toggleable` rows on `MapScreen` (`LayerSheetContent`), `SettingsScreen` (`SettingsToggleRow`), `AlertsScreen`, and `AlertRegionsAndDigestCards`.
  - Added `Role.Button` on clickable rows/banners in `MapClusterSheet`, `MapEventListSheet`, `FeedScreen`, and `PointWeatherSheet`.
  - Added `LiveRegionMode.Polite` (`StateHost` loading/empty/offline, `TsunamiAlertBanner`) and `LiveRegionMode.Assertive` (`StateHost.ErrorState`, `MapScreen.MapErrorBanner`).
  - Added `map_canvas_cd` content description on `MapLibreView` directing TalkBack users to the accessible Events list (`MapEventListSheet`).
- **Touch Targets (`48dp`) & `200%` Font Scaling**:
  - Enforced `AtlasSpacing.minTouchTarget` on `MapClusterSheet` close button, `FeedScreen` search-clear/back buttons, `MapPanelActions` `FiltersOnPill`, `MapScreen.MapErrorBanner` retry button, `PointWeatherSheet.TsunamiAlertBanner`, and all toggle rows.
  - Switched `SettingsScreen` Theme/Units chip rows to `FlowRow`, relaxed `maxLines = 1` → `2` on list/banner text, and added `fontScale = 1.0f / 1.5f / 2.0f` previews in `SettingsScreen.kt`.
- **Documentation & Tests (`ACCESSIBILITY.md`, `MotionAndTokensTest.kt`)**:
  - Documented the full WCAG AA contrast table, findings, and unverified runtime items in `ACCESSIBILITY.md`.
  - Added `MotionAndTokensTest.wcagAaContrastForCoreAndSeverityTokens` verifying all core, severity badge, and Markets color pairings pass `>= 4.5:1`.

### Verification (Observed Output)
- `./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`: **BUILD SUCCESSFUL in 2m 15s** (109 actionable tasks: 48 executed, 61 up-to-date, exit code 0).
- `:app:detekt`: Passed (0 issues).
- `:app:testDebugUnitTest`: **57 tests, 0 failures, 0 errors, 0 skipped across 18 suites** (`MotionAndTokensTest`: 3 tests).
- `:app:assembleDebug` and `:app:assembleRelease`: Passed.

### Unverified at Runtime
- TalkBack traversal & live-region announcements, physical keyboard Tab/focus ring visibility, `200%` system font scale layout on device, and `Animator duration scale = 0` runtime behavior remain unverified without a physical device or emulator.

## M10b Review Fixes (2026-12-10)

### Summary of Changes
1. **Localized relative-time strings (`strings.xml`, `AtlasWidgetData.kt`, `AtlasWidget.kt`)**: Moved `"just now"`, minutes-ago, and hours-ago strings into `widget_time_just_now` and `<plurals>` (`widget_time_minutes_ago`, `widget_time_hours_ago`) in `strings.xml`, wired via `RelativeTimeStrings` into `AtlasWidgetDataBuilder.formatRelativeAge`.
2. **Distinct `PendingIntent`s per widget row (`AtlasWidgetData.kt`, `AtlasWidget.kt`)**: Context7 Glance docs did not confirm that `actionStartActivity(Intent)` generates distinct `PendingIntent`s when only extras differ (`Intent.filterEquals` ignores extras). Added `AtlasWidgetDataBuilder.eventDeepLinkUri` (`atlas://event/<encoded-id>`) and `EVENTS_DEEP_LINK_URI` (`atlas://events`) and set `intent.data` on each row/header intent so `Intent.filterEquals` distinguishes every row.
3. **Removed redundant `updatePeriodMillis` (`atlas_widget_info.xml`, `DECISIONS.md`)**: Set `android:updatePeriodMillis="0"` so `AtlasWidgetWorker` (30-min `PeriodicWorkRequest` with `NetworkType.CONNECTED` and Data Saver awareness) is the single periodic refresh driver.
4. **Update widget on in-app layer refresh (`LayerRepository.kt`, `AppModule.kt`, `AtlasWidgetData.kt`)**: Added `WidgetUpdater` (bound in `AppModule` to `AtlasWidget().updateAll(context)`) and invoked it inside `runCatching` on `FetchLayerResult.Updated` and `FetchLayerResult.NotModified` in `DefaultLayerRepository.refreshLayer`.
5. **Unit tests (`AtlasWidgetDataTest.kt`, `DefaultLayerRepositoryTest.kt`)**: Updated `formatsRelativeAgeAcrossIntervals` to test `RelativeTimeStrings` (1 min, 15 mins, 1 hr, 3 hrs, just now, >24h, 0L), added `eventDeepLinkUriProducesUniqueUrisPerEventId`, and verified `widgetUpdater.updateAll()` is called on `Updated` and `NotModified` in `DefaultLayerRepositoryTest`.

### Verification (Observed Output)
- `./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`: **BUILD SUCCESSFUL in 3m 35s** (109 actionable tasks: 50 executed, 59 up-to-date, exit code 0).
- `:app:detekt`: Passed (0 issues).
- `:app:testDebugUnitTest`: **56 tests, 0 failures, 0 errors, 0 skipped across 18 suites** (`AtlasWidgetDataTest`: 3 tests; `DefaultLayerRepositoryTest`: 2 tests).
- `:app:assembleDebug` and `:app:assembleRelease`: Passed.

### Unverified at Runtime
- Launcher widget rendering, `PendingIntent` row tap routing on device, and `AtlasWidget().updateAll` after in-app refresh remain unverified on a physical device or emulator.

## M10b: Jetpack Glance Home-Screen Widget (2026-12-10)

### Summary of Changes
- **Dependencies (`gradle/libs.versions.toml`, `app/build.gradle.kts`)**: Added Jetpack Glance `1.2.0` (`androidx.glance:glance-appwidget:1.2.0` and `androidx.glance:glance-material3:1.2.0`).
- **Widget Data & Selection (`app/src/main/java/com/mizan/atlas/widget/AtlasWidgetData.kt`)**: Added `WidgetEventItem`, `AtlasWidgetState`, and `AtlasWidgetDataBuilder` (24 h recency cutoff, region filtering matching M10a, severity-first then recency ordering, top 3 cap, `flights` excluded, relative age formatting).
- **Widget Theme & UI (`app/src/main/java/com/mizan/atlas/widget/AtlasWidgetTheme.kt`, `app/src/main/java/com/mizan/atlas/widget/AtlasWidget.kt`, `app/src/main/java/com/mizan/atlas/widget/AtlasWidgetReceiver.kt`)**: Implemented `AtlasWidget` (`GlanceAppWidget` with `SizeMode.Responsive` for `2×2` and `4×2` layouts), `ColorProviders` backed by `AtlasColors` for light/dark themes, Room-only reads on `Dispatchers.IO`, accessibility content descriptions, empty/un-synced states, and Data Saver indicator on `4×2`.
- **Deep-Linking (`MainActivity.kt`, `AtlasApp.kt`, `MapScreen.kt`, `MapViewModel.kt`)**: Added `AtlasWidget.EXTRA_OPEN_FEATURE_ID` support so tapping a widget event row opens the Map and selects that feature via `MapViewModel.selectFeature` (enabling its layer if needed), while header/empty-state taps open the Events list via `AlertNotifications.EXTRA_OPEN_EVENTS`.
- **Background Refresh (`workers/AtlasWidgetWorker.kt`, `workers/AlertScheduler.kt`)**: Scheduled a `30`-minute `PeriodicWorkRequest` (`ExistingPeriodicWorkPolicy.KEEP`, `NetworkType.CONNECTED`) that respects Data Saver (skips network fetch when enabled and still updates widget state from Room), refreshes `AlertLayer.entries.filter { it.supportsPushAlerts }` into Room, and calls `AtlasWidget().updateAll(context)`.
- **Preview & Metadata (`res/drawable/ic_atlas_widget_preview.xml`, `res/layout/atlas_widget_preview.xml`, `res/xml/atlas_widget_info.xml`, `AndroidManifest.xml`, `res/values/strings.xml`)**: Added original vector/layout widget preview, `appwidget-provider` metadata, manifest receiver registration, and string resources.
- **Unit Tests (`app/src/test/java/com/mizan/atlas/widget/AtlasWidgetDataTest.kt`)**: Added tests for `AtlasWidgetDataBuilder.build` (recency cutoff, region filtering, `flights` exclusion, severity ordering, empty states) and `formatRelativeAge`.

### Verification (Observed Output)
- `./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`: **BUILD SUCCESSFUL in 6m 2s** (109 actionable tasks: 109 executed, exit code 0).
- `:app:detekt`: Passed (0 issues).
- `:app:testDebugUnitTest` (`app/build/test-results/testDebugUnitTest/TEST-*.xml`): **55 tests, 0 failures, 0 errors, 0 skipped across 18 suites** (including `com.mizan.atlas.widget.AtlasWidgetDataTest`: 2 tests, 0 failures, 0 errors, 0 skipped).
- `:app:assembleDebug` and `:app:assembleRelease`: Passed.

### Unverified at Runtime
- Home-screen widget rendering (`2×2` and `4×2` responsive sizes, light/dark theme switching, preview layout on launcher), WorkManager 30-minute background refresh on device, Data Saver runtime skip behavior, and widget tap deep-links (`EXTRA_OPEN_FEATURE_ID` and `EXTRA_OPEN_EVENTS`) have **not** been tested on a physical device or emulator.

## M10b Widget Design Proposal (Awaiting Approval) (2026-12-10)

- **Design Proposal (`DESIGN_SPEC.md` Section 6, `DECISIONS.md`)**:
  - Proposed a **Jetpack Glance (`1.2.0`, stable)** home-screen widget with `SizeMode.Responsive` (`2×2` compact with top 2 events; `4×2` wide with top 3 events, active region label, and Data Saver indicator).
  - Specified `AtlasColors` dark/light `ColorProviders`, `S0`–`S4` severity badges, empty/offline/Data Saver states, Room-only reads (`24 h` recency cutoff, region-filtered), `30-min` WorkManager refresh (respecting Data Saver and Android's `30-min` `updatePeriodMillis` / `15-min` WorkManager minimums), and `MainActivity` deep-link tap actions (`EXTRA_OPEN_FEATURE_ID` / `EXTRA_OPEN_EVENTS`).
  - **Stopped for approval** before adding Glance dependencies, widget code, or unit tests.

## M10a Round 2 Fixes (Visible Bounds Split, 360°+ Worldwide Bounds & No Duplicate Deferred Digest) (2026-12-10)

- **Scope & Behaviour**:
  - **Split `onVisibleBoundsIdle` (`MapScreen.kt`, `MapViewModel.kt`, `MapLibreView.kt`, `MapPanelActions.kt`)**: Added dedicated `MapViewModel.onVisibleBoundsIdle(bounds)` for the `1 s` debounced viewport save so it never re-invokes `onCameraIdle` or overwrites `cameraFlow`/`SavedStateHandle` with stale UI state. Verified with `onVisibleBoundsIdleDoesNotOverwriteSavedCamera` in `MapViewModelTest`.
  - **>= 360° visible bounds & ±180° wrapping (`AlertPreferences.kt`, `AlertPreferencesRepository.kt`, `M10AlertsAndDigestTest.kt`)**: `AlertBoundingBox.fromVisibleBounds` returns `null` when `|east - west| >= 360.0` (clearing `KEY_LAST_MAP_VIEWPORT` instead of storing a box), and normalizes antimeridian-crossing spans (`west < -180` or `east > 180` with `< 360°` span).
  - **No duplicate digest after quiet-hours deferral (`AlertScheduler.kt`, `AtlasDailyDigestWorker.kt`, `AlertPreferences.kt`)**: Passed `KEY_QUIET_DEFERRED = true` on quiet-hours deferral and `forceNextDay = wasQuietDeferred` into `DailyDigestBuilder.computeInitialDelayMillis`, scheduling the next digest for the next calendar day's target time instead of later the same day.
- **Verification**:
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 1m 46s`; JUnit XML `total=53, passed=53, skipped=0, failures=0, errors=0`; `:app:detekt` and `:app:lintVitalRelease` passed.
  - **Unverified at Runtime**: Runtime behaviour on device/emulator (MapLibre camera idle, WorkManager deferred digest execution) has not been verified at runtime.

## M10a Review Fixes (Visible Bounds, Chained One-Time Digest, Monochrome Icon & Recency Cut-offs) (2026-12-10)

- **Scope & Behaviour**:
  - **Real visible map bounds (`MapLibreView.kt`, `MapViewModel.kt`, `MapScreen.kt`, `AlertPreferences.kt`)**: Captured MapLibre `projection.visibleRegion.latLngBounds` (`longitudeWest`, `latitudeSouth`, `longitudeEast`, `latitudeNorth`) via `AlertBoundingBox.fromVisibleBounds` on camera idle and debounced saving to DataStore by `1 s` (`VIEWPORT_SAVE_DEBOUNCE_MS = 1_000L`).
  - **Chained one-time Daily Digest (`AlertScheduler.kt`, `AtlasDailyDigestWorker.kt`, `AtlasBootReceiver.kt`, `AndroidManifest.xml`)**: Replaced the `24 h` periodic worker with a chain of unique `OneTimeWorkRequest`s (`ExistingWorkPolicy.REPLACE`) re-enqueued after each run and on `BOOT_COMPLETED` (`RECEIVE_BOOT_COMPLETED`). Documented Doze/App Standby accuracy limits (no exact alarms or wake locks).
  - **Monochrome notification icon (`ic_atlas_notification.xml`, `AlertNotificationHelper.kt`)**: Created original monochrome vector icon and applied it to both alert and digest notifications.
  - **Background alert recency cut-offs & Conflict digest-only (`AlertPreferences.kt`, `AtlasAlertWorker.kt`, `AlertsScreen.kt`)**: Added per-layer push recency cut-offs (`6 h` for `earthquakes`/`weather_alerts`/`disasters`, `12 h` for `wildfires`, `24 h` for `eonet`), marked `AlertLayer.CONFLICT` as digest-only (`supportsPushAlerts = false`, labeled `Conflict (digest only)`), and skipped refreshing/evaluating `CONFLICT` in `AtlasAlertWorker`.
  - **Digest cache refresh, quiet-hours deferral & threshold wording (`AtlasDailyDigestWorker.kt`, `strings.xml`)**: When `backgroundChecksEnabled` is false, `AtlasDailyDigestWorker` refreshes the Room cache first; when triggered inside quiet hours, it defers to `quietEndHourLocal:00` via `computeQuietHoursEndDelayMillis` instead of skipping; updated digest copy from `"severe"` to `"matching"` events.
- **Verification**:
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 3m 7s`; JUnit XML `total=52, passed=52, skipped=0, failures=0, errors=0` (includes `fromVisibleBounds`, recency cut-offs, Conflict digest-only, DST spring-forward/fall-back, and quiet-hours deferral tests in `M10AlertsAndDigestTest`); `:app:detekt` and `:app:lintVitalRelease` passed.
  - **Unverified at Runtime**: MapLibre visible-bounds capture, `AtlasBootReceiver`, WorkManager one-time digest chaining/quiet-hours deferral, and monochrome notification icon rendering on device/emulator have not been verified at runtime.

## M10a: Region-Based Alerts, Daily Digest & Map "Filters on" Indicator (2026-12-09)

- **Scope & Behaviour**:
  - **Region Alerts (`AlertPreferences.kt`, `AlertPreferencesRepository.kt`, `AlertRegionsAndDigestCards.kt`, `AlertsViewModel.kt`, `AlertsScreen.kt`, `MapViewModel.kt`)**: Added 8 fixed world preset regions (`AlertPresetRegion`) plus a custom bounding box derived from the user's current map view (`AlertBoundingBox.fromCamera` saved on camera idle — zero GPS or location permission). Empty selection = worldwide. Updated `AlertEvaluator.filterTriggeredEvents` to filter by selected regions alongside per-layer thresholds, quiet hours, and deduplication. Included `AlertLayer.EONET` and `AlertLayer.CONFLICT`; excluded `outages` (high country/ASN noise) and `flights` (ephemeral, uncached in Room, disabled).
  - **Daily Digest (`DailyDigestBuilder`, `AtlasDailyDigestWorker.kt`, `AlertScheduler.kt`, `AlertNotificationHelper.kt`, `MainActivity.kt`, `AtlasApp.kt`, `MapScreen.kt`)**: Added optional daily digest notification at a user-chosen local time via `PeriodicWorkRequestBuilder(24, TimeUnit.HOURS)` + `setInitialDelay` + `ExistingPeriodicWorkPolicy.UPDATE` (no exact alarms or wake locks). Reads cached Room features only, summarizes layer counts and top 3 severe events within selected regions, respects quiet hours and `POST_NOTIFICATIONS` permission, and opens the Map Events list on tap.
  - **Map "Filters on" Indicator (`MapPanelActions.kt`, `strings.xml`)**: Added a `Filters on` pill indicator to `MapActionsButton` while `uiState.hasActiveFilters` is true.
- **Verification**:
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 2m 22s`; JUnit XML `total=52, passed=52, skipped=0, failures=0, errors=0` (includes `M10AlertsAndDigestTest`); `:app:detekt` and `:app:lintVitalRelease` passed.
  - **Unverified at Runtime**: Alerts region UI, WorkManager daily digest delivery/tap deep link, and `Filters on` indicator on device/emulator have not been verified at runtime.

## M6b + M6c Flights (Fixture-Only Build, Kill Switch & ODbL Attribution) (2026-12-09)

- **Key Limit & Safety Policy**:
  - `ADSB_LOL_API_KEY` usage page showed `30s: 20`, `1m: 120`, `1h: 300`, **`1d: 1`** (1/1 used by the verification spike; repeated 429s risk key revocation).
  - Updated [M6_PLAN.md](M6_PLAN.md) and [DECISIONS.md](DECISIONS.md) with the real `1d: 1` unapproved limit vs `1,000/day` target Adhoc tier, `FLIGHTS_ENABLED = "false"` kill switch, and `429 Retry-After` cooldown rules.
  - **Zero live calls** were made to `adsb.lol` after the initial spike, and **no Worker that calls `adsb.lol` was deployed**.
  - **Fixture note**: No raw `adsb.lol` aircraft JSON was saved from the earlier keyless spike (only summary metadata: `status: 200`, `count: 27`), so `fixtures/adsb_lol_sample.json` is a synthetic fixture modeled on `adsb.lol` v2 `/v2/lat/{lat}/lon/{lon}/dist/{dist}` plus edge cases (`"ground"` altitude, missing callsign, invalid coordinates, >250 cap).
- **M6b Worker (`worker/src/flights.ts`, `worker/src/index.ts`, `worker/wrangler.toml`, `openapi.yaml`)**:
  - Removed `/v1/flights/spike`, `worker/src/flightsSpike.ts`, and `worker/test/flightsSpike.test.ts`.
  - Added `[vars] FLIGHTS_ENABLED = "false"` kill switch in `worker/wrangler.toml` (`GET /v1/flights` returns `503 flights_unavailable` with zero upstream calls while `FLIGHTS_ENABLED !== "true"`).
  - Implemented `GET /v1/flights?lat=&lon=&radiusNm=` with `1.0°` grid + `25 nm` quantization, `25 s` `caches.default` TTL, `5 s` `AbortSignal.timeout(5000)`, `x-api-key` header (never exposed), compact schema (`id`, `lat`, `lon`, `heading`, `speedKt`, `altitudeFt`, `callsign`) capped at `250`, `429 Retry-After` cooldown (never retries in a loop), and zero KV/Room writes.
  - Added `"Contains information from adsb.lol, which is made available under the ODbL."` to `ATTRIBUTION.md` and `strings.xml` / `SettingsScreen.kt`.
- **M6c Android (`FlightModels.kt`, `AtlasApiClient.kt`, `TelemetryStatusRepository.kt`, `MapViewModel.kt`, `MapLayerStyling.kt`, `MapLibreView.kt`, `MapScreen.kt`, `MapPanelActions.kt`, `ic_aircraft.xml`)**:
  - Added `MapLayer.FLIGHTS` (amber-gold `ic_aircraft` vector `SymbolLayer` rotated by `heading`, no clustering, no Room persistence).
  - Enforced `zoom >= 5.0` gate (`"Zoom in to see flights"`), `500 ms` viewport debounce + in-flight request cancellation, `60 s` static poll (single fetch in Data Saver), `FlightSessionBudget` (`60/hr`, `240/day` + `429 Retry-After` cooldown), and `"Flights paused (limit reached)"` / `"Flights unavailable"` banners with `Retry`.
- **Verification**:
  - **Worker (`cd worker && npm run typecheck && npm test`)**: `Test Files 7 passed (7)`, `Tests 38 passed (38)` (mocked/fixture-only `worker/test/flights.test.ts` + contract test in `manifest.contract.test.ts`).
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 2m 1s`; JUnit XML `total=49, passed=49, skipped=0, failures=0, errors=0` (includes `FlightModelsTest`).
- **Unverified Because Live Data Wasn't Available**:
  - Live `adsb.lol` response schema/headers from `GET /v1/flights`, live Worker `cpuTimeMs` under `GET /v1/flights`, live `429 Retry-After` cooldown behavior, and Android MapLibre runtime rendering of `ic_aircraft` / `FLIGHTS` layer on device/emulator are unverified.

## EONET Staleness Filtering & "Last NASA update" Detail Row (2026-12-09)

- **Scope & Behaviour**:
  - **EONET v3 `days=365` & per-category staleness cutoffs (`worker/src/eonet.ts`)**: Verified NASA EONET v3 `days` query parameter and updated `EONET_EVENTS_URL` with `days=365`. Added `getEonetCategoryCutoffDays(categoryId)` (`30` days for `severeStorms`/`dustHaze`/`floods`/`landslides`/`tempExtremes`/`snow`/`earthquakes`, `90` days for `seaLakeIce`/`waterColor`/`manmade`/default, `180` days for `drought`, `365` days for `volcanoes`), and updated `normalizeEonetEvents` to sort geometries by `Date.parse(geom.date)` descending instead of assuming the last array element is newest, dropping stale open entries such as Stromboli (`2022-08-07`).
  - **Android "Last NASA update" row (`PointWeatherSheet.kt`, `strings.xml`)**: Added `detail_last_nasa_update` (`"Last NASA update"`) in `FeatureLayerMetadataRows` for `MapLayer.EONET`, formatted with `formatReadableIsoDateTime(feature.timeIso, includeIso = BuildConfig.DEBUG)`.
- **Verification**:
  - **Worker (`cd worker && npm run typecheck && npm test`)**: `Test Files 7 passed (7)`, `Tests 36 passed (36)` (includes new test on `fixtures/nasa_eonet_events.json`, synthetic stale events, and unsorted geometry arrays).
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 2m 28s`; JUnit XML `total=47, passed=47, skipped=0, failures=0, errors=0`.
  - **Live Worker Deploy & Observability (`atlas-api`, Version ID `c80223df-4b33-4aba-8537-0a27b9560e18`)**:
    - `04:40:17Z` (`10,40 * * * *` cron): `outcome=ok`, `cpuTimeMs=11`, `wallTimeMs=1727` (zero `exceededCpu`).
    - Live `GET /v1/layers/eonet`: `28` features (`truncated: false`), `Stromboli` absent, time span `2025-12-29T00:00:00.000Z .. 2026-12-08T18:00:00.000Z`; present categories `severeStorms: 3`, `volcanoes: 11`, `seaLakeIce: 14`; empty categories `drought`, `dustHaze`, `earthquakes`, `floods`, `landslides`, `manmade`, `snow`, `tempExtremes`, `waterColor`.
  - **Unverified at Runtime**: Android UI rendering of the `"Last NASA update"` row on device/emulator has not been verified at runtime.

## Map Detail Sheet Polish (Layer Labels & Release Time Formatting) (2026-12-09)

- **Scope & Behaviour**:
  - **Human layer labels (`MapScreen.kt`, `MapShareHelper.kt`)**: Added `resolveLayerLabelRes(layerId)` and updated `FeatureDetailContent`'s `Layer` row to resolve `MapLayer.labelRes` via `stringResource(...)` (matching the Layers sheet, event rows, and `formatEventShareText` which already resolves `resolveLayerLabel(context, feature.layer)`).
  - **Readable UTC timestamps (`MapShareHelper.kt`, `MapFilterAndShareTest.kt`)**: Updated `formatAbsoluteUtc` (used by `formatEventTimestamp` in the `Time (UTC)` detail row and share text) to format timestamps as `"EEE d MMM, HH:mm 'UTC'"` (for example `"Thu 15 Oct, 00:00 UTC"`) instead of `"yyyy-MM-dd HH:mm 'UTC'"`, falling back to `formatReadableIsoDateTime(..., includeIso = includeIso)` when `timeEpochMs <= 0L`. Verified with unit test `resolvesHumanLayerLabelsAndFormatsReleaseTimestamp`.
- **Verification**:
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 2m 32s`; JUnit XML `total=47, passed=47, skipped=0, failures=0, errors=0`; `:app:detekt` and `:app:lintVitalRelease` passed.
  - **Unverified at Runtime**: Detail sheet rendering and share sheet output on device/emulator have not been verified at runtime.

## UCDP Conflict Coverage Hardening (2026-12-09)

- **Scope & Behaviour**:
  - **Full-release / 25-page fetch & 250-event severity-first cap (`worker/src/conflict.ts`, `worker/src/index.ts`)**: Set `UCDP_PAGE_SIZE = 100`, `UCDP_MAX_PAGES_TO_FETCH = 25` (up to `2,500` events per poll, covering the full `26.0.10` release of `2,418` events within the 50-subrequest Free-plan limit), and `UCDP_CAP = 250` with fatalities-descending then recency-descending ranking. Removed the redundant `StartDate` filter and misleading 90-day wording, switched candidate probing to sequential `page=0` checks (`UCDP_TIMEOUT_MS = 8000`) with batched page fetches (`batchSize = 6`), and scheduled `pollConflictToKv` on `minute === 20 && hour % 6 === 4`.
  - **Android coverage line (`PointWeatherSheet.kt`, `strings.xml`, `M9TelemetryParserTest.kt`)**: Added `formatUcdpReleaseMonthYear` (`"26.0.10"` → `"October 2026"`) and a `detail_coverage` row in `FeatureLayerMetadataRows` (`"Deadliest events from UCDP's October 2026 release"`).
- **Verification**:
  - **Worker (`cd worker && npm run typecheck && npm test`)**: `Test Files 7 passed (7)`, `Tests 35 passed (35)`.
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 2m 30s`; JUnit XML `total=46, passed=46, skipped=0, failures=0, errors=0` (includes `formatUcdpReleaseMonthYear` test).
  - **Live Worker Deploy & Observability (`atlas-api`, Version ID `38cfcf09-bb17-4d88-ac23-7203d6eb23bf`)**:
    - `04:20:48Z` (`5,20,35,50 * * * *` cron): `outcome=ok`, `cpuTimeMs=61`, `wallTimeMs=1937` (zero `exceededCpu`).
    - Live `GET /v1/layers/conflict`: `250` features (`truncated: true`), time span `2026-10-01T00:00:00.000Z .. 2026-11-05T00:00:00.000Z`, fatalities `5640 .. 4`, `violenceType` in `['Non-state conflict', 'One-sided violence', 'State-based conflict']`, `datasetVersion: '26.0.10'`.
  - **Unverified at Runtime**: Android UI rendering of the coverage row on device/emulator has not been verified at runtime.

## UCDP Conflict Hardening (Version Discovery, Multi-Page Merge & Codebook Labels) (2026-12-09)

- **Scope & Behaviour**:
  - **Dynamic `gedevents` candidate version discovery (`worker/src/conflict.ts`, `worker/src/index.ts`)**: Added `buildCandidateVersionCandidates(now)` using UCDP's `YY.0.M` monthly candidate scheme, probing backwards from the current month (and falling back to `26.0.10`). Exposed the discovered version in each feature's `properties.meta.datasetVersion`.
  - **Multi-page fetch & merge (`UCDP_PAGES_TO_FETCH = 3`, `pagesize = 100`, `UCDP_CAP = 100`)**: `fetchUcdpLastPages` fetches up to the last 3 pages (filling partial final pages from earlier pages within the subrequest budget), `mergeUcdpRecords` merges and deduplicates by `id`, and `normalizeUcdpEvents` sorts by `best` fatalities descending then `date_end`/`date_start` recency descending before applying the 100-feature cap.
  - **UCDP codebook `type_of_violence` mapping**: `formatUcdpViolenceType` maps `1` → `"State-based conflict"`, `2` → `"Non-state conflict"`, `3` → `"One-sided violence"` (verified against `fixtures/ucdp_candidate_sample.json`).
  - **Android data-driven version display (`AtlasModels.kt`, `LayerFeatureEntity.kt`, `AtlasDatabase.kt`, `AppModule.kt`, `PointWeatherSheet.kt`, `MapScreen.kt`, `strings.xml`)**: Added `datasetVersion` to `MapFeature` and `LayerFeatureEntity` with Room `MIGRATION_3_4` (`version = 4`), and updated `FeatureLayerMetadataRows` to format `map_conflict_monthly_version_note` (`"Monthly dataset (UCDP GED Candidate %1$s, not live)"`) from `feature.datasetVersion` instead of hardcoding a version.
- **Verification**:
  - **Worker (`cd worker && npm run typecheck && npm test`)**: `Test Files 7 passed (7)`, `Tests 35 passed (35)` (including `worker/test/m9Sources.test.ts` on `fixtures/ucdp_candidate_sample.json`).
  - **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)**: `BUILD SUCCESSFUL in 2m 41s`; JUnit XML `total=46, passed=46, skipped=0, failures=0, errors=0`; `:app:detekt` and `:app:lintVitalRelease` passed.
  - **Live Worker Deploy & Observability (`atlas-api`)**:
    - Deployed `0033bce7-0ab4-4ff2-b756-cdfa640e4ca3` at `03:52:18Z`.
    - Observability at `03:55:34Z` (`0033bce7`, `25,55 * * * *` cron): `outcome=ok`, `cpuTimeMs=34`, `wallTimeMs=13767`.
    - Baseline before `0033bce7` (`0c393985`): `5,20,35,50 * * * *` `cpuTimeMs=9`, `wallTimeMs=386`; `*/15 * * * *` `cpuTimeMs=11`, `wallTimeMs=379`; `12,42 * * * *` `cpuTimeMs=14`, `wallTimeMs=5587`; `10,40 * * * *` `cpuTimeMs=10`, `wallTimeMs=1765`.
    - Note: `0033bce7` was deployed at `03:52:18Z`, so its `10,40 * * * *` (`hour % 6 === 0`) conflict cron tick has not yet executed as of `03:56Z` (next tick at `06:10Z`). Live `GET /v1/layers/conflict` returns `HTTP 200` with `datasetVersion: "26.0.10"`.
  - **Unverified at Runtime**: Android UI rendering and Room `MIGRATION_3_4` on device/emulator have not been verified at runtime.

## M9 UI Polish (Locale Dates, Layers Off State, Long-Press Pin & SWPC Key) (2026-12-09)

> **Status:** Implemented, Detekt-clean, unit-tested (`46` tests, `0` failures), and compiled into debug/release APKs; **unverified at runtime on an emulator or physical device**.

### What Was Implemented
- **Locale-Aware Short Dates (`M9Models.kt`, `PointWeatherSheet.kt`, `AlertsTelemetryCards.kt`, `FeedScreen.kt`, `MarketsScreen.kt`, `MapScreen.kt`):**
  - Added `formatShortLocalDate` (`"EEE d MMM"`, e.g. `"Wed 9 Dec"`) and `formatReadableIsoDateTime` (`"EEE d MMM, HH:mm 'UTC'"`) using the device locale (`Locale.getDefault()`), appending raw ISO only when `BuildConfig.DEBUG` is true.
  - Applied across Point Weather daily rows, Space Weather forecast, Tsunami bulletins, News Feed cards/details, Markets delayed banner, and Map `FeatureDetailContent` (`formatEventTimestamp`).
- **Layers Sheet Status (`MapScreen.kt`, `strings.xml`):**
  - Disabled layers now display `"Off"` (`R.string.map_layer_off`); `"Not synced"` (`R.string.map_not_synced`) is shown only when an enabled layer has no synced metadata.
- **Long-Press Pin (`MapLayerStyling.kt`, `MapLibreView.kt`, `MapScreen.kt`, `PointWeatherSheet.kt`):**
  - Added `SOURCE_LONG_PRESS_PIN` and `LAYER_LONG_PRESS_PIN` (`CircleLayer`) to render a visible accent marker at the long-pressed coordinate and clear it when `PointWeatherUiState` returns to `Hidden`, paired with TalkBack `contentDescription` (`R.string.weather_point_pin_desc`).
- **Space Weather Key (`AlertsTelemetryCards.kt`, `strings.xml`):**
  - Added `R.string.alerts_space_weather_key` explaining `Kp` (0–9, 5+ = storm) and `G`/`S`/`R` (0–5) scales.

### Build & Test Output
- **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`):** `BUILD SUCCESSFUL in 3m 14s`; `tests=46, failures=0, errors=0, skipped=0` (`M9TelemetryParserTest`: `4`).
- **Unverified at Runtime:** Updated date formatting, `"Off"` vs `"Not synced"` labels, visible long-press MapLibre pin lifecycle, and TalkBack traversal are **unverified at runtime**.

---

## M9 Conflict (UCDP GED Candidate 26.0.10) & Tsunami "Threat" Fixes (2026-12-08)

> **Status:** Worker deployed (`0c393985-a8b6-4ce6-8bca-6e2c9820abc3`), Worker tests passing (`7` files, `35` tests), Android Detekt/unit-tested/assembled (`46` tests, `0` failures); Android UI remains **unverified at runtime**. M6b (Flights) was not started.

### What Was Fixed & Verified
- **Conflict Layer (`worker/src/conflict.ts`, `worker/src/index.ts`, `MapFilterModels.kt`, `MapFilterRepository.kt`, `MapFilterSheet.kt`, `AtlasModels.kt`, `MapScreen.kt`):**
  - Switched UCDP endpoint from historical `gedevents/26.1` page 1 (2002 events) to the monthly **UCDP GED Candidate (`26.0.10`)** endpoint (`buildUcdpCandidateUrl`), fetching the latest candidate release pages (subsequently expanded in Conflict Coverage Hardening to cover the full release / up to 25 pages and capped at `250` deadliest events).
  - Built short readable titles (`"${violenceType}, ${country}: ${best} deaths"`, e.g. `"Armed conflict event, Yemen: 2 deaths"`), moved `source_headline` into `meta.sourceHeadline` (shown only in `FeatureDetailContent`), documented fatality severity mapping (`0`/unknown -> `1`, `1..9` -> `2`, `10..49` -> `3`, `50+` -> `4`), and removed unused `UCDP_SAMPLE_FALLBACK`.
  - Added `conflictTimeWindow` to Android DataStore map filters and surfaced the monthly cadence note (`"Monthly dataset (UCDP GED Candidate 26.0.10, not live)"`) in `FeatureDetailContent` and Settings About.
- **Tsunami `"Threat"` Classification (`worker/src/tsunami.ts`, `openapi.yaml`, `worker/test/m9Sources.test.ts`):**
  - Added `"threat"` to `TsunamiLevel` and `classifyTsunamiLevel` alongside `"warning"`, `"watch"`, and `"advisory"`, with unit test coverage.
- **Live Verification (`0c393985-a8b6-4ce6-8bca-6e2c9820abc3`, checked at `12:33Z`):**
  - `*/15 * * * *` (`12:30:27Z`): `cpuTimeMs: 22`, `wallTimeMs: 2644`, **0 `exceededCpu`**.
  - `GET /v1/tsunami`: `{"updatedAt":"2026-12-08T12:30:24.000Z","source":"NOAA Tsunami Warning Centers","informationalCount":2,"messages":[]}`.
  - `eonet` (`12:40Z`), `space_weather` (`12:50Z`), and `conflict` (`18:10Z`) had not yet reached their next scheduled UTC ticks at `12:33Z`.

### Build & Test Output
- **Worker (`cd worker && npm run typecheck && npm test`):** `Test Files 7 passed (7)`, `Tests 35 passed (35)`.
- **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`):** `BUILD SUCCESSFUL in 2m 53s`; `tests=46, failures=0, errors=0, skipped=0` (including `M9TelemetryParserTest`: `4`, `MapFilterAndShareTest`: `4`).

---

## M9a Data Fixes & M9b Verification (2026-12-08)

> **Status:** Worker M9a data fixes deployed (`e92ced23-1c4d-4862-8d95-92ad97b791a7`), Worker tests passing (`7` files, `34` tests), Android Detekt/unit-tested/assembled (`45` tests, `0` failures); Android UI remains **unverified at runtime**. M6b (Flights) was not started.

### What Was Fixed & Verified
- **EONET (`worker/src/eonet.ts`, `worker/test/m9Sources.test.ts`):**
  - Updated `EONET_EVENTS_URL` to query non-wildfire categories explicitly (`category=drought,dustHaze,earthquakes,floods,landslides,manmade,seaLakeIce,severeStorms,snow,tempExtremes,volcanoes,waterColor&limit=200`) verified against `eonet.gsfc.nasa.gov/api/v3/categories`, preventing 96+ wildfires from consuming the API page before filtering (live API check returned 68 non-wildfire events).
  - Kept `wildfires` exclusion, severity-first then recency sort, `MultiPolygon` centroid support, and `100`-feature cap; added test with 120 wildfires + real fixture events.
- **Space Weather (`worker/src/spaceWeather.ts`, `worker/src/index.ts`, `openapi.yaml`, `M9Models.kt`):**
  - Filtered `currentKp` to `observed` or `estimated` entries whose `time_tag` is `<= now` (keeping future slots in `forecast.kpNext`) so future estimated bins (e.g. `21:00Z` at `12:16Z`) are never shown as current.
  - Added `sourceTime` (`DateStamp + TimeStamp` from SWPC `noaa-scales.json`) and updated `pollSpaceWeatherToKv` so `updatedAt` always reflects the last successful Worker check (`48` writes/day max, within the `1,000/day` KV limit). Added fixed-clock unit test with real SWPC fixtures.
- **Tsunami (`worker/src/tsunami.ts`, `worker/src/index.ts`, `openapi.yaml`, `M9Models.kt`):**
  - Classified messages by `level` (`warning`, `watch`, `advisory`, `information`) and applied a `48h` recency cutoff for actionable `messages`, moving `Information` bulletins (such as Nov 30 / Dec 4 statements) into `informationalCount` so `messages: []` is the normal healthy state. Added unit tests.
- **`layer:conflict` Verification:**
  - Confirmed `UCDP_ACCESS_TOKEN` is set in Cloudflare Worker secrets (`npx wrangler secret list`) and live `GET /v1/layers/conflict` serves **100 real UCDP events** (`"source":"UCDP"`, `"isSample":false`, `updatedAt: 2026-12-08T06:10:18.461Z`).
- **Live Deploy & Pending Cron Ticks (`e92ced23-1c4d-4862-8d95-92ad97b791a7`, deployed `12:22:16Z`):**
  - Next scheduled UTC ticks (`12:30Z` `*/15`, `12:40Z` `10,40`, `12:50Z` `5,20,35,50`) will refresh KV for `tsunami`, `eonet`, and `space_weather`.

### Build & Test Output
- **Worker (`cd worker && npm run typecheck && npm test`):** `Test Files 7 passed (7)`, `Tests 34 passed (34)`.
- **Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`):** `BUILD SUCCESSFUL in 3m 39s`; `tests=45, failures=0, errors=0, skipped=0`.

---

## M9b: Android — EONET Layer, Space Weather & Tsunami Cards, Point Weather Long-Press (2026-12-08)

> **Status:** Implemented, Detekt-clean, unit-tested, and compiled into debug/release APKs; **unverified at runtime on an emulator or physical device**. M6b (Flights) was not started.

### What Was Implemented
- **M9a Pre-M9b Worker Follow-ups (`worker/src/eonet.ts`, `worker/test/m9Sources.test.ts`, `DECISIONS.md`, Version `038b0972-8178-4d8b-afd4-d993e4179875`):**
  - Sorted EONET events by severity descending then recency descending before applying the `100`-event cap so `seaLakeIce` events cannot crowd out `volcanoes` or `severeStorms`; added `MultiPolygon` centroid support and unit tests (`7` files, `34` tests passing).
  - Documented in `DECISIONS.md` that `GET /v1/weather/point` is public/unauthenticated and recommended a Cloudflare WAF per-IP rate-limiting rule (e.g. `30 req/min/IP`) alongside `0.1°` rounding and the 10-minute edge cache.
  - **Live Post-Deploy Observability (`038b0972-8178-4d8b-afd4-d993e4179875`, checked at `04:26Z`):**
    - `5,20,35,50 * * * *` (`04:20:47Z`, includes `space_weather` + `weather_alerts`): `cpuTimeMs: 10`, `wallTimeMs: 174`, **0 `exceededCpu`**.
    - `25,55 * * * *` (`04:25:33Z`): `cpuTimeMs: 16`, `wallTimeMs: 12240`, **0 `exceededCpu`**.
    - `*/15 * * * *` (`04:30Z`) and `10,40 * * * *` (`04:40Z`) had not yet reached their next scheduled UTC ticks at `04:26Z`.
- **`MapLayer.EONET` (`MapViewModel.kt`, `Tokens.kt`, `MapLayerStyling.kt`, `MapScreen.kt`, `MapPanelActions.kt`, `MapFilterModels.kt`, `MapFilterRepository.kt`, `MapFilterSheet.kt`, `AtlasModels.kt`, `AlertPreferences.kt`):**
  - Added `MapLayer.EONET` (`id = "eonet"`) with distinct emerald color tokens (`LayerEonet` / `LayerEonetStroke`), distinct cluster offset (`-12f, -14f`), legend swatch, `Layers` sheet toggle, keyboard shortcut (`Key.Seven`), `eonetTimeWindow` DataStore filter, `categoryTitle` detail row (`DetailRow`), and consistent `AlertLayer.EONET` entry in alerts preferences.
- **Space Weather & Tsunami Cards (`DESIGN_SPEC.md`, `M9Models.kt`, `AtlasApiClient.kt`, `TelemetryStatusRepository.kt`, `AlertsViewModel.kt`, `AlertsTelemetryCards.kt`, `AlertsScreen.kt`, `MapScreen.kt`):**
  - Documented Section 5 placement in `DESIGN_SPEC.md`: Space Weather status card (`Kp` index, NOAA `G`/`S`/`R` scale badges, 3-day outlook) and Tsunami status card (`"No active tsunami messages"` empty state or active bulletins) at the top of `AlertsScreen`, plus a conditional `TsunamiAlertBanner` in `MapTopOverlay` only when active messages exist.
- **Point Weather on Map Long-Press (`MapLibreView.kt`, `PointWeatherSheet.kt`, `MapViewModel.kt`, `MapScreen.kt`):**
  - Wired `MapLibreMap.OnMapLongClickListener` (separate from `OnMapClickListener` so dot/cluster taps are unaffected) to fetch `GET /v1/weather/point` once per long press, respecting `UnitsPreference` (`Metric` / `Imperial`), with loading, error + retry, offline state, and Open-Meteo CC BY 4.0 attribution in `ModalBottomSheet` (Compact), `360dp` side pane (Medium/Expanded), or bottom pane (Tabletop).
- **About & Attributions (`strings.xml`, `SettingsScreen.kt`):**
  - Added NASA EONET v3, NOAA SWPC & Tsunami Warning Centers, and Open-Meteo (CC BY 4.0) credits.

### Build, Test, and Lint Output

#### Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 2m 6s
109 actionable tasks: 21 executed, 88 up-to-date
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `AlertEvaluatorTest`: `tests=4, failures=0, errors=0, skipped=0`
  - `MapFilterAndShareTest`: `tests=4, failures=0, errors=0, skipped=0`
  - `EarthquakeParserTest`: `tests=2, failures=0, errors=0, skipped=0`
  - `M9TelemetryParserTest`: `tests=3, failures=0, errors=0, skipped=0`
  - `MarketsParserTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `NewsParserTest`: `tests=3, failures=0, errors=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failures=0, errors=0, skipped=0`
  - `AlertsViewModelTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `FeedViewModelTest`: `tests=7, failures=0, errors=0, skipped=0`
  - `MapTapClassificationTest`: `tests=6, failures=0, errors=0, skipped=0`
  - `MapViewModelTest`: `tests=6, failures=0, errors=0, skipped=0`
  - `MarketsPriceFormatTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `MarketsViewModelTest`: `tests=2, failures=0, errors=0, skipped=0`
  - `SettingsViewModelTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failures=0, errors=0, skipped=0`
  - **Total:** `tests=45, failures=0, errors=0, skipped=0`

### Unverified at Runtime
- Live `MapLibreMap` long-press gesture, EONET circle/cluster layer rendering, `AlertsScreen` Space Weather & Tsunami cards, `PointWeatherSheet` across Compact/Medium/Expanded/Tabletop layouts, and TalkBack traversal are **unverified at runtime** (no emulator or physical device run).

---

## M9a: Worker — NASA EONET, NOAA SWPC Space Weather, NOAA Tsunami & Open-Meteo Point Proxy (2026-12-08)

> **Status:** Implemented, typechecked, unit/contract-tested with real saved fixtures, and deployed to `atlas-api.mizanmuhammad20.workers.dev` (Version `71bc5d5e-b06a-4e2f-9c39-caa5f9798a2b`). M9b (Android) and M6b (Flights) were not started.

### What Was Implemented
- **Verified Official Sources & Real Fixtures (`fixtures/`):**
  - **NASA EONET v3 (`fixtures/nasa_eonet_events.json`):** `https://eonet.gsfc.nasa.gov/api/v3/events?status=open&limit=100` (US Government / NASA public domain, no API key required).
  - **NOAA SWPC (`fixtures/swpc_noaa_scales.json`, `fixtures/swpc_kp_forecast.json`, `fixtures/swpc_kp_index.json`):** `services.swpc.noaa.gov/products/noaa-scales.json` & `noaa-planetary-k-index-forecast.json` (US Government public domain, no API key required).
  - **NOAA Tsunami Warning Centers (`fixtures/tsunami_paaq_atom.xml`, `fixtures/tsunami_pheb_atom.xml`):** `tsunami.gov/events/xml/PAAQAtom.xml` (NTWC) & `PHEBAtom.xml` (PTWC) (US Government public domain, no API key required).
  - **Open-Meteo (`fixtures/open_meteo_point_forecast.json`):** `api.open-meteo.com/v1/forecast` (CC BY 4.0 for non-commercial use, no API key required).
- **Worker Endpoints & Modules (`worker/src/`):**
  - `GET /v1/layers/eonet` (`worker/src/eonet.ts`): Normalizes EONET v3 events with documented `0..4` severity mapping, excludes `wildfires` category to avoid duplicating NASA FIRMS, caps at `100` features, `AbortSignal.timeout(5000)`, polled hourly at `:40` on `10,40 * * * *`.
  - `GET /v1/space-weather` (`worker/src/spaceWeather.ts`): Status object with current Kp, NOAA G/S/R scales, and 3-day / next-Kp forecast; `AbortSignal.timeout(5000)`, polled every 30m at `:20,:50` on `5,20,35,50 * * * *` with ETag change-only KV writes.
  - `GET /v1/tsunami` (`worker/src/tsunami.ts`): Active NTWC + PTWC Atom messages (type, region, time, center, URL, and `lat`/`lon` only when present in `<geo:lat>`/`<geo:long>` or `<georss:point>`); empty feed returns healthy `200 OK` (`messages: []`); `AbortSignal.timeout(5000)`, polled every 15m on `*/15 * * * *` with ETag change-only KV writes.
  - `GET /v1/weather/point?lat=&lon=&units=metric|imperial` (`worker/src/weatherPoint.ts`): Rounds `lat`/`lon` to `0.1°`, uses `caches.default` (`Cache-Control: public, max-age=600`), **0 KV writes**, `AbortSignal.timeout(5000)`, returns current conditions + 3-day daily forecast with Open-Meteo CC BY 4.0 attribution.
- **Contracts & Docs:** Updated `openapi.yaml`, `worker/test/manifest.contract.test.ts`, `worker/test/m9Sources.test.ts`, `ATTRIBUTION.md`, and `DECISIONS.md`.

### KV Writes-Per-Day Budget (Workers Free Plan: 1,000 writes/day limit)
| Job | Trigger & Gating | Polls/day | Max KV Writes/day | Steady-State Notes |
|---|---|---|---|---|
| `earthquakes` | `*/15 * * * *` | 96 | 96 | ETag/collection-hash skip-if-unchanged |
| `weather_alerts` | `5,20,35,50 * * * *` | 96 | 96 | ETag/collection-hash skip-if-unchanged |
| `tsunami` (M9a) | `*/15 * * * *` | 96 | 96 | ETag skip-if-unchanged (~0–4 typical/day) |
| `outages` | `*/15 * * * *` (`:00,:30`) | 48 | 48 | ETag skip-if-unchanged |
| `markets` | `5,20,35,50 * * * *` (`:05,:35`) | 48 | 48 | Delayed daily/EOD reference |
| `space_weather` (M9a) | `5,20,35,50 * * * *` (`:20,:50`) | 48 | 48 | ETag skip-if-unchanged (~16–48 typical/day) |
| `disasters` | `10,40 * * * *` | 48 | 48 | ETag skip-if-unchanged |
| `eonet` (M9a) | `10,40 * * * *` (`:40`) | 24 | 24 | ETag skip-if-unchanged (~4–24 typical/day) |
| `news` | `25,55 * * * *` | 48 | 48 | 48h rolling merge |
| `wildfires` | `12,42 * * * *` | 48 | 48 | Regional rotation + ETag skip-if-unchanged |
| `conflict` | `10,40 * * * *` (`:10`, `hour%6==0`) | 4 | 4 | ETag skip-if-unchanged |
| `weather/point` (M9a) | On-demand HTTP | — | **0** | Edge cache (`caches.default`, 10 min) only |
| **Total** | **5 existing cron triggers** | **604** | **604 max** | **~250–350 typical/day (< 1,000/day limit)** |

### Build, Test, and Live Deployment Output
- **Worker (`cd worker && npm run typecheck && npm test`):**
  - `Test Files 7 passed (7)`, `Tests 33 passed (33)` (`earthquakes.test.ts` 5, `m2Layers.test.ts` 6, `news.test.ts` 8, `m9Sources.test.ts` 5, `flightsSpike.test.ts` 2, `manifest.contract.test.ts` 3, `m5Sources.test.ts` 4).
- **Live Deployed Worker (`https://atlas-api.mizanmuhammad20.workers.dev`, Version `71bc5d5e-b06a-4e2f-9c39-caa5f9798a2b`):**
  - `GET /v1/manifest`: `HTTP 200`, `cpuTimeMs: 8`, `wallTimeMs: 224` (7 layers including `eonet`)
  - `GET /v1/layers/eonet`: `HTTP 200`, empty `FeatureCollection` pending `:40` cron tick
  - `GET /v1/space-weather`: `HTTP 200`, `cpuTimeMs: 1`, `wallTimeMs: 207` (healthy default pending `:20`/`:50` cron tick)
  - `GET /v1/tsunami`: `HTTP 200`, `cpuTimeMs: 0`, `wallTimeMs: 162` (healthy empty `messages: []` pending `*/15` cron tick)
  - `GET /v1/weather/point?lat=35.68&lon=139.74&units=metric`: `HTTP 200`, `cpuTimeMs: 2`, `wallTimeMs: 840`, rounded to `35.7, 139.7`, `Cache-Control: public, max-age=600`
  - `GET /v1/weather/point?lat=35.68&lon=139.74&units=imperial`: `HTTP 200`, `67.4 °F`, `6.2 mp/h`
  - **Observability:** **0 `exceededCpu` errors**. Note: piggybacked cron ticks (`:20`, `:30`, `:40`) had not yet fired after deploy at the time of inspection.

---

## M8 Map Filters, Event List, Event Share & Map Snapshot Sharing (2026-12-08)

> **Status:** Implemented, Detekt-clean, unit-tested, and compiled into debug/release APKs; **unverified at runtime on an emulator or physical device**.

### What Was Implemented
- **Docs Link Fix (`M6_PLAN.md`, `DECISIONS.md`):**
  - Updated the `adsb.lol` adhoc API key URL to `https://www.adsb.lol/mmb`. (`M6b` was not started while the key is pending.)
- **Time & Size Filters (`MapFilterModels.kt`, `MapFilterRepository.kt`, `MapFilterSheet.kt`, `AppModule.kt`, `MapViewModel.kt`):**
  - On-device filtering over cached features using `MapTimeWindow` (`1h`, `24h`, `7d`, `All`) for earthquakes, wildfires, and disasters, plus minimum magnitude (`All`, `2.5+`, `4.5+`, `6.0+`) for earthquakes.
  - Persisted via Jetpack DataStore (`atlas_map_filters`), evaluated in `MapViewModel.uiState` on `@Named("defaultDispatcher")` (`Dispatchers.Default`), and re-evaluated every `60_000L` ms via `@Named("mapClockTicker")` while `uiState` is subscribed.
- **Top Overlay & Filtered Events List (`MapScreen.kt`, `MapPanelActions.kt`, `MapEventListSheet.kt`):**
  - Kept layer toggles first in `LayerChipBar` (followed by `Legend` and freshness/refresh), and moved `Layers`, `Filters`, `Events (N)`, and `Share map` into a single pinned `48dp` `MapActionsButton` (`FilledTonalIconButton` + `DropdownMenu`) on the trailing edge of `MapTopOverlay`.
  - Renamed the list header to `Filtered events (%1$d)` to reflect all enabled and filtered events. Event rows use localized human layer labels and relative + absolute UTC timestamps (`"2 h ago (2026-12-08 01:25 UTC)"`).
  - Shown as a modal bottom sheet on Compact widths, side pane on Medium/Expanded widths, and bottom pane in tabletop posture; tapping an item flies the single `MapView` instance to it and opens its detail sheet.
- **Event & Map Snapshot Sharing (`MapShareHelper.kt`, `MapLibreView.kt`, `strings.xml`, `file_paths.xml`, `AndroidManifest.xml`):**
  - **Share event:** Uses string resources (`map_share_severity_line`, `map_share_magnitude_suffix`, `map_share_time_line`, `map_share_source_line`, `map_share_coordinates_line`), human layer labels, and relative + absolute UTC timestamps via `Intent.ACTION_SEND`.
  - **Map screenshot sharing:** Triggers `MapLibreMap.snapshot`, composites `OpenFreeMap © OpenMapTiles • Data © OpenStreetMap contributors • USGS, FIRMS, GDACS, NWS, IODA` (matching OpenFreeMap & OpenStreetMap attribution requirements, also updated in About `about_source_openfreemap`), deletes stale files in `cacheDir/shared` before writing the new PNG, and shares via `FileProvider` (`${applicationId}.fileprovider`).

### Build, Test, and Lint Output

#### Android (`./gradlew :app:detekt :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 2m 38s
109 actionable tasks: 50 executed, 59 up-to-date
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `AlertEvaluatorTest`: `tests=4, failures=0, errors=0, skipped=0`
  - `MapFilterAndShareTest`: `tests=4, failures=0, errors=0, skipped=0`
  - `EarthquakeParserTest`: `tests=2, failures=0, errors=0, skipped=0`
  - `MarketsParserTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `NewsParserTest`: `tests=3, failures=0, errors=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failures=0, errors=0, skipped=0`
  - `AlertsViewModelTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `FeedViewModelTest`: `tests=7, failures=0, errors=0, skipped=0`
  - `MapTapClassificationTest`: `tests=5, failures=0, errors=0, skipped=0`
  - `MapViewModelTest`: `tests=5, failures=0, errors=0, skipped=0`
  - `MarketsPriceFormatTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `MarketsViewModelTest`: `tests=2, failures=0, errors=0, skipped=0`
  - `SettingsViewModelTest`: `tests=1, failures=0, errors=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failures=0, errors=0, skipped=0`
  - **Total:** `tests=40, failures=0, errors=0, skipped=0`

### Unverified at Runtime
- Live `MapLibreMap.snapshot` capture, `FileProvider` share sheet chooser intents, DataStore filter persistence across process restarts, TalkBack traversal, and adaptive layout transitions across Compact/Medium/Expanded/Tabletop widths are **unverified at runtime** (no emulator or physical device run).

---

## M6a Flights Provider Spike & `airplanes.live` Evaluation (2026-12-08)

- **Endpoint:** `GET /v1/flights/spike` (protected by `x-atlas-spike-secret` matching `FLIGHTS_SPIKE_SECRET`, `Cache-Control: public, max-age=30` via `caches.default`, `AbortSignal.timeout(5000)` on all outbound calls; to be removed once M6a is closed).
- **Live Deployed Worker Results (`0e8f1413-e026-4bbd-863b-a51028910353`, `?lat=51.5&lon=-0.1&distNm=100`):**
  - Unauthenticated request: `HTTP 401` (`{"error":"unauthorized","message":"Missing or invalid spike secret"}`).
  - **`adsb.lol` (keyless):** `status: 429` (`ok: false`, `wallMs: 1046 ms`), `x-ratelimit-limit: 500, 500;w=86400`, **`x-ratelimit-remaining: 0`**, `x-ratelimit-reset: 74132` *(shared Cloudflare egress IP exhausted; earlier run on `2026-12-07` had `status: 200`, `264` aircraft, `x-ratelimit-remaining: 90`, Worker `cpuMs: 5`)*.
  - **`airplanes.live` (keyless):** `status: 403` (`ok: false`, `wallMs: 48 ms`), `error: {"error": "Please visit https://airplanes.live/api-plans"}` *(requires paid plan starting at `$25/mo` non-commercial / `$125/mo` commercial; not viable as a free fallback)*.
  - **`opensky`:** Removed after returning `HTTP 522` (`19,571 ms` timeout) from Cloudflare Workers.
- **Worker Tests:** `cd worker && npm run typecheck && npm test` passed (`6 passed (6)` files, `27 passed (27)` tests).

---

## M6a Flights Provider Spike (Deployed Worker Verification)

- **Endpoint:** `GET /v1/flights/spike` (now protected by `x-atlas-spike-secret` matching Worker secret `FLIGHTS_SPIKE_SECRET`, `Cache-Control: public, max-age=30` via `caches.default`, `4s` upstream timeout; to be removed once M6a is reviewed).
- **Live Deployed Worker Results (`GET /v1/flights/spike?lat=51.5&lon=-0.1&distNm=100`):**
  - **Worker Observability CPU:** **`cpuMs: 5`**, `wallMs: 19571`
  - **`adsb.lol` (keyless):** `status: 200`, `count: 264` aircraft, `wallMs: 1591 ms` (`x-envoy-upstream-service-time: 5`), `x-ratelimit-limit: 500, 500;w=86400`, **`x-ratelimit-remaining: 90`**, `x-ratelimit-reset: 40780` (confirms shared Cloudflare egress IP usage).
  - **`opensky` (anonymous):** `status: 522` (`error code: 522`), `count: 0`, `wallMs: 19571 ms`, `rateLimitHeaders: {}`.
- **Worker Tests:** `cd worker && npm run typecheck && npm test` (`6 passed (6)` files, `27 passed (27)` tests).

---

## Single-Tap Cluster Expansion & Co-Located Cluster Sheet (Unverified at Runtime)

> **Status:** Implemented, Detekt/unit-tested, and compiled into debug/release APKs; **unverified at runtime on a physical device**.

### Changes Implemented (`MapLibreView.kt`, `MapViewModel.kt`, `MapScreen.kt`, `MapClusterSheet.kt`, `MapTapClassificationTest.kt`)
1. **Per-layer source resolution & expansion zoom:**
   - Updated `configureInitialMap` click listener to query unclustered layers first, then query each `MapLayer`'s cluster layers independently so the matching `GeoJsonSource` (`sourceId(layer)`) is resolved directly.
   - Calls `source.getClusterExpansionZoom(hit)` off the main thread (`Dispatchers.Default`) and animates the camera to the cluster's own `hit.geometry()` `Point` at `(expansionZoom + 0.5).coerceAtMost(map.maxZoomLevel)` using `Motion.STANDARD_MS` (or `1ms` when reduced motion is enabled).
2. **Co-located / un-splittable cluster leaves sheet:**
   - Calls `source.getClusterLeaves(hit, 50L, 0L)` off the main thread; when `leavesShareCoordinates` is true or `expansionZoom` exceeds `CLUSTER_MAX_ZOOM` (`14`) / `map.maxZoomLevel`, opens `MapCompactClusterSheet` (compact) or `ClusterLeavesContent` (side/tabletop pane) listing the cluster's items; tapping any item opens its detail sheet.
3. **Unit tests (`MapTapClassificationTest.kt`):**
   - Added tests for `resolveClusterTapOutcome` (expansion + `0.5` margin, `mapMaxZoom` clamp, shared-coordinate fallback, exceeded/null expansion zoom fallback) and `leavesShareCoordinates`.

---

## Real-Device UI Review Fixes & Map Cluster Overlap Options (Unverified at Runtime)

> **Status:** Code, Detekt, unit tests, and debug/release APK builds verified locally; **all UI layout, inset, Vico chart, and dialog changes are unverified at runtime** (no device attached).

### 1. Insets, Top App Bars & Bottom Nav Clearance (`Feed`, `Markets`, `Alerts`, `Settings`)
- Added shared `AtlasTopBar` (`TopAppBar` with `WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)`) and `atlasListContentPadding()` (`navigationBars` bottom + `AtlasSpacing.lg`) in `AtlasTopBar.kt`.
- Applied `AtlasTopBar`, horizontal `safeDrawing` insets, and `atlasListContentPadding()` across `MarketsScreen.kt`, `AlertsScreen.kt`, `FeedScreen.kt` (also setting `windowInsets = WindowInsets(0)` on `FeedSearchHeader`'s `SearchBar` to avoid double top padding), and `SettingsScreen.kt`.
- Added simulated-insets `@Preview` composables to `MarketsScreen.kt`, `AlertsScreen.kt`, `FeedScreen.kt`, and `SettingsScreen.kt`.

### 2. Markets (`MarketsScreen.kt`, `MarketsPriceFormatTest.kt`)
- Configured Vico `rememberLineCartesianLayer(rangeProvider = CartesianLayerRangeProvider.auto())` so sparklines auto-range to each series' min/max instead of zero.
- Preserved `Modifier.height(AtlasSpacing.marketChartHeight)` (`88.dp`) and `Modifier.wrapContentHeight()` on `MarketSeriesCard`.
- Added `formatMarketPrice`: 4 decimal places for FX, 2 decimal places for JPY (`USD/JPY`) and non-FX (`INDEX`, `COMMODITY`, `MACRO`), unit-tested in `MarketsPriceFormatTest`.
- Verified live `GET /v1/markets`: all 12 series (`USD/EUR`, `USD/GBP`, `USD/JPY`, `USD/CHF`, `USD/CNY`, `USD/INR`, `SP500`, `VIX`, `WTI`, `BRENT`, `US10Y`, `US2Y`) contain **30 points** each.

### 3. Alerts (`AlertsScreen.kt`)
- Replaced `"Check now"` `OutlinedButton` with `FilledTonalButton`.
- Replaced threshold `FilterChip`s with `SingleChoiceSegmentedButtonRow` + `SegmentedButton` (`primaryContainer` / `onPrimaryContainer` active highlight).
- Replaced `-` / `+` quiet hours buttons with `QuietHourPickerRow` (`48.dp` min touch target) opening Material 3 `TimePicker` dialogs (`QuietHourTimePickerDialog`).

### 4. Map: Overlapping Multi-Layer Clusters — **Option B Implemented (Unverified at Runtime)**
- **Decision:** User selected **Option B** (per-layer clustered sources with screen-space offsets).
- **Implementation (`MapLayerStyling.kt`, `MapTapClassificationTest.kt`):**
  - Added distinct `clusterOffset` coordinates (`14dp` hexagonal ring) to `visualSpecFor(layer)` and applied `PropertyFactory.circleTranslate` to `atlas-cluster-*` and `PropertyFactory.textTranslate` to `atlas-cluster-count-*` so each layer's cluster circle and count label offset together without losing per-layer color identity.
  - Verified all 6 layers have distinct `clusterOffset` and `clusterColor` values in `MapTapClassificationTest`.
- **Legend:** `SeverityLegendCard` in `MapScreen.kt` (opened via the `Legend` chip) displays both the 6 layer swatches (`Clusters & rings = layer color`) and `S0`–`S4` badges (`Dot fill = severity (S0–S4)`).

---

## Map Visual Clarity, Basemap Contrast & Material Theme Polish

### 1. Root Cause of Missing Markers & Diagnostic Findings
- **Confirmed on device:** Map markers and clusters now render after commit `946ba90`.
- **Root causes fixed in `946ba90`:**
  1. `Expression.match` on `"severity"` in `ensureUnclusteredLayerFor` (which required exact type/label equality and could fall back to MapLibre's default `#000000` black circles on mismatch/missing property) — replaced with `Expression.step` over `Expression.coalesce(Expression.toNumber(Expression.get("severity")), Expression.literal(0))` plus safe visible scalar defaults (`AtlasColors.DarkPrimary`, `6f`).
  2. Missing `text-font` on cluster-count `SymbolLayer`s against OpenFreeMap's `fonts/{fontstack}/{range}.pbf` — fixed by setting `PropertyFactory.textFont(arrayOf("Noto Sans Regular"))`.
- **What each diagnostic change reveals (in `MapLibreView.kt`, preserved in release via `proguard-rules.pro`):**
  - `try/catch` around `ensureAllMapLayers(style)` + `Log.e("AtlasMap", ...)` + `style.sources.size` / `style.layers.size` log: proves whether custom sources (`6` layer sources + `atlas-selected-source`) and layers (`31` layers) were added without throwing.
  - Per-layer `setGeoJson` log (`layer`, `enabled`, `count`, `sourcePresent`): confirms non-empty FeatureCollections are bound to existing sources.
  - `MapView` listeners (`onDidFailLoadingMap`, `onDidFinishLoadingStyle`, `onDidFinishRenderingMap`, `onShaderCompileFailed`, `onStyleImageMissing`): surfaces style/tile network failures, GPU shader compile errors, or missing sprites/glyphs. *(Device Logcat output was not captured in this environment; user confirmed markers render on device.)*

### 2. Visual Distinction, Non-Severity Clusters & Legend (`MapLayerStyling.kt`, `Tokens.kt`, `MapScreen.kt`)
- **Clusters colored strictly by layer (never severity):**
  - `EARTHQUAKES`: Sky Cyan (`#38BDF8`)
  - `WILDFIRES`: Warm Amber/Flame (`#FB923C`)
  - `DISASTERS`: Coral/Crimson (`#F43F5E`)
  - `WEATHER_ALERTS`: Cobalt/Indigo (`#6366F1`)
  - `CONFLICT`: Magenta (`#D946EF`)
  - `OUTAGES`: Teal (`#14B8A6`)
  - Cluster radius encodes count band (`>=50`: `22f`, `10..49`: `18f`, `<10`: `15f`).
- **Individual points:** Keep severity fill (`Severity0`–`Severity4`) and severity-scaled radius, surrounded by a `2.25`–`2.5f` ring in their layer's color family.
- **Legend (`SeverityLegendCard` in `MapScreen.kt`):** Explains both layer color swatches (`Clusters & rings = layer color`) and dot severity (`Dot fill = severity (S0–S4)`).

### 3. Dark & Light Basemap Contrast (`MapLayerStyling.kt`)
- Inspected `fixtures/openfreemap_dark.json` (`background`: `rgb(12,12,12)`, `water`: `rgb(27,27,29)`, `place_country_*`: `rgb(101,101,101)`).
- Added `applyBasemapContrast(style, darkTheme)`:
  - **Dark:** Lifts `background` land to `#182028`, deepens `water` to `#0A1118` and `waterway` to `#101D2A`, lifts `boundary_country_*` to `#4D5F70`, and lifts `place_country_*` labels to `#D5DEE8` with `#0A1118` halo.
  - **Light (`positron`):** Keeps high-contrast land/water and sharpens `label_country_1..3` to `#111827` with white halo.

### 4. Explicit Material 3 Colour Roles (`Tokens.kt`, `AtlasApp.kt`, `MapScreen.kt`)
- Explicitly populated `primaryContainer`, `onPrimaryContainer`, `secondary`, `onSecondary`, `secondaryContainer`, `onSecondaryContainer`, `tertiary`, `onTertiary`, `tertiaryContainer`, `onTertiaryContainer`, `surfaceTint`, `surfaceContainerLowest..Highest`, `outlineVariant`, `errorContainer`, and `onErrorContainer` in both `AtlasDarkColorScheme` and `AtlasLightColorScheme`.
- Explicitly styled `NavigationSuiteDefaults.colors(...)` / `NavigationSuiteDefaults.itemColors(...)` (selected indicator = `primaryContainer`) in `AtlasApp.kt` and `SmallFloatingActionButton` (`primaryContainer` / `onPrimaryContainer`) in `MapScreen.kt`.

### 5. Cluster Tap & Single-Dot Tap
- `classifyMapTap` in `MapLibreView.kt` routes `point_count` hits to `MapTapAction.ZoomCluster` (`zoom + 2.0`, capped at `14.0`) and unclustered `id` hits to `MapTapAction.OpenFeature(id)` (opening the detail sheet).
- Verified via JVM unit test (`MapTapClassificationTest`); **unverified at runtime on a physical device**.

---

## Map Rendering Diagnostics & Defensive Fixes (Awaiting Real-Device Verification)

> **Status:** Diagnostics and defensive fixes added in `MapLibreView.kt` and `proguard-rules.pro`. **Not claimed fixed** — awaiting real-device Logcat (`adb logcat -s AtlasMap`) and visual verification.

### Changes Implemented
1. **Diagnostics & Release Log Retention (`MapLibreView.kt`, `proguard-rules.pro`):**
   - Wrapped `ensureAllMapLayers(style)` in `try/catch` with `Log.e("AtlasMap", ...)` and logged `style.uri`, `style.sources.size`, and `style.layers.size` immediately after.
   - Logged per-layer `setGeoJson` feature counts (`layer`, `enabled`, `count`, `sourcePresent`) in `MapLibreSourceEffects`.
   - Attached `MapView` listeners (`onDidFailLoadingMap`, `onDidFinishLoadingStyle`, `onDidFinishRenderingMap`, `onShaderCompileFailed`, `onStyleImageMissing`) logging under tag `"AtlasMap"`.
   - Added `-keep class android.util.Log { *; }` in `app/proguard-rules.pro` so diagnostic logs are not stripped in release builds.
2. **Cluster Count Font (`MapLibreView.kt`):**
   - Checked `fixtures/openfreemap_dark.json` (`Noto Sans Regular`) and `fixtures/openfreemap_positron.json` (`Noto Sans Regular`, `Noto Sans Bold`, `Noto Sans Italic`), both using `https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf`.
   - Set `PropertyFactory.textFont(arrayOf("Noto Sans Regular"))` on every cluster-count `SymbolLayer`.
3. **Safe Circle Defaults & Severity Expression (`MapLibreView.kt`):**
   - Applied safe visible scalar defaults (`circleColor = AtlasColors.DarkPrimary`, `circleRadius = 6f`) before applying expressions so an expression failure cannot fall back to MapLibre's default `#000000` black circles.
   - Replaced `Expression.match` on `severity` with `Expression.step` over `Expression.coalesce(Expression.toNumber(Expression.get("severity")), Expression.literal(0))`, wrapped in `try/catch` with `Log.e("AtlasMap", ...)`.

### Ranked Suspects for Missing Dots / Clusters on Device
1. **`Expression.match` type/missing-property mismatch on `severity`:** `match` requires exact type and label equality (`0` int vs `0.0` double vs missing `null`); if rejected or unmatched, MapLibre can fall back to `#000000` black circles (invisible against the dark basemap) or fail layer evaluation.
2. **`SymbolLayer` missing `text-font` on `atlas-cluster-count-*`:** With clustering enabled (`cluster = true`), zoomed-out world views group most points into clusters; omitting `textFont` on a `SymbolLayer` against OpenFreeMap's `fonts/{fontstack}/{range}.pbf` can cause glyph/style errors or missing cluster labels.
3. **Silent exception in `ensureAllMapLayers(style)`:** Previously unwrapped inside the async `setStyle` callback, so any exception adding a source, filter, or layer would abort remaining layers silently with zero Logcat output.
4. **`setStyle` vs `MapLibreSourceEffects` / `darkTheme` race:** `SettingsRepository.settings` (DataStore) loads asynchronously on startup; if `darkTheme` flips after initial composition, `map.setStyle(...)` runs a second time while `previousEnabled` already holds `enabledLayers`, or `setGeoJson` may target a style being replaced.
5. **Layer fade-in `Animatable(0f)` or `MapView` GPU/shader/style load failure:** If `onDidFailLoadingMap`, `onShaderCompileFailed`, or a cancelled fade-in coroutine leaves `circleOpacity` at `0f`, dots would be invisible (`adb logcat -s AtlasMap` will surface this immediately).

---

## Pre-Device Fixes: Wildfires Retention & IODA Outages Query

### 1. Wildfires Drop (`535 → 45` items, `1 ms` CPU runs)
- **Root cause (`worker/src/wildfires.ts`):**
  - Live `/v1/layers/wildfires` contained only `45` features, all with `regionSlot: "europe_africa"` and timestamps `00:34Z–00:47Z` (`2026-12-03`). At `01:13Z–03:13Z`, `MODIS_NRT/.../1` returned `0` rows for the other 3 regional slots (early UTC day / swath latency, yielding `1–3 ms` CPU runs), and `mergeRegionalWildfires` had `if (existingSlot === regionSlotId) continue;`, which deleted all earlier `< 24h` features for each polled region whenever FIRMS returned empty or partial swaths.
- **Fix & Regression Test:**
  - Updated `mergeRegionalWildfires` in `worker/src/wildfires.ts` to retain all existing `< 24h` features across all regions (including `regionSlotId`) while still pruning features `>= 24h` old and deduplicating by feature `id`.
  - Added regression test in `worker/test/m2Layers.test.ts` verifying `< 24h` retention on empty/partial FIRMS responses and `>= 24h` pruning.

### 2. Outages Never Written (`updatedAt: null`)
- **Root cause (`worker/src/outages.ts`):**
  - Calling `https://api.ioda.inetintel.cc.gatech.edu/v2/outages/alerts?limit=50` without `from`/`until` returned `HTTP 400 Bad Request` (`{"error":"'from' timestamp must be set"}`), confirmed in Cloudflare Observability logs (`[cron:outages] upstream HTTP 400 Bad Request`). By contrast, `fixtures/ioda_alerts.json` used a 24-hour Unix-second window (`from` / `until`, `86400s` apart). Calling live IODA with `?from=<now-86400>&until=<now>&limit=50` returned `HTTP 200 OK` with 50 alert records.
- **Fix & Test:**
  - Replaced static `IODA_ALERTS_URL` with `buildIodaAlertsUrl(now, 86400, 50)` in `worker/src/outages.ts`, wired `scheduledDate` into `pollOutagesToKv` in `worker/src/index.ts`, and added `attrs.country_code` fallback in `resolveOutageCoordinates`.
  - Added URL window + `/v1/layers/outages` KV persistence tests in `worker/test/m5Sources.test.ts`.

### 3. README Release Signing & Sideloading (`README.md`)
- Documented clearly in `README.md` that `./gradlew :app:assembleRelease` falls back to debug signing when no release keystore is configured, and added ADB + on-device sideloading instructions for `app/build/outputs/apk/release/app-release.apk`.

### 4. Verification & Worker Deploy
- `cd worker && npm run typecheck && npm test`: **5 passed (5)** test files, **25 passed (25)** tests (`0` failures).
- `cd worker && npx wrangler deploy`: deployed to `https://atlas-api.mizanmuhammad20.workers.dev` (Version ID: `f21db2a6-2782-4700-9d69-87544bfda6a6`). *Note:* Scheduled cron ticks (`:00`/`:30` for outages, `:12`/`:42` for wildfires) will populate KV on their next scheduled runs.

---

## M7 Polish, Release & M5 Fixes (Commit `a3b74a2`, M6 skipped as requested)

### 1. M5 Fixes Completed
- **No Sample/Fixture Conflict Data (`worker/src/index.ts`, `worker/test/m5Sources.test.ts`):**
  - Updated `pollConflictToKv` so that when `UCDP_ACCESS_TOKEN` is unset, it stores an empty `AtlasFeatureCollection` (`features: []`) instead of serving sample/fixture conflict events.
  - Redeployed the Worker (`atlas-api.mizanmuhammad20.workers.dev`) with `keep_bindings: ["secret_text"]` and deleted the stale `layer:conflict` KV entry.
  - In the Android app (`MapScreen.kt`, `strings.xml`), enabling `MapLayer.CONFLICT` while `conflict` has 0 features shows a visible `"Conflict layer: awaiting UCDP API access"` banner.
- **FRED Endpoint Documentation & Source Credits (`DECISIONS.md`, `ATTRIBUTION.md`, About screen):**
  - Documented in `DECISIONS.md` why `fredgraph.csv` (the public FRED CSV download endpoint) is retained without an API key, alongside the empty `conflict` layer decision.
  - Added source credits for **FRED**, **ECB / Frankfurter**, **IODA (Georgia Tech)**, and **UCDP (Uppsala University)** (plus OpenFreeMap/OSM, USGS, NASA FIRMS, GDACS, NWS, GDELT, RSS) to `ATTRIBUTION.md` and the in-app **Settings → About & Attributions** card.

### 2. Live Cloudflare Logs & Endpoint Check (12h Observability Audit)
Checked `atlas-api.mizanmuhammad20.workers.dev` via `curl` and the Cloudflare Workers Observability API across all 5 cron triggers (41 runs over 12 hours):
- **`exceededCpu`: 0**, **`errors`: 0** across all 41 cron runs:
  - `*/15 * * * *` (Earthquakes + Outages on `:00`/`:30`): `count=12, exceededCpu=0, errors=0, minCpuMs=8, maxCpuMs=21`
  - `12,42 * * * *` (Wildfires): `count=6, exceededCpu=0, errors=0, minCpuMs=1, maxCpuMs=10`
  - `10,40 * * * *` (GDACS Disasters + UCDP Conflict every 6h): `count=6, exceededCpu=0, errors=0, minCpuMs=4, maxCpuMs=5`
  - `5,20,35,50 * * * *` (Weather Alerts + Markets on `:05`/`:35`): `count=11, exceededCpu=0, errors=0, minCpuMs=7, maxCpuMs=19`
  - `25,55 * * * *` (News): `count=6, exceededCpu=0, errors=0, minCpuMs=17, maxCpuMs=39`
- **Live Endpoints Verified (`curl`):**
  - `GET /v1/manifest`: `earthquakes: 258` (`03:15:25Z`), `wildfires: 45` (`02:43:00Z`), `disasters: 143` (`03:10:17Z`), `weather_alerts: 17` (`03:05:47Z`), `outages: 0` (`updatedAt: null`, `GET /v1/layers/outages` returned `features: []` because no active IODA outage alerts were returned).
  - `GET /v1/markets`: populated (`USD/EUR: 0.92115`, `updatedAt: 2026-12-03T03:05:46Z`).

### 3. `PROJECT_BRIEF.md` Gap Audit (Pre-M7 Baseline & Post-M7 Status)
| Area | Status | Notes |
| --- | --- | --- |
| **M0–M5 Core** (`Map`, `Feed`, `Markets`, `Alerts`, Worker, KV, Room, Ktor, Detekt) | **Done** | 6 map layers, 13 RSS + GDELT feed with list-detail & Custom Tabs, Frankfurter + FRED markets + Vico sparklines (`Delayed` badge), WorkManager local notifications with local-time quiet hours. |
| **M6** (Live flights & ships) | **Skipped** | Skipped per user instruction. |
| **M7 Settings Screen & About** | **Done** | `SettingsScreen` + `SettingsViewModel` + `DataStoreSettingsRepository` (`ThemePreference` System/Dark/Light, `UnitsPreference` Metric/Imperial, Data saver, Debug-only diagnostics overlay toggle, About & attributions card). |
| **M7 Theme Wiring** | **Done** | `MainActivity.kt` observes `SettingsRepository.settings` and passes `darkTheme` to `AtlasTheme`. |
| **M7 Haptics** | **Done** | `MapScreen.kt` triggers `LocalHapticFeedback` (`TextHandleMove`) on layer toggle and feature selection. |
| **M7 Baseline Profiles** | **Done** | `app/src/main/baseline-prof.txt` added + `:benchmark` module compiles; **on-device profile generation/benchmark unverified at runtime** (no device attached). |
| **M7 Release Signing** | **Done** | `app/build.gradle.kts` `signingConfigs.release` reads `keystore.properties` or `ATLAS_KEYSTORE_*` env vars (falls back to `debug` signing when absent); documented in `README.md`. |
| **M7 Tests & Verification** | **Done (JVM/Compile)** | `SettingsViewModelTest` (JVM) + `SettingsScreenResponsiveTest` (compiled); **instrumented UI tests & animations unverified at runtime**. |

### 4. Exact Verification Commands & Outputs
- **Worker (`cd worker && npm run typecheck && npm test`):**
  - `5 passed (5)` test files, `23 passed (23)` tests, `0` failures.
- **Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`):**
  - `BUILD SUCCESSFUL in 3m 12s` (125 actionable tasks executed, `0` errors).
  - `:app:detekt`: passed.
  - `:app:testDebugUnitTest`: `TOTAL: suites=11, tests=28, failures=0, errors=0, skipped=0`:
    - `AlertEvaluatorTest`: 4 passed
    - `EarthquakeParserTest`: 2 passed
    - `MarketsParserTest`: 1 passed
    - `NewsParserTest`: 3 passed
    - `DefaultLayerRepositoryTest`: 2 passed
    - `AlertsViewModelTest`: 1 passed
    - `FeedViewModelTest`: 7 passed
    - `MapViewModelTest`: 3 passed
    - `MarketsViewModelTest`: 2 passed
    - `SettingsViewModelTest`: 1 passed
    - `MotionAndTokensTest`: 2 passed
  - `:app:compileDebugAndroidTestKotlin` & `:benchmark:compileDebugKotlin`: compiled cleanly.
- **Built APKs:**
  - Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (`74M`)
  - Release APK: `app/build/outputs/apk/release/app-release.apk` (`51M`)

### 5. Unverified at Runtime (Section 20 Disclosure)
No physical Android device or emulator was attached in this environment, so the following are **not verified at runtime**:
- Instrumented UI tests (`MapScreenResponsiveTest`, `FeedScreenResponsiveTest`, `MarketsScreenResponsiveTest`, `AlertsScreenResponsiveTest`, `SettingsScreenResponsiveTest`).
- `:benchmark:connectedBenchmarkAndroidTest` and on-device Baseline Profile generation.
- Compose animation frame timings, live MapLibre tile/marker rendering, and WorkManager background notification delivery on device.
- Live UCDP conflict polling (currently returns empty `features: []` until `UCDP_ACCESS_TOKEN` is provisioned as a Worker secret).

### 6. Whole-App Real-Device Test Checklist (End of M7)
1. **Install Debug APK:** `adb install -r app/build/outputs/apk/debug/app-debug.apk` and launch **Atlas**.
2. **Map (`MapScreen`):**
   - Verify OpenFreeMap tiles load, pinch/pan works, and layer toggles (`Earthquakes`, `Wildfires`, `Disasters`, `Weather`, `Conflict`, `Outages`) trigger subtle haptic feedback.
   - Toggle `Conflict` on and confirm the `"Conflict layer: awaiting UCDP API access"` banner appears cleanly.
   - Tap a marker to verify the detail sheet opens and external attribution/source links open.
3. **Feed (`FeedScreen`):**
   - Switch regions (`Global`, `Americas`, `Europe`, `MENA`, `Asia-Pacific`), search by keyword, tap an article (detail pane on tablet / Custom Tab or detail on phone), and test pull-to-refresh + pagination.
4. **Markets (`MarketsScreen`):**
   - Confirm FX pairs + macro/commodity cards load, `"Delayed"` badge is visible, and Vico sparklines render without clipping.
5. **Alerts (`AlertsScreen`):**
   - Grant notification permission (Android 13+), toggle an alert rule, set quiet hours (test overnight wrap e.g. `22:00`–`07:00` local time), and verify WorkManager evaluation does not crash.
6. **Settings (`SettingsScreen`):**
   - Switch Theme (`System` → `Dark` → `Light`) and confirm immediate UI theme change + persistence across app restart.
   - Toggle Units (`Metric` / `Imperial`), Data saver, and Debug diagnostics overlay (in debug build only); inspect the **About & Attributions** card for FRED, ECB/Frankfurter, IODA, UCDP, OpenFreeMap/OSM, USGS, FIRMS, GDACS, NWS, and GDELT credits.
7. **Adaptive Layout & Rotation:**
   - Rotate phone and test on a tablet/foldable or resizable emulator to confirm bottom bar ↔ navigation rail transitions and list-detail panes.
8. **Optional Instrumented & Benchmark Runs (with device connected):**
   - `./gradlew :app:connectedDebugAndroidTest`
   - `./gradlew :benchmark:connectedBenchmarkAndroidTest`

### 7. Bug-Report Template
```markdown
**Summary:** <short description>
**APK / Commit:** <e.g. app-debug.apk @ commit a3b74a2>
**Device & Android OS:** <e.g. Pixel 7, Android 14>
**Screen / Tab:** <Map | Feed | Markets | Alerts | Settings>
**Steps to Reproduce:**
1. ...
2. ...
**Expected:** <what should happen>
**Actual:** <what happened; attach logcat or screenshot>
```

---

## M5 Markets, Conflict & Outages (Commit `55824f0`)

### What Was Implemented
- **CPU Reasoning Correction (`DECISIONS.md`):**
  - Corrected the earlier CPU explanation: live Cloudflare logs showed `26 ms` (`wildfires`) and `32 ms` (`news`) runs succeeding with `outcome: "ok"` and zero `exceededCpu` errors, so the documented `10 ms` Free-plan limit is not enforced as a hard wall on short bursts.
- **Worker M5 Sources & Free-Plan Piggybacked Crons (`worker/src/markets.ts`, `worker/src/conflict.ts`, `worker/src/outages.ts`, `worker/src/index.ts`):**
  - **Markets (`GET /v1/markets`):** Frankfurter (`api.frankfurter.app`) 45-day FX range (`USD/EUR`, `USD/GBP`, `USD/JPY`, `USD/CHF`, `USD/CNY`, `USD/INR`) + FRED (`fredgraph.csv` with `cosd`) for `SP500`, `VIX`, `WTI`, `BRENT`, `US10Y`, `US2Y`. Piggybacked on `5,20,35,50 * * * *` (`minute === 5 || minute === 35`).
  - **Conflict (`GET /v1/layers/conflict`):** Verified UCDP API access process on `https://ucdp.uu.se/apidocs/` (`mertcan.yilmaz@pcr.uu.se`, `x-ucdp-access-token` header, `gedevents/26.1?pagesize=100`). Uses `UCDP_ACCESS_TOKEN` secret with `UCDP_SAMPLE_FALLBACK` until the token is set, polled slowly every 6 hours (`minute === 10 && hour % 6 === 0` on `10,40 * * * *`).
  - **Outages (`GET /v1/layers/outages`):** IODA v2 (`api.ioda.inetintel.cc.gatech.edu/v2/outages/alerts?limit=50`) piggybacked on `*/15 * * * *` (`minute === 0 || minute === 30`).
- **Live Post-Deploy Log Check (`atlas-api.mizanmuhammad20.workers.dev`):**
  - **0 `exceededCpu` errors**, **0 errors** across post-deploy invocations:
    - `5,20,35,50 * * * *`: `outcome: "ok"`, `cpuTimeMs: 7`
    - `*/15 * * * *`: `outcome: "ok"`, `cpuTimeMs: 12`
    - `12,42 * * * *`: `outcome: "ok"`, `cpuTimeMs: 10`
    - `10,40 * * * *`: `outcome: "ok"`, `cpuTimeMs: 10`
    - `GET /v1/markets`: `outcome: "ok"`, `cpuTimeMs: 1`; `GET /v1/manifest`: `outcome: "ok"`, `cpuTimeMs: 4`
  - *Note:* Piggybacked `outages` (`:30`), `markets` (`:35`), and `conflict` (`18:10Z`) have not yet reached their scheduled minute/hour ticks in live production logs.
- **Android M5 (`MarketModels.kt`, `AtlasApiClient.kt`, `MarketsRepository.kt`, `MarketsViewModel.kt`, `MarketsScreen.kt`, `MapViewModel.kt`, `MapLibreView.kt`, `Tokens.kt`, `AtlasApp.kt`):**
  - Enabled `MapLayer.CONFLICT` and `MapLayer.OUTAGES` with distinct stroke tokens (`LayerConflictStroke`, `LayerOutageStroke`).
  - Built `MarketsScreen` with delayed-data notice banner (`Delayed data (daily / EOD reference)`), category `FilterChip`s (`All`, `FX`, `Indices`, `Commodities`, `Macro`), `PullToRefreshBox`, `StateHost`, Vico 3 `CartesianChartHost` sparklines, `SnackbarHost` error banner, `SavedStateHandle` category persistence, and Compact/Medium/Expanded Light/Dark `@Preview`s.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/m5Sources.test.ts (3 tests) 32ms
 ✓ test/earthquakes.test.ts (5 tests) 57ms
 ✓ test/news.test.ts (8 tests) 124ms
 ✓ test/m2Layers.test.ts (5 tests) 45ms
 ✓ test/manifest.contract.test.ts (2 tests) 52ms

 Test Files  5 passed (5)
      Tests  23 passed (23)
   Duration  553ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:testDebugUnitTest
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 6m 59s
125 actionable tasks: 125 executed
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `AlertEvaluatorTest`: `tests=4, failed=0, skipped=0`
  - `EarthquakeParserTest`: `tests=2, failed=0, skipped=0`
  - `MarketsParserTest`: `tests=1, failed=0, skipped=0`
  - `NewsParserTest`: `tests=3, failed=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failed=0, skipped=0`
  - `AlertsViewModelTest`: `tests=1, failed=0, skipped=0`
  - `FeedViewModelTest`: `tests=7, failed=0, skipped=0`
  - `MapViewModelTest`: `tests=3, failed=0, skipped=0`
  - `MarketsViewModelTest`: `tests=2, failed=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failed=0, skipped=0`
  - Total: **27 passed, 0 failed, 0 skipped**.

### Unverified at Runtime
- **Android UI / Device / Emulator:** `MarketsScreenResponsiveTest`, Vico `CartesianChartHost` rendering, and MapLibre `conflict` / `outages` layers were compiled (`:app:compileDebugAndroidTestKotlin`, `:app:assembleDebug`, `:app:assembleRelease`) but **not executed on an emulator or physical device**.
- **Live M5 Cron Ticks:** `outages` (`:30`), `markets` (`:35`), and `conflict` (`18:10Z`) have not yet reached their scheduled UTC ticks on the deployed Worker; `conflict` also awaits `UCDP_ACCESS_TOKEN`.

---

## Pre-M5 Live Wildfire Cap Audit & M5 Source Options

### 1. Live Wildfire Cap Check (6-Hour Cloudflare Observability Logs)
- **Live `/v1/manifest` (`2026-12-02T15:05:53Z`):** `earthquakes: 232`, `wildfires: 535`, `disasters: 165`, `weather_alerts: 11`, `news` populated.
- **6-hour live CPU logs across all 5 Cron Triggers (0 `exceededCpu`, 100% `outcome: "ok"`):**
  - `12,42 * * * *` (`wildfires`, current `200`/region, `800` merged cap): `8, 8, 9, 9, 10, 10, 10, 10, 16, 26 ms` CPU (`401–1721 ms` wall).
  - `25,55 * * * *` (`news`): `17, 18, 21, 28, 31, 32 ms` CPU.
  - `*/15 * * * *` (`earthquakes`): `6–16 ms` CPU.
  - `5,20,35,50 * * * *` (`weather_alerts`): `5–11 ms` CPU.
  - `10,40 * * * *` (`disasters`): `4–11 ms` CPU.
- **Decision on wildfire cap:** **Kept at `200` rows/region (`800` merged total)** rather than raising it. Live runs already hit `8–10 ms` steady-state CPU and spike to `16–26 ms`, leaving zero headroom under the `10 ms` Free-plan limit.

---

## Pre-M5 Live Cron Audit & Data Source Options

### Live Worker Log Audit (`atlas-api.mizanmuhammad20.workers.dev`)
- **Observability query (last 60 min):** **0 `exceededCpu` errors**, **0 runtime errors** across all observed invocations:
  - `*/15 * * * *` (`earthquakes`): `outcome: "ok"`, `cpuTimeMs: 6`, `wallTimeMs: 400` (`count: 237` in `/v1/manifest`)
  - `5,20,35,50 * * * *` (`weather_alerts`): `outcome: "ok"`, `cpuTimeMs: 7`, `wallTimeMs: 392` (`count: 15` in `/v1/manifest`)
  - `25,55 * * * *` (`news`): `outcome: "ok"`, `cpuTimeMs: 18`, `wallTimeMs: 16957` (`/v1/news` populated with live articles)
  - `10,40 * * * *` (`disasters`) & `12,42 * * * *` (`wildfires`): had not yet hit `:40/:42` since `[observability]` was enabled at `09:18Z` (`wildfires` also awaits `NASA_FIRMS_MAP_KEY`).
- **M5 Readiness Note:** Free plan is capped at **5 Cron Triggers** and **10 ms CPU/run** (`https://developers.cloudflare.com/workers/platform/limits/`). Adding 3 more M5 jobs (`markets`, `conflict`, `outages`) either requires piggybacking small payloads onto existing triggers with near-zero CPU headroom (while `news` already logs `18 ms`) or upgrading to **Workers Paid (`$5/mo`)** (1,000 Cron Triggers, 30s default CPU).

---

## M4 Review Fixes (Commit `23f44d8`)

### What Was Fixed
1. **Cloudflare Free-Plan Cron CPU Limit & Live `cpuTimeMs: 18` Explanation:**
   - **Source & limit (`https://developers.cloudflare.com/workers/platform/limits/`):** On the Workers Free plan, **CPU time per Cron Trigger is `10 ms`** (same as HTTP requests), and waiting on network `fetch()` / KV I/O does not count toward CPU time. Exceeding it terminates the run with Error `1102` / `outcome: "exceededCpu"`.
   - **Why `25,55 * * * *` reported `cpuTimeMs: 18` with `outcome: "ok"` (no `"Exceeded CPU"` error):** Workers Logs reports `cpuTimeMs` as whole-millisecond V8 isolate CPU across the entire scheduled invocation (including cold-start / GC overhead across 14 upstream news fetches over `wallTimeMs: 16957`). Cloudflare's Free-plan `10 ms` limit permits brief runtime jitter/startup variance without immediately failing, whereas sustained overages trigger `exceededCpu`. Because `18 ms` is above the documented `10 ms` cap, the wildfire cap stays at `200` rows/region (`800` merged total) and will only be raised after `NASA_FIRMS_MAP_KEY` is set and live logs confirm `outcome: "ok"` with headroom.
   - **Additional live check (`09:30:26Z` cron):** `GET https://atlas-api.mizanmuhammad20.workers.dev/v1/manifest` confirmed `earthquakes` populated (`count: 237`, `updatedAt: 2026-12-02T09:30:26.451Z`).
2. **Device Local-Time Quiet Hours (`AlertPreferences.kt`, `AlertPreferencesRepository.kt`, `AtlasAlertWorker.kt`, `AlertsViewModel.kt`, `AlertsScreen.kt`, `strings.xml`):**
   - Renamed fields and DataStore keys to `quietStartHourLocal` / `quietEndHourLocal` (`quiet_start_local` / `quiet_end_local`), updated the UI heading to `Quiet hours (local time)`, and evaluated quiet hours against `ZoneId.systemDefault()` in `AtlasAlertWorker`.
3. **Removed PII from `MILESTONE_REPORT.md`:**
   - Removed the user email and Cloudflare account ID from this report.
4. **Expanded Alert Evaluator Tests (`AlertEvaluatorTest.kt`, `AlertsViewModelTest.kt`):**
   - Added unit tests for device timezone conversion (`Asia/Kolkata`, `America/New_York`, `ZoneOffset.UTC`) with overnight wrap (`22:00..06:00`), per-layer severity threshold filtering across all 4 `AlertLayer`s, and notification deduplication against `notifiedIds`.

### Build, Test, and Lint Output

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 3m 28s
125 actionable tasks: 125 executed
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `AlertEvaluatorTest`: `tests=4, failed=0, skipped=0`
  - `EarthquakeParserTest`: `tests=2, failed=0, skipped=0`
  - `NewsParserTest`: `tests=3, failed=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failed=0, skipped=0`
  - `AlertsViewModelTest`: `tests=1, failed=0, skipped=0`
  - `FeedViewModelTest`: `tests=7, failed=0, skipped=0`
  - `MapViewModelTest`: `tests=3, failed=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failed=0, skipped=0`
  - Total: **24 passed, 0 failed, 0 skipped**.

---

## M4 Local Alerts (Option B) & Live Worker Deploy (Commit `cc9a40b`)

### What Was Done
- **Cloudflare Worker Deploy & KV Setup (`worker/wrangler.toml`, `worker/src/wildfires.ts`, `worker/src/index.ts`, `DECISIONS.md`):**
  - Created KV namespace `ATLAS_KV` (`8741aa3920004b1d83553271ba0a5c35`) in the configured Cloudflare account, updated `worker/wrangler.toml` with `[observability] enabled = true` and KV binding, and deployed `atlas-api` to **`https://atlas-api.mizanmuhammad20.workers.dev`** with all 5 Cron Triggers.
  - Lowered merged wildfire cap for the Free plan to `FREE_PLAN_FIRMS_ROW_CAP = 200` per regional poll / `FREE_PLAN_MERGED_WILDFIRES_CAP = 800` total (`avg wall = 4.55 ms`, `avg cpu = 5.57 ms` on `800 stored + 200 new`, under `8 ms`).
  - Verified live deployed endpoints and Cloudflare Workers Observability logs:
    - `GET https://atlas-api.mizanmuhammad20.workers.dev/v1/manifest` returned `HTTP/2 200` (`cpuTimeMs: 1`).
    - `GET https://atlas-api.mizanmuhammad20.workers.dev/v1/news?limit=2` returned real live Al Jazeera RSS articles populated by the `25,55 * * * *` cron run.
    - Live observability log for `25,55 * * * *` reported `level: "info"`, `cpuTimeMs: 18` with **0 `"Exceeded CPU"` errors** and **0 errors** (note: earlier crons before `[observability]` was enabled at `09:18Z` did not emit telemetry).
- **Android Pre-M4 Fixes (`gradle.properties`, `README.md`, `build.gradle.kts`, `app/build.gradle.kts`):**
  - Made `ATLAS_API_BASE_URL` configurable via Gradle property (`gradle.properties` + `-PATLAS_API_BASE_URL=...`), defaulted to `https://atlas-api.mizanmuhammad20.workers.dev`, and documented it in `README.md`.
  - Confirmed `app/google-services.json` is a real Firebase config (`project_id: "atlas-mizan"`, gitignored). Because Option B (Free plan + local notifications) was chosen, removed `google-services` plugin and `firebase-bom` / `firebase-messaging` from the build so fresh clones build without `app/google-services.json`.
- **M4 Local Alerts & WorkManager (`AlertPreferences.kt`, `AlertPreferencesRepository.kt`, `AlertHistoryEntity.kt`, `AlertHistoryDao.kt`, `AtlasDatabase.kt`, `AlertNotificationHelper.kt`, `AtlasAlertWorker.kt`, `AlertScheduler.kt`, `AlertsViewModel.kt`, `AlertsScreen.kt`, `AtlasApp.kt`):**
  - Added `AlertLayer` severity thresholds (`1..4`), UTC quiet hours (`start..end` including overnight wrap-around), `POST_NOTIFICATIONS` permission in `AndroidManifest.xml` and runtime permission banner in `AlertsScreen`.
  - Migrated `AtlasDatabase` v2 -> v3 (`MIGRATION_2_3`) adding `alert_history`.
  - Added `AtlasAlertWorker` (`PeriodicWorkRequest` every 15m + immediate `checkNow`) posting local notifications via `NotificationCompat` / `NotificationManagerCompat`.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/earthquakes.test.ts (5 tests) 60ms
 ✓ test/manifest.contract.test.ts (2 tests) 73ms
 ✓ test/news.test.ts (8 tests) 125ms
 ✓ test/m2Layers.test.ts (5 tests) 34ms

 Test Files  4 passed (4)
      Tests  20 passed (20)
   Duration  564ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 3m 17s
125 actionable tasks: 125 executed
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `AlertEvaluatorTest`: `tests=2, failed=0, skipped=0`
  - `EarthquakeParserTest`: `tests=2, failed=0, skipped=0`
  - `NewsParserTest`: `tests=3, failed=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failed=0, skipped=0`
  - `AlertsViewModelTest`: `tests=1, failed=0, skipped=0`
  - `FeedViewModelTest`: `tests=7, failed=0, skipped=0`
  - `MapViewModelTest`: `tests=3, failed=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failed=0, skipped=0`
  - Total: **22 passed, 0 failed, 0 skipped**.

### Unverified at Runtime
- **Android UI / Device / Emulator:** `AlertsScreenResponsiveTest`, `WorkManager` periodic/one-time execution of `AtlasAlertWorker`, `NotificationCompat` posting, and Room `MIGRATION_2_3` on device were compiled (`:app:compileDebugAndroidTestKotlin`, `:app:assembleDebug`, `:app:assembleRelease`) but **not executed on an emulator or physical device**.
- **Wildfires Live Cron:** `NASA_FIRMS_MAP_KEY` is not yet set by the user, so live `wildfires` cron polling was not exercised against NASA FIRMS.

---

## Pre-M4 Worker Wildfire Measurement & Deploy Docs (Commit `1a0773f`)

### Changes
- **Removed duplicate `readStoredLayer` in `pollWildfiresToKv` (`worker/src/index.ts`):** Added optional `preloadedExisting` parameter to `pollLayerToKv` and passed the already-read `existing` record (`kvGets = 1` per poll).
- **Documented exact Worker deploy & log steps in `README.md`:** Added `wrangler login`, `wrangler kv namespace create ATLAS_KV`, `wrangler secret put NASA_FIRMS_MAP_KEY`, `wrangler deploy`, `wrangler tail`, and `curl` verification commands.

### Measurements & Worker Tests
- **Full merged wildfire poll (`4,000` stored features across 4 `regionSlot`s + `1,000` new CSV rows, 5-run average):**
  - `avg wall = 18.74 ms`, `avg cpu = 24.00 ms`, `kvGets = 1`, `mergedCount = 3120` (exceeds `10 ms` Free-plan CPU cap; fits Paid plan or requires lowering the merged wildfire cap on Free plan).
- **Worker (`cd worker && npm run typecheck && npm test`):** `tsc --noEmit` passed; **4 test files, 20 tests passed** (`earthquakes.test.ts`: 5, `manifest.contract.test.ts`: 2, `news.test.ts`: 8, `m2Layers.test.ts`: 5).

---

## M3 Review Fixes (Commit `5004b35`)

### What Was Fixed
1. **Merged Wildfire Regional Polls (`worker/src/wildfires.ts`, `worker/src/index.ts`, `worker/test/news.test.ts`):**
   - Added `mergeRegionalWildfires`, which tags incoming regional features with `meta.regionSlot`, preserves existing `layer:wildfires` features from the other 3 regions within a 24-hour window, deduplicates by `id`, sorts by severity/FRP descending, and caps at `5,000`.
2. **48-Hour News Merge & Empty/Shrink Protection (`worker/src/news.ts`, `worker/src/index.ts`, `worker/test/news.test.ts`):**
   - Added `mergeNewsWithWindow` (`NEWS_RETENTION_HOURS = 48`) so `pollNewsToKv` merges new articles with existing KV items, prunes items older than 48 hours, and preserves existing KV news without overwriting if all upstream fetches return 0 items.
3. **Full Poll Path CPU Measurements & 5 Isolated Cron Triggers (`worker/wrangler.toml`, `worker/src/index.ts`, `worker/src/news.ts`):**
   - Eliminated duplicate `JSON.stringify` in `pollLayerToKv` and `pollNewsToKv`, fast-pathed `canonicalizeUrl`, and set `DEFAULT_MAX_ITEMS_PER_FEED = 10` (`13` feeds * `10` + `50` GDELT).
   - Because `earthquakes + weather_alerts` (`12.82 ms` CPU) and `disasters + news` (`20.20 ms` CPU) exceeded the `10 ms` Free-plan CPU cap when combined, split all 5 jobs into 5 separate Cron Triggers (`*/15 * * * *`, `5,20,35,50 * * * *`, `10,40 * * * *`, `25,55 * * * *`, `12,42 * * * *`).
   - Measured full poll path CPU (`node` on esbuild bundle, 5-run average):
     - Cron 1 (`earthquakes`): `wall = 3.10 ms`, `cpu = 4.29 ms`
     - Cron 2 (`weather_alerts`): `wall = 7.52 ms`, `cpu = 8.26 ms`
     - Cron 3 (`disasters`): `wall = 5.21 ms`, `cpu = 7.71 ms`
     - Cron 4 (`news`, 10/feed): `wall = 5.96 ms`, `cpu = 8.33 ms`
     - Cron 5 (`wildfires`, 1,000 rows): `wall = 3.49 ms`, `cpu = 6.15 ms`
4. **Feed Region-Switch Race & Stale Cursor Fix (`FeedViewModel.kt`, `FeedViewModelTest.kt`):**
   - Replaced the `if (isRefreshing.value) return` guard with `refreshJob` / `loadMoreJob` cancellation plus `requestGeneration` + `selectedRegion.value == region` checks so switching regions always starts a fresh refresh and ignores stale responses/cursors.
5. **Cached-Item Error Surfacing (`FeedViewModel.kt`, `FeedScreen.kt`, `FeedViewModelTest.kt`):**
   - Added `bannerError` to `FeedUiState`, `dismissError()`, and a Material 3 `SnackbarHost` in `FeedContent` with a `Retry` action so refresh/load-more errors remain visible when cached items are displayed.
6. **`SavedStateHandle` Persistence (`FeedViewModel.kt`, `FeedViewModelTest.kt`):**
   - Persisted and restored `feed_region`, `feed_search_query`, and `feed_selected_article_id` via `SavedStateHandle`.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/earthquakes.test.ts (5 tests) 93ms
 ✓ test/manifest.contract.test.ts (2 tests) 138ms
 ✓ test/news.test.ts (8 tests) 195ms
 ✓ test/m2Layers.test.ts (5 tests) 56ms

 Test Files  4 passed (4)
      Tests  20 passed (20)
   Duration  727ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 3m 7s
127 actionable tasks: 127 executed
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `EarthquakeParserTest`: `tests=2, failed=0, skipped=0`
  - `NewsParserTest`: `tests=3, failed=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failed=0, skipped=0`
  - `FeedViewModelTest`: `tests=7, failed=0, skipped=0`
  - `MapViewModelTest`: `tests=3, failed=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failed=0, skipped=0`
  - Total: **19 passed, 0 failed, 0 skipped**.

---

## M3 News Feed & Scoped-Down Free-Plan Worker (Commit `268e6df`)

### What Was Implemented
- **Free-Plan Cron & CPU Scoping (`DECISIONS.md`, `worker/wrangler.toml`, `worker/src/index.ts`, `worker/src/wildfires.ts`):**
  - Stayed on the Cloudflare Workers Free plan (`10 ms` CPU cap, `1,000` KV writes/day, up to 5 Cron Triggers).
  - Isolated cron schedules: `*/15 * * * *` (earthquakes + weather_alerts), `10,40 * * * *` (disasters + news), `20,50 * * * *` (wildfires rotated across 4 regional bounding boxes and capped at `FREE_PLAN_FIRMS_ROW_CAP = 1000` rows).
  - Pre-M3 CPU measurements (`node` on esbuild bundles):
    - `GDACS RSS` (`fixtures/gdacs_rss.xml`, 9,304 lines, 172 items): `wall = 2.43 ms`, `cpu = 2.40 ms`
    - `All 13 RSS feeds` (`fixtures/news/*.xml`, 305 items): `wall = 0.59 ms`, `cpu = 0.65 ms`
    - `FIRMS` (`1,000` rows): `wall = 3.29 ms`, `cpu = 3.81 ms` (`2,000` rows exceeded `10 ms` at `11.53 ms`)
- **Worker News Endpoint & Parsers (`worker/src/news.ts`, `worker/src/index.ts`, `worker/test/news.test.ts`):**
  - Implemented `parseRssFeed` for all 13 feeds in `feeds.json` (`BBC News`, `Al Jazeera`, `NPR`) and `parseGdeltDocJson` for GDELT DOC 2.0 (`fixtures/gdelt_doc.json`).
  - Implemented `deduplicateAndSortNews` (canonical URL stripping `utm_*`/trailing slash + normalized title deduplication, enriching missing `imageUrl`/`summary`) and `queryNewsItems` (region filtering + cursor pagination).
  - Added `GET /v1/news?region={code}&limit={n}&cursor={c}` with ETag / `304 Not Modified` support and `400` validation for invalid `limit`.
- **Android Data Layer (`NewsModels.kt`, `NewsEntity.kt`, `AtlasDatabase.kt`, `AtlasDao.kt`, `AtlasApiClient.kt`, `NewsRepository.kt`, `AppModule.kt`):**
  - Added `NewsRegion`, `NewsItem`, `NewsPage`, and `NewsParser` (`kotlinx.serialization`).
  - Migrated `AtlasDatabase` from v1 to v2 (`MIGRATION_1_2`) adding `news_items` with indices on `publishedAtEpochMs` and `region`.
  - Added `AtlasApiClient.fetchNews` and offline-first `DefaultNewsRepository` with ETag caching and cursor pagination.
- **Android Feed UI (`FeedViewModel.kt`, `FeedScreen.kt`, `AtlasApp.kt`, `Tokens.kt`, `strings.xml`):**
  - Added `FeedViewModel` with region filtering, live headline/source/summary search, pull-to-refresh, and cursor `loadMore()`.
  - Built `FeedScreen` using Material 3 `SearchBar`, region `FilterChip`s, `PullToRefreshBox`, `StateHost`, `LazyColumn` (`key = { it.id }`, `Modifier.animateItem`), Coil 3 `AsyncImage`, `SharedTransitionLayout` + `sharedElement` (active in single-pane transitions), adaptive `NavigableListDetailPaneScaffold`, and Android Custom Tabs (`androidx.browser:browser:1.10.0`).
  - Added Compact/Medium/Expanded Light/Dark `@Preview`s and wired `FeedScreen()` into `AtlasApp.kt`.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/earthquakes.test.ts (5 tests) 67ms
 ✓ test/manifest.contract.test.ts (2 tests) 77ms
 ✓ test/news.test.ts (6 tests) 136ms
 ✓ test/m2Layers.test.ts (5 tests) 39ms

 Test Files  4 passed (4)
      Tests  18 passed (18)
   Duration  535ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 3m 13s
127 actionable tasks: 127 executed
```
- **Unit test counts (exact from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - `EarthquakeParserTest`: `tests=2, failed=0, skipped=0`
  - `NewsParserTest`: `tests=3, failed=0, skipped=0`
  - `DefaultLayerRepositoryTest`: `tests=2, failed=0, skipped=0`
  - `FeedViewModelTest`: `tests=4, failed=0, skipped=0`
  - `MapViewModelTest`: `tests=3, failed=0, skipped=0`
  - `MotionAndTokensTest`: `tests=2, failed=0, skipped=0`
  - Total: **16 passed, 0 failed, 0 skipped**.
- **APK artifacts:** `app-debug.apk` (`74M`), `app-release.apk` (`51M`).

### Unverified at Runtime
- **Android UI / Device / Emulator:** `FeedScreenResponsiveTest`, `NavigableListDetailPaneScaffold` pane transitions, `SharedTransitionLayout` animations, `PullToRefreshBox`, Coil network image loading, Room `MIGRATION_1_2` on device, and `CustomTabsIntent` launch were compiled (`:app:compileDebugAndroidTestKotlin`, `:app:assembleDebug`, `:app:assembleRelease`) but **not executed on an emulator or physical device**.
- **Live Cloudflare Worker:** `pollNewsToKv` and `GET /v1/news` were tested against offline fixtures (`fixtures/news/*.xml`, `fixtures/gdelt_doc.json`) and a mock KV store, not against a live deployed Worker or live upstream RSS/GDELT/FIRMS endpoints.

---

## M2 Review Round 2 (Commit `bc1d064`)

### What Was Fixed
- **Wildfire Severity & Fixture Provenance (`worker/src/wildfires.ts`, `worker/test/m2Layers.test.ts`):**
  - Updated `mapFireSeverity` to handle both numeric MODIS confidence (`0..100`: `>=80` -> 3, `>=30` -> 2, `<30` -> 1) and string VIIRS confidence (`high`/`nominal`/`low`), plus `frp >= 100` -> 4, and `brightness`/`bright_ti4` column fallback.
  - **Fixture provenance:** `fixtures/nasa_firms_sample.csv` is **hand-made** from the documented NASA FIRMS VIIRS schema because `NASA_FIRMS_MAP_KEY` is not yet configured (see `OPEN_QUESTIONS.md`).
- **Measured Worker CPU vs Free-Plan Limit (`10 ms` CPU cap, `https://developers.cloudflare.com/workers/platform/limits/`):**
  - **NWS (`fixtures/nws_alerts.json`, 1.99 MB, 462 raw alerts):** `wall = 3.31 ms`, `cpu = 3.81 ms` (fits Free plan).
  - **FIRMS (5,000 synthetic MODIS rows):** `wall = 18.39 ms`, `cpu = 22.17 ms` (exceeds `10 ms` Free-plan CPU cap).
  - **FIRMS (20,000 synthetic MODIS rows):** `wall = 55.58 ms`, `cpu = 76.39 ms` (exceeds `10 ms` Free-plan CPU cap).
  - *Awaiting user decision on Workers Paid plan (`$5/mo`) vs smaller regional/capped FIRMS fetch before M3.*
- **Layer Fade Cancellation Fix & Memory Threshold (`MapLibreView.kt`, `Tokens.kt`):**
  - Moved per-layer stroke colours into `AtlasColors` (`LayerEarthquakeStroke`, `LayerWildfireStroke`, `LayerDisasterStroke`, `LayerWeatherAlertStroke`).
  - Fixed partial-opacity bug on cancelled fades: already-enabled layers snap to full opacity on restart, and each fade coroutine resets `circleOpacity` / `circleStrokeOpacity` in a `finally` block.
  - Reverted `onTrimMemory` threshold back to `ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW`.
- **Multi-Layer ViewModel Tests (`MapViewModelTest.kt`):**
  - Added `disablingLayerDoesNotRefreshAndUpdatesLatestTimestamp` verifying disabled layers do not trigger network refresh and `latestUpdatedAtEpochMs` tracks only enabled layers.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/earthquakes.test.ts (5 tests) 76ms
 ✓ test/m2Layers.test.ts (5 tests) 60ms
 ✓ test/manifest.contract.test.ts (2 tests) 103ms

 Test Files  3 passed (3)
      Tests  12 passed (12)
   Duration  363ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:testDebugUnitTest
> Task :app:assembleDebug
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 2m 41s
127 actionable tasks: 127 executed
```
- **Unit test counts (exact):**
  - `EarthquakeParserTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - `DefaultLayerRepositoryTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - `MapViewModelTest`: `tests="3" skipped="0" failures="0" errors="0"`
  - `MotionAndTokensTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - Total: **9 passed, 0 skipped, 0 failures, 0 errors**.

---

## M2 Review Fixes (Commit `f530aa8`)

### What Was Fixed
- **Per-Layer MapLibre Sources & Visual Identity (`MapLibreView.kt`, `LayerRepository.kt`):**
  - Renamed `EarthquakeRepository.kt` to `LayerRepository.kt`.
  - Removed shared `atlas-eq-*` IDs; each `MapLayer` (`earthquakes`, `wildfires`, `disasters`, `weather_alerts`) now has its own `GeoJsonSource` (`atlas-source-<layer>`), cluster `CircleLayer`s + count `SymbolLayer`, and unclustered `CircleLayer` (severity-coloured `0..4`, with distinct per-layer stroke colour/width, radius offset, and base opacity).
  - Fade-in animation (`Animatable` + `snapshotFlow`) now runs **only when a layer transitions from disabled to enabled**, never on data refresh.
- **Worker CPU Budget & Severity Sorting (`worker/src/wildfires.ts`, `weatherAlerts.ts`, `index.ts`):**
  - Free-plan CPU limit verified: **10 ms active CPU per invocation** (`https://developers.cloudflare.com/workers/platform/limits/`).
  - Both `normalizeFirmsCsv` and `normalizeNwsAlerts` now sort by `severity` descending (and `frp` descending for FIRMS) **before** applying the `5,000` feature cap.
  - Switched `pollWildfiresToKv` to `MODIS_NRT/world/1` (smaller CSV than `VIIRS_SNPP_NRT/world/1` to fit the 10 ms Free-plan CPU limit; upgrading to Paid plan `$5/mo` allows `VIIRS_SNPP_NRT/world/1` with 30s+ CPU).
- **Unit Tests (`DefaultLayerRepositoryTest.kt`, `MapViewModelTest.kt`):**
  - Added `DefaultLayerRepositoryTest` using Ktor `MockEngine` + fake `AtlasDao` covering `200 OK`, `304 Not Modified`, HTTP 500 error preservation, and empty-set observation.
- **Large-Screen & Input Support (`AtlasApp.kt`, `MapScreen.kt`, `MapLibreView.kt`):**
  - Added scroll-wheel zoom (`MotionEvent.ACTION_SCROLL` / `AXIS_VSCROLL`) on `MapView`.
  - Added keyboard shortcuts (`1`..`4` layer toggles, `L` layer sheet, `G` legend, `R` refresh) via `onPreviewKeyEvent`.
  - Added tabletop posture split layout (`isTabletopPosture`: map on top half, sheet/detail on bottom half).
  - Material 3 controls provide built-in hover and focus states; custom focus-ring styling and full keyboard tab-order audit remain **unverified at runtime**.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/earthquakes.test.ts (5 tests) 68ms
 ✓ test/m2Layers.test.ts (4 tests) 52ms
 ✓ test/manifest.contract.test.ts (2 tests) 81ms

 Test Files  3 passed (3)
      Tests  11 passed (11)
   Duration  374ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:testDebugUnitTest
> Task :app:assembleDebug
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 5m 13s
127 actionable tasks: 127 executed
```
- **Unit test counts:** `EarthquakeParserTest`: 2, `DefaultLayerRepositoryTest`: 2, `MapViewModelTest`: 2, `MotionAndTokensTest`: 2 (**8 passed, 0 skipped, 0 failures, 0 errors**).

### Corrected Large Screen App Quality Checklist (M2)
- Implemented in code: `NavigationSuiteScaffold`, `WIDTH_DP_MEDIUM_LOWER_BOUND` side pane, `isTabletopPosture` vertical split, `SavedStateHandle` camera/layer persistence, single `MapView` instance, scroll-wheel zoom, keyboard shortcuts (`1`–`4`, `L`, `G`, `R`), `48dp` touch targets, no orientation lock.
- **Unverified at runtime (all):** Actual rendering, hover/focus ring visibility, tab order, scroll-wheel zoom, tabletop hinge clearance, and Macrobenchmark frame timings have not been executed on a device or emulator.

---

## M2: More Layers, Layer Sheet, Legend, Font, and Benchmarks (Commit `aa11cfa`)

### What Was Built
- **Cloudflare Worker (`worker/`):**
  - `worker/src/wildfires.ts`: NASA FIRMS VIIRS CSV normalizer (`normalizeFirmsCsv`) using `NASA_FIRMS_MAP_KEY` secret (skips gracefully with warning if unset).
  - `worker/src/disasters.ts`: GDACS RSS normalizer (`normalizeGdacsRss`) tested against `fixtures/gdacs_rss.xml`.
  - `worker/src/weatherAlerts.ts`: US NWS `/alerts/active` normalizer (`normalizeNwsAlerts`) with Polygon/MultiPolygon centroid computation, tested against `fixtures/nws_alerts.json`.
  - `worker/src/index.ts`: Staggered cron polling (`earthquakes` and `weather_alerts` every 15 min; `disasters` and `wildfires` every 30 min) using one KV key per layer (`layer:<id>`), within the 340 max writes/day budget.
  - `worker/test/m2Layers.test.ts` + `fixtures/nasa_firms_sample.csv`.
- **Android App (`app/`, `benchmark/`):**
  - Subsetted **IBM Plex Sans** variable font (`app/src/main/res/font/ibm_plex_sans.ttf`, 126 KB) wired into `AtlasTypography` in `Tokens.kt`.
  - Generalized `AtlasDao.kt` & `LayerRepository` (`EarthquakeRepository.kt`) to observe only enabled layers from Room and refresh on demand.
  - `MapViewModel.kt`, `MapLibreView.kt`, `MapScreen.kt`: Multi-layer `FilterChip` bar, Layer Sheet (`ModalBottomSheet` on Compact, side pane on Medium/Expanded) with `Switch` toggles and haptic feedback, collapsible `AnimatedVisibility` severity Legend, layer fade-in animation via `snapshotFlow`, and generic `FeatureDetailContent`.
  - Instrumented UI test (`app/src/androidTest/java/com/mizan/atlas/ui/map/MapScreenResponsiveTest.kt`) and Macrobenchmark module (`benchmark/src/main/java/com/mizan/atlas/benchmark/AtlasBenchmarks.kt`) **written, not run** (per Section 20).

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
 ✓ test/earthquakes.test.ts (5 tests) 50ms
 ✓ test/m2Layers.test.ts (4 tests) 48ms
 ✓ test/manifest.contract.test.ts (2 tests) 66ms

 Test Files  3 passed (3)
      Tests  11 passed (11)
   Duration  297ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease :app:compileDebugAndroidTestKotlin :benchmark:compileDebugKotlin --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:testDebugUnitTest
> Task :app:assembleDebug
> Task :app:compileDebugAndroidTestKotlin
> Task :benchmark:compileDebugKotlin
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 4m 55s
127 actionable tasks: 127 executed
```
- **Unit test counts:** `EarthquakeParserTest`: 2 passed, `MapViewModelTest`: 2 passed, `MotionAndTokensTest`: 2 passed (**6 passed, 0 skipped, 0 failures, 0 errors**).
- **APK sizes (informational):** `app-debug.apk` = 74M, `app-release.apk` = 50M.

### Large Screen App Quality Checklist (Section 8)
- **Window size class & adaptive navigation:** Implemented via `NavigationSuiteScaffold` and `WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND` (side pane on Medium/Expanded, `ModalBottomSheet` on Compact).
- **No orientation lock / resizable:** `AndroidManifest.xml` has no `screenOrientation` lock; `adjustResize` enabled.
- **State preservation across rotation/resize/fold:** `MapViewModel` (`SavedStateHandle`) preserves `CameraState`, `enabledLayers`, and `selectedFeature`; one `MapView` instance is retained across layout switches.
- **Foldable awareness:** `WindowInfoTracker` posture tracking in `AtlasApp.kt`.
- **Keyboard/mouse/touch targets:** `48dp` minimum touch targets (`AtlasSpacing.minTouchTarget`), non-color-only severity badges.
- **Runtime verification of large-screen behaviors:** **Unverified at runtime** (no emulator/device run per Section 20).

### Unverified at Runtime
- Live NASA FIRMS, GDACS, and NWS polling on Cloudflare Workers, multi-layer MapLibre rendering/fade-in, Layer Sheet/Legend interactions, `MapScreenResponsiveTest`, and `AtlasBenchmarks` are **unverified at runtime**.

---

## Pre-M2 Cleanup and Governance Alignment

### What Was Changed
- **`DESIGN_SPEC.md`:** Updated title to `Approved 2026-12-02` after explicit user approval.
- **`DECISIONS.md`:** Removed earlier premature approval entry; added `DESIGN_SPEC.md` approval (`2026-12-02`) and Cloudflare Workers KV free-plan limits (`https://developers.cloudflare.com/kv/platform/limits/`) with a 6-layer write budget (`340` max writes/day).
- **`MapScreen.kt` & `EarthquakeParserTest.kt`:** Removed leftover hardcoded `formatFreshnessLabel` helper and its test.

### Build, Test, and Lint Output (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:testDebugUnitTest
> Task :app:assembleDebug
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 1m 48s
111 actionable tasks: 111 executed
```
- **Unit test counts:**
  - `EarthquakeParserTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - `MapViewModelTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - `MotionAndTokensTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - Total: **6 passed, 0 skipped, 0 failures, 0 errors**.

---

## M1 Review Fixes (Commit `9cb2885`)

### What Was Fixed
- **MapView Lifecycle (`app/src/main/java/com/mizan/atlas/ui/map/MapLibreView.kt`):**
  - Calls `mapView.onCreate(null)` once before `onStart()`, handles `ON_CREATE` / `ON_START` / `ON_RESUME` / `ON_PAUSE` / `ON_STOP` / `ON_DESTROY`, registers `ComponentCallbacks2` to forward `onLowMemory()` / `onTrimMemory`, and guards `mapView.onDestroy()` with `destroyed` so it runs at most once.
  - Replaced per-frame `pulseProgress.value` Compose reads with `snapshotFlow { pulseProgress.value }.collectLatest { ... }` inside `LaunchedEffect`, eliminating per-frame recomposition.
- **Camera Preservation (`MapViewModel.kt`, `MapScreen.kt`, `MapLibreView.kt`):**
  - Persists `CameraState` (`lat`, `lon`, `zoom`, `bearing`, `tilt`) in `MapViewModel` (`SavedStateHandle`) via `addOnCameraIdleListener` and restores it in `configureInitialMap`. Keeps one `MapView` instance across Compact/Medium/Expanded layout switches.
- **OpenFreeMap Fixtures (`fixtures/`):** Verified `https://tiles.openfreemap.org/styles/dark` (200 OK, 20967 bytes) and `https://tiles.openfreemap.org/styles/positron` (200 OK, 25209 bytes) and saved `fixtures/openfreemap_dark.json` and `fixtures/openfreemap_positron.json`.
- **Worker KV & Cron (`worker/src/index.ts`, `worker/test/earthquakes.test.ts`, `worker/wrangler.toml`):**
  - Consolidated KV to **one key per layer** (`layer:<id>` holding `{ etag, updatedAt, count, ttlSeconds, collection }`), reducing KV writes from 3 per poll to 1.
  - Updated `User-Agent` URL to `https://github.com/mizan989/Atlas` and added `console.error` logging for non-304/non-ok responses and thrown cron errors.
- **Docs:** Added `DESIGN_SPEC.md`, cleaned up resolved items in `OPEN_QUESTIONS.md`, and added KV setup and `wrangler deploy` steps in `README.md` and `worker/wrangler.toml`.

### Build, Test, and Lint Output
- **Worker (`cd worker && npm run typecheck && npm test`):** `Test Files 2 passed (2)`, `Tests 7 passed (7)` (`earthquakes.test.ts`: 5, `manifest.contract.test.ts`: 2).
- **Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease --rerun-tasks --console=plain`):** `BUILD SUCCESSFUL in 2m 50s` (`111 actionable tasks: 111 executed`), `:app:detekt` passed with 0 issues, **7/7 unit tests passed** (`EarthquakeParserTest`: 3, `MapViewModelTest`: 2, `MotionAndTokensTest`: 2).

### Unverified at Runtime
- MapView lifecycle transitions, `onLowMemory`, camera preservation across rotation/fold/resize, zero-recomposition pulse, and live Worker KV/cron execution remain **unverified at runtime**.

---

## M1: Map Core and Earthquakes Layer (Commit `8f39816`)

### What Was Built
- **Fixtures (`fixtures/`):** Added real GDELT DOC 2.0 JSON response (`fixtures/gdelt_doc.json`, 2221 bytes, `keys=['articles']`) on retry.
- **Cloudflare Worker (`worker/`):**
  - `worker/src/earthquakes.ts`: USGS GeoJSON normalizer (`normalizeUsgsEarthquakes`, `mapMagnitudeToSeverity`) producing `AtlasFeatureCollection` matching `openapi.yaml`.
  - `worker/src/index.ts`: `scheduled` cron poll (`If-None-Match` ETag check before KV writes) and `GET /v1/layers/{layer}` with `since`, `bbox`, `maxFeatures: 5000` cap, and `ETag`/`304 Not Modified`.
  - `worker/test/earthquakes.test.ts`: Parser test against `fixtures/usgs_earthquakes.geojson` and `/v1/layers/earthquakes` contract test.
- **Android App (`app/`):**
  - `data/model/AtlasModels.kt`: `@Serializable` DTOs and defensive `AtlasGeoJsonParser`.
  - `data/local/LayerFeatureEntity.kt`, `LayerMetaEntity.kt`, `AtlasDao.kt`, `AtlasDatabase.kt`: Room cache and per-layer freshness metadata.
  - `data/remote/AtlasApiClient.kt`: Ktor OkHttp client with `If-None-Match` ETag support.
  - `data/repository/EarthquakeRepository.kt`, `di/AppModule.kt`: Offline-first Room + background refresh repository and Hilt bindings.
  - `ui/map/MapViewModel.kt`: `@HiltViewModel` managing layer toggle, selection, fly-to target, refresh state, and errors.
  - `ui/map/MapLibreView.kt`: `AndroidView` + `LifecycleEventObserver`, OpenFreeMap `dark`/`positron` styles, `GeoJsonSource` clustering, severity-driven `CircleLayer`, pulsing selection ring, `animateCamera` fly-to, and `queryRenderedFeatures` tap handling.
  - `ui/map/MapScreen.kt`, `ui/AtlasApp.kt`: Top `FilterChip` bar with freshness label, reset-north FAB, adaptive detail (`ModalBottomSheet` on Compact, side pane on Medium/Expanded), shared `SeverityBadge`, and Compact/Medium/Expanded Light/Dark `@Preview`s.
  - `app/src/test/java/com/mizan/atlas/data/model/EarthquakeParserTest.kt`, `ui/map/MapViewModelTest.kt`: Parser and ViewModel unit tests.

### Build, Test, and Lint Output

#### Worker (`cd worker && npm run typecheck && npm test`)
```text
npm notice run atlas-worker@0.1.0 typecheck
npm notice run tsc --noEmit
npm notice run atlas-worker@0.1.0 test
npm notice run vitest run

 RUN  v5.1.2 <repo>/worker

 ✓ test/earthquakes.test.ts (4 tests) 48ms
 ✓ test/manifest.contract.test.ts (2 tests) 68ms

 Test Files  2 passed (2)
      Tests  6 passed (6)
   Duration  348ms
```

#### Android (`./gradlew :app:testDebugUnitTest :app:detekt :app:assembleDebug :app:assembleRelease --rerun-tasks --console=plain`)
```text
> Task :app:detekt
> Task :app:testDebugUnitTest
> Task :app:assembleDebug
> Task :app:minifyReleaseWithR8
> Task :app:lintVitalRelease
> Task :app:assembleRelease

BUILD SUCCESSFUL in 2m 28s
111 actionable tasks: 111 executed
```
- **Unit test counts:**
  - `EarthquakeParserTest`: `tests="3" skipped="0" failures="0" errors="0"`
  - `MapViewModelTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - `MotionAndTokensTest`: `tests="2" skipped="0" failures="0" errors="0"`
  - Total: **7 passed, 0 skipped, 0 failures, 0 errors**.
- **APK sizes (informational):** `app-debug.apk` = 74M, `app-release.apk` = 50M.

### Unverified at Runtime
- MapLibre rendering, OpenFreeMap tile loading, clustering expand/collapse, `animateCamera` fly-to, pulsing selection ring, and adaptive `ModalBottomSheet`/side-pane transitions are **unverified at runtime** (no emulator or device run per Sections 20/21).
- Live Worker deployment (`wrangler dev` / Cloudflare KV cron polling) and end-to-end Android-to-Worker HTTP calls are **unverified at runtime**.

---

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
