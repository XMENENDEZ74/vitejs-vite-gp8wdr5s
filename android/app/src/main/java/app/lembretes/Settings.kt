package app.lembretes

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class WidgetBg { SOLID, TRANSLUCENT }

/** Som dos avisos: padrão do celular, som de alarme, um som escolhido ou nenhum. */
enum class SoundMode { DEFAULT, ALARM, CUSTOM, SILENT }

enum class Accent(val color: Long) {
    PURPLE(0xFF4F46E5), BLUE(0xFF2563EB), GREEN(0xFF059669),
    PINK(0xFFDB2777), ORANGE(0xFFEA580C), GRAPHITE(0xFF1F2937),
}

val SNOOZE_OPTIONS = listOf(10, 30, 60, 180)
val NAG_OPTIONS = listOf(2, 5, 10, 15)
val PRE_ALERT_OPTIONS = listOf(0, 5, 15, 30, 60)

data class Prefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.PURPLE,
    val lang: Lang = defaultLang(),
    val snoozeMin: Int = 60,
    val widgetBg: WidgetBg = WidgetBg.SOLID,
    /** De quantos em quantos minutos o aviso insistente volta. */
    val nagMin: Int = 5,
    /** Modo foco: o widget mostra só a próxima coisa a fazer. */
    val focusMode: Boolean = false,
    val sound: SoundMode = SoundMode.DEFAULT,
    /** Som escolhido pelo usuário (quando sound = CUSTOM). */
    val soundUri: String = "",
    /** Toca no volume de alarme, então soa mesmo com o celular no modo vibrar. */
    val loudSound: Boolean = false,
)

private fun defaultLang(): Lang = when (Locale.getDefault().language) {
    "pt" -> Lang.PT
    "es" -> Lang.ES
    else -> Lang.EN
}

/** Configurações do app, guardadas no aparelho. */
object SettingsStore {
    private const val FILE = "config"
    private val state = MutableStateFlow(Prefs())
    @Volatile private var loaded = false

    fun flow(ctx: Context): StateFlow<Prefs> {
        ensureLoaded(ctx)
        return state
    }

    fun current(ctx: Context): Prefs {
        ensureLoaded(ctx)
        return state.value
    }

    fun update(ctx: Context, transform: (Prefs) -> Prefs) {
        val app = ctx.applicationContext
        val new = synchronized(this) {
            ensureLoaded(app)
            transform(state.value).also { state.value = it }
        }
        app.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("theme", new.theme.name)
            .putString("accent", new.accent.name)
            .putString("lang", new.lang.name)
            .putInt("snooze", new.snoozeMin)
            .putString("widgetBg", new.widgetBg.name)
            .putInt("nag", new.nagMin)
            .putBoolean("focus", new.focusMode)
            .putString("sound", new.sound.name)
            .putString("soundUri", new.soundUri)
            .putBoolean("loud", new.loudSound)
            .apply()
        Store.refreshWidget(app)
    }

    @Synchronized
    private fun ensureLoaded(ctx: Context) {
        if (loaded) return
        val p = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = Prefs()
        state.value = Prefs(
            theme = enumOr(p.getString("theme", null), d.theme),
            accent = enumOr(p.getString("accent", null), d.accent),
            lang = enumOr(p.getString("lang", null), d.lang),
            snoozeMin = p.getInt("snooze", d.snoozeMin),
            widgetBg = enumOr(p.getString("widgetBg", null), d.widgetBg),
            nagMin = p.getInt("nag", d.nagMin),
            focusMode = p.getBoolean("focus", d.focusMode),
            sound = enumOr(p.getString("sound", null), d.sound),
            soundUri = p.getString("soundUri", null) ?: d.soundUri,
            loudSound = p.getBoolean("loud", d.loudSound),
        )
        loaded = true
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}

/** Mistura a cor com branco (f = 0 mantém, f = 1 vira branco). */
fun lighten(color: Long, f: Float): Long {
    val r = (color shr 16 and 0xFF).toInt()
    val g = (color shr 8 and 0xFF).toInt()
    val b = (color and 0xFF).toInt()
    fun mix(c: Int) = (c + (255 - c) * f).toInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
}
