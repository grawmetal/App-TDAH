package app.insistente.routine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.insistente.alarm.Level
import app.insistente.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Te conectaste a un Wi-Fi: si es el de casa y una rutina estaba en pausa, vuelve a sonar a los 3 minutos. */
class WifiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = context.app.db.routineDao()
                val paused = dao.all().filter { it.pausedUntilHome }
                if (paused.isEmpty()) return@launch
                val home = context.app.settingsStore.settings.first().homeSsid ?: return@launch
                // El nombre del Wi-Fi tarda un momento en estar disponible después de conectarse.
                var ssid = HomeWifi.currentSsid(context)
                if (ssid == null) { delay(3_000); ssid = HomeWifi.currentSsid(context) }
                val atHome = ssid == home
                val now = System.currentTimeMillis()
                for (r in paused) {
                    // Si ya empezó otra toma (u otro día), lo de la anterior ya no suena.
                    val slot = routineSlot(r, now, ZoneId.systemDefault())
                    val count = if (r.pausedDay == slot) pendingItems(dao.items(r.id), dao.logs(slot), slot).size else 0
                    val (action, updated) = onWifiConnected(r, atHome, count)
                    if (updated != r) dao.update(updated.copy(pausedDay = if (updated.pausedUntilHome) r.pausedDay else null))
                    // Espera unos minutos: que te dé tiempo de estacionarte y entrar a la casa.
                    if (action == WifiAction.RING) {
                        RoutineReceiver.scheduleRing(context, r.id, Level.FULLSCREEN, now + ARRIVE_DELAY_MINUTES * 60_000L)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_WIFI = "app.insistente.WIFI"
    }
}
