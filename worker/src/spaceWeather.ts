export const SWPC_SCALES_URL = "https://services.swpc.noaa.gov/products/noaa-scales.json";
export const SWPC_KP_FORECAST_URL =
  "https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json";

export interface SpaceWeatherScaleEntry {
  scale: number;
  text: string;
}

export interface SpaceWeatherKpForecastItem {
  timeTag: string;
  kp: number;
}

export interface SpaceWeatherDayForecast {
  date: string;
  gScale: number;
  gText: string;
  rMinorProb: number | null;
  rMajorProb: number | null;
  sProb: number | null;
}

export interface SpaceWeatherResponse {
  updatedAt: string;
  sourceTime: string | null;
  source: string;
  currentKp: {
    value: number;
    timeTag: string;
    status: string;
  } | null;
  scales: {
    g: SpaceWeatherScaleEntry;
    s: SpaceWeatherScaleEntry;
    r: SpaceWeatherScaleEntry;
  };
  forecast: {
    kpNext: SpaceWeatherKpForecastItem[];
    days: SpaceWeatherDayForecast[];
  };
}

export interface StoredSpaceWeatherRecord {
  etag: string;
  updatedAt: string;
  ttlSeconds: number;
  data: SpaceWeatherResponse;
}

interface RawScaleBlock {
  Scale?: unknown;
  Text?: unknown;
  MinorProb?: unknown;
  MajorProb?: unknown;
  Prob?: unknown;
}

interface RawNoaaScaleDay {
  DateStamp?: unknown;
  TimeStamp?: unknown;
  R?: RawScaleBlock;
  S?: RawScaleBlock;
  G?: RawScaleBlock;
}

interface RawKpForecastRow {
  time_tag?: unknown;
  kp?: unknown;
  observed?: unknown;
}

function parseIntOrNull(raw: unknown): number | null {
  if (raw === null || raw === undefined) return null;
  const n = Number(raw);
  return Number.isFinite(n) ? Math.round(n) : null;
}

function parseScaleEntry(block: RawScaleBlock | undefined): SpaceWeatherScaleEntry {
  const scale = parseIntOrNull(block?.Scale) ?? 0;
  const text = typeof block?.Text === "string" && block.Text.trim() ? block.Text.trim() : "none";
  return { scale, text };
}

function parseSwpcUtcMs(timeTag: string): number {
  const iso = timeTag.endsWith("Z") ? timeTag : `${timeTag}Z`;
  return Date.parse(iso);
}

export function normalizeSpaceWeather(
  scalesRaw: unknown,
  kpForecastRaw: unknown,
  now: Date = new Date(),
): SpaceWeatherResponse {
  const nowIso = now.toISOString();
  const nowMs = now.getTime();
  const scalesObj = (scalesRaw && typeof scalesRaw === "object" ? scalesRaw : {}) as Record<
    string,
    RawNoaaScaleDay | undefined
  >;
  const currentDay = scalesObj["0"];
  const sourceTime =
    typeof currentDay?.DateStamp === "string" && typeof currentDay?.TimeStamp === "string"
      ? `${currentDay.DateStamp}T${currentDay.TimeStamp}Z`
      : null;

  const kpRows = Array.isArray(kpForecastRaw) ? (kpForecastRaw as RawKpForecastRow[]) : [];
  let currentKp: SpaceWeatherResponse["currentKp"] = null;
  let currentKpMs = Number.NEGATIVE_INFINITY;
  const kpNext: SpaceWeatherKpForecastItem[] = [];

  for (const row of kpRows) {
    const timeTag = typeof row.time_tag === "string" ? row.time_tag : "";
    const kp = typeof row.kp === "number" && Number.isFinite(row.kp) ? row.kp : Number(row.kp);
    const status = typeof row.observed === "string" ? row.observed : "";
    const rowMs = parseSwpcUtcMs(timeTag);
    if (!timeTag || !Number.isFinite(kp) || !Number.isFinite(rowMs)) continue;

    if ((status === "observed" || status === "estimated") && rowMs <= nowMs) {
      if (rowMs >= currentKpMs) {
        currentKpMs = rowMs;
        currentKp = { value: kp, timeTag, status };
      }
    } else if (rowMs > nowMs && kpNext.length < 4) {
      kpNext.push({ timeTag, kp });
    }
  }

  const days: SpaceWeatherDayForecast[] = [];
  for (const key of ["1", "2", "3"]) {
    const day = scalesObj[key];
    if (!day || typeof day.DateStamp !== "string") continue;
    days.push({
      date: day.DateStamp,
      gScale: parseIntOrNull(day.G?.Scale) ?? 0,
      gText: typeof day.G?.Text === "string" ? day.G.Text : "none",
      rMinorProb: parseIntOrNull(day.R?.MinorProb),
      rMajorProb: parseIntOrNull(day.R?.MajorProb),
      sProb: parseIntOrNull(day.S?.Prob),
    });
  }

  return {
    updatedAt: nowIso,
    sourceTime,
    source: "NOAA SWPC",
    currentKp,
    scales: {
      g: parseScaleEntry(currentDay?.G),
      s: parseScaleEntry(currentDay?.S),
      r: parseScaleEntry(currentDay?.R),
    },
    forecast: {
      kpNext,
      days,
    },
  };
}
