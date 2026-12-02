import { normalizeGdacsRss } from "./disasters";
import {
  type AtlasFeatureCollection,
  type LayerId,
  MAX_FEATURES_PER_RESPONSE,
  normalizeUsgsEarthquakes,
} from "./earthquakes";
import {
  DEFAULT_NEWS_FEEDS,
  deduplicateAndSortNews,
  GDELT_DOC_URL,
  type NewsItem,
  parseGdeltDocJson,
  parseRssFeed,
  queryNewsItems,
  type StoredNewsRecord,
} from "./news";
import { normalizeNwsAlerts } from "./weatherAlerts";
import { FREE_PLAN_FIRMS_ROW_CAP, normalizeFirmsCsv } from "./wildfires";

export type { LayerId, AtlasFeature, AtlasFeatureCollection } from "./earthquakes";
export type { NewsItem, NewsResponse } from "./news";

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
  fetcher: typeof fetch
): Promise<void> {
  try {
    const existing = await readStoredLayer(layer, env);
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
    const nextEtag = response.headers.get("etag") ?? computeWeakEtag(JSON.stringify(normalized));

    if (env.ATLAS_KV && nextEtag !== prevEtag) {
      const record: StoredLayerRecord = {
        etag: nextEtag,
        updatedAt: new Date().toISOString(),
        count: normalized.features.length,
        ttlSeconds,
        collection: normalized,
      };
      await env.ATLAS_KV.put(`layer:${layer}`, JSON.stringify(record));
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

const FIRMS_REGIONAL_BBOXES = [
  "-170,-60,-30,75", // Americas
  "-25,-40,65,72",  // Europe & Africa
  "65,-50,180,75",  // Asia & Oceania
  "25,5,95,45",     // Middle East & South Asia
] as const;

export function selectFirmsRegionBbox(now: Date = new Date()): string {
  const slot = Math.floor(now.getTime() / (30 * 60 * 1000));
  return FIRMS_REGIONAL_BBOXES[slot % FIRMS_REGIONAL_BBOXES.length];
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
  const bbox = selectFirmsRegionBbox(now);
  // Regional bbox + 1,000-row cap keeps MODIS_NRT within the 10 ms Free-plan CPU limit.
  const firmsUrl = `https://firms.modaps.eosdis.nasa.gov/api/area/csv/${key}/MODIS_NRT/${bbox}/1`;
  await pollLayerToKv(
    "wildfires",
    firmsUrl,
    1800,
    "text/csv",
    (text) => normalizeFirmsCsv(text, FREE_PLAN_FIRMS_ROW_CAP),
    env,
    fetcher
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

  const items = deduplicateAndSortNews(collected);
  const body = JSON.stringify(items);
  const record: StoredNewsRecord = {
    etag: computeWeakEtag(body),
    updatedAt: nowIso,
    count: items.length,
    ttlSeconds: 1800,
    items,
  };
  await env.ATLAS_KV.put("news", JSON.stringify(record));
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
    const tasks: Array<Promise<void>> = [];

    if (minute % 15 === 0) {
      tasks.push(pollEarthquakesToKv(env), pollWeatherAlertsToKv(env));
    }
    if (minute === 10 || minute === 40) {
      tasks.push(pollDisastersToKv(env), pollNewsToKv(env, fetch, scheduledDate));
    }
    if (minute === 20 || minute === 50) {
      tasks.push(pollWildfiresToKv(env, fetch, scheduledDate));
    }

    if (tasks.length > 0) {
      ctx.waitUntil(Promise.all(tasks));
    }
  },
} satisfies ExportedHandler<Env>;
