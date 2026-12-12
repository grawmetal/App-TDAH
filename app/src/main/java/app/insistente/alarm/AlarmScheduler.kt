package app.insistente.alarm

import app.insistente.day.DayReceiver
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.insistente.MainActivity
import app.insistente.app
import app.insistente.alert.PreAlertReceiver
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import app.insistente.morning.MorningReceiver
import app.insistente.routine.HomeWifi
import app.insistente.routine.RoutineReceiver
import app.insistente.verify.VerifyReceiver
import app.insistente.waiting.FollowUpReceiver
import kotlinx.coroutines.flow.first

/**
 * Programa las alarmas con el reloj de alarmas de Android (AlarmManager).
 * Cada tarea tiene como máximo una alarma de cada tipo: programar otra reemplaza la anterior.
 */
class AlarmScheduler(private val context: Context) {
    private val am = context.getSystemService(AlarmManager::class.java)

    fun schedule(task: TaskEntity, level: Level, atMs: Long) = schedule(task.id, level, atMs)

    /** La alarma de la tarea, en el escalón [level]. El primer aviso trae su aviso suave 10 min antes. */
    fun schedule(taskId: Long, level: Level, atMs: Long) {
        setExact(atMs, taskIntent(taskId, level))
        if (level == Level.NOTIFY) PreAlertReceiver.scheduleTask(context, taskId, atMs)
    }

    /** La pregunta "¿Seguro que lo hiciste?". */
    fun scheduleVerify(taskId: Long, atMs: Long) =
        setExact(atMs, broadcast(VerifyReceiver::class.java, VerifyReceiver.ACTION_VERIFY, "verify/$taskId") {
            putExtra(EXTRA_TASK_ID, taskId)
        })

    /** El día de seguimiento de una tarea que espera a otra persona. */
    fun scheduleFollowUp(taskId: Long, atMs: Long) = setExact(atMs, followUpIntent(taskId))

    /** Cancela todo lo que esa tarea tenga pendiente (alarma, verificación y seguimiento). */
    fun cancel(taskId: Long) {
        am.cancel(taskIntent(taskId, null))
        am.cancel(broadcast(VerifyReceiver::class.java, VerifyReceiver.ACTION_VERIFY, "verify/$taskId") {})
        am.cancel(followUpIntent(taskId))
        PreAlertReceiver.cancelTask(context, taskId)
    }

    private fun followUpIntent(taskId: Long) =
        broadcast(FollowUpReceiver::class.java, FollowUpReceiver.ACTION_FOLLOW_UP, "followup/$taskId") {
            putExtra(EXTRA_TASK_ID, taskId)
        }

    /** Vuelve a poner todas las alarmas (por ejemplo, después de reiniciar el teléfono). */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        for (t in context.app.db.taskDao().all()) {
            when (t.status) {
                TaskStatus.PENDING -> {
                    val due = t.dueAt ?: continue
                    val level = t.alertLevel
                    if (level == null) schedule(t, Level.NOTIFY, due) else schedule(t, level, now)
                }
                TaskStatus.TO_CONFIRM -> t.confirmAt?.let { scheduleVerify(t.id, it) }
                TaskStatus.WAITING -> t.followUpAt?.let { scheduleFollowUp(t.id, it) }
                else -> Unit
            }
        }
        MorningReceiver.schedule(context, context.app.settingsStore.settings.first())
        RoutineReceiver.rescheduleAll(context)
        DayReceiver.scheduleAll(context)
        HomeWifi.registerCallback(context)
    }

    /** Programa una alarma exacta. Si la hora ya pasó, suena enseguida. */
    fun setExact(atMs: Long, pi: PendingIntent) {
        val at = maxOf(atMs, System.currentTimeMillis())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            // Sin permiso de alarmas exactas: suena, pero Android puede retrasarla un poco.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, openAppIntent()), pi)
        }
    }

    fun cancelIntent(pi: PendingIntent) = am.cancel(pi)

    /**
     * Arma la "dirección" de una alarma. Dos alarmas con la misma [key] son la misma:
     * la nueva reemplaza a la vieja.
     */
    fun broadcast(
        receiver: Class<out BroadcastReceiver>,
        action: String,
        key: String,
        extras: Intent.() -> Unit,
    ): PendingIntent {
        val intent = Intent(context, receiver)
            .setAction(action)
            .setData(Uri.parse("insistente://$key"))
            .apply(extras)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun taskIntent(taskId: Long, level: Level?): PendingIntent =
        broadcast(AlarmReceiver::class.java, AlarmReceiver.ACTION_FIRE, "task/$taskId") {
            putExtra(EXTRA_TASK_ID, taskId)
            if (level != null) putExtra(AlarmReceiver.EXTRA_LEVEL, level.name)
        }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val EXTRA_TASK_ID = "taskId"
    }
}
