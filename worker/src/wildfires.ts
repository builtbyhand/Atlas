import { type AtlasFeature, type AtlasFeatureCollection, MAX_FEATURES_PER_RESPONSE } from "./earthquakes";

export function mapFireSeverity(confidence: string, frp: number | null): 0 | 1 | 2 | 3 | 4 {
  if (frp !== null && frp >= 100) return 4;
  switch (confidence.trim().toLowerCase()) {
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

export function normalizeFirmsCsv(csvText: string): AtlasFeatureCollection {
  const lines = csvText
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);
  if (lines.length < 2) {
    return {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    };
  }

  const headers = lines[0].split(",").map((h) => h.trim());
  const idx = (name: string) => headers.indexOf(name);
  const latIdx = idx("latitude");
  const lonIdx = idx("longitude");
  const dateIdx = idx("acq_date");
  const timeIdx = idx("acq_time");
  const confIdx = idx("confidence");
  const frpIdx = idx("frp");
  const brightIdx = idx("bright_ti4");
  const satIdx = idx("satellite");

  if (latIdx === -1 || lonIdx === -1) {
    return {
      type: "FeatureCollection",
      maxFeatures: MAX_FEATURES_PER_RESPONSE,
      truncated: false,
      features: [],
    };
  }

  const features: AtlasFeature[] = [];
  for (let i = 1; i < lines.length && features.length < MAX_FEATURES_PER_RESPONSE; i++) {
    const cols = lines[i].split(",").map((c) => c.trim());
    const lat = Number(cols[latIdx]);
    const lon = Number(cols[lonIdx]);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;

    const acqDate = dateIdx >= 0 ? cols[dateIdx] ?? "" : "";
    const acqTimeRaw = timeIdx >= 0 ? (cols[timeIdx] ?? "").padStart(4, "0") : "0000";
    const hh = acqTimeRaw.slice(0, 2);
    const mm = acqTimeRaw.slice(2, 4);
    const isoCandidate = acqDate ? `${acqDate}T${hh}:${mm}:00.000Z` : new Date().toISOString();
    const timeIso = Number.isNaN(Date.parse(isoCandidate)) ? new Date().toISOString() : isoCandidate;

    const confidence = confIdx >= 0 ? cols[confIdx] ?? "" : "";
    const frpVal = frpIdx >= 0 ? Number(cols[frpIdx]) : Number.NaN;
    const frp = Number.isFinite(frpVal) ? frpVal : null;
    const brightVal = brightIdx >= 0 ? Number(cols[brightIdx]) : Number.NaN;
    const brightness = Number.isFinite(brightVal) ? brightVal : null;
    const satellite = satIdx >= 0 ? cols[satIdx] ?? "VIIRS" : "VIIRS";

    const id = `firms:${lat.toFixed(4)}_${lon.toFixed(4)}_${acqDate}_${acqTimeRaw}`;
    const frpLabel = frp !== null ? ` (${frp.toFixed(1)} MW)` : "";

    features.push({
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
          brightTi4: brightness,
          satellite,
        },
      },
    });
  }

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: lines.length - 1 > MAX_FEATURES_PER_RESPONSE,
    features,
  };
}
