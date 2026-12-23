package app.insistente.alert

import android.app.KeyguardManager
import android.app.Notification
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.view.Display
import android.view.Surface
import androidx.core.app.NotificationCompat

/**
 * ¿Estás usando el teléfono acostado (por ejemplo, viendo un video)?
 * En ese caso Android no abre la pantalla completa: solo pone un aviso arriba.
 */
fun phoneSideways(context: Context): Boolean = runCatching {
    val interactive = context.getSystemService(PowerManager::class.java)?.isInteractive == true
    val locked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
    val rotation = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
    interactive && !locked && (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270)
}.getOrDefault(false)

/**
 * Con el teléfono acostado (viendo un video) la pantalla completa no sale: el aviso de arriba
 * trae un botón "Abrir" grande para llegar a la alarma.
 * Suena UNA vez, como cualquier aviso. Antes repetía el sonido sin parar hasta tocarlo
 * (y los botones de volumen no lo callaban): eso molestaba más de lo que ayudaba.
 * El siguiente aviso llega a su hora, como siempre.
 */
fun buildNoticeable(context: Context, b: NotificationCompat.Builder, loud: Boolean, open: android.app.PendingIntent): Notification {
    if (loud && phoneSideways(context)) b.addAction(0, "Abrir", open)
    return b.build()
}
