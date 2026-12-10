package com.mizan.atlas.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class MotionAndTokensTest {
    @Test
    fun motionDurationsAreOrdered() {
        assertTrue(Motion.FAST_MS < Motion.STANDARD_MS)
        assertTrue(Motion.STANDARD_MS < Motion.EMPHASIZED_MS)
    }

    @Test
    fun severityColorClampsOutOfRangeLevels() {
        assertEquals(AtlasColors.Severity0, AtlasColors.severityColor(-1))
        assertEquals(AtlasColors.Severity4, AtlasColors.severityColor(9))
    }

    @Test
    fun wcagAaContrastForCoreAndSeverityTokens() {
        val pairs = listOf(
            "Dark onSurface/surface" to (AtlasColors.DarkOnSurface to AtlasColors.DarkSurface),
            "Dark onSurfaceVariant/surface" to (AtlasColors.DarkOnSurfaceVariant to AtlasColors.DarkSurface),
            "Dark onSurfaceVariant/surfaceVariant" to (
                AtlasColors.DarkOnSurfaceVariant to AtlasColors.DarkSurfaceVariant
                ),
            "Dark primary/surface" to (AtlasColors.DarkPrimary to AtlasColors.DarkSurface),
            "Dark onPrimary/primary" to (AtlasColors.DarkOnPrimary to AtlasColors.DarkPrimary),
            "Light onSurface/surface" to (AtlasColors.LightOnSurface to AtlasColors.LightSurface),
            "Light onSurfaceVariant/surface" to (AtlasColors.LightOnSurfaceVariant to AtlasColors.LightSurface),
            "Light onSurfaceVariant/surfaceVariant" to (
                AtlasColors.LightOnSurfaceVariant to AtlasColors.LightSurfaceVariant
                ),
            "Light primary/surface" to (AtlasColors.LightPrimary to AtlasColors.LightSurface),
            "Light primary/surfaceVariant" to (AtlasColors.LightPrimary to AtlasColors.LightSurfaceVariant),
            "Light onPrimary/primary" to (AtlasColors.LightOnPrimary to AtlasColors.LightPrimary),
            "Markets dark positive" to (
                AtlasColors.marketChangeColor(isPositive = true, isDark = true) to AtlasColors.DarkSurfaceVariant
                ),
            "Markets dark negative" to (
                AtlasColors.marketChangeColor(isPositive = false, isDark = true) to AtlasColors.DarkSurfaceVariant
                ),
            "Markets light positive" to (
                AtlasColors.marketChangeColor(isPositive = true, isDark = false) to AtlasColors.LightSurfaceVariant
                ),
            "Markets light negative" to (
                AtlasColors.marketChangeColor(isPositive = false, isDark = false) to AtlasColors.LightSurfaceVariant
                ),
        ) + (0..4).map { level ->
            "Severity badge S$level" to (AtlasColors.severityOnColor(level) to AtlasColors.severityColor(level))
        }

        pairs.forEach { (label, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue("$label contrast $ratio < 4.5", ratio >= 4.5)
        }
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun lin(c: Float): Double = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(color.red) + 0.7152 * lin(color.green) + 0.0722 * lin(color.blue)
    }
}
