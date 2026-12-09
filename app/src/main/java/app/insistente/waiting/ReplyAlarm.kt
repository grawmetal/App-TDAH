package app.insistente.waiting

import app.insistente.data.TaskEntity

/** Cuando ya te respondieron, la tarea vuelve a tener alarma si tenía fecha. */
fun alarmAfterReply(task: TaskEntity): Long? = task.dueAt
