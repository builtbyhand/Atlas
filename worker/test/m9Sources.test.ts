import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import {
  buildCandidateVersionCandidates,
  buildUcdpCandidateUrl,
  formatUcdpTitle,
  formatUcdpViolenceType,
  mapFatalitiesToSeverity,
  mergeUcdpRecords,
  normalizeUcdpEvents,
} from "../src/conflict";
import {
  EONET_CAP,
  EONET_EVENTS_URL,
  getEonetCategoryCutoffDays,
  mapEonetSeverity,
  normalizeEonetEvents,
} from "../src/eonet";
import { pollSpaceWeatherToKv, pollTsunamiToKv, type Env } from "../src/index";
import { normalizeSpaceWeather } from "../src/spaceWeather";
import { classifyTsunamiLevel, mergeTsunamiMessages, parseTsunamiAtom } from "../src/tsunami";
import { buildOpenMeteoUrl, normalizePointWeather, roundCoord } from "../src/weatherPoint";

const currentDir = dirname(fileURLToPath(import.meta.url));
const fixturePath = (name: string) => resolve(currentDir, "../../fixtures", name);

describe("M9a worker sources", () => {
  it("normalizes real NASA EONET v3 fixture, excludes wildfires even when crowded, and maps severity", () => {
    expect(EONET_EVENTS_URL).toContain("category=");
    expect(EONET_EVENTS_URL).toContain("days=365");
    expect(EONET_EVENTS_URL).not.toContain("wildfires");

    const fixedNow = new Date("2026-12-09T00:00:00Z");
    const raw = JSON.parse(readFileSync(fixturePath("nasa_eonet_events.json"), "utf8"));
    const manyWildfires = Array.from({ length: 120 }, (_, i) => ({
      id: `EONET_WF_${i}`,
      title: `Wildfire ${i}`,
      categories: [{ id: "wildfires", title: "Wildfires" }],
      geometry: [{ type: "Point", coordinates: [-120, 38], date: "2026-12-08T00:00:00Z" }],
    }));

    const collection = normalizeEonetEvents(
      { events: [...manyWildfires, ...(raw.events as unknown[])] },
      100,
      fixedNow,
    );
    expect(collection.features.length).toBeGreaterThan(0);
    expect(collection.features.every((f) => f.properties.layer === "eonet")).toBe(true);
    expect(collection.features.some((f) => f.properties.id.startsWith("eonet:EONET_WF_"))).toBe(false);
    expect(mapEonetSeverity("severeStorms", 100, "kts")).toBe(4);
    expect(mapEonetSeverity("severeStorms", 70, "kts")).toBe(3);
    expect(mapEonetSeverity("volcanoes", null, null)).toBe(2);
    expect(mapEonetSeverity("seaLakeIce", null, null)).toBe(0);
  });

  it("drops stale EONET events by per-category cutoff and sorts geometries by date", () => {
    const fixedNow = new Date("2026-12-09T00:00:00Z");
    expect(getEonetCategoryCutoffDays("severeStorms")).toBe(30);
    expect(getEonetCategoryCutoffDays("seaLakeIce")).toBe(90);
    expect(getEonetCategoryCutoffDays("volcanoes")).toBe(365);

    const realFixture = JSON.parse(readFileSync(fixturePath("nasa_eonet_events.json"), "utf8"));
    const syntheticEvents = [
      {
        id: "STALE_STROMBOLI",
        title: "Stromboli",
        categories: [{ id: "volcanoes", title: "Volcanoes" }],
        geometry: [{ type: "Point", coordinates: [15.21, 38.79], date: "2022-08-07T00:00:00Z" }],
      },
      {
        id: "STALE_STORM_31D",
        title: "Old Storm",
        categories: [{ id: "severeStorms", title: "Severe Storms" }],
        geometry: [{ type: "Point", coordinates: [-70, 20], date: "2026-11-07T00:00:00Z" }],
      },
      {
        id: "UNSORTED_GEOM_STORM",
        title: "Unsorted Active Storm",
        categories: [{ id: "severeStorms", title: "Severe Storms" }],
        geometry: [
          { type: "Point", coordinates: [-65, 22], date: "2026-12-06T00:00:00Z", magnitudeValue: 50, magnitudeUnit: "kts" },
          { type: "Point", coordinates: [-67, 24], date: "2026-12-08T12:00:00Z", magnitudeValue: 75, magnitudeUnit: "kts" },
          { type: "Point", coordinates: [-64, 21], date: "2026-12-05T00:00:00Z", magnitudeValue: 40, magnitudeUnit: "kts" },
        ],
      },
      {
        id: "RECENT_VOLCANO_364D",
        title: "Active Volcano",
        categories: [{ id: "volcanoes", title: "Volcanoes" }],
        geometry: [{ type: "Point", coordinates: [-155.28, 19.42], date: "2025-12-10T00:00:00Z" }],
      },
    ];

    const res = normalizeEonetEvents(
      { events: [...(realFixture.events as unknown[]), ...syntheticEvents] },
      EONET_CAP,
      fixedNow,
    );
    const ids = res.features.map((f) => f.properties.id);
    expect(ids).not.toContain("eonet:STALE_STROMBOLI");
    expect(ids).not.toContain("eonet:STALE_STORM_31D");
    expect(ids).toContain("eonet:UNSORTED_GEOM_STORM");
    expect(ids).toContain("eonet:RECENT_VOLCANO_364D");

    const unsorted = res.features.find((f) => f.properties.id === "eonet:UNSORTED_GEOM_STORM");
    expect(unsorted?.properties.time).toBe("2026-12-08T12:00:00.000Z");
    expect(unsorted?.properties.severity).toBe(3);
    expect(unsorted?.geometry.coordinates).toEqual([-67, 24]);
  });

  it("sorts EONET by severity then recency before capping and supports MultiPolygon", () => {
    const fixedNow = new Date("2026-12-09T00:00:00Z");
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

    const capped = normalizeEonetEvents(raw, 2, fixedNow);
    expect(capped.truncated).toBe(true);
    expect(capped.features.map((f) => f.properties.id)).toEqual(["eonet:STORM_1", "eonet:VOLC_1"]);
    const volcCoords = capped.features[1].geometry.coordinates;
    expect(volcCoords[0]).toBeCloseTo(14.8, 1);
    expect(volcCoords[1]).toBeCloseTo(37.8, 1);
  });

  it("selects latest non-future Kp for currentKp and keeps future entries in forecast", () => {
    const scales = JSON.parse(readFileSync(fixturePath("swpc_noaa_scales.json"), "utf8"));
    const kp = JSON.parse(readFileSync(fixturePath("swpc_kp_forecast.json"), "utf8"));
    const fixedNow = new Date("2026-12-08T12:16:00Z");
    const res = normalizeSpaceWeather(scales, kp, fixedNow);

    expect(res.updatedAt).toBe("2026-12-08T12:16:00.000Z");
    expect(res.sourceTime).toBe("2026-12-08T04:12:00Z");
    expect(res.currentKp?.timeTag).toBe("2026-12-08T12:00:00");
    expect(res.currentKp?.value).toBe(2);
    expect(res.forecast.kpNext[0].timeTag).toBe("2026-12-08T15:00:00");
    expect(res.forecast.days.length).toBe(3);
  });

  it("excludes informational and stale tsunami bulletins, keeping only recent actionable alerts", () => {
    const paaqXml = readFileSync(fixturePath("tsunami_paaq_atom.xml"), "utf8");
    const phebXml = readFileSync(fixturePath("tsunami_pheb_atom.xml"), "utf8");

    const paaq = parseTsunamiAtom(paaqXml, "NTWC");
    const pheb = parseTsunamiAtom(phebXml, "PTWC");
    expect(paaq[0].level).toBe("information");
    expect(paaq[0].lat).toBeCloseTo(59.1, 2);

    const fixedNow = new Date("2026-12-08T12:16:00Z");
    const normalState = mergeTsunamiMessages([paaq, pheb], fixedNow);
    expect(normalState.messages).toEqual([]);
    expect(normalState.informationalCount).toBe(2);

    const syntheticActionable = [
      {
        id: "warn-recent",
        type: "Tsunami Warning",
        level: classifyTsunamiLevel("Tsunami Warning"),
        region: "Aleutian Islands",
        time: "2026-12-08T10:00:00Z",
        center: "NTWC",
        lat: 52.0,
        lon: -175.0,
        url: null,
      },
      {
        id: "warn-stale",
        type: "Tsunami Watch",
        level: classifyTsunamiLevel("Tsunami Watch"),
        region: "Old Watch",
        time: "2026-12-05T00:00:00Z",
        center: "PTWC",
        lat: null,
        lon: null,
        url: null,
      },
      {
        id: "threat-recent",
        type: "Tsunami Threat Message",
        level: classifyTsunamiLevel("Tsunami Threat Message"),
        region: "Solomon Islands",
        time: "2026-12-08T11:00:00Z",
        center: "PTWC",
        lat: -9.5,
        lon: 160.2,
        url: null,
      },
    ];
    expect(classifyTsunamiLevel("Tsunami Threat Message")).toBe("threat");
    const activeState = mergeTsunamiMessages([paaq, syntheticActionable], fixedNow);
    expect(activeState.messages.map((m) => m.id)).toEqual(["threat-recent", "warn-recent"]);
    expect(activeState.informationalCount).toBe(1);
  });

  it("normalizes real UCDP GED Candidate fixture with version discovery, multi-page merge, and codebook violence labels", () => {
    const candidates = buildCandidateVersionCandidates(new Date("2026-12-09T00:00:00Z"));
    expect(candidates).toEqual(["26.0.12", "26.0.11", "26.0.10"]);
    expect(buildUcdpCandidateUrl("26.0.11", "2026-09-10", 2)).toContain("gedevents/26.0.11");

    expect(formatUcdpViolenceType(1)).toBe("State-based conflict");
    expect(formatUcdpViolenceType(2)).toBe("Non-state conflict");
    expect(formatUcdpViolenceType(3)).toBe("One-sided violence");
    expect(mapFatalitiesToSeverity(0)).toBe(1);
    expect(mapFatalitiesToSeverity(2)).toBe(2);
    expect(mapFatalitiesToSeverity(15)).toBe(3);
    expect(mapFatalitiesToSeverity(50)).toBe(4);
    expect(formatUcdpTitle(1, "Ukraine", 1)).toBe("State-based conflict, Ukraine: 1 death");

    const realPayload = JSON.parse(readFileSync(fixturePath("ucdp_candidate_sample.json"), "utf8"));
    const normalized = normalizeUcdpEvents(realPayload, "26.0.10", 10);
    expect(normalized.features.length).toBe(10);
    expect(normalized.truncated).toBe(true);
    expect(normalized.features[0].properties.meta.datasetVersion).toBe("26.0.10");
    // Sorted by fatalities descending, then recency descending.
    const firstFat = normalized.features[0].properties.meta.fatalitiesBest as number;
    const secondFat = normalized.features[1].properties.meta.fatalitiesBest as number;
    expect(firstFat).toBeGreaterThanOrEqual(secondFat);
    expect(typeof normalized.features[0].properties.meta.sourceHeadline).toBe("string");

    // Partial final page filled from previous page via mergeUcdpRecords
    const merged = mergeUcdpRecords([
      [{ id: 999, best: 5, date_end: "2026-10-30", latitude: 10, longitude: 20, country: "Sudan", type_of_violence: 2 }],
      realPayload.Result.slice(0, 5),
    ]);
    expect(merged.length).toBe(6);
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

  it("updates space_weather updatedAt on check and skips unchanged tsunami KV writes within 1h", async () => {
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

    await pollSpaceWeatherToKv(env, mockFetch, new Date("2026-12-08T12:20:00Z"));
    await pollTsunamiToKv(env, mockFetch, new Date("2026-12-08T12:15:00Z"));
    expect(putCount).toBe(2);

    await pollSpaceWeatherToKv(env, mockFetch, new Date("2026-12-08T12:50:00Z"));
    await pollTsunamiToKv(env, mockFetch, new Date("2026-12-08T12:30:00Z"));
    expect(putCount).toBe(3); // space_weather updatedAt refreshed; tsunami skipped within 1h
  });
});
