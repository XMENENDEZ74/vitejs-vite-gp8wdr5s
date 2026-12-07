package app.lembretes

import java.util.Locale

enum class Lang(val label: String) { PT("Português"), EN("English"), ES("Español") }

/** Todos os textos do app, do widget e das notificações, em cada idioma. */
class Str(
    val locale: Locale,
    val is24h: Boolean,
    val datePattern: String,
    val appName: String,
    val pending: (Int) -> String,
    val nothingPending: String,
    val newBtn: String,
    val settings: String,
    val hint: (String) -> String,
    val showDone: (Int) -> String,
    val hideDone: (Int) -> String,
    val clear: String,
    val emptyTitle: String,
    val emptyHint: String,
    val doneMsg: String,
    val snoozedMsg: (String) -> String,
    val deletedMsg: String,
    val clearedMsg: String,
    val undo: String,
    val newReminder: String,
    val editReminder: String,
    val titlePlaceholder: String,
    val notesPlaceholder: String,
    val whenLabel: String,
    val noDate: String,
    val pickDay: String,
    val pickTime: String,
    val repeatLabel: String,
    val create: String,
    val save: String,
    val ok: String,
    val cancel: String,
    val inOneHour: String,
    val tonight: String,
    val tomorrow9: String,
    val today: String,
    val tomorrow: String,
    val yesterday: String,
    val repeatNames: List<String>, // NONE, DAILY, WEEKLY, MONTHLY
    val toneNames: List<String>,   // OVERDUE, TODAY, UPCOMING, NODATE
    val edit: String,
    val delete: String,
    val done: String,
    val snooze: (String) -> String,
    val notifDefault: String,
    val channelName: String,
    val widgetEmpty: String,
    val behind: (Int) -> String,
    // configurações
    val appearance: String,
    val theme: String,
    val themeNames: List<String>,  // SYSTEM, LIGHT, DARK
    val color: String,
    val accentNames: List<String>, // na ordem de Accent
    val language: String,
    val remindersSection: String,
    val snoozeFor: String,
    val widget: String,
    val widgetBackground: String,
    val widgetBgNames: List<String>, // SOLID, TRANSLUCENT
    val back: String,
) {
    fun repeat(r: Repeat) = repeatNames[r.ordinal]
    fun tone(t: Tone) = toneNames[t.ordinal]
    fun duration(min: Int) = if (min % 60 == 0) "${min / 60} h" else "$min min"
}

private val PT = Str(
    locale = Locale.forLanguageTag("pt-BR"), is24h = true, datePattern = "EEE, d 'de' MMM",
    appName = "Lembretes",
    pending = { if (it == 1) "1 pendente" else "$it pendentes" },
    nothingPending = "Nada pendente 🎉",
    newBtn = "Novo", settings = "Configurações",
    hint = { "Arraste → para concluir · ← para adiar $it · toque para abrir · segure e puxe ↓ para ver o de trás" },
    showDone = { "Mostrar concluídos ($it)" }, hideDone = { "Esconder concluídos ($it)" },
    clear = "Limpar",
    emptyTitle = "Nenhum lembrete ainda.", emptyHint = "Toque em + Novo para criar o primeiro.",
    doneMsg = "Concluído", snoozedMsg = { "Adiado $it" }, deletedMsg = "Apagado", clearedMsg = "Concluídos apagados",
    undo = "Desfazer",
    newReminder = "Novo lembrete", editReminder = "Editar lembrete",
    titlePlaceholder = "Do que você quer lembrar?", notesPlaceholder = "Detalhes (opcional)",
    whenLabel = "Quando?", noDate = "Sem data", pickDay = "Escolher dia", pickTime = "Escolher hora",
    repeatLabel = "Repetir", create = "Criar lembrete", save = "Salvar", ok = "OK", cancel = "Cancelar",
    inOneHour = "Em 1 hora", tonight = "Hoje 19h", tomorrow9 = "Amanhã 9h",
    today = "Hoje", tomorrow = "Amanhã", yesterday = "Ontem",
    repeatNames = listOf("Não repete", "Todo dia", "Toda semana", "Todo mês"),
    toneNames = listOf("Atrasado", "Hoje", "Próximo", "Sem data"),
    edit = "Editar", delete = "Apagar", done = "Feito", snooze = { "Adiar $it" },
    notifDefault = "Hora do seu lembrete!", channelName = "Lembretes",
    widgetEmpty = "Toque em + para criar um lembrete", behind = { "+$it atrás" },
    appearance = "Aparência", theme = "Tema", themeNames = listOf("Sistema", "Claro", "Escuro"),
    color = "Cor", accentNames = listOf("Roxo", "Azul", "Verde", "Rosa", "Laranja", "Grafite"),
    language = "Idioma", remindersSection = "Lembretes", snoozeFor = "Adiar por",
    widget = "Widget", widgetBackground = "Fundo do widget", widgetBgNames = listOf("Sólido", "Translúcido"),
    back = "Voltar",
)

private val EN = Str(
    locale = Locale.US, is24h = false, datePattern = "EEE, MMM d",
    appName = "Reminders",
    pending = { if (it == 1) "1 pending" else "$it pending" },
    nothingPending = "All done 🎉",
    newBtn = "New", settings = "Settings",
    hint = { "Swipe → to complete · ← to snooze $it · tap to open · hold and pull ↓ to see the one behind" },
    showDone = { "Show completed ($it)" }, hideDone = { "Hide completed ($it)" },
    clear = "Clear",
    emptyTitle = "No reminders yet.", emptyHint = "Tap + New to create your first one.",
    doneMsg = "Completed", snoozedMsg = { "Snoozed $it" }, deletedMsg = "Deleted", clearedMsg = "Completed cleared",
    undo = "Undo",
    newReminder = "New reminder", editReminder = "Edit reminder",
    titlePlaceholder = "What do you want to remember?", notesPlaceholder = "Details (optional)",
    whenLabel = "When?", noDate = "No date", pickDay = "Pick a day", pickTime = "Pick a time",
    repeatLabel = "Repeat", create = "Create reminder", save = "Save", ok = "OK", cancel = "Cancel",
    inOneHour = "In 1 hour", tonight = "Tonight 7pm", tomorrow9 = "Tomorrow 9am",
    today = "Today", tomorrow = "Tomorrow", yesterday = "Yesterday",
    repeatNames = listOf("Doesn't repeat", "Every day", "Every week", "Every month"),
    toneNames = listOf("Overdue", "Today", "Upcoming", "No date"),
    edit = "Edit", delete = "Delete", done = "Done", snooze = { "Snooze $it" },
    notifDefault = "Time for your reminder!", channelName = "Reminders",
    widgetEmpty = "Tap + to create a reminder", behind = { "+$it behind" },
    appearance = "Appearance", theme = "Theme", themeNames = listOf("System", "Light", "Dark"),
    color = "Color", accentNames = listOf("Purple", "Blue", "Green", "Pink", "Orange", "Graphite"),
    language = "Language", remindersSection = "Reminders", snoozeFor = "Snooze for",
    widget = "Widget", widgetBackground = "Widget background", widgetBgNames = listOf("Solid", "Translucent"),
    back = "Back",
)

private val ES = Str(
    locale = Locale.forLanguageTag("es"), is24h = true, datePattern = "EEE, d 'de' MMM",
    appName = "Recordatorios",
    pending = { if (it == 1) "1 pendiente" else "$it pendientes" },
    nothingPending = "Nada pendiente 🎉",
    newBtn = "Nuevo", settings = "Ajustes",
    hint = { "Desliza → para completar · ← para posponer $it · toca para abrir · mantén y tira ↓ para ver el de atrás" },
    showDone = { "Mostrar completados ($it)" }, hideDone = { "Ocultar completados ($it)" },
    clear = "Borrar",
    emptyTitle = "Aún no hay recordatorios.", emptyHint = "Toca + Nuevo para crear el primero.",
    doneMsg = "Completado", snoozedMsg = { "Pospuesto $it" }, deletedMsg = "Eliminado", clearedMsg = "Completados borrados",
    undo = "Deshacer",
    newReminder = "Nuevo recordatorio", editReminder = "Editar recordatorio",
    titlePlaceholder = "¿Qué quieres recordar?", notesPlaceholder = "Detalles (opcional)",
    whenLabel = "¿Cuándo?", noDate = "Sin fecha", pickDay = "Elegir día", pickTime = "Elegir hora",
    repeatLabel = "Repetir", create = "Crear recordatorio", save = "Guardar", ok = "OK", cancel = "Cancelar",
    inOneHour = "En 1 hora", tonight = "Hoy 19h", tomorrow9 = "Mañana 9h",
    today = "Hoy", tomorrow = "Mañana", yesterday = "Ayer",
    repeatNames = listOf("No se repite", "Cada día", "Cada semana", "Cada mes"),
    toneNames = listOf("Atrasado", "Hoy", "Próximo", "Sin fecha"),
    edit = "Editar", delete = "Eliminar", done = "Hecho", snooze = { "Posponer $it" },
    notifDefault = "¡Hora de tu recordatorio!", channelName = "Recordatorios",
    widgetEmpty = "Toca + para crear un recordatorio", behind = { "+$it detrás" },
    appearance = "Apariencia", theme = "Tema", themeNames = listOf("Sistema", "Claro", "Oscuro"),
    color = "Color", accentNames = listOf("Morado", "Azul", "Verde", "Rosa", "Naranja", "Grafito"),
    language = "Idioma", remindersSection = "Recordatorios", snoozeFor = "Posponer por",
    widget = "Widget", widgetBackground = "Fondo del widget", widgetBgNames = listOf("Sólido", "Translúcido"),
    back = "Volver",
)

fun strings(lang: Lang): Str = when (lang) {
    Lang.PT -> PT
    Lang.EN -> EN
    Lang.ES -> ES
}
