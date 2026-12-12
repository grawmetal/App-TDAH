package app.insistente.alarm

import app.insistente.data.Intensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EscalationPlannerTest {
    private val min = 60_000L

    @Test
    fun strong_ladder_matches_spec() {
        val ladder = EscalationPlanner.ladder(Intensity.STRONG)
        assertEquals(
            listOf(
                EscalationStep(Level.NOTIFY, 0),
                EscalationStep(Level.LOUD, 2 * min),
                EscalationStep(Level.FULLSCREEN, 3 * min),
                EscalationStep(Level.REPEAT, 3 * min),
            ),
            ladder,
        )
    }

    @Test
    fun next_after_repeat_is_repeat() {
        assertEquals(EscalationStep(Level.REPEAT, 3 * min), EscalationPlanner.next(Intensity.STRONG, Level.REPEAT))
    }

    @Test
    fun next_from_nothing_is_notify_now() {
        assertEquals(EscalationStep(Level.NOTIFY, 0), EscalationPlanner.next(Intensity.STRONG, null))
    }

    @Test
    fun next_walks_the_ladder() {
        assertEquals(Level.LOUD, EscalationPlanner.next(Intensity.STRONG, Level.NOTIFY)?.level)
        assertEquals(Level.FULLSCREEN, EscalationPlanner.next(Intensity.STRONG, Level.LOUD)?.level)
        assertEquals(Level.REPEAT, EscalationPlanner.next(Intensity.STRONG, Level.FULLSCREEN)?.level)
    }

    @Test
    fun soft_is_slower_than_strong() {
        fun untilFullscreen(i: Intensity): Long =
            EscalationPlanner.ladder(i).takeWhile { it.level != Level.FULLSCREEN }.sumOf { it.delayMs } +
                EscalationPlanner.ladder(i).first { it.level == Level.FULLSCREEN }.delayMs
        assertEquals(5 * min, untilFullscreen(Intensity.STRONG))
        assertTrue(untilFullscreen(Intensity.SOFT) > untilFullscreen(Intensity.MEDIUM))
        assertTrue(untilFullscreen(Intensity.MEDIUM) > untilFullscreen(Intensity.STRONG))
    }

    @Test
    fun despues_de_6_avisos_insiste_cada_10_minutos() {
        assertEquals(3 * min, EscalationPlanner.calmDelay(5, 3 * min))
        assertEquals(10 * min, EscalationPlanner.calmDelay(6, 3 * min))
        assertEquals(12 * min, EscalationPlanner.calmDelay(9, 12 * min))
    }
}
