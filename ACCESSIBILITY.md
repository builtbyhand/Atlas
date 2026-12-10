# Atlas Accessibility Audit & Contrast Report

Date: 2026-12-10  
Scope: Map, Feed, Markets, Alerts, Settings, bottom sheets, dialogs, and Jetpack Glance home-screen widget (`app/src/main/java/com/mizan/atlas/ui/`, `app/src/main/java/com/mizan/atlas/widget/`).

---

## 1. WCAG AA Contrast Table (Computed from `Tokens.kt`)

All ratios are computed using the WCAG 2.x relative luminance formula `(L1 + 0.05) / (L2 + 0.05)` in `MotionAndTokensTest.wcagAaContrastForCoreAndSeverityTokens`. Thresholds: **4.5:1** for normal text, **3.0:1** for large text (18sp+ / 14sp+ bold) and non-text UI boundaries.

| Surface / Component Pairing | Foreground | Background | Ratio (Before) | Ratio (After) | WCAG AA Verdict |
|---|---|---|---|---|---|
| Dark: `onSurface` on `background` | `#E8EDF2` | `#0B0E11` | 16.43:1 | 16.43:1 | Pass |
| Dark: `onSurface` on `surface` | `#E8EDF2` | `#12161B` | 15.42:1 | 15.42:1 | Pass |
| Dark: `onSurface` on `surfaceVariant` | `#E8EDF2` | `#1A2028` | 13.91:1 | 13.91:1 | Pass |
| Dark: `onSurfaceVariant` on `background` | `#9AA6B2` | `#0B0E11` | 7.81:1 | 7.81:1 | Pass |
| Dark: `onSurfaceVariant` on `surface` | `#9AA6B2` | `#12161B` | 7.33:1 | 7.33:1 | Pass |
| Dark: `onSurfaceVariant` on `surfaceVariant` | `#9AA6B2` | `#1A2028` | 6.61:1 | 6.61:1 | Pass |
| Dark: `primary` on `surface` | `#4DA3FF` | `#12161B` | 6.92:1 | 6.92:1 | Pass |
| Dark: `onPrimary` on `primary` | `#061322` | `#4DA3FF` | 7.12:1 | 7.12:1 | Pass |
| Dark: `onPrimaryContainer` on `primaryContainer` | `#D6E9FF` | `#15385C` | 9.68:1 | 9.68:1 | Pass |
| Light: `onSurface` on `background` | `#11161C` | `#F4F6F8` | 16.78:1 | 16.78:1 | Pass |
| Light: `onSurface` on `surface` | `#11161C` | `#FFFFFF` | 18.18:1 | 18.18:1 | Pass |
| Light: `onSurface` on `surfaceVariant` | `#11161C` | `#EAEFF4` | 15.71:1 | 15.71:1 | Pass |
| Light: `onSurfaceVariant` on `background` | `#4E5A66` | `#F4F6F8` | 6.51:1 | 6.51:1 | Pass |
| Light: `onSurfaceVariant` on `surface` | `#4E5A66` | `#FFFFFF` | 7.05:1 | 7.05:1 | Pass |
| Light: `onSurfaceVariant` on `surfaceVariant` | `#4E5A66` | `#EAEFF4` | 6.09:1 | 6.09:1 | Pass |
| Light: `primary` on `surface` | `#0F62FE` → `#0052E0` | `#FFFFFF` | 5.00:1 | 6.40:1 | Pass |
| Light: `primary` on `surfaceVariant` | `#0F62FE` → `#0052E0` | `#EAEFF4` | **4.32:1 (Fail)** | **5.53:1** | **Fixed → Pass** |
| Light: `onPrimary` on `primary` | `#FFFFFF` | `#0F62FE` → `#0052E0` | 5.00:1 | 6.40:1 | Pass |
| Light: `onPrimaryContainer` on `primaryContainer` | `#001C4D` | `#D8E6FF` | 13.10:1 | 13.10:1 | Pass |
| Severity Badge S0 (Widget & `ScaleBadge`) | `#FFFFFF` | `#6E7B88` → `#5B6773` | **4.33:1 (Fail)** | **5.78:1** | **Fixed → Pass** |
| Severity Badge S1 (Widget & `ScaleBadge`) | `#FFFFFF` → `#11161C` | `#2E9E6B` | **3.38:1 (Fail)** | **5.38:1** | **Fixed → Pass** |
| Severity Badge S2 (Widget & `ScaleBadge`) | `#FFFFFF` → `#11161C` | `#D99B26` | **2.42:1 (Fail)** | **7.50:1** | **Fixed → Pass** |
| Severity Badge S3 (Widget & `ScaleBadge`) | `#FFFFFF` → `#11161C` | `#E06324` | **3.51:1 (Fail)** | **5.18:1** | **Fixed → Pass** |
| Severity Badge S4 (Widget & `ScaleBadge`) | `#FFFFFF` | `#D93636` | 4.63:1 | 4.63:1 | Pass |
| Markets Dark positive (`+`) change text | `#2E9E6B` → `#4ADE80` | `#1A2028` | 4.85:1 | 9.41:1 | Pass |
| Markets Dark negative (`-`) change text | `#D93636` → `#FF6B6B` | `#1A2028` | **3.54:1 (Fail)** | **5.91:1** | **Fixed → Pass** |
| Markets Light positive (`+`) change text | `#2E9E6B` → `#137333` | `#EAEFF4` | **2.92:1 (Fail)** | **5.15:1** | **Fixed → Pass** |
| Markets Light negative (`-`) change text | `#D93636` → `#C5221F` | `#EAEFF4` | **4.01:1 (Fail)** | **5.01:1** | **Fixed → Pass** |

---

## 2. Findings & Fixes Applied

### Color, Contrast, & Color-Independent Meaning
- **Light Primary on `surfaceVariant`**: Darkened `AtlasColors.LightPrimary` from `#0F62FE` to `#0052E0` (`4.32:1` → `5.53:1`).
- **Severity Badges (Widget & NOAA `ScaleBadge`)**: Added `AtlasColors.severityOnColor(level)` returning `#11161C` on S1/S2/S3 and `Color.White` on S0/S4, darkened `Severity0` to `#5B6773`, and updated `ScaleBadge` in `AlertsTelemetryCards.kt` from low-contrast tinted text (`color.copy(alpha = 0.16f)`) to solid badge fills with `severityOnColor`.
- **Markets Gain/Loss Text**: Added `AtlasColors.marketChangeColor(isPositive, isDark)` (`DarkPositive #4ADE80`, `DarkNegative #FF6B6B`, `LightPositive #137333`, `LightNegative #C5221F`) paired with explicit `+`/`-` prefixes so meaning never relies on color alone.
- **No Color-Only Status**: `SeverityBadge` renders text labels (`Minor (S0)` .. `Critical (S4)`), `AtlasWidget` rows render `S0`..`S4`, `AlertsScreen` history rows render `(S0)`..`(S4)`, and `ScaleBadge` renders `G0 · none`, `S0 · none`, `R0 · none`.

### TalkBack Semantics, Roles, Headings & Live Regions
- **Screen Headings**: Added `Modifier.semantics { heading() }` to `AtlasTopBar` title (`AtlasTopBar.kt`), matching section headings in `AlertsScreen`, `AlertRegionsAndDigestCards`, `SettingsScreen`, and `FeedScreen`.
- **Toggleable Switch Rows**: Replaced separate `Row` + `Switch(onCheckedChange)` pairs with unified `Modifier.toggleable(value = ..., role = Role.Switch)` + `Switch(onCheckedChange = null)` in `MapScreen` (`LayerSheetContent`), `SettingsScreen` (`SettingsToggleRow`), `AlertsScreen` (Background checks, Quiet hours), and `AlertRegionsAndDigestCards` (Daily digest).
- **Button Roles**: Added `role = Role.Button` to clickable list rows/cards in `MapClusterSheet`, `MapEventListSheet`, `FeedScreen`, and `PointWeatherSheet` (`TsunamiAlertBanner`).
- **Live Regions**: Added `LiveRegionMode.Polite` to `StateHost` loading (`ShimmerPlaceholder`, with `state_loading` content description), `EmptyState`, `OfflineBanner`, and `TsunamiAlertBanner`, and `LiveRegionMode.Assertive` to `StateHost.ErrorState` and `MapScreen.MapErrorBanner`.
- **Map Canvas & Accessible Alternative**: Added `map_canvas_cd` (`"Interactive world hazard map. Open Events list for an accessible list of events."`) to `MapLibreView`'s `AndroidView` and semantics modifier, pairing the visual map with the accessible Events list (`MapEventListSheet`) and keyboard shortcuts (`1`–`8`, `L`, `G`, `R`).

### Touch Targets (`>= 48dp`) & Font Scaling (`100%`–`200%`)
- **48dp Minimum Targets**: Added `Modifier.size(AtlasSpacing.minTouchTarget)` / `defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)` to `MapClusterSheet` close `IconButton`, `FeedScreen` clear-search and back `IconButton`s, `MapPanelActions` `FiltersOnPill`, `MapScreen.MapErrorBanner` Retry button, `PointWeatherSheet.TsunamiAlertBanner`, and all toggleable rows.
- **200% Font Scale Wrapping**:
  - Replaced `Row` with `FlowRow` for `ThemePreference` and `UnitsPreference` `FilterChip`s in `SettingsScreen.kt` so chips wrap cleanly at `2.0x` font scale without horizontal clipping.
  - Relaxed `maxLines = 1` to `maxLines = 2` on `MapEventListSheet`, `MapClusterSheet`, `MarketsScreen` (`item.name`), `FeedScreen` (`item.source`), and `PointWeatherSheet.TsunamiAlertBanner` so scaled text wraps instead of truncating after a few characters.
  - Added `@Preview(fontScale = 1.0f / 1.5f / 2.0f)` previews in `SettingsScreen.kt`.

### Reduced Motion
- `Motion.rememberReducedMotion()` checks `!ValueAnimator.areAnimatorsEnabled()` and drives `Motion.fastSpec`, `Motion.standardSpec`, `Motion.emphasizedSpec`, `Motion.sheetSpring`, `AtlasApp` `NavHost` transitions, `StateHost` `AnimatedContent`, `MapScreen` `AnimatedVisibility`, `MapLibreView` camera/pulse/fade animations, and `FeedScreen` `animateItem`.
- `AtlasWidget` (`GlanceAppWidget`) uses static `RemoteViews` updates without continuous or repeating animations.

---

## 3. Unverified Without a Physical Device / Emulator
- **TalkBack traversal & live-region announcements** on real Android TalkBack focus order across `MapLibreView`, `ModalBottomSheet`s, `NavigationSuiteScaffold`, and the Glance home-screen widget.
- **Physical keyboard Tab/Focus ring visibility** and `Enter`/`Space`/`Escape` navigation on Compose Material 3 controls and `MapLibreView`.
- **Live rendering at `200%` system font scale** on small screens (`360dp` width) and launcher widget `2×2` / `4×2` cell bounds.
- **System `Animator duration scale = 0` (`ValueAnimator.areAnimatorsEnabled() == false`)** runtime verification across MapLibre camera animations and Compose transitions.
