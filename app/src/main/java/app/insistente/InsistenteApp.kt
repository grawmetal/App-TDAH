package app.insistente

import android.app.Application
import android.content.Context
import app.insistente.alarm.AlarmScheduler
import app.insistente.alert.AlertNotifier
import app.insistente.data.AppDatabase
import app.insistente.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import app.insistente.morning.MorningReceiver
import app.insistente.routine.HomeWifi

/** Punto central: una sola base de datos, ajustes y programador de alarmas para toda la app. */
class InsistenteApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.build(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val scheduler: AlarmScheduler by lazy { AlarmScheduler(this) }

    override fun onCreate() {
        super.onCreate()
        AlertNotifier.createChannels(this)
        // Asegura que la pantalla de la mañana esté programada.
        // (Las alarmas de tareas solo se reprograman al reiniciar el teléfono, para no adelantarlas.)
        CoroutineScope(Dispatchers.IO).launch {
            MorningReceiver.schedule(this@InsistenteApp, settingsStore.settings.first())
            HomeWifi.registerCallback(this@InsistenteApp)
        }
    }
}

val Context.app: InsistenteApp get() = applicationContext as InsistenteApp
