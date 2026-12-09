package app.insistente.alert

import app.insistente.alarm.Level
import app.insistente.data.TaskEntity

/** El aviso compartido suena al nivel más fuerte de todas las tareas: nunca baja por una tarea nueva. */
fun effectiveLevel(firing: Level?, due: List<TaskEntity>): Level =
    (listOfNotNull(firing) + due.mapNotNull { it.alertLevel }).maxOrNull() ?: Level.NOTIFY
