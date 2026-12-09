package app.insistente.morning

import app.insistente.data.Reason
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class MorningPlannerTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val now = LocalDateTime.of(2026, 12, 9, 8, 0).atZone(zone).toInstant().toEpochMilli()
    private val day = 24 * 60 * 60_000L

    private fun t(id: Long, createdAt: Long, dueAt: Long? = null, status: TaskStatus = TaskStatus.PENDING) =
        TaskEntity(id = id, title = "t$id", createdAt = createdAt, dueAt = dueAt, status = status)

    @Test
    fun undated_nudged_after_two_days() {
        assertTrue(shouldNudge(t(1, now - 3 * day), now, 2))
        assertFalse(shouldNudge(t(1, now - 1 * day), now, 2))
    }

    @Test
    fun last_nudge_resets_the_count() {
        assertFalse(shouldNudge(t(1, now - 10 * day).copy(lastNudgedAt = now - day), now, 2))
    }

    @Test
    fun dated_task_never_nudged() {
        assertFalse(shouldNudge(t(1, now - 10 * day, dueAt = now + day), now, 2))
    }

    @Test
    fun done_or_waiting_never_nudged() {
        assertFalse(shouldNudge(t(1, now - 10 * day, status = TaskStatus.DONE), now, 2))
        assertFalse(shouldNudge(t(1, now - 10 * day, status = TaskStatus.WAITING), now, 2))
    }

    @Test
    fun morning_caps_undated_at_two() {
        val tasks = (1L..5L).map { t(it, now - 5 * day) }
        assertEquals(2, buildMorning(tasks, now, zone, 2).undated.size)
    }

    @Test
    fun money_undated_comes_first() {
        val tasks = listOf(t(1, now - 9 * day), t(2, now - 3 * day).copy(reason = Reason.MONEY), t(3, now - 8 * day))
        assertEquals(listOf(2L, 1L), buildMorning(tasks, now, zone, 2).undated.map { it.id })
    }

    @Test
    fun followups_due_today_included() {
        val waiting = t(1, now - day, status = TaskStatus.WAITING).copy(followUpAt = now + 3 * 60 * 60_000L)
        val later = t(2, now - day, status = TaskStatus.WAITING).copy(followUpAt = now + 2 * day)
        val m = buildMorning(listOf(waiting, later), now, zone, 2)
        assertEquals(listOf(1L), m.followUps.map { it.id })
    }

    @Test
    fun due_today_included_but_not_tomorrow_or_done() {
        val today = t(1, 1, dueAt = now + 5 * 60 * 60_000L)
        val tomorrow = t(2, 1, dueAt = now + day)
        val done = t(3, 1, dueAt = now + 60_000, status = TaskStatus.DONE)
        assertEquals(listOf(1L), buildMorning(listOf(today, tomorrow, done), now, zone, 2).due.map { it.id })
    }
}

class NextDailyTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private fun at(h: Int, m: Int, d: Int = 9) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun later_today_if_time_not_reached() {
        assertEquals(at(8, 0), nextDailyAt(at(7, 30), 8, 0, zone))
    }

    @Test
    fun tomorrow_if_time_already_passed() {
        assertEquals(at(8, 0, 10), nextDailyAt(at(8, 0), 8, 0, zone))
        assertEquals(at(8, 0, 10), nextDailyAt(at(23, 0), 8, 0, zone))
    }
}
