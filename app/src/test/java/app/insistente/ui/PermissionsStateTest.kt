package app.insistente.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsStateTest {
    private val all = PermissionsState(
        exactAlarms = true, fullScreen = true, batteryUnrestricted = true,
        notifications = true, wifiNameAccess = true, overlay = true,
    )

    @Test
    fun allOk_requires_every_permission() {
        assertTrue(all.allOk)
        assertFalse(all.copy(exactAlarms = false).allOk)
        assertFalse(all.copy(fullScreen = false).allOk)
        assertFalse(all.copy(batteryUnrestricted = false).allOk)
        assertFalse(all.copy(notifications = false).allOk)
        assertFalse(all.copy(wifiNameAccess = false).allOk)
        assertFalse(all.copy(overlay = false).allOk)
    }
}
