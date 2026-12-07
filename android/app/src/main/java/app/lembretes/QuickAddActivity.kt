package app.lembretes

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.lembretes.ui.EditorSheet
import app.lembretes.ui.LembretesTheme
import java.util.UUID

/**
 * Janela que o "+" do widget abre por cima da tela inicial, só para escrever o lembrete.
 * O Android não permite digitar dentro de um widget; ao salvar ou fechar, volta para a tela inicial.
 */
const val EXTRA_VOICE = "voice"

class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val voice = intent.getBooleanExtra(EXTRA_VOICE, false)
        setContent {
            val prefs by SettingsStore.flow(this).collectAsState()
            LembretesTheme(prefs) {
                EditorSheet(
                    initial = Reminder(id = "", title = ""),
                    isNew = true,
                    onDismiss = { finish() },
                    onSave = { r ->
                        Store.update(this) {
                            it + r.copy(id = UUID.randomUUID().toString(), createdAt = System.currentTimeMillis())
                        }
                        finish()
                    },
                    onSaveThought = { text ->
                        Store.updateInbox(this) { listOf(Thought(text = text)) + it }
                        Toast.makeText(this, strings(prefs.lang).savedToInbox, Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    startWithVoice = voice,
                )
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }
}
