package app.lembretes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ModelTest {
    private val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 10, 0, 0) }.timeInMillis
    private val hour = 3_600_000L

    @Test fun deckPutsMostUrgentInFront() {
        val items = listOf(
            Reminder(id = "nodate", title = "Sem data"),
            Reminder(id = "late", title = "Atrasado", due = now - hour),
            Reminder(id = "today", title = "Hoje", due = now + hour),
            Reminder(id = "later", title = "Amanhã", due = now + 26 * hour),
            Reminder(id = "done", title = "Feito", due = now, done = true),
        )
        assertEquals(listOf("nodate", "later", "today", "late"), deckOrder(items, now).map { it.id })
    }

    @Test fun tones() {
        assertEquals(Tone.OVERDUE, toneOf(Reminder(title = "a", due = now - 1), now))
        assertEquals(Tone.TODAY, toneOf(Reminder(title = "a", due = now + hour), now))
        assertEquals(Tone.UPCOMING, toneOf(Reminder(title = "a", due = now + 20 * hour), now))
        assertEquals(Tone.NODATE, toneOf(Reminder(title = "a"), now))
    }

    @Test fun completeRepeatingMovesToNextDate() {
        val past = System.currentTimeMillis() - hour
        val list = listOf(Reminder(id = "r", title = "Remédio", due = past, repeat = Repeat.DAILY))
        val r = list.complete("r").single()
        assertTrue(!r.done)
        assertTrue(r.due!! > System.currentTimeMillis())
        assertEquals(past + 24 * hour, r.due)
    }

    @Test fun completeOneOffMarksDone() {
        val r = listOf(Reminder(id = "x", title = "Pão")).complete("x").single()
        assertTrue(r.done)
    }

    @Test fun dueLabels() {
        assertTrue(formatDue(now + hour, now).startsWith("Hoje, 11:00"))
        assertTrue(formatDue(now + 24 * hour, now).startsWith("Amanhã"))
        assertTrue(formatDue(now - 24 * hour, now).startsWith("Ontem"))
    }

    @Test fun datePickerRoundTrip() {
        val base = now + 3 * 24 * hour
        assertEquals(base, withDate(now + 3 * 24 * hour, localDateAsUtc(base)))
    }
}
