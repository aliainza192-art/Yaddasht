package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Warm Paper & Ink Stationery Palette
val InkBlue = Color(0xFF1E3A5F)
val InkBlueContainer = Color(0xFFD6E4F5)
val OnInkBlueContainer = Color(0xFF0E223A)

val Terracotta = Color(0xFFC86D51)
val TerracottaContainer = Color(0xFFFBE1D6)
val OnTerracottaContainer = Color(0xFF471A0E)

val SageGreen = Color(0xFF2E7D5B)
val SageGreenContainer = Color(0xFFD2EFE1)
val OnSageGreenContainer = Color(0xFF0A3322)

val ParchmentBackground = Color(0xFFFAF7F2)
val WarmSurface = Color(0xFFFFFFFF)
val WarmSurfaceVariant = Color(0xFFF1ECE3)
val WarmOutline = Color(0xFFDCD3C6)
val WarmOutlineVariant = Color(0xFFE9E2D7)
val InkText = Color(0xFF1F242B)
val MutedWarmText = Color(0xFF666057)

// Dark Ink-Charcoal Palette
val NightInkBackground = Color(0xFF14161A)
val NightInkSurface = Color(0xFF1D2127)
val NightInkSurfaceVariant = Color(0xFF272C34)
val NightInkPrimary = Color(0xFF9AC2F5)
val NightInkPrimaryContainer = Color(0xFF203855)
val NightOnPrimaryContainer = Color(0xFFD6E4F5)
val NightTerracotta = Color(0xFFE89B82)
val NightTerracottaContainer = Color(0xFF562A1B)
val NightOnTerracottaContainer = Color(0xFFFBE1D6)
val NightSage = Color(0xFF7BC4A3)
val NightSageContainer = Color(0xFF163D2D)
val NightOnSageContainer = Color(0xFFD2EFE1)
val NightText = Color(0xFFECE8E1)
val NightMutedText = Color(0xFFA8A095)
val NightOutline = Color(0xFF424750)
val NightOutlineVariant = Color(0xFF2E333B)

val ErrorCrimson = Color(0xFFB3261E)
val ErrorContainerLight = Color(0xFFF9DEDC)
val ErrorDark = Color(0xFFF2B8B5)
val ErrorContainerDark = Color(0xFF8C1D18)

// Stationery Note Card Tints (Light & Dark aware)
data class StationeryTint(
    val lightBg: Color,
    val lightBorder: Color,
    val darkBg: Color,
    val darkBorder: Color
)

object NoteTints {
    val Ivory = StationeryTint(
        lightBg = Color(0xFFFFFFFF),
        lightBorder = Color(0xFFE8E0D5),
        darkBg = Color(0xFF1F232A),
        darkBorder = Color(0xFF333944)
    )
    val Sage = StationeryTint(
        lightBg = Color(0xFFEBF5EF),
        lightBorder = Color(0xFFC8E2D4),
        darkBg = Color(0xFF1B2B25),
        darkBorder = Color(0xFF2D4A3F)
    )
    val Sky = StationeryTint(
        lightBg = Color(0xFFEBF2FA),
        lightBorder = Color(0xFFC7DAF0),
        darkBg = Color(0xFF1A2533),
        darkBorder = Color(0xFF2C3F57)
    )
    val Sand = StationeryTint(
        lightBg = Color(0xFFFBF3E4),
        lightBorder = Color(0xFFEADAB8),
        darkBg = Color(0xFF2C2519),
        darkBorder = Color(0xFF4A3D28)
    )
    val Rose = StationeryTint(
        lightBg = Color(0xFFFBEFEB),
        lightBorder = Color(0xFFEDD0C6),
        darkBg = Color(0xFF2E201D),
        darkBorder = Color(0xFF4F342E)
    )
    val Lavender = StationeryTint(
        lightBg = Color(0xFFF2EFFA),
        lightBorder = Color(0xFFDAD3EE),
        darkBg = Color(0xFF252132),
        darkBorder = Color(0xFF3E3654)
    )
}
