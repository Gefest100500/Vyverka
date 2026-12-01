package com.vyverka.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Палитра «Кор»: тёмный фон, графитовые карточки, фирменный красный. */
object CoreColors {
    val Bg = Color(0xFF1B1B1B)
    val Card = Color(0xFF222222)
    val Sidebar = Color(0xFF2A2A2A)
    val Text = Color(0xFFE0E0E0)
    val TextDim = Color(0xFFA0A0A0)
    val Accent = Color(0xFFD42626)
    val AccentDark = Color(0xFFB71C1C)
    val Border = Color(0xFF333333)
    val Success = Color(0xFF4CAF50)
    val Error = Color(0xFFFF5252)
}

private val DarkColors = darkColorScheme(
    primary = CoreColors.Accent,
    onPrimary = Color.White,
    primaryContainer = CoreColors.AccentDark,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFE0A040),
    onSecondary = Color(0xFF1A1206),
    secondaryContainer = Color(0xFF3A2E12),
    onSecondaryContainer = Color(0xFFF3D9A8),
    tertiary = CoreColors.Success,
    onTertiary = Color(0xFF04231A),
    tertiaryContainer = Color(0xFF14351F),
    onTertiaryContainer = Color(0xFF9DF3D2),
    background = CoreColors.Bg,
    onBackground = CoreColors.Text,
    surface = CoreColors.Card,
    onSurface = CoreColors.Text,
    surfaceVariant = CoreColors.Sidebar,
    onSurfaceVariant = CoreColors.TextDim,
    outline = CoreColors.Border,
    error = CoreColors.Error,
    errorContainer = Color(0xFF3A1616),
    onErrorContainer = Color(0xFFFFC9C9),
)

private val LightColors = lightColorScheme(
    primary = CoreColors.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFBDADA),
    onPrimaryContainer = Color(0xFF3A0A0A),
    secondary = Color(0xFF8A5A12),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE6C6),
    onSecondaryContainer = Color(0xFF2B1B03),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC6EFCE),
    onTertiaryContainer = Color(0xFF052E16),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF141414),
    surface = Color.White,
    onSurface = Color(0xFF141414),
    surfaceVariant = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFF5A5A5A),
    outline = Color(0xFFC4C4C4),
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
