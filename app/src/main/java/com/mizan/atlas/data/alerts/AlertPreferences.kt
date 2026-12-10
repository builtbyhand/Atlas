package com.mizan.atlas.data.alerts

import com.mizan.atlas.data.model.MapFeature
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.cos
import kotlin.math.pow

enum class AlertLayer(val id: String, val supportsPushAlerts: Boolean = true) {
    EARTHQUAKES("earthquakes", supportsPushAlerts = true),
    WILDFIRES("wildfires", supportsPushAlerts = true),
    DISASTERS("disasters", supportsPushAlerts = true),
    WEATHER_ALERTS("weather_alerts", supportsPushAlerts = true),
    CONFLICT("conflict", supportsPushAlerts = false),
    EONET("eonet", supportsPushAlerts = true),
    ;

    companion object {
        fun fromId(id: String): AlertLayer? =
            entries.firstOrNull { it.id == id }
    }
}

data class AlertBoundingBox(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
) {
    fun contains(lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite()) return false
        val latOk = lat in south..north
        val lonOk = if (west <= east) {
            lon in west..east
        } else {
            lon >= west || lon <= east
        }
        return latOk && lonOk
    }

    fun serialize(): String = "$west,$south,$east,$north"

    companion object {
        fun deserialize(raw: String?): AlertBoundingBox? {
            val coords = raw?.split(",")?.mapNotNull { it.toDoubleOrNull()?.takeIf(Double::isFinite) }.orEmpty()
            return if (coords.size == 4 && coords[1] <= coords[3]) {
                AlertBoundingBox(coords[0], coords[1], coords[2], coords[3])
            } else {
                null
            }
        }

        fun fromVisibleBounds(
            west: Double,
            south: Double,
            east: Double,
            north: Double,
        ): AlertBoundingBox? {
            val finite = west.isFinite() && south.isFinite() && east.isFinite() && north.isFinite()
            val spanLon = kotlin.math.abs(east - west)
            return if (finite && south <= north && spanLon < 360.0) {
                AlertBoundingBox(
                    west = normalizeLon(west),
                    south = south.coerceIn(-90.0, 90.0),
                    east = normalizeLon(east),
                    north = north.coerceIn(-90.0, 90.0),
                )
            } else {
                null
            }
        }

        fun fromCamera(lat: Double, lon: Double, zoom: Double): AlertBoundingBox {
            val spanDeg = (360.0 / 2.0.pow(zoom.coerceIn(0.0, 18.0))).coerceIn(0.5, 160.0)
            val halfLat = (spanDeg * 0.5).coerceAtMost(85.0)
            val lonScale = cos(Math.toRadians(lat.coerceIn(-80.0, 80.0))).coerceAtLeast(0.2)
            val halfLon = (spanDeg * 0.6 / lonScale).coerceAtMost(175.0)
            val south = (lat - halfLat).coerceIn(-85.0, 85.0)
            val north = (lat + halfLat).coerceIn(-85.0, 85.0)
            val west = normalizeLon(lon - halfLon)
            val east = normalizeLon(lon + halfLon)
            return AlertBoundingBox(west, south, east, north)
        }

        private fun normalizeLon(lon: Double): Double {
            var v = lon
            while (v < -180.0) v += 360.0
            while (v > 180.0) v -= 360.0
            return v
        }
    }
}

enum class AlertPresetRegion(
    val id: String,
    val bounds: AlertBoundingBox,
) {
    NORTH_AMERICA("north_america", AlertBoundingBox(-170.0, 15.0, -50.0, 72.0)),
    SOUTH_AMERICA("south_america", AlertBoundingBox(-82.0, -56.0, -34.0, 13.0)),
    EUROPE("europe", AlertBoundingBox(-25.0, 35.0, 45.0, 72.0)),
    MENA("mena", AlertBoundingBox(-18.0, 12.0, 63.0, 42.0)),
    SUB_SAHARAN_AFRICA("africa", AlertBoundingBox(-20.0, -35.0, 52.0, 15.0)),
    SOUTH_CENTRAL_ASIA("south_central_asia", AlertBoundingBox(46.0, 5.0, 97.0, 55.0)),
    EAST_SE_ASIA("east_se_asia", AlertBoundingBox(92.0, -11.0, 150.0, 54.0)),
    OCEANIA("oceania", AlertBoundingBox(110.0, -50.0, 180.0, 0.0)),
    ;

    companion object {
        fun fromId(id: String): AlertPresetRegion? = entries.firstOrNull { it.id == id }
    }
}

data class AlertPreferences(
    val backgroundChecksEnabled: Boolean = true,
    val severityThresholds: Map<AlertLayer, Int> = defaultThresholds(),
    val quietHoursEnabled: Boolean = false,
    val quietStartHourLocal: Int = 22,
    val quietEndHourLocal: Int = 7,
    val selectedRegionIds: Set<String> = emptySet(),
    val customRegion: AlertBoundingBox? = null,
    val dailyDigestEnabled: Boolean = false,
    val dailyDigestHourLocal: Int = 8,
    val dailyDigestMinuteLocal: Int = 0,
) {
    fun thresholdFor(layer: AlertLayer): Int =
        severityThresholds[layer] ?: DEFAULT_THRESHOLD

    fun isWorldwide(): Boolean = selectedRegionIds.isEmpty() && customRegion == null

    fun matchesRegion(lat: Double, lon: Double): Boolean {
        if (isWorldwide()) return true
        val matchesPreset = selectedRegionIds.any { id ->
            AlertPresetRegion.fromId(id)?.bounds?.contains(lat, lon) == true
        }
        val matchesCustom = customRegion?.contains(lat, lon) == true
        return matchesPreset || matchesCustom
    }

    companion object {
        const val DEFAULT_THRESHOLD = 3
        const val MIN_THRESHOLD = 1
        const val MAX_THRESHOLD = 4

        fun defaultThresholds(): Map<AlertLayer, Int> =
            AlertLayer.entries.associateWith { DEFAULT_THRESHOLD }
    }
}

data class DailyDigestSummary(
    val totalMatchingEvents: Int,
    val countsByLayer: Map<AlertLayer, Int>,
    val topEvents: List<MapFeature>,
)

object AlertEvaluator {
    fun localHourFor(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).hour

    fun isWithinQuietHours(prefs: AlertPreferences, localHour: Int): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val start = prefs.quietStartHourLocal.floorMod24()
        val end = prefs.quietEndHourLocal.floorMod24()
        val hour = localHour.floorMod24()
        return if (start == end) {
            false
        } else if (start < end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun isWithinQuietHours(
        prefs: AlertPreferences,
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean = isWithinQuietHours(prefs, localHourFor(epochMs, zoneId))

    fun recencyCutoffMs(layer: AlertLayer): Long = when (layer) {
        AlertLayer.EARTHQUAKES -> 6 * 3_600_000L
        AlertLayer.WEATHER_ALERTS -> 6 * 3_600_000L
        AlertLayer.DISASTERS -> 6 * 3_600_000L
        AlertLayer.WILDFIRES -> 12 * 3_600_000L
        AlertLayer.EONET -> 24 * 3_600_000L
        AlertLayer.CONFLICT -> 0L
    }

    fun filterTriggeredEvents(
        features: List<MapFeature>,
        prefs: AlertPreferences,
        notifiedIds: Set<String>,
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<MapFeature> = filterTriggeredEvents(
        features = features,
        prefs = prefs,
        notifiedIds = notifiedIds,
        localHour = localHourFor(epochMs, zoneId),
        nowEpochMs = epochMs,
    )

    fun filterTriggeredEvents(
        features: List<MapFeature>,
        prefs: AlertPreferences,
        notifiedIds: Set<String>,
        localHour: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<MapFeature> {
        if (!prefs.backgroundChecksEnabled || isWithinQuietHours(prefs, localHour)) {
            return emptyList()
        }
        return features.filter { feature ->
            val layer = AlertLayer.fromId(feature.layer) ?: return@filter false
            val cutoffMs = recencyCutoffMs(layer)
            val isRecent = feature.timeEpochMs > 0L && nowEpochMs - feature.timeEpochMs <= cutoffMs
            layer.supportsPushAlerts &&
                isRecent &&
                feature.severity >= prefs.thresholdFor(layer) &&
                prefs.matchesRegion(feature.lat, feature.lon) &&
                !notifiedIds.contains(feature.id)
        }
    }

    private fun Int.floorMod24(): Int = ((this % 24) + 24) % 24
}

object DailyDigestBuilder {
    private const val DIGEST_LOOKBACK_MS = 24 * 3_600_000L
    private const val MAX_TOP_EVENTS = 3

    fun build(
        features: List<MapFeature>,
        prefs: AlertPreferences,
        nowEpochMs: Long,
    ): DailyDigestSummary {
        val cutoffMs = nowEpochMs - DIGEST_LOOKBACK_MS
        val matching = features.filter { feature ->
            val layer = AlertLayer.fromId(feature.layer) ?: return@filter false
            val recentEnough = feature.timeEpochMs <= 0L || feature.timeEpochMs >= cutoffMs
            recentEnough &&
                feature.severity >= prefs.thresholdFor(layer) &&
                prefs.matchesRegion(feature.lat, feature.lon)
        }
        val countsByLayer = matching
            .mapNotNull { AlertLayer.fromId(it.layer) }
            .groupingBy { it }
            .eachCount()
        val topEvents = matching
            .sortedWith(compareByDescending<MapFeature> { it.severity }.thenByDescending { it.timeEpochMs })
            .take(MAX_TOP_EVENTS)
        return DailyDigestSummary(
            totalMatchingEvents = matching.size,
            countsByLayer = countsByLayer,
            topEvents = topEvents,
        )
    }

    fun computeInitialDelayMillis(
        nowEpochMs: Long,
        targetHourLocal: Int,
        targetMinuteLocal: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
        forceNextDay: Boolean = false,
    ): Long {
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val targetTime = LocalTime.of(targetHourLocal.coerceIn(0, 23), targetMinuteLocal.coerceIn(0, 59))
        var nextRun: ZonedDateTime = if (forceNextDay) {
            nowZoned.plusDays(1).with(targetTime)
        } else {
            nowZoned.with(targetTime)
        }
        if (!nextRun.isAfter(nowZoned)) {
            nextRun = nextRun.plusDays(1)
        }
        return (nextRun.toInstant().toEpochMilli() - nowEpochMs).coerceAtLeast(1_000L)
    }

    fun computeQuietHoursEndDelayMillis(
        prefs: AlertPreferences,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long = computeInitialDelayMillis(
        nowEpochMs = nowEpochMs,
        targetHourLocal = prefs.quietEndHourLocal,
        targetMinuteLocal = 0,
        zoneId = zoneId,
    )
}
