package com.mizan.atlas.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MarketsParserTest {

    @Test
    fun parseMarketsResponse_extractsSeriesAndPoints() {
        val json = """
            {
              "updatedAt": "2026-12-02T15:05:00.000Z",
              "series": [
                {
                  "symbol": "USD/EUR",
                  "name": "USD / Euro",
                  "category": "fx",
                  "price": 0.92,
                  "changePercent": 1.1,
                  "updatedAt": "2026-12-02T16:00:00.000Z",
                  "points": [0.91, 0.92]
                },
                {
                  "symbol": "SP500",
                  "name": "S&P 500 Index",
                  "category": "index",
                  "price": 7800.0,
                  "changePercent": -0.25,
                  "updatedAt": "2026-12-02T00:00:00.000Z",
                  "points": [7820.0, 7800.0]
                }
              ]
            }
        """.trimIndent()

        val snapshot = MarketsParser.parseMarketsResponse(json)
        assertEquals("2026-12-02T15:05:00.000Z", snapshot.updatedAt)
        assertEquals(2, snapshot.series.size)
        assertEquals(MarketCategory.FX, snapshot.series[0].category)
        assertEquals(listOf(0.91, 0.92), snapshot.series[0].points)
        assertEquals(MarketCategory.INDEX, snapshot.series[1].category)
    }
}
