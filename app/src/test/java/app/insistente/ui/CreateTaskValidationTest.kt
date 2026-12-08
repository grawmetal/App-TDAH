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
