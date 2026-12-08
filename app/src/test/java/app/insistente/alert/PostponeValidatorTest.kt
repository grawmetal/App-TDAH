package app.insistente.alert

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostponeValidatorTest {
    private val now = 1_000_000_000L

    @Test
    fun past_time_is_rejected() {
        assertFalse(isValidPostpone(now - 1, now))
        assertFalse(isValidPostpone(now, now))
    }

    @Test
    fun future_time_is_accepted() {
        assertTrue(isValidPostpone(now + 60_000, now))
    }
}
