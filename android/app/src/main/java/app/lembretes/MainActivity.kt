package app.lembretes

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import app.lembretes.ui.LembretesTheme
import app.lembretes.ui.ReminderApp

class MainActivity : ComponentActivity() {
    private val focus = mutableStateOf<String?>(null)
    private val newTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier.ensureChannel(this)
        handle(intent)
        setContent {
            LembretesTheme {
                ReminderApp(
                    focus = focus.value,
                    newTick = newTick.intValue,
                    onFocusConsumed = { focus.value = null },
                )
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
        if (i == null) return
        i.getStringExtra(EXTRA_FOCUS)?.takeIf { it.isNotEmpty() }?.let { focus.value = it }
        if (i.getBooleanExtra(EXTRA_NEW, false)) newTick.intValue++
    }
}
