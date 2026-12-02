# Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-12-01 | Copy brief to `PROJECT_BRIEF.md` | Section 1 and Section 18 require `PROJECT_BRIEF.md` in the repo root; confirmed by user. |
| 2026-12-01 | Use Ktor client with `kotlinx.serialization` and OkHttp | Section 2 required choosing one of Ktor or Retrofit; user selected Ktor client. |
| 2026-12-01 | Use detekt for static analysis and lint | Section 13 required choosing one of ktlint or detekt; user selected detekt. |
| 2026-12-01 | Apply antislop in `during` mode | User selected `during` mode for UI and copy rules. |
| 2026-12-01 | Approve One-Page Design Spec (dark-first slate/cyan palette, `Motion` tokens, `StateHost`, `NavigationSuiteScaffold`) | Approved by user per Section 11 before building UI. |
| 2026-12-01 | Use Gradle `9.6.0`, AGP `9.5.0`, `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`, `compose-bom = 2026.09.00`, Hilt `2.60.1`, Detekt `2.0.0-alpha.7` | Host runs OpenJDK 25 (requires Gradle 9.6.0); AGP 9.5.0 removes `kotlin-android` plugin and requires Hilt `2.60.1` + Detekt 2.0; installed SDK platform `android-37.0` supports `compose-bom 2026.09.00`. |
| 2026-12-01 | MapLibre `13.7.1` in `AndroidView` (planned M1) | Official `org.maplibre.gl:android-sdk:13.7.1` verified; lifecycle wired directly to `Activity`/`MapView`. |
| 2026-12-02 | Use `androidx.compose.material:material-icons-extended` (`Icons.Outlined.*` / `Icons.AutoMirrored.Outlined.*`) | Provides the outlined Material icon set natively in Compose without bundling individual XML vectors; custom Material Symbols XML vectors can supplement if a specific glyph is absent. |
