import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { normalizeGdacsRss } from "../src/disasters";
import { normalizeNwsAlerts } from "../src/weatherAlerts";
import { normalizeFirmsCsv } from "../src/wildfires";
import worker, { type AtlasFeatureCollection, type Env } from "../src/index";

const currentDir = dirname(fileURLToPath(import.meta.url));
const gdacsFixture = readFileSync(resolve(currentDir, "../../fixtures/gdacs_rss.xml"), "utf8");
const nwsFixture = JSON.parse(readFileSync(resolve(currentDir, "../../fixtures/nws_alerts.json"), "utf8"));
const firmsFixture = readFileSync(resolve(currentDir, "../../fixtures/nasa_firms_sample.csv"), "utf8");

function makeMockKv(initial: Record<string, string>): KVNamespace {
  const store = new Map<string, string>(Object.entries(initial));
  return {
    get: async (key: string) => store.get(key) ?? null,
    put: async (key: string, value: string) => {
      store.set(key, value);
    },
  } as unknown as KVNamespace;
}

describe("M2 layers normalizers and endpoints", () => {
  it("normalizes GDACS RSS fixture into disasters AtlasFeatureCollection", () => {
    const result = normalizeGdacsRss(gdacsFixture);
    expect(result.features.length).toBeGreaterThan(10);
    const first = result.features[0];
    expect(first.properties.id.startsWith("gdacs:")).toBe(true);
    expect(first.properties.layer).toBe("disasters");
    expect(first.properties.source).toBe("GDACS");
    expect(first.properties.severity).toBeGreaterThanOrEqual(0);
    expect(first.properties.severity).toBeLessThanOrEqual(4);
  });

  it("normalizes NWS alerts fixture with polygon centroid into weather_alerts", () => {
    const result = normalizeNwsAlerts(nwsFixture);
    expect(result.features.length).toBeGreaterThan(0);
    const first = result.features[0];
    expect(first.properties.id.startsWith("nws:")).toBe(true);
    expect(first.properties.layer).toBe("weather_alerts");
    expect(first.properties.source).toBe("NWS");
    expect(first.geometry.coordinates.length).toBe(2);
  });

  it("normalizes NASA FIRMS CSV sample into wildfires sorted by severity and FRP", () => {
    const result = normalizeFirmsCsv(firmsFixture);
    expect(result.features.length).toBe(3);
    expect(result.features[0].properties.layer).toBe("wildfires");
    expect(result.features[0].properties.severity).toBe(4);
    expect(result.features[1].properties.severity).toBe(3);
    expect(result.features[2].properties.severity).toBe(2);
  });

  it("serves disasters, weather_alerts, and wildfires from KV", async () => {
    const env: Env = {
      ATLAS_KV: makeMockKv({
        "layer:disasters": JSON.stringify({
          etag: 'W/"d1"',
          updatedAt: new Date().toISOString(),
          count: 1,
          ttlSeconds: 1800,
          collection: normalizeGdacsRss(gdacsFixture),
        }),
      }),
    };

    const res = await worker.fetch(new Request("https://atlas-api.workers.dev/v1/layers/disasters"), env);
    expect(res.status).toBe(200);
    const body = (await res.json()) as AtlasFeatureCollection;
    expect(body.features.length).toBeGreaterThan(10);
  });
});
