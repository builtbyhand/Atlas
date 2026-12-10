package com.mizan.atlas.ui.map

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Bitmap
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mizan.atlas.data.alerts.AlertBoundingBox
import com.mizan.atlas.data.model.CompactFlight
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.Motion
import com.mizan.atlas.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val STYLE_DARK_URL = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_LIGHT_URL = "https://tiles.openfreemap.org/styles/positron"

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
    onClusterMembersClick: (List<String>) -> Unit = {},
    onMapLongClick: (Double, Double) -> Unit = { _, _ -> },
    longPressPin: Pair<Double, Double>? = null,
    flights: List<CompactFlight> = emptyList(),
    snapshotRequestToken: Int = 0,
    onSnapshotCaptured: (Bitmap) -> Unit = {},
    onVisibleBoundsIdle: (AlertBoundingBox?) -> Unit = {},
) {
    if (LocalInspectionMode.current) {
        MapPreviewPlaceholder(featureCount = features.size, modifier = modifier)
        return
    }

    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    val coroutineScope = rememberCoroutineScope()
    val currentOnFeatureClick by rememberUpdatedState(onFeatureClick)
    val currentOnClusterMembersClick by rememberUpdatedState(onClusterMembersClick)
    val currentOnEmptyClick by rememberUpdatedState(onEmptyMapClick)
    val currentOnCameraIdle by rememberUpdatedState(onCameraIdle)
    val currentOnFlyToConsumed by rememberUpdatedState(onFlyToConsumed)
    val currentInitialCamera by rememberUpdatedState(initialCamera)
    val currentOnMapLongClick by rememberUpdatedState(onMapLongClick)
    val currentOnSnapshotCaptured by rememberUpdatedState(onSnapshotCaptured)
    val currentOnVisibleBoundsIdle by rememberUpdatedState(onVisibleBoundsIdle)

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context)
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    MapLibreLifecycleEffect(mapView = mapView)

    val styleUrl = if (darkTheme) STYLE_DARK_URL else STYLE_LIGHT_URL
    MapLibreStyleEffect(
        mapLibreMap = mapLibreMap,
        context = context,
        styleUrl = styleUrl,
        darkTheme = darkTheme,
        onStyleLoaded = { loadedStyle = it },
    )

    MapLibreSourceEffects(
        loadedStyle = loadedStyle,
        enabledLayers = enabledLayers,
        features = features,
        flights = flights,
        selectedFeature = selectedFeature,
        longPressPin = longPressPin,
        reducedMotion = reducedMotion,
    )

    MapLibreCameraEffects(
        mapLibreMap = mapLibreMap,
        flyToTarget = flyToTarget,
        resetNorthToken = resetNorthToken,
        reducedMotion = reducedMotion,
        onFlyToConsumed = currentOnFlyToConsumed,
    )

    MapLibreSnapshotEffect(mapLibreMap, snapshotRequestToken, currentOnSnapshotCaptured)

    val mapCanvasDesc = stringResource(com.mizan.atlas.R.string.map_canvas_cd)
    AndroidView(
        factory = {
            mapView.apply {
                contentDescription = mapCanvasDesc
                attachDiagnosticListeners(this)
                setOnGenericMotionListener { _, event -> handleScrollWheelZoom(mapLibreMap, event) }
                getMapAsync { map ->
                    mapLibreMap = map
                    configureInitialMap(
                        map = map,
                        initialCamera = currentInitialCamera,
                        reducedMotion = reducedMotion,
                        coroutineScope = coroutineScope,
                        onFeatureClick = { currentOnFeatureClick(it) },
                        onClusterMembersClick = { currentOnClusterMembersClick(it) },
                        onEmptyClick = { currentOnEmptyClick() },
                        onCameraIdle = { lat, lon, z, b, t -> currentOnCameraIdle(lat, lon, z, b, t) },
                        onVisibleBoundsIdle = { bounds -> currentOnVisibleBoundsIdle(bounds) },
                        onMapLongClick = { lat, lon -> currentOnMapLongClick(lat, lon) },
                    )
                }
            }
        },
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = mapCanvasDesc },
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
private fun MapLibreStyleEffect(
    mapLibreMap: MapLibreMap?,
    context: android.content.Context,
    styleUrl: String,
    darkTheme: Boolean,
    onStyleLoaded: (Style) -> Unit,
) {
    LaunchedEffect(mapLibreMap, styleUrl) {
        val map = mapLibreMap ?: return@LaunchedEffect
        Log.i(MAP_LOG_TAG, "setStyle start uri=$styleUrl")
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            @Suppress("TooGenericExceptionCaught")
            try {
                applyBasemapContrast(style, darkTheme)
                ensureAllMapLayers(style, context)
            } catch (t: Throwable) {
                Log.e(MAP_LOG_TAG, "ensureAllMapLayers failed for uri=${style.uri}", t)
            }
            Log.i(MAP_LOG_TAG, "Style ready uri=${style.uri} sources=${style.sources.size} layers=${style.layers.size}")
            onStyleLoaded(style)
        }
    }
}

@Composable
private fun MapLibreSnapshotEffect(
    mapLibreMap: MapLibreMap?,
    snapshotRequestToken: Int,
    onSnapshotCaptured: (Bitmap) -> Unit,
) {
    LaunchedEffect(mapLibreMap, snapshotRequestToken) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (snapshotRequestToken <= 0) return@LaunchedEffect
        map.snapshot { bitmap -> onSnapshotCaptured(bitmap) }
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
    flights: List<CompactFlight>,
    selectedFeature: MapFeature?,
    longPressPin: Pair<Double, Double>?,
    reducedMotion: Boolean,
) {
    var previousEnabled by remember { mutableStateOf<Set<MapLayer>>(emptySet()) }

    LaunchedEffect(loadedStyle, features, flights, enabledLayers) {
        val style = loadedStyle ?: return@LaunchedEffect
        val grouped = features.groupBy { it.layer }
        MapLayer.entries.forEach { layer ->
            val source = style.getSourceAs<GeoJsonSource>(sourceId(layer))
            if (layer == MapLayer.FLIGHTS) {
                val activeFlights = if (layer in enabledLayers) flights else emptyList()
                source?.setGeoJson(toFlightFeatureCollection(activeFlights))
            } else {
                val layerFeatures = if (layer in enabledLayers) grouped[layer.id].orEmpty() else emptyList()
                source?.setGeoJson(toFeatureCollection(layerFeatures))
            }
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

    LaunchedEffect(loadedStyle, longPressPin) {
        val style = loadedStyle ?: return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(SOURCE_LONG_PRESS_PIN) ?: return@LaunchedEffect
        val collection = if (longPressPin != null) {
            FeatureCollection.fromFeatures(
                arrayOf(Feature.fromGeometry(Point.fromLngLat(longPressPin.second, longPressPin.first))),
            )
        } else {
            FeatureCollection.fromFeatures(emptyArray())
        }
        source.setGeoJson(collection)
    }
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
    coroutineScope: CoroutineScope,
    onFeatureClick: (String) -> Unit,
    onClusterMembersClick: (List<String>) -> Unit,
    onEmptyClick: () -> Unit,
    onCameraIdle: (Double, Double, Double, Double, Double) -> Unit,
    onVisibleBoundsIdle: (AlertBoundingBox?) -> Unit,
    onMapLongClick: (Double, Double) -> Unit,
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
        val bounds = map.projection.visibleRegion.latLngBounds
        onVisibleBoundsIdle(
            AlertBoundingBox.fromVisibleBounds(
                west = bounds.longitudeWest,
                south = bounds.latitudeSouth,
                east = bounds.longitudeEast,
                north = bounds.latitudeNorth,
            ),
        )
    }
    val unclusteredIds = MapLayer.entries.map { unclusteredLayerId(it) }.toTypedArray()

    map.addOnMapClickListener { latLng ->
        val screenPoint = map.projection.toScreenLocation(latLng)
        val unclusteredHit = map.queryRenderedFeatures(screenPoint, *unclusteredIds).firstOrNull()
        if (unclusteredHit != null) {
            when (val action = classifyMapTap(unclusteredHit)) {
                is MapTapAction.OpenFeature -> onFeatureClick(action.id)
                MapTapAction.ClearSelection -> onEmptyClick()
                MapTapAction.ZoomCluster -> Unit
            }
            return@addOnMapClickListener true
        }

        val clusterHit = MapLayer.entries.firstNotNullOfOrNull { layer ->
            val ids = arrayOf(
                clusterLayerId(layer, 0),
                clusterLayerId(layer, 1),
                clusterLayerId(layer, 2),
            )
            map.queryRenderedFeatures(screenPoint, *ids).firstOrNull()?.let { layer to it }
        }
        if (clusterHit != null) {
            handleClusterTap(
                map = map,
                layer = clusterHit.first,
                hit = clusterHit.second,
                fallbackLatLng = latLng,
                reducedMotion = reducedMotion,
                coroutineScope = coroutineScope,
                onClusterMembersClick = onClusterMembersClick,
            )
        } else {
            onEmptyClick()
        }
        true
    }
    map.addOnMapLongClickListener { latLng ->
        onMapLongClick(latLng.latitude, latLng.longitude)
        true
    }
}

internal const val CLUSTER_MAX_ZOOM = 14.0
internal const val CLUSTER_ZOOM_MARGIN = 0.5
internal const val CLUSTER_LEAVES_LIMIT = 50L

internal sealed interface MapTapAction {
    data object ClearSelection : MapTapAction
    data object ZoomCluster : MapTapAction
    data class OpenFeature(val id: String) : MapTapAction
}

internal sealed interface ClusterTapOutcome {
    data class ZoomTo(val zoom: Double) : ClusterTapOutcome
    data object ShowLeaves : ClusterTapOutcome
}

internal fun classifyMapTap(hit: Feature?): MapTapAction = when {
    hit == null -> MapTapAction.ClearSelection
    hit.hasProperty("point_count") -> MapTapAction.ZoomCluster
    else -> {
        val id = hit.getStringProperty("id")
        if (id.isNullOrBlank()) MapTapAction.ClearSelection else MapTapAction.OpenFeature(id)
    }
}

internal fun resolveClusterTapOutcome(
    expansionZoom: Int?,
    mapMaxZoom: Double,
    allLeavesShareCoords: Boolean,
    clusterMaxZoom: Double = CLUSTER_MAX_ZOOM,
    zoomMargin: Double = CLUSTER_ZOOM_MARGIN,
): ClusterTapOutcome {
    val maxAllowed = minOf(clusterMaxZoom, mapMaxZoom)
    return if (allLeavesShareCoords || expansionZoom == null || expansionZoom !in 0..maxAllowed.toInt()) {
        ClusterTapOutcome.ShowLeaves
    } else {
        ClusterTapOutcome.ZoomTo((expansionZoom.toDouble() + zoomMargin).coerceAtMost(mapMaxZoom))
    }
}

internal fun leavesShareCoordinates(leaves: FeatureCollection?): Boolean {
    val points = leaves?.features().orEmpty().mapNotNull { it.geometry() as? Point }
    if (points.size < 2) return false
    val first = points.first()
    return points.all {
        abs(it.latitude() - first.latitude()) < 1e-5 &&
            abs(it.longitude() - first.longitude()) < 1e-5
    }
}

private fun handleClusterTap(
    map: MapLibreMap,
    layer: MapLayer,
    hit: Feature,
    fallbackLatLng: LatLng,
    reducedMotion: Boolean,
    coroutineScope: CoroutineScope,
    onClusterMembersClick: (List<String>) -> Unit,
) {
    val source = map.style?.getSourceAs<GeoJsonSource>(sourceId(layer)) ?: return
    val centerPoint = hit.geometry() as? Point
    val targetLatLng = if (centerPoint != null) {
        LatLng(centerPoint.latitude(), centerPoint.longitude())
    } else {
        fallbackLatLng
    }

    coroutineScope.launch {
        val (expansionZoom, leaves) = withContext(Dispatchers.Default) {
            val zoom = runCatching { source.getClusterExpansionZoom(hit) }.getOrNull()
            val leafCollection = runCatching {
                source.getClusterLeaves(hit, CLUSTER_LEAVES_LIMIT, 0L)
            }.getOrNull()
            zoom to leafCollection
        }
        val shareCoords = leavesShareCoordinates(leaves)
        val outcome = resolveClusterTapOutcome(
            expansionZoom = expansionZoom,
            mapMaxZoom = map.maxZoomLevel,
            allLeavesShareCoords = shareCoords,
        )
        Log.i(
            MAP_LOG_TAG,
            "clusterTap layer=${layer.id} expansionZoom=$expansionZoom shareCoords=$shareCoords outcome=$outcome",
        )
        when (outcome) {
            is ClusterTapOutcome.ZoomTo -> {
                val pos = CameraPosition.Builder().target(targetLatLng).zoom(outcome.zoom).build()
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(pos),
                    if (reducedMotion) 1 else Motion.STANDARD_MS,
                )
            }
            ClusterTapOutcome.ShowLeaves -> {
                val ids = leaves?.features().orEmpty()
                    .mapNotNull { it.getStringProperty("id")?.takeIf(String::isNotBlank) }
                if (ids.isNotEmpty()) {
                    onClusterMembersClick(ids)
                }
            }
        }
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

private fun toFlightFeatureCollection(flights: List<CompactFlight>): FeatureCollection =
    FeatureCollection.fromFeatures(
        flights.map { flight ->
            Feature.fromGeometry(Point.fromLngLat(flight.lon, flight.lat)).apply {
                addStringProperty("id", "flight:${flight.id}")
                addNumberProperty("heading", flight.heading ?: 0.0)
                addStringProperty("title", flight.callsign ?: flight.id)
            }
        },
    )
