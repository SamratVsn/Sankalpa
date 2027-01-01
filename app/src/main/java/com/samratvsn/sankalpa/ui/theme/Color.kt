package com.samratvsn.sankalpa.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Earthen palette — see DESIGNS.md §3
val EarthenLightColors = lightColorScheme(
    primary = Color(0xFF7A5C3E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3DFC8),
    onPrimaryContainer = Color(0xFF2C1B0C),
    secondary = Color(0xFF5E6B4F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE6CD),
    onSecondaryContainer = Color(0xFF1B2413),
    tertiary = Color(0xFF9A6A4F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF6DCCB),
    onTertiaryContainer = Color(0xFF3A1D0E),
    background = Color(0xFFFAF4EA),
    onBackground = Color(0xFF2B241C),
    surface = Color(0xFFFAF4EA),
    onSurface = Color(0xFF2B241C),
    surfaceVariant = Color(0xFFEDE3D3),
    onSurfaceVariant = Color(0xFF5A5044),
    outline = Color(0xFF8A7C6B),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

val EarthenDarkColors = darkColorScheme(
    primary = Color(0xFFE5C29F),
    onPrimary = Color(0xFF422D14),
    primaryContainer = Color(0xFF5A4326),
    onPrimaryContainer = Color(0xFFF3DFC8),
    secondary = Color(0xFFBCCBAA),
    onSecondary = Color(0xFF2A3520),
    secondaryContainer = Color(0xFF404D36),
    onSecondaryContainer = Color(0xFFDDE6CD),
    tertiary = Color(0xFFE8B99C),
    onTertiary = Color(0xFF4A2817),
    tertiaryContainer = Color(0xFF643F2B),
    onTertiaryContainer = Color(0xFFF6DCCB),
    background = Color(0xFF1A1612),
    onBackground = Color(0xFFEDE3D3),
    surface = Color(0xFF1A1612),
    onSurface = Color(0xFFEDE3D3),
    surfaceVariant = Color(0xFF3A332B),
    onSurfaceVariant = Color(0xFFD3C5B4),
    outline = Color(0xFF9C8E7D),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

// Fixed share-card parchment colors (always light, regardless of app theme)
val ShareParchment = Color(0xFFFAF4EA)
val ShareBark = Color(0xFF2B241C)
val ShareClay = Color(0xFF7A5C3E)
val ShareMoss = Color(0xFF5E6B4F)
val ShareMuted = Color(0xFF5A5044)
