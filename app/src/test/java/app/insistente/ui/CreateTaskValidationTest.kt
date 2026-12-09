package app.insistente.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateTaskValidationTest {
    @Test
    fun empty_or_blank_title_is_invalid() {
        assertFalse(validateNewTask(""))
        assertFalse(validateNewTask("   "))
    }

    @Test
    fun real_title_is_valid() {
        assertTrue(validateNewTask("Pagar luz"))
    }
}

class HoldToConfirmTest {
    @Test
    fun counts_down_whole_seconds() {
        org.junit.Assert.assertEquals(15, holdSecondsLeft(0f, 15_000))
        org.junit.Assert.assertEquals(8, holdSecondsLeft(0.5f, 15_000))
        org.junit.Assert.assertEquals(1, holdSecondsLeft(0.99f, 15_000))
        org.junit.Assert.assertEquals(0, holdSecondsLeft(1f, 15_000))
    }

    @Test
    fun default_hold_is_fifteen_seconds() {
        org.junit.Assert.assertEquals(15_000L, HOLD_TO_CONFIRM_MS)
    }
}
