package dev.community.dionative.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DioDarkColorScheme = darkColorScheme(
    primary = DioViolet,
    onPrimary = DioTextPrimary,
    primaryContainer = DioViolet.copy(alpha = 0.22f),
    onPrimaryContainer = DioTextPrimary,
    secondary = DioMagenta,
    onSecondary = DioTextPrimary,
    secondaryContainer = DioMagenta.copy(alpha = 0.20f),
    onSecondaryContainer = DioTextPrimary,
    tertiary = DioEmerald,
    background = DioBackground,
    onBackground = DioTextPrimary,
    surface = DioSurface,
    onSurface = DioTextPrimary,
    surfaceVariant = DioSurfaceVariant,
    onSurfaceVariant = DioTextSecondary,
    outline = DioBorder,
    outlineVariant = DioBorder.copy(alpha = 0.6f)
)

@Composable
fun DioNativeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DioDarkColorScheme,
        typography = DioTypography,
        content = content
    )
}
