package app.insistente.alert

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SonidosTest {
    @Test fun stages() {
        assertEquals(0, escalon(1))
        assertEquals(1, escalon(2))
        assertEquals(2, escalon(3))
        assertEquals(2, escalon(9))
    }
    @Test fun rotatesWeekly() {
        val a = LocalDate.of(2026, 12, 7)
        assertNotEquals(semana(true, a), semana(true, a.plusWeeks(1)))
        assertEquals(semana(true, a), semana(true, a.plusDays(6)))
        assertEquals(0, semana(false, a.plusWeeks(1)))
    }
}
