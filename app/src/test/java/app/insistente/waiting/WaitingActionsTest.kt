package app.insistente.waiting

import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import app.insistente.progress.onAdvance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaitingActionsTest {
    private val t = TaskEntity(id = 7, title = "Cobrar a Andy", createdAt = 1)

    @Test
    fun advance_sets_in_progress_and_next_step() {
        val (task, entry) = onAdvance(t, "Armé 2 baterías", "Soldar la tercera", 5_000)
        assertEquals(TaskStatus.IN_PROGRESS, task.status)
        assertEquals("Soldar la tercera", task.nextStep)
        assertEquals(7L, entry.taskId)
        assertEquals(5_000L, entry.at)
        assertEquals("Armé 2 baterías", entry.note)
    }

    @Test
    fun wait_sets_status_and_date() {
        val r = onWait(t, "Andy", 9_000)
        assertEquals(TaskStatus.WAITING, r.status)
        assertEquals("Andy", r.waitingFor)
        assertEquals(9_000L, r.followUpAt)
    }

    @Test
    fun followup_yes_returns_to_pending() {
        val r = onFollowUpAnswer(onWait(t, "Andy", 9_000), replied = true, newFollowUpAt = null)
        assertEquals(TaskStatus.PENDING, r.status)
        assertNull(r.followUpAt)
        assertNull(r.waitingFor)
    }

    @Test
    fun followup_no_stays_waiting_with_new_date() {
        val r = onFollowUpAnswer(onWait(t, "Andy", 9_000), replied = false, newFollowUpAt = 20_000)
        assertEquals(TaskStatus.WAITING, r.status)
        assertEquals(20_000L, r.followUpAt)
        assertEquals("Andy", r.waitingFor)
    }

    @Test
    fun whatsapp_message_includes_name_and_title() {
        val m = whatsAppMessage("Andy", "las baterías")
        assertTrue(m.contains("Andy"))
        assertTrue(m.contains("las baterías"))
    }
}
