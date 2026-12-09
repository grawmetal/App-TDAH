package app.insistente.morning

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
import app.insistente.alert.AlertNotifier
import app.insistente.app
import app.insistente.data.Settings
import app.insistente.data.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Cada mañana abre la lista del día sola. En la noche (si lo activas) manda un resumen suave. */
class MorningReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = context.app.settingsStore.settings.first()
                when (intent.action) {
                    ACTION_MORNING -> showMorning(context, settings)
                    ACTION_NIGHT -> if (settings.nightSummary) showNight(context)
                }
                schedule(context, settings)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun showMorning(context: Context, settings: Settings) {
        val dao = context.app.db.taskDao()
        val now = System.currentTimeMillis()
        val list = buildMorning(dao.all(), now, ZoneId.systemDefault(), settings.nudgeEveryDays)
        if (list.isEmpty) return
        // Las tareas sin fecha que se te muestran hoy ya no se repiten hasta dentro de unos días.
        list.undated.forEach { dao.update(it.copy(lastNudgedAt = now)) }

        val open = Intent(context, MorningActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MorningActivity.EXTRA_UNDATED, list.undated.map { it.id }.toLongArray())
        val pi = PendingIntent.getActivity(
            context, 4, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val count = list.due.size + list.followUps.size + list.undated.size
        notify(
            context, MORNING_ID,
            NotificationCompat.Builder(context, AlertNotifier.CH_NOTIFY)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Buenos días. Esto es lo de hoy")
                .setContentText("$count cosas para hoy. Tócame para verlas.")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .setAutoCancel(true),
        )
        runCatching { context.startActivity(open) }
    }

    private suspend fun showNight(context: Context) {
        val zone = ZoneId.systemDefault()
        val tomorrow = Instant.now().atZone(zone).toLocalDate().plusDays(1)
        val items = context.app.db.taskDao().all().filter {
            it.status != TaskStatus.DONE && it.dueAt != null &&
                Instant.ofEpochMilli(it.dueAt).atZone(zone).toLocalDate() == tomorrow
        }
        if (items.isEmpty()) return
        val text = items.joinToString(" · ") { it.title }
        notify(
            context, NIGHT_ID,
            NotificationCompat.Builder(context, AlertNotifier.CH_NOTIFY)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Mañana tienes ${items.size}")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, 5, Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                ),
        )
    }

    private fun notify(context: Context, id: Int, b: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(id, b.build())
        }
    }

    companion object {
        const val ACTION_MORNING = "app.insistente.MORNING"
        const val ACTION_NIGHT = "app.insistente.NIGHT"
        private const val MORNING_ID = 4
        private const val NIGHT_ID = 5
        const val NIGHT_HOUR = 21

        /** Programa la próxima mañana y la próxima noche. */
        fun schedule(context: Context, settings: Settings) {
            val s = context.app.scheduler
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            s.setExact(
                nextDailyAt(now, settings.morningHour, settings.morningMinute, zone),
                s.broadcast(MorningReceiver::class.java, ACTION_MORNING, "morning") {},
            )
            val night = s.broadcast(MorningReceiver::class.java, ACTION_NIGHT, "night") {}
            if (settings.nightSummary) s.setExact(nextDailyAt(now, NIGHT_HOUR, 0, zone), night) else s.cancelIntent(night)
        }
    }
}
