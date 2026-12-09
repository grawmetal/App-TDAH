package app.insistente.waiting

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
import app.insistente.R
import app.insistente.alert.AlertNotifier
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Seguimientos cuya fecha ya llegó. */
fun dueFollowUps(tasks: List<TaskEntity>, nowMs: Long): List<TaskEntity> =
    tasks.filter { it.status == TaskStatus.WAITING && (it.followUpAt ?: Long.MAX_VALUE) <= nowMs + 5_000 }
        .sortedBy { it.followUpAt }

/** El día de seguimiento pregunta "¿Ya te respondió…?". */
class FollowUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_FOLLOW_UP -> show(context, alert = true)
                    ACTION_DISMISSED -> {
                        // Lo quitaste sin responder: vuelve a preguntar en 30 minutos.
                        val now = System.currentTimeMillis()
                        dueFollowUps(context.app.db.taskDao().all(), now).forEach {
                            context.app.scheduler.scheduleFollowUp(it.id, now + 30 * 60_000L)
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FOLLOW_UP = "app.insistente.FOLLOW_UP"
        const val ACTION_DISMISSED = "app.insistente.FOLLOW_UP_DISMISSED"
        private const val NOTIFICATION_ID = 6

        suspend fun show(context: Context, alert: Boolean) {
            val due = dueFollowUps(context.app.db.taskDao().all(), System.currentTimeMillis())
            val nmc = NotificationManagerCompat.from(context)
            if (due.isEmpty()) {
                nmc.cancel(NOTIFICATION_ID)
                return
            }
            val open = PendingIntent.getActivity(
                context, 6,
                Intent(context, FollowUpActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val onDismiss = PendingIntent.getBroadcast(
                context, 7,
                Intent(context, FollowUpReceiver::class.java).setAction(ACTION_DISMISSED),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val first = due.first()
            val title = if (due.size == 1) "¿Ya te respondió ${first.waitingFor}?" else "Tienes ${due.size} seguimientos"
            val text = due.joinToString(" · ") { "${it.waitingFor}: ${it.title}" }
            val n = NotificationCompat.Builder(context, AlertNotifier.CH_NOTIFY)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(open)
                .setDeleteIntent(onDismiss)
                .setOnlyAlertOnce(!alert)
                .build()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                nmc.notify(NOTIFICATION_ID, n)
            }
        }
    }
}
