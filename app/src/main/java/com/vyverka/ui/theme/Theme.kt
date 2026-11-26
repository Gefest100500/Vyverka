package com.vyverka.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Sky = Color(0xFF38BDF8)
private val SkyDark = Color(0xFF0B6E99)
private val SkyLight = Color(0xFF9ADBF7)

private val Ink = Color(0xFF0F1418)
private val InkSoft = Color(0xFF161D23)
private val InkCard = Color(0xFF1F282F)
private val Paper = Color(0xFFE9EEF2)
private val Muted = Color(0xFF93A1AD)

private val Amber = Color(0xFFF5B14C)
private val AmberSoft = Color(0xFF3A2A14)
private val Red = Color(0xFFF87171)
private val RedSoft = Color(0xFF3A1A1A)

private val Green = Color(0xFF6EE7B7)
private val GreenSoft = Color(0xFF12362A)
private val GreenLight = Color(0xFFC6EFCE)
private val GreenDark = Color(0xFF15803D)

private val DarkColors = darkColorScheme(
    primary = Sky,
    onPrimary = Color(0xFF04121A),
    primaryContainer = SkyDark,
    onPrimaryContainer = Color.White,
    secondary = Amber,
    onSecondary = Color(0xFF1A1206),
    secondaryContainer = AmberSoft,
    onSecondaryContainer = Amber,
    tertiary = Green,
    onTertiary = Color(0xFF04231A),
    tertiaryContainer = GreenSoft,
    onTertiaryContainer = Color(0xFF9DF3D2),
    background = Ink,
    onBackground = Paper,
    surface = InkSoft,
    onSurface = Paper,
    surfaceVariant = InkCard,
    onSurfaceVariant = Muted,
    outline = Color(0xFF3A464F),
    error = Red,
    errorContainer = RedSoft,
    onErrorContainer = Color(0xFFFFC9C9),
)

private val LightColors = lightColorScheme(
    primary = SkyDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEFB),
    onPrimaryContainer = Color(0xFF05283A),
    secondary = Color(0xFF8A5A12),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE6C6),
    onSecondaryContainer = Color(0xFF2B1B03),
    tertiary = GreenDark,
    onTertiary = Color.White,
    tertiaryContainer = GreenLight,
    onTertiaryContainer = Color(0xFF052E16),
    background = Color(0xFFF4F7F9),
    onBackground = Color(0xFF10181D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10181D),
    surfaceVariant = Color(0xFFE7EDF1),
    onSurfaceVariant = Color(0xFF4A5964),
    outline = Color(0xFFB3C0C9),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFADAD7),
    onErrorContainer = Color(0xFF410E0B),
)

@Composable
fun VyverkaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
