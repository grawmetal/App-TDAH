package app.insistente.morning

import app.insistente.data.Reason
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import java.time.Instant
import java.time.ZoneId

private const val DAY_MS = 24 * 60 * 60_000L

/**
 * ¿Toca recordarte esta tarea sin fecha? Sí, si lleva [everyDays] días sin que la app te la muestre.
 */
fun shouldNudge(task: TaskEntity, nowMs: Long, everyDays: Int): Boolean {
    if (task.dueAt != null) return false
    if (task.status != TaskStatus.PENDING && task.status != TaskStatus.IN_PROGRESS) return false
    val since = task.lastNudgedAt ?: task.createdAt
    return nowMs - since >= everyDays * DAY_MS
}

/** Lo que muestra la pantalla de la mañana. */
data class MorningList(
    val due: List<TaskEntity>,
    val followUps: List<TaskEntity>,
    val undated: List<TaskEntity>,
) {
    val isEmpty: Boolean get() = due.isEmpty() && followUps.isEmpty() && undated.isEmpty()
}

fun buildMorning(tasks: List<TaskEntity>, nowMs: Long, zone: ZoneId, everyDays: Int): MorningList {
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    fun isToday(ms: Long?) = ms != null && Instant.ofEpochMilli(ms).atZone(zone).toLocalDate() == today
    fun upToToday(ms: Long?) = ms != null && !Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().isAfter(today)

    val due = tasks.filter { it.status != TaskStatus.DONE && it.status != TaskStatus.WAITING && isToday(it.dueAt) }
        .sortedBy { it.dueAt }
    val followUps = tasks.filter { it.status == TaskStatus.WAITING && upToToday(it.followUpAt) }
        .sortedBy { it.followUpAt }
    val undated = tasks.filter { shouldNudge(it, nowMs, everyDays) }
        .sortedWith(compareBy<TaskEntity>({ it.reason != Reason.MONEY }, { it.lastNudgedAt ?: it.createdAt }))
        .take(2)
    return MorningList(due, followUps, undated)
}

/** La próxima vez que toca [hour]:[minute]: hoy si aún no llega, si no mañana. */
fun nextDailyAt(nowMs: Long, hour: Int, minute: Int, zone: ZoneId): Long {
    val now = Instant.ofEpochMilli(nowMs).atZone(zone)
    var next = now.toLocalDate().atTime(hour, minute).atZone(zone)
    if (!next.isAfter(now)) next = now.toLocalDate().plusDays(1).atTime(hour, minute).atZone(zone)
    return next.toInstant().toEpochMilli()
}

/** El motivo, dicho en corto, para recordarte por qué importa una tarea. */
fun reasonHint(reason: Reason?): String? = when (reason) {
    Reason.MONEY -> "Te falta esto para cobrar."
    Reason.CLIENT -> "Un cliente está esperando esto."
    Reason.BAND -> "Es para la banda."
    Reason.BELONGINGS -> "Es para cuidar tus cosas."
    Reason.OTHER, null -> null
}
