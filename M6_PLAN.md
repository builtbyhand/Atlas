# M6 & Post-M6 Roadmap Plan (`M6_PLAN.md`) — Revised

> **Status:** Approved with revisions (`2026-12-07`). Implementing **M6a** first, stopping after each slice (`M6a` → `M6b` → `M6c` → `M6d`).

---

## 1. Scope Decisions
- **Ships:** **Skipped** (`aisstream.io` disabled new signups/keys and shuts down permanently on December 31, 2026 UTC).
- **Flights:** **`adsb.lol`** (`api.adsb.lol`, ODbL) with **`ADSB_LOL_API_KEY`** (`https://www.adsb.lol/mmb`).
  - **Current key status:** The key's usage page shows **`30s: 20`, `1m: 120`, `1h: 300`, `1d: 1`** (1/1 daily request used by M6a spike; pending quota approval). Repeated rate-limit hits can revoke a free key, so **`FLIGHTS_ENABLED` is `"false"` by default** (kill switch) and **zero live requests** are made until the daily limit is raised.
  - **OpenSky removed:** Returned `HTTP 522` (`19,571 ms` timeout) from the deployed Cloudflare Worker.
  - **`airplanes.live` rejected as free fallback:** Live spike from the deployed Worker returned `HTTP 403` (`{"error": "Please visit https://airplanes.live/api-plans"}`, `48 ms`); `airplanes.live` requires a paid API plan (starting at `$25/mo` non-commercial / `$125/mo` commercial).
  - **Timeouts:** All outbound provider calls enforce a `5 s` timeout (`AbortSignal.timeout(5000)`).
- **Region-Based Alerts (M10):** Will use **user-selected regions** (saved bounding boxes / regions), **never GPS location**.

---

## 2. Explicit Quota Math (1-Hour & Daily Sessions + Real Key Limits)

### Upstream Limits (`adsb.lol`)
- **Unapproved / Current Key (`1d: 1`):** `30s: 20`, `1m: 120`, `1h: 300`, **`1d: 1`**. Live polling is **disabled** (`FLIGHTS_ENABLED = "false"` -> `503 flights_unavailable` with 0 upstream calls).
- **Keyless (for reference):** **500 req/day per IP** *(shared Cloudflare Worker egress IP means other Cloudflare Workers hitting `api.adsb.lol` from the same POP share that 500/day IP bucket!)*.
- **Approved Free Adhoc Key (target once approved):** **1,000 req/day** (`x-api-key`), `30s: 20`, `1m: 120`, `1h: 300`.
- **Feeder Key:** **7,200 req/day** (`2 GB/day`).

### Atlas Session Math Once Approved (`45–60 s` default poll, `30 s` hard floor)
- **Normal `60 s` poll (recommended default):**
  - **1-hour continuous active map session (zoom ≥ 5):** `60` polls/hour → **60 requests** (20% of `300/hr` burst cap; fewer with `25 s` edge cache hits on `1.0°` grid cells).
  - **At `45 s` poll:** `80` requests/hour (27% of `300/hr`).
  - **At `30 s` minimum poll:** `120` requests/hour (40% of `300/hr`).
  - **Daily (`8 hours` active viewing at `60 s`):** `480` requests/day (**48%** of `1,000/day` Adhoc limit; exceeds `1/day` while unapproved).
- **Mitigations:**
  1. **Worker Kill Switch (`FLIGHTS_ENABLED`):** `[vars] FLIGHTS_ENABLED = "false"` in `worker/wrangler.toml` immediately returns `503 flights_unavailable` with **0** upstream calls while unapproved or during incidents.
  2. **`429 Retry-After` Cooldown (No Retries):** Worker reads `Retry-After` on `HTTP 429`, caches a cooldown marker, and immediately returns `429` (`"Flights paused (limit reached)"`) without retrying in a loop.
  3. **App Session Budget:** Client-side budget (`60` polls/hour, `240` polls/day default per device) + `429`/`503` handling showing `"Flights paused (limit reached)"` or `"Flights unavailable"`.
  4. **Zoom ≥ 5 Gate:** Flights are **not** fetched or rendered below zoom `5.0`; instead, show `"Zoom in to see flights"` when `MapLayer.FLIGHTS` is enabled at `zoom < 5.0`.
  5. **Viewport Debounce + Cancellation:** Debounce camera idle/pan by `500 ms` and cancel any in-flight `GET /v1/flights` request when the viewport changes or `MapScreen` stops.
  6. **Edge Cache (`caches.default`, `25 s` TTL):** Quantized `1.0°` grid cells + `25 nm` radius steps absorb rapid pans/re-visits with 0 upstream calls.

---

## 3. Sliced Delivery Plan (Stop for Approval After Each Slice)

- **M6a (Current — Spike Only):**
  - Worker spike endpoint `GET /v1/flights/spike` calling both `adsb.lol` and `OpenSky` from deployed Cloudflare Worker, returning HTTP status, latency, feature count, measured CPU (`cpuMs`), and rate-limit headers.
  - Deploy, run live, report real numbers, and wait.
- **M6b (Worker `/v1/flights` + Attribution):**
  - Implement `GET /v1/flights?lat=&lon=&radiusNm=` with `1.0°` spatial quantization, `caches.default` (`25 s` TTL, 0 cron slots, 0 KV writes), ≤250 feature cap, optional `ADSB_LOL_API_KEY` / OpenSky OAuth2 fallback, measured CPU, and **ODbL 1.0 (`adsb.lol`)** attribution in `ATTRIBUTION.md` and `Settings → About`.
- **M6c (Android Static Flights Rendering):**
  - Add `MapLayer.FLIGHTS` (`zoom >= 5` gate, `"Zoom in to see flights"` hint, `"Flights paused (limit reached)"` state, viewport debounce + request cancellation), custom-drawn vector aircraft icon (`SymbolLayer` rotated by `heading`, no clustering), static 45–60s poll updates, and unit tests.
- **M6d (Dead Reckoning & Smooth Rotation):**
  - Extrapolate `(lon, lat)` from `speedKt` & `heading` between 45–60s fetches at **~5–10 updates/sec** (`100–200 ms` tick), correcting cleanly on each fetch (no per-frame 15 fps GeoJSON rebuilds). Respect `rememberReducedMotion()` (instant snap) and Data Saver (`60 s` / manual-only, `100` aircraft cap).

---

## 4. Keys & Secret Names
- `ADSB_LOL_API_KEY` (`x-api-key` for `adsb.lol` adhoc `1,000/day` tier via `https://www.adsb.lol/mmb`; keyless `500/day/IP` hit `x-ratelimit-remaining: 0` / `HTTP 429` on shared Cloudflare Worker egress IPs).
- Zero API keys in the Android app.

---

## 5. Post-M6 Extras Slicing (Unchanged from Review, with Non-GPS Region Alerts)
- **M8:** Time & size filters, Event list view, Share event, Map screenshot sharing.
- **M9:** NASA EONET layer, NOAA SWPC Space Weather, NOAA Tsunami feeds, Open-Meteo point weather (zero new keys).
- **M10:** Region-based alerts (**user-selected regions, no GPS**), Daily digest, Home-screen Glance widget.
- **M11+ (High-Risk, Deferred):** Offline maps, Country pages, Geotagged news pins.
