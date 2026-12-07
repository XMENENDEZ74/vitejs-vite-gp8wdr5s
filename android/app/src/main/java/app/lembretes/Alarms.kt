package app.lembretes

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build

const val EXTRA_ID = "id"
const val EXTRA_FOCUS = "focus"
const val EXTRA_NEW = "new"
private const val ACTION_ALARM = "app.lembretes.ALARM"
private const val ACTION_DONE = "app.lembretes.DONE"
private const val ACTION_SNOOZE = "app.lembretes.SNOOZE"
private const val IMMUTABLE = PendingIntent.FLAG_IMMUTABLE

/** Agenda um alarme exato para cada lembrete pendente com data futura. */
object Alarms {
    private fun pending(ctx: Context, id: String, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, AlarmReceiver::class.java)
                .setAction(ACTION_ALARM)
                .setData(Uri.parse("lembrete://alarm/$id"))
                .putExtra(EXTRA_ID, id),
            flags or IMMUTABLE,
        )

    fun sync(ctx: Context, old: List<Reminder>, new: List<Reminder>) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        old.forEach { r ->
            pending(ctx, r.id, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        }
        new.forEach { r ->
            val due = r.due ?: return@forEach
            if (r.done || due <= now) return@forEach
            val pi = pending(ctx, r.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return@forEach
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
            }
        }
    }
}

object Notifier {
    private const val CHANNEL = "lembretes"

    fun ensureChannel(ctx: Context) {
        val name = strings(SettingsStore.current(ctx).lang).channelName
        val ch = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
        }
        ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
    }

    fun openAppIntent(ctx: Context, focusId: String?): Intent =
        Intent(ctx, MainActivity::class.java)
            .setData(Uri.parse("lembrete://open/${focusId ?: ""}"))
            .putExtra(EXTRA_FOCUS, focusId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun show(ctx: Context, r: Reminder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(ctx)
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val body = r.notes.ifBlank { s.notifDefault }
        val open = PendingIntent.getActivity(
            ctx, 0, openAppIntent(ctx, r.id), PendingIntent.FLAG_UPDATE_CURRENT or IMMUTABLE,
        )
        fun action(act: String) = PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, ActionReceiver::class.java)
                .setAction(act)
                .setData(Uri.parse("lembrete://$act/${r.id}"))
                .putExtra(EXTRA_ID, r.id),
            PendingIntent.FLAG_UPDATE_CURRENT or IMMUTABLE,
        )
        val icon = Icon.createWithResource(ctx, R.drawable.ic_bell)
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_bell)
            .setColor(prefs.accent.color.toInt())
            .setContentTitle(r.title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(icon, "✓ ${s.done}", action(ACTION_DONE)).build())
            .addAction(Notification.Action.Builder(icon, "+${s.duration(prefs.snoozeMin)}", action(ACTION_SNOOZE)).build())
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(r.id.hashCode(), n)
    }

    fun cancel(ctx: Context, id: String) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(id.hashCode())
    }
}

/** Disparado na hora do lembrete. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val r = Store.current(ctx).find { it.id == id && !it.done } ?: return
        Notifier.show(ctx, r)
        val pr = goAsync()
        Store.refreshWidget(ctx).invokeOnCompletion { pr.finish() } // o cartão passa a "Atrasado"
    }
}

/** Botões "Feito" e "+tempo de adiar" da notificação. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        Notifier.cancel(ctx, id)
        val job = when (intent.action) {
            ACTION_DONE -> Store.update(ctx) { it.complete(id) }
            ACTION_SNOOZE -> Store.update(ctx) { it.snooze(id, SettingsStore.current(ctx).snoozeMin) }
            else -> return
        }
        val pr = goAsync()
        job.invokeOnCompletion { pr.finish() }
    }
}

/** Depois de reiniciar o celular (ou atualizar o app), os alarmes precisam ser agendados de novo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Alarms.sync(ctx, emptyList(), Store.current(ctx))
        val pr = goAsync()
        Store.refreshWidget(ctx).invokeOnCompletion { pr.finish() }
    }
}
