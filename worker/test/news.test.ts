import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import {
  DEFAULT_NEWS_FEEDS,
  deduplicateAndSortNews,
  type NewsItem,
  type NewsResponse,
  parseGdeltDocJson,
  parseRssFeed,
  queryNewsItems,
} from "../src/news";
import worker, { type Env, pollNewsToKv, selectFirmsRegionBbox } from "../src/index";

const currentDir = dirname(fileURLToPath(import.meta.url));
const gdeltFixture = JSON.parse(
  readFileSync(resolve(currentDir, "../../fixtures/gdelt_doc.json"), "utf8"),
);

function loadFeedFixture(feedId: string): string {
  return readFileSync(resolve(currentDir, `../../fixtures/news/${feedId}.xml`), "utf8");
}

function makeMockKv(initial: Record<string, string> = {}): KVNamespace {
  const store = new Map<string, string>(Object.entries(initial));
  return {
    get: async (key: string) => store.get(key) ?? null,
    put: async (key: string, value: string) => {
      store.set(key, value);
    },
  } as unknown as KVNamespace;
}

describe("M3 news parsers, deduplication, and /v1/news endpoint", () => {
  it("parses all 13 RSS news fixtures with valid NewsItem fields", () => {
    expect(DEFAULT_NEWS_FEEDS).toHaveLength(13);

    for (const feed of DEFAULT_NEWS_FEEDS) {
      const xml = loadFeedFixture(feed.id);
      const items = parseRssFeed(xml, feed, "2026-12-02T00:00:00.000Z");
      expect(items.length).toBeGreaterThan(0);

      const first = items[0];
      expect(first.id.startsWith("news:")).toBe(true);
      expect(first.title.length).toBeGreaterThan(0);
      expect(first.source).toBe(feed.source);
      expect(first.region).toBe(feed.region);
      expect(Number.isNaN(Date.parse(first.publishedAt))).toBe(false);
      expect(first.url.startsWith("http")).toBe(true);
    }
  });

  it("parses GDELT DOC 2.0 JSON fixture into NewsItems", () => {
    const items = parseGdeltDocJson(gdeltFixture, "2026-12-02T00:00:00.000Z");
    expect(items).toHaveLength(5);
    const first = items[0];
    expect(first.id.startsWith("news:")).toBe(true);
    expect(first.title.length).toBeGreaterThan(0);
    expect(first.publishedAt).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/);
    expect(first.url.startsWith("http")).toBe(true);
  });

  it("deduplicates by canonical URL and normalized title while enriching fields", () => {
    const items: NewsItem[] = [
      {
        id: "news:1",
        title: "Major Grid Outage Hits Region",
        source: "BBC News",
        region: "global",
        publishedAt: "2026-12-02T10:00:00.000Z",
        url: "https://example.com/story/1?utm_source=rss",
      },
      {
        id: "news:2",
        title: "Major Grid Outage Hits Region!",
        source: "GDELT",
        region: "europe",
        publishedAt: "2026-12-02T09:00:00.000Z",
        url: "https://example.com/story/1/",
        imageUrl: "https://example.com/img.jpg",
        summary: "Detailed report.",
      },
      {
        id: "news:3",
        title: "Second Independent Headline",
        source: "NPR",
        region: "north_america",
        publishedAt: "2026-12-02T11:00:00.000Z",
        url: "https://example.com/story/2",
      },
    ];

    const deduped = deduplicateAndSortNews(items);
    expect(deduped).toHaveLength(2);
    expect(deduped[0].title).toBe("Second Independent Headline");
    expect(deduped[1].imageUrl).toBe("https://example.com/img.jpg");
    expect(deduped[1].summary).toBe("Detailed report.");
    expect(deduped[1].region).toBe("europe");
  });

  it("filters by region and paginates with cursor", () => {
    const allFeeds = DEFAULT_NEWS_FEEDS.flatMap((feed) =>
      parseRssFeed(loadFeedFixture(feed.id), feed, "2026-12-02T00:00:00.000Z"),
    );
    const deduped = deduplicateAndSortNews(allFeeds);

    const europePage1 = queryNewsItems(deduped, { region: "europe", limit: 5 });
    expect(europePage1.items.length).toBeGreaterThan(0);
    expect(europePage1.items.every((item) => item.region === "europe")).toBe(true);

    if (europePage1.nextCursor) {
      const europePage2 = queryNewsItems(deduped, {
        region: "europe",
        limit: 5,
        cursor: europePage1.nextCursor,
      });
      expect(europePage2.items.length).toBeGreaterThan(0);
      expect(europePage2.items[0].id).not.toBe(europePage1.items[0].id);
    }

    const globalPage = queryNewsItems(deduped, { region: "global", limit: 10 });
    expect(globalPage.items).toHaveLength(10);
    expect(globalPage.nextCursor).toBe("10");
  });

  it("polls feeds + GDELT into KV and serves /v1/news with ETag and pagination", async () => {
    const kv = makeMockKv();
    const env: Env = { ATLAS_KV: kv };

    const mockFetch: typeof fetch = async (input) => {
      const url = typeof input === "string"
        ? input
        : input instanceof URL
          ? input.toString()
          : input.url;
      if (url.includes("gdeltproject.org")) {
        return new Response(JSON.stringify(gdeltFixture), {
          status: 200,
          headers: { "content-type": "application/json" },
        });
      }
      const matched = DEFAULT_NEWS_FEEDS.find((f) => f.url === url);
      if (!matched) {
        return new Response("Not found", { status: 404 });
      }
      return new Response(loadFeedFixture(matched.id), {
        status: 200,
        headers: { "content-type": "application/xml" },
      });
    };

    await pollNewsToKv(env, mockFetch, new Date("2026-12-02T10:10:00.000Z"));

    const res = await worker.fetch(new Request("https://atlas.example/v1/news?limit=15"), env);
    expect(res.status).toBe(200);
    const etag = res.headers.get("etag");
    expect(etag).toBeTruthy();

    const body = (await res.json()) as NewsResponse;
    expect(body.items).toHaveLength(15);
    expect(body.nextCursor).toBe("15");

    const notModified = await worker.fetch(
      new Request("https://atlas.example/v1/news?limit=15", {
        headers: { "if-none-match": etag ?? "" },
      }),
      env,
    );
    expect(notModified.status).toBe(304);

    const badLimit = await worker.fetch(
      new Request("https://atlas.example/v1/news?limit=0"),
      env,
    );
    expect(badLimit.status).toBe(400);
  });

  it("rotates FIRMS regional bounding boxes across 30-minute slots", () => {
    const boxes = new Set([
      selectFirmsRegionBbox(new Date("2026-12-02T00:20:00.000Z")),
      selectFirmsRegionBbox(new Date("2026-12-02T00:50:00.000Z")),
      selectFirmsRegionBbox(new Date("2026-12-02T01:20:00.000Z")),
      selectFirmsRegionBbox(new Date("2026-12-02T01:50:00.000Z")),
    ]);
    expect(boxes.size).toBe(4);
  });
});
