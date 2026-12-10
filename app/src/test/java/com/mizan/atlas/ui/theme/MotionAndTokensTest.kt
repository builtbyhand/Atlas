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

    @Test
    fun wcagNonTextContrastForComponentBoundariesAndStates() {
        val pairs = listOf(
            // Switch ON track
            "Dark switch ON on surface" to (AtlasDarkColorScheme.primary to AtlasDarkColorScheme.surface),
            "Dark switch ON on surfaceVariant" to (
                AtlasDarkColorScheme.primary to AtlasDarkColorScheme.surfaceVariant
                ),
            "Light switch ON on surface" to (AtlasLightColorScheme.primary to AtlasLightColorScheme.surface),
            "Light switch ON on surfaceVariant" to (
                AtlasLightColorScheme.primary to AtlasLightColorScheme.surfaceVariant
                ),
            // Switch OFF border & thumb
            "Dark switch OFF outline on surfaceContainerHighest" to (
                AtlasDarkColorScheme.outline to AtlasDarkColorScheme.surfaceContainerHighest
                ),
            "Light switch OFF outline on surfaceContainerHighest" to (
                AtlasLightColorScheme.outline to AtlasLightColorScheme.surfaceContainerHighest
                ),
            // Outlined / unselected chips, text-field unfocused outlines, segmented-button borders
            "Dark outline on surface" to (AtlasDarkColorScheme.outline to AtlasDarkColorScheme.surface),
            "Dark outline on surfaceVariant" to (
                AtlasDarkColorScheme.outline to AtlasDarkColorScheme.surfaceVariant
                ),
            "Light outline on surface" to (AtlasLightColorScheme.outline to AtlasLightColorScheme.surface),
            "Light outline on surfaceVariant" to (
                AtlasLightColorScheme.outline to AtlasLightColorScheme.surfaceVariant
                ),
            "Dark segmented active border" to (
                AtlasDarkColorScheme.outline to AtlasDarkColorScheme.primaryContainer
                ),
            "Light segmented active border" to (
                AtlasLightColorScheme.outline to AtlasLightColorScheme.primaryContainer
                ),
            // Dividers (outlineVariant)
            "Dark divider on surface" to (AtlasDarkColorScheme.outlineVariant to AtlasDarkColorScheme.surface),
            "Dark divider on surfaceVariant" to (
                AtlasDarkColorScheme.outlineVariant to AtlasDarkColorScheme.surfaceVariant
                ),
            "Light divider on surface" to (AtlasLightColorScheme.outlineVariant to AtlasLightColorScheme.surface),
            "Light divider on surfaceVariant" to (
                AtlasLightColorScheme.outlineVariant to AtlasLightColorScheme.surfaceVariant
                ),
            // Focus indicators & Slider active track
            "Dark focus/slider primary on secondaryContainer" to (
                AtlasDarkColorScheme.primary to AtlasDarkColorScheme.secondaryContainer
                ),
            "Light focus/slider primary on secondaryContainer" to (
                AtlasLightColorScheme.primary to AtlasLightColorScheme.secondaryContainer
                ),
        )

        pairs.forEach { (label, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue("$label non-text contrast $ratio < 3.0", ratio >= 3.0)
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
