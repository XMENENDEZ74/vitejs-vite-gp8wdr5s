package app.lembretes

import android.os.Bundle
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
class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
