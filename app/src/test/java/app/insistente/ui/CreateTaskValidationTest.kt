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
        org.junit.Assert.assertEquals(10, holdSecondsLeft(0f, 10_000))
        org.junit.Assert.assertEquals(5, holdSecondsLeft(0.5f, 10_000))
        org.junit.Assert.assertEquals(1, holdSecondsLeft(0.99f, 10_000))
        org.junit.Assert.assertEquals(0, holdSecondsLeft(1f, 10_000))
    }

    @Test
    fun default_hold_is_ten_seconds() {
        org.junit.Assert.assertEquals(10_000L, HOLD_TO_CONFIRM_MS)
    }
}

class SwipeToConfirmTest {
    @Test
    fun needs_almost_full_swipe() {
        org.junit.Assert.assertFalse(swipeConfirmed(0f, 300f))
        org.junit.Assert.assertFalse(swipeConfirmed(200f, 300f))
        org.junit.Assert.assertTrue(swipeConfirmed(270f, 300f))
        org.junit.Assert.assertTrue(swipeConfirmed(300f, 300f))
        org.junit.Assert.assertFalse(swipeConfirmed(10f, 0f))
    }
}
