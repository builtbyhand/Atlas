export type MarketCategory = "index" | "fx" | "commodity" | "macro";

export interface MarketSeries {
  symbol: string;
  name: string;
  category: MarketCategory;
  price: number;
  changePercent: number;
  updatedAt: string;
  points: number[];
}

export interface MarketsResponse {
  updatedAt: string;
  series: MarketSeries[];
}

export interface StoredMarketsRecord {
  etag: string;
  updatedAt: string;
  count: number;
  ttlSeconds: number;
  data: MarketsResponse;
}

export interface FredSeriesConfig {
  id: string;
  symbol: string;
  name: string;
  category: MarketCategory;
}

export const DEFAULT_FRED_SERIES: FredSeriesConfig[] = [
  { id: "SP500", symbol: "SP500", name: "S&P 500 Index", category: "index" },
  { id: "VIXCLS", symbol: "VIX", name: "CBOE Volatility Index", category: "index" },
  { id: "DCOILWTICO", symbol: "WTI", name: "WTI Crude Oil (USD/bbl)", category: "commodity" },
  { id: "DCOILBRENTEU", symbol: "BRENT", name: "Brent Crude Oil (USD/bbl)", category: "commodity" },
  { id: "DGS10", symbol: "US10Y", name: "US 10Y Treasury Yield (%)", category: "macro" },
  { id: "DGS2", symbol: "US2Y", name: "US 2Y Treasury Yield (%)", category: "macro" },
];

const FX_NAMES: Record<string, string> = {
  EUR: "USD / Euro",
  GBP: "USD / British Pound",
  JPY: "USD / Japanese Yen",
  CHF: "USD / Swiss Franc",
  CNY: "USD / Chinese Yuan",
  INR: "USD / Indian Rupee",
};

export function parseFredCsv(
  csvText: string,
  config: FredSeriesConfig,
  nowIso = new Date().toISOString(),
  maxPoints = 30,
): MarketSeries | null {
  const lines = csvText.trim().split(/\r?\n/);
  if (lines.length < 2) return null;

  const points: number[] = [];
  let lastDate = "";
  for (let i = 1; i < lines.length; i++) {
    const parts = lines[i].split(",");
    if (parts.length < 2) continue;
    const rawVal = parts[1].trim();
    if (!rawVal || rawVal === ".") continue;
    const val = Number(rawVal);
    if (!Number.isFinite(val)) continue;
    points.push(val);
    lastDate = parts[0].trim();
  }

  if (points.length === 0) return null;
  const sliced = points.slice(-maxPoints);
  const price = sliced[sliced.length - 1];
  const prev = sliced.length >= 2 ? sliced[sliced.length - 2] : price;
  const changePercent = prev !== 0 ? ((price - prev) / prev) * 100 : 0;
  const updatedAt = lastDate ? `${lastDate}T00:00:00.000Z` : nowIso;

  return {
    symbol: config.symbol,
    name: config.name,
    category: config.category,
    price,
    changePercent: Number(changePercent.toFixed(2)),
    updatedAt,
    points: sliced,
  };
}

interface FrankfurterRangePayload {
  base?: string;
  rates?: Record<string, Record<string, number>>;
}

export function parseFrankfurterRange(
  payload: unknown,
  nowIso = new Date().toISOString(),
  maxPoints = 30,
): MarketSeries[] {
  if (!payload || typeof payload !== "object") return [];
  const ratesByDate = (payload as FrankfurterRangePayload).rates;
  if (!ratesByDate || typeof ratesByDate !== "object") return [];

  const dates = Object.keys(ratesByDate).sort();
  if (dates.length === 0) return [];
  const recentDates = dates.slice(-maxPoints);
  const lastDate = recentDates[recentDates.length - 1];
  const updatedAt = lastDate ? `${lastDate}T16:00:00.000Z` : nowIso;

  const result: MarketSeries[] = [];
  for (const [currency, label] of Object.entries(FX_NAMES)) {
    const points: number[] = [];
    for (const d of recentDates) {
      const val = ratesByDate[d]?.[currency];
      if (typeof val === "number" && Number.isFinite(val)) {
        points.push(val);
      }
    }
    if (points.length === 0) continue;
    const price = points[points.length - 1];
    const prev = points.length >= 2 ? points[points.length - 2] : price;
    const changePercent = prev !== 0 ? ((price - prev) / prev) * 100 : 0;

    result.push({
      symbol: `USD/${currency}`,
      name: label,
      category: "fx",
      price,
      changePercent: Number(changePercent.toFixed(2)),
      updatedAt,
      points,
    });
  }

  return result;
}
