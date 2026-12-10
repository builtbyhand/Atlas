package com.mizan.atlas.widget

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import com.mizan.atlas.ui.theme.AtlasColors

private val AtlasWidgetLightColors = lightColorScheme(
    primary = AtlasColors.LightPrimary,
    onPrimary = AtlasColors.LightOnPrimary,
    background = AtlasColors.LightBackground,
    onBackground = AtlasColors.LightOnSurface,
    surface = AtlasColors.LightSurface,
    onSurface = AtlasColors.LightOnSurface,
    surfaceVariant = AtlasColors.LightSurfaceVariant,
    onSurfaceVariant = AtlasColors.LightOnSurfaceVariant,
    outline = AtlasColors.LightOutline,
)

private val AtlasWidgetDarkColors = darkColorScheme(
    primary = AtlasColors.DarkPrimary,
    onPrimary = AtlasColors.DarkOnPrimary,
    background = AtlasColors.DarkBackground,
    onBackground = AtlasColors.DarkOnSurface,
    surface = AtlasColors.DarkSurface,
    onSurface = AtlasColors.DarkOnSurface,
    surfaceVariant = AtlasColors.DarkSurfaceVariant,
    onSurfaceVariant = AtlasColors.DarkOnSurfaceVariant,
    outline = AtlasColors.DarkOutline,
)

@Composable
internal fun AtlasWidgetTheme(content: @Composable () -> Unit) {
    GlanceTheme(
        colors = ColorProviders(
            light = AtlasWidgetLightColors,
            dark = AtlasWidgetDarkColors,
        ),
        content = content,
    )
}

internal fun widgetSeverityColor(severity: Int): Color = AtlasColors.severityColor(severity)

internal fun widgetSeverityOnColor(severity: Int): Color = AtlasColors.severityOnColor(severity)
