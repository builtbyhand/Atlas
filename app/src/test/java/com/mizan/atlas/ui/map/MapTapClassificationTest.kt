package com.mizan.atlas.ui.map

import androidx.compose.ui.graphics.Color
import com.mizan.atlas.ui.theme.AtlasDarkColorScheme
import com.mizan.atlas.ui.theme.AtlasLightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.maplibre.geojson.Feature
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
}
