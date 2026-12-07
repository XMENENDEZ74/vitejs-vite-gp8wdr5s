package app.lembretes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lembretes.Accent
import app.lembretes.Lang
import app.lembretes.NAG_OPTIONS
import app.lembretes.SNOOZE_OPTIONS
import app.lembretes.SettingsStore
import app.lembretes.ThemeMode
import app.lembretes.WidgetBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s = LocalStr.current
    val p = LocalPrefs.current

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s.back) }
            Spacer(Modifier.width(4.dp))
            Text(s.settings, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }

        Group(s.appearance) {
            SectionLabel(s.theme)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { t ->
                    FilterChip(
                        selected = p.theme == t,
                        onClick = { SettingsStore.update(ctx) { it.copy(theme = t) } },
                        label = { Text(s.themeNames[t.ordinal]) },
                    )
                }
            }
            SectionLabel(s.color)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Accent.entries.forEach { a ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { SettingsStore.update(ctx) { it.copy(accent = a) } }
                            .padding(4.dp),
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(a.color))
                                .then(
                                    if (p.accent == a) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (p.accent == a) Icon(Icons.Filled.Check, null, tint = Color.White)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(s.accentNames[a.ordinal], fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Group(s.language) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lang.entries.forEach { l ->
                    FilterChip(
                        selected = p.lang == l,
                        onClick = { SettingsStore.update(ctx) { it.copy(lang = l) } },
                        label = { Text(l.label) },
                    )
                }
            }
        }

        Group(s.remindersSection) {
            SectionLabel(s.snoozeFor)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SNOOZE_OPTIONS.forEach { m ->
                    FilterChip(
                        selected = p.snoozeMin == m,
                        onClick = { SettingsStore.update(ctx) { it.copy(snoozeMin = m) } },
                        label = { Text(s.duration(m)) },
                    )
                }
            }
            SectionLabel(s.nagEvery)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NAG_OPTIONS.forEach { m ->
                    FilterChip(
                        selected = p.nagMin == m,
                        onClick = { SettingsStore.update(ctx) { it.copy(nagMin = m) } },
                        label = { Text(s.duration(m)) },
                    )
                }
            }
        }

        Group(s.widget) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable { SettingsStore.update(ctx) { it.copy(focusMode = !it.focusMode) } }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("🎯 ${s.focusMode}", fontWeight = FontWeight.Medium)
                    Text(s.focusModeHint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = p.focusMode, onCheckedChange = { v -> SettingsStore.update(ctx) { it.copy(focusMode = v) } })
            }
            SectionLabel(s.widgetBackground)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetBg.entries.forEach { b ->
                    FilterChip(
                        selected = p.widgetBg == b,
                        onClick = { SettingsStore.update(ctx) { it.copy(widgetBg = b) } },
                        label = { Text(s.widgetBgNames[b.ordinal]) },
                    )
                }
            }
        }

        Text(
            "${s.appName} 1.2",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
