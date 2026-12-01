import {
  type AtlasFeatureCollection,
  type LayerId,
  MAX_FEATURES_PER_RESPONSE,
  normalizeUsgsEarthquakes,
} from "./earthquakes";

export type { LayerId, AtlasFeature, AtlasFeatureCollection } from "./earthquakes";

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

export interface Env {
  ATLAS_KV?: KVNamespace;
}

const USGS_ALL_DAY_URL = "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/all_day.geojson";

const DEFAULT_LAYERS: Array<{ id: LayerId; ttlSeconds: number }> = [
  { id: "earthquakes", ttlSeconds: 300 },
  { id: "wildfires", ttlSeconds: 900 },
  { id: "disasters", ttlSeconds: 900 },
  { id: "weather_alerts", ttlSeconds: 300 },
  { id: "conflict", ttlSeconds: 3600 },
  { id: "outages", ttlSeconds: 900 },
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

export async function buildManifest(env: Env): Promise<ManifestResponse> {
  const layers: LayerStatus[] = await Promise.all(
    DEFAULT_LAYERS.map(async ({ id, ttlSeconds }) => {
      const raw = env.ATLAS_KV ? await env.ATLAS_KV.get(`manifest:${id}`) : null;
      if (raw) {
        try {
          const parsed = JSON.parse(raw) as Partial<LayerStatus>;
          return {
            id,
            updatedAt: typeof parsed.updatedAt === "string" ? parsed.updatedAt : null,
            count: typeof parsed.count === "number" ? parsed.count : 0,
            ttlSeconds,
          };
        } catch {
          // Fall back to empty metadata if cached manifest entry is malformed.
        }
      }
      return { id, updatedAt: null, count: 0, ttlSeconds };
    })
  );

  return {
    generatedAt: new Date().toISOString(),
    layers,
  };
}

async function getLayerCollection(layer: LayerId, env: Env): Promise<AtlasFeatureCollection> {
  if (env.ATLAS_KV) {
    const cached = await env.ATLAS_KV.get(`layer:${layer}`);
    if (cached) {
      try {
        return JSON.parse(cached) as AtlasFeatureCollection;
      } catch {
        // Fall through to empty collection on corrupt KV entry.
      }
    }
  }
  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: false,
    features: [],
  };
}

export async function pollEarthquakesToKv(env: Env, fetcher: typeof fetch = fetch): Promise<void> {
  const prevEtag = env.ATLAS_KV ? await env.ATLAS_KV.get("etag:earthquakes") : null;
  const headers: Record<string, string> = {
    "user-agent": "AtlasGlobalMonitor/1.0 (https://github.com/builtbyhand/Atlas)",
    accept: "application/geo+json, application/json",
  };
  if (prevEtag) {
    headers["if-none-match"] = prevEtag;
  }

  const response = await fetcher(USGS_ALL_DAY_URL, { headers });
  if (response.status === 304 || !response.ok) {
    return;
  }

  const raw = await response.json();
  const normalized = normalizeUsgsEarthquakes(raw);
  const serialized = JSON.stringify(normalized);
  const nextEtag = response.headers.get("etag") ?? computeWeakEtag(serialized);

  if (env.ATLAS_KV && nextEtag !== prevEtag) {
    await Promise.all([
      env.ATLAS_KV.put("layer:earthquakes", serialized),
      env.ATLAS_KV.put("etag:earthquakes", nextEtag),
      env.ATLAS_KV.put(
        "manifest:earthquakes",
        JSON.stringify({
          id: "earthquakes",
          updatedAt: new Date().toISOString(),
          count: normalized.features.length,
          ttlSeconds: 300,
        })
      ),
    ]);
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

  async scheduled(_controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    ctx.waitUntil(pollEarthquakesToKv(env));
  },
} satisfies ExportedHandler<Env>;
