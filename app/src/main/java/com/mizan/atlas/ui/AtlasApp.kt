package com.mizan.atlas.ui

import android.app.Activity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.ui.alerts.AlertsScreen
import com.mizan.atlas.ui.feed.FeedScreen
import com.mizan.atlas.ui.map.MapScreen
import com.mizan.atlas.ui.markets.MarketsScreen
import com.mizan.atlas.ui.settings.SettingsScreen
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.ui.theme.Motion
import com.mizan.atlas.ui.theme.rememberReducedMotion
import kotlinx.serialization.Serializable

@Serializable
data object MapRoute

@Serializable
data object FeedRoute

@Serializable
data object MarketsRoute

@Serializable
data object AlertsRoute

@Serializable
data object SettingsRoute

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val icon: ImageVector,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(MapRoute, R.string.nav_map, Icons.Outlined.Public),
    TopLevelDestination(FeedRoute, R.string.nav_feed, Icons.Outlined.Newspaper),
    TopLevelDestination(MarketsRoute, R.string.nav_markets, Icons.AutoMirrored.Outlined.ShowChart),
    TopLevelDestination(AlertsRoute, R.string.nav_alerts, Icons.Outlined.Notifications),
    TopLevelDestination(SettingsRoute, R.string.nav_settings, Icons.Outlined.Settings),
)

@Composable
private fun OpenEventsNavigationEffect(
    openEventsOnStart: Boolean,
    openFeatureIdOnStart: String?,
    navController: androidx.navigation.NavHostController,
) {
    androidx.compose.runtime.LaunchedEffect(openEventsOnStart, openFeatureIdOnStart) {
        if (openEventsOnStart || openFeatureIdOnStart != null) {
            navController.navigate(MapRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
}

@Composable
fun AtlasApp(
    showDebugOverlay: Boolean = false,
    openEventsOnStart: Boolean = false,
    onOpenEventsConsumed: () -> Unit = {},
    openFeatureIdOnStart: String? = null,
    onOpenFeatureConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    OpenEventsNavigationEffect(openEventsOnStart, openFeatureIdOnStart, navController)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val reducedMotion = rememberReducedMotion()
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val foldPosture = rememberFoldPosture()
    val destinationItems = topLevelDestinations.map { it to stringResource(it.labelRes) }

    val navItemColors = atlasNavItemColors()
    NavigationSuiteScaffold(
        modifier = modifier.fillMaxSize(),
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = MaterialTheme.colorScheme.surface,
            navigationBarContentColor = MaterialTheme.colorScheme.onSurface,
            navigationRailContainerColor = MaterialTheme.colorScheme.surface,
            navigationRailContentColor = MaterialTheme.colorScheme.onSurface,
            navigationDrawerContainerColor = MaterialTheme.colorScheme.surface,
            navigationDrawerContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        navigationSuiteItems = {
            destinationItems.forEach { (destination, label) ->
                val selected = currentDestination?.hasRoute(destination.route::class) == true
                item(
                    selected = selected,
                    onClick = {
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(imageVector = destination.icon, contentDescription = label) },
                    label = { Text(text = label) },
                    colors = navItemColors,
                )
            }
        },
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            NavHost(
                navController = navController,
                startDestination = MapRoute,
                enterTransition = { fadeIn(Motion.standardSpec(reducedMotion)) },
                exitTransition = { fadeOut(Motion.fastSpec(reducedMotion)) },
            ) {
                composable<MapRoute> {
                    MapScreen(
                        isTabletopPosture = foldPosture == "Tabletop",
                        openEventsOnStart = openEventsOnStart,
                        onOpenEventsConsumed = onOpenEventsConsumed,
                        openFeatureIdOnStart = openFeatureIdOnStart,
                        onOpenFeatureConsumed = onOpenFeatureConsumed,
                    )
                }
                composable<FeedRoute> { FeedScreen() }
                composable<MarketsRoute> { MarketsScreen() }
                composable<AlertsRoute> { AlertsScreen() }
                composable<SettingsRoute> { SettingsScreen() }
            }
        }
    }
    if (showDebugOverlay) {
        DebugDiagnosticsOverlay()
    }
}

@Composable
private fun atlasNavItemColors() = NavigationSuiteDefaults.itemColors(
    navigationBarItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    navigationRailItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    navigationDrawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
)

@Composable
private fun DebugDiagnosticsOverlay() {
    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .safeDrawingPadding()
                .padding(AtlasSpacing.sm),
        ) {
            Text(
                text = stringResource(
                    R.string.debug_overlay_label,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.ATLAS_API_BASE_URL.removePrefix("https://"),
                ),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = AtlasSpacing.xs, vertical = AtlasSpacing.xxs),
            )
        }
    }
}

@Composable
private fun DestinationShell(
    title: String,
    detail: String,
    constrainWidth: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(AtlasSpacing.md),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .then(if (constrainWidth) Modifier.widthIn(max = AtlasSpacing.maxReadableWidth) else Modifier)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun rememberFoldPosture(): String {
    val activity = if (LocalInspectionMode.current) null else LocalContext.current as? Activity
    val posture by produceState(initialValue = "Flat", activity) {
        if (activity != null) {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val fold = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                    value = when {
                        fold == null -> "Flat"
                        fold.state == FoldingFeature.State.HALF_OPENED &&
                            fold.orientation == FoldingFeature.Orientation.HORIZONTAL -> "Tabletop"
                        fold.state == FoldingFeature.State.HALF_OPENED &&
                            fold.orientation == FoldingFeature.Orientation.VERTICAL -> "Book"
                        else -> "Open"
                    }
                }
        }
    }
    return posture
}

@Preview(name = "Compact Dark", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
private fun AtlasAppCompactDarkPreview() {
    AtlasTheme(darkTheme = true) { AtlasApp() }
}

@Preview(name = "Compact Light", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
private fun AtlasAppCompactLightPreview() {
    AtlasTheme(darkTheme = false) { AtlasApp() }
}

@Preview(name = "Medium Dark", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun AtlasAppMediumDarkPreview() {
    AtlasTheme(darkTheme = true) { AtlasApp() }
}

@Preview(name = "Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun AtlasAppMediumLightPreview() {
    AtlasTheme(darkTheme = false) { AtlasApp() }
}

@Preview(name = "Expanded Dark", widthDp = 1200, heightDp = 800, showBackground = true)
@Composable
private fun AtlasAppExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) { AtlasApp() }
}

@Preview(name = "Expanded Light", widthDp = 1200, heightDp = 800, showBackground = true)
@Composable
private fun AtlasAppExpandedLightPreview() {
    AtlasTheme(darkTheme = false) { AtlasApp() }
}
