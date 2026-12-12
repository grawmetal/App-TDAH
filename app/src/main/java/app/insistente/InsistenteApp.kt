package app.insistente

import android.app.Application
import android.content.Context
import app.insistente.alarm.AlarmScheduler
import app.insistente.alert.AlertNotifier
import app.insistente.alert.PreAlertReceiver
import app.insistente.day.DayReceiver
import app.insistente.data.AppDatabase
import app.insistente.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import app.insistente.morning.MorningReceiver
import app.insistente.routine.HomeWifi
import app.insistente.routine.RoutineReceiver
import app.insistente.alarm.Level
import app.insistente.alarm.tasksToRestoreOnStart
import app.insistente.data.TaskStatus

/** Punto central: una sola base de datos, ajustes y programador de alarmas para toda la app. */
class InsistenteApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.build(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val scheduler: AlarmScheduler by lazy { AlarmScheduler(this) }

    override fun onCreate() {
        super.onCreate()
        AlertNotifier.createChannels(this)
        PreAlertReceiver.createChannel(this)
        // Asegura que la pantalla de la mañana esté programada.
        // (Las alarmas de tareas solo se reprograman al reiniciar el teléfono, para no adelantarlas.)
        CoroutineScope(Dispatchers.IO).launch {
            val ctx = this@InsistenteApp
            MorningReceiver.schedule(ctx, settingsStore.settings.first())
            HomeWifi.registerCallback(ctx)
            // Si Android borró las alarmas (por ejemplo al forzar el cierre), se vuelven a poner.
            val tasks = db.taskDao().all()
            tasksToRestoreOnStart(tasks).forEach { scheduler.schedule(it, Level.NOTIFY, it.dueAt!!) }
            tasks.filter { it.status == TaskStatus.TO_CONFIRM }.forEach { t -> t.confirmAt?.let { scheduler.scheduleVerify(t.id, it) } }
            tasks.filter { it.status == TaskStatus.WAITING }.forEach { t -> t.followUpAt?.let { scheduler.scheduleFollowUp(t.id, it) } }
            db.routineDao().all().forEach { RoutineReceiver.scheduleDaily(ctx, it) }
            // "Tu día": lo de días pasados que quedó sin hacer pasa a Mis tareas, y se programan los recordatorios.
            runCatching { DayReceiver.rollOver(ctx) }
            DayReceiver.scheduleAll(ctx)
        }
    }
}

val Context.app: InsistenteApp get() = applicationContext as InsistenteApp
