package app.insistente.alert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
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
import app.insistente.app
import app.insistente.data.TaskStatus
import app.insistente.routine.pendingItems
import app.insistente.routine.routineSlot
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Cuántos minutos antes llega el aviso suave. */
const val PRE_ALERT_MINUTES = 10

/**
 * A qué hora va el aviso suave, o null si ya no da tiempo
 * (por ejemplo, si creaste la tarea 5 minutos antes de su hora).
 */
fun preAlertAt(dueMs: Long, nowMs: Long): Long? {
    val at = dueMs - PRE_ALERT_MINUTES * 60_000L
    return if (at > nowMs + 30_000L) at else null
}

/**
 * El aviso suave "En 10 min: …". Sin sonido fuerte: una vibración corta, para que
 * la alarma no te tome por sorpresa. Se quita solo cuando llega la hora.
 */
class PreAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_TASK -> onTask(context, intent.getLongExtra(EXTRA_ID, -1))
                    ACTION_ROUTINE -> onRoutine(context, intent.getLongExtra(EXTRA_ID, -1))
                    ACTION_OK -> NotificationManagerCompat.from(context).cancel(intent.getIntExtra(EXTRA_NOTIFICATION, 0))
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun onTask(context: Context, id: Long) {
        if (!context.app.settingsStore.settings.first().preAlert) return
        val t = context.app.db.taskDao().byId(id) ?: return
        val due = t.dueAt ?: return
        val now = System.currentTimeMillis()
        // Ya la hiciste, la empezaste o le cambiaste la hora: no avisa.
        if (t.status != TaskStatus.PENDING || due <= now || due - now > (PRE_ALERT_MINUTES + 2) * 60_000L) return
        show(context, TASK_BASE + id.toInt(), AlertNotifier.displayText(t), due - now, "Ve preparándote.")
    }

    private suspend fun onRoutine(context: Context, id: Long) {
        if (!context.app.settingsStore.settings.first().preAlert) return
        val dao = context.app.db.routineDao()
        val r = dao.byId(id) ?: return
        if (!r.enabled || r.pausedUntilHome) return
        val now = System.currentTimeMillis()
        val slot = routineSlot(r, now, ZoneId.systemDefault())
        // Si ya la tomaste antes ("Ya la tomé"), no hace falta avisar.
        if (pendingItems(dao.items(r.id), dao.logs(slot), slot).isEmpty()) return
        show(context, ROUTINE_BASE + id.toInt(), r.name, PRE_ALERT_MINUTES * 60_000L, "Ve preparando el agua.")
    }

    private fun show(context: Context, notificationId: Int, what: String, inMs: Long, hint: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val minutes = ((inMs + 59_999L) / 60_000L).coerceAtLeast(1)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val ok = context.app.scheduler.broadcast(PreAlertReceiver::class.java, ACTION_OK, "pre-ok/$notificationId") {
            putExtra(EXTRA_NOTIFICATION, notificationId)
        }
        val n = NotificationCompat.Builder(context, CH_PRE)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("En $minutes min: $what")
            .setContentText(hint)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(minutes * 60_000L)
            .addAction(0, "Ya voy", ok)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, n)
        AvisoLog.add(context, "Antes", what, "SOFT", sound = false, aviso = 0)
    }

    companion object {
        const val CH_PRE = "antes-v2"
        /** Canal viejo (ponía puntito en el ícono). Se borra. */
        private const val CH_PRE_OLD = "antes"
        const val ACTION_TASK = "app.insistente.PRE_TASK"
        const val ACTION_ROUTINE = "app.insistente.PRE_ROUTINE"
        const val ACTION_OK = "app.insistente.PRE_OK"
        const val EXTRA_ID = "id"
        const val EXTRA_NOTIFICATION = "notification"
        private const val TASK_BASE = 20_000
        private const val ROUTINE_BASE = 30_000

        fun createChannel(context: Context) {
            val ch = NotificationChannel(CH_PRE, "Aviso suave antes", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "10 minutos antes de una tarea o rutina. Sin sonido fuerte, solo una vibración corta."
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 120)
                // Los avisos suaves no ponen puntito en el ícono.
                setShowBadge(false)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.deleteNotificationChannel(CH_PRE_OLD)
            nm.createNotificationChannel(ch)
        }

        private fun taskPi(context: Context, id: Long) =
            context.app.scheduler.broadcast(PreAlertReceiver::class.java, ACTION_TASK, "pre-task/$id") { putExtra(EXTRA_ID, id) }

        private fun routinePi(context: Context, id: Long) =
            context.app.scheduler.broadcast(PreAlertReceiver::class.java, ACTION_ROUTINE, "pre-routine/$id") { putExtra(EXTRA_ID, id) }

        fun scheduleTask(context: Context, id: Long, dueMs: Long) {
            val at = preAlertAt(dueMs, System.currentTimeMillis())
            if (at == null) cancelTask(context, id) else context.app.scheduler.setExact(at, taskPi(context, id))
        }

        fun cancelTask(context: Context, id: Long) {
            context.app.scheduler.cancelIntent(taskPi(context, id))
            NotificationManagerCompat.from(context).cancel(TASK_BASE + id.toInt())
        }

        fun scheduleRoutine(context: Context, id: Long, ringMs: Long) {
            val at = preAlertAt(ringMs, System.currentTimeMillis())
            if (at == null) context.app.scheduler.cancelIntent(routinePi(context, id))
            else context.app.scheduler.setExact(at, routinePi(context, id))
        }

        fun cancelRoutine(context: Context, id: Long) {
            context.app.scheduler.cancelIntent(routinePi(context, id))
            NotificationManagerCompat.from(context).cancel(ROUTINE_BASE + id.toInt())
        }
    }
}
