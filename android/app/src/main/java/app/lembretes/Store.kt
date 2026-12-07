package app.lembretes

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Guarda os lembretes no aparelho e avisa o app, o widget e os alarmes de cada mudança. */
object Store {
    private const val PREFS = "lembretes"
    private const val KEY = "items"

    private val state = MutableStateFlow<List<Reminder>>(emptyList())
    private val inboxState = MutableStateFlow<List<Thought>>(emptyList())
    private val timerState = MutableStateFlow<FocusTimer?>(null)
    @Volatile private var loaded = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun flow(ctx: Context): StateFlow<List<Reminder>> {
        ensureLoaded(ctx)
        return state
    }

    fun current(ctx: Context): List<Reminder> {
        ensureLoaded(ctx)
        return state.value
    }

    fun inbox(ctx: Context): StateFlow<List<Thought>> {
        ensureLoaded(ctx)
        return inboxState
    }

    fun timer(ctx: Context): StateFlow<FocusTimer?> {
        ensureLoaded(ctx)
        return timerState
    }

    fun updateInbox(ctx: Context, transform: (List<Thought>) -> List<Thought>) {
        val app = ctx.applicationContext
        synchronized(this) {
            ensureLoaded(app)
            inboxState.value = transform(inboxState.value)
            prefs(app).edit().putString(KEY_INBOX, inboxToJson(inboxState.value)).apply()
        }
        refreshWidget(app)
    }

    fun setTimer(ctx: Context, timer: FocusTimer?) {
        val app = ctx.applicationContext
        synchronized(this) {
            ensureLoaded(app)
            timerState.value = timer
            // guarda o último lembrete do cronômetro, para os botões "Terminei" e "+5 min" depois que ele acaba
            timer?.let { prefs(app).edit().putString("lastTimer", it.reminderId).apply() }
            prefs(app).edit().putString(KEY_TIMER, timer?.let {
                JSONObject().put("id", it.reminderId).put("title", it.title).put("ends", it.endsAt).put("min", it.minutes).toString()
            }).apply()
        }
        refreshWidget(app)
    }

    /** Aplica uma mudança. O Job devolvido termina quando o widget já foi redesenhado. */
    fun update(ctx: Context, transform: (List<Reminder>) -> List<Reminder>): Job {
        val app = ctx.applicationContext
        val (old, new) = synchronized(this) {
            ensureLoaded(app)
            val old = state.value
            val new = transform(old)
            write(app, new)
            state.value = new
            old to new
        }
        Alarms.sync(app, old, new)
        return refreshWidget(app)
    }

    fun refreshWidget(ctx: Context): Job {
        val app = ctx.applicationContext
        return scope.launch { LembretesWidget().updateAll(app) }
    }

    private const val KEY_INBOX = "inbox"
    private const val KEY_TIMER = "timer"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    private fun ensureLoaded(ctx: Context) {
        if (loaded) return
        val app = ctx.applicationContext
        state.value = read(app)
        inboxState.value = runCatching {
            val arr = JSONArray(prefs(app).getString(KEY_INBOX, null) ?: "[]")
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Thought(id = o.getString("id"), text = o.getString("text"), createdAt = o.optLong("createdAt"))
            }
        }.getOrDefault(emptyList())
        timerState.value = runCatching {
            prefs(app).getString(KEY_TIMER, null)?.let {
                val o = JSONObject(it)
                FocusTimer(o.getString("id"), o.optString("title"), o.getLong("ends"), o.optInt("min", 5))
            }
        }.getOrNull()
        loaded = true
    }

    private fun inboxToJson(items: List<Thought>): String {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("id", it.id).put("text", it.text).put("createdAt", it.createdAt)) }
        return arr.toString()
    }

    private fun read(ctx: Context): List<Reminder> {
        val raw = prefs(ctx).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val steps = o.optJSONArray("steps")
                Reminder(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    notes = o.optString("notes"),
                    due = if (o.isNull("due")) null else o.getLong("due"),
                    repeat = runCatching { Repeat.valueOf(o.getString("repeat")) }.getOrDefault(Repeat.NONE),
                    done = o.optBoolean("done"),
                    createdAt = o.optLong("createdAt"),
                    steps = if (steps == null) emptyList() else List(steps.length()) { j ->
                        val so = steps.getJSONObject(j)
                        Step(id = so.getString("id"), text = so.getString("text"), done = so.optBoolean("done"))
                    },
                    nag = o.optBoolean("nag"),
                    preAlert = o.optInt("preAlert"),
                    routine = o.optBoolean("routine"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun write(ctx: Context, items: List<Reminder>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("notes", r.notes)
                put("due", r.due ?: JSONObject.NULL)
                put("repeat", r.repeat.name)
                put("done", r.done)
                put("createdAt", r.createdAt)
                put("steps", JSONArray().apply {
                    r.steps.forEach { st -> put(JSONObject().put("id", st.id).put("text", st.text).put("done", st.done)) }
                })
                put("nag", r.nag)
                put("preAlert", r.preAlert)
                put("routine", r.routine)
            })
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }
}
