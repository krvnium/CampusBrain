package tech.krvnium.campusbrain.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF1E293B)
private val Indigo = Color(0xFF4338CA)
private val SoftIndigo = Color(0xFFC7D2FE)
private val Cyan = Color(0xFF0E7490)
private val SoftCyan = Color(0xFF67E8F9)

val LightColorScheme = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    secondary = Cyan,
    onSecondary = Color.White,
    tertiary = Color(0xFF7C3AED),
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE2E8F0),
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
)

val DarkColorScheme = darkColorScheme(
    primary = SoftIndigo,
    onPrimary = Color(0xFF1E1B4B),
    secondary = SoftCyan,
    onSecondary = Color(0xFF083344),
    tertiary = Color(0xFFD8B4FE),
    background = Color(0xFF0F172A),
    surface = Color(0xFF111827),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569),
)
