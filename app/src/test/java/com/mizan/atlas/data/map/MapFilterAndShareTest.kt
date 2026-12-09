package com.mizan.atlas.data.map

import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.map.RelativeTimeStrings
import com.mizan.atlas.ui.map.ShareTextStrings
import com.mizan.atlas.ui.map.formatEventShareText
import com.mizan.atlas.ui.map.formatRelativeAndAbsoluteTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapFilterAndShareTest {
    private val now = 1_700_000_000_000L

    private fun feature(
        id: String,
        layer: String,
        title: String = "Event $id",
        severity: Int = 1,
        ageMs: Long = 60_000L,
        magnitude: Double? = null,
        place: String? = null,
        source: String = "USGS",
        url: String? = "https://example.org/$id",
    ) = MapFeature(
        id = id,
        layer = layer,
        title = title,
        severity = severity,
        timeIso = "2026-12-08T00:00:00Z",
        timeEpochMs = now - ageMs,
        source = source,
        url = url,
        lon = 10.0,
        lat = 20.0,
        depthKm = null,
        magnitude = magnitude,
        place = place,
        tsunami = false,
    )

    @Test
    fun filtersEarthquakesByTimeWindowAndMinMagnitude() {
        val recentSmall = feature(id = "eq-1", layer = "earthquakes", ageMs = 600_000L, magnitude = 2.6)
        val recentBig = feature(id = "eq-2", layer = "earthquakes", ageMs = 600_000L, magnitude = 5.4)
        val oldBig = feature(id = "eq-3", layer = "earthquakes", ageMs = 10_000_000L, magnitude = 6.1)
        val prefs = MapFilterPreferences(
            earthquakeTimeWindow = MapTimeWindow.LAST_HOUR,
            earthquakeMinMagnitude = 4.5,
        )

        val result = filterMapFeatures(listOf(recentSmall, recentBig, oldBig), prefs, now)
        assertEquals(listOf("eq-2"), result.map { it.id })
    }

    @Test
    fun filtersWildfiresDisastersAndConflictIndependentlyByWindow() {
        val recentFire = feature(id = "fire-1", layer = "wildfires", ageMs = 1_800_000L)
        val oldFire = feature(id = "fire-2", layer = "wildfires", ageMs = 200_000_000L)
        val recentDisaster = feature(id = "dis-1", layer = "disasters", ageMs = 40_000_000L)
        val oldDisaster = feature(id = "dis-2", layer = "disasters", ageMs = 900_000_000L)
        val recentConflict = feature(id = "ucdp-1", layer = "conflict", ageMs = 3_000_000L)
        val oldConflict = feature(id = "ucdp-2", layer = "conflict", ageMs = 900_000_000L)
        val alert = feature(id = "wx-1", layer = "weather_alerts", ageMs = 900_000_000L)
        val prefs = MapFilterPreferences(
            wildfireTimeWindow = MapTimeWindow.LAST_DAY,
            disasterTimeWindow = MapTimeWindow.LAST_WEEK,
            conflictTimeWindow = MapTimeWindow.LAST_HOUR,
        )

        val result = filterMapFeatures(
            listOf(recentFire, oldFire, recentDisaster, oldDisaster, recentConflict, oldConflict, alert),
            prefs,
            now,
        )
        assertEquals(listOf("fire-1", "dis-1", "ucdp-1", "wx-1"), result.map { it.id })
    }

    @Test
    fun sortsEventsBySeverityOrTimeAndAppliesSearchQuery() {
        val olderSevere = feature(
            id = "a",
            layer = "earthquakes",
            title = "M 6.8 - Chile",
            severity = 3,
            ageMs = 120_000L,
            place = "Chile",
        )
        val newerModerate = feature(
            id = "b",
            layer = "wildfires",
            title = "Wildfire - Oregon",
            severity = 2,
            ageMs = 30_000L,
            place = "Oregon",
            source = "NASA FIRMS",
        )
        val newestLow = feature(
            id = "c",
            layer = "earthquakes",
            title = "M 3.1 - Chile",
            severity = 1,
            ageMs = 10_000L,
            place = "Chile",
        )

        val bySeverity = queryVisibleEvents(
            listOf(newestLow, newerModerate, olderSevere),
            searchQuery = "",
            sortOrder = EventSortOrder.SEVERITY,
        )
        assertEquals(listOf("a", "b", "c"), bySeverity.map { it.id })

        val byTime = queryVisibleEvents(
            listOf(olderSevere, newerModerate, newestLow),
            searchQuery = "",
            sortOrder = EventSortOrder.TIME,
        )
        assertEquals(listOf("c", "b", "a"), byTime.map { it.id })

        val searched = queryVisibleEvents(
            listOf(olderSevere, newerModerate, newestLow),
            searchQuery = "chile",
            sortOrder = EventSortOrder.SEVERITY,
        )
        assertEquals(listOf("a", "c"), searched.map { it.id })
    }

    @Test
    fun formatsRelativeAndAbsoluteTimeAndLocalizedShareText() {
        val relStrings = RelativeTimeStrings(
            justNow = "just now",
            minutesAgo = { "$it m ago" },
            hoursAgo = { "$it h ago" },
            daysAgo = { "$it d ago" },
        )
        val twoHoursAgoMs = now - 2 * 3_600_000L
        val formattedTime = formatRelativeAndAbsoluteTime(
            timeEpochMs = twoHoursAgoMs,
            timeIso = "2023-11-14T20:13:20Z",
            nowEpochMs = now,
            strings = relStrings,
        )
        assertTrue(formattedTime.startsWith("2 h ago ("))
        assertTrue(formattedTime.endsWith("UTC)"))

        val withUrl = feature(
            id = "eq-9",
            layer = "earthquakes",
            title = "M 5.8 - Tonga",
            severity = 3,
            magnitude = 5.8,
            source = "USGS",
            url = "https://earthquake.usgs.gov/earthquakes/eventpage/eq-9",
        )
        val shareStrings = ShareTextStrings(
            layerLabel = "Earthquakes",
            severityLine = "Severity: S3 • Layer: Earthquakes",
            magnitudeSuffix = " • M5.8",
            timeLine = "Time: $formattedTime",
            sourceLine = "Source: USGS",
            coordinatesLine = "Coordinates: 20.000, 10.000",
        )
        val text = formatEventShareText(withUrl, shareStrings)
        assertTrue(text.contains("M 5.8 - Tonga"))
        assertTrue(text.contains("Severity: S3 • Layer: Earthquakes • M5.8"))
        assertTrue(text.contains("Time: 2 h ago ("))
        assertTrue(text.contains("Source: USGS"))
        assertTrue(text.contains("https://earthquake.usgs.gov/earthquakes/eventpage/eq-9"))

        val withoutUrl = withUrl.copy(url = null)
        val fallbackText = formatEventShareText(withoutUrl, shareStrings)
        assertFalse(fallbackText.contains("https://"))
        assertTrue(fallbackText.contains("Coordinates: 20.000, 10.000"))
    }

    @Test
    fun resolvesHumanLayerLabelsAndFormatsReleaseTimestamp() {
        assertEquals(
            com.mizan.atlas.R.string.layer_weather_alerts,
            com.mizan.atlas.ui.map.resolveLayerLabelRes("weather_alerts"),
        )
        assertEquals(
            com.mizan.atlas.R.string.layer_conflict,
            com.mizan.atlas.ui.map.resolveLayerLabelRes("conflict"),
        )
        assertEquals(null, com.mizan.atlas.ui.map.resolveLayerLabelRes("unknown_layer"))

        val oct15EpochMs = java.time.Instant.parse("2026-10-15T00:00:00Z").toEpochMilli()
        assertEquals(
            "Thu 15 Oct, 00:00 UTC",
            com.mizan.atlas.ui.map.formatAbsoluteUtc(
                timeEpochMs = oct15EpochMs,
                timeIso = "2026-10-15T00:00:00Z",
                locale = java.util.Locale.UK,
                includeIso = false,
            ),
        )
        assertEquals(
            "Thu 15 Oct, 00:00 UTC",
            com.mizan.atlas.ui.map.formatAbsoluteUtc(
                timeEpochMs = 0L,
                timeIso = "2026-10-15T00:00:00Z",
                locale = java.util.Locale.UK,
                includeIso = false,
            ),
        )
    }
}
