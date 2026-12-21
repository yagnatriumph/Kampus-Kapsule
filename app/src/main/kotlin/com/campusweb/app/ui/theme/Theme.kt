package com.campusweb.app.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val MidnightEditionColorScheme = darkColorScheme(
    primary = MidnightCrimson,
    onPrimary = MidnightWhite,
    primaryContainer = MidnightHeroStart,
    onPrimaryContainer = MidnightPillText,
    secondary = MidnightPink,
    onSecondary = MidnightBg,
    secondaryContainer = MidnightPillBg,
    onSecondaryContainer = MidnightPillText,
    tertiary = MidnightEyebrow,
    onTertiary = MidnightWhite,
    background = MidnightBg,
    onBackground = MidnightWhite,
    surface = MidnightBg,
    onSurface = MidnightWhite,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightCardEnd,
    surfaceContainer = MidnightCardEnd,
    surfaceContainerHigh = MidnightCardStart,
    surfaceContainerHighest = MidnightTrack,
    surfaceVariant = MidnightInputBg,
    onSurfaceVariant = MidnightMuted,
    outline = MidnightCardBorder,
    outlineVariant = MidnightHeroBorder,
    error = MidnightRiskRed,
    onError = MidnightWhite,
    errorContainer = StatusCriticalContainer,
    onErrorContainer = MidnightPillText
)

private val MidnightShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(17.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CampusWebTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = true,
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (false && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        MidnightEditionColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = MidnightShapes,
        content = content
    )
}
