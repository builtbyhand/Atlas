package com.mizan.atlas.data.model

import com.mizan.atlas.R
import com.mizan.atlas.ui.map.resolveLayerLabelRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlightModelsTest {
    @Test
    fun parsesCompactFlightsResponseAndDropsInvalidCoords() {
        val raw = """
            {
              "updatedAt": "2026-12-09T10:00:00Z",
              "source": "adsb.lol",
              "attribution": "Contains information from adsb.lol, which is made available under the ODbL.",
              "count": 2,
              "truncated": false,
              "flights": [
                {
                  "id": "40779a",
                  "lat": 51.4712,
                  "lon": -0.4521,
                  "heading": 284.5,
                  "speedKt": 468.2,
                  "altitudeFt": 34000,
                  "callsign": "BAW117"
                },
                {
                  "id": "406a11",
                  "lat": 51.47,
                  "lon": -0.46,
                  "heading": null,
                  "speedKt": null,
                  "altitudeFt": 0,
                  "callsign": null
                },
                {
                  "id": "bad",
                  "lat": 120.0,
                  "lon": 0.0
                }
              ]
            }
        """.trimIndent()

        val parsed = FlightFeedParser.parseSuccess(raw)
        assertNotNull(parsed)
        assertEquals(2, parsed?.flights?.size)
        assertEquals("BAW117", parsed?.flights?.get(0)?.callsign)
        assertNull(parsed?.flights?.get(1)?.callsign)
        assertEquals(0, parsed?.flights?.get(1)?.altitudeFt)

        val detail = parsed!!.flights[0].toDetailFeature(parsed.updatedAt)
        assertEquals("flight:40779a", detail.id)
        assertEquals("adsb.lol (ODbL)", detail.source)
        assertEquals(R.string.layer_flights, resolveLayerLabelRes("flights"))
    }

    @Test
    fun enforcesHourlyDailyAndCooldownBudgets() {
        val budget = FlightSessionBudget(hourlyLimit = 2, dailyLimit = 3)
        val t0 = 1_700_000_000_000L
        assertTrue(budget.canRequest(t0))
        budget.recordRequest(t0)
        budget.recordRequest(t0 + 10_000L)
        assertFalse(budget.canRequest(t0 + 20_000L)) // hourly limit reached

        val t1h = t0 + 3_600_001L
        assertTrue(budget.canRequest(t1h))
        budget.recordRateLimit(retryAfterSeconds = 120, nowMs = t1h)
        assertFalse(budget.canRequest(t1h + 30_000L))
        assertEquals(90, budget.remainingCooldownSeconds(t1h + 30_000L))
        assertTrue(budget.canRequest(t1h + 120_001L))

        budget.recordRequest(t1h + 120_001L)
        assertFalse(budget.canRequest(t1h + 130_000L)) // daily limit (3) reached

        assertEquals(45, FlightFeedParser.parseRetryAfterSeconds("""{"retryAfterSeconds":90}""", 45))
        assertEquals(90, FlightFeedParser.parseRetryAfterSeconds("""{"retryAfterSeconds":90}""", null))
    }
}
