package app.insistente

import app.insistente.alarm.Level
import app.insistente.alarm.tasksToRestoreOnStart
import app.insistente.alert.effectiveLevel
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import app.insistente.routine.RoutineItem
import app.insistente.routine.diffItems
import app.insistente.waiting.alarmAfterReply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewFixesTest {
    private fun t(id: Long, status: TaskStatus = TaskStatus.PENDING, due: Long? = 1_000, level: Level? = null) =
        TaskEntity(id = id, title = "t$id", createdAt = 1, status = status, dueAt = due, alertLevel = level)

    @Test
    fun reply_received_restores_the_alarm() {
        assertEquals(5_000L, alarmAfterReply(t(1, due = 5_000)))
        assertNull(alarmAfterReply(t(1, due = null)))
    }

    @Test
    fun app_start_restores_only_tasks_not_ringing_yet() {
        val tasks = listOf(t(1), t(2, level = Level.LOUD), t(3, status = TaskStatus.DONE), t(4, due = null))
        assertEquals(listOf(1L), tasksToRestoreOnStart(tasks).map { it.id })
    }

    @Test
    fun shared_alarm_never_gets_quieter() {
        val due = listOf(t(1, level = Level.FULLSCREEN), t(2, level = Level.NOTIFY))
        assertEquals(Level.FULLSCREEN, effectiveLevel(Level.NOTIFY, due))
        assertEquals(Level.REPEAT, effectiveLevel(Level.REPEAT, due))
        assertEquals(Level.FULLSCREEN, effectiveLevel(null, due))
    }

    @Test
    fun editing_a_routine_keeps_ids_of_unchanged_items() {
        val old = listOf(RoutineItem(1, 9, "A"), RoutineItem(2, 9, "B"), RoutineItem(3, 9, "C"))
        val d = diffItems(old, listOf("A", "C", "D"), routineId = 9)
        assertEquals(listOf(2L), d.toDelete.map { it.id })
        assertEquals(listOf("D"), d.toInsert.map { it.name })
        assertEquals(9L, d.toInsert.single().routineId)
    }
}

class SilentModeTest {
    @Test
    fun silent_phone_only_vibrates_when_respecting_silence() {
        org.junit.Assert.assertFalse(app.insistente.alert.shouldPlaySound(respectSilent = true, ringerNormal = false))
        org.junit.Assert.assertTrue(app.insistente.alert.shouldPlaySound(respectSilent = true, ringerNormal = true))
        org.junit.Assert.assertTrue(app.insistente.alert.shouldPlaySound(respectSilent = false, ringerNormal = false))
    }

    @Test
    fun respecting_silence_is_the_default() {
        org.junit.Assert.assertTrue(app.insistente.data.Settings().respectSilent)
    }
}
