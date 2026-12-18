package app.insistente.alert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmVolumeTest {
    @Test fun startsLow() = assertEquals(0.05f, alarmVolume(3, 0), 0.001f)
    @Test fun firstAvisoStaysSoft() = assertEquals(0.3f, alarmVolume(1, 60_000), 0.001f)
    @Test fun mediumCapIsBelowFull() = assertEquals(0.6f, alarmVolume(4, ALARM_RAMP_MS), 0.001f)
    @Test fun lowSettingIsQuieter() = assertTrue(alarmVolume(4, ALARM_RAMP_MS, 0) < alarmVolume(4, ALARM_RAMP_MS, 1))
    @Test fun highSettingReachesFull() = assertEquals(1f, alarmVolume(4, ALARM_RAMP_MS, 2), 0.001f)
    @Test fun rampsUp() = assertTrue(alarmVolume(3, 5_000) < alarmVolume(3, 15_000))
}
