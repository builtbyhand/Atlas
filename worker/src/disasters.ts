import { type AtlasFeature, type AtlasFeatureCollection, MAX_FEATURES_PER_RESPONSE } from "./earthquakes";

function extractTag(block: string, tag: string): string | null {
  const escaped = tag.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const match = block.match(new RegExp(`<${escaped}[^>]*>([\\s\\S]*?)<\\/${escaped}>`, "i"));
  if (!match) return null;
  return match[1].replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1").trim();
}

export function mapGdacsAlertSeverity(alertLevel: string | null): 0 | 1 | 2 | 3 | 4 {
  switch ((alertLevel ?? "").trim().toLowerCase()) {
    case "red":
      return 4;
    case "orange":
      return 3;
    case "green":
      return 1;
    default:
      return 2;
  }
}

export function normalizeGdacsRss(xmlText: string): AtlasFeatureCollection {
  const items = xmlText.match(/<item\b[\s\S]*?<\/item>/gi) ?? [];
  const features: AtlasFeature[] = [];

  for (const item of items) {
    if (features.length >= MAX_FEATURES_PER_RESPONSE) break;

    const geoRss = extractTag(item, "georss:point");
    let lat = Number.NaN;
    let lon = Number.NaN;
    if (geoRss) {
      const parts = geoRss.split(/\s+/).map(Number);
      if (parts.length >= 2) {
        lat = parts[0];
        lon = parts[1];
      }
    } else {
      lat = Number(extractTag(item, "geo:lat"));
      lon = Number(extractTag(item, "geo:long"));
    }
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;

    const guid = extractTag(item, "guid") ?? `${lat.toFixed(3)}_${lon.toFixed(3)}`;
    const title = extractTag(item, "title") ?? "GDACS Disaster Alert";
    const link = extractTag(item, "link");
    const pubDate = extractTag(item, "pubDate");
    const parsedTime = pubDate ? Date.parse(pubDate) : Number.NaN;
    const timeIso = Number.isFinite(parsedTime) ? new Date(parsedTime).toISOString() : new Date().toISOString();
    const eventType = extractTag(item, "gdacs:eventtype");
    const alertLevel = extractTag(item, "gdacs:alertlevel");

    features.push({
      type: "Feature",
      geometry: { type: "Point", coordinates: [lon, lat] },
      properties: {
        id: `gdacs:${guid}`,
        layer: "disasters",
        title,
        severity: mapGdacsAlertSeverity(alertLevel),
        time: timeIso,
        source: "GDACS",
        url: link,
        meta: {
          eventType,
          alertLevel,
        },
      },
    });
  }

  return {
    type: "FeatureCollection",
    maxFeatures: MAX_FEATURES_PER_RESPONSE,
    truncated: items.length > MAX_FEATURES_PER_RESPONSE,
    features,
  };
}
