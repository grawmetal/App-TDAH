package app.insistente.verify

import android.Manifest
import android.app.PendingIntent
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

/** Tareas marcadas "Ya lo hice" cuya hora de preguntar ya llegó. */
fun dueVerifications(tasks: List<TaskEntity>, nowMs: Long): List<TaskEntity> =
    tasks.filter { it.status == TaskStatus.TO_CONFIRM && (it.confirmAt ?: Long.MAX_VALUE) <= nowMs + 5_000 }
        .sortedBy { it.confirmAt }

object VerifyNotifier {
    private const val NOTIFICATION_ID = 2

    suspend fun show(context: Context, alert: Boolean) {
        val due = dueVerifications(context.app.db.taskDao().all(), System.currentTimeMillis())
        val nmc = NotificationManagerCompat.from(context)
        if (due.isEmpty()) {
            nmc.cancel(NOTIFICATION_ID)
            return
        }
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, VerifyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val onDismiss = PendingIntent.getBroadcast(
            context, 3,
            Intent(context, VerifyReceiver::class.java).setAction(VerifyReceiver.ACTION_DISMISSED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = due.joinToString(" · ") { it.title }
        val n = NotificationCompat.Builder(context, AlertNotifier.loudChannel(context))
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("¿Seguro que lo hiciste?")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(open)
            .setDeleteIntent(onDismiss)
            .setFullScreenIntent(open, true)
            .setOnlyAlertOnce(!alert)
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            nmc.notify(NOTIFICATION_ID, n)
        }
    }
}
