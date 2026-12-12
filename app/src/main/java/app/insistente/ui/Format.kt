package app.insistente.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es")
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", spanish)
private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", spanish)

/** "hoy 15:30", "mañana 09:00" o "mar 9 dic 15:30". */
fun formatWhen(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val dt = Instant.ofEpochMilli(ms).atZone(zone)
    val today = LocalDate.now(zone)
    val day = when (dt.toLocalDate()) {
        today -> "hoy"
        today.plusDays(1) -> "mañana"
        today.minusDays(1) -> "ayer"
        else -> dt.format(dayFmt)
    }
    return "$day ${dt.format(timeFmt)}"
}

/** Cómo se ve una tarea cuya hora ya pasó, sin culpa. */
enum class Late { NONE, TODAY, CARRIED }

/** Hora ya pasada hoy = "Ya es hora". De un día anterior = "Viene de ayer" (se pasó a hoy, con calma). */
fun lateKind(dueAt: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): Late {
    if (dueAt == null || dueAt >= now) return Late.NONE
    val dueDay = Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return if (dueDay.isBefore(today)) Late.CARRIED else Late.TODAY
}

/** Etiqueta amable para una tarea de días pasados. */
fun carriedLabel(dueAt: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val dueDay = Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return if (dueDay == today.minusDays(1)) "Viene de ayer" else "Viene de días atrás"
}

/** "Buenos días", "Buenas tardes" o "Buenas noches" según la hora. */
fun greeting(now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val h = Instant.ofEpochMilli(now).atZone(zone).hour
    return when { h < 12 -> "Buenos días"; h < 19 -> "Buenas tardes"; else -> "Buenas noches" }
}

/** "Hoy no, pásala a mañana": mañana a la misma hora que tenía. */
fun tomorrowSameTime(dueAt: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val today = Instant.ofEpochMilli(now).atZone(zone)
    val time = Instant.ofEpochMilli(dueAt ?: now).atZone(zone).toLocalTime()
    return today.toLocalDate().plusDays(1).atTime(time).atZone(zone).toInstant().toEpochMilli()
}
