package app.lembretes.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.res.painterResource
import app.lembretes.R
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import app.lembretes.PRE_ALERT_OPTIONS
import app.lembretes.Step
import app.lembretes.VoiceParser
import app.lembretes.nextAt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lembretes.Reminder
import app.lembretes.Repeat
import app.lembretes.formatDate
import app.lembretes.formatTime
import app.lembretes.hourOf
import app.lembretes.localDateAsUtc
import app.lembretes.minuteOf
import app.lembretes.nextFullHour
import app.lembretes.quickTimes
import app.lembretes.withDate
import app.lembretes.withTime
import kotlinx.coroutines.delay

/** Painel para criar ou editar um lembrete. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorSheet(
    initial: Reminder,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onSaveThought: ((String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    startWithVoice: Boolean = false,
) {
    val s = LocalStr.current
    val prefs = LocalPrefs.current
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var notes by remember { mutableStateOf(initial.notes) }
    var due by remember { mutableStateOf(initial.due) }
    var repeat by remember { mutableStateOf(initial.repeat) }
    var routine by remember { mutableStateOf(initial.routine) }
    var nag by remember { mutableStateOf(initial.nag) }
    var preAlert by remember { mutableIntStateOf(initial.preAlert) }
    val steps = remember { mutableStateListOf<Step>().apply { addAll(initial.steps) } }

    // 🎤 fala → título e, se disser, data e hora
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) {
            val parsed = VoiceParser.parse(text, System.currentTimeMillis(), prefs.lang)
            title = parsed.title
            parsed.due?.let { due = it }
        }
    }
    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, s.locale.toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PROMPT, s.speakNow)
        try {
            voice.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, s.voiceUnavailable, Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(Unit) { if (startWithVoice) listen() }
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
            Text(if (isNew) s.newReminder else s.editReminder, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !routine, onClick = { routine = false }, label = { Text(s.typeReminder) })
                FilterChip(
                    selected = routine,
                    onClick = {
                        routine = true
                        if (due == null) due = nextAt(now, 7, 0)
                        if (repeat == Repeat.NONE) repeat = Repeat.DAILY
                    },
                    label = { Text(s.typeRoutine) },
                )
            }
            if (routine && steps.isEmpty()) {
                // modelos prontos de rotina
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(s.morning, s.routineMorningTitle, s.morningSteps to 7),
                        Triple(s.night, s.routineNightTitle, s.nightSteps to 21),
                    ).forEach { (label, name, pair) ->
                        AssistChip(
                            onClick = {
                                if (title.isBlank()) title = name
                                steps.clear(); steps.addAll(pair.first.map { Step(text = it) })
                                due = nextAt(now, pair.second, 0)
                                repeat = Repeat.DAILY
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(if (routine) s.routinePlaceholder else s.titlePlaceholder) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { listen() }) { Icon(painterResource(R.drawable.ic_mic), s.voice, tint = MaterialTheme.colorScheme.primary) }
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = { Text(s.notesPlaceholder) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(s.stepsLabel)
            steps.forEachIndexed { i, st ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                    OutlinedTextField(
                        value = st.text,
                        onValueChange = { steps[i] = st.copy(text = it) },
                        placeholder = { Text(s.stepPlaceholder) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { steps.removeAt(i) }) { Icon(Icons.Filled.Close, s.delete) }
                }
            }
            TextButton(onClick = { steps.add(Step(text = "")) }) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.addStep)
            }

            SectionLabel(s.whenLabel)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                quickTimes(now, s).forEach { (label, ts) ->
                    FilterChip(selected = due == ts, onClick = { due = ts }, label = { Text(label) })
                }
                FilterChip(
                    selected = due == null,
                    onClick = { due = null; repeat = Repeat.NONE },
                    label = { Text(s.noDate) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.DateRange, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(due?.let { formatDate(it, s) } ?: s.pickDay, maxLines = 1)
                }
                OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.weight(1f)) {
                    Text(due?.let { formatTime(it, s) } ?: s.pickTime, maxLines = 1)
                }
            }

            if (due != null) {
                SectionLabel(s.repeatLabel)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Repeat.entries.forEach { opt ->
                        FilterChip(selected = repeat == opt, onClick = { repeat = opt }, label = { Text(s.repeat(opt)) })
                    }
                }
                SectionLabel(s.preLabel)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRE_ALERT_OPTIONS.forEach { m ->
                        FilterChip(
                            selected = preAlert == m,
                            onClick = { preAlert = m },
                            label = { Text(if (m == 0) s.preNone else s.duration(m)) },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { nag = !nag }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.nagLabel, fontWeight = FontWeight.Medium)
                        Text(s.nagHint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = nag, onCheckedChange = { nag = it })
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
                            steps = steps.filter { it.text.isNotBlank() }.map { it.copy(text = it.text.trim()) },
                            nag = nag && due != null,
                            preAlert = if (due == null) 0 else preAlert,
                            routine = routine && due != null,
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
            ) {
                Text(if (isNew) s.create else s.save, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
            if (isNew && onSaveThought != null) {
                TextButton(
                    onClick = { onSaveThought(title.trim()) },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("🧠 ${s.saveToInbox}") }
            }
            if (!isNew && onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Text(s.deleteReminder, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (isNew && !startWithVoice) {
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
                }) { Text(s.ok) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(s.cancel) } },
        ) { DatePicker(state) }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = hourOf(base), initialMinute = minuteOf(base), is24Hour = s.is24h)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    due = withTime(base, state.hour, state.minute)
                    pickTime = false
                }) { Text(s.ok) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(s.cancel) } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 4.dp),
    )
}
