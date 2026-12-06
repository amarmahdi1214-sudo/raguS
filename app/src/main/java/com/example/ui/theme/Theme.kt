package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GlucoseSemanticColors(
    val inRange: Color,
    val inRangeContainer: Color,
    val low: Color,
    val lowContainer: Color,
    val elevated: Color,
    val elevatedContainer: Color,
    val high: Color,
    val highContainer: Color
)

val LocalGlucoseColors = staticCompositionLocalOf {
    GlucoseSemanticColors(
        inRange = GlucoseInRangeLight,
        inRangeContainer = GlucoseInRangeContainerLight,
        low = GlucoseLowLight,
        lowContainer = GlucoseLowContainerLight,
        elevated = GlucoseElevatedLight,
        elevatedContainer = GlucoseElevatedContainerLight,
        high = GlucoseHighLight,
        highContainer = GlucoseHighContainerLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = OnTealPrimaryLight,
    primaryContainer = TealPrimaryContainerLight,
    onPrimaryContainer = OnTealPrimaryContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = OnSlateSecondaryLight,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = OnSlateSecondaryContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = OnAmberTertiaryLight,
    tertiaryContainer = AmberTertiaryContainerLight,
    onTertiaryContainer = OnAmberTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = GlucoseLowLight,
    errorContainer = GlucoseLowContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = OnTealPrimaryDark,
    primaryContainer = TealPrimaryContainerDark,
    onPrimaryContainer = OnTealPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSlateSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = OnSlateSecondaryContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberTertiaryContainerDark,
    onTertiaryContainer = OnAmberTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = GlucoseLowDark,
    errorContainer = GlucoseLowContainerDark
)

private val GlucoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GlucoTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val glucoseColors = if (darkTheme) {
        GlucoseSemanticColors(
            inRange = GlucoseInRangeDark,
            inRangeContainer = GlucoseInRangeContainerDark,
            low = GlucoseLowDark,
            lowContainer = GlucoseLowContainerDark,
            elevated = GlucoseElevatedDark,
            elevatedContainer = GlucoseElevatedContainerDark,
            high = GlucoseHighDark,
            highContainer = GlucoseHighContainerDark
        )
    } else {
        GlucoseSemanticColors(
            inRange = GlucoseInRangeLight,
            inRangeContainer = GlucoseInRangeContainerLight,
            low = GlucoseLowLight,
            lowContainer = GlucoseLowContainerLight,
            elevated = GlucoseElevatedLight,
            elevatedContainer = GlucoseElevatedContainerLight,
            high = GlucoseHighLight,
            highContainer = GlucoseHighContainerLight
        )
    }

    CompositionLocalProvider(LocalGlucoseColors provides glucoseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlucoTypography,
            shapes = GlucoShapes,
            content = content
        )
    }
}
