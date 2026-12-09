package app.insistente.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDefaultsTest {
    @Test
    fun defaults_match_spec() {
        val s = Settings()
        assertEquals(Intensity.STRONG, s.intensity)
        assertEquals(10, s.verifyMinutes)
        assertEquals(2, s.nudgeEveryDays)
        assertEquals(false, s.nightSummary)
        assertEquals(true, s.holdToConfirm)
    }
}
