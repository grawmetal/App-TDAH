package app.insistente.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.insistente.alarm.Level
import app.insistente.alert.AlertActions
import app.insistente.app
import app.insistente.data.Duration
import app.insistente.data.Reason
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import app.insistente.alert.AlertNotifier
import app.insistente.progress.onAdvance
import app.insistente.waiting.onWait
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    private val ctx = application
    private val dao = application.app.db.taskDao()

    /** Tareas que no están hechas, las que tienen hora primero. */
    val tasks: StateFlow<List<TaskEntity>> = dao.observeAll()
        .map { list ->
            list.filter { it.status != TaskStatus.DONE }
                .sortedWith(compareBy<TaskEntity>({ it.dueAt == null }, { it.dueAt }).thenByDescending { it.createdAt })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(
        title: String,
        dueAt: Long? = null,
        reason: Reason? = null,
        duration: Duration? = null,
        important: Boolean = false,
    ) {
        if (!validateNewTask(title)) return
        viewModelScope.launch {
            val task = TaskEntity(
                title = title.trim(),
                dueAt = dueAt,
                reason = reason,
                duration = duration,
                important = important,
                createdAt = System.currentTimeMillis(),
            )
            val id = dao.insert(task)
            // Si la hora ya pasó, el programador la hace sonar enseguida.
            if (dueAt != null) ctx.app.scheduler.schedule(id, Level.NOTIFY, dueAt)
        }
    }

    fun delete(task: TaskEntity) {
        viewModelScope.launch { AlertActions.delete(ctx, task) }
    }

    fun startNow(task: TaskEntity) {
        viewModelScope.launch { AlertActions.startNow(ctx, task) }
    }

    /** "Avancé": guarda el avance y el siguiente paso. La alarma de esa tarea se calla. */
    fun advance(task: TaskEntity, note: String, nextStep: String) {
        viewModelScope.launch {
            val (updated, entry) = onAdvance(task, note, nextStep, System.currentTimeMillis())
            ctx.app.scheduler.cancel(task.id)
            dao.update(updated.copy(alertLevel = null))
            if (entry.note.isNotEmpty()) dao.addProgress(entry)
            AlertNotifier.show(ctx, null, alert = false)
        }
    }

    /** "Esperando a…": la alarma se calla y ese día te pregunta si ya respondió. */
    fun wait(task: TaskEntity, who: String, followUpAt: Long) {
        viewModelScope.launch {
            val updated = onWait(task, who, followUpAt)
            ctx.app.scheduler.cancel(task.id)
            dao.update(updated)
            ctx.app.scheduler.scheduleFollowUp(task.id, followUpAt)
            AlertNotifier.show(ctx, null, alert = false)
        }
    }

    fun markDone(task: TaskEntity) {
        viewModelScope.launch { AlertActions.markDone(ctx, task) }
    }
}
