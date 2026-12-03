import {
  type AtlasFeature,
  type AtlasFeatureCollection,
  MAX_FEATURES_PER_RESPONSE,
} from "./earthquakes";

export const IODA_ALERTS_BASE_URL =
  "https://api.ioda.inetintel.cc.gatech.edu/v2/outages/alerts";

export const IODA_DEFAULT_WINDOW_SECONDS = 24 * 60 * 60;

export function buildIodaAlertsUrl(
  now: Date = new Date(),
  windowSeconds: number = IODA_DEFAULT_WINDOW_SECONDS,
  limit = 50,
): string {
  const until = Math.floor(now.getTime() / 1000);
  const from = until - windowSeconds;
  return `${IODA_ALERTS_BASE_URL}?from=${from}&until=${until}&limit=${limit}`;
}

const COUNTRY_CENTROIDS: Record<string, [number, number]> = {
  US: [-98.5, 39.8],
  GB: [-2.5, 54.0],
  DE: [10.4, 51.1],
  FR: [2.2, 46.2],
  UA: [31.2, 48.4],
  RU: [95.0, 61.5],
  CN: [104.1, 35.8],
  IN: [78.9, 20.6],
  JP: [138.2, 36.2],
  BR: [-51.9, -14.2],
  AU: [133.7, -25.2],
  ZA: [22.9, -30.5],
  NG: [8.6, 9.0],
  EG: [30.8, 26.8],
  IR: [53.7, 32.4],
  IQ: [43.7, 33.2],
  SD: [30.2, 12.8],
  MM: [95.9, 21.9],
  VE: [-66.5, 6.4],
  CA: [-106.3, 56.1],
};

interface IodaAlertRecord {
  datasource?: string;
  entity?: {
    code?: string;
    name?: string;
    type?: string;
    attrs?: {
      country?: string;
      country_code?: string;
      org?: string;
    };
  };
  time?: number;
  level?: string;
  value?: number;
  historyValue?: number;
}

interface IodaAlertsPayload {
  data?: IodaAlertRecord[];
}

function mapIodaLevelToSeverity(level: string | undefined): 0 | 1 | 2 | 3 | 4 {
  switch ((level ?? "").trim().toLowerCase()) {
    case "critical":
      return 4;
    case "warning":
      return 2;
    case "normal":
      return 0;
    default:
      return 1;
  }
}

function resolveOutageCoordinates(entity: IodaAlertRecord["entity"]): [number, number] | null {
  const countryCode = (entity?.attrs?.country ?? entity?.attrs?.country_code)?.trim().toUpperCase();
  if (countryCode && COUNTRY_CENTROIDS[countryCode]) {
    return COUNTRY_CENTROIDS[countryCode];
  }
  const code = entity?.code?.trim().toUpperCase() ?? "";
  const suffixMatch = /-([A-Z]{2})$/.exec(code);
  if (suffixMatch && COUNTRY_CENTROIDS[suffixMatch[1]]) {
    return COUNTRY_CENTROIDS[suffixMatch[1]];
  }
  if (COUNTRY_CENTROIDS[code]) {
    return COUNTRY_CENTROIDS[code];
  }
  return [0, 20];
}

export function normalizeIodaAlerts(payload: unknown): AtlasFeatureCollection {
  const records = (payload as IodaAlertsPayload | null)?.data;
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
    const severity = mapIodaLevelToSeverity(rec.level);
    if (severity === 0) continue;

    const coords = resolveOutageCoordinates(rec.entity);
    if (!coords) continue;

    const code = rec.entity?.code ?? "unknown";
    const name = rec.entity?.name ?? code;
    const datasource = rec.datasource ?? "ioda";
    const timeMs = typeof rec.time === "number" && Number.isFinite(rec.time)
      ? rec.time * 1000
      : Date.now();

    features.push({
      type: "Feature",
      geometry: { type: "Point", coordinates: coords },
      properties: {
        id: `ioda:${datasource}:${code}:${rec.time ?? 0}`,
        layer: "outages",
        title: `${name} (${rec.level ?? "alert"})`,
        severity,
        time: new Date(timeMs).toISOString(),
        source: "IODA",
        url: "https://ioda.inetintel.cc.gatech.edu/",
        meta: {
          datasource,
          entityType: rec.entity?.type ?? null,
          value: rec.value ?? null,
          historyValue: rec.historyValue ?? null,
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
