package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Shapes
import androidx.compose.material.darkColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NougatDarkColors = darkColors(
    primary = TealAccent,
    primaryVariant = TealPrimary,
    secondary = TealAccent,
    secondaryVariant = TealPrimary,
    background = NougatBackground,
    surface = NougatSurface,
    error = RedError,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onError = Color.Black
)

// Classic Material 2 / Android 7 crisp corner radii
private val NougatShapes = Shapes(
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp)
)

@Composable
fun GlideSynthTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colors = NougatDarkColors,
        typography = AppTypography,
        shapes = NougatShapes,
        content = content
    )
}
