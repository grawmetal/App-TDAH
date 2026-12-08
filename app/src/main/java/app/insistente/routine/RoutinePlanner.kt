package app.insistente.routine

import java.time.Instant
import java.time.ZoneId

/** El "día" de una rutina termina a las 4:00 am: lo que marcas a la 1:00 am cuenta para el día anterior. */
const val ROUTINE_DAY_STARTS_AT_HOUR = 4L

fun routineDay(nowMs: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(nowMs).atZone(zone).minusHours(ROUTINE_DAY_STARTS_AT_HOUR).toLocalDate().toEpochDay()

fun pendingItems(items: List<RoutineItem>, logs: List<RoutineLog>, day: Long): List<RoutineItem> {
    val handled = logs.filter { it.routineDay == day }.map { it.itemId }.toSet()
    return items.filter { it.id !in handled }
}

fun isComplete(items: List<RoutineItem>, logs: List<RoutineLog>, day: Long): Boolean =
    pendingItems(items, logs, day).isEmpty()

sealed interface MarkResult {
    data class Marked(val log: RoutineLog) : MarkResult
    data class AlreadyMarked(val at: Long, val outcome: Outcome) : MarkResult
}

/** Marca un elemento. Si ya lo marcaste hoy, no se duplica: devuelve la hora de la primera marca. */
fun mark(item: RoutineItem, outcome: Outcome, logs: List<RoutineLog>, day: Long, nowMs: Long): MarkResult {
    val existing = logs.firstOrNull { it.itemId == item.id && it.routineDay == day }
    return if (existing != null) MarkResult.AlreadyMarked(existing.at, existing.outcome)
    else MarkResult.Marked(RoutineLog(itemId = item.id, routineDay = day, outcome = outcome, at = nowMs))
}

enum class WifiAction { RING, NOTHING }

/**
 * Te conectaste a un Wi-Fi. Si la rutina estaba pausada por "No estoy en casa" y es el de casa,
 * se quita la pausa y vuelve a sonar si falta algo.
 */
fun onWifiConnected(routine: RoutineEntity, connectedToHome: Boolean, pendingCount: Int): Pair<WifiAction, RoutineEntity> {
    if (!routine.pausedUntilHome || !connectedToHome) return WifiAction.NOTHING to routine
    val unpaused = routine.copy(pausedUntilHome = false)
    return (if (pendingCount > 0) WifiAction.RING else WifiAction.NOTHING) to unpaused
}
