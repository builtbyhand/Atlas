import { describe, expect, it } from "vitest";
import { buildAdsbLolUrl, buildOpenSkyUrl, type FlightSpikeReport } from "../src/flightsSpike";
import worker, { type Env } from "../src/index";

describe("M6a flights spike endpoint", () => {
  it("builds adsb.lol radius URL and OpenSky bbox URL", () => {
    expect(buildAdsbLolUrl(51.5, -0.1, 100)).toBe(
      "https://api.adsb.lol/v2/lat/51.5000/lon/-0.1000/dist/100",
    );
    const sky = new URL(buildOpenSkyUrl(51.5, -0.1, 60));
    expect(sky.origin + sky.pathname).toBe("https://opensky-network.org/api/states/all");
    expect(Number(sky.searchParams.get("lamax")) - Number(sky.searchParams.get("lamin"))).toBeCloseTo(2, 2);
  });

  it("calls both providers on GET /v1/flights/spike and returns status, count, and rate-limit headers", async () => {
    const originalFetch = globalThis.fetch;
    globalThis.fetch = (async (input: RequestInfo | URL) => {
      const url = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      if (url.includes("api.adsb.lol")) {
        return new Response(JSON.stringify({ ac: [{ hex: "abc123" }, { hex: "def456" }] }), {
          status: 200,
          headers: { "x-envoy-upstream-service-time": "2" },
        });
      }
      if (url.includes("opensky-network.org")) {
        return new Response(JSON.stringify({ states: [["a"], ["b"], ["c"]] }), {
          status: 200,
          headers: { "x-rate-limit-remaining": "399" },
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
      const sky = report.providers.find((p) => p.provider === "opensky");
      expect(adsb?.status).toBe(200);
      expect(adsb?.count).toBe(2);
      expect(sky?.status).toBe(200);
      expect(sky?.count).toBe(3);
      expect(sky?.rateLimitHeaders["x-rate-limit-remaining"]).toBe("399");
    } finally {
      globalThis.fetch = originalFetch;
    }
  });
});
