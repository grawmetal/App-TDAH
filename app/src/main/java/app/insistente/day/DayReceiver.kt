package app.insistente.day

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
import app.insistente.widget.NextWidget
import app.insistente.data.TaskEntity
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * "Tu día": a las 9 de la noche lo que falte pasa a Mis tareas,
 * y a la 1 y a las 6 de la tarde te recuerda con calma lo que falta.
 */
class DayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_CLOSE -> { rollOver(context); scheduleAll(context) }
                    ACTION_NUDGE -> { nudge(context); scheduleAll(context) }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun nudge(context: Context) {
        val zone = ZoneId.systemDefault()
        val day = planningDay(System.currentTimeMillis(), zone).toEpochDay()
        val missing = context.app.db.dayDao().forDay(day).filter { it.doneAt == null }
        if (missing.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 3,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_DAY, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, PreAlertReceiver.CH_PRE)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(if (missing.size == 1) "Tu día: falta 1" else "Tu día: faltan ${missing.size}")
            .setContentText("¿Le das a una? Por ejemplo: ${missing.first().title}")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        AvisoLog.add(context, "Tu día", "faltan ${missing.size}", "SOFT", sound = false, aviso = 0)
    }

    companion object {
        const val ACTION_CLOSE = "app.insistente.DAY_CLOSE"
        const val ACTION_NUDGE = "app.insistente.DAY_NUDGE"
        const val EXTRA_OPEN_DAY = "openDay"
        private const val NOTIFICATION_ID = 41_000

        /**
         * Lo que quedó sin hacer de días que ya se cerraron pasa a Mis tareas (sin fecha, sin alarma).
         * Se llama a las 9 pm y también al abrir la app, por si el teléfono estaba apagado.
         */
        /**
         * Pone al día el aviso "Tu día: faltan N" después de palomear: si ya no falta nada, se quita
         * (y con él el puntito del ícono). Si falta algo, se queda como estaba, sin volver a sonar.
         */
        suspend fun refreshNudge(context: Context) {
            val day = planningDay(System.currentTimeMillis(), ZoneId.systemDefault()).toEpochDay()
            val missing = context.app.db.dayDao().forDay(day).count { it.doneAt == null }
            if (missing == 0) NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }

        /** Ya estás viendo Tu día: el recordatorio sobra. */
        fun clearNudge(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

        suspend fun rollOver(context: Context) {
            val db = context.app.db
            val now = System.currentTimeMillis()
            val today = planningDay(now, ZoneId.systemDefault()).toEpochDay()
            val left = db.dayDao().undoneBefore(today)
            for (item in left) db.taskDao().insert(TaskEntity(title = item.title, createdAt = now))
            db.dayDao().deleteBefore(today)
            refreshNudge(context)
            NextWidget.refresh(context)
        }

        fun scheduleAll(context: Context) {
            val s = context.app.scheduler
            val zone = ZoneId.systemDefault()
            val now = System.currentTimeMillis()
            s.setExact(nextAtHour(now, DAY_CLOSE_HOUR, zone), s.broadcast(DayReceiver::class.java, ACTION_CLOSE, "day-close") {})
            val nextNudge = DAY_NUDGE_HOURS.minOf { nextAtHour(now, it, zone) }
            s.setExact(nextNudge, s.broadcast(DayReceiver::class.java, ACTION_NUDGE, "day-nudge") {})
        }
    }
}
