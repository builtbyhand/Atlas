package com.mizan.atlas.data.alerts

import com.mizan.atlas.data.model.MapFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class M10AlertsAndDigestTest {
    private fun event(
        id: String,
        layer: String,
        severity: Int,
        lat: Double,
        lon: Double,
        timeEpochMs: Long = 1_765_000_000_000L,
    ): MapFeature = MapFeature(
        id = id,
        layer = layer,
        title = "Event $id",
        severity = severity,
        timeIso = "2026-12-09T00:00:00Z",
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
    fun boundingBoxContainsAndSerializesAndComputesFromCamera() {
        val europe = AlertPresetRegion.EUROPE.bounds
        assertTrue(europe.contains(48.85, 2.35))
        assertFalse(europe.contains(35.68, 139.69))

        val serialized = europe.serialize()
        assertEquals(europe, AlertBoundingBox.deserialize(serialized))

        val antimeridian = AlertBoundingBox(west = 170.0, south = -30.0, east = -170.0, north = 10.0)
        assertTrue(antimeridian.contains(-18.0, 178.0))
        assertTrue(antimeridian.contains(-18.0, -175.0))
        assertFalse(antimeridian.contains(-18.0, 0.0))

        val fromCam = AlertBoundingBox.fromCamera(lat = 35.0, lon = 139.0, zoom = 6.0)
        assertNotNull(fromCam)
        assertTrue(fromCam.contains(35.0, 139.0))
    }

    @Test
    fun filtersTriggeredAlertsByRegionPresetCustomWorldwideAndIncludesEonetAndConflict() {
        val nowMs = 1_765_000_000_000L
        val tokyoQuake = event("eq:tokyo", "earthquakes", 4, 35.68, 139.69, nowMs)
        val parisStorm = event("eonet:paris", "eonet", 3, 48.85, 2.35, nowMs)
        val yemenConflict = event("ucdp:yemen", "conflict", 3, 15.35, 44.20, nowMs)
        val outageExcluded = event("ioda:1", "outages", 4, 48.85, 2.35, nowMs)
        val flightExcluded = event("flight:1", "flights", 4, 48.85, 2.35, nowMs)
        val all = listOf(tokyoQuake, parisStorm, yemenConflict, outageExcluded, flightExcluded)

        // Empty selection = worldwide (still excludes outages & flights)
        val worldwide = AlertEvaluator.filterTriggeredEvents(
            features = all,
            prefs = AlertPreferences(),
            notifiedIds = emptySet(),
            localHour = 12,
        )
        assertEquals(listOf("eq:tokyo", "eonet:paris", "ucdp:yemen"), worldwide.map { it.id })

        // Selected preset region = Europe only
        val europeOnly = AlertEvaluator.filterTriggeredEvents(
            features = all,
            prefs = AlertPreferences(selectedRegionIds = setOf(AlertPresetRegion.EUROPE.id)),
            notifiedIds = emptySet(),
            localHour = 12,
        )
        assertEquals(listOf("eonet:paris"), europeOnly.map { it.id })

        // Custom region drawn from map around Yemen
        val yemenCustom = AlertBoundingBox.fromCamera(lat = 15.35, lon = 44.20, zoom = 6.0)
        val customMatches = AlertEvaluator.filterTriggeredEvents(
            features = all,
            prefs = AlertPreferences(customRegion = yemenCustom),
            notifiedIds = emptySet(),
            localHour = 12,
        )
        assertEquals(listOf("ucdp:yemen"), customMatches.map { it.id })
    }

    @Test
    fun buildsDailyDigestWithinRegionAndComputesNextInitialDelay() {
        val nowMs = Instant.parse("2026-12-09T10:00:00Z").toEpochMilli()
        val recentTop = event("eq:1", "earthquakes", 4, 48.8, 2.3, nowMs - 3_600_000L)
        val recentSecond = event("eonet:1", "eonet", 3, 52.5, 13.4, nowMs - 7_200_000L)
        val outsideRegion = event("eq:2", "earthquakes", 4, 35.6, 139.7, nowMs - 1_000L)
        val staleOld = event("eq:3", "earthquakes", 4, 48.8, 2.3, nowMs - 30 * 3_600_000L)

        val prefs = AlertPreferences(selectedRegionIds = setOf(AlertPresetRegion.EUROPE.id))
        val digest = DailyDigestBuilder.build(
            features = listOf(recentSecond, recentTop, outsideRegion, staleOld),
            prefs = prefs,
            nowEpochMs = nowMs,
        )

        assertEquals(2, digest.totalMatchingEvents)
        assertEquals(1, digest.countsByLayer[AlertLayer.EARTHQUAKES])
        assertEquals(1, digest.countsByLayer[AlertLayer.EONET])
        assertEquals(listOf("eq:1", "eonet:1"), digest.topEvents.map { it.id })

        // Target 14:30 same day (4.5 hours later)
        val sameDayDelay = DailyDigestBuilder.computeInitialDelayMillis(nowMs, 14, 30, ZoneOffset.UTC)
        assertEquals(4 * 3_600_000L + 30 * 60_000L, sameDayDelay)

        // Target 08:00 already passed today -> 22 hours tomorrow
        val nextDayDelay = DailyDigestBuilder.computeInitialDelayMillis(nowMs, 8, 0, ZoneOffset.UTC)
        assertEquals(22 * 3_600_000L, nextDayDelay)
    }
}
