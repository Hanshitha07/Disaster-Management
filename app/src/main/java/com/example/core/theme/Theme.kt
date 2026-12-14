package com.example.core.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AstraLightColorScheme = lightColorScheme(
    primary = AstraNavy,
    onPrimary = Color.White,
    primaryContainer = AstraSlateLight,
    onPrimaryContainer = AstraNavyDark,
    secondary = AstraCoral,
    onSecondary = AstraNavyDark,
    secondaryContainer = AstraCoralSoft,
    onSecondaryContainer = AstraNavyDark,
    tertiary = AstraSlate,
    onTertiary = Color.White,
    background = AstraOffWhite,
    onBackground = AstraCharcoal,
    surface = AstraCardWhite,
    onSurface = AstraCharcoal,
    surfaceVariant = Color(0xFFECEFE9),
    onSurfaceVariant = AstraMutedText,
    outline = AstraBorder,
    error = AstraEmergencyRed,
    onError = Color.White,
    errorContainer = AstraEmergencyRedBg,
    onErrorContainer = AstraEmergencyRed
)

val AstraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AstraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AstraLightColorScheme,
        typography = AstraTypography,
        shapes = AstraShapes,
        content = content
    )
}
