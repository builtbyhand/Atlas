import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { mapEonetSeverity, normalizeEonetEvents } from "../src/eonet";
import { pollSpaceWeatherToKv, pollTsunamiToKv, type Env } from "../src/index";
import { normalizeSpaceWeather } from "../src/spaceWeather";
import { mergeTsunamiMessages, parseTsunamiAtom } from "../src/tsunami";
import { buildOpenMeteoUrl, normalizePointWeather, roundCoord } from "../src/weatherPoint";

const currentDir = dirname(fileURLToPath(import.meta.url));
const fixturePath = (name: string) => resolve(currentDir, "../../fixtures", name);

describe("M9a worker sources", () => {
  it("normalizes real NASA EONET v3 fixture, excludes wildfires, and maps severity", () => {
    const raw = JSON.parse(readFileSync(fixturePath("nasa_eonet_events.json"), "utf8"));
    const withWildfire = {
      events: [
        {
          id: "EONET_WF_TEST",
          title: "Test Wildfire",
          categories: [{ id: "wildfires", title: "Wildfires" }],
          geometry: [{ type: "Point", coordinates: [-120, 38], date: "2026-12-08T00:00:00Z" }],
        },
        ...(raw.events as unknown[]),
      ],
    };

    const collection = normalizeEonetEvents(withWildfire, 100);
    expect(collection.features.length).toBeGreaterThan(0);
    expect(collection.features.every((f) => f.properties.layer === "eonet")).toBe(true);
    expect(collection.features.some((f) => f.properties.id === "eonet:EONET_WF_TEST")).toBe(false);
    expect(mapEonetSeverity("severeStorms", 100, "kts")).toBe(4);
    expect(mapEonetSeverity("severeStorms", 70, "kts")).toBe(3);
    expect(mapEonetSeverity("volcanoes", null, null)).toBe(2);
    expect(mapEonetSeverity("seaLakeIce", null, null)).toBe(0);
  });

  it("sorts EONET by severity then recency before capping and supports MultiPolygon", () => {
    const raw = {
      events: [
        {
          id: "ICE_1",
          title: "Sea Ice Berg",
          categories: [{ id: "seaLakeIce", title: "Sea and Lake Ice" }],
          geometry: [{ type: "Point", coordinates: [-50, -65], date: "2026-12-08T03:00:00Z" }],
        },
        {
          id: "VOLC_1",
          title: "Volcano Eruption",
          categories: [{ id: "volcanoes", title: "Volcanoes" }],
          geometry: [
            {
              type: "MultiPolygon",
              coordinates: [[[[14, 37], [16, 37], [16, 39], [14, 39], [14, 37]]]],
              date: "2026-12-07T12:00:00Z",
            },
          ],
        },
        {
          id: "STORM_1",
          title: "Major Hurricane",
          categories: [{ id: "severeStorms", title: "Severe Storms" }],
          geometry: [
            {
              type: "Point",
              coordinates: [-70, 22],
              magnitudeValue: 105,
              magnitudeUnit: "kts",
              date: "2026-12-08T01:00:00Z",
            },
          ],
        },
      ],
    };

    const capped = normalizeEonetEvents(raw, 2);
    expect(capped.truncated).toBe(true);
    expect(capped.features.map((f) => f.properties.id)).toEqual(["eonet:STORM_1", "eonet:VOLC_1"]);
    const volcCoords = capped.features[1].geometry.coordinates;
    expect(volcCoords[0]).toBeCloseTo(14.8, 1);
    expect(volcCoords[1]).toBeCloseTo(37.8, 1);
  });

  it("normalizes real NOAA SWPC scales and Kp forecast fixtures", () => {
    const scales = JSON.parse(readFileSync(fixturePath("swpc_noaa_scales.json"), "utf8"));
    const kp = JSON.parse(readFileSync(fixturePath("swpc_kp_forecast.json"), "utf8"));
    const res = normalizeSpaceWeather(scales, kp, "2026-12-08T04:15:00Z");

    expect(res.source).toBe("NOAA SWPC");
    expect(res.currentKp).not.toBeNull();
    expect(typeof res.currentKp?.value).toBe("number");
    expect(res.scales.g.scale).toBe(0);
    expect(res.forecast.kpNext.length).toBeGreaterThan(0);
    expect(res.forecast.days.length).toBe(3);
  });

  it("parses real NOAA tsunami Atom feeds and treats empty feeds as healthy", () => {
    const paaqXml = readFileSync(fixturePath("tsunami_paaq_atom.xml"), "utf8");
    const phebXml = readFileSync(fixturePath("tsunami_pheb_atom.xml"), "utf8");

    const paaq = parseTsunamiAtom(paaqXml, "NTWC");
    const pheb = parseTsunamiAtom(phebXml, "PTWC");
    expect(paaq.length).toBe(1);
    expect(paaq[0].type).toBe("Information");
    expect(paaq[0].lat).toBeCloseTo(59.1, 2);
    expect(paaq[0].lon).toBeCloseTo(-136.1, 2);
    expect(pheb.length).toBe(1);

    const merged = mergeTsunamiMessages([paaq, pheb], "2026-12-08T04:15:00Z");
    expect(merged.messages.length).toBe(2);

    const empty = mergeTsunamiMessages([parseTsunamiAtom("<feed></feed>", "NTWC")]);
    expect(empty.messages).toEqual([]);
  });

  it("rounds coordinates to 0.1 deg and normalizes Open-Meteo point forecast fixture", () => {
    expect(roundCoord(35.6762)).toBe(35.7);
    expect(roundCoord(-139.74)).toBe(-139.7);

    const urlImperial = buildOpenMeteoUrl(35.6762, 139.74, "imperial");
    expect(urlImperial).toContain("latitude=35.7");
    expect(urlImperial).toContain("longitude=139.7");
    expect(urlImperial).toContain("temperature_unit=fahrenheit");

    const raw = JSON.parse(readFileSync(fixturePath("open_meteo_point_forecast.json"), "utf8"));
    const normalized = normalizePointWeather(raw, 35.7, 139.7, "metric");
    expect(normalized.current.temperature).toBe(19.7);
    expect(normalized.daily.length).toBe(3);
    expect(normalized.attribution).toContain("CC BY 4.0");
  });

  it("skips KV writes when space_weather and tsunami data have not changed", async () => {
    const store = new Map<string, string>();
    let putCount = 0;
    const kv = {
      get: async (k: string) => store.get(k) ?? null,
      put: async (k: string, v: string) => {
        putCount++;
        store.set(k, v);
      },
    } as unknown as KVNamespace;
    const env: Env = { ATLAS_KV: kv };

    const scales = readFileSync(fixturePath("swpc_noaa_scales.json"), "utf8");
    const kp = readFileSync(fixturePath("swpc_kp_forecast.json"), "utf8");
    const paaq = readFileSync(fixturePath("tsunami_paaq_atom.xml"), "utf8");
    const pheb = readFileSync(fixturePath("tsunami_pheb_atom.xml"), "utf8");

    const mockFetch: typeof fetch = async (input) => {
      const url = String(input);
      if (url.includes("noaa-scales")) return new Response(scales, { status: 200 });
      if (url.includes("k-index-forecast")) return new Response(kp, { status: 200 });
      if (url.includes("PAAQAtom")) return new Response(paaq, { status: 200 });
      if (url.includes("PHEBAtom")) return new Response(pheb, { status: 200 });
      return new Response("not found", { status: 404 });
    };

    await pollSpaceWeatherToKv(env, mockFetch, new Date("2026-12-08T04:20:00Z"));
    await pollTsunamiToKv(env, mockFetch, new Date("2026-12-08T04:15:00Z"));
    expect(putCount).toBe(2);

    await pollSpaceWeatherToKv(env, mockFetch, new Date("2026-12-08T04:50:00Z"));
    await pollTsunamiToKv(env, mockFetch, new Date("2026-12-08T04:30:00Z"));
    expect(putCount).toBe(2);
  });
});
