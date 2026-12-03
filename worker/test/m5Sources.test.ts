import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { normalizeUcdpEvents } from "../src/conflict";
import { DEFAULT_FRED_SERIES, parseFrankfurterRange, parseFredCsv } from "../src/markets";
import { buildIodaAlertsUrl, normalizeIodaAlerts } from "../src/outages";
import worker, {
  type Env,
  type MarketsResponse,
  pollConflictToKv,
  pollMarketsToKv,
  pollOutagesToKv,
} from "../src/index";

const currentDir = dirname(fileURLToPath(import.meta.url));
const iodaFixture = JSON.parse(
  readFileSync(resolve(currentDir, "../../fixtures/ioda_alerts.json"), "utf8"),
);

function makeMockKv(initial: Record<string, string> = {}): KVNamespace {
  const store = new Map<string, string>(Object.entries(initial));
  return {
    get: async (key: string) => store.get(key) ?? null,
    put: async (key: string, value: string) => {
      store.set(key, value);
    },
  } as unknown as KVNamespace;
}

describe("M5 markets, conflict, and outages normalizers and endpoints", () => {
  it("parses Frankfurter FX range and FRED CSV series", () => {
    const fx = parseFrankfurterRange({
      base: "USD",
      rates: {
        "2026-12-01": { EUR: 0.91, GBP: 0.76 },
        "2026-12-02": { EUR: 0.92, GBP: 0.77 },
      },
    });
    expect(fx).toHaveLength(2);
    expect(fx[0].symbol).toBe("USD/EUR");
    expect(fx[0].category).toBe("fx");
    expect(fx[0].price).toBe(0.92);
    expect(fx[0].points).toEqual([0.91, 0.92]);

    const csv = "observation_date,SP500\n2026-11-28,.\n2026-12-01,7800.0\n2026-12-02,7878.0\n";
    const sp500 = parseFredCsv(csv, DEFAULT_FRED_SERIES[0]);
    expect(sp500).not.toBeNull();
    expect(sp500?.symbol).toBe("SP500");
    expect(sp500?.category).toBe("index");
    expect(sp500?.price).toBe(7878.0);
    expect(sp500?.changePercent).toBe(1);
    expect(sp500?.points).toEqual([7800.0, 7878.0]);
  });

  it("builds IODA alerts URL with 24h from/until Unix timestamps", () => {
    const now = new Date("2026-12-03T03:30:00.000Z");
    const url = new URL(buildIodaAlertsUrl(now));
    const until = Number(url.searchParams.get("until"));
    const from = Number(url.searchParams.get("from"));
    expect(until).toBe(Math.floor(now.getTime() / 1000));
    expect(until - from).toBe(86400);
    expect(url.searchParams.get("limit")).toBe("50");
  });

  it("normalizes IODA alerts fixture into outages GeoJSON layer", () => {
    const result = normalizeIodaAlerts(iodaFixture);
    expect(result.features.length).toBeGreaterThan(0);
    const first = result.features[0];
    expect(first.properties.id.startsWith("ioda:")).toBe(true);
    expect(first.properties.layer).toBe("outages");
    expect(first.properties.source).toBe("IODA");
    expect(first.properties.severity).toBe(4);
  });

  it("returns empty conflict layer when UCDP_ACCESS_TOKEN is unset and serves /v1/markets & /v1/layers/outages", async () => {
    const parsed = normalizeUcdpEvents({
      Result: [
        {
          id: 1,
          latitude: 48.57,
          longitude: 37.99,
          date_start: "2026-11-15",
          country: "Ukraine",
          side_a: "Government of Ukraine",
          side_b: "Russian Forces",
          best: 24,
        },
      ],
    });
    expect(parsed.features).toHaveLength(1);
    expect(parsed.features[0].properties.layer).toBe("conflict");
    expect(parsed.features[0].properties.source).toBe("UCDP");

    const kv = makeMockKv();
    const env: Env = { ATLAS_KV: kv };

    const fetchedUrls: string[] = [];
    const mockFetch: typeof fetch = async (input) => {
      const url = typeof input === "string"
        ? input
        : input instanceof URL
          ? input.toString()
          : input.url;
      fetchedUrls.push(url);
      if (url.includes("frankfurter.app")) {
        return new Response(
          JSON.stringify({
            base: "USD",
            rates: { "2026-12-01": { EUR: 0.91 }, "2026-12-02": { EUR: 0.92 } },
          }),
          { status: 200 },
        );
      }
      if (url.includes("fred.stlouisfed.org")) {
        return new Response("observation_date,VAL\n2026-12-01,100\n2026-12-02,105\n", {
          status: 200,
        });
      }
      if (url.includes("ioda.inetintel.cc.gatech.edu")) {
        return new Response(JSON.stringify(iodaFixture), { status: 200 });
      }
      return new Response("Not found", { status: 404 });
    };

    await pollMarketsToKv(env, mockFetch, new Date("2026-12-02T10:05:00.000Z"));
    await pollConflictToKv(env, mockFetch);
    await pollOutagesToKv(env, mockFetch, new Date("2026-12-03T03:30:00.000Z"));

    const iodaRequestUrl = fetchedUrls.find((u) => u.includes("ioda.inetintel.cc.gatech.edu"));
    expect(iodaRequestUrl).toBeDefined();
    expect(iodaRequestUrl).toContain("from=");
    expect(iodaRequestUrl).toContain("until=");

    const marketsRes = await worker.fetch(new Request("https://atlas.example/v1/markets"), env);
    expect(marketsRes.status).toBe(200);
    const marketsBody = (await marketsRes.json()) as MarketsResponse;
    expect(marketsBody.series.length).toBeGreaterThanOrEqual(7);

    const conflictRes = await worker.fetch(
      new Request("https://atlas.example/v1/layers/conflict"),
      env,
    );
    expect(conflictRes.status).toBe(200);
    const conflictBody = (await conflictRes.json()) as { features: unknown[] };
    expect(conflictBody.features).toHaveLength(0);

    const outagesRes = await worker.fetch(
      new Request("https://atlas.example/v1/layers/outages"),
      env,
    );
    expect(outagesRes.status).toBe(200);
    const outagesBody = (await outagesRes.json()) as { features: unknown[] };
    expect(outagesBody.features.length).toBeGreaterThan(0);
  });
});
