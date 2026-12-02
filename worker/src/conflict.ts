import {
  type AtlasFeature,
  type AtlasFeatureCollection,
  MAX_FEATURES_PER_RESPONSE,
} from "./earthquakes";

interface UcdpEventRecord {
  id?: number | string;
  latitude?: number;
  longitude?: number;
  date_start?: string;
  country?: string;
  side_a?: string;
  side_b?: string;
  best?: number;
  type_of_violence?: number;
  source_headline?: string;
}

interface UcdpApiResponse {
  Result?: UcdpEventRecord[];
}

export const UCDP_GED_URL = "https://ucdpapi.pcr.uu.se/api/gedevents/26.1?pagesize=100";

function mapFatalitiesToSeverity(best: number | undefined): 0 | 1 | 2 | 3 | 4 {
  if (typeof best !== "number" || !Number.isFinite(best) || best <= 0) return 1;
  if (best >= 50) return 4;
  if (best >= 10) return 3;
  return 2;
}

export function normalizeUcdpEvents(
  payload: unknown,
  isSample = false,
): AtlasFeatureCollection {
  const records = (payload as UcdpApiResponse | null)?.Result;
  if (!Array.isArray(records)) {
    return {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    };
  }

  const features: AtlasFeature[] = [];
  for (const rec of records) {
    if (features.length >= MAX_FEATURES_PER_RESPONSE) break;
    const lat = Number(rec.latitude);
    const lon = Number(rec.longitude);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;

    const rawId = rec.id !== undefined ? String(rec.id) : `${lat.toFixed(3)}_${lon.toFixed(3)}`;
    const parsedTime = rec.date_start ? Date.parse(rec.date_start) : Number.NaN;
    const timeIso = Number.isFinite(parsedTime)
      ? new Date(parsedTime).toISOString()
      : new Date().toISOString();
    const actors = [rec.side_a, rec.side_b].filter(Boolean).join(" vs. ");
    const title = rec.source_headline?.trim()
      || (actors ? `${rec.country ?? "Conflict"}: ${actors}` : rec.country ?? "Conflict event");

    features.push({
      type: "Feature",
      geometry: { type: "Point", coordinates: [lon, lat] },
      properties: {
        id: `ucdp:${rawId}`,
        layer: "conflict",
        title,
        severity: mapFatalitiesToSeverity(rec.best),
        time: timeIso,
        source: isSample ? "UCDP (Sample)" : "UCDP",
        url: "https://ucdp.uu.se/",
        meta: {
          country: rec.country ?? null,
          fatalitiesBest: rec.best ?? null,
          isSample,
        },
      },
    });
  }

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: records.length > MAX_FEATURES_PER_RESPONSE,
    features,
  };
}

export const UCDP_SAMPLE_FALLBACK: UcdpApiResponse = {
  Result: [
    {
      id: "sample-1",
      latitude: 48.57,
      longitude: 37.99,
      date_start: "2026-11-15",
      country: "Ukraine",
      side_a: "Government of Ukraine",
      side_b: "Russian Forces",
      best: 24,
      source_headline: "UCDP sample record pending UCDP_ACCESS_TOKEN",
    },
    {
      id: "sample-2",
      latitude: 15.55,
      longitude: 32.53,
      date_start: "2026-11-14",
      country: "Sudan",
      side_a: "SAF",
      side_b: "RSF",
      best: 18,
      source_headline: "UCDP sample record pending UCDP_ACCESS_TOKEN",
    },
  ],
};
