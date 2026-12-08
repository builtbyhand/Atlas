# Atlas Design Spec (Approved 2026-12-02)

**Design Read:** Native situational-awareness instrument for operators and analysts, in a quiet technical dark-first style, dial `ENERGY 1 / RHYTHM 2 / MOTION 2`.

## 1. Adaptive Layout (Window Size Class + Jetpack WindowManager)
- **Compact (`< 600dp`):** Bottom `NavigationBar` (5 destinations: Map, Feed, Markets, Alerts, Settings). Map fills the screen edge-to-edge; layer chips sit in a top `LazyRow` below status bar insets; layer controls and feature details open in `ModalBottomSheet`.
- **Medium (`600dp` to `< 840dp`):** Left `NavigationRail`; map fills remaining width; layer controls and feature details open in a side pane without covering the map. Compact height collapses top bars and moves controls to the side.
- **Expanded (`>= 840dp`):** Permanent navigation via `NavigationSuiteScaffold`. Map pairs with a persistent side detail pane (`360dp`). Feed and Alerts use `NavigableListDetailPaneScaffold`; Markets uses an adaptive chart grid plus detail pane. Text-heavy screens (Settings, Feed) cap content width at `720dp`.
- **Foldables:** WindowManager `FoldingFeature` keeps interactive controls out of hinge bounds and supports tabletop posture on Map (map on top half, controls on bottom half).
- **Camera & MapView Continuity:** One `MapView` instance is preserved across size-class layout switches; camera position (`lat`, `lon`, `zoom`, `bearing`, `tilt`) is persisted in `MapViewModel` (`SavedStateHandle`) across rotation, resize, fold, and process death.

## 2. Tokens (Color, Type, Spacing, Radius)
- **Dark Theme (primary):** Background `#0B0E11`, Surface `#12161B`, Surface Variant `#1A2028`, Hairline Outline `#2A333E`, On-Surface `#E8EDF2`, On-Surface Variant `#9AA6B2`, Accent `#4DA3FF` (`onPrimary`: `#061322`).
- **Light Theme:** Background `#F4F6F8`, Surface `#FFFFFF`, Surface Variant `#EAEFF4`, Hairline Outline `#CFD7E0`, On-Surface `#11161C`, On-Surface Variant `#4E5A66`, Accent `#0F62FE` (`onPrimary`: `#FFFFFF`).
- **Severity Scale (0 to 4):** `0: #6E7B88`, `1: #2E9E6B`, `2: #D99B26`, `3: #E06324`, `4: #D93636` (always paired with text/icon, never color alone).
- **Typography:** **IBM Plex Sans** (variable sans-serif, OFL, with system sans-serif fallback until bundled) using tabular numerals (`tnum`) for counts, coordinates, and prices. Chosen for technical legibility at dense map-overlay and table sizes without falling back to generic AI defaults (Inter, Geist, Space Grotesk). Weights 400, 500, 600; sentence case everywhere.
- **Spacing & Radius:** `4, 8, 12, 16, 24, 32 dp` spacing scale; `8dp` controls, `12dp` cards, `16dp` sheets/panes. Minimum `48dp` touch targets.

## 3. Motion System (`Motion` tokens)
- **Tokens:** `fast = 150ms`, `standard = 260ms`, `emphasized = 400ms`; standard easing `CubicBezier(0.2, 0.0, 0.0, 1.0)`; spring `dampingRatio = 0.85f, stiffness = 400f`.
- **Behavior:** GPU-path (`graphicsLayer`, `AnimatedContent`, `snapshotFlow` for MapLibre pulse layer updates without recomposition). Respects `ValueAnimator.areAnimatorsEnabled()` (instant/crossfade fallback when reduced). AGSL shaders gated to API 33+ with static fallback.

## 4. UI States (`StateHost`)
- **Loading:** Shared shimmer skeleton matching the target layout, crossfading to content.
- **Empty:** Plain explanation of why it is empty plus a single clear action.
- **Error:** Specific, calm message naming what failed plus a Retry button.
- **Offline:** Instant display of cached Room data with a calm offline status banner.

## 5. M9 Status & Point-Weather Surfaces
- **Space Weather Status Card:** Placed at the top of `AlertsScreen` (first card in the `LazyColumn`, `12dp` radius, `SurfaceVariant` / `Outline` hairline) using tabular numerals (`tnum`) for `Kp` index, NOAA `G`/`S`/`R` scale badges, and a 3-day outlook, keeping `Map` free of persistent telemetry cards.
- **Tsunami Bulletins Card & Conditional Map Banner:** Placed on `AlertsScreen` below Space Weather showing `"No active tsunami messages"` when empty or active bulletins (type, region, time, source link) when non-empty; a compact alert banner appears in `MapTopOverlay` **only** when active tsunami messages exist.
- **Point Weather on Map Long-Press:** Triggered exclusively by a map long-press (one request per long-press, separate from dot/cluster taps). Opens in the adaptive detail surface (`ModalBottomSheet` on Compact, `360dp` side pane on Medium/Expanded, bottom pane on tabletop), displaying loading/error/offline states, current conditions + 3-day forecast in `UnitsPreference` (`Metric`/`Imperial`), and Open-Meteo CC BY 4.0 attribution.
