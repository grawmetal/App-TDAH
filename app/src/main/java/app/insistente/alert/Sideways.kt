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
 * Para que la alarma se note aunque estés viendo un video: el aviso de arriba sigue sonando
 * y vibrando hasta que lo toques, y trae un botón "Abrir".
 * Devuelve la notificación lista para publicar.
 */
fun buildNoticeable(context: Context, b: NotificationCompat.Builder, loud: Boolean, open: android.app.PendingIntent): Notification {
    val sideways = loud && phoneSideways(context)
    if (sideways) b.addAction(0, "Abrir", open)
    val n = b.build()
    if (sideways) n.flags = n.flags or Notification.FLAG_INSISTENT
    return n
}
