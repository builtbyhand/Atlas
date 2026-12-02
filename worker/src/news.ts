export interface FeedDefinition {
  id: string;
  source: string;
  title: string;
  url: string;
  region: string;
  language: string;
}

export interface NewsItem {
  id: string;
  title: string;
  source: string;
  region: string;
  publishedAt: string;
  url: string;
  imageUrl?: string;
  summary?: string;
}

export interface NewsResponse {
  items: NewsItem[];
  nextCursor?: string;
}

export interface StoredNewsRecord {
  etag: string;
  updatedAt: string;
  count: number;
  ttlSeconds: number;
  items: NewsItem[];
}

export const DEFAULT_NEWS_FEEDS: FeedDefinition[] = [
  {
    id: "bbc-world",
    source: "BBC News",
    title: "BBC News - World",
    url: "https://feeds.bbci.co.uk/news/world/rss.xml",
    region: "global",
    language: "en",
  },
  {
    id: "bbc-africa",
    source: "BBC News",
    title: "BBC News - Africa",
    url: "https://feeds.bbci.co.uk/news/world/africa/rss.xml",
    region: "africa",
    language: "en",
  },
  {
    id: "bbc-asia",
    source: "BBC News",
    title: "BBC News - Asia",
    url: "https://feeds.bbci.co.uk/news/world/asia/rss.xml",
    region: "asia",
    language: "en",
  },
  {
    id: "bbc-china",
    source: "BBC News",
    title: "BBC News - China",
    url: "https://feeds.bbci.co.uk/news/world/asia/china/rss.xml",
    region: "asia",
    language: "en",
  },
  {
    id: "bbc-india",
    source: "BBC News",
    title: "BBC News - India",
    url: "https://feeds.bbci.co.uk/news/world/asia/india/rss.xml",
    region: "asia",
    language: "en",
  },
  {
    id: "bbc-australia",
    source: "BBC News",
    title: "BBC News - Australia",
    url: "https://feeds.bbci.co.uk/news/world/australia/rss.xml",
    region: "oceania",
    language: "en",
  },
  {
    id: "bbc-europe",
    source: "BBC News",
    title: "BBC News - Europe",
    url: "https://feeds.bbci.co.uk/news/world/europe/rss.xml",
    region: "europe",
    language: "en",
  },
  {
    id: "bbc-latin-america",
    source: "BBC News",
    title: "BBC News - Latin America",
    url: "https://feeds.bbci.co.uk/news/world/latin_america/rss.xml",
    region: "latam",
    language: "en",
  },
  {
    id: "bbc-middle-east",
    source: "BBC News",
    title: "BBC News - Middle East",
    url: "https://feeds.bbci.co.uk/news/world/middle_east/rss.xml",
    region: "mena",
    language: "en",
  },
  {
    id: "bbc-us-canada",
    source: "BBC News",
    title: "BBC News - US & Canada",
    url: "https://feeds.bbci.co.uk/news/world/us_and_canada/rss.xml",
    region: "north_america",
    language: "en",
  },
  {
    id: "bbc-business",
    source: "BBC News",
    title: "BBC News - Business",
    url: "https://feeds.bbci.co.uk/news/business/rss.xml",
    region: "global",
    language: "en",
  },
  {
    id: "aljazeera-all",
    source: "Al Jazeera",
    title: "Al Jazeera - All News",
    url: "https://www.aljazeera.com/xml/rss/all.xml",
    region: "global",
    language: "en",
  },
  {
    id: "npr-news",
    source: "NPR",
    title: "NPR News",
    url: "https://feeds.npr.org/1001/rss.xml",
    region: "north_america",
    language: "en",
  },
];

export const GDELT_DOC_URL =
  "https://api.gdeltproject.org/api/v2/doc/doc?query=sourcelang:eng&mode=artlist&maxrecords=50&format=json";

export const MAX_NEWS_ITEMS_STORED = 250;
export const NEWS_RETENTION_HOURS = 48;
export const DEFAULT_NEWS_PAGE_LIMIT = 30;
export const MAX_NEWS_PAGE_LIMIT = 100;

const ITEM_BLOCK_RE = /<item\b[^>]*>([\s\S]*?)<\/item>/gi;
const TRACKING_PARAMS = new Set([
  "utm_source",
  "utm_medium",
  "utm_campaign",
  "utm_term",
  "utm_content",
  "fbclid",
  "gclid",
  "at_medium",
  "at_campaign",
]);

function decodeXmlEntities(input: string): string {
  return input
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&apos;|&#39;/g, "'")
    .replace(/&#(\d+);/g, (_m, code) => {
      const n = Number(code);
      return Number.isFinite(n) ? String.fromCodePoint(n) : "";
    })
    .replace(/&#x([0-9a-fA-F]+);/g, (_m, hex) => {
      const n = Number.parseInt(hex, 16);
      return Number.isFinite(n) ? String.fromCodePoint(n) : "";
    });
}

function stripHtmlAndCollapse(input: string, maxLength = 320): string {
  const cleaned = decodeXmlEntities(input)
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim();
  if (cleaned.length <= maxLength) return cleaned;
  return `${cleaned.slice(0, maxLength - 1).trimEnd()}...`;
}

function extractTag(block: string, tag: string): string {
  const re = new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)<\\/${tag}>`, "i");
  const match = re.exec(block);
  return match ? decodeXmlEntities(match[1]).trim() : "";
}

function extractMediaUrl(block: string): string | undefined {
  const patterns = [
    /<media:thumbnail\b[^>]*\burl=["']([^"']+)["'][^>]*>/i,
    /<media:content\b[^>]*\burl=["']([^"']+)["'][^>]*>/i,
    /<enclosure\b[^>]*\burl=["']([^"']+)["'][^>]*>/i,
  ];
  for (const re of patterns) {
    const match = re.exec(block);
    if (match) {
      const candidate = decodeXmlEntities(match[1]).trim();
      if (candidate.startsWith("https://") || candidate.startsWith("http://")) {
        return candidate;
      }
    }
  }
  return undefined;
}

function parseRssTimestamp(raw: string, fallbackIso: string): string {
  if (!raw) return fallbackIso;
  const parsed = Date.parse(raw);
  return Number.isNaN(parsed) ? fallbackIso : new Date(parsed).toISOString();
}

function parseGdeltSeendate(raw: string | undefined, fallbackIso: string): string {
  if (!raw) return fallbackIso;
  const match = /^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})Z$/i.exec(raw.trim());
  if (!match) return parseRssTimestamp(raw, fallbackIso);
  const iso = `${match[1]}-${match[2]}-${match[3]}T${match[4]}:${match[5]}:${match[6]}.000Z`;
  const parsed = Date.parse(iso);
  return Number.isNaN(parsed) ? fallbackIso : new Date(parsed).toISOString();
}

function canonicalizeUrl(rawUrl: string): string {
  const trimmed = rawUrl.trim();
  if (!trimmed.includes("?") && !trimmed.includes("#")) {
    return trimmed.endsWith("/") && trimmed.length > 10 ? trimmed.slice(0, -1) : trimmed;
  }
  try {
    const url = new URL(trimmed);
    for (const key of [...url.searchParams.keys()]) {
      if (TRACKING_PARAMS.has(key.toLowerCase())) {
        url.searchParams.delete(key);
      }
    }
    url.hash = "";
    const path = url.pathname.endsWith("/") && url.pathname.length > 1
      ? url.pathname.slice(0, -1)
      : url.pathname;
    const query = url.searchParams.toString();
    return `${url.protocol.toLowerCase()}//${url.hostname.toLowerCase()}${path}${query ? `?${query}` : ""}`;
  } catch {
    return trimmed;
  }
}

function normalizeTitleKey(title: string): string {
  return title
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, "")
    .replace(/\s+/g, " ")
    .trim();
}

function fnv1aHex(input: string): string {
  let hash = 0x811c9dc5;
  for (let i = 0; i < input.length; i++) {
    hash ^= input.charCodeAt(i);
    hash = Math.imul(hash, 0x01000193);
  }
  return (hash >>> 0).toString(16).padStart(8, "0");
}

function mapCountryToRegion(country: string | undefined): string {
  const c = (country ?? "").trim().toLowerCase();
  if (!c) return "global";
  if (
    c.includes("united states") ||
    c.includes("canada") ||
    c.includes("mexico")
  ) {
    return "north_america";
  }
  if (
    c.includes("united kingdom") ||
    c.includes("france") ||
    c.includes("germany") ||
    c.includes("italy") ||
    c.includes("spain") ||
    c.includes("ukraine") ||
    c.includes("poland") ||
    c.includes("netherlands") ||
    c.includes("sweden") ||
    c.includes("norway") ||
    c.includes("greece") ||
    c.includes("russia") ||
    c.includes("switzerland") ||
    c.includes("belgium")
  ) {
    return "europe";
  }
  if (
    c.includes("israel") ||
    c.includes("iran") ||
    c.includes("iraq") ||
    c.includes("saudi") ||
    c.includes("egypt") ||
    c.includes("syria") ||
    c.includes("jordan") ||
    c.includes("lebanon") ||
    c.includes("qatar") ||
    c.includes("emirates") ||
    c.includes("yemen") ||
    c.includes("turkey")
  ) {
    return "mena";
  }
  if (
    c.includes("nigeria") ||
    c.includes("kenya") ||
    c.includes("south africa") ||
    c.includes("ethiopia") ||
    c.includes("sudan") ||
    c.includes("ghana") ||
    c.includes("morocco") ||
    c.includes("algeria")
  ) {
    return "africa";
  }
  if (
    c.includes("india") ||
    c.includes("china") ||
    c.includes("japan") ||
    c.includes("korea") ||
    c.includes("indonesia") ||
    c.includes("pakistan") ||
    c.includes("vietnam") ||
    c.includes("thailand") ||
    c.includes("philippines") ||
    c.includes("taiwan") ||
    c.includes("bangladesh")
  ) {
    return "asia";
  }
  if (c.includes("australia") || c.includes("new zealand")) {
    return "oceania";
  }
  if (
    c.includes("brazil") ||
    c.includes("argentina") ||
    c.includes("colombia") ||
    c.includes("chile") ||
    c.includes("peru") ||
    c.includes("venezuela")
  ) {
    return "latam";
  }
  return "global";
}

export const DEFAULT_MAX_ITEMS_PER_FEED = 10;

export function parseRssFeed(
  xmlText: string,
  feed: Pick<FeedDefinition, "id" | "source" | "region">,
  nowIso = new Date().toISOString(),
  maxItems = DEFAULT_MAX_ITEMS_PER_FEED,
): NewsItem[] {
  const items: NewsItem[] = [];
  ITEM_BLOCK_RE.lastIndex = 0;

  let match: RegExpExecArray | null;
  while (items.length < maxItems && (match = ITEM_BLOCK_RE.exec(xmlText)) !== null) {
    const block = match[1];
    const title = stripHtmlAndCollapse(extractTag(block, "title"), 240);
    const rawLink = extractTag(block, "link") || extractTag(block, "guid");
    if (!title || !rawLink) continue;

    const url = canonicalizeUrl(rawLink);
    const publishedAt = parseRssTimestamp(extractTag(block, "pubDate"), nowIso);
    const rawDescription = extractTag(block, "description");
    const summary = rawDescription ? stripHtmlAndCollapse(rawDescription, 320) : undefined;
    const imageUrl = extractMediaUrl(block);

    items.push({
      id: `news:${fnv1aHex(url)}`,
      title,
      source: feed.source,
      region: feed.region,
      publishedAt,
      url,
      ...(imageUrl ? { imageUrl } : {}),
      ...(summary ? { summary } : {}),
    });
  }

  return items;
}

interface GdeltDocArticle {
  url?: string;
  title?: string;
  seendate?: string;
  socialimage?: string;
  domain?: string;
  sourcecountry?: string;
}

interface GdeltDocResponse {
  articles?: GdeltDocArticle[];
}

export function parseGdeltDocJson(
  payload: unknown,
  nowIso = new Date().toISOString(),
): NewsItem[] {
  if (!payload || typeof payload !== "object") return [];
  const articles = (payload as GdeltDocResponse).articles;
  if (!Array.isArray(articles)) return [];

  const items: NewsItem[] = [];
  for (const article of articles) {
    const title = typeof article.title === "string"
      ? stripHtmlAndCollapse(article.title, 240)
      : "";
    const rawUrl = typeof article.url === "string" ? article.url.trim() : "";
    if (!title || !rawUrl) continue;

    const url = canonicalizeUrl(rawUrl);
    const imageCandidate = typeof article.socialimage === "string"
      ? article.socialimage.trim()
      : "";
    const imageUrl =
      imageCandidate.startsWith("https://") || imageCandidate.startsWith("http://")
        ? imageCandidate
        : undefined;
    const source = typeof article.domain === "string" && article.domain.trim()
      ? article.domain.trim()
      : "GDELT";

    items.push({
      id: `news:${fnv1aHex(url)}`,
      title,
      source,
      region: mapCountryToRegion(article.sourcecountry),
      publishedAt: parseGdeltSeendate(article.seendate, nowIso),
      url,
      ...(imageUrl ? { imageUrl } : {}),
    });
  }

  return items;
}

export function deduplicateAndSortNews(
  items: NewsItem[],
  maxItems = MAX_NEWS_ITEMS_STORED,
): NewsItem[] {
  const sorted = [...items].sort((a, b) => {
    const tDiff = Date.parse(b.publishedAt) - Date.parse(a.publishedAt);
    if (!Number.isNaN(tDiff) && tDiff !== 0) return tDiff;
    return a.id.localeCompare(b.id);
  });

  const seenUrls = new Map<string, NewsItem>();
  const seenTitles = new Map<string, NewsItem>();
  const deduped: NewsItem[] = [];

  for (const item of sorted) {
    const urlKey = canonicalizeUrl(item.url);
    const titleKey = normalizeTitleKey(item.title);
    const existing = seenUrls.get(urlKey) ?? (titleKey ? seenTitles.get(titleKey) : undefined);

    if (existing) {
      if (!existing.imageUrl && item.imageUrl) {
        existing.imageUrl = item.imageUrl;
      }
      if (!existing.summary && item.summary) {
        existing.summary = item.summary;
      }
      if (existing.region === "global" && item.region !== "global") {
        existing.region = item.region;
      }
      continue;
    }

    const copy = { ...item, url: urlKey };
    seenUrls.set(urlKey, copy);
    if (titleKey) {
      seenTitles.set(titleKey, copy);
    }
    deduped.push(copy);

    if (deduped.length >= maxItems) {
      break;
    }
  }

  return deduped;
}

export function queryNewsItems(
  allItems: NewsItem[],
  options: {
    region?: string | null;
    limit?: number | null;
    cursor?: string | null;
  } = {},
): NewsResponse {
  const region = options.region?.trim().toLowerCase() ?? "";
  const filtered = region && region !== "global" && region !== "all"
    ? allItems.filter((item) => item.region.toLowerCase() === region)
    : allItems;

  const rawLimit = options.limit ?? DEFAULT_NEWS_PAGE_LIMIT;
  const limit = Number.isFinite(rawLimit)
    ? Math.min(Math.max(Math.trunc(rawLimit), 1), MAX_NEWS_PAGE_LIMIT)
    : DEFAULT_NEWS_PAGE_LIMIT;

  const rawOffset = options.cursor ? Number.parseInt(options.cursor, 10) : 0;
  const offset = Number.isFinite(rawOffset) && rawOffset > 0 ? rawOffset : 0;

  const slice = filtered.slice(offset, offset + limit);
  const nextOffset = offset + slice.length;

  return nextOffset < filtered.length
    ? { items: slice, nextCursor: String(nextOffset) }
    : { items: slice };
}

export function mergeNewsWithWindow(
  incoming: NewsItem[],
  existing: NewsItem[],
  now: Date = new Date(),
  maxItems = MAX_NEWS_ITEMS_STORED,
): NewsItem[] {
  if (incoming.length === 0 && existing.length > 0) {
    return existing;
  }

  const cutoffMs = now.getTime() - NEWS_RETENTION_HOURS * 60 * 60 * 1000;
  const withinWindow = [...incoming, ...existing].filter((item) => {
    const publishedMs = Date.parse(item.publishedAt);
    return !Number.isNaN(publishedMs) && publishedMs >= cutoffMs;
  });

  const merged = deduplicateAndSortNews(withinWindow, maxItems);
  if (merged.length === 0 && existing.length > 0) {
    return existing;
  }
  return merged;
}
