package app.insistente.progress

import app.insistente.data.ProgressEntry
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/** "Avancé": guarda qué hiciste y cuál es el siguiente paso. La tarea queda "en avance". */
fun onAdvance(task: TaskEntity, note: String, nextStep: String, nowMs: Long): Pair<TaskEntity, ProgressEntry> =
    task.copy(status = TaskStatus.IN_PROGRESS, nextStep = nextStep.trim().ifEmpty { null }) to
        ProgressEntry(taskId = task.id, at = nowMs, note = note.trim())
