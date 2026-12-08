export interface FlightSpikeEnv {
  ADSB_LOL_API_KEY?: string;
}

export interface ProviderSpikeResult {
  provider: "adsb.lol" | "airplanes.live";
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

const OUTBOUND_TIMEOUT_MS = 5000;

export function buildAdsbLolUrl(lat: number, lon: number, distNm: number): string {
  return `https://api.adsb.lol/v2/lat/${lat.toFixed(4)}/lon/${lon.toFixed(4)}/dist/${Math.round(distNm)}`;
}

export function buildAirplanesLiveUrl(lat: number, lon: number, distNm: number): string {
  return `https://api.airplanes.live/v2/point/${lat.toFixed(4)}/${lon.toFixed(4)}/${Math.round(distNm)}`;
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

async function probeReadsbProvider(
  provider: "adsb.lol" | "airplanes.live",
  url: string,
  headers: Record<string, string>,
  authMode: string,
  fetcher: typeof fetch,
): Promise<ProviderSpikeResult> {
  const startedAt = Date.now();
  try {
    const res = await fetcher(url, {
      headers,
      signal: AbortSignal.timeout(OUTBOUND_TIMEOUT_MS),
    });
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
      provider,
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
      provider,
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
  const apiKey = env.ADSB_LOL_API_KEY?.trim();
  const adsbHeaders: Record<string, string> = {
    "user-agent": userAgent,
    accept: "application/json",
  };
  if (apiKey) {
    adsbHeaders["x-api-key"] = apiKey;
  }

  const airplanesHeaders: Record<string, string> = {
    "user-agent": userAgent,
    accept: "application/json",
  };

  const [adsb, airplanesLive] = await Promise.all([
    probeReadsbProvider(
      "adsb.lol",
      buildAdsbLolUrl(lat, lon, distNm),
      adsbHeaders,
      apiKey ? "x-api-key" : "keyless",
      fetcher,
    ),
    probeReadsbProvider(
      "airplanes.live",
      buildAirplanesLiveUrl(lat, lon, distNm),
      airplanesHeaders,
      "keyless",
      fetcher,
    ),
  ]);

  const totalCpuMeasureMs = Number((adsb.cpuParseMs + airplanesLive.cpuParseMs).toFixed(3));
  return {
    timestamp: new Date().toISOString(),
    query: { lat, lon, distNm },
    totalCpuMeasureMs,
    providers: [adsb, airplanesLive],
  };
}
