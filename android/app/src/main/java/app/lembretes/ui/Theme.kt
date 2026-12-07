package app.lembretes.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    background = Color(0xFFF4F5F9),
    surface = Color.White,
    surfaceContainerLow = Color.White,
    onSurfaceVariant = Color(0xFF6B6F7B),
    error = Color(0xFFDC2626),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8B85FF),
    onPrimary = Color(0xFF14123A),
    background = Color(0xFF121317),
    surface = Color(0xFF1C1D23),
    surfaceContainerLow = Color(0xFF1C1D23),
    onSurfaceVariant = Color(0xFF979BAB),
    error = Color(0xFFF87171),
)

@Composable
fun LembretesTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
