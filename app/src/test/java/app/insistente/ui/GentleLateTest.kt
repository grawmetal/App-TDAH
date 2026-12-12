package app.insistente.ui

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class GentleLateTest {
    private val zone = ZoneId.of("America/Merida")
    private fun at(d: Int, h: Int) = LocalDateTime.of(2026, 12, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun futureIsNotLate() = assertEquals(Late.NONE, lateKind(at(12, 18), at(12, 10), zone))
    @Test fun noDateIsNotLate() = assertEquals(Late.NONE, lateKind(null, at(12, 10), zone))
    @Test fun earlierTodayIsTime() = assertEquals(Late.TODAY, lateKind(at(12, 8), at(12, 10), zone))
    @Test fun yesterdayIsCarried() {
        assertEquals(Late.CARRIED, lateKind(at(11, 23), at(12, 1), zone))
        assertEquals("Viene de ayer", carriedLabel(at(11, 23), at(12, 1), zone))
        assertEquals("Viene de días atrás", carriedLabel(at(9, 10), at(12, 1), zone))
    }
    @Test fun greetings() {
        assertEquals("Buenos días", greeting(at(12, 8), zone))
        assertEquals("Buenas tardes", greeting(at(12, 15), zone))
        assertEquals("Buenas noches", greeting(at(12, 21), zone))
    }
    @Test fun tomorrowKeepsTime() {
        assertEquals(at(13, 18), tomorrowSameTime(at(12, 18), at(12, 20), zone))
        assertEquals(at(13, 9), tomorrowSameTime(at(10, 9), at(12, 20), zone))
    }
}
