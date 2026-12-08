export type LayerId =
  | "earthquakes"
  | "wildfires"
  | "disasters"
  | "weather_alerts"
  | "conflict"
  | "outages"
  | "eonet";

export interface AtlasFeatureProperties {
  id: string;
  layer: LayerId;
  title: string;
  severity: 0 | 1 | 2 | 3 | 4;
  time: string;
  source: string;
  url: string | null;
  meta: Record<string, string | number | boolean | null>;
}

export interface AtlasFeature {
  type: "Feature";
  geometry: {
    type: "Point";
    coordinates: [number, number] | [number, number, number];
  };
  properties: AtlasFeatureProperties;
}

export interface AtlasFeatureCollection {
  type: "FeatureCollection";
  maxFeatures: 5000;
  truncated: boolean;
  features: AtlasFeature[];
}

interface UsgsRawFeature {
  id?: unknown;
  geometry?: {
    type?: unknown;
    coordinates?: unknown;
  };
  properties?: {
    mag?: unknown;
    place?: unknown;
    time?: unknown;
    url?: unknown;
    title?: unknown;
    tsunami?: unknown;
    alert?: unknown;
    status?: unknown;
  };
}

interface UsgsRawCollection {
  features?: unknown;
}

export const MAX_FEATURES_PER_RESPONSE = 5000;

export function mapMagnitudeToSeverity(mag: number | null): 0 | 1 | 2 | 3 | 4 {
  if (mag === null || !Number.isFinite(mag) || mag < 2.5) return 0;
  if (mag < 4.5) return 1;
  if (mag < 5.5) return 2;
  if (mag < 6.5) return 3;
  return 4;
}

export function normalizeUsgsEarthquakes(raw: unknown): AtlasFeatureCollection {
  const collection = raw as UsgsRawCollection | null;
  const rawFeatures = Array.isArray(collection?.features)
    ? (collection.features as UsgsRawFeature[])
    : [];

  const features: AtlasFeature[] = [];
  for (const item of rawFeatures) {
    if (features.length >= MAX_FEATURES_PER_RESPONSE) break;
    if (item?.geometry?.type !== "Point" || !Array.isArray(item.geometry.coordinates)) continue;
    const coords = item.geometry.coordinates;
    if (coords.length < 2) continue;
    const lon = Number(coords[0]);
    const lat = Number(coords[1]);
    if (!Number.isFinite(lon) || !Number.isFinite(lat)) continue;

    const props = item.properties ?? {};
    const rawId = typeof item.id === "string" && item.id.length > 0 ? item.id : `${lon}_${lat}_${props.time ?? 0}`;
    const mag = typeof props.mag === "number" && Number.isFinite(props.mag) ? props.mag : null;
    const depthKm = coords.length >= 3 && Number.isFinite(Number(coords[2])) ? Number(coords[2]) : null;
    const timeMs = typeof props.time === "number" && Number.isFinite(props.time) ? props.time : 0;
    const timeIso = new Date(timeMs).toISOString();
    const title =
      typeof props.title === "string" && props.title.trim().length > 0
        ? props.title.trim()
        : `Earthquake${mag !== null ? ` M${mag.toFixed(1)}` : ""}`;

    features.push({
      type: "Feature",
      geometry: {
        type: "Point",
        coordinates: depthKm !== null ? [lon, lat, depthKm] : [lon, lat],
      },
      properties: {
        id: `usgs:${rawId}`,
        layer: "earthquakes",
        title,
        severity: mapMagnitudeToSeverity(mag),
        time: timeIso,
        source: "USGS",
        url: typeof props.url === "string" ? props.url : null,
        meta: {
          mag,
          depthKm,
          place: typeof props.place === "string" ? props.place : null,
          tsunami: typeof props.tsunami === "number" ? props.tsunami === 1 : false,
          alert: typeof props.alert === "string" ? props.alert : null,
        },
      },
    });
  }

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: rawFeatures.length > MAX_FEATURES_PER_RESPONSE,
    features,
  };
}
