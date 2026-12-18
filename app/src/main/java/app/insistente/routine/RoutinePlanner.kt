package app.insistente.routine

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** El "día" de una rutina termina a las 4:00 am: lo que marcas a la 1:00 am cuenta para el día anterior. */
const val ROUTINE_DAY_STARTS_AT_HOUR = 4L

fun routineDay(nowMs: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(nowMs).atZone(zone).minusHours(ROUTINE_DAY_STARTS_AT_HOUR).toLocalDate().toEpochDay()

/** Opciones de repetición que se ofrecen al crear una rutina (horas). 0 = una vez al día. */
val REPEAT_OPTIONS = listOf(0, 12, 8, 6, 4)

/** Se puede marcar una toma hasta esta cantidad de minutos antes de su hora. */
const val EARLY_MARK_MINUTES = 60L

/** Las horas del día en que suena, en minutos desde medianoche. Ej.: 8:00 cada 12 h → [480, 1200]. */
fun routineTimes(hour: Int, minute: Int, everyHours: Int): List<Int> {
    val start = hour * 60 + minute
    if (everyHours <= 0) return listOf(start)
    return (0 until 24 / everyHours.coerceAtMost(24)).map { (start + it * everyHours * 60) % (24 * 60) }.sorted()
}

fun routineTimes(r: RoutineEntity) = routineTimes(r.hour, r.minute, r.everyHours)

/** "08:00 y 20:00" */
fun routineTimesText(r: RoutineEntity): String {
    val t = routineTimes(r).map { "%02d:%02d".format(it / 60, it % 60) }
    return if (t.size == 1) t[0] else t.dropLast(1).joinToString(", ") + " y " + t.last()
}

/**
 * La toma que toca ahora. Una vez al día: el día de rutina (como siempre).
 * Si se repite: la última toma que ya empezó (o que empieza en menos de una hora),
 * guardada como minuto desde 1970. Así cada toma tiene sus propias marcas.
 */
fun routineSlot(r: RoutineEntity, nowMs: Long, zone: ZoneId): Long {
    if (r.everyHours <= 0) return routineDay(nowMs, zone)
    val shifted = Instant.ofEpochMilli(nowMs).atZone(zone).plusMinutes(EARLY_MARK_MINUTES)
    val today = shifted.toLocalDate()
    val times = routineTimes(r)
    val candidates = listOf(today.minusDays(1), today).flatMap { d ->
        times.map { d.atTime(LocalTime.of(it / 60, it % 60)).atZone(zone) }
    }
    val slot = candidates.filter { !it.isAfter(shifted) }.maxBy { it.toInstant() }
    return slot.toInstant().toEpochMilli() / 60_000
}

/** La próxima vez que debe sonar la rutina (la más cercana de sus horas). */
fun nextRoutineAt(nowMs: Long, r: RoutineEntity, zone: ZoneId): Long =
    routineTimes(r).minOf { app.insistente.morning.nextDailyAt(nowMs, it / 60, it % 60, zone) }

/** Después de "Voy a tomarla", a los cuántos minutos te pregunta "¿Ya la tomaste?". */
const val CONFIRM_AFTER_MINUTES = 5

/** Si no contestas "¿Ya la tomaste?", el aviso suave vuelve cada tantos minutos (sin alarma fuerte). */
const val GENTLE_REPEAT_MINUTES = 10

/** Opciones de "Ahora no puedo", en minutos. */
val SNOOZE_OPTIONS = listOf(5, 15, 30, 60)

/** ¿Ya dijiste "Voy a tomarla" en esta toma? Entonces toca preguntar si ya la tomaste. */
fun isConfirming(r: RoutineEntity, slot: Long): Boolean = r.goingSlot == slot

/** "En 5 minutos", "En 1 hora" */
fun snoozeLabel(minutes: Int): String = when {
    minutes == 60 -> "En 1 hora"
    minutes % 60 == 0 -> "En ${minutes / 60} horas"
    else -> "En $minutes minutos"
}

/**
 * "Ya la tomé" desde la lista, sin esperar la alarma: ¿qué toma se marca?
 * La toma actual si le falta algo. Si ya está completa y la rutina se repite, la siguiente.
 * Una vez al día y ya marcada hoy: nada (null).
 */
fun takeEarlySlot(r: RoutineEntity, nowMs: Long, zone: ZoneId, currentHasPending: Boolean): Long? {
    val current = routineSlot(r, nowMs, zone)
    if (currentHasPending) return current
    if (r.everyHours <= 0) return null
    return nextRoutineAt(current * 60_000, r, zone) / 60_000
}

/** Cómo nombrar una toma: "de hoy" (una vez al día) o "de las 20:00" (si se repite). */
fun slotName(r: RoutineEntity, slot: Long, zone: ZoneId): String =
    if (r.everyHours <= 0) "de hoy"
    else "de las " + Instant.ofEpochMilli(slot * 60_000).atZone(zone).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }

/** Nombre de varias rutinas juntas en un aviso: "Medicinas", "Medicinas y Antibiótico", "A, B y C". */
fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " y " + names.last()
}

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
/** Minutos que espera el aviso "al llegar a casa" después de conectarse al Wi-Fi. */
const val ARRIVE_DELAY_MINUTES = 3

fun onWifiConnected(routine: RoutineEntity, connectedToHome: Boolean, pendingCount: Int): Pair<WifiAction, RoutineEntity> {
    if (!routine.pausedUntilHome || !connectedToHome) return WifiAction.NOTHING to routine
    val unpaused = routine.copy(pausedUntilHome = false)
    return (if (pendingCount > 0) WifiAction.RING else WifiAction.NOTHING) to unpaused
}
