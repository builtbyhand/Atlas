package com.mizan.atlas.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class AtlasFeatureCollectionDto(
    val type: String = "FeatureCollection",
    val maxFeatures: Int = 5000,
    val truncated: Boolean = false,
    val features: List<AtlasFeatureDto> = emptyList(),
)

@Serializable
data class AtlasFeatureDto(
    val type: String = "Feature",
    val geometry: PointGeometryDto? = null,
    val properties: AtlasFeaturePropertiesDto? = null,
)

@Serializable
data class PointGeometryDto(
    val type: String = "Point",
    val coordinates: List<Double> = emptyList(),
)

@Serializable
data class AtlasFeaturePropertiesDto(
    val id: String? = null,
    val layer: String? = null,
    val title: String? = null,
    val severity: Int? = null,
    val time: String? = null,
    val source: String? = null,
    val url: String? = null,
    val meta: JsonObject? = null,
)

@Serializable
data class ManifestResponseDto(
    val generatedAt: String = "",
    val layers: List<LayerStatusDto> = emptyList(),
)

@Serializable
data class LayerStatusDto(
    val id: String = "",
    val updatedAt: String? = null,
    val count: Int = 0,
    val ttlSeconds: Int = 300,
)

data class MapFeature(
    val id: String,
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
)

object AtlasGeoJsonParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseAtlasFeatureCollection(rawJson: String): List<MapFeature> {
        val dto = runCatching {
            json.decodeFromString(AtlasFeatureCollectionDto.serializer(), rawJson)
        }.getOrNull() ?: return emptyList()

        return dto.features.mapNotNull(::toMapFeature)
    }

    private fun toMapFeature(feature: AtlasFeatureDto): MapFeature? {
        val point = extractValidPoint(feature.geometry)
        val props = feature.properties
        val id = props?.id?.takeIf { it.isNotBlank() }

        return if (point == null || id == null) {
            null
        } else {
            val meta = props.meta
            val mag = meta?.get("mag")?.jsonPrimitiveOrNull()?.doubleOrNull
            val depth = point.third ?: meta?.get("depthKm")?.jsonPrimitiveOrNull()?.doubleOrNull
            val timeIso = props.time.orEmpty()

            MapFeature(
                id = id,
                layer = props.layer ?: "earthquakes",
                title = props.title?.takeIf { it.isNotBlank() } ?: "Earthquake",
                severity = (props.severity ?: 0).coerceIn(0, 4),
                timeIso = timeIso,
                timeEpochMs = parseIsoToEpochMs(timeIso),
                source = props.source ?: "USGS",
                url = props.url,
                lon = point.first,
                lat = point.second,
                depthKm = depth,
                magnitude = mag,
                place = meta?.get("place")?.jsonPrimitiveOrNull()?.content
                    ?: meta?.get("categoryTitle")?.jsonPrimitiveOrNull()?.content
                    ?: meta?.get("sourceHeadline")?.jsonPrimitiveOrNull()?.content,
                tsunami = meta?.get("tsunami")?.jsonPrimitiveOrNull()?.booleanOrNull ?: false,
                datasetVersion = meta?.get("datasetVersion")?.jsonPrimitiveOrNull()?.content,
            )
        }
    }

    private fun extractValidPoint(geometry: PointGeometryDto?): Triple<Double, Double, Double?>? {
        val coords = geometry?.coordinates.orEmpty()
        val lon = coords.getOrNull(0)?.takeIf { it.isFinite() }
        val lat = coords.getOrNull(1)?.takeIf { it.isFinite() }
        return if (geometry?.type == "Point" && lon != null && lat != null) {
            Triple(lon, lat, coords.getOrNull(2)?.takeIf { it.isFinite() })
        } else {
            null
        }
    }

    private fun JsonElement.jsonPrimitiveOrNull() = runCatching { jsonPrimitive }.getOrNull()

    private fun parseIsoToEpochMs(iso: String): Long =
        runCatching { java.time.Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)
}
