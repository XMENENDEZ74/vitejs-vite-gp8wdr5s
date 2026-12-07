package app.lembretes

import java.text.Normalizer
import java.util.Calendar

/**
 * Entende data e hora numa frase falada e separa o título.
 * Ex.: "levar a Yasmin na escola amanhã às 7 da manhã" →
 *      título "Levar a Yasmin na escola", amanhã às 07:00.
 */
object VoiceParser {
    data class Result(val title: String, val due: Long?)

    private class Rules(
        val today: List<String>,
        val tomorrow: List<String>,
        val dayAfter: List<String>,
        val weekdays: List<List<String>>, // domingo..sábado (Calendar.SUNDAY = 1)
        val weekdayPrefix: String,        // palavras antes do dia da semana ("na", "no", "next"...)
        val timePrefix: String,           // "às", "at", "a las"
        val morning: List<String>,
        val afternoon: List<String>,
        val night: List<String>,
        val noon: List<String>,
        val midnight: List<String>,
        val relative: Regex,              // "daqui a 2 horas" / "in 30 minutes"
        val minuteWords: List<String>,
        val hourWords: List<String>,
        val halfHour: List<String>,       // "meia hora"
        val numbers: Map<String, Int>,
        val connectors: List<String>,     // sobras no fim/começo do título ("de", "para"...)
    )

    private val PT = Rules(
        today = listOf("hoje"),
        tomorrow = listOf("amanha"),
        dayAfter = listOf("depois de amanha"),
        weekdays = listOf(
            listOf("domingo"), listOf("segunda-feira", "segunda feira", "segunda"),
            listOf("terca-feira", "terca feira", "terca"), listOf("quarta-feira", "quarta feira", "quarta"),
            listOf("quinta-feira", "quinta feira", "quinta"), listOf("sexta-feira", "sexta feira", "sexta"),
            listOf("sabado"),
        ),
        weekdayPrefix = "(?:(?:na|no|nessa|nesse|esta|este|proxima|proximo|na proxima|no proximo)\\s+)?",
        timePrefix = "(?:(?:as|a|ao|pelas|pela)\\s+)?",
        morning = listOf("da manha", "de manha"),
        afternoon = listOf("da tarde", "de tarde"),
        night = listOf("da noite", "de noite"),
        noon = listOf("meio-dia", "meio dia"),
        midnight = listOf("meia-noite", "meia noite"),
        relative = Regex("\\b(?:daqui a|daqui|em|dentro de)\\s+(\\d+|[a-z]+)\\s+(minutos?|horas?)\\b"),
        minuteWords = listOf("minuto", "minutos"),
        hourWords = listOf("hora", "horas"),
        halfHour = listOf("daqui a meia hora", "em meia hora", "daqui meia hora"),
        numbers = mapOf(
            "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4, "cinco" to 5,
            "seis" to 6, "sete" to 7, "oito" to 8, "nove" to 9, "dez" to 10, "onze" to 11, "doze" to 12,
            "quinze" to 15, "vinte" to 20, "trinta" to 30, "quarenta" to 40,
        ),
        connectors = listOf("de", "para", "pra", "no", "na", "em", "as", "a", "e"),
    )

    private val EN = Rules(
        today = listOf("today", "tonight"),
        tomorrow = listOf("tomorrow"),
        dayAfter = listOf("the day after tomorrow", "day after tomorrow"),
        weekdays = listOf(
            listOf("sunday"), listOf("monday"), listOf("tuesday"), listOf("wednesday"),
            listOf("thursday"), listOf("friday"), listOf("saturday"),
        ),
        weekdayPrefix = "(?:(?:on|this|next|on next)\\s+)?",
        timePrefix = "(?:(?:at|by)\\s+)?",
        morning = listOf("in the morning", "am", "a.m.", "a m"),
        afternoon = listOf("in the afternoon", "pm", "p.m.", "p m"),
        night = listOf("in the evening", "at night"),
        noon = listOf("noon", "midday"),
        midnight = listOf("midnight"),
        relative = Regex("\\b(?:in|within)\\s+(\\d+|[a-z]+)\\s+(minutes?|mins?|hours?)\\b"),
        minuteWords = listOf("minute", "minutes", "min", "mins"),
        hourWords = listOf("hour", "hours"),
        halfHour = listOf("in half an hour", "in half hour"),
        numbers = mapOf(
            "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
            "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
            "fifteen" to 15, "twenty" to 20, "thirty" to 30, "forty" to 40,
        ),
        connectors = listOf("at", "on", "in", "for", "to", "by", "and"),
    )

    private val ES = Rules(
        today = listOf("hoy"),
        tomorrow = listOf("manana"),
        dayAfter = listOf("pasado manana"),
        weekdays = listOf(
            listOf("domingo"), listOf("lunes"), listOf("martes"), listOf("miercoles"),
            listOf("jueves"), listOf("viernes"), listOf("sabado"),
        ),
        weekdayPrefix = "(?:(?:el|este|el proximo|proximo)\\s+)?",
        timePrefix = "(?:(?:a las|a la|las|la)\\s+)?",
        morning = listOf("de la manana", "por la manana"),
        afternoon = listOf("de la tarde", "por la tarde"),
        night = listOf("de la noche", "por la noche"),
        noon = listOf("mediodia"),
        midnight = listOf("medianoche"),
        relative = Regex("\\b(?:en|dentro de)\\s+(\\d+|[a-z]+)\\s+(minutos?|horas?)\\b"),
        minuteWords = listOf("minuto", "minutos"),
        hourWords = listOf("hora", "horas"),
        halfHour = listOf("en media hora", "dentro de media hora"),
        numbers = mapOf(
            "un" to 1, "una" to 1, "uno" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5,
            "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10, "once" to 11, "doce" to 12,
            "quince" to 15, "veinte" to 20, "treinta" to 30, "cuarenta" to 40,
        ),
        connectors = listOf("de", "para", "el", "la", "en", "a", "y"),
    )

    private fun rules(lang: Lang) = when (lang) {
        Lang.PT -> PT
        Lang.EN -> EN
        Lang.ES -> ES
    }

    /** Minúsculas e sem acento, mantendo o mesmo tamanho do texto (para recortar o título depois). */
    private fun fold(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val base = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD).firstOrNull() ?: ch
            sb.append(base.lowercaseChar())
        }
        return sb.toString()
    }

    private fun alt(words: List<String>) = words.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }

    fun parse(text: String, now: Long, lang: Lang): Result {
        val r = rules(lang)
        val folded = fold(text)
        val removed = BooleanArray(text.length)
        fun cut(range: IntRange) { for (i in range) if (i in removed.indices) removed[i] = true }

        var relativeMs: Long? = null
        var dayOffset: Int? = null
        var weekday: Int? = null
        var hour: Int? = null
        var minute = 0
        var period: Char? = null // 'm' manhã, 't' tarde, 'n' noite

        fun word(s: String) = Regex("\\b(?:$s)\\b")

        // "daqui a meia hora"
        word(alt(r.halfHour)).find(folded)?.let { relativeMs = 30 * 60_000L; cut(it.range) }
        // "daqui a 2 horas", "em 30 minutos"
        if (relativeMs == null) r.relative.find(folded)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: r.numbers[m.groupValues[1]]
            if (n != null) {
                val isHour = r.hourWords.any { m.groupValues[2] == it }
                relativeMs = n * (if (isHour) 3_600_000L else 60_000L)
                cut(m.range)
            }
        }

        // período do dia ("da tarde") — antes de "amanhã", porque em espanhol "mañana" também é "manhã"
        for ((p, words) in listOf('m' to r.morning, 't' to r.afternoon, 'n' to r.night)) {
            Regex("(?<![a-z])(?:${alt(words)})(?![a-z])").find(folded)?.let { period = p; cut(it.range) }
        }

        word(alt(r.dayAfter)).find(folded)?.let { dayOffset = 2; cut(it.range) }
        if (dayOffset == null) word(alt(r.tomorrow)).findAll(folded).firstOrNull { m -> !removed[m.range.first] }
            ?.let { dayOffset = 1; cut(it.range) }
        if (dayOffset == null) word(alt(r.today)).find(folded)?.let { m ->
            dayOffset = 0; cut(m.range)
            if (m.value == "tonight" && period == null) period = 'n'
        }
        if (dayOffset == null) {
            for ((i, names) in r.weekdays.withIndex()) {
                Regex("\\b${r.weekdayPrefix}(?:${alt(names)})\\b").find(folded)?.let { weekday = i + 1; cut(it.range) }
                if (weekday != null) break
            }
        }

        // hora: meio-dia / meia-noite
        word(alt(r.noon)).find(folded)?.let { hour = 12; cut(it.range) }
        word(alt(r.midnight)).find(folded)?.let { hour = 0; cut(it.range) }
        // hora: "às 18h30", "18:30", "às 6", "as 7 horas", "at 6 pm"
        if (hour == null) {
            val num = r.numbers.keys.filter { it.length > 2 }.let { alt(it) }
            val timeRe = Regex(
                "\\b${r.timePrefix}(\\d{1,2})(?:\\s*[:h]\\s*(\\d{2}))?\\s*(?:h\\b|horas?\\b|hrs?\\b|o'?clock\\b)?" +
                    "|\\b(?:as|at|a las)\\s+($num)\\b(?:\\s+(?:horas?|o'?clock))?"
            )
            for (m in timeRe.findAll(folded)) {
                if (removed[m.range.first]) continue
                val h = m.groupValues[1].toIntOrNull() ?: r.numbers[m.groupValues[3]]
                // um número solto ("comprar 2 pães") só vale como hora se tiver "às", ":" ou "h"
                val explicit = m.value.trim().let {
                    it.contains(':') || it.contains('h') || it.startsWith("a") || it.startsWith("p") || it.startsWith("l") ||
                        period != null
                }
                if (h != null && h in 0..23 && explicit) {
                    hour = h
                    minute = m.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
                    cut(m.range)
                    break
                }
            }
        }
        hour?.let { h ->
            hour = when (period) {
                't', 'n' -> if (h in 1..11) h + 12 else h
                'm' -> if (h == 12) 0 else h
                else -> h
            }
        }

        val due: Long? = when {
            relativeMs != null -> now + relativeMs!!
            dayOffset == null && weekday == null && hour == null -> null
            else -> {
                val c = Calendar.getInstance().apply { timeInMillis = startOfDay(now) }
                when {
                    dayOffset != null -> c.add(Calendar.DAY_OF_MONTH, dayOffset!!)
                    weekday != null -> {
                        var add = (weekday!! - c.get(Calendar.DAY_OF_WEEK) + 7) % 7
                        if (add == 0) add = 7 // "segunda" dita numa segunda = a próxima
                        c.add(Calendar.DAY_OF_MONTH, add)
                    }
                }
                val h = hour ?: when (period) { 't' -> 15; 'n' -> 20; else -> 9 }
                c.set(Calendar.HOUR_OF_DAY, h)
                c.set(Calendar.MINUTE, if (hour != null) minute else 0)
                // só a hora, e ela já passou hoje → amanhã
                if (dayOffset == null && weekday == null && c.timeInMillis <= now) c.add(Calendar.DAY_OF_MONTH, 1)
                c.timeInMillis
            }
        }

        // título = o que sobrou, sem conectores soltos no começo/fim
        val kept = StringBuilder()
        text.forEachIndexed { i, ch -> kept.append(if (removed[i]) ' ' else ch) }
        var words = kept.toString().split(Regex("\\s+")).filter { it.isNotBlank() }
        val conn = r.connectors.toSet()
        while (words.isNotEmpty() && fold(words.last()).trim(',', '.') in conn) words = words.dropLast(1)
        while (words.size > 1 && fold(words.first()) in conn) words = words.drop(1)
        val title = words.joinToString(" ").trim(' ', ',', '.').replaceFirstChar { it.titlecase(r.let { strings(lang).locale }) }
        return Result(title.ifBlank { text.trim() }, due)
    }
}
