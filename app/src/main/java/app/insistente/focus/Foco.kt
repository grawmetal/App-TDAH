package app.insistente.focus

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.insistente.MainActivity
import app.insistente.R
import app.insistente.alert.PreAlertReceiver
import app.insistente.alert.AvisoLog
import app.insistente.app

/** Un rato de trabajo con reloj: qué tarea, cuándo empezó y cuánto dura. */
data class FocusSession(
    val taskId: Long,
    val title: String,
    val startAt: Long,
    val minutes: Int,
    /** Si está en pausa, desde cuándo. */
    val pausedAt: Long? = null,
    /** Tiempo total que ha estado en pausa. */
    val pausedMs: Long = 0,
)

/** Los tiempos que puedes elegir. */
val FOCUS_OPTIONS = listOf(5, 15, 25, 45)

/** Cuánto dura de entrada: lo que dijiste que tarda la tarea (máximo 45 min), o 25 min. */
fun defaultFocusMinutes(taskMinutes: Int?): Int = when {
    taskMinutes == null -> 25
    taskMinutes <= 15 -> 15
    else -> 45
}

/** Cuánto tiempo de trabajo lleva (sin contar pausas). */
fun focusElapsedMs(s: FocusSession, now: Long): Long {
    val end = s.pausedAt ?: now
    return (end - s.startAt - s.pausedMs).coerceAtLeast(0)
}

/** Lo que falta. Negativo = ya te pasaste (y no pasa nada). */
fun focusRemainingMs(s: FocusSession, now: Long): Long = s.minutes * 60_000L - focusElapsedMs(s, now)

/** Qué parte del reloj queda llena: 1 al empezar, 0 al acabar. */
fun focusFraction(s: FocusSession, now: Long): Float =
    (focusRemainingMs(s, now).toFloat() / (s.minutes * 60_000L)).coerceIn(0f, 1f)

/** "19:00" o "+3:20" si ya te pasaste. */
fun focusClock(remainingMs: Long): String {
    val over = remainingMs < 0
    val total = (if (over) -remainingMs else remainingMs + 999) / 1000
    val text = "%d:%02d".format(total / 60, total % 60)
    return if (over) "+$text" else text
}

/**
 * Guarda el rato de trabajo en el teléfono, para que siga contando aunque cierres la app.
 * Solo hay uno a la vez.
 */
object Foco {
    private fun prefs(context: Context) = context.applicationContext
        .createDeviceProtectedStorageContext()
        .getSharedPreferences("foco", Context.MODE_PRIVATE)

    fun get(context: Context): FocusSession? {
        val p = prefs(context)
        if (!p.contains("taskId")) return null
        return FocusSession(
            taskId = p.getLong("taskId", 0),
            title = p.getString("title", "") ?: "",
            startAt = p.getLong("startAt", 0),
            minutes = p.getInt("minutes", 25),
            pausedAt = p.getLong("pausedAt", 0).takeIf { it > 0 },
            pausedMs = p.getLong("pausedMs", 0),
        )
    }

    private fun save(context: Context, s: FocusSession) {
        prefs(context).edit()
            .putLong("taskId", s.taskId)
            .putString("title", s.title)
            .putLong("startAt", s.startAt)
            .putInt("minutes", s.minutes)
            .putLong("pausedAt", s.pausedAt ?: 0)
            .putLong("pausedMs", s.pausedMs)
            .apply()
        scheduleEnd(context, s)
    }

    fun start(context: Context, taskId: Long, title: String, minutes: Int) =
        save(context, FocusSession(taskId, title, System.currentTimeMillis(), minutes))

    fun setMinutes(context: Context, minutes: Int) {
        get(context)?.let { save(context, it.copy(minutes = minutes)) }
    }

    fun pause(context: Context) {
        val s = get(context) ?: return
        if (s.pausedAt == null) save(context, s.copy(pausedAt = System.currentTimeMillis()))
    }

    fun resume(context: Context) {
        val s = get(context) ?: return
        val at = s.pausedAt ?: return
        save(context, s.copy(pausedAt = null, pausedMs = s.pausedMs + (System.currentTimeMillis() - at)))
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        context.app.scheduler.cancelIntent(endIntent(context))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** Al acabar el tiempo, un aviso suave (no la alarma fuerte). En pausa no avisa. */
    private fun scheduleEnd(context: Context, s: FocusSession) {
        val pi = endIntent(context)
        val remaining = focusRemainingMs(s, System.currentTimeMillis())
        if (s.pausedAt != null || remaining <= 0) context.app.scheduler.cancelIntent(pi)
        else context.app.scheduler.setExact(System.currentTimeMillis() + remaining, pi)
    }

    private fun endIntent(context: Context) =
        context.app.scheduler.broadcast(FocusReceiver::class.java, ACTION_END, "focus-end") {}

    const val ACTION_END = "app.insistente.FOCUS_END"
    const val EXTRA_OPEN_FOCUS = "openFocus"
    private const val NOTIFICATION_ID = 40_000

    internal fun showEnd(context: Context) {
        val s = get(context) ?: return
        if (s.pausedAt != null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_FOCUS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, PreAlertReceiver.CH_PRE)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Se acabó el tiempo: ${s.title}")
            .setContentText("¿Cómo vas? Si sigues, no pasa nada.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        AvisoLog.add(context, "Reloj", s.title, "SOFT", sound = false, aviso = 0)
    }
}

class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Foco.ACTION_END) Foco.showEnd(context)
    }
}
