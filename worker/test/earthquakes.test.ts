import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it, vi } from "vitest";
import { mapMagnitudeToSeverity, normalizeUsgsEarthquakes } from "../src/earthquakes";
import worker, {
  type AtlasFeatureCollection,
  type Env,
  type ManifestResponse,
  type StoredLayerRecord,
  pollEarthquakesToKv,
} from "../src/index";

const currentDir = dirname(fileURLToPath(import.meta.url));
const usgsFixture = JSON.parse(
  readFileSync(resolve(currentDir, "../../fixtures/usgs_earthquakes.geojson"), "utf8")
);

function makeMockKv(initial: Record<string, string>) {
  const store = new Map<string, string>(Object.entries(initial));
  const putKeys: string[] = [];
  const kv = {
    get: async (key: string) => store.get(key) ?? null,
    put: async (key: string, value: string) => {
      putKeys.push(key);
      store.set(key, value);
    },
  } as unknown as KVNamespace;
  return { kv, store, putKeys };
}

describe("USGS earthquakes normalizer and /v1/layers/earthquakes contract", () => {
  it("normalizes real USGS fixture into AtlasFeatureCollection", () => {
    const normalized = normalizeUsgsEarthquakes(usgsFixture);
    expect(normalized.type).toBe("FeatureCollection");
    expect(normalized.maxFeatures).toBe(5000);
    expect(normalized.features.length).toBeGreaterThan(200);

    const first = normalized.features[0];
    expect(first.type).toBe("Feature");
    expect(first.geometry.type).toBe("Point");
    expect(first.geometry.coordinates.length).toBeGreaterThanOrEqual(2);
    expect(first.properties.id.startsWith("usgs:")).toBe(true);
    expect(first.properties.layer).toBe("earthquakes");
    expect(first.properties.source).toBe("USGS");
    expect(first.properties.severity).toBeGreaterThanOrEqual(0);
    expect(first.properties.severity).toBeLessThanOrEqual(4);
    expect(Number.isNaN(Date.parse(first.properties.time))).toBe(false);
  });

  it("maps magnitudes to severity bands 0..4", () => {
    expect(mapMagnitudeToSeverity(null)).toBe(0);
    expect(mapMagnitudeToSeverity(1.2)).toBe(0);
    expect(mapMagnitudeToSeverity(3.1)).toBe(1);
    expect(mapMagnitudeToSeverity(4.9)).toBe(2);
    expect(mapMagnitudeToSeverity(6.0)).toBe(3);
    expect(mapMagnitudeToSeverity(7.2)).toBe(4);
  });

  it("stores one KV key per layer and serves manifest + 304 ETag responses", async () => {
    const { kv, putKeys } = makeMockKv({});
    const env: Env = { ATLAS_KV: kv };

    const mockFetch = vi.fn(async (_input: RequestInfo | URL, init?: RequestInit) => {
      const headers = init?.headers as Record<string, string>;
      expect(headers["user-agent"]).toBe("AtlasGlobalMonitor/1.0 (https://github.com/mizan989/Atlas)");
      return new Response(JSON.stringify(usgsFixture), {
        status: 200,
        headers: { etag: 'W/"usgs-v1"' },
      });
    });

    await pollEarthquakesToKv(env, mockFetch as unknown as typeof fetch);
    expect(putKeys).toEqual(["layer:earthquakes"]);

    const manifestRes = await worker.fetch(
      new Request("https://atlas-api.workers.dev/v1/manifest"),
      env
    );
    const manifest = (await manifestRes.json()) as ManifestResponse;
    const eqManifest = manifest.layers.find((l) => l.id === "earthquakes");
    expect(eqManifest?.count).toBeGreaterThan(200);
    expect(eqManifest?.updatedAt).toBeTruthy();

    const res1 = await worker.fetch(
      new Request("https://atlas-api.workers.dev/v1/layers/earthquakes?bbox=-180,-90,180,90"),
      env
    );
    expect(res1.status).toBe(200);
    const etag = res1.headers.get("etag");
    expect(etag).toBeTruthy();

    const body = (await res1.json()) as AtlasFeatureCollection;
    expect(body.features.length).toBe(eqManifest?.count);

    const res304 = await worker.fetch(
      new Request("https://atlas-api.workers.dev/v1/layers/earthquakes?bbox=-180,-90,180,90", {
        headers: { "if-none-match": etag! },
      }),
      env
    );
    expect(res304.status).toBe(304);
  });

  it("logs cron failures without throwing", async () => {
    const errorSpy = vi.spyOn(console, "error").mockImplementation(() => {});
    const failingFetch = vi.fn(async () => new Response("rate limited", { status: 429 }));

    await pollEarthquakesToKv({}, failingFetch as unknown as typeof fetch);
    expect(errorSpy).toHaveBeenCalledOnce();
    errorSpy.mockRestore();
  });

  it("returns 404 for unknown layers", async () => {
    const res = await worker.fetch(
      new Request("https://atlas-api.workers.dev/v1/layers/unknown"),
      {}
    );
    expect(res.status).toBe(404);
  });
});
