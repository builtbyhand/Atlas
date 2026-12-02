import { type AtlasFeature, type AtlasFeatureCollection, MAX_FEATURES_PER_RESPONSE } from "./earthquakes";

interface NwsRawFeature {
  id?: unknown;
  geometry?: {
    type?: unknown;
    coordinates?: unknown;
  } | null;
  properties?: {
    id?: unknown;
    event?: unknown;
    headline?: unknown;
    severity?: unknown;
    urgency?: unknown;
    certainty?: unknown;
    sent?: unknown;
    expires?: unknown;
    areaDesc?: unknown;
    "@id"?: unknown;
  };
}

export function mapNwsSeverity(severity: string | null): 0 | 1 | 2 | 3 | 4 {
  switch ((severity ?? "").trim().toLowerCase()) {
    case "extreme":
      return 4;
    case "severe":
      return 3;
    case "moderate":
      return 2;
    case "minor":
      return 1;
    default:
      return 0;
  }
}

function computeCentroid(geometry: NwsRawFeature["geometry"]): [number, number] | null {
  if (!geometry || !Array.isArray(geometry.coordinates)) return null;
  if (geometry.type === "Point" && geometry.coordinates.length >= 2) {
    const lon = Number(geometry.coordinates[0]);
    const lat = Number(geometry.coordinates[1]);
    return Number.isFinite(lon) && Number.isFinite(lat) ? [lon, lat] : null;
  }
  const ring: unknown[] =
    geometry.type === "Polygon"
      ? (Array.isArray(geometry.coordinates[0]) ? (geometry.coordinates[0] as unknown[]) : [])
      : geometry.type === "MultiPolygon"
        ? (Array.isArray((geometry.coordinates[0] as unknown[])?.[0])
            ? ((geometry.coordinates[0] as unknown[][])[0] as unknown[])
            : [])
        : [];
  if (ring.length === 0) return null;

  let sumLon = 0;
  let sumLat = 0;
  let count = 0;
  for (const pt of ring) {
    if (!Array.isArray(pt) || pt.length < 2) continue;
    const lon = Number(pt[0]);
    const lat = Number(pt[1]);
    if (Number.isFinite(lon) && Number.isFinite(lat)) {
      sumLon += lon;
      sumLat += lat;
      count++;
    }
  }
  return count > 0 ? [sumLon / count, sumLat / count] : null;
}

export function normalizeNwsAlerts(raw: unknown): AtlasFeatureCollection {
  const collection = raw as { features?: unknown } | null;
  const rawFeatures = Array.isArray(collection?.features)
    ? (collection.features as NwsRawFeature[])
    : [];

  const features: AtlasFeature[] = [];
  for (const item of rawFeatures) {
    const centroid = computeCentroid(item?.geometry);
    if (!centroid) continue;

    const props = item.properties ?? {};
    const rawId =
      typeof props.id === "string" && props.id.length > 0
        ? props.id
        : typeof item.id === "string"
          ? item.id
          : `${centroid[0].toFixed(3)}_${centroid[1].toFixed(3)}`;
    const event = typeof props.event === "string" ? props.event : "Weather Alert";
    const headline =
      typeof props.headline === "string" && props.headline.trim().length > 0
        ? props.headline.trim()
        : event;
    const sentRaw = typeof props.sent === "string" ? props.sent : "";
    const parsedSent = sentRaw ? Date.parse(sentRaw) : Number.NaN;
    const timeIso = Number.isFinite(parsedSent) ? new Date(parsedSent).toISOString() : new Date().toISOString();
    const severityStr = typeof props.severity === "string" ? props.severity : null;

    features.push({
      type: "Feature",
      geometry: { type: "Point", coordinates: centroid },
      properties: {
        id: `nws:${rawId}`,
        layer: "weather_alerts",
        title: headline,
        severity: mapNwsSeverity(severityStr),
        time: timeIso,
        source: "NWS",
        url: typeof props["@id"] === "string" ? props["@id"] : null,
        meta: {
          event,
          areaDesc: typeof props.areaDesc === "string" ? props.areaDesc : null,
          urgency: typeof props.urgency === "string" ? props.urgency : null,
          certainty: typeof props.certainty === "string" ? props.certainty : null,
        },
      },
    });
  }

  // Sort by severity descending before capping at 5,000.
  features.sort((a, b) => b.properties.severity - a.properties.severity);
  const truncated = features.length > MAX_FEATURES_PER_RESPONSE;

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated,
    features: features.slice(0, MAX_FEATURES_PER_RESPONSE),
  };
}
