package com.mizan.atlas.data.alerts

import com.mizan.atlas.data.model.MapFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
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

        // Realistic MapLibre visibleRegion.latLngBounds (Mediterranean viewport)
        val medBounds = AlertBoundingBox.fromVisibleBounds(
            west = -5.5,
            south = 34.8,
            east = 18.2,
            north = 44.6,
        )
        assertNotNull(medBounds)
        assertTrue(medBounds!!.contains(41.9028, 12.4964)) // Rome inside
        assertFalse(medBounds.contains(51.5074, -0.1278)) // London outside

        // Bounds spanning >= 360° (zoomed far out) are treated as worldwide (null)
        assertEquals(null, AlertBoundingBox.fromVisibleBounds(-200.0, -60.0, 200.0, 60.0))
        assertEquals(null, AlertBoundingBox.fromVisibleBounds(-180.0, -60.0, 180.0, 60.0))

        // Bounds beyond ±180° with span < 360° wrap cleanly across the antimeridian
        val westWrap = AlertBoundingBox.fromVisibleBounds(-190.0, -25.0, -160.0, 25.0)
        assertNotNull(westWrap)
        assertTrue(westWrap!!.contains(0.0, 175.0))
        assertTrue(westWrap.contains(0.0, -170.0))
        assertFalse(westWrap.contains(0.0, 0.0))

        val eastWrap = AlertBoundingBox.fromVisibleBounds(170.0, -25.0, 195.0, 25.0)
        assertNotNull(eastWrap)
        assertTrue(eastWrap!!.contains(0.0, 178.0))
        assertTrue(eastWrap.contains(0.0, -170.0))
        assertFalse(eastWrap.contains(0.0, 0.0))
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

        // Empty selection = worldwide (still excludes outages, flights, and digest-only conflict)
        val worldwide = AlertEvaluator.filterTriggeredEvents(
            features = all,
            prefs = AlertPreferences(),
            notifiedIds = emptySet(),
            localHour = 12,
            nowEpochMs = nowMs + 60_000L,
        )
        assertEquals(listOf("eq:tokyo", "eonet:paris"), worldwide.map { it.id })

        // Recency cutoffs: >6h earthquake and >24h EONET are dropped from push alerts
        val staleQuake = event("eq:stale", "earthquakes", 4, 35.68, 139.69, nowMs - 7 * 3_600_000L)
        val staleEonet = event("eonet:stale", "eonet", 4, 48.85, 2.35, nowMs - 25 * 3_600_000L)
        val recentResult = AlertEvaluator.filterTriggeredEvents(
            features = listOf(tokyoQuake, staleQuake, parisStorm, staleEonet, yemenConflict),
            prefs = AlertPreferences(),
            notifiedIds = emptySet(),
            localHour = 12,
            nowEpochMs = nowMs,
        )
        assertEquals(listOf("eq:tokyo", "eonet:paris"), recentResult.map { it.id })

        // Selected preset region = Europe only
        val europeOnly = AlertEvaluator.filterTriggeredEvents(
            features = all,
            prefs = AlertPreferences(selectedRegionIds = setOf(AlertPresetRegion.EUROPE.id)),
            notifiedIds = emptySet(),
            localHour = 12,
            nowEpochMs = nowMs + 60_000L,
        )
        assertEquals(listOf("eonet:paris"), europeOnly.map { it.id })

        // Custom region drawn from map around Paris
        val parisCustom = AlertBoundingBox.fromVisibleBounds(west = 0.5, south = 47.0, east = 4.5, north = 50.0)!!
        val customMatches = AlertEvaluator.filterTriggeredEvents(
            features = all,
            prefs = AlertPreferences(customRegion = parisCustom),
            notifiedIds = emptySet(),
            localHour = 12,
            nowEpochMs = nowMs + 60_000L,
        )
        assertEquals(listOf("eonet:paris"), customMatches.map { it.id })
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

        // DST spring-forward (America/New_York, 2026-03-08: 02:00 -> 03:00): 01:30 -> 08:00 is 5h 30m
        val nyZone = ZoneId.of("America/New_York")
        val springBefore = Instant.parse("2026-03-08T06:30:00Z").toEpochMilli() // 01:30 EST
        val springDelay = DailyDigestBuilder.computeInitialDelayMillis(springBefore, 8, 0, nyZone)
        assertEquals(5 * 3_600_000L + 30 * 60_000L, springDelay)

        // DST fall-back (America/New_York, 2026-11-01: 02:00 -> 01:00): 00:30 -> 08:00 is 8h 30m
        val fallBefore = Instant.parse("2026-11-01T04:30:00Z").toEpochMilli() // 00:30 EDT
        val fallDelay = DailyDigestBuilder.computeInitialDelayMillis(fallBefore, 8, 0, nyZone)
        assertEquals(8 * 3_600_000L + 30 * 60_000L, fallDelay)

        // Quiet hours deferral: at 23:00 UTC with quiet hours 22..07, delay 8h to 07:00 UTC
        val quietNow = Instant.parse("2026-12-09T23:00:00Z").toEpochMilli()
        val quietPrefs = AlertPreferences(quietHoursEnabled = true, quietStartHourLocal = 22, quietEndHourLocal = 7)
        assertEquals(
            8 * 3_600_000L,
            DailyDigestBuilder.computeQuietHoursEndDelayMillis(quietPrefs, quietNow, ZoneOffset.UTC),
        )

        // After a deferred post at 07:00 UTC with target 08:00 UTC, forceNextDay=true schedules tomorrow 08:00 (25h),
        // preventing a duplicate digest 1h later on the same calendar day.
        val afterQuietEnd = Instant.parse("2026-12-10T07:00:00Z").toEpochMilli()
        assertEquals(
            25 * 3_600_000L,
            DailyDigestBuilder.computeInitialDelayMillis(afterQuietEnd, 8, 0, ZoneOffset.UTC, forceNextDay = true),
        )
    }
}
