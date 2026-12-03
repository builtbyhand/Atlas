# Atlas

Native Android global situational-awareness app (`com.mizan.atlas`) with a TypeScript Cloudflare Worker backend.

## Repository Structure

- `app/` - Single-module Android app (Kotlin, Jetpack Compose, Material 3 Adaptive, Hilt, Room, Ktor, MapLibre).
- `worker/` - Cloudflare Worker (`atlas-api`) serving `/v1/*` endpoints backed by Workers KV and Cron Triggers.
- `fixtures/` - Saved real responses from upstream public data sources for parser and contract tests.
- `openapi.yaml` - Shared API contract between the Worker and Android app.
- `DESIGN_SPEC.md` - Approved one-page UI, token, and motion specification.
- `PROJECT_BRIEF.md` - Product specification and operating rules.
- `DECISIONS.md` - Architectural and tooling decisions.
- `OPEN_QUESTIONS.md` - Unresolved external source and configuration questions.
- `ATTRIBUTION.md` - Required attributions for basemaps and data sources.
- `MILESTONE_REPORT.md` - Factual milestone verification reports.

## Build and Test Commands

### Android App
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:detekt
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

`ATLAS_API_BASE_URL` defaults to the value in `gradle.properties` (`https://atlas-api.mizanmuhammad20.workers.dev`) and can be overridden per build:
```bash
./gradlew :app:assembleDebug -PATLAS_API_BASE_URL=https://atlas-api.<your-subdomain>.workers.dev
```

### Signed Release Builds, Sideloading & Baseline Profiles (M7)
- **Release signing & fallback:** By default, `./gradlew :app:assembleRelease` **falls back to debug signing when no release keystore is configured** (so fresh clones build out of the box, but the resulting `app-release.apk` is signed with the debug key and is not Play-Store-ready). To sign with a real release key, add `keystore.properties` in the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or export `ATLAS_KEYSTORE_PATH`, `ATLAS_KEYSTORE_PASSWORD`, `ATLAS_KEY_ALIAS`, and `ATLAS_KEY_PASSWORD`, then run `./gradlew :app:assembleRelease`.
- **Sideloading `app-release.apk` (`app/build/outputs/apk/release/app-release.apk`):**
  - Via USB / ADB (with USB Debugging enabled): `adb install -r app/build/outputs/apk/release/app-release.apk` (if switching between a debug-signed and release-key-signed APK with a different signature, run `adb uninstall com.mizan.atlas` first).
  - Directly on-device: copy `app/build/outputs/apk/release/app-release.apk` to the phone (USB / Drive / local transfer), tap it in the **Files** app, and allow **Install unknown apps** for your file manager when prompted.
- **Macrobenchmarks & Baseline Profiles:** Run on a physical device with `./gradlew :benchmark:connectedBenchmarkAndroidTest`. Static startup rules ship in `app/src/main/baseline-prof.txt`.

### Cloudflare Worker (Local & Deploy)
```bash
cd worker
npm install
npm run typecheck
npm test

# Local dev server
npm run dev

# 1. Authenticate Wrangler (once per machine)
npx wrangler login

# 2. Create the KV namespace and copy the returned id into worker/wrangler.toml
#    by uncommenting [[kv_namespaces]] (binding = "ATLAS_KV", id = "...")
npx wrangler kv namespace create ATLAS_KV

# 3. Configure required Worker secrets (paste your NASA FIRMS MAP key when prompted)
npx wrangler secret put NASA_FIRMS_MAP_KEY

# 4. Deploy the Worker and register all 5 Cron Triggers
npx wrangler deploy

# 5. Read live request & cron logs (or inspect Workers & Pages -> atlas-api -> Logs in Cloudflare Dashboard)
npx wrangler tail

# 6. Verify deployed endpoints
curl -i https://atlas-api.<your-subdomain>.workers.dev/v1/manifest
curl -i https://atlas-api.<your-subdomain>.workers.dev/v1/news?limit=10
```
