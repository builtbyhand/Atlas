package com.mizan.atlas.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mizan.atlas.data.model.MapFeature

@Entity(
    tableName = "layer_features",
    indices = [Index(value = ["layer", "timeEpochMs"])],
)
data class LayerFeatureEntity(
    @PrimaryKey val id: String,
    val layer: String,
    val title: String,
    val severity: Int,
    val timeIso: String,
    val timeEpochMs: Long,
    val source: String,
    val url: String?,
    val lon: Double,
    val lat: Double,
    val depthKm: Double?,
    val magnitude: Double?,
    val place: String?,
    val tsunami: Boolean,
    val datasetVersion: String? = null,
) {
    fun toDomain(): MapFeature = MapFeature(
        id = id,
        layer = layer,
        title = title,
        severity = severity,
        timeIso = timeIso,
        timeEpochMs = timeEpochMs,
        source = source,
        url = url,
        lon = lon,
        lat = lat,
        depthKm = depthKm,
        magnitude = magnitude,
        place = place,
        tsunami = tsunami,
        datasetVersion = datasetVersion,
    )

    companion object {
        fun fromDomain(feature: MapFeature): LayerFeatureEntity = LayerFeatureEntity(
            id = feature.id,
            layer = feature.layer,
            title = feature.title,
            severity = feature.severity,
            timeIso = feature.timeIso,
            timeEpochMs = feature.timeEpochMs,
            source = feature.source,
            url = feature.url,
            lon = feature.lon,
            lat = feature.lat,
            depthKm = feature.depthKm,
            magnitude = feature.magnitude,
            place = feature.place,
            tsunami = feature.tsunami,
            datasetVersion = feature.datasetVersion,
        )
    }
}
