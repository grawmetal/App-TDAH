package app.insistente.day

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A esta hora, lo que falte de "Tu día" pasa a Mis tareas. */
const val DAY_CLOSE_HOUR = 21

/** Horas del día en que te recuerda con calma lo que falta. */
val DAY_NUDGE_HOURS = listOf(13, 18)

/**
 * Qué día es "hoy" para "Tu día". Después de las 9 de la noche el día ya se cerró,
 * así que lo que anotes cuenta para mañana.
 */
fun planningDay(now: Long, zone: ZoneId): LocalDate {
    val dt = Instant.ofEpochMilli(now).atZone(zone)
    return if (dt.hour >= DAY_CLOSE_HOUR) dt.toLocalDate().plusDays(1) else dt.toLocalDate()
}

/** La siguiente vez que toca [hour] en punto (hoy si aún no pasa, si no mañana). */
fun nextAtHour(now: Long, hour: Int, zone: ZoneId): Long {
    val dt = Instant.ofEpochMilli(now).atZone(zone)
    var at = dt.toLocalDate().atTime(hour, 0).atZone(zone)
    if (!at.isAfter(dt)) at = dt.toLocalDate().plusDays(1).atTime(hour, 0).atZone(zone)
    return at.toInstant().toEpochMilli()
}

/** "Viernes 12 · 2 de 4 hechas" */
fun daySubtitle(day: LocalDate, done: Int, total: Int, today: LocalDate): String {
    val name = when (day) {
        today -> day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.forLanguageTag("es"))
            .replaceFirstChar { it.uppercase() } + " ${day.dayOfMonth}"
        today.plusDays(1) -> "Mañana"
        else -> day.toString()
    }
    return when (total) {
        0 -> name
        else -> "$name · $done de $total hechas"
    }
}
