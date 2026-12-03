<p align="center">
  <a href="https://github.com/mizan989/Atlas">
    <img src="app/src/main/ic_launcher-playstore.png" alt="Atlas Logo" width="100" height="100" style="border-radius: 20px;">
  </a>
</p>

<div align="center">

# Atlas

### Native Android global situational-awareness app & Cloudflare Worker backend. Live hazard map layers, regional news feeds, delayed FX & macro markets, and local threshold alerts — built with Kotlin, Jetpack Compose, Material 3 Adaptive, and MapLibre.

<br/>

<a href="#-quick-start"><img src="https://img.shields.io/badge/Docs-Quickstart-111111?style=for-the-badge&logo=gitbook&logoColor=white" alt="Docs"></a>
<a href="https://github.com/mizan989/Atlas"><img src="https://img.shields.io/badge/Source-GitHub-111111?style=for-the-badge&logo=github&logoColor=white" alt="GitHub Source"></a>
<a href="https://github.com/mizan989/Atlas/issues"><img src="https://img.shields.io/badge/Community-Issues%20%26%20Feedback-111111?style=for-the-badge&logo=github&logoColor=white" alt="Issues"></a>

<a href="#technical-architecture"><img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-2E7D32?style=for-the-badge&logo=android&logoColor=white" alt="Android"></a>
<a href="#technical-architecture"><img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-111111?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>

<a href="https://github.com/mizan989/Atlas/stargazers"><img src="https://img.shields.io/github/stars/mizan989/Atlas?style=flat-square" alt="GitHub Stars"></a>
<a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin" alt="Kotlin"></a>
<a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Adaptive-4285F4?style=flat-square&logo=jetpackcompose" alt="Compose"></a>
<a href="https://developer.android.com/training/data-storage/room"><img src="https://img.shields.io/badge/Storage-Room%20DB%20%2B%20DataStore-3DDC84?style=flat-square&logo=sqlite" alt="Storage"></a>
<a href="https://maplibre.org"><img src="https://img.shields.io/badge/Map-MapLibre%20Native-1F6FEB?style=flat-square" alt="MapLibre"></a>
<a href="https://workers.cloudflare.com"><img src="https://img.shields.io/badge/Backend-Cloudflare%20Workers%20%2B%20KV-F38020?style=flat-square&logo=cloudflareworkers&logoColor=white" alt="Cloudflare Workers"></a>

</div>

> [!TIP]
> **Instrument-Grade Global Awareness:** Atlas is built to be calm, fast, and verifiable. Upstream public hazard, news, outage, and market feeds are normalized and edge-cached by a TypeScript Cloudflare Worker into Workers KV, then cached locally in Room for instant offline-capable rendering with zero user accounts and zero paywalls.

---

## Atlas Overview

**Atlas** (`com.mizan.atlas`) pairs a native Jetpack Compose Android client with a lightweight Cloudflare Worker (`atlas-api`) that polls public scientific, meteorological, news, and economic sources on Cron Triggers.

Instead of cluttered dashboards or noisy social feeds, Atlas organizes global situational awareness into five focused surfaces—**Map**, **Feed**, **Markets**, **Alerts**, and **Settings**—adaptively scaling from compact phones to tablets and foldables.

### Key Capabilities

- **Six-Layer Live Hazard Map** — Renders Earthquakes (USGS), Active Wildfires (NASA FIRMS), Global Disasters (GDACS), US Weather Alerts (NOAA/NWS), Internet Outages (IODA), and Conflict Events (UCDP, awaiting API access) over OpenFreeMap vector tiles.
- **Per-Layer Clustering & Single-Tap Expansion** — Color-coded per-layer clusters with screen-space offsets, severity-encoded individual markers, and single-tap expansion zoom (or co-located leaves sheet).
- **Region-Filtered News Feed** — Aggregates 13 international RSS feeds (BBC, Al Jazeera, NPR) plus GDELT DOC 2.0 with keyword search, cursor pagination, list-detail tablet panes, and Custom Tabs.
- **Delayed FX & Macro Markets** — Tracks 6 Frankfurter/ECB FX pairs and 6 FRED macro/commodity/index series (`SP500`, `VIX`, `WTI`, `BRENT`, `US10Y`, `US2Y`) with auto-ranged Vico sparklines and an explicit `Delayed` badge.
- **Local Threshold & Quiet-Hours Alerts** — WorkManager background hazard checks evaluate per-layer severity thresholds (`S1+`–`S4+`), deduplicate notifications, and respect local-time quiet hours via `TimePicker` dialogs.
- **Adaptive Theme, Units & Data Saver** — Supports `System` / `Dark` / `Light` themes, `Metric` / `Imperial` units, Data Saver mode, and full upstream source attributions.

---

## Core Features

### 1. Multi-Layer Map (`MapScreen` & `MapLibreView`)
- **Layer Color Families & Severity Dots:** Clusters are colored strictly by layer (Earthquakes cyan, Wildfires amber, Disasters coral, Weather indigo, Conflict magenta, Outages teal), while individual points encode severity (`S0`–`S4`) inside a layer-colored ring.
- **Cluster & Feature Interaction:** Tapping a cluster zooms directly to `getClusterExpansionZoom(feature)` (or opens a co-located leaves sheet via `getClusterLeaves`), and tapping a dot opens a detailed bottom sheet or side pane with a direct source link.
- **Custom Basemap Contrast:** Tunes OpenFreeMap Dark and Positron paint layers after style load for clear land/sea separation and legible country labels.

### 2. Regional News & Search (`FeedScreen`)
- Filters across `Global`, `Europe`, `Middle East`, `Africa`, `Asia`, `Americas`, and `Oceania` with `SavedStateHandle` state preservation across process death and rotation.
- Merges RSS + GDELT items in a 48-hour Worker KV window so transient upstream rate limits never wipe cached stories.

### 3. Markets & Macro Sparklines (`MarketsScreen`)
- Displays daily/EOD reference rates from **Frankfurter (ECB)** and **FRED** (`SP500`, `VIX`, `WTI`, `BRENT`, `US10Y`, `US2Y`) with 30-point sparklines auto-ranged to each series' min/max.
- Formats FX rates to 4 decimal places (`2` for `USD/JPY`) and marks all data clearly as delayed.

### 4. On-Device Alerts (`AlertsScreen`)
- Periodic WorkManager evaluation (plus a `Check now` action) compares new hazard events against per-layer `SingleChoiceSegmentedButtonRow` thresholds (`S1+`–`S4+`).
- Supports overnight-wrapping local-time quiet hours and maintains a local Room alert history log.

### 5. Settings, Attributions & Adaptive Layout (`SettingsScreen`)
- `NavigationSuiteScaffold` adapts between a bottom navigation bar on phones and a navigation rail on medium/expanded screens.
- Persists Theme, Units, and Data Saver preferences in Jetpack DataStore and includes a complete **About & attributions** directory.

---

## UI Showcase

<p align="center">
  <img src="Docs/Screenshots/3.png" alt="Atlas Global Map & Multi-Layer Clusters" width="23%" style="border-radius: 8px; margin: 4px;" />
  <img src="Docs/Screenshots/2.png" alt="Atlas Map Layers Bottom Sheet" width="23%" style="border-radius: 8px; margin: 4px;" />
  <img src="Docs/Screenshots/7.png" alt="Atlas Disaster Event Detail Sheet" width="23%" style="border-radius: 8px; margin: 4px;" />
  <img src="Docs/Screenshots/8.png" alt="Atlas Wildfire Event Detail Sheet" width="23%" style="border-radius: 8px; margin: 4px;" />
</p>
<p align="center">
  <img src="Docs/Screenshots/4.png" alt="Atlas Regional News Feed" width="23%" style="border-radius: 8px; margin: 4px;" />
  <img src="Docs/Screenshots/5.png" alt="Atlas Markets & Sparklines" width="23%" style="border-radius: 8px; margin: 4px;" />
  <img src="Docs/Screenshots/6.png" alt="Atlas Thresholds & Quiet Hours" width="23%" style="border-radius: 8px; margin: 4px;" />
  <img src="Docs/Screenshots/1.png" alt="Atlas Settings & Attributions" width="23%" style="border-radius: 8px; margin: 4px;" />
</p>

---

## 🚀 Quick Start

### Prerequisites

- **Android Device / Emulator:** Android 8.0+ (API Level 26 or higher)
- **Development Environment:**
  - JDK 17+
  - Android SDK (Platform 36)
  - Node.js 20+ & Wrangler (for the Cloudflare Worker backend)

### Building the Android App

```bash
# 1. Clone the repository
git clone https://github.com/mizan989/Atlas.git
cd Atlas

# 2. Build the debug APK
./gradlew :app:assembleDebug

# 3. Install on connected device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`ATLAS_API_BASE_URL` defaults to the value in `gradle.properties` (`https://atlas-api.mizanmuhammad20.workers.dev`) and can be overridden per build:

```bash
./gradlew :app:assembleDebug -PATLAS_API_BASE_URL=https://atlas-api.<your-subdomain>.workers.dev
```

### Signed Release Builds, Sideloading & Baseline Profiles

- **Release signing & fallback:** By default, `./gradlew :app:assembleRelease` **falls back to debug signing when no release keystore is configured** (so fresh clones build out of the box, though the resulting `app-release.apk` is signed with the debug key and is not Play-Store-ready). To sign with a real release key, add `keystore.properties` in the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or export `ATLAS_KEYSTORE_PATH`, `ATLAS_KEYSTORE_PASSWORD`, `ATLAS_KEY_ALIAS`, and `ATLAS_KEY_PASSWORD`, then run `./gradlew :app:assembleRelease`.
- **Sideloading `app-release.apk` (`app/build/outputs/apk/release/app-release.apk`):**
  - **Via USB / ADB:** `adb install -r app/build/outputs/apk/release/app-release.apk` *(if switching between debug-signed and release-key-signed builds, run `adb uninstall com.mizan.atlas` first)*.
  - **Directly on-device:** copy `app/build/outputs/apk/release/app-release.apk` to the phone, tap it in **Files**, and allow **Install unknown apps** when prompted.
- **Macrobenchmarks & Baseline Profiles:** Run on a physical device with `./gradlew :benchmark:connectedBenchmarkAndroidTest`. Static startup rules ship in `app/src/main/baseline-prof.txt`.

### Running Tests & Static Checks

```bash
# Android unit tests & Detekt
./gradlew :app:testDebugUnitTest :app:detekt

# Cloudflare Worker typecheck & Vitest suite
cd worker
npm install
npm run typecheck
npm test
```

### Cloudflare Worker (Local & Deploy)

```bash
cd worker

# Local dev server
npm run dev

# 1. Authenticate Wrangler (once per machine)
npx wrangler login

# 2. Create the KV namespace and copy the returned id into worker/wrangler.toml
#    under [[kv_namespaces]] (binding = "ATLAS_KV", id = "...")
npx wrangler kv namespace create ATLAS_KV

# 3. Configure required Worker secrets (paste your NASA FIRMS MAP key when prompted)
npx wrangler secret put NASA_FIRMS_MAP_KEY

# 4. Deploy the Worker and register all 5 Cron Triggers
npx wrangler deploy

# 5. Read live request & cron logs
npx wrangler tail

# 6. Verify deployed endpoints
curl -i https://atlas-api.<your-subdomain>.workers.dev/v1/manifest
curl -i https://atlas-api.<your-subdomain>.workers.dev/v1/news?limit=10
```

---

## Data Sources & Attribution

| Domain | Source | Notes |
| --- | --- | --- |
| **Basemap Tiles** | OpenFreeMap & OpenStreetMap | Vector styles (`dark`, `positron`) |
| **Earthquakes** | USGS Earthquake Hazards Program | All-day GeoJSON feed |
| **Active Wildfires** | NASA FIRMS | `MODIS_NRT` 24h rolling regional merge |
| **Disasters** | GDACS | Global disaster RSS alerts |
| **Weather Alerts** | NOAA / National Weather Service | Active US alerts (`api.weather.gov`) |
| **Internet Outages** | IODA (Georgia Tech) | 24h alert window (`v2/outages/alerts`) |
| **Conflict Events** | UCDP (Uppsala University) | Requires `UCDP_ACCESS_TOKEN` (empty until provisioned) |
| **News** | BBC, Al Jazeera, NPR & GDELT DOC 2.0 | 13 RSS feeds + GDELT merge |
| **Markets & FX** | ECB / Frankfurter & FRED | Daily / EOD delayed reference series |

Full source attributions are listed in [ATTRIBUTION.md](ATTRIBUTION.md) and inside the app under **Settings → About & attributions**.

---

## Technical Architecture

```
Atlas/
├── app/
│   └── src/main/java/com/mizan/atlas/
│       ├── data/            # Ktor API client, Room DB/DAOs, DataStore, repositories, alert evaluator
│       ├── di/              # Hilt dependency injection modules
│       ├── ui/
│       │   ├── alerts/      # Thresholds, quiet hours TimePicker, alert history
│       │   ├── components/  # AtlasTopBar, StateHost, shared UI states
│       │   ├── feed/        # Search, region chips, list-detail news & Custom Tabs
│       │   ├── map/         # MapLibreView, MapLayerStyling, cluster sheet, detail panes
│       │   ├── markets/     # Delayed FX & macro cards with Vico sparklines
│       │   ├── settings/    # Theme, units, data saver, about & attributions
│       │   └── theme/       # Tokens, Typography, Shapes, Motion
│       └── workers/         # WorkManager periodic alert check & notifications
├── worker/
│   ├── src/                 # Cloudflare Worker router, KV cache, cron pollers & normalizers
│   └── test/                # Vitest unit & contract tests
├── benchmark/               # Macrobenchmark & Baseline Profile module
└── fixtures/                # Saved upstream responses for deterministic parser tests
```

- **Android Stack:** Kotlin, Jetpack Compose, Material 3 Adaptive (`NavigationSuiteScaffold`, `NavigableListDetailPaneScaffold`), Dagger Hilt, Room, DataStore Preferences, Ktor Client, Coil 3, MapLibre Native, Vico, WorkManager.
- **Backend Stack:** TypeScript Cloudflare Worker, Workers KV, 5 Cron Triggers, Vitest.

---

## Documentation & Project Index

- [PROJECT_BRIEF.md](PROJECT_BRIEF.md) — Product specification and operating rules
- [DESIGN_SPEC.md](DESIGN_SPEC.md) — Approved UI, token, and motion specification
- [openapi.yaml](openapi.yaml) — Shared API contract between Worker and Android app
- [DECISIONS.md](DECISIONS.md) — Architectural and tooling decisions
- [ATTRIBUTION.md](ATTRIBUTION.md) — Required basemap and data-source attributions
- [MILESTONE_REPORT.md](MILESTONE_REPORT.md) — Factual milestone verification reports
- [OPEN_QUESTIONS.md](OPEN_QUESTIONS.md) — Unresolved external source and configuration questions
