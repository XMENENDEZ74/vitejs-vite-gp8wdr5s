package app.lembretes

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import app.lembretes.ui.LembretesTheme
import app.lembretes.ui.ReminderApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi") // tamanho de tela parecido com o do S23 Ultra
class UiTest {
    @get:Rule val compose = createComposeRule()
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val hour = 3_600_000L

    @Before fun seed() {
        SettingsStore.update(ctx) { it.copy(lang = Lang.PT) }
        val now = System.currentTimeMillis()
        Store.update(ctx) {
            listOf(
                Reminder(id = "a", title = "Comprar pão", createdAt = 1),
                Reminder(id = "b", title = "Dentista", notes = "Levar a carteirinha do plano", due = now + 72 * hour),
                Reminder(id = "c", title = "Pagar conta de luz", due = now + 25 * hour, repeat = Repeat.MONTHLY),
                Reminder(id = "d", title = "Reunião com a equipe", notes = "Sala 3", due = now + 2 * hour),
                Reminder(id = "e", title = "Tomar remédio", notes = "1 comprimido depois do almoço", due = now + hour / 2, repeat = Repeat.DAILY),
                Reminder(id = "f", title = "Ligar pra mãe", due = now - hour),
            )
        }
    }

    private fun setApp() = compose.setContent {
        LembretesTheme(SettingsStore.current(ctx)) { ReminderApp(focus = null, onFocusConsumed = {}) }
    }

    @Test fun deckGesturesAndEditor() {
        setApp()

        // segurar o cartão da frente e puxar para baixo: abre o de trás
        compose.onNodeWithText("Ligar pra mãe").performTouchInput {
            down(center)
            advanceEventTime(800)
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, 30f)); advanceEventTime(16) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Ligar pra mãe").performTouchInput { up() }
        compose.waitForIdle()
        compose.onNodeWithText("1 comprimido depois do almoço").assertIsDisplayed()

        // arrastar para a direita conclui (o "Ligar pra mãe" sai da pilha)
        compose.onNodeWithText("Ligar pra mãe").performTouchInput { swipeRight(startX = 80f, endX = 900f) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        assertTrue(Store.current(ctx).first { it.id == "f" }.done)
        compose.onNodeWithText("Desfazer").assertIsDisplayed()

        // remédio repete todo dia: ao concluir, vai para amanhã em vez de sumir
        compose.onAllNodesWithText("Feito")[0].performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Novo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Do que você quer lembrar?").assertIsDisplayed()
    }

    @Test fun widget() {
        for ((name, size) in listOf("4x3" to DpSize(330.dp, 290.dp), "4x4" to DpSize(330.dp, 400.dp))) {
            val rv = runBlocking { LembretesWidget().compose(ctx, size = size) }
            val px = { d: Float -> (d * ctx.resources.displayMetrics.density).toInt() }
            val host = FrameLayout(ctx)
            host.addView(rv.apply(ctx, host))
            host.measure(
                View.MeasureSpec.makeMeasureSpec(px(size.width.value), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(px(size.height.value), View.MeasureSpec.EXACTLY),
            )
            host.layout(0, 0, host.measuredWidth, host.measuredHeight)
            assertTrue("widget $name vazio", host.measuredHeight > 0 && host.childCount == 1)
        }
        assertEquals(6, Store.current(ctx).size)
    }
}
