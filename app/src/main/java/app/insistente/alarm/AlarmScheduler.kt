package app.insistente.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.insistente.MainActivity
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/**
 * Programa las alarmas con el reloj de alarmas de Android (AlarmManager).
 * Hay como máximo una alarma por tarea: programar otra reemplaza la anterior.
 */
class AlarmScheduler(private val context: Context) {
    private val am = context.getSystemService(AlarmManager::class.java)

    fun schedule(task: TaskEntity, level: Level, atMs: Long) = schedule(task.id, level, atMs)

    fun schedule(taskId: Long, level: Level, atMs: Long) {
        val at = maxOf(atMs, System.currentTimeMillis())
        val pi = alarmIntent(taskId, level)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            // Sin permiso de alarmas exactas: suena, pero Android puede retrasarla un poco.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, openAppIntent()), pi)
        }
    }

    fun cancel(taskId: Long) {
        am.cancel(alarmIntent(taskId, null))
    }

    /** Vuelve a poner todas las alarmas (por ejemplo, después de reiniciar el teléfono). */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        for (t in context.app.db.taskDao().all()) {
            val due = t.dueAt ?: continue
            if (t.status != TaskStatus.PENDING) continue
            val level = t.alertLevel
            if (level == null) schedule(t, Level.NOTIFY, due) else schedule(t, level, now)
        }
    }

    private fun alarmIntent(taskId: Long, level: Level?): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            // La "dirección" identifica la alarma de esta tarea para poder reemplazarla o cancelarla.
            .setData(Uri.parse("insistente://task/$taskId"))
            .putExtra(AlarmReceiver.EXTRA_TASK_ID, taskId)
        if (level != null) intent.putExtra(AlarmReceiver.EXTRA_LEVEL, level.name)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
