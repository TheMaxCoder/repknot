package com.repknot.app.ui.theme

import android.os.Build
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

internal val RepknotColors = darkColorScheme(
    primary = Color(0xFFC6D6A4),
    onPrimary = Color(0xFF283219),
    background = Color(0xFF171715),
    onBackground = Color(0xFFE8E5DE),
    surface = Color(0xFF171715),
    onSurface = Color(0xFFE8E5DE),
    surfaceVariant = Color(0xFF292925),
    onSurfaceVariant = Color(0xFFC5C5BA),
    // The glows and solid surfaces need containers as deep as the wallpaper schemes' (tone 30 and below).
    primaryContainer = Color(0xFF414D29),
    onPrimaryContainer = Color(0xFFE2F0C0),
    secondary = Color(0xFFC3C9AC),
    onSecondary = Color(0xFF2D321F),
    secondaryContainer = Color(0xFF434834),
    onSecondaryContainer = Color(0xFFDFE5C6),
    tertiary = Color(0xFFA2D0C4),
    onTertiary = Color(0xFF07372F),
    tertiaryContainer = Color(0xFF224E45),
    onTertiaryContainer = Color(0xFFBDECDF),
    surfaceContainerLowest = Color(0xFF0E0E0C),
    surfaceContainerLow = Color(0xFF1B1B18),
    surfaceContainer = Color(0xFF20201C),
    surfaceContainerHigh = Color(0xFF2A2A26),
    surfaceContainerHighest = Color(0xFF353530),
)

/** Always dark; use wallpaper colors where available. */
@Composable
fun RepknotTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = remember(context, LocalConfiguration.current) {
        (if (Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(context) else RepknotColors).withSolidTint()
    }
    MaterialTheme(colorScheme = colors, typography = RepknotTypography, content = content)
}
