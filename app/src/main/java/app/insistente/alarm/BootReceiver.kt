package app.insistente.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.insistente.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Al encender el teléfono (incluso antes de desbloquearlo), al actualizar la app o al cambiar
 * la hora o la zona horaria, Android borra o desacomoda las alarmas. Aquí se vuelven a poner.
 */
class BootReceiver : BroadcastReceiver() {
    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                context.app.scheduler.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }
}
