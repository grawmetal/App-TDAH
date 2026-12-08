package app.insistente.alarm

import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/**
 * Al abrir la app se vuelven a poner las alarmas que aún no sonaron (por si Android las borró al
 * forzar el cierre). Las que ya están sonando no se tocan, para no adelantar su escalera.
 */
fun tasksToRestoreOnStart(tasks: List<TaskEntity>): List<TaskEntity> =
    tasks.filter { it.status == TaskStatus.PENDING && it.dueAt != null && it.alertLevel == null }
