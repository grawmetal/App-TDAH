package app.insistente.free

import app.insistente.data.Reason
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/** Si una tarea no dice cuánto tarda, se supone 1 hora. */
const val DEFAULT_TASK_MINUTES = 60

/**
 * "Estoy libre, ¿qué hago?": hasta 2 tareas que caben en el tiempo que tienes.
 * Primero las de dinero, luego las vencidas, luego las más antiguas.
 */
fun suggest(
    tasks: List<TaskEntity>,
    availableMinutes: Int,
    nowMs: Long,
    skip: Set<Long> = emptySet(),
): List<TaskEntity> =
    tasks.asSequence()
        .filter { it.status == TaskStatus.PENDING || it.status == TaskStatus.IN_PROGRESS }
        .filter { it.id !in skip }
        .filter { (it.duration?.minutes ?: DEFAULT_TASK_MINUTES) <= availableMinutes }
        .sortedWith(
            compareBy<TaskEntity>(
                { it.reason != Reason.MONEY },
                { !(it.dueAt != null && it.dueAt < nowMs) },
                { it.createdAt },
            ),
        )
        .take(2)
        .toList()
