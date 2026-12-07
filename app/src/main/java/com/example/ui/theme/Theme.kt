package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KidStorybookColorScheme = lightColorScheme(
    primary = SunshineOrange,
    onPrimary = Color.White,
    primaryContainer = SunnyYellowLight,
    onPrimaryContainer = DeepNavyText,
    secondary = SkyBlue,
    onSecondary = Color.White,
    secondaryContainer = SkyBlueLight,
    onSecondaryContainer = DeepNavyText,
    tertiary = GrassGreen,
    onTertiary = Color.White,
    tertiaryContainer = GrassGreenLight,
    onTertiaryContainer = DeepNavyText,
    background = WarmCreamBg,
    onBackground = DeepNavyText,
    surface = CardSurfaceWhite,
    onSurface = DeepNavyText,
    surfaceVariant = Color(0xFFF5EFE0),
    onSurfaceVariant = MutedSlateText
)

val KidShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KidStorybookColorScheme,
        typography = Typography,
        shapes = KidShapes,
        content = content
    )
}
