package app.lembretes.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lembretes.Notifier
import app.lembretes.Reminder
import app.lembretes.Repeat
import app.lembretes.Store
import app.lembretes.complete
import app.lembretes.deckOrder
import app.lembretes.formatDate
import app.lembretes.formatTime
import app.lembretes.hourOf
import app.lembretes.localDateAsUtc
import app.lembretes.minuteOf
import app.lembretes.nextFullHour
import app.lembretes.quickTimes
import app.lembretes.snooze
import app.lembretes.withDate
import app.lembretes.withTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ReminderApp(focus: String?, newTick: Int, onFocusConsumed: () -> Unit) {
    val ctx = LocalContext.current
    val all by Store.flow(ctx).collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }

    var editing by remember { mutableStateOf<Reminder?>(null) } // id vazio = novo lembrete
    var openId by remember { mutableStateOf<String?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(newTick) { if (newTick > 0) editing = Reminder(id = "", title = "") }
    LaunchedEffect(focus) {
        if (focus != null) {
            openId = focus
            onFocusConsumed()
        }
    }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val deck = remember(all, now) { deckOrder(all, now) }
    val done = remember(all) { all.filter { it.done }.sortedByDescending { it.createdAt } }

    fun act(message: String, change: (List<Reminder>) -> List<Reminder>) {
        val snapshot = all
        Store.update(ctx, change)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val res = snackbar.showSnackbar(message, actionLabel = "Desfazer", duration = SnackbarDuration.Short)
            if (res == SnackbarResult.ActionPerformed) Store.update(ctx) { snapshot }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Lembretes", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when (deck.size) {
                            0 -> "Nada pendente 🎉"
                            1 -> "1 pendente"
                            else -> "${deck.size} pendentes"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { editing = Reminder(id = "", title = "") },
                    contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
                    modifier = Modifier.height(46.dp),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Novo", fontWeight = FontWeight.SemiBold)
                }
            }

            if (deck.isEmpty() && done.isEmpty()) EmptyState()

            if (deck.isNotEmpty()) {
                Text(
                    "Arraste → para concluir · ← para adiar 1h · toque para abrir · segure e puxe ↓ para ver o de trás",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
                )
                Deck(
                    items = deck,
                    now = now,
                    openId = openId,
                    onOpenChange = { openId = it },
                    onDone = { id -> Notifier.cancel(ctx, id); act("Concluído") { it.complete(id) } },
                    onSnooze = { id -> Notifier.cancel(ctx, id); act("Adiado 1 hora") { it.snooze(id, 60) } },
                    onEdit = { id -> editing = all.find { it.id == id } },
                    onDelete = { id -> Notifier.cancel(ctx, id); act("Apagado") { l -> l.filterNot { it.id == id } } },
                )
            }

            if (done.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showDone = !showDone }) {
                        Text("${if (showDone) "Esconder" else "Mostrar"} concluídos (${done.size})")
                    }
                    Spacer(Modifier.weight(1f))
                    if (showDone) {
                        TextButton(onClick = { act("Concluídos apagados") { l -> l.filterNot { it.done } } }) {
                            Text("Limpar", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (showDone) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                        Column {
                            done.forEach { r ->
                                Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        Store.update(ctx) { l -> l.map { if (it.id == r.id) it.copy(done = false) else it } }
                                    }) {
                                        Icon(
                                            Icons.Filled.Check, "Reabrir", tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(24.dp).clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary).padding(3.dp),
                                        )
                                    }
                                    Text(
                                        r.title,
                                        modifier = Modifier.weight(1f),
                                        textDecoration = TextDecoration.LineThrough,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IconButton(onClick = { act("Apagado") { l -> l.filterNot { it.id == r.id } } }) {
                                        Icon(Icons.Filled.Delete, "Apagar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    editing?.let { r ->
        EditorSheet(
            initial = r,
            isNew = r.id.isEmpty(),
            onDismiss = { editing = null },
            onSave = { saved ->
                editing = null
                if (r.id.isEmpty()) {
                    val created = saved.copy(id = UUID.randomUUID().toString(), createdAt = System.currentTimeMillis())
                    Store.update(ctx) { it + created }
                } else {
                    Store.update(ctx) { l -> l.map { if (it.id == saved.id) saved else it } }
                }
            },
        )
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Text("Nenhum lembrete ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Toque em + Novo para criar o primeiro.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditorSheet(initial: Reminder, isNew: Boolean, onDismiss: () -> Unit, onSave: (Reminder) -> Unit) {
    var title by remember { mutableStateOf(initial.title) }
    var notes by remember { mutableStateOf(initial.notes) }
    var due by remember { mutableStateOf(initial.due) }
    var repeat by remember { mutableStateOf(initial.repeat) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    val focus = remember { FocusRequester() }
    val base = due ?: nextFullHour(now)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (isNew) "Novo lembrete" else "Editar lembrete", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Do que você quer lembrar?") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = { Text("Detalhes (opcional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Label("Quando?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                quickTimes(now).forEach { (label, ts) ->
                    FilterChip(selected = due == ts, onClick = { due = ts }, label = { Text(label) })
                }
                FilterChip(
                    selected = due == null,
                    onClick = { due = null; repeat = Repeat.NONE },
                    label = { Text("Sem data") },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.DateRange, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(due?.let { formatDate(it) } ?: "Escolher dia", maxLines = 1)
                }
                OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.weight(1f)) {
                    Text(due?.let { formatTime(it) } ?: "Escolher hora", maxLines = 1)
                }
            }

            if (due != null) {
                Label("Repetir")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Repeat.entries.forEach { opt ->
                        FilterChip(selected = repeat == opt, onClick = { repeat = opt }, label = { Text(opt.label) })
                    }
                }
            }

            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            notes = notes.trim(),
                            due = due,
                            repeat = if (due == null) Repeat.NONE else repeat,
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
            ) {
                Text(if (isNew) "Criar lembrete" else "Salvar", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (isNew) {
            delay(350)
            runCatching { focus.requestFocus() }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = localDateAsUtc(base))
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { due = withDate(base, it) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancelar") } },
        ) { DatePicker(state) }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = hourOf(base), initialMinute = minuteOf(base), is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    due = withTime(base, state.hour, state.minute)
                    pickTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancelar") } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}
