package com.mizan.atlas.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mizan.atlas.R

object AtlasColors {
    val DarkBackground = Color(0xFF0B0E11)
    val DarkSurface = Color(0xFF12161B)
    val DarkSurfaceVariant = Color(0xFF1A2028)
    val DarkOutline = Color(0xFF758393)
    val DarkOutlineVariant = Color(0xFF627080)
    val DarkOnSurface = Color(0xFFE8EDF2)
    val DarkOnSurfaceVariant = Color(0xFF9AA6B2)
    val DarkPrimary = Color(0xFF4DA3FF)
    val DarkOnPrimary = Color(0xFF061322)

    val LightBackground = Color(0xFFF4F6F8)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEAEFF4)
    val LightOutline = Color(0xFF74808D)
    val LightOutlineVariant = Color(0xFF798592)
    val LightOnSurface = Color(0xFF11161C)
    val LightOnSurfaceVariant = Color(0xFF4E5A66)
    val LightPrimary = Color(0xFF0052E0)
    val LightOnPrimary = Color(0xFFFFFFFF)

    val Severity0 = Color(0xFF5B6773)
    val Severity1 = Color(0xFF2E9E6B)
    val Severity2 = Color(0xFFD99B26)
    val Severity3 = Color(0xFFE06324)
    val Severity4 = Color(0xFFD93636)

    val DarkPositive = Color(0xFF4ADE80)
    val LightPositive = Color(0xFF137333)
    val DarkNegative = Color(0xFFFF6B6B)
    val LightNegative = Color(0xFFC5221F)

    val LayerEarthquake = Color(0xFF38BDF8)
    val LayerWildfire = Color(0xFFFB923C)
    val LayerDisaster = Color(0xFFF43F5E)
    val LayerWeatherAlert = Color(0xFF6366F1)
    val LayerConflict = Color(0xFFD946EF)
    val LayerOutage = Color(0xFF14B8A6)
    val LayerEonet = Color(0xFF10B981)
    val LayerFlights = Color(0xFFFACC15)

    val LayerEarthquakeStroke = Color(0xFF38BDF8)
    val LayerWildfireStroke = Color(0xFFFB923C)
    val LayerDisasterStroke = Color(0xFFF43F5E)
    val LayerWeatherAlertStroke = Color(0xFF6366F1)
    val LayerConflictStroke = Color(0xFFD946EF)
    val LayerOutageStroke = Color(0xFF14B8A6)
    val LayerEonetStroke = Color(0xFF34D399)
    val LayerFlightsStroke = Color(0xFFFDE047)

    val DarkPrimaryContainer = Color(0xFF15385C)
    val DarkOnPrimaryContainer = Color(0xFFD6E9FF)
    val DarkSecondary = Color(0xFF7DD3FC)
    val DarkOnSecondary = Color(0xFF06202E)
    val DarkSecondaryContainer = Color(0xFF1C2B3A)
    val DarkOnSecondaryContainer = Color(0xFFD7E6F5)
    val DarkTertiary = Color(0xFF2DD4BF)
    val DarkOnTertiary = Color(0xFF042420)
    val DarkTertiaryContainer = Color(0xFF133834)
    val DarkOnTertiaryContainer = Color(0xFFCCFBF1)

    val LightPrimaryContainer = Color(0xFFD8E6FF)
    val LightOnPrimaryContainer = Color(0xFF001C4D)
    val LightSecondary = Color(0xFF2B5B84)
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFDCE7F3)
    val LightOnSecondaryContainer = Color(0xFF102438)
    val LightTertiary = Color(0xFF0F766E)
    val LightOnTertiary = Color(0xFFFFFFFF)
    val LightTertiaryContainer = Color(0xFFCCFBF1)
    val LightOnTertiaryContainer = Color(0xFF042F2E)

    fun severityColor(level: Int): Color = when (level.coerceIn(0, 4)) {
        0 -> Severity0
        1 -> Severity1
        2 -> Severity2
        3 -> Severity3
        else -> Severity4
    }

    fun severityOnColor(level: Int): Color = when (level.coerceIn(0, 4)) {
        1, 2, 3 -> LightOnSurface
        else -> Color.White
    }

    fun marketChangeColor(isPositive: Boolean, isDark: Boolean): Color = when {
        isPositive && isDark -> DarkPositive
        isPositive -> LightPositive
        isDark -> DarkNegative
        else -> LightNegative
    }
}

object AtlasSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val minTouchTarget = 48.dp
    val maxReadableWidth = 720.dp
    val compactMessageMaxWidth = 420.dp
    val sidePaneWidth = 360.dp
    val shimmerLineHeight = 20.dp
    val iconSmall = 16.dp
    val statusDot = 8.dp
    val paneTonalElevation = 1.dp
    val newsThumbnail = 76.dp
    val newsHeroImageHeight = 200.dp
    val marketChartHeight = 88.dp
}

object AtlasRadius {
    val control = 8.dp
    val card = 12.dp
    val sheet = 16.dp
}

val AtlasShapes = Shapes(
    small = RoundedCornerShape(AtlasRadius.control),
    medium = RoundedCornerShape(AtlasRadius.card),
    large = RoundedCornerShape(AtlasRadius.sheet),
)

val AtlasDarkColorScheme = darkColorScheme(
    primary = AtlasColors.DarkPrimary,
    onPrimary = AtlasColors.DarkOnPrimary,
    primaryContainer = AtlasColors.DarkPrimaryContainer,
    onPrimaryContainer = AtlasColors.DarkOnPrimaryContainer,
    secondary = AtlasColors.DarkSecondary,
    onSecondary = AtlasColors.DarkOnSecondary,
    secondaryContainer = AtlasColors.DarkSecondaryContainer,
    onSecondaryContainer = AtlasColors.DarkOnSecondaryContainer,
    tertiary = AtlasColors.DarkTertiary,
    onTertiary = AtlasColors.DarkOnTertiary,
    tertiaryContainer = AtlasColors.DarkTertiaryContainer,
    onTertiaryContainer = AtlasColors.DarkOnTertiaryContainer,
    background = AtlasColors.DarkBackground,
    onBackground = AtlasColors.DarkOnSurface,
    surface = AtlasColors.DarkSurface,
    onSurface = AtlasColors.DarkOnSurface,
    surfaceVariant = AtlasColors.DarkSurfaceVariant,
    onSurfaceVariant = AtlasColors.DarkOnSurfaceVariant,
    surfaceTint = AtlasColors.DarkPrimary,
    surfaceContainerLowest = Color(0xFF080A0D),
    surfaceContainerLow = AtlasColors.DarkSurface,
    surfaceContainer = Color(0xFF161B22),
    surfaceContainerHigh = AtlasColors.DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF212934),
    outline = AtlasColors.DarkOutline,
    outlineVariant = AtlasColors.DarkOutlineVariant,
    error = AtlasColors.Severity4,
    onError = Color.White,
    errorContainer = Color(0xFF4A151B),
    onErrorContainer = Color(0xFFFFDADA),
)

val AtlasLightColorScheme = lightColorScheme(
    primary = AtlasColors.LightPrimary,
    onPrimary = AtlasColors.LightOnPrimary,
    primaryContainer = AtlasColors.LightPrimaryContainer,
    onPrimaryContainer = AtlasColors.LightOnPrimaryContainer,
    secondary = AtlasColors.LightSecondary,
    onSecondary = AtlasColors.LightOnSecondary,
    secondaryContainer = AtlasColors.LightSecondaryContainer,
    onSecondaryContainer = AtlasColors.LightOnSecondaryContainer,
    tertiary = AtlasColors.LightTertiary,
    onTertiary = AtlasColors.LightOnTertiary,
    tertiaryContainer = AtlasColors.LightTertiaryContainer,
    onTertiaryContainer = AtlasColors.LightOnTertiaryContainer,
    background = AtlasColors.LightBackground,
    onBackground = AtlasColors.LightOnSurface,
    surface = AtlasColors.LightSurface,
    onSurface = AtlasColors.LightOnSurface,
    surfaceVariant = AtlasColors.LightSurfaceVariant,
    onSurfaceVariant = AtlasColors.LightOnSurfaceVariant,
    surfaceTint = AtlasColors.LightPrimary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FB),
    surfaceContainer = Color(0xFFF0F4F8),
    surfaceContainerHigh = AtlasColors.LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE1E8F0),
    outline = AtlasColors.LightOutline,
    outlineVariant = AtlasColors.LightOutlineVariant,
    error = AtlasColors.Severity4,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@OptIn(ExperimentalTextApi::class)
val AtlasFontFamily = FontFamily(
    Font(
        resId = R.font.ibm_plex_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.ibm_plex_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.ibm_plex_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

val AtlasTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = AtlasFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = AtlasFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle(
        fontFamily = AtlasFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = AtlasFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
)
