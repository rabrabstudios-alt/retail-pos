package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RetailLightColorScheme = lightColorScheme(
    primary = RetailGoFreshGreen,
    onPrimary = Color.White,
    primaryContainer = MintContainerLight,
    onPrimaryContainer = RetailGoDeepGreen,
    secondary = RetailGoDeepGreen,
    onSecondary = Color.White,
    secondaryContainer = SlateTealLight,
    onSecondaryContainer = RetailGoDeepGreen,
    tertiary = RetailGoOrange,
    onTertiary = Color.White,
    tertiaryContainer = RetailGoOrangeLight,
    onTertiaryContainer = RetailGoOrangeDark,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonLight,
    onErrorContainer = AlertCrimsonDark,
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight
)

private val RetailDarkColorScheme = darkColorScheme(
    primary = MintGlow,
    onPrimary = RetailGoDeepGreen,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = MintContainerLight,
    secondary = RetailGoEmeraldBright,
    onSecondary = RetailGoDeepGreen,
    secondaryContainer = SlateTealDark,
    onSecondaryContainer = SlateTealLight,
    tertiary = RetailGoOrange,
    onTertiary = Color.White,
    tertiaryContainer = RetailGoOrangeDark,
    onTertiaryContainer = RetailGoOrangeLight,
    error = Color(0xFFF87171),
    onError = AlertCrimsonDark,
    errorContainer = AlertCrimsonDark,
    onErrorContainer = AlertCrimsonLight,
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark
)

val RetailShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RetailFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RetailDarkColorScheme else RetailLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = RetailTypography,
        shapes = RetailShapes,
        content = content
    )
}
