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

    @Synchronized
    private fun ensureLoaded(ctx: Context) {
        if (loaded) return
        state.value = read(ctx.applicationContext)
        loaded = true
    }

    private fun read(ctx: Context): List<Reminder> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Reminder(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    notes = o.optString("notes"),
                    due = if (o.isNull("due")) null else o.getLong("due"),
                    repeat = runCatching { Repeat.valueOf(o.getString("repeat")) }.getOrDefault(Repeat.NONE),
                    done = o.optBoolean("done"),
                    createdAt = o.optLong("createdAt"),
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
            })
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}
