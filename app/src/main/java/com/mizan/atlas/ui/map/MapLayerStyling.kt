package com.mizan.atlas.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.ui.graphics.toArgb
import com.mizan.atlas.R
import com.mizan.atlas.ui.theme.AtlasColors
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection

internal const val MAP_LOG_TAG = "AtlasMap"
internal const val SOURCE_SELECTED = "atlas-selected-source"
internal const val LAYER_SELECTED_PULSE = "atlas-selected-pulse"
internal const val SOURCE_LONG_PRESS_PIN = "atlas-long-press-source"
internal const val LAYER_LONG_PRESS_PIN = "atlas-long-press-pin"
internal const val IMAGE_AIRCRAFT = "atlas-aircraft-icon"
private val CLUSTER_TEXT_FONT = arrayOf("Noto Sans Regular")

internal fun sourceId(layer: MapLayer) = "atlas-source-${layer.id}"
internal fun unclusteredLayerId(layer: MapLayer) = "atlas-unclustered-${layer.id}"
internal fun clusterLayerId(layer: MapLayer, band: Int) = "atlas-cluster-${layer.id}-$band"
internal fun clusterCountLayerId(layer: MapLayer) = "atlas-cluster-count-${layer.id}"

internal data class LayerVisualSpec(
    val clusterColor: Int,
    val strokeColor: Int,
    val strokeWidth: Float,
    val radiusOffset: Float,
    val baseOpacity: Float,
    val clusterOffset: Pair<Float, Float>,
)

internal fun visualSpecFor(layer: MapLayer): LayerVisualSpec = when (layer) {
    MapLayer.EARTHQUAKES -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerEarthquake.toArgb(),
        strokeColor = AtlasColors.LayerEarthquakeStroke.toArgb(),
        strokeWidth = 2.25f,
        radiusOffset = 0f,
        baseOpacity = 1.0f,
        clusterOffset = 0f to -14f,
    )
    MapLayer.WILDFIRES -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerWildfire.toArgb(),
        strokeColor = AtlasColors.LayerWildfireStroke.toArgb(),
        strokeWidth = 2.25f,
        radiusOffset = -0.5f,
        baseOpacity = 0.95f,
        clusterOffset = 12f to -7f,
    )
    MapLayer.DISASTERS -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerDisaster.toArgb(),
        strokeColor = AtlasColors.LayerDisasterStroke.toArgb(),
        strokeWidth = 2.5f,
        radiusOffset = 2f,
        baseOpacity = 1.0f,
        clusterOffset = 12f to 7f,
    )
    MapLayer.WEATHER_ALERTS -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerWeatherAlert.toArgb(),
        strokeColor = AtlasColors.LayerWeatherAlertStroke.toArgb(),
        strokeWidth = 2.25f,
        radiusOffset = 1f,
        baseOpacity = 0.88f,
        clusterOffset = 0f to 14f,
    )
    MapLayer.CONFLICT -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerConflict.toArgb(),
        strokeColor = AtlasColors.LayerConflictStroke.toArgb(),
        strokeWidth = 2.25f,
        radiusOffset = 0.5f,
        baseOpacity = 0.92f,
        clusterOffset = -12f to 7f,
    )
    MapLayer.OUTAGES -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerOutage.toArgb(),
        strokeColor = AtlasColors.LayerOutageStroke.toArgb(),
        strokeWidth = 2.25f,
        radiusOffset = 0f,
        baseOpacity = 0.92f,
        clusterOffset = -12f to -7f,
    )
    MapLayer.EONET -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerEonet.toArgb(),
        strokeColor = AtlasColors.LayerEonetStroke.toArgb(),
        strokeWidth = 2.25f,
        radiusOffset = 0.5f,
        baseOpacity = 0.94f,
        clusterOffset = -12f to -14f,
    )
    MapLayer.FLIGHTS -> LayerVisualSpec(
        clusterColor = AtlasColors.LayerFlights.toArgb(),
        strokeColor = AtlasColors.LayerFlightsStroke.toArgb(),
        strokeWidth = 1.5f,
        radiusOffset = 0f,
        baseOpacity = 1f,
        clusterOffset = 0f to 0f,
    )
}

internal fun applyBasemapContrast(style: Style, darkTheme: Boolean) {
    if (!darkTheme) {
        listOf("label_country_1", "label_country_2", "label_country_3").forEach { id ->
            style.getLayerAs<SymbolLayer>(id)?.setProperties(
                PropertyFactory.textColor(Color.parseColor("#111827")),
                PropertyFactory.textHaloColor(Color.WHITE),
                PropertyFactory.textHaloWidth(1.5f),
            )
        }
        return
    }

    // OpenFreeMap dark defaults land to rgb(12,12,12) and water to rgb(27,27,29).
    // Deepen water and lift land, borders, and labels so continents and countries read clearly.
    style.getLayerAs<BackgroundLayer>("background")?.setProperties(
        PropertyFactory.backgroundColor(Color.parseColor("#182028")),
    )
    style.getLayerAs<FillLayer>("water")?.setProperties(
        PropertyFactory.fillColor(Color.parseColor("#0A1118")),
    )
    style.getLayerAs<LineLayer>("waterway")?.setProperties(
        PropertyFactory.lineColor(Color.parseColor("#101D2A")),
    )
    listOf("landcover_ice_shelf", "landcover_glacier", "landuse_residential", "landuse_park").forEach { id ->
        style.getLayerAs<FillLayer>(id)?.setProperties(
            PropertyFactory.fillColor(Color.parseColor("#1E2832")),
        )
    }
    listOf("boundary_country_z0-4", "boundary_country_z5-").forEach { id ->
        style.getLayerAs<LineLayer>(id)?.setProperties(
            PropertyFactory.lineColor(Color.parseColor("#4D5F70")),
        )
    }
    style.getLayerAs<LineLayer>("boundary_state")?.setProperties(
        PropertyFactory.lineColor(Color.parseColor("#354352")),
    )
    listOf("place_country_major", "place_country_minor", "place_country_other").forEach { id ->
        style.getLayerAs<SymbolLayer>(id)?.setProperties(
            PropertyFactory.textColor(Color.parseColor("#D5DEE8")),
            PropertyFactory.textHaloColor(Color.parseColor("#0A1118")),
            PropertyFactory.textHaloWidth(1.6f),
        )
    }
    listOf("place_state", "place_city_large", "place_city", "place_town").forEach { id ->
        style.getLayerAs<SymbolLayer>(id)?.setProperties(
            PropertyFactory.textColor(Color.parseColor("#A7B4C2")),
            PropertyFactory.textHaloColor(Color.parseColor("#0E141B")),
            PropertyFactory.textHaloWidth(1.2f),
        )
    }
    style.getLayerAs<SymbolLayer>("water_name")?.setProperties(
        PropertyFactory.textColor(Color.parseColor("#6E88A3")),
        PropertyFactory.textHaloColor(Color.parseColor("#0A1118")),
        PropertyFactory.textHaloWidth(1.2f),
    )
}

internal fun ensureAllMapLayers(style: Style, context: Context) {
    ensureAircraftImage(style, context)
    MapLayer.entries.forEach { layer ->
        val srcId = sourceId(layer)
        if (style.getSource(srcId) == null) {
            if (layer == MapLayer.FLIGHTS) {
                style.addSource(GeoJsonSource(srcId, FeatureCollection.fromFeatures(emptyArray())))
            } else {
                style.addSource(
                    GeoJsonSource(
                        srcId,
                        FeatureCollection.fromFeatures(emptyArray()),
                        GeoJsonOptions()
                            .withCluster(true)
                            .withClusterMaxZoom(14)
                            .withClusterRadius(50),
                    ),
                )
            }
        }
        if (layer == MapLayer.FLIGHTS) {
            ensureFlightsSymbolLayer(style, srcId)
        } else {
            ensureClusterLayersFor(style, layer, srcId)
            ensureUnclusteredLayerFor(style, layer, srcId)
        }
    }

    if (style.getSource(SOURCE_SELECTED) == null) {
        style.addSource(GeoJsonSource(SOURCE_SELECTED, FeatureCollection.fromFeatures(emptyArray())))
    }
    if (style.getLayer(LAYER_SELECTED_PULSE) == null) {
        val pulse = CircleLayer(LAYER_SELECTED_PULSE, SOURCE_SELECTED)
        pulse.setProperties(
            PropertyFactory.circleColor(AtlasColors.DarkPrimary.toArgb()),
            PropertyFactory.circleOpacity(0f),
            PropertyFactory.circleStrokeColor(AtlasColors.DarkPrimary.toArgb()),
            PropertyFactory.circleStrokeWidth(2f),
            PropertyFactory.circleRadius(12f),
        )
        style.addLayer(pulse)
    }

    if (style.getSource(SOURCE_LONG_PRESS_PIN) == null) {
        style.addSource(GeoJsonSource(SOURCE_LONG_PRESS_PIN, FeatureCollection.fromFeatures(emptyArray())))
    }
    if (style.getLayer(LAYER_LONG_PRESS_PIN) == null) {
        val pin = CircleLayer(LAYER_LONG_PRESS_PIN, SOURCE_LONG_PRESS_PIN)
        pin.setProperties(
            PropertyFactory.circleColor(AtlasColors.DarkPrimary.toArgb()),
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleStrokeColor(Color.WHITE),
            PropertyFactory.circleStrokeWidth(2.5f),
        )
        style.addLayer(pin)
    }
}

private fun ensureClusterLayersFor(style: Style, mapLayer: MapLayer, srcId: String) {
    val spec = visualSpecFor(mapLayer)
    val clusterTranslate = arrayOf(spec.clusterOffset.first, spec.clusterOffset.second)
    val clusterBands = listOf(50 to 22f, 10 to 18f, 0 to 15f)

    clusterBands.forEachIndexed { index, (minCount, radius) ->
        val layerId = clusterLayerId(mapLayer, index)
        if (style.getLayer(layerId) == null) {
            val layer = CircleLayer(layerId, srcId)
            layer.setProperties(
                PropertyFactory.circleColor(spec.clusterColor),
                PropertyFactory.circleRadius(radius),
                PropertyFactory.circleStrokeColor(Color.parseColor("#0B0E11")),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleTranslate(clusterTranslate),
            )
            val pointCount = Expression.toNumber(Expression.get("point_count"))
            val filter = if (index == 0) {
                Expression.all(Expression.has("point_count"), Expression.gte(pointCount, Expression.literal(minCount)))
            } else {
                val upper = clusterBands[index - 1].first
                Expression.all(
                    Expression.has("point_count"),
                    Expression.gte(pointCount, Expression.literal(minCount)),
                    Expression.lt(pointCount, Expression.literal(upper)),
                )
            }
            layer.setFilter(filter)
            style.addLayer(layer)
        }
    }

    val countId = clusterCountLayerId(mapLayer)
    if (style.getLayer(countId) == null) {
        val countLayer = SymbolLayer(countId, srcId)
        countLayer.setProperties(
            PropertyFactory.textField(Expression.toString(Expression.get("point_count"))),
            PropertyFactory.textFont(CLUSTER_TEXT_FONT),
            PropertyFactory.textSize(12f),
            PropertyFactory.textColor(Color.WHITE),
            PropertyFactory.textHaloColor(Color.parseColor("#0B0E11")),
            PropertyFactory.textHaloWidth(1.2f),
            PropertyFactory.textTranslate(clusterTranslate),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true),
        )
        countLayer.setFilter(Expression.has("point_count"))
        style.addLayer(countLayer)
    }
}

private fun ensureUnclusteredLayerFor(style: Style, mapLayer: MapLayer, srcId: String) {
    val layerId = unclusteredLayerId(mapLayer)
    if (style.getLayer(layerId) != null) return

    val spec = visualSpecFor(mapLayer)
    val unclustered = CircleLayer(layerId, srcId)
    unclustered.setFilter(Expression.not(Expression.has("point_count")))
    // Apply safe visible defaults first so an expression failure cannot fall back to invisible black dots.
    unclustered.setProperties(
        PropertyFactory.circleColor(AtlasColors.DarkPrimary.toArgb()),
        PropertyFactory.circleRadius(6f),
        PropertyFactory.circleOpacity(spec.baseOpacity),
        PropertyFactory.circleStrokeColor(spec.strokeColor),
        PropertyFactory.circleStrokeWidth(spec.strokeWidth),
    )

    val safeSeverity = Expression.coalesce(
        Expression.toNumber(Expression.get("severity")),
        Expression.literal(0),
    )
    @Suppress("TooGenericExceptionCaught")
    try {
        unclustered.setProperties(
            PropertyFactory.circleColor(
                Expression.step(
                    safeSeverity,
                    Expression.color(AtlasColors.Severity0.toArgb()),
                    Expression.stop(1, Expression.color(AtlasColors.Severity1.toArgb())),
                    Expression.stop(2, Expression.color(AtlasColors.Severity2.toArgb())),
                    Expression.stop(3, Expression.color(AtlasColors.Severity3.toArgb())),
                    Expression.stop(4, Expression.color(AtlasColors.Severity4.toArgb())),
                ),
            ),
            PropertyFactory.circleRadius(
                Expression.step(
                    safeSeverity,
                    Expression.literal((5f + spec.radiusOffset).coerceAtLeast(3f)),
                    Expression.stop(1, Expression.literal((7f + spec.radiusOffset).coerceAtLeast(4f))),
                    Expression.stop(2, Expression.literal((9f + spec.radiusOffset).coerceAtLeast(5f))),
                    Expression.stop(3, Expression.literal((11f + spec.radiusOffset).coerceAtLeast(6f))),
                    Expression.stop(4, Expression.literal((14f + spec.radiusOffset).coerceAtLeast(8f))),
                ),
            ),
        )
    } catch (t: Throwable) {
        Log.e(MAP_LOG_TAG, "Failed to apply severity step expressions on $layerId", t)
    }
    style.addLayer(unclustered)
}

private fun ensureAircraftImage(style: Style, context: Context) {
    if (style.getImage(IMAGE_AIRCRAFT) != null) return
    val drawable = AppCompatResources.getDrawable(context, R.drawable.ic_aircraft) ?: return
    val width = drawable.intrinsicWidth.coerceAtLeast(24)
    val height = drawable.intrinsicHeight.coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    style.addImage(IMAGE_AIRCRAFT, bitmap)
}

private fun ensureFlightsSymbolLayer(style: Style, srcId: String) {
    val layerId = unclusteredLayerId(MapLayer.FLIGHTS)
    if (style.getLayer(layerId) != null) return
    val flightsLayer = SymbolLayer(layerId, srcId)
    flightsLayer.setProperties(
        PropertyFactory.iconImage(IMAGE_AIRCRAFT),
        PropertyFactory.iconSize(0.95f),
        PropertyFactory.iconRotate(
            Expression.coalesce(
                Expression.toNumber(Expression.get("heading")),
                Expression.literal(0f),
            ),
        ),
        PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true),
    )
    style.addLayer(flightsLayer)
}
