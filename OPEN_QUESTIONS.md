# Open Questions

- **Git remote URL (Section 21):** Workspace is not yet a Git repository and no remote URL or push access has been provided.
- **Quote and FX source (Section 6 / Section 19):** Undecided; to be raised at M5 with options, terms, and rate limits.
- **ReliefWeb `appname` (Section 6):** ReliefWeb v2 (`https://api.reliefweb.int/v2/`) strictly enforces a pre-approved unique `appname` parameter; if humanitarian reports are desired later, an `appname` must be requested and stored as a Worker secret.
- **UCDP token (Section 6):** UCDP API requires manual email request for `x-ucdp-access-token`; raise before M5 conflict layer.
- **NASA FIRMS `MAP_KEY` & Cloudflare Radar token (Section 6):** Free keys required for M2 wildfires and optional M5 Radar outages (IODA v2 `/v2/outages/alerts` works keyless).
- **GDELT rate limit (Section 6):** GDELT DOC 2.0 returned HTTP 429 during rapid testing; Worker cron must respect rate limits and back off/cache in KV.
- **Design direction (Section 11):** Awaiting approval of the M0 one-page design spec before building UI screens.
