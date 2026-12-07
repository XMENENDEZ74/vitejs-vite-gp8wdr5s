package app.lembretes

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.background
import androidx.glance.color.ColorProvider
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColor

private val PEEK = 44.dp          // quanto de cada cartão de trás aparece (a faixa do título)
private val FRONT_MIN = 124.dp    // altura mínima do cartão da frente
private val HEADER = 44.dp

private val white = FixedColor(Color.White)
private val whiteSoft = FixedColor(Color(0xE6FFFFFF))
private val chipBg = Color(0x33FFFFFF)

class LembretesWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { WidgetBody(context) }
    }
}

class LembretesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LembretesWidget()
}

val ReminderIdKey = ActionParameters.Key<String>("id")

class DoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey] ?: return
        Notifier.cancel(context, id)
        Store.update(context) { it.complete(id) }.join()
    }
}

class SnoozeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey] ?: return
        Notifier.cancel(context, id)
        Store.update(context) { it.snooze(id, 60) }.join()
    }
}

private fun newReminderIntent(ctx: Context) =
    Intent(ctx, MainActivity::class.java)
        .setData(Uri.parse("lembrete://new"))
        .putExtra(EXTRA_NEW, true)

@Composable
private fun WidgetBody(context: Context) {
    val all by Store.flow(context).collectAsState()
    val now = System.currentTimeMillis()
    val deck = deckOrder(all, now)
    val size = LocalSize.current

    // quantos cartões cabem: o da frente inteiro + uma faixa de cada um atrás dele
    val room: Dp = size.height - 24.dp - HEADER - 8.dp - FRONT_MIN
    // o Android aceita no máximo 10 itens empilhados num widget; 8 cartões já enchem a tela
    val backCount = (room.value / PEEK.value).toInt().coerceIn(0, 7)
    val shown = deck.takeLast(backCount + 1)
    val hidden = deck.size - shown.size

    val bg = ColorProvider(day = Color(0xFFF4F5F9), night = Color(0xFF16171D))
    val ink = ColorProvider(day = Color(0xFF1C1D22), night = Color(0xFFECEEF3))
    val muted = ColorProvider(day = Color(0xFF6B6F7B), night = Color(0xFF979BAB))

    Column(GlanceModifier.fillMaxSize().background(bg).cornerRadius(26.dp).padding(12.dp)) {
        Row(
            GlanceModifier.fillMaxWidth().height(HEADER).padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(Notifier.openAppIntent(context, null)))) {
                Text("Lembretes", style = TextStyle(color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                val count = when (deck.size) {
                    0 -> "Nada pendente"
                    1 -> "1 pendente"
                    else -> "${deck.size} pendentes"
                }
                Text(
                    if (hidden > 0) "$count · +$hidden atrás" else count,
                    style = TextStyle(color = muted, fontSize = 12.sp),
                )
            }
            Box(
                GlanceModifier.size(40.dp).cornerRadius(20.dp).background(Color(0xFF4F46E5))
                    .clickable(actionStartActivity(newReminderIntent(context))),
                contentAlignment = Alignment.Center,
            ) {
                Text("+", style = TextStyle(color = white, fontSize = 24.sp, fontWeight = FontWeight.Bold))
            }
        }
        Spacer(GlanceModifier.height(8.dp))

        if (shown.isEmpty()) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Toque em + para criar um lembrete",
                    style = TextStyle(color = muted, fontSize = 14.sp, textAlign = TextAlign.Center),
                )
            }
        } else {
            // Cartões sobrepostos: cada um desce um pouco mais, e o seguinte cobre o anterior,
            // deixando só a faixa do título à mostra.
            Box(GlanceModifier.fillMaxSize()) {
                shown.forEachIndexed { i, r ->
                    val front = i == shown.lastIndex
                    val deckIndex = hidden + i
                    Box(GlanceModifier.fillMaxSize().padding(top = PEEK * i)) {
                        if (front) FrontCard(context, r, now, deckIndex) else BackCard(context, r, now, deckIndex)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackCard(context: Context, r: Reminder, now: Long, index: Int) {
    val color = Color(toneColors(toneOf(r, now), index % 2 == 1).second)
    Row(
        GlanceModifier.fillMaxWidth().height(PEEK + 24.dp).background(color).cornerRadius(18.dp)
            .padding(start = 14.dp, end = 10.dp, top = 12.dp)
            .clickable(actionStartActivity(Notifier.openAppIntent(context, r.id))),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            r.title, maxLines = 1, modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
        r.due?.let { WhenChip(formatDue(it, now)) }
    }
}

@Composable
private fun FrontCard(context: Context, r: Reminder, now: Long, index: Int) {
    val tone = toneOf(r, now)
    val color = Color(toneColors(tone, index % 2 == 1).second)
    val params = actionParametersOf(ReminderIdKey to r.id)
    Column(
        GlanceModifier.fillMaxSize().background(color).cornerRadius(18.dp).padding(14.dp)
            .clickable(actionStartActivity(Notifier.openAppIntent(context, r.id))),
    ) {
        Text(
            r.title, maxLines = 2,
            style = TextStyle(color = white, fontSize = 17.sp, fontWeight = FontWeight.Bold),
        )
        val meta = listOfNotNull(
            tone.label.takeIf { r.due == null || tone == Tone.OVERDUE },
            r.due?.let { formatDue(it, now) },
            r.repeat.takeIf { it != Repeat.NONE }?.label,
        ).joinToString(" · ")
        Text(meta, maxLines = 1, style = TextStyle(color = whiteSoft, fontSize = 13.sp))
        if (r.notes.isNotBlank()) {
            Spacer(GlanceModifier.height(4.dp))
            Text(r.notes, maxLines = 2, style = TextStyle(color = whiteSoft, fontSize = 13.sp))
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            Box(
                GlanceModifier.defaultWeight().height(38.dp).cornerRadius(12.dp).background(Color.White)
                    .clickable(actionRunCallback<DoneAction>(params)),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓ Feito", style = TextStyle(color = FixedColor(color), fontSize = 14.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.width(8.dp))
            Box(
                GlanceModifier.defaultWeight().height(38.dp).cornerRadius(12.dp).background(chipBg)
                    .clickable(actionRunCallback<SnoozeAction>(params)),
                contentAlignment = Alignment.Center,
            ) {
                Text("Adiar 1h", style = TextStyle(color = white, fontSize = 14.sp, fontWeight = FontWeight.Medium))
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
