import {
  buildCandidateVersionCandidates,
  buildUcdpCandidateUrl,
  mergeUcdpRecords,
  normalizeUcdpEvents,
  UCDP_MAX_PAGES_TO_FETCH,
  type UcdpApiResponse,
  type UcdpEventRecord,
} from "./conflict";
import { normalizeGdacsRss } from "./disasters";
import {
  type AtlasFeatureCollection,
  type LayerId,
  MAX_FEATURES_PER_RESPONSE,
  normalizeUsgsEarthquakes,
} from "./earthquakes";
import { EONET_EVENTS_URL, normalizeEonetEvents } from "./eonet";
import {
  DEFAULT_FRED_SERIES,
  type MarketSeries,
  type MarketsResponse,
  parseFrankfurterRange,
  parseFredCsv,
  type StoredMarketsRecord,
} from "./markets";
import {
  DEFAULT_NEWS_FEEDS,
  GDELT_DOC_URL,
  mergeNewsWithWindow,
  type NewsItem,
  parseGdeltDocJson,
  parseRssFeed,
  queryNewsItems,
  type StoredNewsRecord,
} from "./news";
import { buildIodaAlertsUrl, normalizeIodaAlerts } from "./outages";
import {
  buildAdsbLolFlightsUrl,
  FLIGHTS_EDGE_CACHE_TTL_SECONDS,
  FLIGHTS_OUTBOUND_TIMEOUT_MS,
  type FlightsDegradedResponse,
  isFlightsEnabled,
  normalizeAdsbLolFlights,
  parseRetryAfterSeconds,
  quantizeFlightsQuery,
} from "./flights";
import {
  normalizeSpaceWeather,
  type SpaceWeatherResponse,
  type StoredSpaceWeatherRecord,
  SWPC_KP_FORECAST_URL,
  SWPC_SCALES_URL,
} from "./spaceWeather";
import {
  mergeTsunamiMessages,
  parseTsunamiAtom,
  type StoredTsunamiRecord,
  TSUNAMI_FEEDS,
  type TsunamiMessage,
  type TsunamiResponse,
} from "./tsunami";
import { normalizeNwsAlerts } from "./weatherAlerts";
import {
  buildOpenMeteoUrl,
  normalizePointWeather,
  roundCoord,
  type WeatherUnits,
} from "./weatherPoint";
import {
  FREE_PLAN_FIRMS_ROW_CAP,
  FREE_PLAN_MERGED_WILDFIRES_CAP,
  mergeRegionalWildfires,
  normalizeFirmsCsv,
} from "./wildfires";

export type { LayerId, AtlasFeature, AtlasFeatureCollection } from "./earthquakes";
export type { NewsItem, NewsResponse } from "./news";
export type { MarketSeries, MarketsResponse } from "./markets";
export type { SpaceWeatherResponse } from "./spaceWeather";
export type { TsunamiResponse } from "./tsunami";
export type { PointWeatherResponse } from "./weatherPoint";

export interface LayerStatus {
  id: LayerId;
  updatedAt: string | null;
  count: number;
  ttlSeconds: number;
}

export interface ManifestResponse {
  generatedAt: string;
  layers: LayerStatus[];
}

export interface StoredLayerRecord {
  etag: string;
  updatedAt: string;
  count: number;
  ttlSeconds: number;
  collection: AtlasFeatureCollection;
}

export interface Env {
  ATLAS_KV?: KVNamespace;
  NASA_FIRMS_MAP_KEY?: string;
  UCDP_ACCESS_TOKEN?: string;
  ADSB_LOL_API_KEY?: string;
  FLIGHTS_ENABLED?: string;
}

let flightsCooldownUntilMs = 0;

export function resetFlightsCooldownForTests(): void {
  flightsCooldownUntilMs = 0;
}

const USGS_ALL_DAY_URL = "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/all_day.geojson";
const GDACS_RSS_URL = "https://www.gdacs.org/xml/rss.xml";
const NWS_ACTIVE_URL = "https://api.weather.gov/alerts/active?status=actual";
const USER_AGENT = "AtlasGlobalMonitor/1.0 (https://github.com/mizan989/Atlas)";

const DEFAULT_LAYERS: Array<{ id: LayerId; ttlSeconds: number }> = [
  { id: "earthquakes", ttlSeconds: 900 },
  { id: "wildfires", ttlSeconds: 1800 },
  { id: "disasters", ttlSeconds: 1800 },
  { id: "weather_alerts", ttlSeconds: 900 },
  { id: "conflict", ttlSeconds: 21600 },
  { id: "outages", ttlSeconds: 1800 },
  { id: "eonet", ttlSeconds: 3600 },
];

const VALID_LAYERS = new Set<string>(DEFAULT_LAYERS.map((l) => l.id));

function jsonResponse(body: unknown, status = 200, extraHeaders?: Record<string, string>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      ...extraHeaders,
    },
  });
}

function parseBbox(raw: string | null): [number, number, number, number] | null {
  if (!raw) return null;
  const parts = raw.split(",").map(Number);
  if (parts.length !== 4 || parts.some((n) => !Number.isFinite(n))) return null;
  return [parts[0], parts[1], parts[2], parts[3]];
}

function computeWeakEtag(payload: string): string {
  let hash = 2166136261;
  for (let i = 0; i < payload.length; i++) {
    hash ^= payload.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return `W/"${(hash >>> 0).toString(16)}-${payload.length}"`;
}

export function filterFeatureCollection(
  collection: AtlasFeatureCollection,
  sinceIso: string | null,
  bbox: [number, number, number, number] | null
): AtlasFeatureCollection {
  const sinceMs = sinceIso ? Date.parse(sinceIso) : Number.NaN;
  const hasSince = Number.isFinite(sinceMs);

  const filtered = collection.features.filter((feature) => {
    if (hasSince && Date.parse(feature.properties.time) <= sinceMs) {
      return false;
    }
    if (bbox) {
      const [lon, lat] = feature.geometry.coordinates;
      const [w, s, e, n] = bbox;
      if (lon < w || lon > e || lat < s || lat > n) {
        return false;
      }
    }
    return true;
  });

  const capped = filtered.slice(0, MAX_FEATURES_PER_RESPONSE);
  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: collection.truncated || filtered.length > MAX_FEATURES_PER_RESPONSE,
    features: capped,
  };
}

async function readStoredLayer(layer: LayerId, env: Env): Promise<StoredLayerRecord | null> {
  if (!env.ATLAS_KV) return null;
  const raw = await env.ATLAS_KV.get(`layer:${layer}`);
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as Partial<StoredLayerRecord>;
    if (parsed.collection && Array.isArray(parsed.collection.features)) {
      return {
        etag: typeof parsed.etag === "string" ? parsed.etag : "",
        updatedAt: typeof parsed.updatedAt === "string" ? parsed.updatedAt : "",
        count: typeof parsed.count === "number" ? parsed.count : parsed.collection.features.length,
        ttlSeconds: typeof parsed.ttlSeconds === "number" ? parsed.ttlSeconds : 900,
        collection: parsed.collection,
      };
    }
  } catch {
    // Ignore malformed KV entry and fall back to empty state.
  }
  return null;
}

export async function buildManifest(env: Env): Promise<ManifestResponse> {
  const layers: LayerStatus[] = await Promise.all(
    DEFAULT_LAYERS.map(async ({ id, ttlSeconds }) => {
      const stored = await readStoredLayer(id, env);
      return {
        id,
        updatedAt: stored?.updatedAt || null,
        count: stored?.count ?? 0,
        ttlSeconds,
      };
    })
  );

  return {
    generatedAt: new Date().toISOString(),
    layers,
  };
}

async function getLayerCollection(layer: LayerId, env: Env): Promise<AtlasFeatureCollection> {
  const stored = await readStoredLayer(layer, env);
  return (
    stored?.collection ?? {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    }
  );
}

async function pollLayerToKv(
  layer: LayerId,
  url: string,
  ttlSeconds: number,
  acceptHeader: string,
  parseBody: (text: string) => AtlasFeatureCollection,
  env: Env,
  fetcher: typeof fetch,
  preloadedExisting?: StoredLayerRecord | null,
): Promise<void> {
  try {
    const existing = preloadedExisting !== undefined
      ? preloadedExisting
      : await readStoredLayer(layer, env);
    const prevEtag = existing?.etag || null;
    const headers: Record<string, string> = {
      "user-agent": USER_AGENT,
      accept: acceptHeader,
    };
    if (prevEtag) {
      headers["if-none-match"] = prevEtag;
    }

    const response = await fetcher(url, { headers });
    if (response.status === 304) {
      return;
    }
    if (!response.ok) {
      console.error(`[cron:${layer}] upstream HTTP ${response.status} ${response.statusText}`);
      return;
    }

    const bodyText = await response.text();
    const normalized = parseBody(bodyText);
    const collectionJson = JSON.stringify(normalized);
    const nextEtag = response.headers.get("etag") ?? computeWeakEtag(collectionJson);

    if (env.ATLAS_KV && nextEtag !== prevEtag) {
      const updatedAt = new Date().toISOString();
      const kvPayload =
        `{"etag":${JSON.stringify(nextEtag)},"updatedAt":${JSON.stringify(updatedAt)},` +
        `"count":${normalized.features.length},"ttlSeconds":${ttlSeconds},"collection":${collectionJson}}`;
      await env.ATLAS_KV.put(`layer:${layer}`, kvPayload);
    }
  } catch (error) {
    console.error(`[cron:${layer}] poll failed`, error);
  }
}

export async function pollEarthquakesToKv(env: Env, fetcher: typeof fetch = fetch): Promise<void> {
  await pollLayerToKv(
    "earthquakes",
    USGS_ALL_DAY_URL,
    900,
    "application/geo+json, application/json",
    (text) => normalizeUsgsEarthquakes(JSON.parse(text)),
    env,
    fetcher
  );
}

export async function pollDisastersToKv(env: Env, fetcher: typeof fetch = fetch): Promise<void> {
  await pollLayerToKv(
    "disasters",
    GDACS_RSS_URL,
    1800,
    "application/rss+xml, application/xml, text/xml",
    (text) => normalizeGdacsRss(text),
    env,
    fetcher
  );
}

export async function pollWeatherAlertsToKv(env: Env, fetcher: typeof fetch = fetch): Promise<void> {
  await pollLayerToKv(
    "weather_alerts",
    NWS_ACTIVE_URL,
    900,
    "application/geo+json",
    (text) => normalizeNwsAlerts(JSON.parse(text)),
    env,
    fetcher
  );
}

export async function pollOutagesToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  await pollLayerToKv(
    "outages",
    buildIodaAlertsUrl(now),
    1800,
    "application/json",
    (text) => normalizeIodaAlerts(JSON.parse(text)),
    env,
    fetcher
  );
}

export async function pollEonetToKv(env: Env, fetcher: typeof fetch = fetch): Promise<void> {
  await pollLayerToKv(
    "eonet",
    EONET_EVENTS_URL,
    3600,
    "application/json",
    (text) => normalizeEonetEvents(JSON.parse(text)),
    env,
    (input, init) => fetcher(input, { ...init, signal: AbortSignal.timeout(5000) }),
  );
}

export async function pollSpaceWeatherToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  if (!env.ATLAS_KV) return;
  try {
    const [scalesRes, kpRes] = await Promise.all([
      fetcher(SWPC_SCALES_URL, {
        headers: { "user-agent": USER_AGENT, accept: "application/json" },
        signal: AbortSignal.timeout(5000),
      }),
      fetcher(SWPC_KP_FORECAST_URL, {
        headers: { "user-agent": USER_AGENT, accept: "application/json" },
        signal: AbortSignal.timeout(5000),
      }),
    ]);
    if (!scalesRes.ok || !kpRes.ok) {
      console.error(`[cron:space_weather] HTTP scales=${scalesRes.status} kp=${kpRes.status}`);
      return;
    }
    const [scalesJson, kpJson] = await Promise.all([scalesRes.json(), kpRes.json()]);
    const nowIso = now.toISOString();
    const normalized = normalizeSpaceWeather(scalesJson, kpJson, now);
    const etagPayload = JSON.stringify({
      currentKp: normalized.currentKp,
      scales: normalized.scales,
      forecast: normalized.forecast,
      sourceTime: normalized.sourceTime,
    });
    const nextEtag = computeWeakEtag(etagPayload);
    const dataJson = JSON.stringify(normalized);
    const kvPayload =
      `{"etag":${JSON.stringify(nextEtag)},"updatedAt":${JSON.stringify(nowIso)},` +
      `"ttlSeconds":1800,"data":${dataJson}}`;
    await env.ATLAS_KV.put("space_weather", kvPayload);
  } catch (error) {
    console.error("[cron:space_weather] poll failed", error);
  }
}

async function getStoredSpaceWeather(env: Env): Promise<SpaceWeatherResponse> {
  const empty: SpaceWeatherResponse = {
    updatedAt: new Date().toISOString(),
    sourceTime: null,
    source: "NOAA SWPC",
    currentKp: null,
    scales: {
      g: { scale: 0, text: "none" },
      s: { scale: 0, text: "none" },
      r: { scale: 0, text: "none" },
    },
    forecast: { kpNext: [], days: [] },
  };
  if (!env.ATLAS_KV) return empty;
  const raw = await env.ATLAS_KV.get("space_weather");
  if (!raw) return empty;
  try {
    const parsed = JSON.parse(raw) as StoredSpaceWeatherRecord;
    if (parsed.data && parsed.data.scales) return parsed.data;
  } catch {
    // ignore corrupt cache
  }
  return empty;
}

export async function pollTsunamiToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  if (!env.ATLAS_KV) return;
  try {
    const results = await Promise.allSettled(
      TSUNAMI_FEEDS.map(async (feed) => {
        const res = await fetcher(feed.url, {
          headers: { "user-agent": USER_AGENT, accept: "application/atom+xml, application/xml, text/xml" },
          signal: AbortSignal.timeout(5000),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status} from ${feed.center}`);
        return parseTsunamiAtom(await res.text(), feed.center);
      }),
    );
    const allSucceededOrEmpty: TsunamiMessage[][] = [];
    let anySuccess = false;
    for (const r of results) {
      if (r.status === "fulfilled") {
        anySuccess = true;
        allSucceededOrEmpty.push(r.value);
      } else {
        console.error("[cron:tsunami] feed fetch failed:", r.reason);
      }
    }
    if (!anySuccess) return;

    const nowIso = now.toISOString();
    const merged = mergeTsunamiMessages(allSucceededOrEmpty, now);
    const nextEtag = computeWeakEtag(
      JSON.stringify({ messages: merged.messages, informationalCount: merged.informationalCount }),
    );
    const rawExisting = await env.ATLAS_KV.get("tsunami");
    if (rawExisting) {
      try {
        const parsed = JSON.parse(rawExisting) as Partial<StoredTsunamiRecord>;
        const prevCheckedMs = parsed.updatedAt ? Date.parse(parsed.updatedAt) : 0;
        const recentlyChecked = Number.isFinite(prevCheckedMs) && now.getTime() - prevCheckedMs < 3_600_000;
        if (parsed.etag === nextEtag && recentlyChecked) return;
      } catch {
        // overwrite malformed KV entry
      }
    }
    const kvPayload =
      `{"etag":${JSON.stringify(nextEtag)},"updatedAt":${JSON.stringify(nowIso)},` +
      `"ttlSeconds":900,"data":${JSON.stringify(merged)}}`;
    await env.ATLAS_KV.put("tsunami", kvPayload);
  } catch (error) {
    console.error("[cron:tsunami] poll failed", error);
  }
}

async function getStoredTsunami(env: Env): Promise<TsunamiResponse> {
  const empty: TsunamiResponse = {
    updatedAt: new Date().toISOString(),
    source: "NOAA Tsunami Warning Centers",
    informationalCount: 0,
    messages: [],
  };
  if (!env.ATLAS_KV) return empty;
  const raw = await env.ATLAS_KV.get("tsunami");
  if (!raw) return empty;
  try {
    const parsed = JSON.parse(raw) as StoredTsunamiRecord;
    if (parsed.data && Array.isArray(parsed.data.messages)) return parsed.data;
  } catch {
    // ignore corrupt cache
  }
  return empty;
}

const UCDP_TIMEOUT_MS = 8000;

async function fetchUcdpRemainingPages(
  version: string,
  firstRecords: UcdpEventRecord[],
  totalPages: number,
  token: string,
  fetcher: typeof fetch,
): Promise<{ version: string; records: UcdpEventRecord[] }> {
  if (totalPages <= 1) {
    return { version, records: firstRecords };
  }
  const headers = {
    "user-agent": USER_AGENT,
    accept: "application/json",
    "x-ucdp-access-token": token,
  };
  const coversWholeRelease = totalPages <= UCDP_MAX_PAGES_TO_FETCH;
  const pageIndices: number[] = [];
  if (coversWholeRelease) {
    for (let p = 1; p < totalPages; p++) {
      pageIndices.push(p);
    }
  } else {
    const startPage = Math.max(1, totalPages - (UCDP_MAX_PAGES_TO_FETCH - 1));
    for (let p = startPage; p < totalPages; p++) {
      pageIndices.push(p);
    }
  }

  const collected: UcdpEventRecord[][] = coversWholeRelease ? [firstRecords] : [];
  const batchSize = 6;
  for (let i = 0; i < pageIndices.length; i += batchSize) {
    const batch = pageIndices.slice(i, i + batchSize);
    const batchResults = await Promise.allSettled(
      batch.map(async (p) => {
        const res = await fetcher(buildUcdpCandidateUrl(version, undefined, p), {
          headers,
          signal: AbortSignal.timeout(UCDP_TIMEOUT_MS),
        });
        if (!res.ok) return [] as UcdpEventRecord[];
        const json = (await res.json()) as UcdpApiResponse;
        return Array.isArray(json.Result) ? json.Result : [];
      }),
    );
    for (const r of batchResults) {
      if (r.status === "fulfilled" && r.value.length > 0) {
        collected.push(r.value);
      }
    }
  }
  if (collected.length === 0) collected.push(firstRecords);
  return { version, records: mergeUcdpRecords(collected) };
}

export async function pollConflictToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  if (!env.ATLAS_KV) {
    console.warn("[cron:conflict] ATLAS_KV binding missing; skipping KV write");
    return;
  }
  const token = env.UCDP_ACCESS_TOKEN?.trim();
  let collection: AtlasFeatureCollection;
  if (!token) {
    console.warn("[cron:conflict] UCDP_ACCESS_TOKEN not configured; storing empty layer (awaiting access)");
    collection = {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    };
  } else {
    try {
      const candidates = buildCandidateVersionCandidates(now);
      const headers = {
        "user-agent": USER_AGENT,
        accept: "application/json",
        "x-ucdp-access-token": token,
      };
      let winner: { version: string; firstRecords: UcdpEventRecord[]; totalPages: number } | null = null;
      for (const ver of candidates) {
        try {
          const res = await fetcher(buildUcdpCandidateUrl(ver, undefined, 0), {
            headers,
            signal: AbortSignal.timeout(UCDP_TIMEOUT_MS),
          });
          if (!res.ok) {
            console.warn(`[cron:conflict] candidate ${ver} HTTP ${res.status}`);
            continue;
          }
          const json = (await res.json()) as UcdpApiResponse;
          const records = Array.isArray(json.Result) ? json.Result : [];
          if (records.length === 0) {
            console.warn(`[cron:conflict] candidate ${ver} returned 0 records`);
            continue;
          }
          const totalPages = typeof json.TotalPages === "number" ? json.TotalPages : 1;
          winner = { version: ver, firstRecords: records, totalPages };
          break;
        } catch (err) {
          console.warn(`[cron:conflict] candidate ${ver} error`, err);
        }
      }
      if (!winner) {
        console.error("[cron:conflict] No reachable UCDP candidate version succeeded");
        return;
      }
      const resolved = await fetchUcdpRemainingPages(
        winner.version,
        winner.firstRecords,
        winner.totalPages,
        token,
        fetcher,
      );
      collection = normalizeUcdpEvents({ Result: resolved.records }, resolved.version);
    } catch (error) {
      console.error("[cron:conflict] poll failed", error);
      return;
    }
  }

  const collectionJson = JSON.stringify(collection);
  const etag = computeWeakEtag(collectionJson);
  const existing = await readStoredLayer("conflict", env);
  if (existing?.etag === etag) return;

  const updatedAt = new Date().toISOString();
  const kvPayload =
    `{"etag":${JSON.stringify(etag)},"updatedAt":${JSON.stringify(updatedAt)},` +
    `"count":${collection.features.length},"ttlSeconds":21600,"collection":${collectionJson}}`;
  await env.ATLAS_KV.put("layer:conflict", kvPayload);
}

export async function pollMarketsToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  if (!env.ATLAS_KV) {
    console.warn("[cron:markets] ATLAS_KV binding missing; skipping KV write");
    return;
  }
  const nowIso = now.toISOString();
  const start = new Date(now.getTime() - 45 * 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
  const end = nowIso.slice(0, 10);
  const series: MarketSeries[] = [];

  try {
    const fxUrl =
      `https://api.frankfurter.app/${start}..${end}?from=USD&to=EUR,GBP,JPY,CHF,CNY,INR`;
    const fxRes = await fetcher(fxUrl, {
      headers: { "user-agent": USER_AGENT, accept: "application/json" },
    });
    if (fxRes.ok) {
      series.push(...parseFrankfurterRange(await fxRes.json(), nowIso));
    } else {
      console.error(`[cron:markets] Frankfurter HTTP ${fxRes.status}`);
    }
  } catch (err) {
    console.error("[cron:markets] Frankfurter fetch failed", err);
  }

  const fredResults = await Promise.allSettled(
    DEFAULT_FRED_SERIES.map(async (cfg) => {
      const url = `https://fred.stlouisfed.org/graph/fredgraph.csv?id=${cfg.id}&cosd=${start}`;
      const res = await fetcher(url, {
        headers: { "user-agent": USER_AGENT, accept: "text/csv" },
      });
      if (!res.ok) throw new Error(`HTTP ${res.status} for ${cfg.id}`);
      return parseFredCsv(await res.text(), cfg, nowIso);
    }),
  );
  for (const r of fredResults) {
    if (r.status === "fulfilled" && r.value) {
      series.push(r.value);
    } else if (r.status === "rejected") {
      console.error("[cron:markets] FRED fetch failed:", r.reason);
    }
  }

  if (series.length === 0) {
    console.warn("[cron:markets] No market series collected; skipping KV write");
    return;
  }

  const payload: MarketsResponse = { updatedAt: nowIso, series };
  const dataJson = JSON.stringify(payload);
  const etag = computeWeakEtag(dataJson);
  const kvPayload =
    `{"etag":${JSON.stringify(etag)},"updatedAt":${JSON.stringify(nowIso)},` +
    `"count":${series.length},"ttlSeconds":1800,"data":${dataJson}}`;
  await env.ATLAS_KV.put("markets", kvPayload);
}

async function getStoredMarkets(env: Env): Promise<MarketsResponse> {
  if (!env.ATLAS_KV) return { updatedAt: new Date().toISOString(), series: [] };
  const raw = await env.ATLAS_KV.get("markets");
  if (!raw) return { updatedAt: new Date().toISOString(), series: [] };
  try {
    const parsed = JSON.parse(raw) as StoredMarketsRecord;
    if (parsed.data && Array.isArray(parsed.data.series)) {
      return parsed.data;
    }
  } catch {
    // ignore corrupt cache
  }
  return { updatedAt: new Date().toISOString(), series: [] };
}

const FIRMS_REGIONAL_SLOTS = [
  { id: "americas", bbox: "-170,-60,-30,75" },
  { id: "europe_africa", bbox: "-25,-40,65,72" },
  { id: "asia_oceania", bbox: "65,-50,180,75" },
  { id: "middle_east_south_asia", bbox: "25,5,95,45" },
] as const;

export function selectFirmsRegionBbox(now: Date = new Date()): string {
  const slot = Math.floor(now.getTime() / (30 * 60 * 1000));
  return FIRMS_REGIONAL_SLOTS[slot % FIRMS_REGIONAL_SLOTS.length].bbox;
}

export async function pollWildfiresToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  const key = env.NASA_FIRMS_MAP_KEY?.trim();
  if (!key) {
    console.warn("[cron:wildfires] NASA_FIRMS_MAP_KEY not configured; skipping poll");
    return;
  }
  const slotIndex = Math.floor(now.getTime() / (30 * 60 * 1000)) % FIRMS_REGIONAL_SLOTS.length;
  const regionSlot = FIRMS_REGIONAL_SLOTS[slotIndex];
  const existing = await readStoredLayer("wildfires", env);
  const existingFeatures = existing?.collection.features ?? [];

  // Regional bbox + 200-row regional cap (800 merged total) keeps MODIS_NRT under 8 ms Free-plan CPU,
  // while merging into the single stored wildfires layer preserves the other 3 regions.
  const firmsUrl = `https://firms.modaps.eosdis.nasa.gov/api/area/csv/${key}/MODIS_NRT/${regionSlot.bbox}/1`;
  await pollLayerToKv(
    "wildfires",
    firmsUrl,
    1800,
    "text/csv",
    (text) => {
      const regional = normalizeFirmsCsv(text, FREE_PLAN_FIRMS_ROW_CAP);
      return mergeRegionalWildfires(
        existingFeatures,
        regional.features,
        regionSlot.id,
        now,
        FREE_PLAN_MERGED_WILDFIRES_CAP,
      );
    },
    env,
    fetcher,
    existing,
  );
}

export async function pollNewsToKv(
  env: Env,
  fetcher: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  if (!env.ATLAS_KV) {
    console.warn("[cron:news] ATLAS_KV binding missing; skipping KV write");
    return;
  }
  const nowIso = now.toISOString();
  const rssResults = await Promise.allSettled(
    DEFAULT_NEWS_FEEDS.map(async (feed) => {
      const response = await fetcher(feed.url, {
        headers: {
          "user-agent": USER_AGENT,
          accept: "application/rss+xml, application/xml, text/xml",
        },
      });
      if (!response.ok) {
        throw new Error(`HTTP ${response.status} from ${feed.id}`);
      }
      const xml = await response.text();
      return parseRssFeed(xml, feed, nowIso);
    })
  );

  const collected: NewsItem[] = [];
  for (const res of rssResults) {
    if (res.status === "fulfilled") {
      collected.push(...res.value);
    } else {
      console.error("[cron:news] RSS fetch failed:", res.reason);
    }
  }

  try {
    const gdeltRes = await fetcher(GDELT_DOC_URL, {
      headers: {
        "user-agent": USER_AGENT,
        accept: "application/json",
      },
    });
    if (gdeltRes.ok) {
      const json = await gdeltRes.json();
      collected.push(...parseGdeltDocJson(json, nowIso));
    } else {
      console.error(`[cron:news] GDELT fetch failed: HTTP ${gdeltRes.status}`);
    }
  } catch (err) {
    console.error("[cron:news] GDELT fetch error:", err);
  }

  const existingItems = await getStoredNewsItems(env);
  if (collected.length === 0 && existingItems.length > 0) {
    console.warn("[cron:news] All upstream fetches returned 0 items; preserving existing KV news");
    return;
  }

  const items = mergeNewsWithWindow(collected, existingItems, now);
  if (items.length === 0) {
    console.warn("[cron:news] No news items after merge; skipping KV write");
    return;
  }

  const itemsJson = JSON.stringify(items);
  const etag = computeWeakEtag(itemsJson);
  const kvPayload =
    `{"etag":${JSON.stringify(etag)},"updatedAt":${JSON.stringify(nowIso)},` +
    `"count":${items.length},"ttlSeconds":1800,"items":${itemsJson}}`;
  await env.ATLAS_KV.put("news", kvPayload);
}

async function getStoredNewsItems(env: Env): Promise<NewsItem[]> {
  if (!env.ATLAS_KV) return [];
  const raw = await env.ATLAS_KV.get("news");
  if (!raw) return [];
  try {
    const parsed = JSON.parse(raw) as StoredNewsRecord;
    return Array.isArray(parsed.items) ? parsed.items : [];
  } catch {
    return [];
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method !== "GET" && request.method !== "POST") {
      return jsonResponse(
        { error: "method_not_allowed", message: "Only GET and POST are supported." },
        405
      );
    }

    if (request.method === "GET" && url.pathname === "/v1/manifest") {
      const manifest = await buildManifest(env);
      return jsonResponse(manifest, 200, { "cache-control": "public, max-age=60" });
    }

    if (request.method === "GET" && url.pathname === "/v1/markets") {
      const markets = await getStoredMarkets(env);
      const body = JSON.stringify(markets);
      const etag = computeWeakEtag(body);
      if (request.headers.get("if-none-match") === etag) {
        return new Response(null, { status: 304, headers: { etag } });
      }
      return new Response(body, {
        status: 200,
        headers: {
          "content-type": "application/json; charset=utf-8",
          "cache-control": "public, max-age=60",
          etag,
        },
      });
    }

    if (request.method === "GET" && url.pathname === "/v1/space-weather") {
      const data = await getStoredSpaceWeather(env);
      const body = JSON.stringify(data);
      const etag = computeWeakEtag(body);
      if (request.headers.get("if-none-match") === etag) {
        return new Response(null, { status: 304, headers: { etag } });
      }
      return new Response(body, {
        status: 200,
        headers: {
          "content-type": "application/json; charset=utf-8",
          "cache-control": "public, max-age=60",
          etag,
        },
      });
    }

    if (request.method === "GET" && url.pathname === "/v1/tsunami") {
      const data = await getStoredTsunami(env);
      const body = JSON.stringify(data);
      const etag = computeWeakEtag(body);
      if (request.headers.get("if-none-match") === etag) {
        return new Response(null, { status: 304, headers: { etag } });
      }
      return new Response(body, {
        status: 200,
        headers: {
          "content-type": "application/json; charset=utf-8",
          "cache-control": "public, max-age=60",
          etag,
        },
      });
    }

    if (request.method === "GET" && url.pathname === "/v1/weather/point") {
      const rawLat = url.searchParams.get("lat");
      const rawLon = url.searchParams.get("lon");
      const lat = rawLat !== null ? Number(rawLat) : Number.NaN;
      const lon = rawLon !== null ? Number(rawLon) : Number.NaN;
      if (!Number.isFinite(lat) || lat < -90 || lat > 90 || !Number.isFinite(lon) || lon < -180 || lon > 180) {
        return jsonResponse({ error: "invalid_coords", message: "lat/lon must be valid coordinates" }, 400);
      }
      const rawUnits = url.searchParams.get("units")?.toLowerCase();
      const units: WeatherUnits = rawUnits === "imperial" ? "imperial" : "metric";
      const roundedLat = roundCoord(lat);
      const roundedLon = roundCoord(lon);

      const cache = typeof caches !== "undefined" ? caches.default : null;
      const cacheKeyUrl = new URL(url.origin + "/v1/weather/point");
      cacheKeyUrl.searchParams.set("lat", roundedLat.toFixed(1));
      cacheKeyUrl.searchParams.set("lon", roundedLon.toFixed(1));
      cacheKeyUrl.searchParams.set("units", units);
      const cacheKey = new Request(cacheKeyUrl.toString(), { method: "GET" });
      const cached = cache ? await cache.match(cacheKey) : undefined;
      if (cached) {
        return cached;
      }

      try {
        const upstreamRes = await fetch(buildOpenMeteoUrl(roundedLat, roundedLon, units), {
          headers: { "user-agent": USER_AGENT, accept: "application/json" },
          signal: AbortSignal.timeout(5000),
        });
        if (!upstreamRes.ok) {
          return jsonResponse(
            { error: "upstream_error", message: `Open-Meteo HTTP ${upstreamRes.status}` },
            502,
          );
        }
        const normalized = normalizePointWeather(await upstreamRes.json(), roundedLat, roundedLon, units);
        const response = jsonResponse(normalized, 200, { "cache-control": "public, max-age=600" });
        if (cache) {
          await cache.put(cacheKey, response.clone());
        }
        return response;
      } catch (error) {
        console.error("[weather:point] fetch failed", error);
        return jsonResponse({ error: "upstream_timeout", message: "Weather provider unavailable" }, 504);
      }
    }

    if (request.method === "GET" && url.pathname === "/v1/flights") {
      if (!isFlightsEnabled(env)) {
        const degraded: FlightsDegradedResponse = {
          error: "flights_unavailable",
          message: "Flights unavailable",
          retryAfterSeconds: null,
          degraded: true,
        };
        return jsonResponse(degraded, 503, { "cache-control": "no-store" });
      }

      const lat = Number(url.searchParams.get("lat"));
      const lon = Number(url.searchParams.get("lon"));
      const rawRadius = Number(url.searchParams.get("radiusNm") ?? "100");
      if (
        !Number.isFinite(lat) ||
        lat < -90 ||
        lat > 90 ||
        !Number.isFinite(lon) ||
        lon < -180 ||
        lon > 180 ||
        !Number.isFinite(rawRadius) ||
        rawRadius <= 0
      ) {
        return jsonResponse({ error: "invalid_coords", message: "lat/lon/radiusNm out of range" }, 400);
      }

      const nowMs = Date.now();
      const cache = typeof caches !== "undefined" ? caches.default : null;
      const cooldownKey = new Request(url.origin + "/_internal/flights-cooldown", { method: "GET" });
      let activeCooldownUntil = flightsCooldownUntilMs;
      if (activeCooldownUntil <= nowMs && cache) {
        const cachedCooldown = await cache.match(cooldownKey);
        if (cachedCooldown) {
          const until = Number(await cachedCooldown.text());
          if (Number.isFinite(until) && until > nowMs) {
            activeCooldownUntil = until;
            flightsCooldownUntilMs = until;
          }
        }
      }
      if (activeCooldownUntil > nowMs) {
        const retryAfterSeconds = Math.max(1, Math.ceil((activeCooldownUntil - nowMs) / 1000));
        const degraded: FlightsDegradedResponse = {
          error: "rate_limited",
          message: "Flights paused (limit reached)",
          retryAfterSeconds,
          degraded: true,
        };
        return jsonResponse(degraded, 429, {
          "cache-control": "no-store",
          "retry-after": String(retryAfterSeconds),
        });
      }

      const q = quantizeFlightsQuery(lat, lon, rawRadius);
      const cacheKeyUrl = new URL(url.origin + "/v1/flights");
      cacheKeyUrl.searchParams.set("lat", q.lat.toFixed(1));
      cacheKeyUrl.searchParams.set("lon", q.lon.toFixed(1));
      cacheKeyUrl.searchParams.set("radiusNm", String(q.radiusNm));
      const cacheKey = new Request(cacheKeyUrl.toString(), { method: "GET" });
      const cached = cache ? await cache.match(cacheKey) : undefined;
      if (cached) {
        return cached;
      }

      const apiKey = env.ADSB_LOL_API_KEY?.trim();
      if (!apiKey) {
        const degraded: FlightsDegradedResponse = {
          error: "flights_unavailable",
          message: "Flights unavailable",
          retryAfterSeconds: null,
          degraded: true,
        };
        return jsonResponse(degraded, 503, { "cache-control": "no-store" });
      }

      try {
        const upstreamRes = await fetch(buildAdsbLolFlightsUrl(q.lat, q.lon, q.radiusNm), {
          headers: {
            "user-agent": USER_AGENT,
            accept: "application/json",
            "x-api-key": apiKey,
          },
          signal: AbortSignal.timeout(FLIGHTS_OUTBOUND_TIMEOUT_MS),
        });

        if (upstreamRes.status === 429) {
          const retryAfterSeconds = parseRetryAfterSeconds(upstreamRes.headers.get("retry-after"), nowMs);
          flightsCooldownUntilMs = nowMs + retryAfterSeconds * 1000;
          if (cache) {
            await cache.put(
              cooldownKey,
              new Response(String(flightsCooldownUntilMs), {
                status: 200,
                headers: { "cache-control": `public, max-age=${retryAfterSeconds}` },
              }),
            );
          }
          const degraded: FlightsDegradedResponse = {
            error: "rate_limited",
            message: "Flights paused (limit reached)",
            retryAfterSeconds,
            degraded: true,
          };
          return jsonResponse(degraded, 429, {
            "cache-control": "no-store",
            "retry-after": String(retryAfterSeconds),
          });
        }

        if (!upstreamRes.ok) {
          const degraded: FlightsDegradedResponse = {
            error: "upstream_error",
            message: "Flights unavailable",
            retryAfterSeconds: null,
            degraded: true,
          };
          return jsonResponse(degraded, 503, { "cache-control": "no-store" });
        }

        const payload = (await upstreamRes.json()) as unknown;
        const body = normalizeAdsbLolFlights(payload, new Date(nowMs).toISOString());
        const response = jsonResponse(body, 200, {
          "cache-control": `public, max-age=${FLIGHTS_EDGE_CACHE_TTL_SECONDS}`,
        });
        if (cache) {
          await cache.put(cacheKey, response.clone());
        }
        return response;
      } catch (error) {
        console.error("[flights] upstream fetch failed", error);
        const degraded: FlightsDegradedResponse = {
          error: "upstream_error",
          message: "Flights unavailable",
          retryAfterSeconds: null,
          degraded: true,
        };
        return jsonResponse(degraded, 503, { "cache-control": "no-store" });
      }
    }

    if (request.method === "GET" && url.pathname === "/v1/news") {
      const region = url.searchParams.get("region");
      const rawLimit = url.searchParams.get("limit");
      const limit = rawLimit !== null ? Number(rawLimit) : null;
      if (rawLimit !== null && (!Number.isFinite(limit) || (limit ?? 0) <= 0)) {
        return jsonResponse(
          { error: "invalid_limit", message: "limit must be a positive integer" },
          400
        );
      }
      const cursor = url.searchParams.get("cursor");
      const items = await getStoredNewsItems(env);
      const result = queryNewsItems(items, { region, limit, cursor });
      const body = JSON.stringify(result);
      const etag = computeWeakEtag(body);
      if (request.headers.get("if-none-match") === etag) {
        return new Response(null, { status: 304, headers: { etag } });
      }
      return new Response(body, {
        status: 200,
        headers: {
          "content-type": "application/json; charset=utf-8",
          "cache-control": "public, max-age=60",
          etag,
        },
      });
    }

    if (request.method === "GET" && url.pathname.startsWith("/v1/layers/")) {
      const layer = url.pathname.slice("/v1/layers/".length);
      if (!VALID_LAYERS.has(layer)) {
        return jsonResponse({ error: "unknown_layer", message: `Unknown layer: ${layer}` }, 404);
      }

      const rawBbox = url.searchParams.get("bbox");
      const bbox = parseBbox(rawBbox);
      if (rawBbox !== null && bbox === null) {
        return jsonResponse(
          { error: "invalid_bbox", message: "bbox must be west,south,east,north" },
          400
        );
      }

      const base = await getLayerCollection(layer as LayerId, env);
      const result = filterFeatureCollection(base, url.searchParams.get("since"), bbox);
      const body = JSON.stringify(result);
      const etag = computeWeakEtag(body);
      if (request.headers.get("if-none-match") === etag) {
        return new Response(null, { status: 304, headers: { etag } });
      }

      return new Response(body, {
        status: 200,
        headers: {
          "content-type": "application/geo+json; charset=utf-8",
          "cache-control": "public, max-age=60",
          etag,
        },
      });
    }

    return jsonResponse(
      { error: "not_found", message: `No route for ${request.method} ${url.pathname}` },
      404
    );
  },

  async scheduled(controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    const scheduledDate = new Date(controller.scheduledTime);
    const minute = scheduledDate.getUTCMinutes();
    const hour = scheduledDate.getUTCHours();
    const tasks: Array<Promise<void>> = [];

    if (minute % 15 === 0) {
      tasks.push(pollEarthquakesToKv(env));
      tasks.push(pollTsunamiToKv(env, fetch, scheduledDate));
      if (minute === 0 || minute === 30) {
        tasks.push(pollOutagesToKv(env, fetch, scheduledDate));
      }
    }
    if (minute % 15 === 5) {
      tasks.push(pollWeatherAlertsToKv(env));
      if (minute === 5 || minute === 35) {
        tasks.push(pollMarketsToKv(env, fetch, scheduledDate));
      }
      if (minute === 20 || minute === 50) {
        tasks.push(pollSpaceWeatherToKv(env, fetch, scheduledDate));
      }
      if (minute === 20 && hour % 6 === 4) {
        tasks.push(pollConflictToKv(env));
      }
    }
    if (minute === 10 || minute === 40) {
      tasks.push(pollDisastersToKv(env));
      if (minute === 40) {
        tasks.push(pollEonetToKv(env));
      }
    }
    if (minute === 25 || minute === 55) {
      tasks.push(pollNewsToKv(env, fetch, scheduledDate));
    }
    if (minute === 12 || minute === 42) {
      tasks.push(pollWildfiresToKv(env, fetch, scheduledDate));
    }

    if (tasks.length > 0) {
      ctx.waitUntil(Promise.all(tasks));
    }
  },
} satisfies ExportedHandler<Env>;
