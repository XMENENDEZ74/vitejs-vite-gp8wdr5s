package app.lembretes

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt

enum class Repeat(val label: String) {
    NONE("Não repete"), DAILY("Todo dia"), WEEKLY("Toda semana"), MONTHLY("Todo mês")
}

enum class Tone(val label: String) {
    OVERDUE("Atrasado"), TODAY("Hoje"), UPCOMING("Próximo"), NODATE("Sem data")
}

data class Reminder(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val due: Long? = null,
    val repeat: Repeat = Repeat.NONE,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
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

fun formatTime(ts: Long): String = SimpleDateFormat("HH:mm", PT_BR).format(Date(ts))

fun formatDate(ts: Long): String = SimpleDateFormat("EEE, d 'de' MMM", PT_BR).format(Date(ts))

fun formatDue(ts: Long, now: Long): String {
    val diff = ((startOfDay(ts) - startOfDay(now)) / DAY_MS.toDouble()).roundToInt()
    val time = formatTime(ts)
    return when (diff) {
        0 -> "Hoje, $time"
        1 -> "Amanhã, $time"
        -1 -> "Ontem, $time"
        else -> "${formatDate(ts)}, $time"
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

/** Concluir: se repete, pula para a próxima data; senão, marca como feito. */
fun List<Reminder>.complete(id: String): List<Reminder> = map {
    when {
        it.id != id -> it
        it.repeat != Repeat.NONE && it.due != null -> it.copy(due = nextOccurrence(it.due, it.repeat))
        else -> it.copy(done = true)
    }
}

fun List<Reminder>.snooze(id: String, minutes: Int): List<Reminder> {
    val due = System.currentTimeMillis() + minutes * 60_000L
    return map { if (it.id == id) it.copy(due = due) else it }
}

fun quickTimes(now: Long): List<Pair<String, Long>> {
    val inOneHour = cal(now + 3_600_000L).apply { set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    val tonight = cal(startOfDay(now)).apply { set(Calendar.HOUR_OF_DAY, 19) }.timeInMillis
    val tomorrow9 = cal(startOfTomorrow(now)).apply { set(Calendar.HOUR_OF_DAY, 9) }.timeInMillis
    return buildList {
        add("Em 1 hora" to inOneHour)
        if (tonight > now) add("Hoje 19h" to tonight)
        add("Amanhã 9h" to tomorrow9)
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

fun hourOf(ts: Long) = cal(ts).get(Calendar.HOUR_OF_DAY)
fun minuteOf(ts: Long) = cal(ts).get(Calendar.MINUTE)

/** Cores dos cartões (claro → escuro), alternando o tom para separar cartões vizinhos. */
fun toneColors(t: Tone, alt: Boolean): Pair<Long, Long> = when (t) {
    Tone.OVERDUE -> if (alt) 0xFFF25F5F to 0xFFD42A2A else 0xFFEF4444 to 0xFFC81E1E
    Tone.TODAY -> if (alt) 0xFF7069F5 to 0xFF5045D8 else 0xFF5B52F0 to 0xFF4338CA
    Tone.UPCOMING -> if (alt) 0xFF1FB8A6 to 0xFF0F8F8A else 0xFF0EA5A4 to 0xFF0B7F86
    Tone.NODATE -> if (alt) 0xFF75839A to 0xFF52627A else 0xFF64748B to 0xFF475569
}
