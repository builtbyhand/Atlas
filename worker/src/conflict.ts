import {
  type AtlasFeature,
  type AtlasFeatureCollection,
  MAX_FEATURES_PER_RESPONSE,
} from "./earthquakes";

export const UCDP_LAST_KNOWN_VERSION = "26.0.10";
export const UCDP_CAP = 250;
export const UCDP_PAGE_SIZE = 100;
export const UCDP_MAX_PAGES_TO_FETCH = 25;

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
  TotalCount?: number;
  TotalPages?: number;
  Result?: UcdpEventRecord[];
}

/**
 * Generates UCDP GED Candidate monthly version candidates (`YY.0.M`) from `now`
 * stepping backwards 0, 1, 2 months, followed by `UCDP_LAST_KNOWN_VERSION`.
 */
export function buildCandidateVersionCandidates(now: Date = new Date()): string[] {
  const candidates: string[] = [];
  const baseYear = now.getUTCFullYear();
  const baseMonth = now.getUTCMonth() + 1; // 1..12

  for (let offset = 0; offset <= 2; offset++) {
    let month = baseMonth - offset;
    let year = baseYear;
    if (month <= 0) {
      month += 12;
      year -= 1;
    }
    const ver = `${String(year % 100).padStart(2, "0")}.0.${month}`;
    if (!candidates.includes(ver)) {
      candidates.push(ver);
    }
  }
  if (!candidates.includes(UCDP_LAST_KNOWN_VERSION)) {
    candidates.push(UCDP_LAST_KNOWN_VERSION);
  }
  return candidates;
}

export function buildUcdpCandidateUrl(
  version: string,
  startDate?: string,
  page?: number,
): string {
  const params = new URLSearchParams({ pagesize: String(UCDP_PAGE_SIZE) });
  if (startDate) {
    params.set("StartDate", startDate);
  }
  if (typeof page === "number" && page >= 0) {
    params.set("page", String(page));
  }
  return `https://ucdpapi.pcr.uu.se/api/gedevents/${version}?${params.toString()}`;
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

/**
 * Maps UCDP GED Candidate Codebook `type_of_violence` integer codes:
 * - 1 -> State-based conflict
 * - 2 -> Non-state conflict
 * - 3 -> One-sided violence
 */
export function formatUcdpViolenceType(typeOfViolence: number | undefined): string {
  switch (typeOfViolence) {
    case 1:
      return "State-based conflict";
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

export function mergeUcdpRecords(pages: UcdpEventRecord[][]): UcdpEventRecord[] {
  const seen = new Set<string>();
  const merged: UcdpEventRecord[] = [];
  for (const page of pages) {
    for (const rec of page) {
      const key = rec.id !== undefined ? String(rec.id) : `${rec.latitude}_${rec.longitude}_${rec.date_end}`;
      if (!seen.has(key)) {
        seen.add(key);
        merged.push(rec);
      }
    }
  }
  return merged;
}

export function normalizeUcdpEvents(
  payload: unknown,
  datasetVersion: string = UCDP_LAST_KNOWN_VERSION,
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
          datasetVersion,
        },
      },
    });
  }

  // Sort by fatalities descending, then recency descending, before capping.
  features.sort((a, b) => {
    const fatA = typeof a.properties.meta.fatalitiesBest === "number" ? a.properties.meta.fatalitiesBest : -1;
    const fatB = typeof b.properties.meta.fatalitiesBest === "number" ? b.properties.meta.fatalitiesBest : -1;
    if (fatB !== fatA) return fatB - fatA;
    return Date.parse(b.properties.time) - Date.parse(a.properties.time);
  });

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: features.length > cap,
    features: features.slice(0, cap),
  };
}
