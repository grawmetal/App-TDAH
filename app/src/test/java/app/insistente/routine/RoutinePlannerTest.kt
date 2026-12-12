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

    // --- Rutinas que se repiten ---

    private val every12 = RoutineEntity(id = 9, name = "Antibiótico", hour = 8, minute = 0, everyHours = 12)

    @Test
    fun `cada 12 horas desde las 8 suena a las 8 y a las 20`() {
        assertEquals(listOf(8 * 60, 20 * 60), routineTimes(every12))
        assertEquals("08:00 y 20:00", routineTimesText(every12))
    }

    @Test
    fun `cada 8 horas desde las 22 da la vuelta a la medianoche`() {
        assertEquals(listOf(6 * 60, 14 * 60, 22 * 60), routineTimes(22, 0, 8))
    }

    @Test
    fun `una vez al dia sigue usando el dia de rutina`() {
        val daily = every12.copy(everyHours = 0)
        assertEquals(dayD, routineSlot(daily, at(9, 21), zone))
        assertEquals(listOf(8 * 60), routineTimes(daily))
    }

    @Test
    fun `cada toma tiene su propia marca`() {
        val morning = routineSlot(every12, at(9, 8, 5), zone)
        val night = routineSlot(every12, at(9, 20, 5), zone)
        assertTrue(morning != night)
        assertEquals(at(9, 8) / 60_000, morning)
        assertEquals(at(9, 20) / 60_000, night)
        // A las 3 de la mañana sigue siendo la toma de las 20:00 de ayer.
        assertEquals(at(8, 20) / 60_000, routineSlot(every12, at(9, 3), zone))
    }

    @Test
    fun `se puede marcar hasta una hora antes`() {
        assertEquals(at(9, 20) / 60_000, routineSlot(every12, at(9, 19, 10), zone))
        assertEquals(at(9, 8) / 60_000, routineSlot(every12, at(9, 18, 59), zone))
    }

    @Test
    fun `lo marcado en la manana no cuenta para la noche`() {
        val morning = routineSlot(every12, at(9, 8, 5), zone)
        val night = routineSlot(every12, at(9, 20, 5), zone)
        val logs = listOf(RoutineLog(itemId = 1, routineDay = morning, outcome = Outcome.TAKEN, at = at(9, 8, 6)))
        assertTrue(pendingItems(items, logs, morning).none { it.id == 1L })
        assertEquals(3, pendingItems(items, logs, night).size)
    }

    @Test
    fun `la proxima alarma es la hora mas cercana`() {
        assertEquals(at(9, 20), nextRoutineAt(at(9, 9), every12, zone))
        assertEquals(at(10, 8), nextRoutineAt(at(9, 21), every12, zone))
    }

    // --- "Voy a tomarla" y la pregunta ---

    @Test
    fun `despues de voy a tomarla pregunta solo en esa toma`() {
        val morning = routineSlot(every12, at(9, 8, 5), zone)
        val night = routineSlot(every12, at(9, 20, 5), zone)
        val going = every12.copy(goingSlot = morning)
        assertTrue(isConfirming(going, morning))
        assertFalse(isConfirming(going, night))
        assertFalse(isConfirming(every12, morning))
    }

    @Test
    fun `ahora no puedo tiene opciones cortas`() {
        assertEquals(listOf(5, 15, 30, 60), SNOOZE_OPTIONS)
        assertEquals("En 5 minutos", snoozeLabel(5))
        assertEquals("En 1 hora", snoozeLabel(60))
    }

    // --- "Ya la tomé" sin esperar la alarma ---

    @Test
    fun `ya la tome marca la toma actual si le falta algo`() {
        assertEquals(at(9, 8) / 60_000, takeEarlySlot(every12, at(9, 15), zone, currentHasPending = true))
    }

    @Test
    fun `si la actual ya esta marcada marca la siguiente`() {
        assertEquals(at(9, 20) / 60_000, takeEarlySlot(every12, at(9, 15), zone, currentHasPending = false))
        assertEquals("de las 20:00", slotName(every12, at(9, 20) / 60_000, zone))
    }

    @Test
    fun `una vez al dia ya marcada no marca nada`() {
        val daily = every12.copy(everyHours = 0)
        assertEquals(null, takeEarlySlot(daily, at(9, 15), zone, currentHasPending = false))
        assertEquals(dayD, takeEarlySlot(daily, at(9, 15), zone, currentHasPending = true))
        assertEquals("de hoy", slotName(daily, dayD, zone))
    }

    @Test
    fun `varias rutinas juntas se nombran en un solo aviso`() {
        assertEquals("Medicinas", joinNames(listOf("Medicinas")))
        assertEquals("Medicinas y Antibiótico", joinNames(listOf("Medicinas", "Antibiótico")))
        assertEquals("A, B y C", joinNames(listOf("A", "B", "C")))
    }
}
