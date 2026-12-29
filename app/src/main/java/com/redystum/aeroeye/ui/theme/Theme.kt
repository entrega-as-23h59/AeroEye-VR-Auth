package com.redystum.aeroeye.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AeroEyeColorScheme = darkColorScheme(
    primary = BrandTeal,
    onPrimary = OnBrand,
    primaryContainer = Color(0xFF0B3F45),
    onPrimaryContainer = Color(0xFFA5F2EA),
    secondary = BrandBlue,
    onSecondary = OnBrand,
    background = Base,
    onBackground = Ink,
    surface = Base,
    onSurface = Ink,
    surfaceVariant = Field,
    onSurfaceVariant = InkMuted,
    surfaceTint = BrandTeal,
    surfaceContainerLowest = Base,
    surfaceContainerLow = Raised,
    surfaceContainer = Raised,
    surfaceContainerHigh = Field,
    surfaceContainerHighest = Selected,
    outline = Color(0xFF5E717D),
    outlineVariant = Hairline,
    inverseSurface = Ink,
    inverseOnSurface = Raised,
    error = Color(0xFFFF9C94),
    onError = Color(0xFF3F0705),
    errorContainer = Color(0xFF43191A),
    onErrorContainer = Color(0xFFFFDAD6)
)

/** Always dark and never tinted by the wallpaper: the logo has white lettering. */
@Composable
fun AeroEyeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AeroEyeColorScheme,
        typography = Typography,
        content = content
    )
}
