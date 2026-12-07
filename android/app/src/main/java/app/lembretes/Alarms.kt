package app.lembretes

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.provider.Settings
import android.media.RingtoneManager
import android.media.AudioAttributes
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
private const val EXTRA_KIND = "kind"
private const val ACTION_ALARM = "app.lembretes.ALARM"
private const val ACTION_DONE = "app.lembretes.DONE"
private const val ACTION_SNOOZE = "app.lembretes.SNOOZE"
private const val ACTION_STEP = "app.lembretes.STEP"
private const val ACTION_TIMER = "app.lembretes.TIMER"
private const val ACTION_TIMER_DONE = "app.lembretes.TIMER_DONE"
private const val ACTION_TIMER_MORE = "app.lembretes.TIMER_MORE"
private const val ACTION_TIMER_STOP = "app.lembretes.TIMER_STOP"
private const val IMMUTABLE = PendingIntent.FLAG_IMMUTABLE
private const val TIMER_MINUTES = 5

/** Tipos de alarme: na hora, aviso antes, repetição insistente e fim do cronômetro. */
enum class AlarmKind { MAIN, PRE, NAG, TIMER }

object Alarms {
    private fun pending(ctx: Context, kind: AlarmKind, id: String, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, AlarmReceiver::class.java)
                .setAction(ACTION_ALARM)
                .setData(Uri.parse("lembrete://${kind.name.lowercase()}/$id"))
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_KIND, kind.name),
            flags or IMMUTABLE,
        )

    fun schedule(ctx: Context, kind: AlarmKind, id: String, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(ctx, kind, id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(ctx: Context, kind: AlarmKind, id: String) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        pending(ctx, kind, id, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
    }

    /** Reagenda tudo depois de qualquer mudança nos lembretes. */
    fun sync(ctx: Context, old: List<Reminder>, new: List<Reminder>) {
        val now = System.currentTimeMillis()
        val nagMs = SettingsStore.current(ctx).nagMin * 60_000L
        old.forEach { r ->
            cancel(ctx, AlarmKind.MAIN, r.id)
            cancel(ctx, AlarmKind.PRE, r.id)
            cancel(ctx, AlarmKind.NAG, r.id)
        }
        new.forEach { r ->
            val due = r.due ?: return@forEach
            if (r.done) return@forEach
            if (due > now) {
                schedule(ctx, AlarmKind.MAIN, r.id, due)
                val pre = due - r.preAlert * 60_000L
                if (r.preAlert > 0 && pre > now) schedule(ctx, AlarmKind.PRE, r.id, pre)
            } else if (r.nag) {
                // já passou da hora e ninguém respondeu: continua insistindo
                schedule(ctx, AlarmKind.NAG, r.id, now + nagMs)
            }
        }
    }
}

/** Cronômetro "só 5 minutos". */
object FocusTimers {
    fun start(ctx: Context, r: Reminder, minutes: Int = TIMER_MINUTES) {
        val ends = System.currentTimeMillis() + minutes * 60_000L
        Store.timer(ctx).value?.let { Alarms.cancel(ctx, AlarmKind.TIMER, it.reminderId) }
        Store.setTimer(ctx, FocusTimer(r.id, r.title, ends, minutes))
        Alarms.schedule(ctx, AlarmKind.TIMER, r.id, ends)
        Notifier.cancel(ctx, r.id)
        Notifier.showTimerRunning(ctx, r.title, ends)
    }

    fun stop(ctx: Context) {
        Store.timer(ctx).value?.let { Alarms.cancel(ctx, AlarmKind.TIMER, it.reminderId) }
        Store.setTimer(ctx, null)
        Notifier.cancelTimer(ctx)
    }
}

object Notifier {
    private const val CHANNEL = "lembretes"
    private const val CHANNEL_FOCUS = "foco"
    private const val TIMER_ID = 0x5F0C05
    private const val TEST_ID = 0x5E57

    private fun soundUri(p: Prefs): Uri? = when (p.sound) {
        SoundMode.SILENT -> null
        SoundMode.ALARM -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        SoundMode.CUSTOM -> p.soundUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        SoundMode.DEFAULT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    /**
     * O Android não deixa mudar o som de um canal depois de criado, então cada combinação
     * de som tem o seu canal, e os canais antigos são apagados.
     */
    fun channelId(p: Prefs) = "lembretes_" + Integer.toHexString("${p.sound}|${p.loudSound}|${p.soundUri}".hashCode())

    fun ensureChannel(ctx: Context): String {
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val id = channelId(prefs)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return id
        nm.notificationChannels
            .filter { it.id.startsWith(CHANNEL) && it.id != id }
            .forEach { nm.deleteNotificationChannel(it.id) }
        nm.createNotificationChannel(
            NotificationChannel(id, s.channelName, NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                val attrs = AudioAttributes.Builder()
                    .setUsage(if (prefs.loudSound) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(soundUri(prefs), attrs)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_FOCUS, s.focusChannel, NotificationManager.IMPORTANCE_LOW)
        )
        return id
    }

    /** Abre a tela do Android com os ajustes deste canal (volume, silencioso etc.). */
    fun channelSettingsIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, ensureChannel(ctx))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Mostra uma notificação de teste com o som escolhido. Devolve false se não há permissão. */
    fun showTest(ctx: Context): Boolean {
        if (!allowed(ctx)) return false
        val channel = ensureChannel(ctx)
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val n = base(ctx, channel, prefs)
            .setContentTitle(s.testTitle)
            .setContentText(s.testBody)
            .setAutoCancel(true)
            .setTimeoutAfter(15_000L)
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(TEST_ID, n)
        return true
    }

    private fun allowed(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun openAppIntent(ctx: Context, focusId: String?): Intent =
        Intent(ctx, MainActivity::class.java)
            .setData(Uri.parse("lembrete://open/${focusId ?: ""}"))
            .putExtra(EXTRA_FOCUS, focusId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    private fun openPi(ctx: Context, id: String?) = PendingIntent.getActivity(
        ctx, 0, openAppIntent(ctx, id), PendingIntent.FLAG_UPDATE_CURRENT or IMMUTABLE,
    )

    private fun actionPi(ctx: Context, act: String, id: String) = PendingIntent.getBroadcast(
        ctx, 0,
        Intent(ctx, ActionReceiver::class.java)
            .setAction(act)
            .setData(Uri.parse("lembrete://$act/$id"))
            .putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or IMMUTABLE,
    )

    private fun action(ctx: Context, label: String, act: String, id: String) =
        Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_bell), label, actionPi(ctx, act, id)).build()

    private fun base(ctx: Context, channel: String, prefs: Prefs) =
        Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_bell)
            .setColor(prefs.accent.color.toInt())

    /** Aviso na hora (e a cada repetição do modo insistente). */
    fun show(ctx: Context, r: Reminder) {
        if (!allowed(ctx)) return
        val channel = ensureChannel(ctx)
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val body = listOfNotNull(
            r.nextStep?.let { s.nextStep(it.text) },
            r.notes.takeIf { it.isNotBlank() },
        ).joinToString("\n").ifBlank { s.notifDefault }
        val step = r.nextStep
        val n = base(ctx, channel, prefs)
            .setContentTitle(r.title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPi(ctx, r.id))
            .addAction(
                if (step != null && r.steps.size > 1) action(ctx, "✓ ${s.stepBtn}", ACTION_STEP, r.id)
                else action(ctx, "✓ ${s.done}", ACTION_DONE, r.id)
            )
            .addAction(action(ctx, "+${s.duration(prefs.snoozeMin)}", ACTION_SNOOZE, r.id))
            .addAction(action(ctx, "⏱ ${s.startTimer}", ACTION_TIMER, r.id))
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(r.id.hashCode(), n)
    }

    /** Aviso antecipado ("Daqui a 15 min: ..."). */
    fun showPre(ctx: Context, r: Reminder) {
        if (!allowed(ctx)) return
        val channel = ensureChannel(ctx)
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val due = r.due ?: return
        val left = ((due - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1).toInt()
        val n = base(ctx, channel, prefs)
            .setContentTitle(s.preNotif(s.duration(left), r.title))
            .setContentText(formatTime(due, s))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setTimeoutAfter(left * 60_000L)
            .setContentIntent(openPi(ctx, r.id))
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(r.id.hashCode() + 1, n)
    }

    /** Notificação fixa com a contagem regressiva do "só 5 minutos". */
    fun showTimerRunning(ctx: Context, title: String, endsAt: Long) {
        if (!allowed(ctx)) return
        ensureChannel(ctx)
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val n = base(ctx, CHANNEL_FOCUS, prefs)
            .setContentTitle(s.timerTitle(title))
            .setContentText(s.until(formatTime(endsAt, s)))
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(endsAt)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi(ctx, null))
            .addAction(action(ctx, s.finished, ACTION_TIMER_DONE, "timer"))
            .addAction(action(ctx, s.stop, ACTION_TIMER_STOP, "timer"))
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(TIMER_ID, n)
    }

    fun showTimerEnd(ctx: Context, t: FocusTimer) {
        if (!allowed(ctx)) return
        val channel = ensureChannel(ctx)
        val prefs = SettingsStore.current(ctx)
        val s = strings(prefs.lang)
        val n = base(ctx, channel, prefs)
            .setContentTitle(s.timerEndTitle)
            .setContentText(s.timerEndBody(t.title))
            .setStyle(Notification.BigTextStyle().bigText(s.timerEndBody(t.title)))
            .setAutoCancel(true)
            .setContentIntent(openPi(ctx, t.reminderId))
            .addAction(action(ctx, "✓ ${s.finished}", ACTION_TIMER_DONE, "timer"))
            .addAction(action(ctx, s.more5, ACTION_TIMER_MORE, "timer"))
            .addAction(action(ctx, s.stop, ACTION_TIMER_STOP, "timer"))
            .build()
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(TIMER_ID)
        nm.notify(TIMER_ID, n)
    }

    fun cancel(ctx: Context, id: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(id.hashCode())
        nm.cancel(id.hashCode() + 1)
    }

    fun cancelTimer(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(TIMER_ID)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val kind = runCatching { AlarmKind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: "MAIN") }.getOrDefault(AlarmKind.MAIN)
        if (kind == AlarmKind.TIMER) {
            val t = Store.timer(ctx).value
            if (t != null && t.reminderId == id) {
                Store.setTimer(ctx, null)
                Notifier.showTimerEnd(ctx, t)
            }
            return
        }
        val r = Store.current(ctx).find { it.id == id && !it.done } ?: return
        val now = System.currentTimeMillis()
        when (kind) {
            AlarmKind.PRE -> Notifier.showPre(ctx, r)
            AlarmKind.MAIN, AlarmKind.NAG -> {
                // o insistente só vale enquanto o lembrete continua vencido
                if (kind == AlarmKind.NAG && (r.due == null || r.due > now || !r.nag)) return
                Notifier.cancel(ctx, id) // remove a anterior para a nova tocar de novo
                Notifier.show(ctx, r)
                if (r.nag) Alarms.schedule(ctx, AlarmKind.NAG, id, now + SettingsStore.current(ctx).nagMin * 60_000L)
            }
            AlarmKind.TIMER -> {}
        }
        val pr = goAsync()
        Store.refreshWidget(ctx).invokeOnCompletion { pr.finish() } // o cartão passa a "Atrasado"
    }
}

/** Botões das notificações. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val prefs = SettingsStore.current(ctx)
        val job = when (intent.action) {
            ACTION_DONE -> { Notifier.cancel(ctx, id); Store.update(ctx) { it.complete(id) } }
            ACTION_STEP -> { Notifier.cancel(ctx, id); Store.update(ctx) { it.doNextStep(id) } }
            ACTION_SNOOZE -> { Notifier.cancel(ctx, id); Store.update(ctx) { it.snooze(id, prefs.snoozeMin) } }
            ACTION_TIMER -> {
                val r = Store.current(ctx).find { it.id == id } ?: return
                FocusTimers.start(ctx, r)
                return
            }
            ACTION_TIMER_DONE -> {
                val t = Store.timer(ctx).value
                val last = t?.reminderId ?: lastTimerId(ctx)
                FocusTimers.stop(ctx)
                if (last == null) return
                Store.update(ctx) { it.complete(last) }
            }
            ACTION_TIMER_MORE -> {
                val last = lastTimerId(ctx) ?: return
                val r = Store.current(ctx).find { it.id == last } ?: return
                FocusTimers.start(ctx, r)
                return
            }
            ACTION_TIMER_STOP -> { FocusTimers.stop(ctx); return }
            else -> return
        }
        val pr = goAsync()
        job.invokeOnCompletion { pr.finish() }
    }

    /** Depois que o cronômetro acaba, lembra de qual lembrete era (para "Terminei" e "+5 min"). */
    private fun lastTimerId(ctx: Context): String? =
        ctx.getSharedPreferences("lembretes", Context.MODE_PRIVATE).getString("lastTimer", null)
}

/** Depois de reiniciar o celular (ou atualizar o app), os alarmes precisam ser agendados de novo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Alarms.sync(ctx, emptyList(), Store.current(ctx))
        Store.timer(ctx).value?.let { t ->
            if (t.endsAt > System.currentTimeMillis()) Alarms.schedule(ctx, AlarmKind.TIMER, t.reminderId, t.endsAt)
            else Store.setTimer(ctx, null)
        }
        val pr = goAsync()
        Store.refreshWidget(ctx).invokeOnCompletion { pr.finish() }
    }
}
