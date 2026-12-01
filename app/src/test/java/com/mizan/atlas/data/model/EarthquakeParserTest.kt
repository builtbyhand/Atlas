package com.mizan.atlas.data.model

import com.mizan.atlas.ui.map.formatFreshnessLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EarthquakeParserTest {
    @Test
    fun parsesAtlasFeatureCollectionAndHandlesNullableFields() {
        val raw = """
            {
              "type": "FeatureCollection",
              "maxFeatures": 5000,
              "truncated": false,
              "features": [
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.4886, 0.1998, 186.324] },
                  "properties": {
                    "id": "usgs:us6000uetj",
                    "layer": "earthquakes",
                    "title": "M 4.8 - 179 km WSW of Gorontalo, Indonesia",
                    "severity": 2,
                    "time": "2026-12-01T12:11:37.000Z",
                    "source": "USGS",
                    "url": "https://earthquake.usgs.gov/earthquakes/eventpage/us6000uetj",
                    "meta": { "mag": 4.8, "depthKm": 186.324, "place": "179 km WSW of Gorontalo, Indonesia", "tsunami": false }
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [-155.181, 58.245] },
                  "properties": {
                    "id": "usgs:aka2026xtxprs",
                    "layer": "earthquakes",
                    "title": "",
                    "severity": 99,
                    "time": "invalid-date",
                    "source": "USGS",
                    "url": null,
                    "meta": null
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Polygon", "coordinates": [] },
                  "properties": { "id": "ignored" }
                }
              ]
            }
        """.trimIndent()

        val features = AtlasGeoJsonParser.parseAtlasFeatureCollection(raw)
        assertEquals(2, features.size)

        val first = features[0]
        assertEquals("usgs:us6000uetj", first.id)
        assertEquals(2, first.severity)
        assertEquals(4.8, first.magnitude!!, 0.001)
        assertEquals(186.324, first.depthKm!!, 0.001)
        assertTrue(first.timeEpochMs > 0L)

        val second = features[1]
        assertEquals(4, second.severity)
        assertEquals("Earthquake", second.title)
        assertEquals(0L, second.timeEpochMs)
        assertNull(second.magnitude)
        assertNull(second.depthKm)
    }

    @Test
    fun malformedJsonReturnsEmptyList() {
        assertTrue(AtlasGeoJsonParser.parseAtlasFeatureCollection("{not-json").isEmpty())
    }

    @Test
    fun formatsFreshnessLabelsCorrectly() {
        val now = 1_700_000_000_000L
        assertEquals("Updated just now", formatFreshnessLabel(now - 10_000L, now))
        assertEquals("Updated 5 min ago", formatFreshnessLabel(now - 5 * 60_000L, now))
        assertEquals("Updated 2h ago", formatFreshnessLabel(now - 2 * 3_600_000L, now))
    }
}
