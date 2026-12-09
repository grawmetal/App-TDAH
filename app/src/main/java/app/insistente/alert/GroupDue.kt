package app.insistente.alert

import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/**
 * Las tareas que deben sonar ahora: ya llegó su hora y siguen pendientes.
 * Se muestran todas juntas en una sola pantalla, ordenadas por hora.
 */
fun groupDue(tasks: List<TaskEntity>, nowMs: Long): List<TaskEntity> =
    tasks.filter { it.status == TaskStatus.PENDING && it.dueAt != null && it.dueAt <= nowMs }
        .sortedWith(compareBy({ it.dueAt }, { it.id }))
