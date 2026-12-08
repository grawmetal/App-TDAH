package app.insistente.ui

/** Qué permisos tiene la app. Todos hacen falta para que la alarma no falle. */
data class PermissionsState(
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val batteryUnrestricted: Boolean,
    val notifications: Boolean,
    val wifiNameAccess: Boolean,
    val overlay: Boolean,
) {
    val allOk: Boolean
        get() = exactAlarms && fullScreen && batteryUnrestricted && notifications && wifiNameAccess && overlay
}
