import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { parse as parseYaml } from "yaml";
import worker, { type ManifestResponse } from "../src/index";

const currentDir = dirname(fileURLToPath(import.meta.url));

describe("GET /v1/manifest contract", () => {
  it("matches openapi.yaml ManifestResponse schema", async () => {
    const openapiPath = resolve(currentDir, "../../openapi.yaml");
    const openapi = parseYaml(readFileSync(openapiPath, "utf8")) as {
      components: {
        schemas: {
          LayerId: { enum: string[] };
          ManifestResponse: { required: string[] };
          LayerStatus: { required: string[] };
        };
      };
    };

    const allowedLayers = openapi.components.schemas.LayerId.enum;
    const requiredManifestFields = openapi.components.schemas.ManifestResponse.required;
    const requiredLayerFields = openapi.components.schemas.LayerStatus.required;

    const response = await worker.fetch(new Request("https://atlas-api.workers.dev/v1/manifest"), {});
    expect(response.status).toBe(200);
    expect(response.headers.get("content-type")).toContain("application/json");

    const body = (await response.json()) as ManifestResponse;
    for (const field of requiredManifestFields) {
      expect(body).toHaveProperty(field);
    }
    expect(Number.isNaN(Date.parse(body.generatedAt))).toBe(false);
    expect(Array.isArray(body.layers)).toBe(true);
    expect(body.layers.length).toBe(allowedLayers.length);

    for (const layer of body.layers) {
      for (const field of requiredLayerFields) {
        expect(layer).toHaveProperty(field);
      }
      expect(allowedLayers).toContain(layer.id);
      expect(typeof layer.count).toBe("number");
      expect(layer.count).toBeGreaterThanOrEqual(0);
      expect(typeof layer.ttlSeconds).toBe("number");
      expect(layer.ttlSeconds).toBeGreaterThanOrEqual(1);
    }
  });

  it("returns 404 ErrorResponse for unknown routes", async () => {
    const response = await worker.fetch(new Request("https://atlas-api.workers.dev/v1/unknown"), {});
    expect(response.status).toBe(404);
    const body = (await response.json()) as { error: string; message: string };
    expect(typeof body.error).toBe("string");
    expect(typeof body.message).toBe("string");
  });

  it("serves /v1/space-weather, /v1/tsunami, and validates /v1/weather/point", async () => {
    const swRes = await worker.fetch(new Request("https://atlas-api.workers.dev/v1/space-weather"), {});
    expect(swRes.status).toBe(200);
    const sw = (await swRes.json()) as { scales: { g: unknown; s: unknown; r: unknown } };
    expect(sw.scales).toHaveProperty("g");

    const tsRes = await worker.fetch(new Request("https://atlas-api.workers.dev/v1/tsunami"), {});
    expect(tsRes.status).toBe(200);
    const ts = (await tsRes.json()) as { messages: unknown[] };
    expect(Array.isArray(ts.messages)).toBe(true);

    const badWeather = await worker.fetch(
      new Request("https://atlas-api.workers.dev/v1/weather/point?lat=200&lon=0"),
      {},
    );
    expect(badWeather.status).toBe(400);

    const flightsUnavailable = await worker.fetch(
      new Request("https://atlas-api.workers.dev/v1/flights?lat=51.5&lon=-0.1&radiusNm=100"),
      { FLIGHTS_ENABLED: "false" },
    );
    expect(flightsUnavailable.status).toBe(503);
    const degraded = (await flightsUnavailable.json()) as { error: string; degraded: boolean };
    expect(degraded.error).toBe("flights_unavailable");
    expect(degraded.degraded).toBe(true);
  });
});
