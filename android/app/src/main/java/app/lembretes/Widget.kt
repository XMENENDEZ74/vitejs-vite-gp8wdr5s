package app.lembretes

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColor

private val PEEK = 44.dp       // faixa visível de cada cartão de trás (o título)
private val FRONT_H = 156.dp   // altura do cartão aberto
private val HEADER = 44.dp
private val GAP = 6.dp

private val white = FixedColor(Color.White)
private val whiteSoft = FixedColor(Color(0xE6FFFFFF))
private val chipBg = Color(0x33FFFFFF)

/** Cartão aberto no widget (cada widget guarda o seu). Sem nada salvo, o mais urgente fica aberto. */
private val SelectedKey = stringPreferencesKey("selected")
val ReminderIdKey = ActionParameters.Key<String>("id")

class LembretesWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { WidgetBody(context) }
    }
}

class LembretesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LembretesWidget()
}

private suspend fun setSelected(context: Context, glanceId: GlanceId, id: String?) {
    updateAppWidgetState(context, glanceId) { prefs ->
        if (id == null) prefs.remove(SelectedKey) else prefs[SelectedKey] = id
    }
    LembretesWidget().update(context, glanceId)
}

/** Tocar num cartão: ele vem para a frente. Tocar no cartão aberto: volta ao normal. */
class SelectAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey]
        val current = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[SelectedKey]
        setSelected(context, glanceId, if (id == current) null else id)
    }
}

class DoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey] ?: return
        Notifier.cancel(context, id)
        Store.update(context) { it.complete(id) }.join()
        setSelected(context, glanceId, null)
    }
}

class StepAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey] ?: return
        Notifier.cancel(context, id)
        Store.update(context) { it.doNextStep(id) }.join()
    }
}

private fun quickAddIntent(ctx: Context, voice: Boolean) =
    Intent(ctx, QuickAddActivity::class.java)
        .setData(android.net.Uri.parse("lembrete://quickadd/$voice"))
        .putExtra(EXTRA_VOICE, voice)

class SnoozeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey] ?: return
        Notifier.cancel(context, id)
        val minutes = SettingsStore.current(context).snoozeMin
        Store.update(context) { it.snooze(id, minutes) }.join()
        setSelected(context, glanceId, null)
    }
}

@Composable
private fun WidgetBody(context: Context) {
    val all by Store.flow(context).collectAsState()
    val prefs by SettingsStore.flow(context).collectAsState()
    val s = strings(prefs.lang)
    val now = System.currentTimeMillis()
    val deck = deckOrder(all, now)
    val size = LocalSize.current

    val selectedId = currentState<Preferences>()[SelectedKey]
    val sel = deck.indexOfFirst { it.id == selectedId }.let { if (it < 0) deck.lastIndex else it }

    // quantos cartões cabem: o aberto inteiro + uma faixa de cada um dos outros
    // (o Android aceita no máximo 10 itens empilhados num widget)
    val avail = size.height - 24.dp - HEADER - 8.dp
    val frontH = minOf(FRONT_H, avail) // em widgets baixos, o cartão aberto encolhe para caber
    val timer by Store.timer(context).collectAsState()
    val timerH = if (timer != null) 34.dp else 0.dp
    val maxCards = if (prefs.focusMode) 1
        else (1 + ((avail - timerH - frontH - 30.dp).value / PEEK.value).toInt()).coerceIn(1, 8)
    val start = minOf(maxOf(0, deck.size - maxCards), maxOf(sel, 0))
    val shown = if (deck.isEmpty()) emptyList() else deck.subList(start, minOf(deck.size, start + maxCards))
    val hidden = deck.size - shown.size
    val selLocal = sel - start

    val alpha = if (prefs.widgetBg == WidgetBg.TRANSLUCENT) 0.72f else 1f
    val lightBg = Color(0xFFF4F5F9).copy(alpha = alpha)
    val darkBg = Color(0xFF16171D).copy(alpha = alpha)
    val lightInk = Color(0xFF1C1D22)
    val darkInk = Color(0xFFECEEF3)
    val lightMuted = Color(0xFF6B6F7B)
    val darkMuted = Color(0xFF979BAB)
    val (bg, ink, muted) = when (prefs.theme) {
        ThemeMode.SYSTEM -> Triple(
            ColorProvider(day = lightBg, night = darkBg),
            ColorProvider(day = lightInk, night = darkInk),
            ColorProvider(day = lightMuted, night = darkMuted),
        )
        ThemeMode.LIGHT -> Triple(FixedColor(lightBg), FixedColor(lightInk), FixedColor(lightMuted))
        ThemeMode.DARK -> Triple(FixedColor(darkBg), FixedColor(darkInk), FixedColor(darkMuted))
    }

    Column(GlanceModifier.fillMaxSize().background(bg).cornerRadius(26.dp).padding(12.dp)) {
        Row(
            GlanceModifier.fillMaxWidth().height(HEADER).padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(GlanceModifier.defaultWeight()) {
                Text(s.appName, style = TextStyle(color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                val count = if (deck.isEmpty()) s.nothingPending else s.pending(deck.size)
                val more = if (prefs.focusMode) s.after(hidden) else s.behind(hidden)
                Text(
                    if (hidden > 0) "$count · $more" else count,
                    style = TextStyle(color = muted, fontSize = 12.sp),
                )
            }
            Box(
                GlanceModifier.size(40.dp).cornerRadius(20.dp).background(Color(lighten(prefs.accent.color, 0.8f)))
                    .clickable(actionStartActivity(quickAddIntent(context, voice = true))),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    ImageProvider(R.drawable.ic_mic), s.voice, modifier = GlanceModifier.size(20.dp),
                    colorFilter = ColorFilter.tint(FixedColor(Color(prefs.accent.color))),
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            Box(
                GlanceModifier.size(40.dp).cornerRadius(20.dp).background(Color(prefs.accent.color))
                    .clickable(actionStartActivity(quickAddIntent(context, voice = false))),
                contentAlignment = Alignment.Center,
            ) {
                Text("+", style = TextStyle(color = white, fontSize = 24.sp, fontWeight = FontWeight.Bold))
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        timer?.let { t ->
            Row(
                GlanceModifier.fillMaxWidth().height(26.dp).cornerRadius(13.dp).background(Color(prefs.accent.color))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "⏱ ${t.title} · ${s.until(formatTime(t.endsAt, s))}", maxLines = 1,
                    style = TextStyle(color = white, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            }
            Spacer(GlanceModifier.height(8.dp))
        }

        if (shown.isEmpty()) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.widgetEmpty, style = TextStyle(color = muted, fontSize = 14.sp, textAlign = TextAlign.Center))
            }
        } else {
            // Cartões sobrepostos: os de cima mostram só o título; o aberto aparece inteiro,
            // e os que vêm depois dele ficam empilhados logo abaixo.
            Box(GlanceModifier.fillMaxSize()) {
                shown.forEachIndexed { i, r ->
                    val y = if (i <= selLocal) PEEK * i
                    else PEEK * selLocal + frontH + GAP + PEEK * (i - selLocal - 1)
                    val colorIndex = start + i
                    Box(GlanceModifier.fillMaxWidth().padding(top = y)) {
                        if (i == selLocal) FrontCard(r, now, colorIndex, prefs, s, frontH)
                        else BackCard(r, now, colorIndex, prefs, s)
                    }
                }
            }
        }
    }
}

private fun cardColor(r: Reminder, now: Long, index: Int, prefs: Prefs) =
    Color(toneColors(toneOf(r, now), index % 2 == 1, prefs.accent).second)

@Composable
private fun BackCard(r: Reminder, now: Long, index: Int, prefs: Prefs, s: Str) {
    Row(
        GlanceModifier.fillMaxWidth().height(PEEK + 24.dp).background(cardColor(r, now, index, prefs))
            .cornerRadius(18.dp)
            .padding(start = 14.dp, end = 10.dp, top = 12.dp)
            .clickable(actionRunCallback<SelectAction>(actionParametersOf(ReminderIdKey to r.id))),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            r.title, maxLines = 1, modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
        if (r.steps.isNotEmpty()) {
            WhenChip("${r.stepsDone}/${r.steps.size}")
            Spacer(GlanceModifier.width(4.dp))
        }
        r.due?.let { WhenChip(formatDue(it, now, s)) }
    }
}

@Composable
private fun FrontCard(r: Reminder, now: Long, index: Int, prefs: Prefs, s: Str, height: Dp) {
    val tone = toneOf(r, now)
    val color = cardColor(r, now, index, prefs)
    val params = actionParametersOf(ReminderIdKey to r.id)
    Column(
        GlanceModifier.fillMaxWidth().height(height).background(color).cornerRadius(18.dp).padding(14.dp)
            .clickable(actionRunCallback<SelectAction>(params)),
    ) {
        Text(
            r.title, maxLines = 1,
            style = TextStyle(color = white, fontSize = 17.sp, fontWeight = FontWeight.Bold),
        )
        val meta = listOfNotNull(
            s.tone(tone).takeIf { r.due == null || tone == Tone.OVERDUE },
            r.due?.let { formatDue(it, now, s) },
            r.repeat.takeIf { it != Repeat.NONE }?.let { s.repeat(it) },
        ).joinToString(" · ")
        Text(meta, maxLines = 1, style = TextStyle(color = whiteSoft, fontSize = 13.sp))
        val step = r.nextStep
        if (step != null) {
            Spacer(GlanceModifier.height(4.dp))
            Text(
                "→ ${step.text}  (${r.stepsDone}/${r.steps.size})", maxLines = 2,
                style = TextStyle(color = white, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            )
        } else if (r.notes.isNotBlank() && height >= FRONT_H) {
            Spacer(GlanceModifier.height(4.dp))
            Text(r.notes, maxLines = 2, style = TextStyle(color = whiteSoft, fontSize = 13.sp))
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            Box(
                GlanceModifier.defaultWeight().height(38.dp).cornerRadius(12.dp).background(Color.White)
                    .clickable(
                        if (step != null && r.steps.size > 1) actionRunCallback<StepAction>(params)
                        else actionRunCallback<DoneAction>(params)
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (step != null && r.steps.size > 1) "✓ ${s.stepBtn}" else "✓ ${s.done}", style = TextStyle(color = FixedColor(color), fontSize = 14.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.width(8.dp))
            Box(
                GlanceModifier.defaultWeight().height(38.dp).cornerRadius(12.dp).background(chipBg)
                    .clickable(actionRunCallback<SnoozeAction>(params)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s.snooze(s.duration(prefs.snoozeMin)),
                    style = TextStyle(color = white, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}

@Composable
private fun WhenChip(text: String) {
    Text(
        text, maxLines = 1,
        modifier = GlanceModifier.background(chipBg).cornerRadius(10.dp).padding(horizontal = 8.dp, vertical = 2.dp),
        style = TextStyle(color = white, fontSize = 11.sp),
    )
}
