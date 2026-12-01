# Atlas: Android Build Brief v2

Native Android global-monitor app. Ad-free, map-first, responsive from small phones to tablets and foldables, with rich animation throughout. This replaces the earlier brief. Save it in the repo root as `PROJECT_BRIEF.md` and start every session with: *"Read PROJECT\_BRIEF.md and the skills folder fully before doing anything."*

## 0. Operating rules (non-negotiable)

1. **Make no product, architecture, library, or design decisions that are not in this brief.** If something is missing or ambiguous, stop and ask. Record answers in `DECISIONS.md`.
2. **Never invent an API endpoint, parameter, response field, package name, or version.** Verify every external call and library API against official docs (Context7 MCP and fetch) before writing it. If you cannot verify it, mark `TODO(verify)` and ask.
3. **Work in vertical slices, one milestone at a time** (Section 14). Do not start the next one until I approve.
4. **Every data source gets a saved real-response fixture** in `/fixtures` and a parser test. No parser is written from imagination.
5. **Surgical changes only.** No refactors or reformatting unrelated to the task.
6. **Simplicity first.** No abstraction or module split without a stated need in this brief.
7. **Before coding each milestone, post a short plan** (files, success criteria, risks). After coding, run build and tests and report real output, never claims.
8. **No ads, no ad SDKs, no analytics or tracking SDKs, no third-party crash reporters.** Ever.

## 1. Product

A fast, ad-free global situational-awareness app. A full-screen vector map with toggleable live layers (earthquakes, wildfires, disasters, weather alerts, conflict, outages; flights and ships later), a region-filtered news feed, a markets and macro panel, and push alerts. Inspired by the World Monitor dashboard but built independently on public data sources. It must never lag, and it must look and feel premium, with fluid motion.

**Out of scope for v1:** AI or LLM features, accounts, social features, iOS, in-app purchases, live flights and ships (Milestone 6 only).

## 2. Locked decisions

- **Language/UI:** Kotlin, Jetpack Compose, Material 3. Single Activity, single `app` module for v1.
- **Map:** MapLibre Native for Android, GeoJSON sources, clustering, vector tiles. Basemap from **OpenFreeMap** (no key). Verify the current style URL.
- **Architecture:** MVVM with unidirectional state (ViewModel + StateFlow), repositories, Hilt.
- **Storage:** Room for layer snapshots and news, DataStore for settings.
- **Networking:** Ktor client or Retrofit with kotlinx.serialization (choose one at the start, record it, stick to it). OkHttp with ETag/conditional requests, gzip or brotli.
- **Background:** WorkManager for refresh, Firebase Cloud Messaging for push (the only Google service allowed).
- **Adaptive UI:** Material 3 adaptive libraries (window size classes, `NavigationSuiteScaffold`, `ListDetailPaneScaffold`/`SupportingPaneScaffold`) plus Jetpack WindowManager for foldables. Verify exact artifact names and stability via Context7.
- **Animation:** Compose animation APIs, shared element transitions, Lottie for Compose, AGSL shaders (API 33+ with fallback). See Section 9.
- **Charts:** Vico. **Images:** Coil. **Icons:** Material Symbols (outlined). No emoji as icons.
- **Backend:** Cloudflare Workers (TypeScript) with Cron Triggers, KV for hot snapshots, R2 optional. The app talks **only** to this backend, never to upstream sources.
- **SDK levels:** minSdk 26. compileSdk and targetSdk: latest stable per official Android docs. Use a Gradle version catalog and look up current stable versions; do not guess.
- **Performance tooling:** Baseline Profiles, Macrobenchmark, JankStats.

## 3. Skills to load first

Skills folder: `/home/mizan/Android Projects/Atlas/.agents` (I will fill in the path). Read every file completely before writing code or UI, and follow them throughout:

- `unslop` and `antislop`: quality rules for code comments, UI text, commit messages, docs. No filler or generic marketing phrasing.
- `ui-ux-pro-max`: governs all visual and interaction design.
- `karpathy` skills: governs how you work (think before coding, simplicity, surgical changes, verify against goals).

The **brief wins on scope and tech; the skills win on design quality and working style.** Never assume what a skill says; open and read it. If unsure, ask.

## 4. MCP servers and tools

Configure before starting; verify each install command from its own README.

- **Context7** (required): current docs for MapLibre, Compose, Material 3 adaptive, Hilt, Room, Ktor, Vico, Lottie, Cloudflare Workers, Firebase.
- **Fetch/web**: read official API docs and save real sample responses.
- **GitHub MCP** (optional) and **Cloudflare MCP** (optional).
- **Android tooling**: Gradle wrapper and `adb` in the terminal. Run on emulators and check the result instead of assuming.

If an MCP server fails or is missing, tell me. Do not work around it by guessing.

## 5. Architecture

```
Upstream sources -> Cloudflare Worker (cron poll, normalize, cache in KV) -> Atlas API -> Android app (Room cache, MapLibre)
                                                                      \-> FCM push (severity alerts)
```

One light request instead of 20 upstream calls, hidden keys, rate-limit control, uniform data, delta updates. This is the largest factor in smoothness.

**Feature schema (all map layers):** GeoJSON `Feature`, `Point` geometry unless stated, `properties`: `id` (stable, source-prefixed), `layer`, `title`, `severity` (0 to 4), `time` (ISO 8601 UTC), `source`, `url` (optional), `meta` (small, layer-specific).

**Endpoints (v1):**

- `GET /v1/manifest`: layers with `updatedAt`, `count`, `ttlSeconds`.
- `GET /v1/layers/{layer}?since={iso}&bbox={w,s,e,n}`: FeatureCollection with `ETag`/`304`. Documented max feature count per response.
- `GET /v1/news?region={code}&limit={n}&cursor={c}`: paginated, deduplicated.
- `GET /v1/markets`: indices, FX, commodities, macro series snapshot.
- `POST /v1/devices`: register FCM token with regions and minimum severity.

Write `openapi.yaml` in M0 and generate Android client types from it. App and backend must agree on this file.

## 6. Data sources (verify every one before use)

**V** = believed correct, still verify; **K** = needs a free key (I provide it; use Worker secrets, never hardcode); **?** = uncertain, check access terms first.

- **Earthquakes (V):** USGS GeoJSON summary feeds, `https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/{magnitude}_{period}.geojson`.
- **Wildfires (K):** NASA FIRMS area API (CSV), needs a MAP\_KEY. Check products and rate limits.
- **Disasters (V):** GDACS event feeds (RSS and API). Verify current paths.
- **Humanitarian reports (?):** ReliefWeb API. Check whether an approved app name is required.
- **Weather alerts (V):** US NWS `https://api.weather.gov/alerts/active`, needs a descriptive `User-Agent`. US only.
- **Forecasts (V):** Open-Meteo `https://api.open-meteo.com/v1/forecast`. Check non-commercial terms.
- **News (V):** GDELT DOC 2.0 `https://api.gdeltproject.org/api/v2/doc/doc` plus RSS feeds from my `feeds.json`. Do not invent feed URLs.
- **Conflict (?):** UCDP API. Check whether a token is now required. No ACLED unless I provide credentials.
- **Outages (?):** IODA and/or Cloudflare Radar. Check access terms and keys.
- **Macro and markets (K):** FRED for macro. For quotes and FX, ask me which free source to use; do not pick one.
- **Flights (?, M6 only):** OpenSky and/or adsb.lol. Check rate limits and anonymous access.
- **Ships (K, M6 only):** AISStream WebSocket, needs a key.
- **Basemap (V):** OpenFreeMap style and tiles.

The Worker must respect rate limits and caching headers, send a proper `User-Agent`, fall back to the last good snapshot on failure, and carry required attribution. Keep `ATTRIBUTION.md` and an in-app About screen with credits.

## 7. Screens and behaviour

1. **Map (home):** full-screen map, layer chips and sheet, feature detail sheet, collapsible legend.
2. **Feed:** news filtered by map region or chosen region, pull to refresh, articles in Custom Tabs.
3. **Markets:** indices, FX, commodities, macro with sparklines.
4. **Alerts:** recent alerts plus settings (regions, minimum severity, quiet hours).
5. **Settings:** layer defaults, refresh interval, data saver, units, theme, About and attributions.

**Behaviour:**

- **Offline-first:** open instantly on the last Room snapshot, refresh in the background, show per-layer freshness ("Updated 4 min ago").
- **Layers load on demand.** Disabled layers hold no memory and make no requests.
- **Rendering:** MapLibre GeoJSON sources, clustering, data-driven styling by severity. Never one Compose element or view per marker.
- **Viewport-aware:** request by bounding box where supported, cap points per layer.
- **Errors:** specific, calm message plus retry. No blank screens or endless spinners.
- **Accessibility:** TalkBack labels, 48dp touch targets, WCAG AA contrast, font scaling up to the largest system setting without clipping.

## 8. Responsive and adaptive layout (required)

The app must work properly on every Android form factor: small and large phones, foldables (open, closed, tabletop, book posture), tablets, Chromebooks, landscape, split-screen, and freeform resizable windows. Layout is driven by **window size class, not device type**. Do not lock orientation. Do not assume a screen size.

**Window size classes and layouts:**

- **Compact width (most phones, portrait):** bottom `NavigationBar`, full-screen map, detail and layer controls in bottom sheets, feed and other screens full-screen.
- **Medium width (foldables open, small tablets, large phones in landscape):** `NavigationRail` on the left, map fills the rest, detail and layer controls in a side sheet or supporting pane instead of covering the map.
- **Expanded width (tablets, desktop-mode windows):** permanent navigation (rail or drawer via `NavigationSuiteScaffold`), map plus a persistent supporting pane. Feed and Alerts use a list-detail layout (`ListDetailPaneScaffold`); Markets shows a chart grid next to a detail pane.
- **Height classes:** handle compact height (phone landscape) by collapsing top bars and moving controls to the side.

**Requirements:**

- Window size is observed live. Resizing the window, folding or unfolding, rotating, or entering split-screen must **not** lose state, reload data, or reset the map camera. State lives in ViewModels and saved state, not in the Activity.
- Foldables: use Jetpack WindowManager for fold and hinge awareness. Never place critical controls across a hinge. Support tabletop posture on the map (map on the top half, controls on the bottom).
- Edge-to-edge with correct window insets everywhere (status, navigation, display cutout, IME).
- Max content width on very large screens for text-heavy screens (Settings, article lists) so lines do not stretch. The map always fills available space.
- Support mouse, trackpad, and keyboard: hover states, scroll-wheel zoom on the map, focus rings, tab order, keyboard shortcuts for layer toggles.
- Stylus and multi-touch are not special-cased. Touch targets remain 48dp minimum.
- Predictive back and large-screen back behaviour per current Android guidance.
- Meet Google's current **large screen app quality** guidelines. Look up the checklist and report against it at M2 and M7.
- Test matrix: Pixel-class phone, small phone, Pixel Fold-class foldable, Pixel Tablet-class tablet, and a resizable emulator. Provide screenshots per size class in each milestone report.

## 9. Motion and animation (required, not optional)

The app should feel alive and high-end. Rich animation is a core part of the product, and it must stay smooth.

**Toolkit (verify current APIs in Context7):**

- Compose: `AnimatedVisibility`, `AnimatedContent`, `Crossfade`, `animate*AsState`, `updateTransition`, `Animatable`, spring and tween specs, `Modifier.animateItem` for lists, `graphicsLayer` for GPU-only property animation.
- **Shared element transitions** (`SharedTransitionLayout`) between list items and detail views.
- **Material 3 Expressive** motion and components: use if available in a stable Material 3 release, otherwise record the decision and use standard Material 3 motion.
- **Lottie for Compose** for illustrative and state animations (empty, success, loading). Optimized JSON files only.
- **AGSL `RuntimeShader`** for premium effects (for example subtle map-overlay glow, animated gradients) on API 33+, with a static fallback on lower API levels.
- **MapLibre:** animated camera (fly-to with easing), animated layer property changes, pulsing rings for new or high-severity events, smooth cluster expand and collapse. Verify how to animate layer properties efficiently without recreating sources.
- **Haptics** for key interactions (toggling a layer, snapping a sheet, receiving a critical alert in the foreground).

**Required animations:**

- Screen and tab transitions (shared axis or container transform), predictive back animations.
- Bottom sheet and side-pane physics: spring settle, drag-linked content changes.
- Layer toggles: chip and switch state animation, plus points fading and scaling in on the map as the layer turns on.
- Map: new-event pulse, severity ripple on selection, camera fly-to when opening an alert, cluster animation.
- Lists: staggered entrance, item reorder and insert animation, sticky header transitions.
- Markets: rolling number counters, sparkline draw-in, colour transitions on up and down moves.
- Loading: shared shimmer skeleton, then a content crossfade. No spinner-only states.
- Pull-to-refresh with a custom animated indicator.
- Responsive transitions: layouts animate smoothly between window size classes (for example bottom sheet to side pane) instead of jumping.
- Onboarding and empty or error states with Lottie.

**Motion rules:**

- Define a motion system once: durations, easing curves, and spring parameters as tokens (for example `Motion.fast`, `Motion.standard`, `Motion.emphasized`). No ad-hoc values in screens.
- Every animation is deliberate and consistent. Motion explains state change or draws attention to something that matters. No decorative bouncing for its own sake.
- Animate on the GPU path (`graphicsLayer`, drawing lambdas, `derivedStateOf`). Avoid triggering recomposition every frame.
- Respect the system animation scale and reduced-motion setting: when animations are off or reduced, replace motion with instant or crossfade equivalents. The app must remain fully usable.
- Do **not** remove or weaken animations to hit a size target. If an animation drops frames, fix the implementation (hoist state, defer reads, use `graphicsLayer`), do not delete the animation. Report the frame data.
- Only AGSL shader effects may degrade on old devices, and only to a static equivalent.

## 10. Component inventory (use only these)

If a screen needs a component not listed, stop and ask. Do not hand-roll what Material 3 already provides. Verify each API in the current docs first.

**Global:** `NavigationSuiteScaffold` (bar, rail, or drawer by window size), top app bars, Navigation Compose with type-safe routes, `MaterialTheme` with custom `ColorScheme`, `Typography`, and `Shapes` from the Section 11 tokens, `SnackbarHost`, one shared shimmer skeleton, one shared `StateHost` composable for loading, empty, error, and offline states.

**Map:** MapLibre in an `AndroidView` (or an official MapLibre Compose wrapper if Context7 confirms it is maintained; record the choice). `FilterChip` row in a `LazyRow`. `ModalBottomSheet` (compact) and side sheet or supporting pane (medium and expanded) for layers and details. Collapsible legend, `SmallFloatingActionButton` for location and reset-north (permission requested only on tap), one shared severity badge.

**Feed:** `LazyColumn` with one `NewsItem` row (headline, source, relative time, optional Coil thumbnail), `PullToRefreshBox`, `SearchBar`, region `FilterChip`s, Custom Tabs. Expanded: list-detail layout. Stable keys on all items.

**Markets:** `LazyColumn` or adaptive grid of `MarketRow`/chart cards with Vico sparklines, `SegmentedButton` for range (1D, 1W, 1M, 1Y). One card style, defined once.

**Alerts:** `LazyColumn` grouped by day with sticky headers. Settings via `ListItem` rows with `Switch`, discrete severity `Slider`, region `FilterChip`s, `TimePicker` dialog for quiet hours. One notification channel per severity band.

**Settings:** `ListItem` preference rows, `RadioButton` groups in dialogs, About screen rendered from attribution data.

**Rules:** one spacing scale (for example 4, 8, 12, 16, 24, 32 dp) and one corner-radius scale, defined once. Every composable has `@Preview` in light and dark and in compact, medium, and expanded widths, with realistic fake data (no lorem ipsum, no "Item 1"). Stateless composables take state and callbacks; state lives in ViewModels.

## 11. Design direction

The skills define the details. These constraints apply on top:

- Feels like a precise instrument, not a template: content-led, map-first, dense but calm.
- Dark theme is primary, with a fully designed light theme. Define semantic colour tokens (surface, on-surface, severity 0 to 4, accent) once and use only tokens.
- One typeface family (variable font preferred) with a defined type scale.
- **Banned:** purple-to-blue gradients, glassmorphism everywhere, emoji as icons, generic hero copy, shadows on everything, random rounded-card grids, lorem ipsum, placeholder charts, stock illustrations.
- All UI text is specific and plain. Follow `unslop` and `antislop`.

Before building any screen, produce a one-page design spec covering layout at compact, medium, and expanded widths, tokens, motion behaviour, and the loading, empty, error, and offline states. Wait for my approval.

## 12. Performance and asset budgets

**App size is not a constraint.** Do not cut features, animations, shaders, or components to shrink the APK or AAB. Report the size each milestone for information only.

**Speed is a hard constraint, especially asset and data loading:**

- Cold start to interactive map under 2 seconds on a mid-range device with cached data.
- Pan and zoom at 60 fps (120 fps where the display supports it) with 20,000 points loaded and clustering on.
- Under 3% janky frames in Macrobenchmark scenarios, including animated transitions and window resizing.
- **Assets:** images as WebP or AVIF, icons as vectors, Lottie files minified, fonts subset to the needed glyphs, video only if I approve it. Load images at display size through Coil with memory and disk caching. Preload only first-screen assets and lazy-load the rest. Use Android App Bundle with density and ABI splits. If any asset pack exceeds a sensible size, propose Play Asset Delivery and ask.
- **Network:** compress responses (brotli or gzip), use HTTP/2, ETags, delta updates by `since`. MapLibre ambient tile cache enabled with a sensible size limit.
- **Startup:** Baseline Profiles generated and shipped, nothing heavy in `Application.onCreate`.
- **Battery:** WorkManager with sensible constraints, no wake locks, no polling loops.
- **Memory:** no leaks (LeakCanary in debug builds only).

Measure with the Section 2 tooling and report real numbers each milestone.

## 13. Testing and quality

- Parser tests for every source using saved fixtures. Contract tests of Worker responses against `openapi.yaml`.
- ViewModel unit tests for state transitions.
- Instrumented UI tests per screen **at compact, medium, and expanded widths**, including a rotation and a resize without state loss.
- Macrobenchmark scenarios for startup, map pan with all layers on, list scroll, and screen transitions.
- Lint and static analysis (ktlint or detekt; choose one and record it) must pass.

## 14. Milestones (stop for my approval after each)

- **M0: Foundations.** Repo layout, version catalog, `DECISIONS.md`, `ATTRIBUTION.md`, `openapi.yaml`, empty Worker with `/v1/manifest`, app that launches. Adaptive scaffold in place (compact, medium, expanded), motion tokens defined, theme tokens defined. Verify all Section 6 sources and save fixtures.
- **M1: Map core.** Basemap, earthquakes end to end (Worker, API, Room, MapLibre), clustering, detail sheet and side pane, freshness indicator, first map animations (pulse, fly-to).
- **M2: More layers.** Wildfires, GDACS disasters, NWS alerts, layer sheet and legend, layer toggle animations. Run performance benchmarks and the large-screen quality checklist.
- **M3: News feed.** RSS and GDELT, region filtering, deduplication, list-detail layout, shared element transitions, staggered list motion.
- **M4: Alerts.** FCM registration, severity-based push from the Worker, alert settings, quiet hours.
- **M5: Markets and macro.** Markets screen with Vico sparklines and number counters, plus conflict and outage layers once access terms are confirmed.
- **M6: Flights and ships (optional).** Only after my approval, with a rate-limit and rendering plan first.
- **M7: Polish and release.** Baseline Profiles, accessibility pass, motion pass, large-screen quality report, About and attributions, signed release build, Play Store listing checklist.

## 15. Anti-hallucination protocol

- Before writing code that calls something unverified, stop and verify it.
- If a library API differs from memory, trust the docs, not memory.
- Never claim a build, test, benchmark, or screenshot passed unless you ran it and can show the output.
- Never silently substitute a library, data source, component, or design. Ask.
- If a task needs a decision not covered here, write the options and trade-offs in three to five lines and ask me to choose.
- Keep `DECISIONS.md` (date, decision, reason) and `OPEN_QUESTIONS.md` current.

## 16. Non-goals

No AI features, accounts, ads, tracking, iOS, web version, or Rust UI framework. No scraping of World Monitor or any site without a public API. No copying of World Monitor's code, assets, or branding.

## 17. Definition of done (per milestone)

1. Builds clean from a fresh clone using the documented commands.
2. All tests and lint pass, with output shown.
3. Runs on the test matrix (phone, foldable, tablet, resizable), with screenshots per size class.
4. Animations demonstrated working, with frame-timing data against Section 12.
5. Performance numbers reported against Section 12.
6. `DECISIONS.md` and `ATTRIBUTION.md` up to date.
7. UI reviewed against the skill files, with deviations listed.

## 18. First message to the agent

> Read `PROJECT_BRIEF.md` and every file in the skills folder completely. Then reply with: (1) a five-line summary of the project, (2) any ambiguities or missing information to resolve before M0, (3) the exact MCP servers you have access to right now, and (4) your plan for M0. Do not write code yet.

## 19. Project identity and resolved decisions

These override any placeholder earlier in this brief.

- **App name:** Atlas.
- **Package name / applicationId:** `com.mizan.atlas`. Use it for the Gradle namespace, the Firebase Android app registration, and all notification channel IDs.
- **News feeds:** use the verified list in `feeds.json` in the repo root. Do not add or change feeds without asking me. Verify each URL again when building the Worker and save a real response in `/fixtures`.
- **Setup status:** I handle accounts, API keys, and secrets myself, following `SETUP_GUIDE.md`. Never ask me to paste a key into chat or a file. Tell me the exact secret name you need and I will add it with `wrangler secret put`.
- **Quote and FX source:** undecided. Do not choose one. Raise it at M5 with options, terms, and rate limits.
- **Backend hosting:** Cloudflare free plan on the `workers.dev` address. Before M0, check current free-plan limits and tell me whether Atlas fits.
- **Analytics:** Firebase project must have Google Analytics disabled. No analytics SDKs in the app.

## 20. Testing policy: no emulators, real-device test by me (overrides earlier sections)

No emulator or physical device is available during the build. I will test on my own real device after the build and report back. This section overrides every earlier instruction that requires running the app on an emulator or device.

**Do not** start emulators, and **never claim** that something works at runtime (rendering, animation smoothness, map behaviour, push delivery, frame rate, startup time) unless you have real evidence for it. Anything not verified at runtime must be labelled **"unverified at runtime"** in the milestone report.

**What you verify instead, and must report with real output:**

- Gradle build succeeds for debug and release variants.
- Unit tests, ViewModel tests, parser tests against fixtures, and Worker contract tests pass.
- Lint and static analysis pass.
- Worker runs locally and returns valid responses (for example with `wrangler dev` and local tests). Check the current tooling in Context7.
- Compose `@Preview` coverage at compact, medium, and expanded widths, light and dark. If the official Compose Preview Screenshot Testing tooling (or an equivalent JVM-based screenshot approach) is confirmed by Context7 to be stable, propose it and ask me before adding it. Do not add it silently.

**Overrides to earlier sections:**

- **Section 0, rule 7, and Section 17, items 3 to 5:** replace "runs on the test matrix, with screenshots, with frame-timing data" with "builds, passes tests and lint, and ships with the real-device checklist below".
- **Section 8 test matrix:** not run by you. Write the responsive code and previews carefully, and put every size-class and fold behaviour into my real-device checklist.
- **Section 12:** the budgets remain **design targets**, not measured results. Build to meet them (state hoisting, `graphicsLayer`, clustering, caching, lazy loading) and list the places most likely to miss them. Never report numbers you did not measure.
- **Section 13:** write instrumented UI tests and Macrobenchmark scenarios as code, but do not run them. Mark them "written, not run". Set up Baseline Profile generation (module, script, documented command) in M7 so I can run it on my device.
- **Milestone M2** no longer includes running benchmarks. It includes writing them.

**Because nothing is runtime-tested, write defensively:**

- Handle MapLibre `MapView` lifecycle exactly as the docs require (create, start, resume, pause, stop, destroy, low memory, and config changes).
- No disk, network, or JSON parsing on the main thread. Enable `StrictMode` in debug builds.
- Every nullable external field is handled. Parsers never crash on missing or unexpected data.
- Permissions are requested only when needed, with a graceful denied state.
- Animations never block the main thread and always respect the system animation scale.
- Add a visible but unobtrusive debug-only overlay (frame stats, layer counts, last refresh) toggled from Settings in debug builds, to help my real-device testing.

**End of every milestone, deliver:**

1. A debug APK path (and the exact Gradle command that built it), ready for me to install.
2. A **real-device test checklist** for that milestone, as short numbered steps with expected results. Include rotation, window resize or split-screen, fold or unfold (if my device supports it), animation behaviour, offline mode, and scrolling with all layers on.
3. A list of the **riskiest unverified areas** in that milestone, ranked.
4. A bug-report template for me: device model, Android version, steps, expected, actual, and the `adb logcat` command to capture the crash log if needed.

After my real-device test, I will send you the results and you fix issues one at a time, without refactoring unrelated code.

## 21. Delivery and review policy (overrides Section 20's end-of-milestone deliverables)

I will test the whole app once, on a real device, after **all** milestones are complete. I do not want per-milestone APKs, test checklists, risk lists, or bug-report templates. Skip them until the end.

Instead, work like this:

1. **Push to the Git repository after every milestone**, on its own commit or branch, with a clear commit message (`M1: map core and earthquakes layer`). Use the repo I give you. If you do not have the remote URL or push access, stop and ask.
2. **Never commit secrets:** API keys, `google-services.json`, `local.properties`, `.dev.vars`, service-account JSON, or keystores. Confirm `.gitignore` covers them before the first push, and check each push for accidental secrets.
3. **Write `MILESTONE_REPORT.md`** (update it each milestone, newest first), short and factual:
   - What was built, as a list of files and modules.
   - Real output of the build, unit tests, and lint, pasted, not summarised.
   - Anything **unverified at runtime**, labelled as such.
   - Decisions made (also in `DECISIONS.md`) and open questions (also in `OPEN_QUESTIONS.md`).
   - The commit hash that the report describes.
4. **Stop after the push and the report.** Do not start the next milestone. Another reviewer will read the repository and the report, and I will tell you to continue or what to fix. Do not merge fixes into unrelated code.
5. **Keep the repo easy to review:** small, focused commits within each milestone, a root `README.md` explaining structure and build commands, and consistent file naming.

**At the very end (after M7):** deliver one debug APK (and a release build if configured), the exact Gradle commands, and a single real-device test checklist covering the whole app: every screen, every layer, rotation, split-screen, fold or unfold if my device supports it, animations, offline mode, push alerts, and scrolling with all layers on. Include one bug-report template. Nothing else is required before that.

Everything in Section 20 about not claiming runtime behaviour, defensive coding, and labelling unverified work still applies.
