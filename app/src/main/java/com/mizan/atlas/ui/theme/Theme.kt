package com.mizan.atlas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun AtlasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AtlasDarkColorScheme else AtlasLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AtlasTypography,
        shapes = AtlasShapes,
        content = content,
    )
}
