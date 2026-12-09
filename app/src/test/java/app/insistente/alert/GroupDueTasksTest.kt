package app.insistente.alert

import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupDueTasksTest {
    private val now = 10_000_000L

    private fun task(id: Long, due: Long?, status: TaskStatus = TaskStatus.PENDING) =
        TaskEntity(id = id, title = "t$id", dueAt = due, status = status, createdAt = 1)

    @Test
    fun same_time_tasks_come_back_as_one_list() {
        val tasks = listOf(task(1, now - 5), task(2, now - 5), task(3, now - 5))
        assertEquals(listOf(1L, 2L, 3L), groupDue(tasks, now).map { it.id })
    }

    @Test
    fun done_task_is_left_out() {
        val tasks = listOf(task(1, now - 5), task(2, now - 5, TaskStatus.DONE), task(3, now - 5))
        assertEquals(listOf(1L, 3L), groupDue(tasks, now).map { it.id })
    }

    @Test
    fun future_and_undated_are_left_out_and_order_is_by_due() {
        val tasks = listOf(task(1, now - 1), task(2, now + 60_000), task(3, null), task(4, now - 100))
        assertEquals(listOf(4L, 1L), groupDue(tasks, now).map { it.id })
    }

    @Test
    fun only_pending_tasks_ring() {
        val tasks = listOf(
            task(1, now - 5, TaskStatus.IN_PROGRESS),
            task(2, now - 5, TaskStatus.WAITING),
            task(3, now - 5, TaskStatus.TO_CONFIRM),
            task(4, now - 5),
        )
        assertEquals(listOf(4L), groupDue(tasks, now).map { it.id })
    }
}
