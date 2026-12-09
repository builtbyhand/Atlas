import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import {
  buildAdsbLolFlightsUrl,
  FLIGHTS_ATTRIBUTION,
  FLIGHTS_CAP,
  type FlightsDegradedResponse,
  type FlightsResponse,
  normalizeAdsbLolFlights,
  parseRetryAfterSeconds,
  quantizeFlightsQuery,
} from "../src/flights";
import worker, { resetFlightsCooldownForTests, type Env } from "../src/index";

const currentDir = dirname(fileURLToPath(import.meta.url));
const fixturePath = (name: string) => resolve(currentDir, "../../fixtures", name);

describe("M6b /v1/flights endpoint & adsb.lol normalizer (fixture-only)", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    resetFlightsCooldownForTests();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    resetFlightsCooldownForTests();
  });

  it("quantizes viewport coordinates and radius to repeat cache keys", () => {
    expect(quantizeFlightsQuery(51.47, -0.45, 112)).toEqual({ lat: 51, lon: 0, radiusNm: 100 });
    expect(quantizeFlightsQuery(51.49, -0.49, 108)).toEqual({ lat: 51, lon: 0, radiusNm: 100 });
    expect(quantizeFlightsQuery(95, -190, 5)).toEqual({ lat: 90, lon: -180, radiusNm: 25 });
  });

  it("normalizes adsb_lol_sample.json fixture and enforces compact schema + 250 cap", () => {
    const raw = JSON.parse(readFileSync(fixturePath("adsb_lol_sample.json"), "utf8"));
    const normalized = normalizeAdsbLolFlights(raw, "2026-12-09T10:00:00Z");

    expect(normalized.source).toBe("adsb.lol");
    expect(normalized.attribution).toBe(FLIGHTS_ATTRIBUTION);
    expect(normalized.count).toBe(3);
    expect(normalized.truncated).toBe(false);
    expect(normalized.flights[0]).toEqual({
      id: "40779a",
      lat: 51.4712,
      lon: -0.4521,
      heading: 284.5,
      speedKt: 468.2,
      altitudeFt: 34000,
      callsign: "BAW117",
    });
    expect(normalized.flights[2]).toEqual({
      id: "406a11",
      lat: 51.47,
      lon: -0.46,
      heading: 90,
      speedKt: 14.5,
      altitudeFt: 0,
      callsign: null,
    });

    const many = {
      ac: Array.from({ length: FLIGHTS_CAP + 25 }, (_, i) => ({
        hex: `ac${i}`,
        lat: 51 + i * 0.001,
        lon: 0,
        gs: 400,
        track: 180,
        alt_baro: 30000,
      })),
    };
    const capped = normalizeAdsbLolFlights(many, "2026-12-09T10:00:00Z");
    expect(capped.count).toBe(FLIGHTS_CAP);
    expect(capped.truncated).toBe(true);
  });

  it("returns 503 flights_unavailable with zero upstream calls when kill switch is off", async () => {
    let fetchCalls = 0;
    globalThis.fetch = (async () => {
      fetchCalls++;
      return new Response("{}", { status: 200 });
    }) as typeof fetch;

    const env: Env = { FLIGHTS_ENABLED: "false", ADSB_LOL_API_KEY: "secret-key-should-not-be-sent" };
    const res = await worker.fetch(
      new Request("https://atlas.example/v1/flights?lat=51.5&lon=-0.1&radiusNm=100"),
      env,
    );
    expect(res.status).toBe(503);
    expect(fetchCalls).toBe(0);
    const body = (await res.json()) as FlightsDegradedResponse;
    expect(body.error).toBe("flights_unavailable");
    expect(body.degraded).toBe(true);
    expect(JSON.stringify(body)).not.toContain("secret-key-should-not-be-sent");
  });

  it("sends x-api-key with 5s timeout, caches 25s, and cools down on 429 Retry-After without retrying", async () => {
    const fixtureText = readFileSync(fixturePath("adsb_lol_sample.json"), "utf8");
    let fetchCalls = 0;
    globalThis.fetch = (async (input: RequestInfo | URL, init?: RequestInit) => {
      fetchCalls++;
      const url = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      expect(url).toBe(buildAdsbLolFlightsUrl(51, 0, 100));
      expect(init?.signal).toBeDefined();
      const headers = new Headers(init?.headers);
      expect(headers.get("x-api-key")).toBe("test-adsb-key");
      return new Response(fixtureText, { status: 200 });
    }) as typeof fetch;

    const env: Env = { FLIGHTS_ENABLED: "true", ADSB_LOL_API_KEY: "test-adsb-key" };
    const okRes = await worker.fetch(
      new Request("https://atlas.example/v1/flights?lat=51.47&lon=-0.45&radiusNm=105"),
      env,
    );
    expect(okRes.status).toBe(200);
    expect(okRes.headers.get("cache-control")).toBe("public, max-age=25");
    expect(fetchCalls).toBe(1);
    const okBody = (await okRes.json()) as FlightsResponse;
    expect(okBody.count).toBe(3);
    expect(JSON.stringify(okBody)).not.toContain("test-adsb-key");

    // Simulate upstream 429 with Retry-After: 120
    let rateLimitedCalls = 0;
    globalThis.fetch = (async () => {
      rateLimitedCalls++;
      return new Response("Too Many Requests", {
        status: 429,
        headers: { "retry-after": "120" },
      });
    }) as typeof fetch;

    const first429 = await worker.fetch(
      new Request("https://atlas.example/v1/flights?lat=40.7&lon=-74.0&radiusNm=100"),
      env,
    );
    expect(first429.status).toBe(429);
    expect(first429.headers.get("retry-after")).toBe("120");
    expect(rateLimitedCalls).toBe(1);

    // Subsequent call during cooldown must immediately return 429 without calling upstream
    const cooledDown = await worker.fetch(
      new Request("https://atlas.example/v1/flights?lat=48.8&lon=2.3&radiusNm=100"),
      env,
    );
    expect(cooledDown.status).toBe(429);
    expect(rateLimitedCalls).toBe(1);
    const cooledBody = (await cooledDown.json()) as FlightsDegradedResponse;
    expect(cooledBody.error).toBe("rate_limited");
    expect(cooledBody.retryAfterSeconds).toBeGreaterThan(0);

    expect(parseRetryAfterSeconds("45")).toBe(45);
    expect(parseRetryAfterSeconds(null)).toBe(60);
  });
});
