# Open Questions

- **Quote and FX source (Section 6 / Section 19):** Undecided; to be raised at M5 with options, terms, and rate limits.
- **ReliefWeb `appname` (Section 6):** ReliefWeb v2 (`https://api.reliefweb.int/v2/`) strictly enforces a pre-approved unique `appname` parameter; if humanitarian reports are desired later, an `appname` must be requested and stored as a Worker secret.
- **UCDP token (Section 6):** UCDP API requires manual email request for `x-ucdp-access-token`; raise before M5 conflict layer.
- **NASA FIRMS `MAP_KEY` & Workers plan decision (M2):** `fixtures/nasa_firms_sample.csv` is hand-made from documented VIIRS schema (real fixture pending `NASA_FIRMS_MAP_KEY`). Measured local V8 CPU time for FIRMS CSV normalization (`22.17 ms` for 5,000 rows, `76.39 ms` for 20,000 rows) exceeds the Cloudflare Workers Free-plan `10 ms` CPU limit; awaiting user decision between Workers Paid plan (`$5/mo`) or smaller regional/capped FIRMS fetch.
- **Cloudflare Radar token (Section 6):** Free token required for optional M5 Radar outages (IODA v2 `/v2/outages/alerts` works keyless).
- **GDELT rate limit (Section 6):** `api.gdeltproject.org` enforces 1 request per 5 seconds per IP; Worker cron must respect rate limits and cache in KV.
