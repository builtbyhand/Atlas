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

### Cloudflare Worker (Local & Deploy)
```bash
cd worker
npm install
npm run typecheck
npm test

# Local dev server
npm run dev

# First-time KV setup & deploy
npx wrangler login
npx wrangler kv namespace create ATLAS_KV
# Paste the returned namespace id into worker/wrangler.toml under [[kv_namespaces]]
npm run deploy
```
