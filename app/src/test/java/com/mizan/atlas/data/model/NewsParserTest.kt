package com.mizan.atlas.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsParserTest {

    @Test
    fun parseNewsResponse_extractsValidItemsAndCursor() {
        val json = """
            {
              "items": [
                {
                  "id": "news:abc123",
                  "title": "Subsea cable repair dispatched",
                  "source": "BBC News",
                  "region": "europe",
                  "publishedAt": "2026-12-02T10:00:00.000Z",
                  "url": "https://www.bbc.com/news/world-europe-123",
                  "imageUrl": "https://ichef.bbci.co.uk/news/1024/test.jpg",
                  "summary": "Repair vessel deployed."
                },
                {
                  "id": "news:skip",
                  "title": "",
                  "source": "Empty",
                  "region": "global",
                  "publishedAt": "2026-12-02T09:00:00.000Z",
                  "url": "https://example.com"
                }
              ],
              "nextCursor": "30"
            }
        """.trimIndent()

        val page = NewsParser.parseNewsResponse(json)
        assertEquals(1, page.items.size)
        assertEquals("30", page.nextCursor)

        val item = page.items.first()
        assertEquals("news:abc123", item.id)
        assertEquals("BBC News", item.source)
        assertEquals("europe", item.region)
        assertTrue(item.publishedAtEpochMs > 0L)
        assertEquals("https://ichef.bbci.co.uk/news/1024/test.jpg", item.imageUrl)
        assertEquals("Repair vessel deployed.", item.summary)
    }

    @Test
    fun parseNewsResponse_handlesMissingOptionalFields() {
        val json = """
            {
              "items": [
                {
                  "id": "news:minimal",
                  "title": "Minimal headline",
                  "source": "",
                  "region": "",
                  "publishedAt": "invalid-date",
                  "url": "https://example.org/story"
                }
              ]
            }
        """.trimIndent()

        val page = NewsParser.parseNewsResponse(json)
        assertEquals(1, page.items.size)
        assertNull(page.nextCursor)
        val item = page.items.first()
        assertEquals("Atlas", item.source)
        assertEquals("global", item.region)
        assertEquals(0L, item.publishedAtEpochMs)
        assertNull(item.imageUrl)
        assertNull(item.summary)
    }

    @Test
    fun newsRegionFromCode_fallsBackToGlobal() {
        assertEquals(NewsRegion.MENA, NewsRegion.fromCode("mena"))
        assertEquals(NewsRegion.GLOBAL, NewsRegion.fromCode("unknown"))
        assertEquals(NewsRegion.GLOBAL, NewsRegion.fromCode(null))
    }
}
