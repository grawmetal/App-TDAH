package app.insistente.day

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DayPlannerTest {
    private val zone = ZoneId.of("America/Merida")
    private fun at(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun beforeNineIsToday() = assertEquals(LocalDate.of(2026, 12, 12), planningDay(at(12, 20, 59), zone))
    @Test fun afterNineIsTomorrow() = assertEquals(LocalDate.of(2026, 12, 13), planningDay(at(12, 21), zone))
    @Test fun nextHourToday() = assertEquals(at(12, 13), nextAtHour(at(12, 9), 13, zone))
    @Test fun nextHourTomorrow() = assertEquals(at(13, 13), nextAtHour(at(12, 13), 13, zone))
    @Test fun subtitle() {
        val today = LocalDate.of(2026, 12, 12)
        assertEquals("Sábado 12 · 2 de 4 hechas", daySubtitle(today, 2, 4, today))
        assertEquals("Mañana", daySubtitle(today.plusDays(1), 0, 0, today))
    }
}
