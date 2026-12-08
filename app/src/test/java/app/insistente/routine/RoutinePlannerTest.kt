package app.insistente.routine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class RoutinePlannerTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private fun at(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()
    private val dayD = LocalDate.of(2026, 12, 9).toEpochDay()

    private val items = listOf(
        RoutineItem(id = 1, routineId = 9, name = "Pastilla A"),
        RoutineItem(id = 2, routineId = 9, name = "Pastilla B"),
        RoutineItem(id = 3, routineId = 9, name = "Vitamina"),
    )

    @Test
    fun routine_day_before_4am_is_previous_day() {
        assertEquals(dayD - 1, routineDay(at(9, 1), zone))
        assertEquals(dayD - 1, routineDay(at(9, 3, 59), zone))
        assertEquals(dayD, routineDay(at(9, 4), zone))
        assertEquals(dayD, routineDay(at(9, 5), zone))
    }

    @Test
    fun pending_excludes_marked_today() {
        val logs = listOf(RoutineLog(itemId = 2, routineDay = dayD, outcome = Outcome.TAKEN, at = at(9, 8)))
        assertEquals(listOf(1L, 3L), pendingItems(items, logs, dayD).map { it.id })
    }

    @Test
    fun yesterdays_marks_dont_count_today() {
        val logs = listOf(RoutineLog(itemId = 2, routineDay = dayD - 1, outcome = Outcome.TAKEN, at = at(8, 8)))
        assertEquals(3, pendingItems(items, logs, dayD).size)
    }

    @Test
    fun skipped_counts_as_handled() {
        val two = items.take(2)
        val logs = listOf(
            RoutineLog(itemId = 1, routineDay = dayD, outcome = Outcome.TAKEN, at = 1),
            RoutineLog(itemId = 2, routineDay = dayD, outcome = Outcome.SKIPPED, at = 2),
        )
        assertTrue(isComplete(two, logs, dayD))
    }

    @Test
    fun incomplete_when_any_pending() {
        val logs = listOf(RoutineLog(itemId = 1, routineDay = dayD, outcome = Outcome.TAKEN, at = 1))
        assertFalse(isComplete(items, logs, dayD))
    }

    @Test
    fun double_mark_is_rejected_with_time() {
        val first = RoutineLog(itemId = 1, routineDay = dayD, outcome = Outcome.TAKEN, at = at(9, 8, 15))
        val r = mark(items[0], Outcome.TAKEN, listOf(first), dayD, at(9, 9))
        assertEquals(MarkResult.AlreadyMarked(at(9, 8, 15), Outcome.TAKEN), r)
    }

    @Test
    fun first_mark_is_saved() {
        val r = mark(items[0], Outcome.SKIPPED, emptyList(), dayD, at(9, 9))
        assertTrue(r is MarkResult.Marked)
        val log = (r as MarkResult.Marked).log
        assertEquals(1L, log.itemId)
        assertEquals(dayD, log.routineDay)
        assertEquals(Outcome.SKIPPED, log.outcome)
        assertEquals(at(9, 9), log.at)
    }

    @Test
    fun wifi_rings_only_when_paused_home_and_pending() {
        val paused = RoutineEntity(id = 9, name = "Noche", hour = 21, minute = 0, canPauseNotHome = true, pausedUntilHome = true)

        val (a1, r1) = onWifiConnected(paused, connectedToHome = true, pendingCount = 2)
        assertEquals(WifiAction.RING, a1)
        assertFalse(r1.pausedUntilHome)

        val (a2, r2) = onWifiConnected(paused.copy(pausedUntilHome = false), connectedToHome = true, pendingCount = 2)
        assertEquals(WifiAction.NOTHING, a2)
        assertFalse(r2.pausedUntilHome)

        val (a3, r3) = onWifiConnected(paused, connectedToHome = true, pendingCount = 0)
        assertEquals(WifiAction.NOTHING, a3)
        assertFalse(r3.pausedUntilHome)

        val (a4, r4) = onWifiConnected(paused, connectedToHome = false, pendingCount = 2)
        assertEquals(WifiAction.NOTHING, a4)
        assertTrue(r4.pausedUntilHome)
    }
}
