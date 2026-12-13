package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val OledDarkColorScheme = darkColorScheme(
    primary = ElectricIndigo,
    onPrimary = Color.White,
    primaryContainer = ElectricIndigoContainer,
    onPrimaryContainer = OnElectricIndigoContainer,
    secondary = AcademicCyan,
    onSecondary = Color(0xFF04202B),
    secondaryContainer = AcademicCyanContainer,
    onSecondaryContainer = OnAcademicCyanContainer,
    tertiary = FocusAmber,
    onTertiary = Color(0xFF241600),
    tertiaryContainer = FocusAmberContainer,
    onTertiaryContainer = OnFocusAmberContainer,
    background = OledBackground,
    onBackground = OledOnBackground,
    surface = OledSurface,
    onSurface = OledOnBackground,
    surfaceVariant = OledSurfaceContainer,
    onSurfaceVariant = OledOnSurfaceVariant,
    surfaceContainerLowest = OledBackground,
    surfaceContainerLow = OledSurfaceContainerLow,
    surfaceContainer = OledSurfaceContainer,
    surfaceContainerHigh = OledSurfaceContainerHigh,
    surfaceContainerHighest = OledSurfaceContainerHighest,
    outline = OledOutline,
    outlineVariant = OledOutlineVariant,
    error = ErrorRose,
    onError = Color.White,
    errorContainer = ErrorRoseContainer,
    onErrorContainer = OnErrorRoseContainer
)

private val CleanPaperLightColorScheme = lightColorScheme(
    primary = DeepIndigoLightPrimary,
    onPrimary = Color.White,
    primaryContainer = DeepIndigoLightContainer,
    onPrimaryContainer = OnDeepIndigoLightContainer,
    secondary = DeepCyanLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = DeepCyanLightContainer,
    onSecondaryContainer = OnDeepCyanLightContainer,
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = PaperBackground,
    onBackground = PaperOnBackground,
    surface = PaperSurface,
    onSurface = PaperOnBackground,
    surfaceVariant = PaperSurfaceContainerLow,
    onSurfaceVariant = PaperOnSurfaceVariant,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperSurfaceContainerLow,
    surfaceContainer = PaperSurfaceContainer,
    surfaceContainerHigh = PaperSurfaceContainerHigh,
    surfaceContainerHighest = PaperSurfaceContainerHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

val MasterSolveShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MasterSolveTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) OledDarkColorScheme else CleanPaperLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MasterSolveTypography,
        shapes = MasterSolveShapes,
        content = content
    )
}
