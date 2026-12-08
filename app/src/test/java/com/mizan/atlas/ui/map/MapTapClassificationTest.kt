package com.mizan.atlas.ui.map

import androidx.compose.ui.graphics.Color
import com.mizan.atlas.data.model.classifyMapLongPress
import com.mizan.atlas.ui.theme.AtlasDarkColorScheme
import com.mizan.atlas.ui.theme.AtlasLightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

class MapTapClassificationTest {

    @Test
    fun classifyMapTap_handlesClusterSingleDotAndEmpty() {
        val cluster = Feature.fromGeometry(Point.fromLngLat(0.0, 0.0)).apply {
            addNumberProperty("point_count", 12)
        }
        val singleDot = Feature.fromGeometry(Point.fromLngLat(10.0, 20.0)).apply {
            addStringProperty("id", "usgs:abc")
        }

        assertEquals(MapTapAction.ZoomCluster, classifyMapTap(cluster))
        assertEquals(MapTapAction.OpenFeature("usgs:abc"), classifyMapTap(singleDot))
        assertEquals(MapTapAction.ClearSelection, classifyMapTap(null))
    }

    @Test
    fun colorSchemes_explicitlySetContainerTertiaryAndSurfaceTintWithoutDefaultPurple() {
        val defaultLightPurple = Color(0xFF6750A4)
        val defaultDarkPurple = Color(0xFFD0BCFF)

        listOf(AtlasDarkColorScheme, AtlasLightColorScheme).forEach { scheme ->
            assertNotEquals(defaultLightPurple, scheme.primaryContainer)
            assertNotEquals(defaultDarkPurple, scheme.primaryContainer)
            assertNotEquals(defaultLightPurple, scheme.secondaryContainer)
            assertNotEquals(defaultDarkPurple, scheme.secondaryContainer)
            assertNotEquals(defaultLightPurple, scheme.tertiary)
            assertNotEquals(defaultDarkPurple, scheme.tertiary)
            assertEquals(scheme.primary, scheme.surfaceTint)
        }
    }

    @Test
    fun allMapLayers_haveDistinctClusterOffsetsAndClusterColors() {
        val specs = MapLayer.entries.map { visualSpecFor(it) }
        assertEquals(MapLayer.entries.size, specs.map { it.clusterOffset }.toSet().size)
        assertEquals(MapLayer.entries.size, specs.map { it.clusterColor }.toSet().size)
    }

    @Test
    fun resolveClusterTapOutcome_zoomsToExpansionPlusMargin_orFallsBackToLeaves() {
        assertEquals(
            ClusterTapOutcome.ZoomTo(8.5),
            resolveClusterTapOutcome(expansionZoom = 8, mapMaxZoom = 20.0, allLeavesShareCoords = false),
        )
        assertEquals(
            ClusterTapOutcome.ZoomTo(14.2),
            resolveClusterTapOutcome(expansionZoom = 14, mapMaxZoom = 14.2, allLeavesShareCoords = false),
        )
        assertEquals(
            ClusterTapOutcome.ShowLeaves,
            resolveClusterTapOutcome(expansionZoom = 6, mapMaxZoom = 20.0, allLeavesShareCoords = true),
        )
        assertEquals(
            ClusterTapOutcome.ShowLeaves,
            resolveClusterTapOutcome(expansionZoom = 15, mapMaxZoom = 20.0, allLeavesShareCoords = false),
        )
        assertEquals(
            ClusterTapOutcome.ShowLeaves,
            resolveClusterTapOutcome(expansionZoom = null, mapMaxZoom = 20.0, allLeavesShareCoords = false),
        )
    }

    @Test
    fun leavesShareCoordinates_detectsCoLocatedClusters() {
        val sameA = Feature.fromGeometry(Point.fromLngLat(12.345, 45.678))
        val sameB = Feature.fromGeometry(Point.fromLngLat(12.345, 45.678))
        val far = Feature.fromGeometry(Point.fromLngLat(13.0, 46.0))

        assertTrue(leavesShareCoordinates(FeatureCollection.fromFeatures(arrayOf(sameA, sameB))))
        assertFalse(leavesShareCoordinates(FeatureCollection.fromFeatures(arrayOf(sameA, far))))
        assertFalse(leavesShareCoordinates(FeatureCollection.fromFeatures(arrayOf(sameA))))
        assertFalse(leavesShareCoordinates(null))
    }

    @Test
    fun classifyMapLongPress_validatesFiniteGeographicBounds() {
        val valid = classifyMapLongPress(35.68, 139.74)
        assertEquals(35.68, valid?.lat ?: 0.0, 0.0001)
        assertEquals(139.74, valid?.lon ?: 0.0, 0.0001)
        assertEquals(null, classifyMapLongPress(95.0, 10.0))
        assertEquals(null, classifyMapLongPress(10.0, -190.0))
        assertEquals(null, classifyMapLongPress(Double.NaN, 10.0))
    }
}
