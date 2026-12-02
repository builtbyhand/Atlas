package com.mizan.atlas.data.alerts

import com.mizan.atlas.data.model.MapFeature

enum class AlertLayer(val id: String) {
    EARTHQUAKES("earthquakes"),
    WILDFIRES("wildfires"),
    DISASTERS("disasters"),
    WEATHER_ALERTS("weather_alerts"),
    ;

    companion object {
        fun fromId(id: String): AlertLayer? =
            entries.firstOrNull { it.id == id }
    }
}

data class AlertPreferences(
    val backgroundChecksEnabled: Boolean = true,
    val severityThresholds: Map<AlertLayer, Int> = defaultThresholds(),
    val quietHoursEnabled: Boolean = false,
    val quietStartHourUtc: Int = 22,
    val quietEndHourUtc: Int = 7,
) {
    fun thresholdFor(layer: AlertLayer): Int =
        severityThresholds[layer] ?: DEFAULT_THRESHOLD

    companion object {
        const val DEFAULT_THRESHOLD = 3
        const val MIN_THRESHOLD = 1
        const val MAX_THRESHOLD = 4

        fun defaultThresholds(): Map<AlertLayer, Int> =
            AlertLayer.entries.associateWith { DEFAULT_THRESHOLD }
    }
}

object AlertEvaluator {
    fun isWithinQuietHours(prefs: AlertPreferences, utcHour: Int): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val start = prefs.quietStartHourUtc.floorMod24()
        val end = prefs.quietEndHourUtc.floorMod24()
        val hour = utcHour.floorMod24()
        return if (start == end) {
            false
        } else if (start < end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun filterTriggeredEvents(
        features: List<MapFeature>,
        prefs: AlertPreferences,
        notifiedIds: Set<String>,
        utcHour: Int,
    ): List<MapFeature> {
        if (!prefs.backgroundChecksEnabled || isWithinQuietHours(prefs, utcHour)) {
            return emptyList()
        }
        return features.filter { feature ->
            val layer = AlertLayer.fromId(feature.layer) ?: return@filter false
            feature.severity >= prefs.thresholdFor(layer) && !notifiedIds.contains(feature.id)
        }
    }

    private fun Int.floorMod24(): Int = ((this % 24) + 24) % 24
}
