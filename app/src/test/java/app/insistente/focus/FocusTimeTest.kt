package app.insistente.focus

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTimeTest {
    private val min = 60_000L
    private val s = FocusSession(1, "x", startAt = 0, minutes = 25)

    @Test fun countsDown() {
        assertEquals(19 * min, focusRemainingMs(s, 6 * min))
        assertEquals("19:00", focusClock(19 * min))
    }
    @Test fun pauseFreezes() {
        val paused = s.copy(pausedAt = 6 * min)
        assertEquals(19 * min, focusRemainingMs(paused, 30 * min))
        val resumed = s.copy(pausedMs = 10 * min)
        assertEquals(19 * min, focusRemainingMs(resumed, 16 * min))
    }
    @Test fun overtimeCountsUp() {
        assertEquals("+3:20", focusClock(focusRemainingMs(s, 28 * min + 20_000)))
        assertEquals(0f, focusFraction(s, 30 * min))
    }
    @Test fun defaults() {
        assertEquals(25, defaultFocusMinutes(null))
        assertEquals(15, defaultFocusMinutes(15))
        assertEquals(45, defaultFocusMinutes(240))
    }
}
