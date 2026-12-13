# Atlas Logo Design — Magnetosphere (Adaptive Icon)

## Concept & Rationale
**Chosen Direction:** Concept 17 — **Magnetosphere** (zero alphabets, abstract/geophysical instrument).

- **Meaning:** A calm planetary Earth core (`r = 9.5`) flanked by two symmetric dipole field-line arcs (`150°` spans). It connects Earth observation (earthquakes, volcanoes, wildfires, storms, weather alerts, conflict) with space weather (NOAA SWPC Kp/G/S/R scales) in a single, calm instrument silhouette.
- **Personality & Clichés Avoided:** Reads as a precise, calm, trustworthy instrument rather than an alarmist alert. Avoids globes with pins, warning triangles/exclamation marks, radar sweeps, stock world-map shapes, purple, and any alphabet letterforms.

## Colours
- **Background (`ic_launcher_background.xml`):** Solid `#0B0E11` (`AtlasColors.DarkBackground`).
- **Foreground (`ic_launcher_foreground.xml`):** Solid `#4DA3FF` (`AtlasColors.DarkPrimary`), giving **7.39:1** contrast against `#0B0E11`.
- **Monochrome (`ic_launcher_monochrome.xml`):** Single flat `#000000` `<path>` with zero gradients or alpha tricks so Android 13+ Material You launchers can tint it cleanly to match the user's wallpaper theme.

## Safe-Zone & VectorDrawable Decisions
- **Viewport:** `108dp × 108dp` (`viewportWidth="108"`, `viewportHeight="108"`).
- **Safe-Zone Bounds:**
  - Earth core: centered at `(54, 54)` with `r = 9.5` (`[44.50, 63.50]`).
  - Left dipole arc: centered at `(45.5, 54)`, `r_out = 20.5`, `r_in = 14.5`, spanning `105°..255°` (`x >= 25.00`, `y` in `[34.20, 73.80]`).
  - Right dipole arc: centered at `(62.5, 54)`, `r_out = 20.5`, `r_in = 14.5`, spanning `-75°..75°` (`x <= 83.00`, `y` in `[34.20, 73.80]`).
  - All essential geometry stays strictly inside `[25.00, 83.00] × [34.20, 73.80]`, leaving `>= 4.0` units of margin inside Android's `66×66` (`[21, 87]`) safe zone and `r = 33` circular safe zone.
- **VectorDrawable Constraints:** Pure `<path>` fill geometry only (`M`, `A`, `L`, `Z`); no `<text>`, strokes, filters, blurs, masks, `<use>`, or embedded rasters. No PNG/JPG/WebP/SVG files are stored in the repository (`minSdk = 26`, so no legacy raster mipmaps are needed).
- **Notification Small Icon:** [ic_atlas_notification.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/res/drawable/ic_atlas_notification.xml) was left separate and untouched.

## Deliverable Files
- [app/src/main/res/drawable/ic_launcher_background.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/res/drawable/ic_launcher_background.xml)
- [app/src/main/res/drawable/ic_launcher_foreground.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/res/drawable/ic_launcher_foreground.xml)
- [app/src/main/res/drawable/ic_launcher_monochrome.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/res/drawable/ic_launcher_monochrome.xml)
- [app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml)
- [app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml)
- [app/src/main/AndroidManifest.xml](file:///home/mizan/Android%20Projects/Atlas/app/src/main/AndroidManifest.xml) (`android:icon="@mipmap/ic_launcher"`, `android:roundIcon="@mipmap/ic_launcher_round"`)

## Verification & Unverified Runtime Scope
- Verified via scratch `108×108` SVG mask rendering (`Circle`, `Squircle`, `Rounded Sq`, `Teardrop`, `66×66` safe-zone guide, `Mono Dark`, `Mono Light`, and `16 px`), plus `:app:lintDebug`, `:app:detekt`, `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleRelease`.
- **Unverified without a physical device / emulator:** Real OEM launcher mask cropping and Android 13+ system wallpaper monochrome tinting on-device.
