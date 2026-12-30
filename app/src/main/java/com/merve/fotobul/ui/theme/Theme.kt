package com.merve.fotobul.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Day = lightColorScheme(
    primary = Indigo, onPrimary = Color.White,
    primaryContainer = Lavender, onPrimaryContainer = Color(0xFF35359E),
    secondary = Navy, onSecondary = Color.White,
    background = Mist, onBackground = Navy,
    surface = Color.White, onSurface = Navy,
    surfaceVariant = Mist, onSurfaceVariant = Color(0xFF53617B),
    outline = Color(0xFF8591A8), outlineVariant = Color(0xFFDFE4EF),
    surfaceContainerHigh = Color.White
)

private val Night = darkColorScheme(
    primary = Color(0xFFBEC4FF), onPrimary = Navy,
    primaryContainer = Color(0xFF343978), onPrimaryContainer = Lavender,
    secondary = Lavender, onSecondary = Navy,
    background = Color(0xFF0D162D), onBackground = Mist,
    surface = Color(0xFF192642), onSurface = Mist,
    surfaceVariant = Color(0xFF233353), onSurfaceVariant = Color(0xFFC4CCE0),
    outline = Color(0xFF929DB8), outlineVariant = Color(0xFF334363),
    surfaceContainerHigh = Color(0xFF192642)
)

@Composable
fun FotoBulTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) Night else Day, typography = Typography, content = content)
}
