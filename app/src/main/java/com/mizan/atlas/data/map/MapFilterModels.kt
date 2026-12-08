package com.mizan.atlas.data.map

import com.mizan.atlas.data.model.MapFeature

enum class MapTimeWindow(val code: String, val durationMs: Long?) {
    LAST_HOUR("1h", 3_600_000L),
    LAST_DAY("24h", 86_400_000L),
    LAST_WEEK("7d", 604_800_000L),
    ALL("all", null),
    ;

    companion object {
        fun fromCode(code: String?): MapTimeWindow =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ALL
    }
}

enum class EventSortOrder(val code: String) {
    SEVERITY("severity"),
    TIME("time"),
}

sealed interface MapFilterAction {
    data class SetEarthquakeWindow(val window: MapTimeWindow) : MapFilterAction
    data class SetEarthquakeMinMag(val minMagnitude: Double) : MapFilterAction
    data class SetWildfireWindow(val window: MapTimeWindow) : MapFilterAction
    data class SetDisasterWindow(val window: MapTimeWindow) : MapFilterAction
    data class SetEonetWindow(val window: MapTimeWindow) : MapFilterAction
    data class SetConflictWindow(val window: MapTimeWindow) : MapFilterAction
    data object Reset : MapFilterAction
}

data class MapFilterPreferences(
    val earthquakeTimeWindow: MapTimeWindow = MapTimeWindow.ALL,
    val earthquakeMinMagnitude: Double = 0.0,
    val wildfireTimeWindow: MapTimeWindow = MapTimeWindow.ALL,
    val disasterTimeWindow: MapTimeWindow = MapTimeWindow.ALL,
    val eonetTimeWindow: MapTimeWindow = MapTimeWindow.ALL,
    val conflictTimeWindow: MapTimeWindow = MapTimeWindow.ALL,
) {
    val hasActiveFilters: Boolean
        get() = earthquakeTimeWindow != MapTimeWindow.ALL ||
            earthquakeMinMagnitude > 0.0 ||
            wildfireTimeWindow != MapTimeWindow.ALL ||
            disasterTimeWindow != MapTimeWindow.ALL ||
            eonetTimeWindow != MapTimeWindow.ALL ||
            conflictTimeWindow != MapTimeWindow.ALL

    companion object {
        val MAGNITUDE_OPTIONS = listOf(0.0, 2.5, 4.5, 6.0)
    }
}

fun filterMapFeatures(
    features: List<MapFeature>,
    prefs: MapFilterPreferences,
    nowEpochMs: Long = System.currentTimeMillis(),
): List<MapFeature> {
    if (!prefs.hasActiveFilters) return features
    return features.filter { feature -> matchesLayerFilter(feature, prefs, nowEpochMs) }
}

private fun matchesLayerFilter(
    feature: MapFeature,
    prefs: MapFilterPreferences,
    nowEpochMs: Long,
): Boolean = when (feature.layer) {
    "earthquakes" -> withinWindow(feature.timeEpochMs, prefs.earthquakeTimeWindow, nowEpochMs) &&
        (feature.magnitude ?: 0.0) >= prefs.earthquakeMinMagnitude
    "wildfires" -> withinWindow(feature.timeEpochMs, prefs.wildfireTimeWindow, nowEpochMs)
    "disasters" -> withinWindow(feature.timeEpochMs, prefs.disasterTimeWindow, nowEpochMs)
    "eonet" -> withinWindow(feature.timeEpochMs, prefs.eonetTimeWindow, nowEpochMs)
    "conflict" -> withinWindow(feature.timeEpochMs, prefs.conflictTimeWindow, nowEpochMs)
    else -> true
}

private fun withinWindow(
    timeEpochMs: Long,
    window: MapTimeWindow,
    nowEpochMs: Long,
): Boolean {
    val duration = window.durationMs
    return duration == null || timeEpochMs <= 0L || timeEpochMs >= nowEpochMs - duration
}

fun queryVisibleEvents(
    features: List<MapFeature>,
    searchQuery: String,
    sortOrder: EventSortOrder,
): List<MapFeature> {
    val q = searchQuery.trim().lowercase()
    val filtered = if (q.isEmpty()) {
        features
    } else {
        features.filter { item ->
            item.title.lowercase().contains(q) ||
                item.source.lowercase().contains(q) ||
                item.layer.lowercase().contains(q) ||
                (item.place?.lowercase()?.contains(q) == true)
        }
    }
    val comparator = when (sortOrder) {
        EventSortOrder.SEVERITY -> compareByDescending<MapFeature> { it.severity }
            .thenByDescending { it.timeEpochMs }
        EventSortOrder.TIME -> compareByDescending<MapFeature> { it.timeEpochMs }
            .thenByDescending { it.severity }
    }
    return filtered.sortedWith(comparator)
}
