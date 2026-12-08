import { describe, expect, it } from "vitest";
import { buildAdsbLolUrl, buildAirplanesLiveUrl, type FlightSpikeReport } from "../src/flightsSpike";
import worker, { type Env } from "../src/index";

describe("M6a flights spike endpoint", () => {
  it("builds adsb.lol and airplanes.live radius URLs", () => {
    expect(buildAdsbLolUrl(51.5, -0.1, 100)).toBe(
      "https://api.adsb.lol/v2/lat/51.5000/lon/-0.1000/dist/100",
    );
    expect(buildAirplanesLiveUrl(51.5, -0.1, 100)).toBe(
      "https://api.airplanes.live/v2/point/51.5000/-0.1000/100",
    );
  });

  it("protects GET /v1/flights/spike with secret header, caches 30s, and reports both providers", async () => {
    const originalFetch = globalThis.fetch;
    globalThis.fetch = (async (input: RequestInfo | URL, init?: RequestInit) => {
      expect(init?.signal).toBeDefined();
      const url = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      if (url.includes("api.adsb.lol")) {
        return new Response(JSON.stringify({ ac: [{ hex: "abc123" }, { hex: "def456" }] }), {
          status: 200,
          headers: { "x-ratelimit-remaining": "90" },
        });
      }
      if (url.includes("api.airplanes.live")) {
        return new Response(JSON.stringify({ error: "Please visit https://airplanes.live/api-plans" }), {
          status: 403,
        });
      }
      return new Response("Not found", { status: 404 });
    }) as typeof fetch;

    try {
      const env: Env = { FLIGHTS_SPIKE_SECRET: "test-spike-secret" };
      const unauthRes = await worker.fetch(
        new Request("https://atlas.example/v1/flights/spike?lat=51.5&lon=-0.1&distNm=100"),
        env,
      );
      expect(unauthRes.status).toBe(401);

      const res = await worker.fetch(
        new Request("https://atlas.example/v1/flights/spike?lat=51.5&lon=-0.1&distNm=100", {
          headers: { "x-atlas-spike-secret": "test-spike-secret" },
        }),
        env,
      );
      expect(res.status).toBe(200);
      expect(res.headers.get("cache-control")).toBe("public, max-age=30");
      const report = (await res.json()) as FlightSpikeReport;
      expect(report.providers).toHaveLength(2);

      const adsb = report.providers.find((p) => p.provider === "adsb.lol");
      const al = report.providers.find((p) => p.provider === "airplanes.live");
      expect(adsb?.status).toBe(200);
      expect(adsb?.count).toBe(2);
      expect(adsb?.rateLimitHeaders["x-ratelimit-remaining"]).toBe("90");
      expect(al?.status).toBe(403);
      expect(al?.ok).toBe(false);
    } finally {
      globalThis.fetch = originalFetch;
    }
  });
});
