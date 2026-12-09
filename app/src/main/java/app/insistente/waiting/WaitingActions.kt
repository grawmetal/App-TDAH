package app.insistente.waiting

import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

/** "Esperando a…": la tarea depende de otra persona; ese día la app te pregunta si ya respondió. */
fun onWait(task: TaskEntity, who: String, followUpAt: Long): TaskEntity =
    task.copy(status = TaskStatus.WAITING, waitingFor = who.trim(), followUpAt = followUpAt, alertLevel = null)

/** "¿Ya te respondió?": sí → vuelve a pendientes; no → sigue esperando hasta [newFollowUpAt]. */
fun onFollowUpAnswer(task: TaskEntity, replied: Boolean, newFollowUpAt: Long?): TaskEntity =
    if (replied) task.copy(status = TaskStatus.PENDING, waitingFor = null, followUpAt = null)
    else task.copy(status = TaskStatus.WAITING, followUpAt = newFollowUpAt ?: task.followUpAt)

/** Mensaje listo para WhatsApp. No se envía solo: tú decides. */
fun whatsAppMessage(who: String, title: String): String =
    "Hola $who, ¿cómo vas con $title? Quedo pendiente."
