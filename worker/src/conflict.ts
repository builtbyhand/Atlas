import {
  type AtlasFeature,
  type AtlasFeatureCollection,
  MAX_FEATURES_PER_RESPONSE,
} from "./earthquakes";

export const UCDP_CANDIDATE_VERSION = "26.0.10";
export const UCDP_CANDIDATE_BASE_URL = `https://ucdpapi.pcr.uu.se/api/gedevents/${UCDP_CANDIDATE_VERSION}`;
export const UCDP_CAP = 100;

export interface UcdpEventRecord {
  id?: number | string;
  latitude?: number;
  longitude?: number;
  date_start?: string;
  date_end?: string;
  country?: string;
  side_a?: string;
  side_b?: string;
  best?: number;
  type_of_violence?: number;
  source_headline?: string;
}

export interface UcdpApiResponse {
  TotalPages?: number;
  Result?: UcdpEventRecord[];
}

export function buildUcdpCandidateUrl(startDate?: string, page?: number): string {
  const params = new URLSearchParams({ pagesize: String(UCDP_CAP) });
  if (startDate) {
    params.set("StartDate", startDate);
  }
  if (typeof page === "number" && page >= 0) {
    params.set("page", String(page));
  }
  return `${UCDP_CANDIDATE_BASE_URL}?${params.toString()}`;
}

/**
 * Maps UCDP best fatality estimate to Atlas severity (1..4):
 * - 0 or unknown -> 1
 * - 1..9 -> 2
 * - 10..49 -> 3
 * - 50+ -> 4
 */
export function mapFatalitiesToSeverity(best: number | undefined): 0 | 1 | 2 | 3 | 4 {
  if (typeof best !== "number" || !Number.isFinite(best) || best <= 0) return 1;
  if (best >= 50) return 4;
  if (best >= 10) return 3;
  return 2;
}

export function formatUcdpViolenceType(typeOfViolence: number | undefined): string {
  switch (typeOfViolence) {
    case 1:
      return "Armed conflict event";
    case 2:
      return "Non-state conflict";
    case 3:
      return "One-sided violence";
    default:
      return "Conflict event";
  }
}

export function formatUcdpTitle(
  typeOfViolence: number | undefined,
  country: string | undefined,
  best: number | undefined,
): string {
  const violence = formatUcdpViolenceType(typeOfViolence);
  const place = country?.trim() || "Unknown";
  if (typeof best === "number" && Number.isFinite(best) && best >= 0) {
    const unit = best === 1 ? "death" : "deaths";
    return `${violence}, ${place}: ${best} ${unit}`;
  }
  return `${violence}, ${place}`;
}

export function normalizeUcdpEvents(
  payload: unknown,
  cap: number = UCDP_CAP,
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
    const lat = Number(rec.latitude);
    const lon = Number(rec.longitude);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;

    const rawId = rec.id !== undefined ? String(rec.id) : `${lat.toFixed(3)}_${lon.toFixed(3)}`;
    const rawDate = rec.date_end || rec.date_start;
    const parsedTime = rawDate ? Date.parse(rawDate) : Number.NaN;
    const timeIso = Number.isFinite(parsedTime)
      ? new Date(parsedTime).toISOString()
      : new Date().toISOString();
    const violenceType = formatUcdpViolenceType(rec.type_of_violence);
    const title = formatUcdpTitle(rec.type_of_violence, rec.country, rec.best);
    const sourceHeadline = rec.source_headline?.trim() || null;

    features.push({
      type: "Feature",
      geometry: { type: "Point", coordinates: [lon, lat] },
      properties: {
        id: `ucdp:${rawId}`,
        layer: "conflict",
        title,
        severity: mapFatalitiesToSeverity(rec.best),
        time: timeIso,
        source: "UCDP",
        url: "https://ucdp.uu.se/",
        meta: {
          country: rec.country ?? null,
          violenceType,
          fatalitiesBest: typeof rec.best === "number" && Number.isFinite(rec.best) ? rec.best : null,
          sourceHeadline,
          datasetVersion: UCDP_CANDIDATE_VERSION,
        },
      },
    });
  }

  features.sort((a, b) => Date.parse(b.properties.time) - Date.parse(a.properties.time));

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: features.length > cap,
    features: features.slice(0, cap),
  };
}
