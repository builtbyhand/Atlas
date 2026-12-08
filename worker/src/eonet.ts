import {
  type AtlasFeature,
  type AtlasFeatureCollection,
  MAX_FEATURES_PER_RESPONSE,
} from "./earthquakes";

export const EONET_EVENTS_URL =
  "https://eonet.gsfc.nasa.gov/api/v3/events?status=open&limit=200&category=" +
  "drought,dustHaze,earthquakes,floods,landslides,manmade,seaLakeIce,severeStorms,snow,tempExtremes,volcanoes,waterColor";
export const EONET_CAP = 100;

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

export function normalizeEonetEvents(raw: unknown, cap: number = EONET_CAP): AtlasFeatureCollection {
  const data = raw as EonetRawResponse;
  const events = Array.isArray(data?.events) ? (data.events as EonetRawEvent[]) : [];
  const features: AtlasFeature[] = [];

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
    const latestGeom = geometries.length > 0 ? geometries[geometries.length - 1] : null;
    if (!latestGeom) continue;

    const point = extractPointCoordinates(latestGeom);
    if (!point) continue;

    const magnitudeValue =
      typeof latestGeom.magnitudeValue === "number" && Number.isFinite(latestGeom.magnitudeValue)
        ? latestGeom.magnitudeValue
        : null;
    const magnitudeUnit =
      typeof latestGeom.magnitudeUnit === "string" ? latestGeom.magnitudeUnit : null;
    const dateIso =
      typeof latestGeom.date === "string" && latestGeom.date.trim().length > 0
        ? latestGeom.date
        : new Date().toISOString();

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
