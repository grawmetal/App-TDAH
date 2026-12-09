package app.insistente.verify

import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/** "Ya lo hice": la tarea queda "por confirmar" y la app pregunta otra vez en unos minutos. */
fun onMarkDone(task: TaskEntity, nowMs: Long, verifyMinutes: Int): TaskEntity =
    task.copy(status = TaskStatus.TO_CONFIRM, confirmAt = nowMs + verifyMinutes * 60_000L, alertLevel = null)

/** Respuesta a "¿Seguro que lo hiciste?": sí la cierra, no la reabre. */
fun onConfirm(task: TaskEntity, yes: Boolean): TaskEntity =
    task.copy(status = if (yes) TaskStatus.DONE else TaskStatus.PENDING, confirmAt = null, alertLevel = null)

/** Una tarea muy importante solo se cierra con prueba. */
fun canClose(task: TaskEntity): Boolean = !task.important || task.proofUri != null
