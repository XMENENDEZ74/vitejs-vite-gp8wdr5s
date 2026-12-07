package app.lembretes.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.lembretes.Lang
import app.lembretes.Prefs
import app.lembretes.Str
import app.lembretes.ThemeMode
import app.lembretes.lighten
import app.lembretes.strings

/** Textos no idioma escolhido e configurações atuais, disponíveis para todas as telas. */
val LocalStr = staticCompositionLocalOf { strings(Lang.PT) }
val LocalPrefs = staticCompositionLocalOf { Prefs() }

@Composable
fun LembretesTheme(prefs: Prefs, content: @Composable () -> Unit) {
    val dark = when (prefs.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = prefs.accent.color
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(lighten(accent, 0.35f)),
            onPrimary = Color(0xFF111111),
            background = Color(0xFF121317),
            surface = Color(0xFF1C1D23),
            surfaceContainerLow = Color(0xFF1C1D23),
            onSurfaceVariant = Color(0xFF979BAB),
            error = Color(0xFFF87171),
        )
    } else {
        lightColorScheme(
            primary = Color(accent),
            onPrimary = Color.White,
            background = Color(0xFFF4F5F9),
            surface = Color.White,
            surfaceContainerLow = Color.White,
            onSurfaceVariant = Color(0xFF6B6F7B),
            error = Color(0xFFDC2626),
        )
    }
    CompositionLocalProvider(LocalStr provides strings(prefs.lang), LocalPrefs provides prefs) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
