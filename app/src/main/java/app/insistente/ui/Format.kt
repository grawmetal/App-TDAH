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
