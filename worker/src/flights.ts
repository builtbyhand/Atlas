export interface FlightsEnv {
  FLIGHTS_ENABLED?: string;
  ADSB_LOL_API_KEY?: string;
}

export interface CompactFlight {
  id: string;
  lat: number;
  lon: number;
  heading: number | null;
  speedKt: number | null;
  altitudeFt: number | null;
  callsign: string | null;
}

export interface FlightsResponse {
  updatedAt: string;
  source: "adsb.lol";
  attribution: string;
  count: number;
  truncated: boolean;
  flights: CompactFlight[];
}

export interface FlightsDegradedResponse {
  error: "flights_unavailable" | "rate_limited" | "upstream_error";
  message: string;
  retryAfterSeconds: number | null;
  degraded: true;
}

export const FLIGHTS_CAP = 250;
export const FLIGHTS_EDGE_CACHE_TTL_SECONDS = 25;
export const FLIGHTS_OUTBOUND_TIMEOUT_MS = 5000;
export const FLIGHTS_DEFAULT_COOLDOWN_SECONDS = 60;
export const FLIGHTS_MAX_COOLDOWN_SECONDS = 86_400;
export const FLIGHTS_ATTRIBUTION =
  "Contains information from adsb.lol, which is made available under the ODbL.";

export function isFlightsEnabled(env: FlightsEnv): boolean {
  return env.FLIGHTS_ENABLED?.trim().toLowerCase() === "true";
}

/**
 * Quantizes viewport center to 1.0° grid cells and radius to 25 nm steps
 * so nearby pans share edge-cache keys without leaking exact user coordinates.
 */
export function quantizeFlightsQuery(
  lat: number,
  lon: number,
  radiusNm: number,
): { lat: number; lon: number; radiusNm: number } {
  const clampedLat = Math.min(90, Math.max(-90, lat));
  const clampedLon = Math.min(180, Math.max(-180, lon));
  const clampedRadius = Math.min(250, Math.max(10, radiusNm));
  return {
    lat: Math.min(90, Math.max(-90, Math.round(clampedLat))) || 0,
    lon: Math.min(180, Math.max(-180, Math.round(clampedLon))) || 0,
    radiusNm: Math.min(250, Math.max(25, Math.round(clampedRadius / 25) * 25)),
  };
}

export function buildAdsbLolFlightsUrl(lat: number, lon: number, radiusNm: number): string {
  return `https://api.adsb.lol/v2/lat/${lat.toFixed(1)}/lon/${lon.toFixed(1)}/dist/${Math.round(radiusNm)}`;
}

export function parseRetryAfterSeconds(headerValue: string | null, nowMs: number = Date.now()): number {
  if (!headerValue) return FLIGHTS_DEFAULT_COOLDOWN_SECONDS;
  const trimmed = headerValue.trim();
  if (/^\d+$/.test(trimmed)) {
    const secs = Number(trimmed);
    return Math.min(FLIGHTS_MAX_COOLDOWN_SECONDS, Math.max(5, secs));
  }
  const parsedDateMs = Date.parse(trimmed);
  if (Number.isFinite(parsedDateMs)) {
    const deltaSecs = Math.ceil((parsedDateMs - nowMs) / 1000);
    return Math.min(FLIGHTS_MAX_COOLDOWN_SECONDS, Math.max(5, deltaSecs));
  }
  return FLIGHTS_DEFAULT_COOLDOWN_SECONDS;
}

function parseAltitudeFt(altBaro: unknown, altGeom: unknown): number | null {
  if (altBaro === "ground") return 0;
  if (typeof altBaro === "number" && Number.isFinite(altBaro)) return Math.round(altBaro);
  if (typeof altGeom === "number" && Number.isFinite(altGeom)) return Math.round(altGeom);
  return null;
}

export function normalizeAdsbLolFlights(
  payload: unknown,
  nowIso: string = new Date().toISOString(),
  cap: number = FLIGHTS_CAP,
): FlightsResponse {
  const rawAc = (payload as { ac?: unknown } | null)?.ac;
  if (!Array.isArray(rawAc)) {
    return {
      updatedAt: nowIso,
      source: "adsb.lol",
      attribution: FLIGHTS_ATTRIBUTION,
      count: 0,
      truncated: false,
      flights: [],
    };
  }

  const normalized: CompactFlight[] = [];
  for (const item of rawAc) {
    if (!item || typeof item !== "object") continue;
    const ac = item as Record<string, unknown>;
    const lat = Number(ac.lat);
    const lon = Number(ac.lon);
    if (!Number.isFinite(lat) || !Number.isFinite(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
      continue;
    }
    const rawHex = typeof ac.hex === "string" ? ac.hex.trim().toLowerCase() : "";
    const id = rawHex.length > 0 ? rawHex : `${lat.toFixed(3)}_${lon.toFixed(3)}`;
    const rawHeading = typeof ac.track === "number" ? ac.track : ac.true_heading;
    const heading =
      typeof rawHeading === "number" && Number.isFinite(rawHeading)
        ? ((rawHeading % 360) + 360) % 360
        : null;
    const speedKt =
      typeof ac.gs === "number" && Number.isFinite(ac.gs) && ac.gs >= 0
        ? Math.round(ac.gs * 10) / 10
        : null;
    const altitudeFt = parseAltitudeFt(ac.alt_baro, ac.alt_geom);
    const callsign =
      typeof ac.flight === "string" && ac.flight.trim().length > 0
        ? ac.flight.trim()
        : null;

    normalized.push({
      id,
      lat,
      lon,
      heading,
      speedKt,
      altitudeFt,
      callsign,
    });
  }

  const capped = normalized.slice(0, cap);
  return {
    updatedAt: nowIso,
    source: "adsb.lol",
    attribution: FLIGHTS_ATTRIBUTION,
    count: capped.length,
    truncated: normalized.length > cap,
    flights: capped,
  };
}
