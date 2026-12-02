# Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-12-01 | Copy brief to `PROJECT_BRIEF.md` | Section 1 and Section 18 require `PROJECT_BRIEF.md` in the repo root; confirmed by user. |
| 2026-12-01 | Use Ktor client with `kotlinx.serialization` and OkHttp | Section 2 required choosing one of Ktor or Retrofit; user selected Ktor client. |
| 2026-12-01 | Use detekt for static analysis and lint | Section 13 required choosing one of ktlint or detekt; user selected detekt. |
| 2026-12-01 | Apply antislop in `during` mode | User selected `during` mode for UI and copy rules. |
| 2026-12-01 | Use Gradle `9.6.0`, AGP `9.5.0`, `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`, `compose-bom = 2026.09.00`, Hilt `2.60.1`, Detekt `2.0.0-alpha.7` | Host runs OpenJDK 25 (requires Gradle 9.6.0); AGP 9.5.0 removes `kotlin-android` plugin and requires Hilt `2.60.1` + Detekt 2.0; installed SDK platform `android-37.0` supports `compose-bom 2026.09.00`. |
| 2026-12-01 | MapLibre `13.7.1` in `AndroidView` (M1) | Official `org.maplibre.gl:android-sdk:13.7.1` verified; lifecycle wired directly to `Activity`/`MapView`. |
| 2026-12-02 | Use `androidx.compose.material:material-icons-extended` (`Icons.Outlined.*` / `Icons.AutoMirrored.Outlined.*`) | Provides the outlined Material icon set natively in Compose without bundling individual XML vectors; custom Material Symbols XML vectors can supplement if a specific glyph is absent. |
| 2026-12-02 | `DESIGN_SPEC.md` approved as written | User approved `DESIGN_SPEC.md` (dark-first slate/cyan palette, IBM Plex Sans, `Motion` tokens, `StateHost`, `NavigationSuiteScaffold`). |
| 2026-12-02 | Cloudflare Workers KV free-plan write budget (340 max writes/day across 6 layers) | Current KV free-plan limits (`https://developers.cloudflare.com/kv/platform/limits/`): 100,000 reads/day, 1,000 writes/day (1/sec per key), 1,000 deletes/day, 1,000 list/day, 1 GB storage, 00:00 UTC reset. Budget using 1 key per layer (`layer:<id>`) + ETag/hash skip-if-unchanged: `earthquakes` (15m = 96), `weather_alerts` (15m = 96), `wildfires` (30m = 48), `disasters` (30m = 48), `outages` (30m = 48), `conflict` (6h = 4) = 340 max writes/day. |
| 2026-12-02 | Stay on Cloudflare Workers Free plan with scoped-down cron architecture | User approved staying on Free plan (`10 ms` CPU cap). Isolate cron invocations (`*/15`, `10,40`, `20,50`) and rotate NASA FIRMS regional bounding boxes capped at 1,000 rows/run (`~3.81 ms` CPU) so each invocation stays under `10 ms` CPU. |
| 2026-12-02 | M4 Option B: Workers Free plan + `WorkManager` local notifications | User selected Option B over Workers Paid + FCM. Removed `google-services` plugin and Firebase dependencies so fresh clones build without `app/google-services.json`. Lowered wildfire cap to 200 rows/region (800 merged total, `5.57 ms` CPU < `8 ms`). Deployed `atlas-api` to `https://atlas-api.mizanmuhammad20.workers.dev` with `ATLAS_KV` (`8741aa3920004b1d83553271ba0a5c35`) and 5 Cron Triggers. |
