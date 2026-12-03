import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { normalizeGdacsRss } from "../src/disasters";
import { normalizeNwsAlerts } from "../src/weatherAlerts";
import { mapFireSeverity, mergeRegionalWildfires, normalizeFirmsCsv } from "../src/wildfires";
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

  it("maps numeric MODIS confidence (0..100) and string VIIRS confidence", () => {
    expect(mapFireSeverity("90", 20)).toBe(3);
    expect(mapFireSeverity("55", 20)).toBe(2);
    expect(mapFireSeverity("15", 20)).toBe(1);
    expect(mapFireSeverity("high", 10)).toBe(3);
    expect(mapFireSeverity("nominal", 10)).toBe(2);
    expect(mapFireSeverity("low", 10)).toBe(1);
    expect(mapFireSeverity("15", 120)).toBe(4);

    const modisCsv = [
      "latitude,longitude,brightness,scan,track,acq_date,acq_time,satellite,instrument,confidence,version,bright_t31,frp,daynight",
      "12.3456,78.9012,320.5,1.0,1.0,2026-12-01,1030,Aqua,MODIS,85,6.1NRT,290.1,35.2,D",
      "-10.0,20.0,305.0,1.0,1.0,2026-12-01,1030,Terra,MODIS,20,6.1NRT,288.0,5.0,N",
    ].join("\n");
    const parsed = normalizeFirmsCsv(modisCsv);
    expect(parsed.features.length).toBe(2);
    expect(parsed.features[0].properties.severity).toBe(3);
    expect(parsed.features[1].properties.severity).toBe(1);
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

  it("retains <24h features for the polled wildfire region when FIRMS returns empty or partial swaths", () => {
    const now = new Date("2026-12-03T03:30:00.000Z");
    const existing: AtlasFeatureCollection["features"] = [
      {
        type: "Feature",
        geometry: { type: "Point", coordinates: [-120.5, 38.5] },
        properties: {
          id: "firms:38.5000_-120.5000_2026-12-02_1800",
          layer: "wildfires",
          title: "Active fire (42.0 MW)",
          severity: 3,
          time: "2026-12-02T18:00:00.000Z",
          source: "NASA FIRMS",
          url: "https://firms.modaps.eosdis.nasa.gov/map/",
          meta: { regionSlot: "americas", frp: 42 },
        },
      },
      {
        type: "Feature",
        geometry: { type: "Point", coordinates: [12.0, 42.0] },
        properties: {
          id: "firms:42.0000_12.0000_2026-12-03_0040",
          layer: "wildfires",
          title: "Active fire (15.0 MW)",
          severity: 2,
          time: "2026-12-03T00:40:00.000Z",
          source: "NASA FIRMS",
          url: "https://firms.modaps.eosdis.nasa.gov/map/",
          meta: { regionSlot: "europe_africa", frp: 15 },
        },
      },
      {
        type: "Feature",
        geometry: { type: "Point", coordinates: [-70.0, -10.0] },
        properties: {
          id: "firms:-10.0000_-70.0000_2026-12-02_0100",
          layer: "wildfires",
          title: "Expired fire",
          severity: 2,
          time: "2026-12-02T01:00:00.000Z",
          source: "NASA FIRMS",
          url: "https://firms.modaps.eosdis.nasa.gov/map/",
          meta: { regionSlot: "americas", frp: 10 },
        },
      },
    ];

    const emptyMerged = mergeRegionalWildfires(existing, [], "americas", now, 800);
    expect(emptyMerged.features.map((f) => f.properties.id)).toEqual([
      "firms:38.5000_-120.5000_2026-12-02_1800",
      "firms:42.0000_12.0000_2026-12-03_0040",
    ]);

    const partialIncoming: AtlasFeatureCollection["features"] = [
      {
        type: "Feature",
        geometry: { type: "Point", coordinates: [-100.0, 20.0] },
        properties: {
          id: "firms:20.0000_-100.0000_2026-12-03_0200",
          layer: "wildfires",
          title: "Active fire (120.0 MW)",
          severity: 4,
          time: "2026-12-03T02:00:00.000Z",
          source: "NASA FIRMS",
          url: "https://firms.modaps.eosdis.nasa.gov/map/",
          meta: { frp: 120 },
        },
      },
    ];
    const partialMerged = mergeRegionalWildfires(existing, partialIncoming, "americas", now, 800);
    expect(partialMerged.features).toHaveLength(3);
    expect(partialMerged.features[0].properties.id).toBe("firms:20.0000_-100.0000_2026-12-03_0200");
  });
});
