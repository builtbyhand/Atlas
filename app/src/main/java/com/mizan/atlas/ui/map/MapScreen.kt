package com.mizan.atlas.ui.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.mizan.atlas.R
import com.mizan.atlas.data.map.MapFilterAction
import com.mizan.atlas.data.model.FlightsLayerStatus
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.AtlasColors
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.ui.theme.LocalIsDarkTheme
import com.mizan.atlas.ui.theme.Motion
import com.mizan.atlas.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@Composable
fun MapScreen(
    isTabletopPosture: Boolean = false,
    openEventsOnStart: Boolean = false,
    onOpenEventsConsumed: () -> Unit = {},
    openFeatureIdOnStart: String? = null,
    onOpenFeatureConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(openEventsOnStart) {
        if (openEventsOnStart) {
            viewModel.setOpenPanel(MapPanel.EVENTS)
            onOpenEventsConsumed()
        }
    }
    LaunchedEffect(openFeatureIdOnStart) {
        if (openFeatureIdOnStart != null) {
            viewModel.selectFeature(openFeatureIdOnStart)
            onOpenFeatureConsumed()
        }
    }
    MapScreenContent(
        uiState = uiState,
        isTabletopPosture = isTabletopPosture,
        onToggleLayer = { layer ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.toggleLayer(layer)
        },
        onOpenLayerSheet = { viewModel.setOpenPanel(MapPanel.LAYERS) },
        onCloseLayerSheet = { viewModel.setOpenPanel(MapPanel.NONE) },
        onToggleLegend = viewModel::toggleLegend,
        onRefresh = { viewModel.refresh(force = true) },
        onSelectFeature = { id ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.selectFeature(id)
        },
        onSelectClusterFeatures = { ids ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.selectClusterFeatures(ids)
        },
        onClearSelection = viewModel::clearSelection,
        onCameraIdle = viewModel::onCameraIdle,
        onFlyToConsumed = viewModel::consumeFlyTo,
        panelActions = MapPanelActions(
            onOpenFilterSheet = { viewModel.setOpenPanel(MapPanel.FILTERS) },
            onCloseFilterSheet = { viewModel.setOpenPanel(MapPanel.NONE) },
            onOpenEventList = { viewModel.setOpenPanel(MapPanel.EVENTS) },
            onCloseEventList = { viewModel.setOpenPanel(MapPanel.NONE) },
            onEventSearchChange = viewModel::setEventSearchQuery,
            onEventSortChange = viewModel::setEventSortOrder,
            onSetEarthquakeWindow = { viewModel.applyFilterAction(MapFilterAction.SetEarthquakeWindow(it)) },
            onSetEarthquakeMinMag = { viewModel.applyFilterAction(MapFilterAction.SetEarthquakeMinMag(it)) },
            onSetWildfireWindow = { viewModel.applyFilterAction(MapFilterAction.SetWildfireWindow(it)) },
            onSetDisasterWindow = { viewModel.applyFilterAction(MapFilterAction.SetDisasterWindow(it)) },
            onSetEonetWindow = { viewModel.applyFilterAction(MapFilterAction.SetEonetWindow(it)) },
            onSetConflictWindow = { viewModel.applyFilterAction(MapFilterAction.SetConflictWindow(it)) },
            onResetFilters = { viewModel.applyFilterAction(MapFilterAction.Reset) },
            onMapLongClick = { lat, lon ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.handlePointWeather(PointWeatherAction.Load(lat, lon))
            },
            onRetryPointWeather = { viewModel.handlePointWeather(PointWeatherAction.Retry) },
            onClosePointWeather = { viewModel.handlePointWeather(PointWeatherAction.Dismiss) },
            onRetryFlights = { viewModel.refreshFlights(immediate = true, clearCooldown = true) },
            onVisibleBoundsIdle = viewModel::onVisibleBoundsIdle,
        ),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreenContent(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onOpenLayerSheet: () -> Unit,
    onCloseLayerSheet: () -> Unit,
    onToggleLegend: () -> Unit,
    onRefresh: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onClearSelection: () -> Unit,
    onCameraIdle: (Double, Double, Double, Double, Double) -> Unit,
    onFlyToConsumed: () -> Unit,
    isTabletopPosture: Boolean = false,
    onSelectClusterFeatures: (List<String>) -> Unit = {},
    panelActions: MapPanelActions = MapPanelActions(),
    modifier: Modifier = Modifier,
) {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val useSidePane = !isTabletopPosture && adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )
    var resetNorthToken by remember { mutableIntStateOf(0) }
    var snapshotRequestToken by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snapshotAttribution = stringResource(R.string.map_snapshot_attribution)
    val darkTheme = LocalIsDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val hasPanelOpen = uiState.hasOpenPanel
    val onToggleWithHaptics: (MapLayer) -> Unit = { layer ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onToggleLayer(layer)
    }

    val keyModifier = modifier.onPreviewKeyEvent { event ->
        handleMapKeyEvent(
            event, uiState.isLayerSheetOpen, onToggleWithHaptics,
            onOpenLayerSheet, onCloseLayerSheet, onToggleLegend, onRefresh,
        )
    }

    val mapBox: @Composable (Modifier) -> Unit = { boxModifier ->
        MapCanvasBox(
            uiState = uiState,
            resetNorthToken = resetNorthToken,
            snapshotRequestToken = snapshotRequestToken,
            darkTheme = darkTheme,
            onToggleLayer = onToggleWithHaptics,
            onOpenLayerSheet = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenLayerSheet()
            },
            onOpenFilterSheet = panelActions.onOpenFilterSheet,
            onOpenEventList = panelActions.onOpenEventList,
            onShareSnapshot = { snapshotRequestToken++ },
            onMapLongClick = panelActions.onMapLongClick,
            onRetryFlights = panelActions.onRetryFlights,
            onVisibleBoundsIdle = panelActions.onVisibleBoundsIdle,
            onSnapshotCaptured = { bitmap ->
                coroutineScope.launch { shareMapSnapshot(context, bitmap, snapshotAttribution) }
            },
            onToggleLegend = onToggleLegend,
            onRefresh = onRefresh,
            onSelectFeature = onSelectFeature,
            onSelectClusterFeatures = onSelectClusterFeatures,
            onClearSelection = onClearSelection,
            onCameraIdle = onCameraIdle,
            onFlyToConsumed = onFlyToConsumed,
            onResetNorth = { resetNorthToken++ },
            modifier = boxModifier,
        )
    }

    MapScreenLayout(
        uiState = uiState,
        isTabletopPosture = isTabletopPosture,
        useSidePane = useSidePane,
        keyModifier = keyModifier,
        mapBox = mapBox,
        onToggleWithHaptics = onToggleWithHaptics,
        onCloseLayerSheet = onCloseLayerSheet,
        onSelectFeature = onSelectFeature,
        onClearSelection = onClearSelection,
        panelActions = panelActions,
    )
}

@Composable
private fun MapScreenLayout(
    uiState: MapUiState,
    isTabletopPosture: Boolean,
    useSidePane: Boolean,
    keyModifier: Modifier,
    mapBox: @Composable (Modifier) -> Unit,
    onToggleWithHaptics: (MapLayer) -> Unit,
    onCloseLayerSheet: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onClearSelection: () -> Unit,
    panelActions: MapPanelActions,
) {
    val hasPanelOpen = uiState.hasOpenPanel
    if (isTabletopPosture) {
        Column(modifier = keyModifier.fillMaxSize()) {
            mapBox(Modifier.weight(1f).fillMaxWidth())
            if (hasPanelOpen) {
                MapBottomTabletopPane(
                    uiState = uiState,
                    onToggleLayer = onToggleWithHaptics,
                    onCloseLayerSheet = onCloseLayerSheet,
                    onSelectFeature = onSelectFeature,
                    onClearSelection = onClearSelection,
                    panelActions = panelActions,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    } else {
        Row(modifier = keyModifier.fillMaxSize()) {
            mapBox(Modifier.weight(1f).fillMaxHeight())
            if (useSidePane && hasPanelOpen) {
                MapSidePane(
                    uiState = uiState,
                    onToggleLayer = onToggleWithHaptics,
                    onCloseLayerSheet = onCloseLayerSheet,
                    onSelectFeature = onSelectFeature,
                    onClearSelection = onClearSelection,
                    panelActions = panelActions,
                )
            }
        }
    }

    if (!isTabletopPosture && !useSidePane) {
        MapCompactSheets(
            uiState = uiState,
            onToggleLayer = onToggleWithHaptics,
            onCloseLayerSheet = onCloseLayerSheet,
            onSelectFeature = onSelectFeature,
            onClearSelection = onClearSelection,
            panelActions = panelActions,
        )
    }
}

@Composable
private fun MapCanvasBox(
    uiState: MapUiState,
    resetNorthToken: Int,
    snapshotRequestToken: Int,
    darkTheme: Boolean,
    onToggleLayer: (MapLayer) -> Unit,
    onOpenLayerSheet: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenEventList: () -> Unit,
    onShareSnapshot: () -> Unit,
    onMapLongClick: (Double, Double) -> Unit,
    onRetryFlights: () -> Unit,
    onVisibleBoundsIdle: (com.mizan.atlas.data.alerts.AlertBoundingBox?) -> Unit,
    onSnapshotCaptured: (android.graphics.Bitmap) -> Unit,
    onToggleLegend: () -> Unit,
    onRefresh: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onSelectClusterFeatures: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onCameraIdle: (Double, Double, Double, Double, Double) -> Unit,
    onFlyToConsumed: () -> Unit,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        MapLibreView(
            enabledLayers = uiState.enabledLayers,
            features = uiState.features,
            selectedFeature = uiState.selectedFeature,
            initialCamera = uiState.cameraState,
            flyToTarget = uiState.flyToTarget,
            resetNorthToken = resetNorthToken,
            darkTheme = darkTheme,
            onFeatureClick = onSelectFeature,
            onClusterMembersClick = onSelectClusterFeatures,
            onEmptyMapClick = onClearSelection,
            onCameraIdle = onCameraIdle,
            onFlyToConsumed = onFlyToConsumed,
            onMapLongClick = onMapLongClick,
            longPressPin = when (val pw = uiState.pointWeatherState) {
                is PointWeatherUiState.Loading -> pw.lat to pw.lon
                is PointWeatherUiState.Success -> pw.weather.latitude to pw.weather.longitude
                is PointWeatherUiState.Error -> pw.lat to pw.lon
                PointWeatherUiState.Hidden -> null
            },
            flights = uiState.flights,
            snapshotRequestToken = snapshotRequestToken,
            onSnapshotCaptured = onSnapshotCaptured,
            onVisibleBoundsIdle = onVisibleBoundsIdle,
        )

        MapTopOverlay(
            uiState = uiState,
            onToggleLayer = onToggleLayer,
            onOpenLayerSheet = onOpenLayerSheet,
            onOpenFilterSheet = onOpenFilterSheet,
            onOpenEventList = onOpenEventList,
            onShareSnapshot = onShareSnapshot,
            onToggleLegend = onToggleLegend,
            onRefresh = onRefresh,
            modifier = Modifier.align(Alignment.TopStart),
        )

        MapStatusBanners(
            uiState = uiState,
            onRetryFlights = onRetryFlights,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .safeDrawingPadding()
                .padding(AtlasSpacing.md),
        )

        SmallFloatingActionButton(
            onClick = onResetNorth,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(AtlasSpacing.md)
                .size(AtlasSpacing.minTouchTarget),
        ) {
            Icon(
                imageVector = Icons.Outlined.Explore,
                contentDescription = stringResource(R.string.map_reset_north),
            )
        }
    }
}

@Composable
private fun MapBottomTabletopPane(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onCloseLayerSheet: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onClearSelection: () -> Unit,
    panelActions: MapPanelActions,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = AtlasSpacing.paneTonalElevation,
        modifier = modifier,
    ) {
        if (uiState.isLayerSheetOpen) {
            LayerSheetContent(
                uiState = uiState,
                onToggleLayer = onToggleLayer,
                onClose = onCloseLayerSheet,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.isFilterSheetOpen) {
            FilterSheetContent(
                prefs = uiState.filterPrefs,
                onSetEqWindow = panelActions.onSetEarthquakeWindow,
                onSetEqMinMag = panelActions.onSetEarthquakeMinMag,
                onSetFireWindow = panelActions.onSetWildfireWindow,
                onSetDisasterWindow = panelActions.onSetDisasterWindow,
                onSetEonetWindow = panelActions.onSetEonetWindow,
                onSetConflictWindow = panelActions.onSetConflictWindow,
                onReset = panelActions.onResetFilters,
                onClose = panelActions.onCloseFilterSheet,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.isEventListOpen) {
            EventListContent(
                events = uiState.eventListItems,
                searchQuery = uiState.eventSearchQuery,
                sortOrder = uiState.eventSortOrder,
                onSearchChange = panelActions.onEventSearchChange,
                onSortChange = panelActions.onEventSortChange,
                onSelectFeature = onSelectFeature,
                onClose = panelActions.onCloseEventList,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.pointWeatherState !is PointWeatherUiState.Hidden) {
            PointWeatherContent(
                state = uiState.pointWeatherState,
                onRetry = panelActions.onRetryPointWeather,
                onClose = panelActions.onClosePointWeather,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.selectedFeature != null) {
            FeatureDetailContent(
                feature = uiState.selectedFeature,
                onClose = onClearSelection,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.clusterFeatures.isNotEmpty()) {
            ClusterLeavesContent(
                features = uiState.clusterFeatures,
                onSelectFeature = onSelectFeature,
                onClose = onClearSelection,
                modifier = Modifier.safeDrawingPadding(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapCompactSheets(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onCloseLayerSheet: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onClearSelection: () -> Unit,
    panelActions: MapPanelActions,
) {
    if (uiState.isLayerSheetOpen) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = onCloseLayerSheet,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            LayerSheetContent(
                uiState = uiState,
                onToggleLayer = onToggleLayer,
                onClose = onCloseLayerSheet,
            )
        }
    } else if (uiState.isFilterSheetOpen) {
        MapCompactFilterSheet(
            prefs = uiState.filterPrefs,
            onSetEqWindow = panelActions.onSetEarthquakeWindow,
            onSetEqMinMag = panelActions.onSetEarthquakeMinMag,
            onSetFireWindow = panelActions.onSetWildfireWindow,
            onSetDisasterWindow = panelActions.onSetDisasterWindow,
            onSetEonetWindow = panelActions.onSetEonetWindow,
            onSetConflictWindow = panelActions.onSetConflictWindow,
            onReset = panelActions.onResetFilters,
            onClose = panelActions.onCloseFilterSheet,
        )
    } else if (uiState.isEventListOpen) {
        MapCompactEventListSheet(
            events = uiState.eventListItems,
            searchQuery = uiState.eventSearchQuery,
            sortOrder = uiState.eventSortOrder,
            onSearchChange = panelActions.onEventSearchChange,
            onSortChange = panelActions.onEventSortChange,
            onSelectFeature = onSelectFeature,
            onClose = panelActions.onCloseEventList,
        )
    } else if (uiState.pointWeatherState !is PointWeatherUiState.Hidden) {
        MapCompactPointWeatherSheet(
            state = uiState.pointWeatherState,
            onRetry = panelActions.onRetryPointWeather,
            onClose = panelActions.onClosePointWeather,
        )
    } else if (uiState.selectedFeature != null) {
        MapCompactDetailSheet(feature = uiState.selectedFeature, onClose = onClearSelection)
    } else if (uiState.clusterFeatures.isNotEmpty()) {
        MapCompactClusterSheet(
            features = uiState.clusterFeatures,
            onSelectFeature = onSelectFeature,
            onClose = onClearSelection,
        )
    }
}

@Composable
private fun MapTopOverlay(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onOpenLayerSheet: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenEventList: () -> Unit,
    onShareSnapshot: () -> Unit,
    onToggleLegend: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .padding(top = AtlasSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = AtlasSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LayerChipBar(
                uiState = uiState,
                onToggleLayer = onToggleLayer,
                onToggleLegend = onToggleLegend,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            )
            MapActionsButton(
                uiState = uiState,
                onOpenLayerSheet = onOpenLayerSheet,
                onOpenFilterSheet = onOpenFilterSheet,
                onOpenEventList = onOpenEventList,
                onShareSnapshot = onShareSnapshot,
            )
        }

        AnimatedVisibility(
            visible = uiState.isLegendExpanded,
            enter = fadeIn(Motion.standardSpec(reducedMotion)) +
                expandVertically(Motion.standardSpec(reducedMotion)),
            exit = fadeOut(Motion.fastSpec(reducedMotion)) +
                shrinkVertically(Motion.fastSpec(reducedMotion)),
        ) {
            SeverityLegendCard(modifier = Modifier.padding(horizontal = AtlasSpacing.md))
        }

        val error = uiState.errorMessage
        if (error != null) {
            MapErrorBanner(error = error, onRefresh = onRefresh)
        }
        val activeTsunami = uiState.tsunamiMessages.firstOrNull()
        if (activeTsunami != null) {
            TsunamiAlertBanner(message = activeTsunami)
        }
    }
}

@Composable
private fun MapSidePane(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onCloseLayerSheet: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onClearSelection: () -> Unit,
    panelActions: MapPanelActions,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = AtlasSpacing.paneTonalElevation,
        modifier = Modifier
            .width(AtlasSpacing.sidePaneWidth)
            .fillMaxHeight(),
    ) {
        if (uiState.isLayerSheetOpen) {
            LayerSheetContent(
                uiState = uiState,
                onToggleLayer = onToggleLayer,
                onClose = onCloseLayerSheet,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.isFilterSheetOpen) {
            FilterSheetContent(
                prefs = uiState.filterPrefs,
                onSetEqWindow = panelActions.onSetEarthquakeWindow,
                onSetEqMinMag = panelActions.onSetEarthquakeMinMag,
                onSetFireWindow = panelActions.onSetWildfireWindow,
                onSetDisasterWindow = panelActions.onSetDisasterWindow,
                onSetEonetWindow = panelActions.onSetEonetWindow,
                onSetConflictWindow = panelActions.onSetConflictWindow,
                onReset = panelActions.onResetFilters,
                onClose = panelActions.onCloseFilterSheet,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.isEventListOpen) {
            EventListContent(
                events = uiState.eventListItems,
                searchQuery = uiState.eventSearchQuery,
                sortOrder = uiState.eventSortOrder,
                onSearchChange = panelActions.onEventSearchChange,
                onSortChange = panelActions.onEventSortChange,
                onSelectFeature = onSelectFeature,
                onClose = panelActions.onCloseEventList,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.pointWeatherState !is PointWeatherUiState.Hidden) {
            PointWeatherContent(
                state = uiState.pointWeatherState,
                onRetry = panelActions.onRetryPointWeather,
                onClose = panelActions.onClosePointWeather,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.selectedFeature != null) {
            FeatureDetailContent(
                feature = uiState.selectedFeature,
                onClose = onClearSelection,
                modifier = Modifier.safeDrawingPadding(),
            )
        } else if (uiState.clusterFeatures.isNotEmpty()) {
            ClusterLeavesContent(
                features = uiState.clusterFeatures,
                onSelectFeature = onSelectFeature,
                onClose = onClearSelection,
                modifier = Modifier.safeDrawingPadding(),
            )
        }
    }
}

@Composable
private fun LayerSheetContent(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AtlasSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(R.string.map_layers_button), style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        }

        MapLayer.entries.forEach { layer ->
            val enabled = layer in uiState.enabledLayers
            val meta = uiState.layerMeta[layer.id]
            val supporting = when {
                !enabled -> stringResource(R.string.map_layer_off)
                layer == MapLayer.FLIGHTS -> when (val status = uiState.flightsStatus) {
                    FlightsLayerStatus.ZoomInRequired -> stringResource(R.string.map_flights_zoom_in)
                    is FlightsLayerStatus.PausedLimitReached -> stringResource(R.string.map_flights_paused)
                    FlightsLayerStatus.Unavailable -> stringResource(R.string.map_flights_unavailable)
                    is FlightsLayerStatus.Active -> stringResource(R.string.map_flights_count, status.count)
                    FlightsLayerStatus.Loading, FlightsLayerStatus.Hidden -> stringResource(R.string.map_refreshing)
                }
                meta != null && meta.updatedAtEpochMs > 0L ->
                    "${meta.count} · ${localizedFreshnessLabel(meta.updatedAtEpochMs)}"
                else -> stringResource(R.string.map_not_synced)
            }
            ListItem(
                headlineContent = { Text(text = stringResource(layer.labelRes)) },
                supportingContent = { Text(text = supporting) },
                trailingContent = {
                    Switch(
                        checked = enabled,
                        onCheckedChange = null,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
                    .toggleable(
                        value = enabled,
                        role = Role.Switch,
                        onValueChange = { onToggleLayer(layer) },
                    ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeverityLegendCard(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = AtlasSpacing.paneTonalElevation,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.map_legend_layers),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
            ) {
                MapLayer.entries.forEach { layer ->
                    val swatchColor = when (layer) {
                        MapLayer.EARTHQUAKES -> AtlasColors.LayerEarthquake
                        MapLayer.WILDFIRES -> AtlasColors.LayerWildfire
                        MapLayer.DISASTERS -> AtlasColors.LayerDisaster
                        MapLayer.WEATHER_ALERTS -> AtlasColors.LayerWeatherAlert
                        MapLayer.CONFLICT -> AtlasColors.LayerConflict
                        MapLayer.OUTAGES -> AtlasColors.LayerOutage
                        MapLayer.EONET -> AtlasColors.LayerEonet
                        MapLayer.FLIGHTS -> AtlasColors.LayerFlights
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(AtlasSpacing.xs)
                                .clip(CircleShape)
                                .background(swatchColor),
                        )
                        Text(
                            text = stringResource(layer.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = stringResource(R.string.map_legend_severity),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
            ) {
                for (level in 0..4) {
                    SeverityBadge(severity = level)
                }
            }
        }
    }
}

@Composable
private fun MapErrorBanner(error: String, onRefresh: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .padding(horizontal = AtlasSpacing.md)
            .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(
                text = error,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.defaultMinSize(minHeight = AtlasSpacing.minTouchTarget),
            ) {
                Text(text = stringResource(R.string.state_retry))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapCompactDetailSheet(feature: MapFeature, onClose: () -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        FeatureDetailContent(
            feature = feature,
            onClose = onClose,
        )
    }
}

@Composable
private fun LayerChipBar(
    uiState: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onToggleLegend: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(start = AtlasSpacing.md, end = AtlasSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
    ) {
        items(items = MapLayer.entries, key = { it.id }) { layer ->
            val enabled = layer in uiState.enabledLayers
            val count = if (layer == MapLayer.FLIGHTS) {
                uiState.flights.size
            } else {
                uiState.layerMeta[layer.id]?.count ?: 0
            }
            val label = if (enabled && count > 0) {
                "${stringResource(layer.labelRes)} ($count)"
            } else {
                stringResource(layer.labelRes)
            }
            FilterChip(
                selected = enabled,
                onClick = { onToggleLayer(layer) },
                label = { Text(text = label) },
            )
        }
        item(key = "legend") {
            FilterChip(
                selected = uiState.isLegendExpanded,
                onClick = onToggleLegend,
                label = { Text(text = stringResource(R.string.map_legend_title)) },
            )
        }
        item(key = "freshness") {
            val updatedAt = uiState.latestUpdatedAtEpochMs
            val freshnessText = when {
                uiState.isRefreshing -> stringResource(R.string.map_refreshing)
                updatedAt != null -> localizedFreshnessLabel(updatedAt)
                else -> stringResource(R.string.map_not_synced)
            }
            FilterChip(
                selected = false,
                onClick = onRefresh,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(AtlasSpacing.iconSmall),
                    )
                },
                label = { Text(text = freshnessText) },
            )
        }
    }
}

@Composable
fun FeatureDetailContent(
    feature: MapFeature,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val unknown = stringResource(R.string.detail_unknown)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AtlasSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SeverityBadge(severity = feature.severity)
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        }

        Text(text = feature.title, style = MaterialTheme.typography.headlineSmall)

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        val layerLabel = resolveLayerLabelRes(feature.layer)?.let { stringResource(it) } ?: feature.layer
        DetailRow(label = stringResource(R.string.detail_layer), value = layerLabel)
        FeatureLayerMetadataRows(feature = feature) { label, value ->
            DetailRow(label = label, value = value)
        }
        if (feature.magnitude != null) {
            DetailRow(
                label = stringResource(R.string.detail_magnitude),
                value = stringResource(R.string.detail_magnitude_format, feature.magnitude),
            )
        }
        if (feature.depthKm != null) {
            DetailRow(
                label = stringResource(R.string.detail_depth),
                value = stringResource(R.string.detail_depth_format, feature.depthKm),
            )
        }
        DetailRow(
            label = stringResource(R.string.detail_coordinates),
            value = stringResource(R.string.detail_coordinates_format, feature.lat, feature.lon),
        )
        DetailRow(
            label = stringResource(R.string.detail_time_utc),
            value = formatEventTimestamp(feature.timeEpochMs, feature.timeIso).ifBlank { unknown },
        )
        DetailRow(label = stringResource(R.string.detail_source), value = feature.source)

        val url = feature.url
        if (!url.isNullOrBlank()) {
            Button(
                onClick = { uriHandler.openUri(url) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.map_open_source))
            }
        }
        OutlinedButton(
            onClick = { shareEventText(context, feature) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.map_share_event))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun SeverityBadge(severity: Int, modifier: Modifier = Modifier) {
    val label = when (severity.coerceIn(0, 4)) {
        0 -> stringResource(R.string.severity_0)
        1 -> stringResource(R.string.severity_1)
        2 -> stringResource(R.string.severity_2)
        3 -> stringResource(R.string.severity_3)
        else -> stringResource(R.string.severity_4)
    }
    val cd = stringResource(R.string.severity_cd, label)
    val dotColor = AtlasColors.severityColor(severity)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.semantics { contentDescription = cd },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AtlasSpacing.xs, vertical = AtlasSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
        ) {
            Box(
                modifier = Modifier
                    .size(AtlasSpacing.statusDot)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun localizedFreshnessLabel(updatedAtEpochMs: Long): String {
    val diffMinutes = ((System.currentTimeMillis() - updatedAtEpochMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMinutes < 1L -> stringResource(R.string.freshness_just_now)
        diffMinutes < 60L -> stringResource(R.string.freshness_minutes_ago, diffMinutes)
        else -> stringResource(R.string.freshness_hours_ago, diffMinutes / 60L)
    }
}

private val previewFeature = MapFeature(
    id = "usgs:us6000uetj",
    layer = "earthquakes",
    title = "M 4.8 - 179 km WSW of Gorontalo, Indonesia",
    severity = 2,
    timeIso = "2026-12-01T12:11:37Z",
    timeEpochMs = 1796127097376L,
    source = "USGS",
    url = "https://earthquake.usgs.gov/earthquakes/eventpage/us6000uetj",
    lon = 121.4886,
    lat = 0.1998,
    depthKm = 186.3,
    magnitude = 4.8,
    place = "179 km WSW of Gorontalo, Indonesia",
    tsunami = false,
)

@Preview(name = "Map Compact Dark", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
private fun MapCompactDarkPreview() {
    AtlasTheme(darkTheme = true) {
        MapScreenContent(
            uiState = MapUiState(features = listOf(previewFeature)),
            onToggleLayer = {},
            onOpenLayerSheet = {},
            onCloseLayerSheet = {},
            onToggleLegend = {},
            onRefresh = {},
            onSelectFeature = {},
            onClearSelection = {},
            onCameraIdle = { _, _, _, _, _ -> },
            onFlyToConsumed = {},
        )
    }
}

@Preview(name = "Map Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun MapMediumLightPreview() {
    AtlasTheme(darkTheme = false) {
        MapScreenContent(
            uiState = MapUiState(features = listOf(previewFeature), selectedFeature = previewFeature),
            onToggleLayer = {},
            onOpenLayerSheet = {},
            onCloseLayerSheet = {},
            onToggleLegend = {},
            onRefresh = {},
            onSelectFeature = {},
            onClearSelection = {},
            onCameraIdle = { _, _, _, _, _ -> },
            onFlyToConsumed = {},
        )
    }
}

@Preview(name = "Map Expanded Dark", widthDp = 1200, heightDp = 800, showBackground = true)
@Composable
private fun MapExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) {
        MapScreenContent(
            uiState = MapUiState(features = listOf(previewFeature), selectedFeature = previewFeature),
            onToggleLayer = {},
            onOpenLayerSheet = {},
            onCloseLayerSheet = {},
            onToggleLegend = {},
            onRefresh = {},
            onSelectFeature = {},
            onClearSelection = {},
            onCameraIdle = { _, _, _, _, _ -> },
            onFlyToConsumed = {},
        )
    }
}
