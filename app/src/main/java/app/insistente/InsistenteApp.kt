package app.insistente

import android.app.Application
import android.content.Context
import app.insistente.alarm.AlarmScheduler
import app.insistente.alert.AlertNotifier
import app.insistente.data.AppDatabase
import app.insistente.data.SettingsStore

/** Punto central: una sola base de datos, ajustes y programador de alarmas para toda la app. */
class InsistenteApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.build(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val scheduler: AlarmScheduler by lazy { AlarmScheduler(this) }

    override fun onCreate() {
        super.onCreate()
        AlertNotifier.createChannels(this)
    }
}

val Context.app: InsistenteApp get() = applicationContext as InsistenteApp
