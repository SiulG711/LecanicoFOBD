package com.mecanico.obd.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Esquema = darkColorScheme(
    primary = Color(0xFFFF9800),
    onPrimary = Color(0xFF1A1A1A),
    secondary = Color(0xFF4FC3F7),
    onSecondary = Color(0xFF1A1A1A),
    background = Color(0xFF121417),
    onBackground = Color(0xFFECEFF1),
    surface = Color(0xFF1C2026),
    onSurface = Color(0xFFECEFF1),
    surfaceVariant = Color(0xFF262C34),
    onSurfaceVariant = Color(0xFFB0BEC5),
    error = Color(0xFFFF5252),
    onError = Color(0xFF1A1A1A)
)

@Composable
fun MecanicoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Esquema, content = content)
}
