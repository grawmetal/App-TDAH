package app.insistente.verify

import app.insistente.alarm.Level
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerificationPolicyTest {
    private val t = TaskEntity(id = 1, title = "Pagar luz", dueAt = 500, createdAt = 1, alertLevel = Level.LOUD)

    @Test
    fun mark_done_goes_to_confirm() {
        val r = onMarkDone(t, 1000, 10)
        assertEquals(TaskStatus.TO_CONFIRM, r.status)
        assertEquals(1000L + 600_000, r.confirmAt)
        assertNull(r.alertLevel)
    }

    @Test
    fun confirm_yes_closes() {
        val r = onConfirm(onMarkDone(t, 1000, 10), yes = true)
        assertEquals(TaskStatus.DONE, r.status)
        assertNull(r.confirmAt)
    }

    @Test
    fun confirm_no_reopens() {
        val r = onConfirm(onMarkDone(t, 1000, 10), yes = false)
        assertEquals(TaskStatus.PENDING, r.status)
        assertNull(r.confirmAt)
    }

    @Test
    fun important_needs_proof() {
        assertFalse(canClose(t.copy(important = true, proofUri = null)))
        assertTrue(canClose(t.copy(important = true, proofUri = "x")))
        assertTrue(canClose(t.copy(important = false, proofUri = null)))
    }
}
