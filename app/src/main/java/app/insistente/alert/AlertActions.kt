package app.insistente.alert

import android.content.Context
import app.insistente.alarm.Level
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/** Lo que pasa al tocar cada botón de la alarma. */
object AlertActions {
    /** "Empezar ahora": la alarma se calla y la tarea queda "en avance". */
    suspend fun startNow(context: Context, task: TaskEntity) =
        resolve(context, task.copy(status = TaskStatus.IN_PROGRESS, alertLevel = null))

    /** "Ya lo hice": por ahora la cierra. La pregunta "¿Seguro?" llega en la siguiente fase. */
    suspend fun markDone(context: Context, task: TaskEntity) =
        resolve(context, task.copy(status = TaskStatus.DONE, alertLevel = null))

    /** "Posponer…": solo acepta una hora futura. Devuelve false si la hora ya pasó. */
    suspend fun postpone(context: Context, task: TaskEntity, newTimeMs: Long): Boolean {
        if (!isValidPostpone(newTimeMs, System.currentTimeMillis())) return false
        val updated = task.copy(dueAt = newTimeMs, status = TaskStatus.PENDING, alertLevel = null)
        context.app.db.taskDao().update(updated)
        context.app.scheduler.schedule(updated, Level.NOTIFY, newTimeMs)
        AlertNotifier.show(context, null, alert = false)
        return true
    }

    /** Borrar: también se borra su alarma, para que no suene después. */
    suspend fun delete(context: Context, task: TaskEntity) {
        context.app.scheduler.cancel(task.id)
        context.app.db.taskDao().delete(task)
        AlertNotifier.show(context, null, alert = false)
    }

    private suspend fun resolve(context: Context, updated: TaskEntity) {
        context.app.scheduler.cancel(updated.id)
        context.app.db.taskDao().update(updated)
        AlertNotifier.show(context, null, alert = false)
    }
}
