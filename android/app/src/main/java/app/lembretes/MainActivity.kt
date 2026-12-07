package app.lembretes

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import app.lembretes.ui.LembretesTheme
import app.lembretes.ui.ReminderApp

class MainActivity : ComponentActivity() {
    private val focus = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier.ensureChannel(this)
        handle(intent)
        setContent {
            val prefs by SettingsStore.flow(this).collectAsState()
            val systemDark = isSystemInDarkTheme()
            val dark = when (prefs.theme) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // ícones da barra de status acompanham o tema escolhido
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LembretesTheme(prefs) {
                ReminderApp(focus = focus.value, onFocusConsumed = { focus.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        Store.refreshWidget(this)
    }

    private fun handle(i: Intent?) {
        i?.getStringExtra(EXTRA_FOCUS)?.takeIf { it.isNotEmpty() }?.let { focus.value = it }
    }
}
