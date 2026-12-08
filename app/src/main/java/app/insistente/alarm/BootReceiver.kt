package app.insistente.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.insistente.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Al encender el teléfono (o actualizar la app), Android borra las alarmas. Aquí se vuelven a poner. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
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
