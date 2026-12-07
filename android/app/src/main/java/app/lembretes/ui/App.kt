package app.lembretes.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Settings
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
fun ReminderApp(focus: String?, onFocusConsumed: () -> Unit) {
    val ctx = LocalContext.current
    val s = LocalStr.current
    val prefs = LocalPrefs.current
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
    var inSettings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(focus) {
        if (focus != null) {
            openId = focus
            inSettings = false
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
            val res = snackbar.showSnackbar(message, actionLabel = s.undo, duration = SnackbarDuration.Short)
            if (res == SnackbarResult.ActionPerformed) Store.update(ctx) { snapshot }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        if (inSettings) {
            BackHandler { inSettings = false }
            Box(Modifier.fillMaxSize().padding(pad)) { SettingsScreen(onBack = { inSettings = false }) }
            return@Scaffold
        }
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
                    Text(s.appName, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (deck.isEmpty()) s.nothingPending else s.pending(deck.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { inSettings = true },
                    modifier = Modifier.size(46.dp).clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                ) {
                    Icon(Icons.Filled.Settings, s.settings)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { editing = Reminder(id = "", title = "") },
                    contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
                    modifier = Modifier.height(46.dp),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text(s.newBtn, fontWeight = FontWeight.SemiBold)
                }
            }

            if (deck.isEmpty() && done.isEmpty()) EmptyState()

            if (deck.isNotEmpty()) {
                Text(
                    s.hint(s.duration(prefs.snoozeMin)),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
                )
                Deck(
                    items = deck,
                    now = now,
                    openId = openId,
                    onOpenChange = { openId = it },
                    onDone = { id -> Notifier.cancel(ctx, id); act(s.doneMsg) { it.complete(id) } },
                    onSnooze = { id ->
                        Notifier.cancel(ctx, id)
                        act(s.snoozedMsg(s.duration(prefs.snoozeMin))) { it.snooze(id, prefs.snoozeMin) }
                    },
                    onEdit = { id -> editing = all.find { it.id == id } },
                    onDelete = { id -> Notifier.cancel(ctx, id); act(s.deletedMsg) { l -> l.filterNot { it.id == id } } },
                )
            }

            if (done.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showDone = !showDone }) {
                        Text(if (showDone) s.hideDone(done.size) else s.showDone(done.size))
                    }
                    Spacer(Modifier.weight(1f))
                    if (showDone) {
                        TextButton(onClick = { act(s.clearedMsg) { l -> l.filterNot { it.done } } }) {
                            Text(s.clear, color = MaterialTheme.colorScheme.error)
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
                                            Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary,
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
                                    IconButton(onClick = { act(s.deletedMsg) { l -> l.filterNot { it.id == r.id } } }) {
                                        Icon(Icons.Filled.Delete, s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val s = LocalStr.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Text(s.emptyTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(s.emptyHint, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
