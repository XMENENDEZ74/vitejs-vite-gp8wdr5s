package app.lembretes.ui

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
fun EditorSheet(initial: Reminder, isNew: Boolean, onDismiss: () -> Unit, onSave: (Reminder) -> Unit) {
    val s = LocalStr.current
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
            Text(if (isNew) s.newReminder else s.editReminder, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(s.titlePlaceholder) },
                singleLine = true,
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
                Text(if (isNew) s.create else s.save, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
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
