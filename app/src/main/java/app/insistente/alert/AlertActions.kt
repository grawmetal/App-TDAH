package app.insistente.alert

import android.content.Context
import app.insistente.alarm.Level
import app.insistente.app
import app.insistente.widget.NextWidget
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import app.insistente.verify.VerifyNotifier
import app.insistente.verify.onMarkDone
import kotlinx.coroutines.flow.first

/** Lo que pasa al tocar cada botón de la alarma. */
object AlertActions {
    /** "Empezar ahora": la alarma se calla y la tarea queda "en avance". */
    suspend fun startNow(context: Context, task: TaskEntity) =
        resolve(context, task.copy(status = TaskStatus.IN_PROGRESS, alertLevel = null))

    /** "Ya lo hice": queda "por confirmar" y en unos minutos pregunta "¿Seguro que lo hiciste?". */
    suspend fun markDone(context: Context, task: TaskEntity) {
        val minutes = context.app.settingsStore.settings.first().verifyMinutes
        val updated = onMarkDone(task, System.currentTimeMillis(), minutes)
        resolve(context, updated)
        context.app.scheduler.scheduleVerify(updated.id, updated.confirmAt!!)
    }

    /** "Es muy grande": guarda el primer paso y empieza con él (la alarma se calla). */
    suspend fun startWithFirstStep(context: Context, task: TaskEntity, step: String) =
        resolve(context, task.copy(nextStep = step.trim(), status = TaskStatus.IN_PROGRESS, alertLevel = null))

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
        VerifyNotifier.show(context, alert = false)
    }

    private suspend fun resolve(context: Context, updated: TaskEntity) {
        context.app.scheduler.cancel(updated.id)
        context.app.db.taskDao().update(updated)
        AlertNotifier.show(context, null, alert = false)
        NextWidget.refresh(context)
    }
}
