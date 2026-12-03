import { type AtlasFeature, type AtlasFeatureCollection, MAX_FEATURES_PER_RESPONSE } from "./earthquakes";

export function mapFireSeverity(confidence: string, frp: number | null): 0 | 1 | 2 | 3 | 4 {
  if (frp !== null && frp >= 100) return 4;

  const trimmed = confidence.trim().toLowerCase();
  const numeric = Number(trimmed);
  if (trimmed.length > 0 && Number.isFinite(numeric)) {
    // MODIS confidence is 0..100
    if (numeric >= 80) return 3;
    if (numeric >= 30) return 2;
    return 1;
  }

  switch (trimmed) {
    case "h":
    case "high":
      return 3;
    case "n":
    case "nominal":
      return 2;
    case "l":
    case "low":
      return 1;
    default:
      return 1;
  }
}

export const FREE_PLAN_FIRMS_ROW_CAP = 200;
export const FREE_PLAN_MERGED_WILDFIRES_CAP = 800;

export function normalizeFirmsCsv(
  csvText: string,
  maxFeatures = MAX_FEATURES_PER_RESPONSE,
): AtlasFeatureCollection {
  const cap = Math.min(maxFeatures, MAX_FEATURES_PER_RESPONSE);
  const lines = csvText.split(/\r?\n/);
  if (lines.length < 2) {
    return {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    };
  }

  const headers = lines[0].split(",").map((h) => h.trim());
  const latIdx = headers.indexOf("latitude");
  const lonIdx = headers.indexOf("longitude");
  const dateIdx = headers.indexOf("acq_date");
  const timeIdx = headers.indexOf("acq_time");
  const confIdx = headers.indexOf("confidence");
  const frpIdx = headers.indexOf("frp");
  const brightTi4Idx = headers.indexOf("bright_ti4");
  const brightIdx = brightTi4Idx >= 0 ? brightTi4Idx : headers.indexOf("brightness");
  const satIdx = headers.indexOf("satellite");

  if (latIdx === -1 || lonIdx === -1) {
    return {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    };
  }

  const parsed: Array<{ feature: AtlasFeature; frp: number }> = [];
  for (let i = 1; i < lines.length; i++) {
    const line = lines[i].trim();
    if (!line) continue;
    const cols = line.split(",");
    const lat = Number(cols[latIdx]);
    const lon = Number(cols[lonIdx]);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;

    const acqDate = dateIdx >= 0 ? (cols[dateIdx] ?? "").trim() : "";
    const acqTimeRaw = timeIdx >= 0 ? (cols[timeIdx] ?? "").trim().padStart(4, "0") : "0000";
    const isoCandidate = acqDate
      ? `${acqDate}T${acqTimeRaw.slice(0, 2)}:${acqTimeRaw.slice(2, 4)}:00.000Z`
      : new Date().toISOString();
    const timeIso = Number.isNaN(Date.parse(isoCandidate)) ? new Date().toISOString() : isoCandidate;

    const confidence = confIdx >= 0 ? (cols[confIdx] ?? "").trim() : "";
    const frpVal = frpIdx >= 0 ? Number(cols[frpIdx]) : Number.NaN;
    const frp = Number.isFinite(frpVal) ? frpVal : null;
    const brightVal = brightIdx >= 0 ? Number(cols[brightIdx]) : Number.NaN;
    const brightness = Number.isFinite(brightVal) ? brightVal : null;
    const satellite = satIdx >= 0 ? (cols[satIdx] ?? "FIRMS").trim() : "FIRMS";

    const id = `firms:${lat.toFixed(4)}_${lon.toFixed(4)}_${acqDate}_${acqTimeRaw}`;
    const frpLabel = frp !== null ? ` (${frp.toFixed(1)} MW)` : "";

    parsed.push({
      frp: frp ?? -1,
      feature: {
        type: "Feature",
        geometry: { type: "Point", coordinates: [lon, lat] },
        properties: {
          id,
          layer: "wildfires",
          title: `Active fire${frpLabel}`,
          severity: mapFireSeverity(confidence, frp),
          time: timeIso,
          source: "NASA FIRMS",
          url: "https://firms.modaps.eosdis.nasa.gov/map/",
          meta: {
            confidence: confidence || null,
            frp,
            brightness,
            satellite,
          },
        },
      },
    });
  }

  parsed.sort((a, b) => {
    const sevDiff = b.feature.properties.severity - a.feature.properties.severity;
    return sevDiff !== 0 ? sevDiff : b.frp - a.frp;
  });

  const truncated = parsed.length > cap;
  const features = parsed.slice(0, cap).map((p) => p.feature);

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated,
    features,
  };
}

export function mergeRegionalWildfires(
  existingFeatures: AtlasFeature[],
  incomingFeatures: AtlasFeature[],
  regionSlotId: string,
  now: Date = new Date(),
  maxFeatures = MAX_FEATURES_PER_RESPONSE,
): AtlasFeatureCollection {
  const cutoffMs = now.getTime() - 24 * 60 * 60 * 1000;
  const byId = new Map<string, AtlasFeature>();

  for (const feature of incomingFeatures) {
    const tagged: AtlasFeature = {
      ...feature,
      properties: {
        ...feature.properties,
        meta: {
          ...feature.properties.meta,
          regionSlot: regionSlotId,
        },
      },
    };
    byId.set(tagged.properties.id, tagged);
  }

  // Retain < 24h features across all regions (including the polled slot) so an empty
  // or partial FIRMS swath at UTC day rollover never wipes out earlier detections.
  for (const feature of existingFeatures) {
    const parsedTime = Date.parse(feature.properties.time);
    if (!Number.isNaN(parsedTime) && parsedTime < cutoffMs) continue;
    if (!byId.has(feature.properties.id)) {
      byId.set(feature.properties.id, feature);
    }
  }

  const merged = [...byId.values()].sort((a, b) => {
    const sevDiff = b.properties.severity - a.properties.severity;
    if (sevDiff !== 0) return sevDiff;
    const frpA = typeof a.properties.meta?.frp === "number" ? a.properties.meta.frp : -1;
    const frpB = typeof b.properties.meta?.frp === "number" ? b.properties.meta.frp : -1;
    return frpB - frpA;
  });

  const cap = Math.min(maxFeatures, MAX_FEATURES_PER_RESPONSE);
  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: merged.length > cap,
    features: merged.slice(0, cap),
  };
}
