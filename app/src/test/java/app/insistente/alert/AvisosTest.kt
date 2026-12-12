package app.insistente.alert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvisosTest {
    @Test
    fun `si algo sono hace poco el siguiente llega en silencio`() {
        assertFalse(groupAlertDue(nowMs = 100_000, lastAlertMs = 80_000))
        assertTrue(groupAlertDue(nowMs = 200_000, lastAlertMs = 100_000))
        assertTrue(groupAlertDue(nowMs = 100_000, lastAlertMs = 0))
    }

    @Test
    fun `el aviso se numera`() {
        assertEquals("Aviso 3", avisoLabel(3))
    }
}
