package app.lembretes

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt

enum class Repeat { NONE, DAILY, WEEKLY, MONTHLY }

enum class Tone { OVERDUE, TODAY, UPCOMING, NODATE }

/** Um passo pequeno dentro de um lembrete ("juntar as roupas do chão"). */
data class Step(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val done: Boolean = false,
)

data class Reminder(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val due: Long? = null,
    val repeat: Repeat = Repeat.NONE,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val steps: List<Step> = emptyList(),
    /** Insistir: o aviso volta a cada X minutos até a pessoa responder. */
    val nag: Boolean = false,
    /** Aviso antecipado, em minutos antes da hora (0 = sem aviso). */
    val preAlert: Int = 0,
    /** Rotina: repete e, a cada vez, os passos voltam desmarcados. */
    val routine: Boolean = false,
) {
    val nextStep: Step? get() = steps.firstOrNull { !it.done }
    val stepsDone: Int get() = steps.count { it.done }
}

/** Pensamento solto guardado no despejo mental, sem data. */
data class Thought(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Cronômetro "só 5 minutos" rodando para um lembrete. */
data class FocusTimer(val reminderId: String, val title: String, val endsAt: Long, val minutes: Int)

private const val DAY_MS = 86_400_000L

private fun cal(ts: Long) = Calendar.getInstance().apply { timeInMillis = ts }

fun startOfDay(ts: Long): Long = cal(ts).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun startOfTomorrow(now: Long): Long =
    cal(startOfDay(now)).apply { add(Calendar.DAY_OF_MONTH, 1) }.timeInMillis

fun toneOf(r: Reminder, now: Long): Tone {
    val due = r.due ?: return Tone.NODATE
    return when {
        due < now -> Tone.OVERDUE
        due < startOfTomorrow(now) -> Tone.TODAY
        else -> Tone.UPCOMING
    }
}

/** Ordem da pilha: do fundo para a frente. O mais urgente fica por último (na frente). */
fun deckOrder(all: List<Reminder>, now: Long): List<Reminder> {
    val pending = all.filter { !it.done }
    val noDate = pending.filter { it.due == null }.sortedByDescending { it.createdAt }
    val dated = pending.filter { it.due != null }.sortedByDescending { it.due }
    return noDate + dated
}

fun formatTime(ts: Long, s: Str): String =
    SimpleDateFormat(if (s.is24h) "HH:mm" else "h:mm a", s.locale).format(Date(ts))

fun formatDate(ts: Long, s: Str): String = SimpleDateFormat(s.datePattern, s.locale).format(Date(ts))

fun formatDue(ts: Long, now: Long, s: Str): String {
    val diff = ((startOfDay(ts) - startOfDay(now)) / DAY_MS.toDouble()).roundToInt()
    val time = formatTime(ts, s)
    return when (diff) {
        0 -> "${s.today}, $time"
        1 -> "${s.tomorrow}, $time"
        -1 -> "${s.yesterday}, $time"
        else -> "${formatDate(ts, s)}, $time"
    }
}

fun nextOccurrence(due: Long, repeat: Repeat, now: Long = System.currentTimeMillis()): Long {
    if (repeat == Repeat.NONE) return due
    val c = cal(due)
    do {
        when (repeat) {
            Repeat.DAILY -> c.add(Calendar.DAY_OF_MONTH, 1)
            Repeat.WEEKLY -> c.add(Calendar.DAY_OF_MONTH, 7)
            Repeat.MONTHLY -> c.add(Calendar.MONTH, 1)
            Repeat.NONE -> {}
        }
    } while (c.timeInMillis <= now)
    return c.timeInMillis
}

/** Concluir: se repete, pula para a próxima data com os passos desmarcados; senão, marca como feito. */
fun List<Reminder>.complete(id: String): List<Reminder> = map {
    when {
        it.id != id -> it
        it.repeat != Repeat.NONE && it.due != null -> it.copy(
            due = nextOccurrence(it.due, it.repeat),
            steps = it.steps.map { st -> st.copy(done = false) },
        )
        else -> it.copy(done = true)
    }
}

/** Marca ou desmarca um passo. Quando o último passo é marcado, o lembrete é concluído. */
fun List<Reminder>.toggleStep(id: String, stepId: String): List<Reminder> {
    var finished = false
    val updated = map { r ->
        if (r.id != id) return@map r
        val steps = r.steps.map { if (it.id == stepId) it.copy(done = !it.done) else it }
        finished = steps.isNotEmpty() && steps.all { it.done } && r.steps.any { !it.done }
        r.copy(steps = steps)
    }
    return if (finished) updated.complete(id) else updated
}

/** Marca o próximo passo pendente (botão "✓ Passo" do widget e da notificação). */
fun List<Reminder>.doNextStep(id: String): List<Reminder> {
    val step = find { it.id == id }?.nextStep ?: return complete(id)
    return toggleStep(id, step.id)
}

fun List<Reminder>.snooze(id: String, minutes: Int): List<Reminder> {
    val due = System.currentTimeMillis() + minutes * 60_000L
    return map { if (it.id == id) it.copy(due = due) else it }
}

fun quickTimes(now: Long, s: Str): List<Pair<String, Long>> {
    val inOneHour = cal(now + 3_600_000L).apply { set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    val tonight = cal(startOfDay(now)).apply { set(Calendar.HOUR_OF_DAY, 19) }.timeInMillis
    val tomorrow9 = cal(startOfTomorrow(now)).apply { set(Calendar.HOUR_OF_DAY, 9) }.timeInMillis
    return buildList {
        add(s.inOneHour to inOneHour)
        if (tonight > now) add(s.tonight to tonight)
        add(s.tomorrow9 to tomorrow9)
    }
}

/** Próxima hora cheia: ponto de partida quando o lembrete ainda não tem data. */
fun nextFullHour(now: Long): Long = cal(now).apply {
    add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** O DatePicker do Material trabalha com a data em UTC. */
fun localDateAsUtc(ts: Long): Long {
    val c = cal(ts)
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

fun withDate(base: Long, utcDate: Long): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcDate }
    return cal(base).apply {
        set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

fun withTime(base: Long, hour: Int, minute: Int): Long = cal(base).apply {
    set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Próxima vez que o relógio marca hora:minuto (hoje, se ainda não passou; senão amanhã). */
fun nextAt(now: Long, hour: Int, minute: Int): Long {
    val t = withTime(now, hour, minute)
    return if (t > now) t else cal(t).apply { add(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
}

fun hourOf(ts: Long) = cal(ts).get(Calendar.HOUR_OF_DAY)
fun minuteOf(ts: Long) = cal(ts).get(Calendar.MINUTE)

/**
 * Cores dos cartões (claro → escuro), alternando o tom para separar cartões vizinhos.
 * Os cartões de "Hoje" usam a cor escolhida nas configurações.
 */
fun toneColors(t: Tone, alt: Boolean, accent: Accent): Pair<Long, Long> = when (t) {
    Tone.OVERDUE -> if (alt) 0xFFF25F5F to 0xFFD42A2A else 0xFFEF4444 to 0xFFC81E1E
    Tone.TODAY -> if (alt) lighten(accent.color, 0.24f) to lighten(accent.color, 0.08f)
        else lighten(accent.color, 0.14f) to accent.color
    Tone.UPCOMING -> if (alt) 0xFF1FB8A6 to 0xFF0F8F8A else 0xFF0EA5A4 to 0xFF0B7F86
    Tone.NODATE -> if (alt) 0xFF75839A to 0xFF52627A else 0xFF64748B to 0xFF475569
}
