export const TSUNAMI_FEEDS = [
  { center: "NTWC", url: "https://www.tsunami.gov/events/xml/PAAQAtom.xml" },
  { center: "PTWC", url: "https://www.tsunami.gov/events/xml/PHEBAtom.xml" },
] as const;

export const TSUNAMI_MAX_MESSAGES = 20;
export const TSUNAMI_ACTIONABLE_MAX_AGE_MS = 48 * 60 * 60 * 1000;

export type TsunamiLevel = "warning" | "watch" | "advisory" | "threat" | "information";

export interface TsunamiMessage {
  id: string;
  type: string;
  level: TsunamiLevel;
  region: string;
  time: string;
  center: string;
  lat: number | null;
  lon: number | null;
  url: string | null;
}

export interface TsunamiResponse {
  updatedAt: string;
  source: string;
  informationalCount: number;
  messages: TsunamiMessage[];
}

export function classifyTsunamiLevel(type: string): TsunamiLevel {
  const lower = type.toLowerCase();
  if (lower.includes("warning")) return "warning";
  if (lower.includes("watch")) return "watch";
  if (lower.includes("advisory")) return "advisory";
  if (lower.includes("threat")) return "threat";
  return "information";
}

export interface StoredTsunamiRecord {
  etag: string;
  updatedAt: string;
  ttlSeconds: number;
  data: TsunamiResponse;
}

function decodeXmlEntities(raw: string): string {
  return raw
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, "\"")
    .replace(/&apos;/g, "'")
    .replace(/\s+/g, " ")
    .trim();
}

function extractTagText(block: string, tag: string): string | null {
  const regex = new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)</${tag}>`, "i");
  const match = block.match(regex);
  if (!match) return null;
  const text = decodeXmlEntities(match[1].replace(/<[^>]+>/g, " "));
  return text.length > 0 ? text : null;
}

function extractSummaryField(summaryHtml: string, fieldName: string): string | null {
  const regex = new RegExp(`<strong>\\s*${fieldName}\\s*:?\\s*</strong>\\s*([^<]+)`, "i");
  const match = summaryHtml.match(regex);
  if (!match) return null;
  const text = decodeXmlEntities(match[1]);
  return text.length > 0 ? text : null;
}

function extractAlternateLink(block: string): string | null {
  const altMatch = block.match(
    /<link\b[^>]*rel=["']alternate["'][^>]*href=["']([^"']+)["'][^>]*\/?>/i,
  );
  if (altMatch) return altMatch[1].trim();
  const anyMatch = block.match(/<link\b[^>]*href=["']([^"']+)["'][^>]*\/?>/i);
  return anyMatch ? anyMatch[1].trim() : null;
}

function extractCoordinates(block: string): { lat: number | null; lon: number | null } {
  const latText = extractTagText(block, "geo:lat");
  const lonText = extractTagText(block, "geo:long");
  if (latText && lonText) {
    const lat = Number(latText);
    const lon = Number(lonText);
    if (Number.isFinite(lat) && Number.isFinite(lon) && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180) {
      return { lat, lon };
    }
  }
  const georss = extractTagText(block, "georss:point");
  if (georss) {
    const parts = georss.split(/\s+/).map(Number);
    if (parts.length >= 2 && Number.isFinite(parts[0]) && Number.isFinite(parts[1])) {
      return { lat: parts[0], lon: parts[1] };
    }
  }
  return { lat: null, lon: null };
}

export function parseTsunamiAtom(xml: string, center: string): TsunamiMessage[] {
  const feedTitle = extractTagText(xml, "title") ?? "Tsunami Bulletin";
  const entries = xml.match(/<entry\b[^>]*>[\s\S]*?<\/entry>/gi) ?? [];
  const messages: TsunamiMessage[] = [];

  for (const entry of entries) {
    const id = extractTagText(entry, "id");
    const entryTitle = extractTagText(entry, "title");
    const updated = extractTagText(entry, "updated");
    if (!id || !updated) continue;

    const summaryMatch = entry.match(/<summary\b[^>]*>([\s\S]*?)<\/summary>/i);
    const summaryRaw = summaryMatch ? summaryMatch[1] : "";
    const category = extractSummaryField(summaryRaw, "Category");
    const affectedRegion = extractSummaryField(summaryRaw, "Affected Region");
    const { lat, lon } = extractCoordinates(entry);

    const type = category ?? feedTitle;
    messages.push({
      id,
      type,
      level: classifyTsunamiLevel(type),
      region: affectedRegion ?? entryTitle ?? "Unknown region",
      time: updated,
      center,
      lat,
      lon,
      url: extractAlternateLink(entry),
    });
  }

  return messages;
}

export function mergeTsunamiMessages(
  lists: TsunamiMessage[][],
  now: Date = new Date(),
): TsunamiResponse {
  const nowIso = now.toISOString();
  const nowMs = now.getTime();
  const seen = new Set<string>();
  const actionable: TsunamiMessage[] = [];
  let informationalCount = 0;

  for (const list of lists) {
    for (const msg of list) {
      if (seen.has(msg.id)) continue;
      seen.add(msg.id);
      const msgMs = Date.parse(msg.time);
      const isRecent = Number.isFinite(msgMs) && nowMs - msgMs <= TSUNAMI_ACTIONABLE_MAX_AGE_MS;
      if (msg.level === "information") {
        informationalCount++;
      } else if (isRecent) {
        actionable.push(msg);
      }
    }
  }
  actionable.sort((a, b) => Date.parse(b.time) - Date.parse(a.time));
  return {
    updatedAt: nowIso,
    source: "NOAA Tsunami Warning Centers",
    informationalCount,
    messages: actionable.slice(0, TSUNAMI_MAX_MESSAGES),
  };
}
