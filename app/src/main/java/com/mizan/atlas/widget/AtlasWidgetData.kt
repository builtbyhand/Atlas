package com.mizan.atlas.widget

import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.model.MapFeature
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun interface WidgetUpdater {
    suspend fun updateAll()
}

data class RelativeTimeStrings(
    val justNow: String,
    val minutesAgo: (Int) -> String,
    val hoursAgo: (Int) -> String,
)

data class WidgetEventItem(
    val id: String,
    val layer: String,
    val title: String,
    val severity: Int,
    val timeEpochMs: Long,
)

data class AtlasWidgetState(
    val events: List<WidgetEventItem>,
    val totalCachedCount: Int,
    val lastUpdatedEpochMs: Long?,
    val isWorldwide: Boolean,
    val selectedRegionCount: Int,
    val hasCustomRegion: Boolean,
    val dataSaverEnabled: Boolean,
)

object AtlasWidgetDataBuilder {
    const val RECENCY_CUTOFF_MS = 24 * 3_600_000L
    const val MAX_EVENTS = 3
    const val EVENTS_DEEP_LINK_URI = "atlas://events"

    private val EXCLUDED_LAYERS = setOf("flights")

    fun eventDeepLinkUri(eventId: String): String =
        "atlas://event/${URLEncoder.encode(eventId, Charsets.UTF_8.name())}"

    fun build(
        features: List<MapFeature>,
        lastUpdatedEpochMs: Long?,
        prefs: AlertPreferences,
        dataSaverEnabled: Boolean,
        nowEpochMs: Long,
    ): AtlasWidgetState {
        val cutoffMs = nowEpochMs - RECENCY_CUTOFF_MS
        val filtered = features
            .asSequence()
            .filter { it.layer !in EXCLUDED_LAYERS }
            .filter { it.timeEpochMs > 0L && it.timeEpochMs >= cutoffMs }
            .filter { prefs.matchesRegion(it.lat, it.lon) }
            .sortedWith(compareByDescending<MapFeature> { it.severity }.thenByDescending { it.timeEpochMs })
            .take(MAX_EVENTS)
            .map {
                WidgetEventItem(
                    id = it.id,
                    layer = it.layer,
                    title = it.title,
                    severity = it.severity.coerceIn(0, 4),
                    timeEpochMs = it.timeEpochMs,
                )
            }
            .toList()

        return AtlasWidgetState(
            events = filtered,
            totalCachedCount = features.size,
            lastUpdatedEpochMs = lastUpdatedEpochMs,
            isWorldwide = prefs.isWorldwide(),
            selectedRegionCount = prefs.selectedRegionIds.size,
            hasCustomRegion = prefs.customRegion != null,
            dataSaverEnabled = dataSaverEnabled,
        )
    }

    fun formatRelativeAge(
        epochMs: Long,
        nowEpochMs: Long,
        strings: RelativeTimeStrings,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (epochMs <= 0L) return ""
        val diffMs = nowEpochMs - epochMs
        return when {
            diffMs < 0L -> DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
                .withZone(zoneId)
                .format(Instant.ofEpochMilli(epochMs))
            diffMs < 60_000L -> strings.justNow
            diffMs < 3_600_000L -> strings.minutesAgo((diffMs / 60_000L).toInt())
            diffMs < 86_400_000L -> strings.hoursAgo((diffMs / 3_600_000L).toInt())
            else -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
                .withZone(zoneId)
                .format(Instant.ofEpochMilli(epochMs))
        }
    }
}
