package com.mizan.atlas.data.alerts

import com.mizan.atlas.data.model.MapFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEvaluatorTest {

    @Test
    fun isWithinQuietHours_handlesOvernightAndSameDayRanges() {
        val overnight = AlertPreferences(
            quietHoursEnabled = true,
            quietStartHourUtc = 22,
            quietEndHourUtc = 7,
        )
        assertTrue(AlertEvaluator.isWithinQuietHours(overnight, 22))
        assertTrue(AlertEvaluator.isWithinQuietHours(overnight, 2))
        assertFalse(AlertEvaluator.isWithinQuietHours(overnight, 7))
        assertFalse(AlertEvaluator.isWithinQuietHours(overnight, 14))

        val sameDay = AlertPreferences(
            quietHoursEnabled = true,
            quietStartHourUtc = 9,
            quietEndHourUtc = 17,
        )
        assertTrue(AlertEvaluator.isWithinQuietHours(sameDay, 12))
        assertFalse(AlertEvaluator.isWithinQuietHours(sameDay, 20))
    }

    @Test
    fun filterTriggeredEvents_respectsThresholdsDeduplicationAndQuietHours() {
        val prefs = AlertPreferences(
            backgroundChecksEnabled = true,
            severityThresholds = mapOf(
                AlertLayer.EARTHQUAKES to 3,
                AlertLayer.WILDFIRES to 4,
                AlertLayer.DISASTERS to 3,
                AlertLayer.WEATHER_ALERTS to 2,
            ),
            quietHoursEnabled = true,
            quietStartHourUtc = 22,
            quietEndHourUtc = 6,
        )
        val features = listOf(
            sampleFeature("eq:low", AlertLayer.EARTHQUAKES.id, severity = 2),
            sampleFeature("eq:high", AlertLayer.EARTHQUAKES.id, severity = 3),
            sampleFeature("eq:seen", AlertLayer.EARTHQUAKES.id, severity = 4),
            sampleFeature("wf:med", AlertLayer.WILDFIRES.id, severity = 3),
        )

        val quietResult = AlertEvaluator.filterTriggeredEvents(
            features = features,
            prefs = prefs,
            notifiedIds = setOf("eq:seen"),
            utcHour = 23,
        )
        assertTrue(quietResult.isEmpty())

        val activeResult = AlertEvaluator.filterTriggeredEvents(
            features = features,
            prefs = prefs,
            notifiedIds = setOf("eq:seen"),
            utcHour = 12,
        )
        assertEquals(listOf("eq:high"), activeResult.map { it.id })
    }

    private fun sampleFeature(id: String, layer: String, severity: Int): MapFeature = MapFeature(
        id = id,
        layer = layer,
        title = "Event $id",
        severity = severity,
        timeEpochMs = 1_764_672_000_000L,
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
