package app.insistente.free

import app.insistente.data.Duration
import app.insistente.data.Reason
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionsTest {
    private val now = 100_000_000L

    private fun t(
        id: Long,
        reason: Reason? = null,
        duration: Duration? = Duration.MIN_15,
        dueAt: Long? = null,
        createdAt: Long = 1_000,
        status: TaskStatus = TaskStatus.PENDING,
    ) = TaskEntity(id = id, title = "t$id", reason = reason, duration = duration, dueAt = dueAt, createdAt = createdAt, status = status)

    @Test
    fun money_first() {
        val r = suggest(listOf(t(1, Reason.OTHER), t(2, Reason.MONEY)), 30, now)
        assertEquals(2L, r.first().id)
    }

    @Test
    fun overdue_before_old() {
        val old = t(1, createdAt = 10)
        val overdue = t(2, dueAt = now - 1, createdAt = 5_000)
        assertEquals(listOf(2L, 1L), suggest(listOf(old, overdue), 30, now).map { it.id })
    }

    @Test
    fun older_first_among_the_rest() {
        assertEquals(listOf(2L, 1L), suggest(listOf(t(1, createdAt = 50), t(2, createdAt = 10)), 30, now).map { it.id })
    }

    @Test
    fun respects_time() {
        val r = suggest(listOf(t(1, duration = Duration.AFTERNOON), t(2, duration = null)), 30, now)
        assertTrue(r.isEmpty())
        assertEquals(listOf(2L), suggest(listOf(t(2, duration = null)), 120, now).map { it.id })
    }

    @Test
    fun max_two() {
        assertEquals(2, suggest((1L..5L).map { t(it) }, 240, now).size)
    }

    @Test
    fun skip_excludes() {
        assertEquals(listOf(2L), suggest(listOf(t(1), t(2)), 30, now, skip = setOf(1L)).map { it.id })
    }

    @Test
    fun excluded_statuses() {
        val r = suggest(
            listOf(t(1, status = TaskStatus.DONE), t(2, status = TaskStatus.WAITING), t(3, status = TaskStatus.TO_CONFIRM), t(4, status = TaskStatus.IN_PROGRESS)),
            30, now,
        )
        assertEquals(listOf(4L), r.map { it.id })
    }

    @Test
    fun empty_when_none_fit() {
        assertTrue(suggest(listOf(t(1, duration = Duration.HOUR_1)), 30, now).isEmpty())
        assertTrue(suggest(emptyList(), 30, now).isEmpty())
    }
}
