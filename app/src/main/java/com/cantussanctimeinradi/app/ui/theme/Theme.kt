package com.cantussanctimeinradi.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CantusLightColorScheme = lightColorScheme(
    primary = Rubric,
    onPrimary = PaperFolio,
    primaryContainer = RubricSoft,
    onPrimaryContainer = RubricHover,
    secondary = InkPrimary,
    onSecondary = PaperFolio,
    secondaryContainer = PaperSurface,
    onSecondaryContainer = InkPrimary,
    tertiary = ForestSuccess,
    onTertiary = PaperFolio,
    background = PaperCanvas,
    onBackground = InkPrimary,
    surface = PaperFolio,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = InkSecondary,
    outline = Hairline,
    outlineVariant = HairlineStrong,
    error = Rubric,
    onError = PaperFolio
)

private val CantusShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun CantusMeinradTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CantusLightColorScheme,
        typography = AppTypography,
        shapes = CantusShapes,
        content = content
    )
}
