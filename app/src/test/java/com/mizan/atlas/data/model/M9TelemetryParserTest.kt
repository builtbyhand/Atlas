package com.mizan.atlas.data.model

import com.mizan.atlas.R
import com.mizan.atlas.data.settings.UnitsPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class M9TelemetryParserTest {

    @Test
    fun parsesEonetGeoJsonWithCategoryAndSeverityBounds() {
        val raw = """
            {
              "type": "FeatureCollection",
              "maxFeatures": 5000,
              "truncated": false,
              "features": [
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [174.1, -10.7] },
                  "properties": {
                    "id": "eonet:EONET_26868",
                    "layer": "eonet",
                    "title": "Tropical Cyclone Xavier",
                    "severity": 3,
                    "time": "2026-12-04T00:00:00Z",
                    "source": "NASA EONET",
                    "url": "https://eonet.gsfc.nasa.gov/api/v3/events/EONET_26868",
                    "meta": { "categoryId": "severeStorms", "categoryTitle": "Severe Storms" }
                  }
                }
              ]
            }
        """.trimIndent()

        val features = AtlasGeoJsonParser.parseAtlasFeatureCollection(raw)
        assertEquals(1, features.size)
        assertEquals("eonet", features[0].layer)
        assertEquals(3, features[0].severity)
        assertEquals("Severe Storms", features[0].place)
    }

    @Test
    fun parsesConflictGeoJsonWithSourceHeadlineInPlace() {
        val raw = """
            {
              "type": "FeatureCollection",
              "maxFeatures": 5000,
              "truncated": false,
              "features": [
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [49.605, 14.76] },
                  "properties": {
                    "id": "ucdp:101",
                    "layer": "conflict",
                    "title": "Armed conflict event, Yemen: 2 deaths",
                    "severity": 2,
                    "time": "2026-10-05T00:00:00Z",
                    "source": "UCDP",
                    "url": "https://ucdp.uu.se/",
                    "meta": {
                      "country": "Yemen",
                      "violenceType": "Armed conflict event",
                      "fatalitiesBest": 2,
                      "sourceHeadline": "Detailed conflict report headline",
                      "datasetVersion": "26.0.10"
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val features = AtlasGeoJsonParser.parseAtlasFeatureCollection(raw)
        assertEquals(1, features.size)
        assertEquals("conflict", features[0].layer)
        assertEquals("Armed conflict event, Yemen: 2 deaths", features[0].title)
        assertEquals("Detailed conflict report headline", features[0].place)
        assertEquals("26.0.10", features[0].datasetVersion)
    }

    @Test
    fun parsesSpaceWeatherAndTsunamiPayloads() {
        val swJson = """
            {
              "updatedAt": "2026-12-08T04:20:00Z",
              "source": "NOAA SWPC",
              "currentKp": { "value": 2.67, "timeTag": "2026-12-08T03:00:00", "status": "estimated" },
              "scales": {
                "g": { "scale": 1, "text": "minor" },
                "s": { "scale": 0, "text": "none" },
                "r": { "scale": 0, "text": "none" }
              },
              "forecast": {
                "kpNext": [{ "timeTag": "2026-12-08T06:00:00", "kp": 3.0 }],
                "days": [{ "date": "2026-12-09", "gScale": 1, "gText": "minor", "rMinorProb": 20 }]
              }
            }
        """.trimIndent()
        val sw = M9TelemetryParser.parseSpaceWeather(swJson)
        assertNotNull(sw)
        assertEquals(2.67, sw?.currentKp?.value ?: 0.0, 0.01)
        assertEquals(1, sw?.scales?.g?.scale)
        assertEquals(1, sw?.forecast?.days?.size)

        val emptyTsunami = M9TelemetryParser.parseTsunami(
            """{"updatedAt":"2026-12-08T04:15:00Z","source":"NOAA Tsunami Warning Centers","messages":[]}""",
        )
        assertNotNull(emptyTsunami)
        assertTrue(emptyTsunami?.messages?.isEmpty() == true)
    }

    @Test
    fun parsesPointWeatherAndFormatsUnits() {
        val raw = """
            {
              "latitude": 35.7,
              "longitude": 139.7,
              "units": "metric",
              "source": "Open-Meteo",
              "attribution": "Weather data by Open-Meteo.com (CC BY 4.0)",
              "current": {
                "time": "2026-12-08T04:15",
                "temperature": 19.7,
                "apparentTemperature": 18.9,
                "humidity": 62,
                "windSpeed": 9.9,
                "weatherCode": 0,
                "temperatureUnit": "°C",
                "windSpeedUnit": "km/h"
              },
              "daily": [
                { "date": "2026-12-08", "tempMax": 19.8, "tempMin": 10.8, "precipProbMax": 69, "weatherCode": 53 }
              ]
            }
        """.trimIndent()

        val weather = M9TelemetryParser.parsePointWeather(raw)
        assertNotNull(weather)
        assertEquals(19.7, weather?.current?.temperature ?: 0.0, 0.01)
        assertEquals(1, weather?.daily?.size)

        assertEquals("19.7 °C", formatPointTemperature(19.7, UnitsPreference.METRIC))
        assertEquals("67.5 °F", formatPointTemperature(67.5, UnitsPreference.IMPERIAL))
        assertEquals("9.9 km/h", formatPointWindSpeed(9.9, UnitsPreference.METRIC))
        assertEquals("6.2 mph", formatPointWindSpeed(6.2, UnitsPreference.IMPERIAL))
        assertEquals(R.string.weather_code_clear, weatherCodeLabelRes(0))
        assertEquals(R.string.weather_code_rain, weatherCodeLabelRes(61))

        assertEquals("Wed 9 Dec", formatShortLocalDate("2026-12-09", Locale.UK, includeIso = false))
        assertEquals(
            "Wed 9 Dec (2026-12-09)",
            formatShortLocalDate("2026-12-09", Locale.UK, includeIso = true),
        )
        assertEquals(
            "Tue 8 Dec, 04:15 UTC",
            formatReadableIsoDateTime("2026-12-08T04:15:00Z", Locale.UK, includeIso = false),
        )
        assertEquals(
            "October 2026",
            com.mizan.atlas.ui.map.formatUcdpReleaseMonthYear("26.0.10", Locale.UK),
        )
    }
}
