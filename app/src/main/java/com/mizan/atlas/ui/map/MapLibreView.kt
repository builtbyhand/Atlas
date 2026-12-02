package com.mizan.atlas.ui.map

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Color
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

private const val STYLE_DARK_URL = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_LIGHT_URL = "https://tiles.openfreemap.org/styles/positron"

private const val SOURCE_EARTHQUAKES = "atlas-earthquakes-source"
private const val SOURCE_SELECTED = "atlas-selected-source"
private const val LAYER_UNCLUSTERED = "atlas-eq-unclustered"
private const val LAYER_CLUSTER_COUNT = "atlas-eq-cluster-count"
private const val LAYER_SELECTED_PULSE = "atlas-eq-selected-pulse"

@Composable
fun MapLibreView(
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
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            ensureEarthquakeLayers(style)
            loadedStyle = style
        }
    }

    MapLibreSourceEffects(
        loadedStyle = loadedStyle,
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

@Composable
private fun MapPreviewPlaceholder(featureCount: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "MapLibre Vector Canvas ($featureCount earthquakes)",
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
    features: List<MapFeature>,
    selectedFeature: MapFeature?,
    reducedMotion: Boolean,
) {
    val pulseProgress = remember { Animatable(0f) }
    val layerFade = remember { Animatable(1f) }

    LaunchedEffect(loadedStyle, features, reducedMotion) {
        val style = loadedStyle ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(SOURCE_EARTHQUAKES)?.setGeoJson(toFeatureCollection(features))
        val unclustered = style.getLayerAs<CircleLayer>(LAYER_UNCLUSTERED) ?: return@LaunchedEffect
        if (reducedMotion) {
            layerFade.snapTo(1f)
            unclustered.setProperties(PropertyFactory.circleOpacity(1f))
        } else {
            layerFade.snapTo(0f)
            val fadeJob = launch {
                snapshotFlow { layerFade.value }.collectLatest { alpha ->
                    unclustered.setProperties(
                        PropertyFactory.circleOpacity(alpha),
                        PropertyFactory.circleStrokeOpacity(alpha),
                    )
                }
            }
            layerFade.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = Motion.STANDARD_MS, easing = Motion.standardEasing),
            )
            fadeJob.cancel()
        }
    }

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
    map.addOnMapClickListener { latLng ->
        val screenPoint = map.projection.toScreenLocation(latLng)
        val hits = map.queryRenderedFeatures(
            screenPoint,
            LAYER_UNCLUSTERED,
            "atlas-eq-cluster-0",
            "atlas-eq-cluster-1",
            "atlas-eq-cluster-2",
        )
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

private fun ensureEarthquakeLayers(style: Style) {
    ensureSources(style)
    ensureClusterLayers(style)
    ensureUnclusteredAndPulseLayers(style)
}

private fun ensureSources(style: Style) {
    if (style.getSource(SOURCE_EARTHQUAKES) == null) {
        style.addSource(
            GeoJsonSource(
                SOURCE_EARTHQUAKES,
                FeatureCollection.fromFeatures(emptyArray()),
                GeoJsonOptions()
                    .withCluster(true)
                    .withClusterMaxZoom(14)
                    .withClusterRadius(50),
            ),
        )
    }
    if (style.getSource(SOURCE_SELECTED) == null) {
        style.addSource(GeoJsonSource(SOURCE_SELECTED, FeatureCollection.fromFeatures(emptyArray())))
    }
}

private fun ensureClusterLayers(style: Style) {
    val clusterBands = listOf(
        Triple(50, AtlasColors.Severity3.toArgb(), 22f),
        Triple(10, AtlasColors.Severity2.toArgb(), 18f),
        Triple(0, AtlasColors.DarkPrimary.toArgb(), 15f),
    )

    clusterBands.forEachIndexed { index, (minCount, colorArgb, radius) ->
        val layerId = "atlas-eq-cluster-$index"
        if (style.getLayer(layerId) == null) {
            val layer = CircleLayer(layerId, SOURCE_EARTHQUAKES)
            layer.setProperties(
                PropertyFactory.circleColor(colorArgb),
                PropertyFactory.circleRadius(radius),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(1.5f),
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

    if (style.getLayer(LAYER_CLUSTER_COUNT) == null) {
        val countLayer = SymbolLayer(LAYER_CLUSTER_COUNT, SOURCE_EARTHQUAKES)
        countLayer.setProperties(
            PropertyFactory.textField(Expression.toString(Expression.get("point_count"))),
            PropertyFactory.textSize(12f),
            PropertyFactory.textColor(Color.WHITE),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true),
        )
        countLayer.setFilter(Expression.has("point_count"))
        style.addLayer(countLayer)
    }
}

private fun ensureUnclusteredAndPulseLayers(style: Style) {
    if (style.getLayer(LAYER_UNCLUSTERED) == null) {
        val unclustered = CircleLayer(LAYER_UNCLUSTERED, SOURCE_EARTHQUAKES)
        unclustered.setFilter(Expression.not(Expression.has("point_count")))
        unclustered.setProperties(
            PropertyFactory.circleColor(
                Expression.match(
                    Expression.get("severity"),
                    Expression.literal(0), Expression.color(AtlasColors.Severity0.toArgb()),
                    Expression.literal(1), Expression.color(AtlasColors.Severity1.toArgb()),
                    Expression.literal(2), Expression.color(AtlasColors.Severity2.toArgb()),
                    Expression.literal(3), Expression.color(AtlasColors.Severity3.toArgb()),
                    Expression.literal(4), Expression.color(AtlasColors.Severity4.toArgb()),
                    Expression.color(AtlasColors.Severity0.toArgb()),
                ),
            ),
            PropertyFactory.circleRadius(
                Expression.match(
                    Expression.get("severity"),
                    Expression.literal(0), Expression.literal(5f),
                    Expression.literal(1), Expression.literal(7f),
                    Expression.literal(2), Expression.literal(9f),
                    Expression.literal(3), Expression.literal(11f),
                    Expression.literal(4), Expression.literal(14f),
                    Expression.literal(6f),
                ),
            ),
            PropertyFactory.circleStrokeColor(Color.WHITE),
            PropertyFactory.circleStrokeWidth(1.25f),
        )
        style.addLayer(unclustered)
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

private fun toFeatureCollection(features: List<MapFeature>): FeatureCollection =
    FeatureCollection.fromFeatures(features.map(::toGeoJsonFeature))

private fun toGeoJsonFeature(item: MapFeature): Feature {
    val feature = Feature.fromGeometry(Point.fromLngLat(item.lon, item.lat))
    feature.addStringProperty("id", item.id)
    feature.addNumberProperty("severity", item.severity)
    feature.addStringProperty("title", item.title)
    return feature
}
