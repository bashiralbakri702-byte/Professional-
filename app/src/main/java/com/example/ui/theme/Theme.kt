package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val IdeDarkColorScheme = darkColorScheme(
    primary = PhpIndigo,
    onPrimary = Color.White,
    primaryContainer = PhpIndigoContainer,
    onPrimaryContainer = PhpOnIndigoContainer,
    secondary = ServerCyan,
    onSecondary = Color(0xFF041A22),
    secondaryContainer = ServerCyanContainer,
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = ServerEmerald,
    onTertiary = Color(0xFF042419),
    tertiaryContainer = ServerEmeraldContainer,
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = IdeBackground,
    onBackground = IdeTextPrimary,
    surface = IdeSurface,
    onSurface = IdeTextPrimary,
    surfaceVariant = IdeSurfaceElevated,
    onSurfaceVariant = IdeTextSecondary,
    surfaceContainerLowest = IdeBackground,
    surfaceContainerLow = IdeSurface,
    surfaceContainer = IdeSurfaceElevated,
    surfaceContainerHigh = IdeSurfaceBright,
    outline = IdeOutline,
    outlineVariant = IdeOutlineSubtle,
    error = LogError,
    onError = Color.White,
    errorContainer = LogErrorContainer,
    onErrorContainer = Color(0xFFFEE2E2),
)

private val IdeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun PhpStudioTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = IdeDarkColorScheme,
            typography = AppTypography,
            shapes = IdeShapes,
            content = content,
        )
    }
}
