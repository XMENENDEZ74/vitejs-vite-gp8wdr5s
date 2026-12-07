package app.lembretes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class VoiceParserTest {
    // domingo, 6 de dezembro de 2026, 10:00
    private val now = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 6, 10, 0) }.timeInMillis

    private fun at(dayOffset: Int, h: Int, m: Int = 0) = Calendar.getInstance().apply {
        timeInMillis = now; add(Calendar.DAY_OF_MONTH, dayOffset); set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
    }.timeInMillis

    private fun pt(t: String) = VoiceParser.parse(t, now, Lang.PT)

    @Test fun tomorrowMorning() {
        val r = pt("levar a Yasmin na escola amanhã às 7 da manhã")
        assertEquals("Levar a Yasmin na escola", r.title)
        assertEquals(at(1, 7), r.due)
    }

    @Test fun afternoonWords() {
        val r = pt("comprar ração do cachorro amanhã às 6 da tarde")
        assertEquals("Comprar ração do cachorro", r.title)
        assertEquals(at(1, 18), r.due)
    }

    @Test fun clockFormats() {
        assertEquals(at(0, 18, 30), pt("ligar pro banco às 18:30").due)
        assertEquals(at(0, 18, 30), pt("ligar pro banco 18h30").due)
        assertEquals("Ligar pro banco", pt("ligar pro banco 18h30").title)
        assertEquals(at(1, 8), pt("pagar boleto às 8").due) // 8h já passou hoje → amanhã
    }

    @Test fun relative() {
        assertEquals(now + 2 * 3_600_000L, pt("tirar a roupa da máquina daqui a 2 horas").due)
        assertEquals(now + 30 * 60_000L, pt("olhar o forno em 30 minutos").due)
        assertEquals(now + 30 * 60_000L, pt("olhar o forno daqui a meia hora").due)
        assertEquals("Olhar o forno", pt("olhar o forno daqui a meia hora").title)
        assertEquals(now + 3_600_000L, pt("ligar pra Ana daqui a uma hora").due)
    }

    @Test fun weekday() {
        val r = pt("reunião na sexta às 14h")
        assertEquals("Reunião", r.title)
        assertEquals(at(5, 14), r.due) // domingo → sexta
        assertEquals(at(1, 9), pt("dentista segunda-feira").due)
    }

    @Test fun noonAndDayAfter() {
        assertEquals(at(0, 12), pt("almoço com a Bia ao meio-dia").due)
        assertEquals(at(2, 9), pt("renovar a CNH depois de amanhã").due)
    }

    @Test fun numbersInTitleAreNotTimes() {
        val r = pt("comprar 2 pães")
        assertEquals("Comprar 2 pães", r.title)
        assertNull(r.due)
    }

    @Test fun english() {
        val r = VoiceParser.parse("pick up Yasmin tomorrow at 3 pm", now, Lang.EN)
        assertEquals("Pick up Yasmin", r.title)
        assertEquals(at(1, 15), r.due)
        assertEquals(now + 20 * 60_000L, VoiceParser.parse("check the oven in 20 minutes", now, Lang.EN).due)
    }

    @Test fun spanish() {
        val r = VoiceParser.parse("llamar a mamá mañana a las 8 de la noche", now, Lang.ES)
        assertEquals("Llamar a mamá", r.title)
        assertEquals(at(1, 20), r.due)
        assertEquals(at(1, 9), VoiceParser.parse("comprar pan mañana por la mañana", now, Lang.ES).due)
    }
}
