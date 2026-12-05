package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = FlashYellow,
    onPrimary = OnFlashYellow,
    primaryContainer = ObsidianSurfaceHigh,
    onPrimaryContainer = FlashYellow,
    secondary = SnapCyan,
    onSecondary = OnFlashYellow,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = SnapCyan,
    tertiary = SnapCoral,
    onTertiary = InkWhite,
    background = ObsidianBg,
    onBackground = InkWhite,
    surface = ObsidianSurface,
    onSurface = InkWhite,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = InkMuted,
    outline = ObsidianOutline,
    error = SnapCoral,
    onError = InkWhite
)

private val LightColorScheme = lightColorScheme(
    primary = FlashYellow,
    onPrimary = OnFlashYellow,
    primaryContainer = CloudSurfaceLow,
    onPrimaryContainer = InkDark,
    secondary = SnapCyan,
    onSecondary = OnFlashYellow,
    secondaryContainer = CloudSurfaceLow,
    onSecondaryContainer = InkDark,
    tertiary = SnapCoral,
    onTertiary = CloudSurface,
    background = CloudBg,
    onBackground = InkDark,
    surface = CloudSurface,
    onSurface = InkDark,
    surfaceVariant = CloudSurfaceLow,
    onSurfaceVariant = InkDarkMuted,
    outline = CloudOutline,
    error = SnapCoral,
    onError = CloudSurface
)

val FlashChatShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FlashChatTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme || isSystemInDarkTheme()) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FlashChatTypography,
        shapes = FlashChatShapes,
        content = content
    )
}
