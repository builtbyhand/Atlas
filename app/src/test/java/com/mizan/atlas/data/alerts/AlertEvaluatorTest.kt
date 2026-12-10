package com.mizan.atlas.data.alerts

import com.mizan.atlas.data.model.MapFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class AlertEvaluatorTest {

    @Test
    fun isWithinQuietHours_handlesOvernightAndSameDayRanges() {
        val overnight = AlertPreferences(
            quietHoursEnabled = true,
            quietStartHourLocal = 22,
            quietEndHourLocal = 7,
        )
        assertTrue(AlertEvaluator.isWithinQuietHours(overnight, 22))
        assertTrue(AlertEvaluator.isWithinQuietHours(overnight, 2))
        assertFalse(AlertEvaluator.isWithinQuietHours(overnight, 7))
        assertFalse(AlertEvaluator.isWithinQuietHours(overnight, 14))

        val sameDay = AlertPreferences(
            quietHoursEnabled = true,
            quietStartHourLocal = 9,
            quietEndHourLocal = 17,
        )
        assertTrue(AlertEvaluator.isWithinQuietHours(sameDay, 12))
        assertFalse(AlertEvaluator.isWithinQuietHours(sameDay, 20))
    }

    @Test
    fun isWithinQuietHours_respectsDeviceTimezoneAndOvernightWrap() {
        val prefs = AlertPreferences(
            quietHoursEnabled = true,
            quietStartHourLocal = 22,
            quietEndHourLocal = 6,
        )
        // 17:30 UTC == 23:00 Asia/Kolkata (+05:30) -> inside 22:00..06:00 local quiet hours
        // 17:30 UTC == 12:30 America/New_York (-05:00) -> outside 22:00..06:00 local quiet hours
        val instantMs = Instant.parse("2026-12-02T17:30:00Z").toEpochMilli()
        assertTrue(
            AlertEvaluator.isWithinQuietHours(
                prefs = prefs,
                epochMs = instantMs,
                zoneId = ZoneId.of("Asia/Kolkata"),
            ),
        )
        assertFalse(
            AlertEvaluator.isWithinQuietHours(
                prefs = prefs,
                epochMs = instantMs,
                zoneId = ZoneId.of("America/New_York"),
            ),
        )

        // 01:00 UTC == 20:00 America/New_York (outside), 06:30 Asia/Kolkata (outside), 01:00 UTC (inside)
        val earlyUtcMs = Instant.parse("2026-12-02T01:00:00Z").toEpochMilli()
        assertTrue(
            AlertEvaluator.isWithinQuietHours(
                prefs = prefs,
                epochMs = earlyUtcMs,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertFalse(
            AlertEvaluator.isWithinQuietHours(
                prefs = prefs,
                epochMs = earlyUtcMs,
                zoneId = ZoneId.of("America/New_York"),
            ),
        )
    }

    @Test
    fun filterTriggeredEvents_filtersByPerLayerSeverityThresholds() {
        val prefs = AlertPreferences(
            backgroundChecksEnabled = true,
            severityThresholds = mapOf(
                AlertLayer.EARTHQUAKES to 3,
                AlertLayer.WILDFIRES to 4,
                AlertLayer.DISASTERS to 2,
                AlertLayer.WEATHER_ALERTS to 3,
            ),
            quietHoursEnabled = false,
        )
        val features = listOf(
            sampleFeature("eq:s2", AlertLayer.EARTHQUAKES.id, severity = 2),
            sampleFeature("eq:s3", AlertLayer.EARTHQUAKES.id, severity = 3),
            sampleFeature("wf:s3", AlertLayer.WILDFIRES.id, severity = 3),
            sampleFeature("wf:s4", AlertLayer.WILDFIRES.id, severity = 4),
            sampleFeature("dis:s2", AlertLayer.DISASTERS.id, severity = 2),
            sampleFeature("wx:s2", AlertLayer.WEATHER_ALERTS.id, severity = 2),
            sampleFeature("wx:s4", AlertLayer.WEATHER_ALERTS.id, severity = 4),
            sampleFeature("unknown:s4", "outages", severity = 4),
        )

        val result = AlertEvaluator.filterTriggeredEvents(
            features = features,
            prefs = prefs,
            notifiedIds = emptySet(),
            localHour = 12,
            nowEpochMs = 1_764_672_000_000L + 60_000L,
        )
        assertEquals(
            listOf("eq:s3", "wf:s4", "dis:s2", "wx:s4"),
            result.map { it.id },
        )
    }

    @Test
    fun filterTriggeredEvents_deduplicatesAlreadyNotifiedEvents() {
        val prefs = AlertPreferences(
            backgroundChecksEnabled = true,
            severityThresholds = mapOf(AlertLayer.EARTHQUAKES to 2),
            quietHoursEnabled = false,
        )
        val features = listOf(
            sampleFeature("eq:seen1", AlertLayer.EARTHQUAKES.id, severity = 4),
            sampleFeature("eq:new1", AlertLayer.EARTHQUAKES.id, severity = 3),
            sampleFeature("eq:seen2", AlertLayer.EARTHQUAKES.id, severity = 2),
            sampleFeature("eq:new2", AlertLayer.EARTHQUAKES.id, severity = 4),
        )

        val result = AlertEvaluator.filterTriggeredEvents(
            features = features,
            prefs = prefs,
            notifiedIds = setOf("eq:seen1", "eq:seen2"),
            epochMs = Instant.parse("2026-12-02T12:00:00Z").toEpochMilli(),
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(listOf("eq:new1", "eq:new2"), result.map { it.id })
    }

    private fun sampleFeature(id: String, layer: String, severity: Int): MapFeature = MapFeature(
        id = id,
        layer = layer,
        title = "Event $id",
        severity = severity,
        timeEpochMs = Instant.parse("2026-12-02T10:00:00.000Z").toEpochMilli(),
        timeIso = "2026-12-02T10:00:00.000Z",
        source = "USGS",
        url = null,
        lat = 0.0,
        lon = 0.0,
        magnitude = null,
        depthKm = null,
        place = null,
        tsunami = false,
    )
}
