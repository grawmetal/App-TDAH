package app.insistente.alert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreAlertTest {
    private val min = 60_000L

    @Test fun tenMinutesBefore() = assertEquals(50 * min, preAlertAt(60 * min, 0))
    @Test fun tooCloseNoPreAlert() = assertNull(preAlertAt(9 * min, 0))
    @Test fun alreadyPastNoPreAlert() = assertNull(preAlertAt(5 * min, 20 * min))
}
