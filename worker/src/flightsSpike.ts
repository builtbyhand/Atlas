export interface FlightSpikeEnv {
  ADSB_LOL_API_KEY?: string;
  OPENSKY_CLIENT_ID?: string;
  OPENSKY_CLIENT_SECRET?: string;
}

export interface ProviderSpikeResult {
  provider: "adsb.lol" | "opensky";
  url: string;
  authMode: string;
  status: number | null;
  ok: boolean;
  wallMs: number;
  cpuParseMs: number;
  count: number;
  rateLimitHeaders: Record<string, string>;
  error: string | null;
}

export interface FlightSpikeReport {
  timestamp: string;
  query: {
    lat: number;
    lon: number;
    distNm: number;
  };
  totalCpuMeasureMs: number;
  providers: ProviderSpikeResult[];
}

const OPENSKY_TOKEN_URL =
  "https://auth.opensky-network.org/auth/realms/opensky-network/protocol/openid-connect/token";

export function buildAdsbLolUrl(lat: number, lon: number, distNm: number): string {
  return `https://api.adsb.lol/v2/lat/${lat.toFixed(4)}/lon/${lon.toFixed(4)}/dist/${Math.round(distNm)}`;
}

export function buildOpenSkyUrl(lat: number, lon: number, distNm: number): string {
  const dLat = distNm / 60;
  const cosLat = Math.max(0.15, Math.abs(Math.cos((lat * Math.PI) / 180)));
  const dLon = distNm / (60 * cosLat);
  const lamin = Math.max(-90, lat - dLat).toFixed(4);
  const lamax = Math.min(90, lat + dLat).toFixed(4);
  const lomin = Math.max(-180, lon - dLon).toFixed(4);
  const lomax = Math.min(180, lon + dLon).toFixed(4);
  return `https://opensky-network.org/api/states/all?lamin=${lamin}&lomin=${lomin}&lamax=${lamax}&lomax=${lomax}`;
}

function collectRateLimitHeaders(headers: Headers): Record<string, string> {
  const out: Record<string, string> = {};
  headers.forEach((value, key) => {
    const lower = key.toLowerCase();
    if (
      lower.includes("rate-limit") ||
      lower.includes("ratelimit") ||
      lower === "retry-after" ||
      lower === "x-envoy-upstream-service-time"
    ) {
      out[lower] = value;
    }
  });
  return out;
}

async function probeAdsbLol(
  lat: number,
  lon: number,
  distNm: number,
  env: FlightSpikeEnv,
  fetcher: typeof fetch,
  userAgent: string,
): Promise<ProviderSpikeResult> {
  const url = buildAdsbLolUrl(lat, lon, distNm);
  const apiKey = env.ADSB_LOL_API_KEY?.trim();
  const headers: Record<string, string> = {
    "user-agent": userAgent,
    accept: "application/json",
  };
  if (apiKey) {
    headers["x-api-key"] = apiKey;
  }

  const startedAt = Date.now();
  try {
    const res = await fetcher(url, { headers, signal: AbortSignal.timeout(4000) });
    const wallMs = Date.now() - startedAt;
    const rateLimitHeaders = collectRateLimitHeaders(res.headers);
    const text = await res.text();
    const parseStart = performance.now();
    let count = 0;
    let error: string | null = null;
    if (res.ok) {
      const parsed = JSON.parse(text) as { ac?: unknown[] };
      count = Array.isArray(parsed.ac) ? parsed.ac.length : 0;
    } else {
      error = text.slice(0, 200);
    }
    const cpuParseMs = Number((performance.now() - parseStart).toFixed(3));
    return {
      provider: "adsb.lol",
      url,
      authMode: apiKey ? "x-api-key" : "keyless",
      status: res.status,
      ok: res.ok,
      wallMs,
      cpuParseMs,
      count,
      rateLimitHeaders,
      error,
    };
  } catch (err) {
    return {
      provider: "adsb.lol",
      url,
      authMode: apiKey ? "x-api-key" : "keyless",
      status: null,
      ok: false,
      wallMs: Date.now() - startedAt,
      cpuParseMs: 0,
      count: 0,
      rateLimitHeaders: {},
      error: err instanceof Error ? err.message : String(err),
    };
  }
}

async function fetchOpenSkyToken(
  clientId: string,
  clientSecret: string,
  fetcher: typeof fetch,
): Promise<string | null> {
  const body = new URLSearchParams({
    grant_type: "client_credentials",
    client_id: clientId,
    client_secret: clientSecret,
  });
  const res = await fetcher(OPENSKY_TOKEN_URL, {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: body.toString(),
  });
  if (!res.ok) return null;
  const json = (await res.json()) as { access_token?: string };
  return json.access_token ?? null;
}

async function probeOpenSky(
  lat: number,
  lon: number,
  distNm: number,
  env: FlightSpikeEnv,
  fetcher: typeof fetch,
  userAgent: string,
): Promise<ProviderSpikeResult> {
  const url = buildOpenSkyUrl(lat, lon, distNm);
  const clientId = env.OPENSKY_CLIENT_ID?.trim();
  const clientSecret = env.OPENSKY_CLIENT_SECRET?.trim();
  let authMode = "anonymous";
  const headers: Record<string, string> = {
    "user-agent": userAgent,
    accept: "application/json",
  };

  const startedAt = Date.now();
  try {
    if (clientId && clientSecret) {
      const token = await fetchOpenSkyToken(clientId, clientSecret, fetcher);
      if (token) {
        headers.authorization = `Bearer ${token}`;
        authMode = "oauth2";
      } else {
        authMode = "oauth2_token_failed_fallback_anon";
      }
    }

    const res = await fetcher(url, { headers, signal: AbortSignal.timeout(4000) });
    const wallMs = Date.now() - startedAt;
    const rateLimitHeaders = collectRateLimitHeaders(res.headers);
    const text = await res.text();
    const parseStart = performance.now();
    let count = 0;
    let error: string | null = null;
    if (res.ok) {
      const parsed = JSON.parse(text) as { states?: unknown[] | null };
      count = Array.isArray(parsed.states) ? parsed.states.length : 0;
    } else {
      error = text.slice(0, 200);
    }
    const cpuParseMs = Number((performance.now() - parseStart).toFixed(3));
    return {
      provider: "opensky",
      url,
      authMode,
      status: res.status,
      ok: res.ok,
      wallMs,
      cpuParseMs,
      count,
      rateLimitHeaders,
      error,
    };
  } catch (err) {
    return {
      provider: "opensky",
      url,
      authMode,
      status: null,
      ok: false,
      wallMs: Date.now() - startedAt,
      cpuParseMs: 0,
      count: 0,
      rateLimitHeaders: {},
      error: err instanceof Error ? err.message : String(err),
    };
  }
}

export async function runFlightsSpike(
  lat: number,
  lon: number,
  distNm: number,
  env: FlightSpikeEnv,
  fetcher: typeof fetch = fetch,
  userAgent = "AtlasGlobalMonitor/1.0",
): Promise<FlightSpikeReport> {
  const [adsb, opensky] = await Promise.all([
    probeAdsbLol(lat, lon, distNm, env, fetcher, userAgent),
    probeOpenSky(lat, lon, distNm, env, fetcher, userAgent),
  ]);
  const totalCpuMeasureMs = Number((adsb.cpuParseMs + opensky.cpuParseMs).toFixed(3));
  return {
    timestamp: new Date().toISOString(),
    query: { lat, lon, distNm },
    totalCpuMeasureMs,
    providers: [adsb, opensky],
  };
}
