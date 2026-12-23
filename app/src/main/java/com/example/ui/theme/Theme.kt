package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = InkBlue,
    onPrimary = Color.White,
    primaryContainer = InkBlueContainer,
    onPrimaryContainer = OnInkBlueContainer,
    secondary = Terracotta,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = SageGreen,
    onTertiary = Color.White,
    tertiaryContainer = SageGreenContainer,
    onTertiaryContainer = OnSageGreenContainer,
    background = ParchmentBackground,
    onBackground = InkText,
    surface = WarmSurface,
    onSurface = InkText,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedWarmText,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight
)

private val DarkColors = darkColorScheme(
    primary = NightInkPrimary,
    onPrimary = Color(0xFF0A2440),
    primaryContainer = NightInkPrimaryContainer,
    onPrimaryContainer = NightOnPrimaryContainer,
    secondary = NightTerracotta,
    onSecondary = Color(0xFF3E180B),
    secondaryContainer = NightTerracottaContainer,
    onSecondaryContainer = NightOnTerracottaContainer,
    tertiary = NightSage,
    onTertiary = Color(0xFF082E1E),
    tertiaryContainer = NightSageContainer,
    onTertiaryContainer = NightOnSageContainer,
    background = NightInkBackground,
    onBackground = NightText,
    surface = NightInkSurface,
    onSurface = NightText,
    surfaceVariant = NightInkSurfaceVariant,
    onSurfaceVariant = NightMutedText,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
    error = ErrorDark,
    errorContainer = ErrorContainerDark
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun YadNegarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    // Enforce RTL layout for authentic Persian stationery UX
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
