package app.insistente.verify

import android.content.Context
import app.insistente.alarm.Level
import app.insistente.alert.AlertNotifier
import app.insistente.app
import app.insistente.data.TaskEntity

object VerifyActions {
    /** "Sí, lo hice". En tareas muy importantes [proofUri] debe venir lleno. Devuelve false si falta la prueba. */
    suspend fun yes(context: Context, task: TaskEntity, proofUri: String? = null): Boolean {
        val withProof = task.copy(proofUri = proofUri ?: task.proofUri)
        if (!canClose(withProof)) return false
        context.app.scheduler.cancel(task.id)
        context.app.db.taskDao().update(onConfirm(withProof, yes = true))
        VerifyNotifier.show(context, alert = false)
        return true
    }

    /** "No lo hice": la tarea vuelve a sonar enseguida. */
    suspend fun no(context: Context, task: TaskEntity) {
        val now = System.currentTimeMillis()
        val reopened = onConfirm(task, yes = false).copy(dueAt = now)
        context.app.scheduler.cancel(task.id)
        context.app.db.taskDao().update(reopened)
        context.app.scheduler.schedule(reopened, Level.NOTIFY, now)
        VerifyNotifier.show(context, alert = false)
        AlertNotifier.show(context, null, alert = false)
    }
}
