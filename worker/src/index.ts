export type LayerId =
  | "earthquakes"
  | "wildfires"
  | "disasters"
  | "weather_alerts"
  | "conflict"
  | "outages";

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

const DEFAULT_LAYERS: Array<{ id: LayerId; ttlSeconds: number }> = [
  { id: "earthquakes", ttlSeconds: 300 },
  { id: "wildfires", ttlSeconds: 900 },
  { id: "disasters", ttlSeconds: 900 },
  { id: "weather_alerts", ttlSeconds: 300 },
  { id: "conflict", ttlSeconds: 3600 },
  { id: "outages", ttlSeconds: 900 },
];

function jsonResponse(body: unknown, status = 200, extraHeaders?: Record<string, string>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      ...extraHeaders,
    },
  });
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
      return {
        id,
        updatedAt: null,
        count: 0,
        ttlSeconds,
      };
    })
  );

  return {
    generatedAt: new Date().toISOString(),
    layers,
  };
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
      return jsonResponse(manifest, 200, {
        "cache-control": "public, max-age=60",
      });
    }

    return jsonResponse(
      { error: "not_found", message: `No route for ${request.method} ${url.pathname}` },
      404
    );
  },

  async scheduled(_controller: ScheduledController, _env: Env, _ctx: ExecutionContext): Promise<void> {
    // Layer polling is implemented starting in M1.
  },
} satisfies ExportedHandler<Env>;
