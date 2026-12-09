import {
  type AtlasFeature,
  type AtlasFeatureCollection,
  MAX_FEATURES_PER_RESPONSE,
} from "./earthquakes";

export const EONET_DAYS_PARAM = 365;
export const EONET_EVENTS_URL =
  `https://eonet.gsfc.nasa.gov/api/v3/events?status=open&limit=200&days=${EONET_DAYS_PARAM}&category=` +
  "drought,dustHaze,earthquakes,floods,landslides,manmade,seaLakeIce,severeStorms,snow,tempExtremes,volcanoes,waterColor";
export const EONET_CAP = 100;

const MS_PER_DAY = 86_400_000;

/**
 * Per-category maximum age (in days) for the latest geometry reading:
 * - 30d: fast-moving meteorological/surface hazards (severeStorms, dustHaze, floods, landslides, tempExtremes, snow, earthquakes)
 * - 90d: seasonal/medium-cadence events (seaLakeIce, waterColor, manmade, fallback)
 * - 180d: multi-month drought tracking
 * - 365d: persistent volcanic unrest/eruptions (drops multi-year stale entries like 2022 Stromboli)
 */
export function getEonetCategoryCutoffDays(categoryId: string): number {
  switch (categoryId) {
    case "severeStorms":
    case "dustHaze":
    case "floods":
    case "landslides":
    case "tempExtremes":
    case "snow":
    case "earthquakes":
      return 30;
    case "drought":
      return 180;
    case "volcanoes":
      return 365;
    case "seaLakeIce":
    case "waterColor":
    case "manmade":
    default:
      return 90;
  }
}

interface EonetCategory {
  id?: unknown;
  title?: unknown;
}

interface EonetSource {
  id?: unknown;
  url?: unknown;
}

interface EonetGeometry {
  magnitudeValue?: unknown;
  magnitudeUnit?: unknown;
  date?: unknown;
  type?: unknown;
  coordinates?: unknown;
}

interface EonetRawEvent {
  id?: unknown;
  title?: unknown;
  link?: unknown;
  categories?: unknown;
  sources?: unknown;
  geometry?: unknown;
}

interface EonetRawResponse {
  events?: unknown;
}

/**
 * Maps an EONET category ID and optional magnitude to Atlas severity (0..4).
 * - volcanoes / severeStorms: 2 baseline; >= 64 kts -> 3; >= 96 kts -> 4
 * - floods / landslides / tempExtremes: 2
 * - drought / dustHaze / snow / earthquakes / manmade: 1
 * - seaLakeIce / waterColor / other: 0
 */
export function mapEonetSeverity(
  categoryId: string,
  magnitudeValue: number | null,
  magnitudeUnit: string | null,
): 0 | 1 | 2 | 3 | 4 {
  const unit = magnitudeUnit?.toLowerCase() ?? "";
  if (categoryId === "severeStorms" || categoryId === "volcanoes") {
    if (magnitudeValue !== null && (unit === "kts" || unit === "kt")) {
      if (magnitudeValue >= 96) return 4;
      if (magnitudeValue >= 64) return 3;
    }
    return 2;
  }
  if (categoryId === "floods" || categoryId === "landslides" || categoryId === "tempExtremes") {
    return 2;
  }
  if (
    categoryId === "drought" ||
    categoryId === "dustHaze" ||
    categoryId === "snow" ||
    categoryId === "earthquakes" ||
    categoryId === "manmade"
  ) {
    return 1;
  }
  return 0;
}

function extractPolygonCentroid(rings: unknown[]): [number, number] | null {
  const outer = Array.isArray(rings[0]) ? (rings[0] as unknown[]) : [];
  let sumLon = 0;
  let sumLat = 0;
  let count = 0;
  for (const pt of outer) {
    if (Array.isArray(pt) && pt.length >= 2) {
      const lon = Number(pt[0]);
      const lat = Number(pt[1]);
      if (Number.isFinite(lon) && Number.isFinite(lat)) {
        sumLon += lon;
        sumLat += lat;
        count++;
      }
    }
  }
  return count > 0 ? [sumLon / count, sumLat / count] : null;
}

function extractPointCoordinates(geom: EonetGeometry): [number, number] | null {
  const coords = geom.coordinates;
  if (!Array.isArray(coords)) return null;
  if (geom.type === "Point" && coords.length >= 2) {
    const lon = Number(coords[0]);
    const lat = Number(coords[1]);
    if (Number.isFinite(lon) && Number.isFinite(lat) && lon >= -180 && lon <= 180 && lat >= -90 && lat <= 90) {
      return [lon, lat];
    }
  }
  if (geom.type === "Polygon") {
    return extractPolygonCentroid(coords);
  }
  if (geom.type === "MultiPolygon" && Array.isArray(coords[0])) {
    return extractPolygonCentroid(coords[0] as unknown[]);
  }
  return null;
}

export function normalizeEonetEvents(
  raw: unknown,
  cap: number = EONET_CAP,
  now: Date = new Date(),
): AtlasFeatureCollection {
  const data = raw as EonetRawResponse;
  const events = Array.isArray(data?.events) ? (data.events as EonetRawEvent[]) : [];
  const features: AtlasFeature[] = [];
  const nowMs = now.getTime();

  for (const ev of events) {
    const id = typeof ev.id === "string" ? ev.id.trim() : "";
    const title = typeof ev.title === "string" ? ev.title.trim() : "";
    if (!id || !title) continue;

    const categories = Array.isArray(ev.categories) ? (ev.categories as EonetCategory[]) : [];
    const hasWildfire = categories.some(
      (c) => typeof c.id === "string" && c.id.toLowerCase() === "wildfires",
    );
    // Exclude wildfires to avoid duplicating NASA FIRMS active fire detections.
    if (hasWildfire) continue;

    const primaryCategory = categories[0];
    const categoryId = typeof primaryCategory?.id === "string" ? primaryCategory.id : "other";
    const categoryTitle = typeof primaryCategory?.title === "string" ? primaryCategory.title : categoryId;

    const geometries = Array.isArray(ev.geometry) ? (ev.geometry as EonetGeometry[]) : [];
    const datedGeoms = geometries
      .map((geom) => {
        const point = extractPointCoordinates(geom);
        const dateStr = typeof geom.date === "string" ? geom.date.trim() : "";
        const timeMs = dateStr.length > 0 ? Date.parse(dateStr) : Number.NaN;
        if (!point || !Number.isFinite(timeMs)) return null;
        return { geom, point, dateStr, timeMs };
      })
      .filter((entry): entry is NonNullable<typeof entry> => entry !== null)
      .sort((a, b) => b.timeMs - a.timeMs);

    const latest = datedGeoms[0];
    if (!latest) continue;

    const cutoffDays = getEonetCategoryCutoffDays(categoryId);
    if (nowMs - latest.timeMs > cutoffDays * MS_PER_DAY) continue;

    const { geom: latestGeom, point, timeMs } = latest;
    const magnitudeValue =
      typeof latestGeom.magnitudeValue === "number" && Number.isFinite(latestGeom.magnitudeValue)
        ? latestGeom.magnitudeValue
        : null;
    const magnitudeUnit =
      typeof latestGeom.magnitudeUnit === "string" ? latestGeom.magnitudeUnit : null;
    const dateIso = new Date(timeMs).toISOString();

    const sources = Array.isArray(ev.sources) ? (ev.sources as EonetSource[]) : [];
    const sourceUrl = typeof sources[0]?.url === "string" ? sources[0].url : null;
    const linkUrl = typeof ev.link === "string" ? ev.link : null;

    features.push({
      type: "Feature",
      geometry: {
        type: "Point",
        coordinates: point,
      },
      properties: {
        id: `eonet:${id}`,
        layer: "eonet",
        title,
        severity: mapEonetSeverity(categoryId, magnitudeValue, magnitudeUnit),
        time: dateIso,
        source: "NASA EONET",
        url: sourceUrl ?? linkUrl,
        meta: {
          categoryId,
          categoryTitle,
          magnitudeValue,
          magnitudeUnit,
        },
      },
    });
  }

  features.sort((a, b) => {
    if (b.properties.severity !== a.properties.severity) {
      return b.properties.severity - a.properties.severity;
    }
    return Date.parse(b.properties.time) - Date.parse(a.properties.time);
  });

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: features.length > cap,
    features: features.slice(0, cap),
  };
}
