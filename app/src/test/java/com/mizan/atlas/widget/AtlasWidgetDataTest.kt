package com.mizan.atlas.widget

import com.mizan.atlas.data.alerts.AlertBoundingBox
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.alerts.AlertPresetRegion
import com.mizan.atlas.data.model.MapFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class AtlasWidgetDataTest {
    private fun event(
        id: String,
        layer: String,
        severity: Int,
        lat: Double,
        lon: Double,
        timeEpochMs: Long,
    ): MapFeature = MapFeature(
        id = id,
        layer = layer,
        title = "Title $id",
        severity = severity,
        timeIso = "2026-12-10T00:00:00Z",
        timeEpochMs = timeEpochMs,
        source = "TEST",
        url = null,
        lon = lon,
        lat = lat,
        depthKm = null,
        magnitude = null,
        place = null,
        tsunami = false,
    )

    @Test
    fun selectsRecentEventsBySeverityThenRecencyRespectingRegionsAndExcludingFlights() {
        val nowMs = Instant.parse("2026-12-10T12:00:00Z").toEpochMilli()
        val stale = event("eq:stale", "earthquakes", 4, 48.8, 2.3, nowMs - 25 * 3_600_000L)
        val flight = event("flight:1", "flights", 4, 48.8, 2.3, nowMs - 1_000L)
        val euTop = event("eq:eu1", "earthquakes", 4, 48.8, 2.3, nowMs - 2 * 3_600_000L)
        val euSecond = event("eonet:eu2", "eonet", 3, 52.5, 13.4, nowMs - 3_600_000L)
        val euThird = event("dis:eu3", "disasters", 2, 41.9, 12.5, nowMs - 5_000L)
        val euFourth = event("wx:eu4", "weather_alerts", 1, 40.4, -3.7, nowMs - 5_000L)
        val outside = event("eq:tokyo", "earthquakes", 4, 35.6, 139.7, nowMs - 1_000L)

        val prefs = AlertPreferences(selectedRegionIds = setOf(AlertPresetRegion.EUROPE.id))
        val state = AtlasWidgetDataBuilder.build(
            features = listOf(stale, flight, euFourth, euThird, euSecond, euTop, outside),
            lastUpdatedEpochMs = nowMs - 600_000L,
            prefs = prefs,
            dataSaverEnabled = true,
            nowEpochMs = nowMs,
        )

        assertEquals(listOf("eq:eu1", "eonet:eu2", "dis:eu3"), state.events.map { it.id })
        assertFalse(state.isWorldwide)
        assertEquals(1, state.selectedRegionCount)
        assertTrue(state.dataSaverEnabled)
        assertEquals(nowMs - 600_000L, state.lastUpdatedEpochMs)

        // Custom region works too
        val customState = AtlasWidgetDataBuilder.build(
            features = listOf(euTop, outside),
            lastUpdatedEpochMs = nowMs,
            prefs = AlertPreferences(customRegion = AlertBoundingBox(135.0, 30.0, 145.0, 40.0)),
            dataSaverEnabled = false,
            nowEpochMs = nowMs,
        )
        assertEquals(listOf("eq:tokyo"), customState.events.map { it.id })
        assertTrue(customState.hasCustomRegion)
    }

    @Test
    fun formatsRelativeAgeAcrossIntervals() {
        val nowMs = Instant.parse("2026-12-10T12:00:00Z").toEpochMilli()
        val strings = RelativeTimeStrings(
            justNow = "just now",
            minutesAgo = { mins -> if (mins == 1) "1 min ago" else "${mins} mins ago" },
            hoursAgo = { hours -> if (hours == 1) "1 hr ago" else "${hours} hrs ago" },
        )
        assertEquals(
            "just now",
            AtlasWidgetDataBuilder.formatRelativeAge(nowMs - 20_000L, nowMs, strings, ZoneOffset.UTC),
        )
        assertEquals(
            "1 min ago",
            AtlasWidgetDataBuilder.formatRelativeAge(nowMs - 60_000L, nowMs, strings, ZoneOffset.UTC),
        )
        assertEquals(
            "15 mins ago",
            AtlasWidgetDataBuilder.formatRelativeAge(nowMs - 15 * 60_000L, nowMs, strings, ZoneOffset.UTC),
        )
        assertEquals(
            "1 hr ago",
            AtlasWidgetDataBuilder.formatRelativeAge(nowMs - 3_600_000L, nowMs, strings, ZoneOffset.UTC),
        )
        assertEquals(
            "3 hrs ago",
            AtlasWidgetDataBuilder.formatRelativeAge(nowMs - 3 * 3_600_000L, nowMs, strings, ZoneOffset.UTC),
        )
        assertEquals(
            "9 Dec",
            AtlasWidgetDataBuilder.formatRelativeAge(nowMs - 26 * 3_600_000L, nowMs, strings, ZoneOffset.UTC),
        )
        assertEquals("", AtlasWidgetDataBuilder.formatRelativeAge(0L, nowMs, strings, ZoneOffset.UTC))
    }

    @Test
    fun eventDeepLinkUriProducesUniqueUrisPerEventId() {
        val eqUri = AtlasWidgetDataBuilder.eventDeepLinkUri("eq:us7000abc")
        val eonetUri = AtlasWidgetDataBuilder.eventDeepLinkUri("eonet:EONET_6400/1")
        assertNotEquals(eqUri, eonetUri)
        assertNotEquals(eqUri, AtlasWidgetDataBuilder.EVENTS_DEEP_LINK_URI)
        assertTrue(eqUri.startsWith("atlas://event/"))
        assertTrue(eonetUri.startsWith("atlas://event/"))
    }
}
