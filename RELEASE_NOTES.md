## Atlas v0.2.0

Global hazard, telemetry, and situational-awareness Android app built with Jetpack Compose, Material 3, MapLibre, Room, WorkManager, and Jetpack Glance.

### What's New Since v0.1.0

#### Map, Layers & Filters
- **Time-window & magnitude filters**: Filter earthquakes, wildfires, disasters, natural events (EONET), and conflict events by recency (`1h`, `24h`, `7d`, `All`) and minimum magnitude, persisted in DataStore with an active `Filters on` indicator.
- **Accessible Events List**: Scrollable, searchable list of enabled events sorted by severity or time (side pane on medium/expanded widths, bottom sheet on compact screens) with tap-to-fly-to and detail view.
- **Share Event & Map Snapshot**: Share formatted event summaries via Android Sharesheet or capture and share the current map view with required OpenStreetMap and OpenFreeMap attribution.
- **NASA EONET Layer**: Natural events layer (`eonet`) with severity-first ranking and staleness filtering.
- **UCDP GED Candidate Conflict Layer**: Automatic monthly dataset version discovery (`meta.datasetVersion`) and severity ranking from fatalities.
- **Flights Layer Scaffolding**: Live-flight layer UI and `FLIGHTS_ENABLED` kill switch (currently disabled upstream pending `adsb.lol` quota).

#### Telemetry & Point Weather
- **NOAA SWPC Space Weather**: Current Kp index, NOAA G/S/R scale badges, short forecast, and scale reference key on the Alerts screen.
- **NOAA Tsunami Bulletins**: Actionable tsunami message banner on the Map and status card on Alerts (`No active tsunami messages` healthy empty state).
- **Point Weather on Long-Press**: Long-press anywhere on the map to inspect current conditions and a 3-day forecast via Open-Meteo (CC BY 4.0), respecting Metric/Imperial unit settings.

#### Region Alerts, Daily Digest & Home-Screen Widget
- **User-Selected Region Alerts**: Filter background hazard notifications to 8 preset world bounding boxes or a custom bounding box from your current map view (no GPS or location permission used).
- **Daily Digest**: Optional daily summary notification at a user-chosen local time via WorkManager, respecting quiet hours and notification permission.
- **Jetpack Glance Home-Screen Widget**: Responsive `2×2` and `4×2` widget reading from the local Room cache, refreshed every 30 minutes via WorkManager (respects Data Saver and in-app layer refreshes), with deep links to the Events list or individual event details.

#### Brand & Adaptive Launcher Icon
- **Magnetosphere Adaptive Icon**: New zero-alphabet XML `VectorDrawable` adaptive launcher icon (`108×108` viewport, `66×66` safe zone) with `<background>`, `<foreground>`, and flat Android 13+ Material You `<monochrome>` layers (`LOGO_DESIGN.md`), plus no legacy raster mipmaps (`minSdk 26+`).

#### Accessibility & Contrast
- **WCAG AA & 1.4.11 Compliance**: Audited and verified token contrast for text (`>= 4.5:1`), severity badges, Markets gain/loss text, and non-text component outlines/dividers (`>= 3.0:1`) across Dark and Light themes (see `ACCESSIBILITY.md`).
- **TalkBack, Touch Targets & Font Scaling**: Added screen headings, unified `Role.Switch` toggleable rows, `Role.Button` cards/rows, `LiveRegionMode` loading/error/offline announcements, `48dp` minimum touch targets, `200%` font-scale chip wrapping, and reduced-motion support.

### Artifacts
- `atlas-v0.2.0-release.apk`: Signed release build (R8 minified, resource-shrunk, verified with `apksigner`).
- `atlas-v0.2.0-debug.apk`: Debug build for testing.
