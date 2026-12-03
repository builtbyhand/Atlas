package com.mizan.atlas.ui.map

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Color
import android.util.Log
import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.AtlasColors
import com.mizan.atlas.ui.theme.Motion
import com.mizan.atlas.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val MAP_LOG_TAG = "AtlasMap"
private const val STYLE_DARK_URL = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_LIGHT_URL = "https://tiles.openfreemap.org/styles/positron"
private val CLUSTER_TEXT_FONT = arrayOf("Noto Sans Regular")

private const val SOURCE_SELECTED = "atlas-selected-source"
private const val LAYER_SELECTED_PULSE = "atlas-selected-pulse"

private fun sourceId(layer: MapLayer) = "atlas-source-${layer.id}"
private fun unclusteredLayerId(layer: MapLayer) = "atlas-unclustered-${layer.id}"
private fun clusterLayerId(layer: MapLayer, band: Int) = "atlas-cluster-${layer.id}-$band"
private fun clusterCountLayerId(layer: MapLayer) = "atlas-cluster-count-${layer.id}"

private data class LayerVisualSpec(
    val strokeColor: Int,
    val strokeWidth: Float,
    val radiusOffset: Float,
    val baseOpacity: Float,
)

private fun visualSpecFor(layer: MapLayer): LayerVisualSpec = when (layer) {
    MapLayer.EARTHQUAKES -> LayerVisualSpec(AtlasColors.LayerEarthquakeStroke.toArgb(), 1.25f, 0f, 1.0f)
    MapLayer.WILDFIRES -> LayerVisualSpec(AtlasColors.LayerWildfireStroke.toArgb(), 1.75f, -1f, 0.95f)
    MapLayer.DISASTERS -> LayerVisualSpec(AtlasColors.LayerDisasterStroke.toArgb(), 2.25f, 2f, 1.0f)
    MapLayer.WEATHER_ALERTS -> LayerVisualSpec(AtlasColors.LayerWeatherAlertStroke.toArgb(), 1.75f, 1f, 0.8f)
    MapLayer.CONFLICT -> LayerVisualSpec(AtlasColors.LayerConflictStroke.toArgb(), 1.75f, 0.5f, 0.9f)
    MapLayer.OUTAGES -> LayerVisualSpec(AtlasColors.LayerOutageStroke.toArgb(), 1.75f, -0.5f, 0.9f)
}

@Composable
fun MapLibreView(
    enabledLayers: Set<MapLayer>,
    features: List<MapFeature>,
    selectedFeature: MapFeature?,
    initialCamera: CameraState,
    flyToTarget: CameraFlyTarget?,
    resetNorthToken: Int,
    darkTheme: Boolean,
    onFeatureClick: (String) -> Unit,
    onEmptyMapClick: () -> Unit,
    onCameraIdle: (Double, Double, Double, Double, Double) -> Unit,
    onFlyToConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        MapPreviewPlaceholder(featureCount = features.size, modifier = modifier)
        return
    }

    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    val currentOnFeatureClick by rememberUpdatedState(onFeatureClick)
    val currentOnEmptyClick by rememberUpdatedState(onEmptyMapClick)
    val currentOnCameraIdle by rememberUpdatedState(onCameraIdle)
    val currentOnFlyToConsumed by rememberUpdatedState(onFlyToConsumed)
    val currentInitialCamera by rememberUpdatedState(initialCamera)

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context)
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    MapLibreLifecycleEffect(mapView = mapView)

    val styleUrl = if (darkTheme) STYLE_DARK_URL else STYLE_LIGHT_URL
    LaunchedEffect(mapLibreMap, styleUrl) {
        val map = mapLibreMap ?: return@LaunchedEffect
        Log.i(MAP_LOG_TAG, "setStyle start uri=$styleUrl")
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            @Suppress("TooGenericExceptionCaught")
            try {
                ensureAllMapLayers(style)
            } catch (t: Throwable) {
                Log.e(MAP_LOG_TAG, "ensureAllMapLayers failed for uri=${style.uri}", t)
            }
            Log.i(
                MAP_LOG_TAG,
                "Style ready uri=${style.uri} sources=${style.sources.size} layers=${style.layers.size}",
            )
            loadedStyle = style
        }
    }

    MapLibreSourceEffects(
        loadedStyle = loadedStyle,
        enabledLayers = enabledLayers,
        features = features,
        selectedFeature = selectedFeature,
        reducedMotion = reducedMotion,
    )

    MapLibreCameraEffects(
        mapLibreMap = mapLibreMap,
        flyToTarget = flyToTarget,
        resetNorthToken = resetNorthToken,
        reducedMotion = reducedMotion,
        onFlyToConsumed = currentOnFlyToConsumed,
    )

    AndroidView(
        factory = {
            mapView.apply {
                attachDiagnosticListeners(this)
                setOnGenericMotionListener { _, event ->
                    handleScrollWheelZoom(mapLibreMap, event)
                }
                getMapAsync { map ->
                    mapLibreMap = map
                    configureInitialMap(
                        map = map,
                        initialCamera = currentInitialCamera,
                        reducedMotion = reducedMotion,
                        onFeatureClick = { currentOnFeatureClick(it) },
                        onEmptyClick = { currentOnEmptyClick() },
                        onCameraIdle = { lat, lon, zoom, bearing, tilt ->
                            currentOnCameraIdle(lat, lon, zoom, bearing, tilt)
                        },
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    )
}

private fun attachDiagnosticListeners(mapView: MapView) {
    mapView.addOnDidFailLoadingMapListener { errorMessage ->
        Log.e(MAP_LOG_TAG, "onDidFailLoadingMap: $errorMessage")
    }
    mapView.addOnDidFinishLoadingStyleListener {
        Log.i(MAP_LOG_TAG, "onDidFinishLoadingStyle")
    }
    mapView.addOnDidFinishRenderingMapListener { fully ->
        Log.i(MAP_LOG_TAG, "onDidFinishRenderingMap fully=$fully")
    }
    mapView.addOnShaderCompileFailedListener { id, type, defines ->
        Log.e(MAP_LOG_TAG, "onShaderCompileFailed id=$id type=$type defines=$defines")
    }
    mapView.addOnStyleImageMissingListener { id ->
        Log.w(MAP_LOG_TAG, "onStyleImageMissing id=$id")
    }
}

private fun handleScrollWheelZoom(map: MapLibreMap?, event: MotionEvent): Boolean {
    val vScroll = if (map != null && event.action == MotionEvent.ACTION_SCROLL) {
        event.getAxisValue(MotionEvent.AXIS_VSCROLL)
    } else {
        0f
    }
    return if (map != null && vScroll != 0f) {
        map.moveCamera(CameraUpdateFactory.zoomBy(vScroll.toDouble() * 0.75))
        true
    } else {
        false
    }
}

@Composable
private fun MapPreviewPlaceholder(featureCount: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "MapLibre Vector Canvas ($featureCount features)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MapLibreLifecycleEffect(mapView: MapView) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, context, mapView) {
        var created = false
        var destroyed = false

        fun ensureCreated() {
            if (!created && !destroyed) {
                created = true
                mapView.onCreate(null)
            }
        }

        fun destroyOnce() {
            if (!destroyed) {
                destroyed = true
                mapView.onDestroy()
            }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            ensureCreated()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> ensureCreated()
                Lifecycle.Event.ON_START -> {
                    ensureCreated()
                    mapView.onStart()
                }
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> destroyOnce()
                else -> Unit
            }
        }

        val memoryCallbacks = object : ComponentCallbacks2 {
            @Suppress("DEPRECATION")
            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && !destroyed) {
                    mapView.onLowMemory()
                }
            }

            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                if (!destroyed) {
                    mapView.onLowMemory()
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        context.registerComponentCallbacks(memoryCallbacks)
        onDispose {
            context.unregisterComponentCallbacks(memoryCallbacks)
            lifecycleOwner.lifecycle.removeObserver(observer)
            destroyOnce()
        }
    }
}

@Composable
private fun MapLibreSourceEffects(
    loadedStyle: Style?,
    enabledLayers: Set<MapLayer>,
    features: List<MapFeature>,
    selectedFeature: MapFeature?,
    reducedMotion: Boolean,
) {
    var previousEnabled by remember { mutableStateOf<Set<MapLayer>>(emptySet()) }

    LaunchedEffect(loadedStyle, features, enabledLayers) {
        val style = loadedStyle ?: return@LaunchedEffect
        val grouped = features.groupBy { it.layer }
        MapLayer.entries.forEach { layer ->
            val layerFeatures = if (layer in enabledLayers) grouped[layer.id].orEmpty() else emptyList()
            val source = style.getSourceAs<GeoJsonSource>(sourceId(layer))
            source?.setGeoJson(toFeatureCollection(layerFeatures))
            Log.i(
                MAP_LOG_TAG,
                "setGeoJson layer=${layer.id} enabled=${layer in enabledLayers} " +
                    "count=${layerFeatures.size} sourcePresent=${source != null}",
            )
        }
    }

    // Fade in only newly enabled layers, never on background data refreshes.
    LaunchedEffect(loadedStyle, enabledLayers, reducedMotion) {
        val style = loadedStyle ?: return@LaunchedEffect
        val newlyEnabled = enabledLayers - previousEnabled
        previousEnabled = enabledLayers

        (enabledLayers - newlyEnabled).forEach { layer ->
            val spec = visualSpecFor(layer)
            style.getLayerAs<CircleLayer>(unclusteredLayerId(layer))?.setProperties(
                PropertyFactory.circleOpacity(spec.baseOpacity),
                PropertyFactory.circleStrokeOpacity(1f),
            )
        }

        newlyEnabled.forEach { layer ->
            val spec = visualSpecFor(layer)
            val unclustered = style.getLayerAs<CircleLayer>(unclusteredLayerId(layer)) ?: return@forEach
            if (reducedMotion) {
                unclustered.setProperties(
                    PropertyFactory.circleOpacity(spec.baseOpacity),
                    PropertyFactory.circleStrokeOpacity(1f),
                )
            } else {
                launch {
                    val fade = Animatable(0f)
                    val job = launch {
                        snapshotFlow { fade.value }.collectLatest { t ->
                            unclustered.setProperties(
                                PropertyFactory.circleOpacity(spec.baseOpacity * t),
                                PropertyFactory.circleStrokeOpacity(t),
                            )
                        }
                    }
                    try {
                        fade.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = Motion.STANDARD_MS, easing = Motion.standardEasing),
                        )
                    } finally {
                        job.cancel()
                        unclustered.setProperties(
                            PropertyFactory.circleOpacity(spec.baseOpacity),
                            PropertyFactory.circleStrokeOpacity(1f),
                        )
                    }
                }
            }
        }
    }

    MapLibreSelectionPulseEffect(
        loadedStyle = loadedStyle,
        selectedFeature = selectedFeature,
        reducedMotion = reducedMotion,
    )
}

@Composable
private fun MapLibreSelectionPulseEffect(
    loadedStyle: Style?,
    selectedFeature: MapFeature?,
    reducedMotion: Boolean,
) {
    val pulseProgress = remember { Animatable(0f) }

    LaunchedEffect(loadedStyle, selectedFeature, reducedMotion) {
        val style = loadedStyle ?: return@LaunchedEffect
        val selectedSource = style.getSourceAs<GeoJsonSource>(SOURCE_SELECTED) ?: return@LaunchedEffect
        val pulseLayer = style.getLayerAs<CircleLayer>(LAYER_SELECTED_PULSE)
        val fc = if (selectedFeature == null) {
            FeatureCollection.fromFeatures(emptyArray())
        } else {
            FeatureCollection.fromFeatures(arrayOf(toGeoJsonFeature(selectedFeature)))
        }
        selectedSource.setGeoJson(fc)

        if (selectedFeature == null) {
            pulseLayer?.setProperties(PropertyFactory.circleOpacity(0f))
            pulseProgress.snapTo(0f)
            return@LaunchedEffect
        }

        val collectorJob = launch {
            snapshotFlow { pulseProgress.value }.collectLatest { t ->
                pulseLayer?.setProperties(
                    PropertyFactory.circleRadius(12f + (16f * t)),
                    PropertyFactory.circleStrokeOpacity(0.7f * (1f - 0.5f * t)),
                    PropertyFactory.circleOpacity(0.15f),
                )
            }
        }

        if (reducedMotion) {
            pulseProgress.snapTo(1f)
        } else {
            pulseProgress.snapTo(0f)
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = Motion.EMPHASIZED_MS, easing = Motion.standardEasing),
            )
        }
        collectorJob.cancel()
    }
}

@Composable
private fun MapLibreCameraEffects(
    mapLibreMap: MapLibreMap?,
    flyToTarget: CameraFlyTarget?,
    resetNorthToken: Int,
    reducedMotion: Boolean,
    onFlyToConsumed: () -> Unit,
) {
    LaunchedEffect(mapLibreMap, flyToTarget?.token) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val target = flyToTarget ?: return@LaunchedEffect
        val position = CameraPosition.Builder()
            .target(LatLng(target.lat, target.lon))
            .zoom(target.zoom)
            .build()
        val duration = if (reducedMotion) 1 else Motion.EMPHASIZED_MS
        map.animateCamera(CameraUpdateFactory.newCameraPosition(position), duration)
        onFlyToConsumed()
    }

    LaunchedEffect(mapLibreMap, resetNorthToken) {
        if (resetNorthToken == 0) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val north = CameraPosition.Builder(map.cameraPosition).bearing(0.0).tilt(0.0).build()
        val duration = if (reducedMotion) 1 else Motion.STANDARD_MS
        map.easeCamera(CameraUpdateFactory.newCameraPosition(north), duration)
    }
}

private fun configureInitialMap(
    map: MapLibreMap,
    initialCamera: CameraState,
    reducedMotion: Boolean,
    onFeatureClick: (String) -> Unit,
    onEmptyClick: () -> Unit,
    onCameraIdle: (Double, Double, Double, Double, Double) -> Unit,
) {
    map.cameraPosition = CameraPosition.Builder()
        .target(LatLng(initialCamera.lat, initialCamera.lon))
        .zoom(initialCamera.zoom)
        .bearing(initialCamera.bearing)
        .tilt(initialCamera.tilt)
        .build()
    map.addOnCameraIdleListener {
        val pos = map.cameraPosition
        val target = pos.target
        if (target != null) {
            onCameraIdle(target.latitude, target.longitude, pos.zoom, pos.bearing, pos.tilt)
        }
    }
    val queryLayerIds = buildList {
        MapLayer.entries.forEach { layer ->
            add(unclusteredLayerId(layer))
            add(clusterLayerId(layer, 0))
            add(clusterLayerId(layer, 1))
            add(clusterLayerId(layer, 2))
        }
    }.toTypedArray()

    map.addOnMapClickListener { latLng ->
        val screenPoint = map.projection.toScreenLocation(latLng)
        val hits = map.queryRenderedFeatures(screenPoint, *queryLayerIds)
        handleFeatureTap(map, latLng, hits.firstOrNull(), reducedMotion, onFeatureClick, onEmptyClick)
        true
    }
}

private fun handleFeatureTap(
    map: MapLibreMap,
    latLng: LatLng,
    hit: Feature?,
    reducedMotion: Boolean,
    onFeatureClick: (String) -> Unit,
    onEmptyClick: () -> Unit,
) {
    when {
        hit == null -> onEmptyClick()
        hit.hasProperty("point_count") -> {
            val nextZoom = (map.cameraPosition.zoom + 2.0).coerceAtMost(14.0)
            val pos = CameraPosition.Builder().target(latLng).zoom(nextZoom).build()
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(pos),
                if (reducedMotion) 1 else Motion.STANDARD_MS,
            )
        }
        else -> {
            val id = hit.getStringProperty("id")
            if (!id.isNullOrBlank()) {
                onFeatureClick(id)
            }
        }
    }
}

private fun ensureAllMapLayers(style: Style) {
    MapLayer.entries.forEach { layer ->
        val srcId = sourceId(layer)
        if (style.getSource(srcId) == null) {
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
        ensureClusterLayersFor(style, layer, srcId)
        ensureUnclusteredLayerFor(style, layer, srcId)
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
}

private fun ensureClusterLayersFor(style: Style, mapLayer: MapLayer, srcId: String) {
    val spec = visualSpecFor(mapLayer)
    val clusterBands = listOf(
        Triple(50, AtlasColors.Severity3.toArgb(), 22f),
        Triple(10, AtlasColors.Severity2.toArgb(), 18f),
        Triple(0, AtlasColors.DarkPrimary.toArgb(), 15f),
    )

    clusterBands.forEachIndexed { index, (minCount, colorArgb, radius) ->
        val layerId = clusterLayerId(mapLayer, index)
        if (style.getLayer(layerId) == null) {
            val layer = CircleLayer(layerId, srcId)
            layer.setProperties(
                PropertyFactory.circleColor(colorArgb),
                PropertyFactory.circleRadius(radius),
                PropertyFactory.circleStrokeColor(spec.strokeColor),
                PropertyFactory.circleStrokeWidth(spec.strokeWidth),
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

private fun toFeatureCollection(features: List<MapFeature>): FeatureCollection =
    FeatureCollection.fromFeatures(features.map(::toGeoJsonFeature))

private fun toGeoJsonFeature(item: MapFeature): Feature {
    val feature = Feature.fromGeometry(Point.fromLngLat(item.lon, item.lat))
    feature.addStringProperty("id", item.id)
    feature.addNumberProperty("severity", item.severity)
    feature.addStringProperty("title", item.title)
    return feature
}
