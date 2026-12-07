package app.lembretes.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lembretes.R
import app.lembretes.Store
import app.lembretes.Thought

/** Despejo mental: pensamentos soltos, sem data. Depois viram lembrete — ou não. */
@Composable
fun InboxScreen(onBack: () -> Unit, onMakeReminder: (Thought) -> Unit) {
    val ctx = LocalContext.current
    val s = LocalStr.current
    val items by Store.inbox(ctx).collectAsState()
    var text by remember { mutableStateOf("") }

    fun add(t: String) {
        if (t.isBlank()) return
        Store.updateInbox(ctx) { listOf(Thought(text = t.trim())) + it }
        text = ""
    }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            add(said.replaceFirstChar { it.titlecase(s.locale) })
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s.back) }
            Spacer(Modifier.width(4.dp))
            Text("🧠 ${s.inboxTitle}", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            s.inboxExplain,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(s.inboxHint) },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { add(text) }),
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, s.locale.toLanguageTag())
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, s.inboxHint)
                        try {
                            voice.launch(intent)
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(ctx, s.voiceUnavailable, Toast.LENGTH_LONG).show()
                        }
                    }) { Icon(painterResource(R.drawable.ic_mic), s.voice, tint = MaterialTheme.colorScheme.primary) }
                    if (text.isNotBlank()) {
                        IconButton(onClick = { add(text) }) {
                            Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
        )
        Spacer(Modifier.padding(top = 12.dp))
        if (items.isEmpty()) {
            Text(
                s.inboxEmpty,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 32.dp),
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            items(items, key = { it.id }) { t ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
                        Text(t.text, fontSize = 16.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                DateUtils.getRelativeTimeSpanString(t.createdAt).toString(),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { Store.updateInbox(ctx) { l -> l.filterNot { it.id == t.id } } }) {
                                Icon(Icons.Filled.Delete, s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(onClick = { onMakeReminder(t) }) { Text(s.toReminder) }
                        }
                    }
                }
            }
        }
    }
}
