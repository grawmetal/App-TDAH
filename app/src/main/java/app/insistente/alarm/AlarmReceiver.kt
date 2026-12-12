package app.insistente.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.insistente.alert.AlertNotifier
import app.insistente.alert.Avisos
import app.insistente.alert.AvisoLog
import app.insistente.alert.groupDue
import app.insistente.app
import app.insistente.data.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Recibe cada disparo de alarma, muestra el aviso y programa el siguiente escalón. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_FIRE -> onFire(context, intent)
                    ACTION_DISMISSED -> onDismissed(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun onFire(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1)
        val level = intent.getStringExtra(EXTRA_LEVEL)?.let { runCatching { Level.valueOf(it) }.getOrNull() }
            ?: Level.NOTIFY
        val dao = context.app.db.taskDao()
        val task = dao.byId(taskId) ?: return
        val now = System.currentTimeMillis()
        val due = task.dueAt ?: return
        // Ya no debe sonar: la hiciste, la empezaste o la pospusiste.
        if (task.status != TaskStatus.PENDING || due > now + EARLY_TOLERANCE_MS) return

        // Si justo respondiste mientras sonaba, no se vuelve a activar.
        if (dao.setAlertLevelIfPending(task.id, level.name) == 0) return
        // Si varias tareas llegan juntas, suena UNA vez y las demás se agregan en silencio.
        // Cada vez que suena, cuenta como un aviso más para todas las que están esperando.
        val sound = Avisos.claimSound(context, now)
        if (sound) for (t in groupDue(dao.all(), now)) Avisos.add(context, Avisos.taskKey(t))
        AlertNotifier.show(context, level, alert = sound)
        val avisos = Avisos.count(context, Avisos.taskKey(task))
        AvisoLog.add(context, "Tarea", AlertNotifier.displayText(task), level.name, sound, avisos)

        val intensity = context.app.settingsStore.settings.first().intensity
        val next = EscalationPlanner.next(intensity, level) ?: return
        context.app.scheduler.schedule(task, next.level, now + EscalationPlanner.calmDelay(avisos, next.delayMs))
    }

    /** Quitaste la notificación sin responder: vuelve en 1 minuto, un escalón más fuerte. */
    private suspend fun onDismissed(context: Context) {
        val now = System.currentTimeMillis()
        val intensity = context.app.settingsStore.settings.first().intensity
        for (t in groupDue(context.app.db.taskDao().all(), now)) {
            val next = EscalationPlanner.next(intensity, t.alertLevel) ?: continue
            context.app.scheduler.schedule(t, next.level, now + RELAUNCH_AFTER_DISMISS_MS)
        }
    }

    companion object {
        const val ACTION_FIRE = "app.insistente.FIRE"
        const val ACTION_DISMISSED = "app.insistente.DISMISSED"
        const val EXTRA_TASK_ID = AlarmScheduler.EXTRA_TASK_ID
        const val EXTRA_LEVEL = "level"
        private const val EARLY_TOLERANCE_MS = 5_000L
        const val RELAUNCH_AFTER_DISMISS_MS = 60_000L
    }
}
