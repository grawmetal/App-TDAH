package app.insistente.routine

import app.insistente.alert.Avisos
import app.insistente.alert.avisoLabel
import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.insistente.R
import app.insistente.alarm.EscalationPlanner
import app.insistente.alarm.Level
import app.insistente.alert.AlertNotifier
import app.insistente.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Hace sonar las rutinas. Usa la misma escalera que las tareas
 * y no para hasta que cada elemento esté marcado.
 */
class RoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val id = intent.getLongExtra(EXTRA_ROUTINE_ID, -1)
                when (intent.action) {
                    ACTION_DAILY -> onDaily(context, id)
                    ACTION_RING -> {
                        val level = intent.getStringExtra(EXTRA_LEVEL)?.let { runCatching { Level.valueOf(it) }.getOrNull() }
                            ?: Level.NOTIFY
                        ring(context, id, level)
                    }
                    ACTION_CONFIRM_TAKEN -> confirmAllTaken(context, id)
                    ACTION_CONFIRM_LATER -> {
                        val r = context.app.db.routineDao().byId(id) ?: return@launch
                        RoutineActions.goingToTake(context, r)
                    }
                    ACTION_DISMISSED -> {
                        val r = context.app.db.routineDao().byId(id) ?: return@launch
                        // La pregunta "¿Ya la tomaste?" es suave: si la quitas, vuelve igual de suave más tarde.
                        if (isConfirming(r, routineSlot(r, System.currentTimeMillis(), ZoneId.systemDefault()))) {
                            scheduleRing(context, id, Level.NOTIFY, System.currentTimeMillis() + GENTLE_REPEAT_MINUTES * 60_000L)
                            return@launch
                        }
                        // Quitaste el aviso sin terminar: vuelve en 1 minuto, un escalón más fuerte.
                        val intensity = context.app.settingsStore.settings.first().intensity
                        val current = r.alertLevel?.let { runCatching { Level.valueOf(it) }.getOrNull() }
                        val next = EscalationPlanner.next(intensity, current) ?: return@launch
                        scheduleRing(context, id, next.level, System.currentTimeMillis() + 60_000)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    /** Llegó la hora de la rutina: empieza una toma nueva (sin pausa) y suena. */
    private suspend fun onDaily(context: Context, id: Long) {
        val dao = context.app.db.routineDao()
        val r = dao.byId(id) ?: return
        scheduleDaily(context, r)
        if (!r.enabled) return
        dao.update(r.copy(pausedUntilHome = false, pausedDay = null, alertLevel = null))
        ring(context, id, Level.NOTIFY)
    }

    /** "Sí, ya la tomé" desde el aviso: marca como tomado todo lo que faltaba en esta toma. */
    private suspend fun confirmAllTaken(context: Context, id: Long) {
        val dao = context.app.db.routineDao()
        val r = dao.byId(id) ?: return
        val slot = routineSlot(r, System.currentTimeMillis(), ZoneId.systemDefault())
        for (item in pendingItems(dao.items(id), dao.logs(slot), slot)) RoutineActions.mark(context, item, Outcome.TAKEN)
        stop(context, r)
    }

    companion object {
        const val ACTION_CONFIRM_TAKEN = "app.insistente.ROUTINE_CONFIRM_TAKEN"
        const val ACTION_CONFIRM_LATER = "app.insistente.ROUTINE_CONFIRM_LATER"
        const val ACTION_DAILY = "app.insistente.ROUTINE_DAILY"
        const val ACTION_RING = "app.insistente.ROUTINE_RING"
        const val ACTION_DISMISSED = "app.insistente.ROUTINE_DISMISSED"
        const val EXTRA_ROUTINE_ID = "routineId"
        const val EXTRA_LEVEL = "level"

        /** Suena en el escalón [level] y programa el siguiente, salvo que ya esté completa o pausada. */
        suspend fun ring(context: Context, id: Long, level: Level) {
            val dao = context.app.db.routineDao()
            val r = dao.byId(id) ?: return
            val slot = routineSlot(r, System.currentTimeMillis(), ZoneId.systemDefault())
            val pending = pendingItems(dao.items(id), dao.logs(slot), slot)
            if (!r.enabled || r.pausedUntilHome || pending.isEmpty()) {
                stop(context, r)
                return
            }
            if (isConfirming(r, slot)) {
                // "¿Ya la tomaste?" es un aviso suave: sin sonido fuerte, sin pantalla completa.
                // Si no contestas, vuelve igual de suave cada 10 minutos.
                show(context, r, pending.size, Level.NOTIFY, confirming = true, aviso = 0, silent = false)
                scheduleRing(context, id, Level.NOTIFY, System.currentTimeMillis() + GENTLE_REPEAT_MINUTES * 60_000L)
                return
            }
            dao.update(r.copy(alertLevel = level.name))
            // Si algo más sonó hace poco, este aviso llega en silencio para no amontonar sonidos.
            val sound = Avisos.claimSound(context)
            val key = Avisos.routineKey(id, slot)
            val n = if (sound) Avisos.add(context, key) else Avisos.count(context, key).coerceAtLeast(1)
            show(context, r, pending.size, level, confirming = false, aviso = n, silent = !sound)
            val intensity = context.app.settingsStore.settings.first().intensity
            val next = EscalationPlanner.next(intensity, level) ?: return
            scheduleRing(context, id, next.level, System.currentTimeMillis() + next.delayMs)
        }

        /** Calla la rutina: quita el aviso y la siguiente alarma. */
        suspend fun stop(context: Context, r: RoutineEntity) {
            context.app.scheduler.cancelIntent(ringIntent(context, r.id, null))
            NotificationManagerCompat.from(context).cancel(notificationId(r.id))
            if (r.alertLevel != null) context.app.db.routineDao().update(r.copy(alertLevel = null))
        }

        fun scheduleDaily(context: Context, r: RoutineEntity) {
            val s = context.app.scheduler
            val pi = s.broadcast(RoutineReceiver::class.java, ACTION_DAILY, "routine-daily/${r.id}") {
                putExtra(EXTRA_ROUTINE_ID, r.id)
            }
            if (r.enabled) s.setExact(nextRoutineAt(System.currentTimeMillis(), r, ZoneId.systemDefault()), pi)
            else s.cancelIntent(pi)
        }

        fun cancelAll(context: Context, id: Long) {
            val s = context.app.scheduler
            s.cancelIntent(s.broadcast(RoutineReceiver::class.java, ACTION_DAILY, "routine-daily/$id") {})
            s.cancelIntent(ringIntent(context, id, null))
            NotificationManagerCompat.from(context).cancel(notificationId(id))
        }

        fun scheduleRing(context: Context, id: Long, level: Level, atMs: Long) =
            context.app.scheduler.setExact(atMs, ringIntent(context, id, level))

        /** Después de reiniciar: vuelve a poner la hora diaria y, si estaba sonando, sigue sonando. */
        suspend fun rescheduleAll(context: Context) {
            for (r in context.app.db.routineDao().all()) {
                scheduleDaily(context, r)
                val level = r.alertLevel?.let { runCatching { Level.valueOf(it) }.getOrNull() }
                if (level != null) scheduleRing(context, r.id, level, System.currentTimeMillis())
            }
        }

        private fun ringIntent(context: Context, id: Long, level: Level?): PendingIntent =
            context.app.scheduler.broadcast(RoutineReceiver::class.java, ACTION_RING, "routine-ring/$id") {
                putExtra(EXTRA_ROUTINE_ID, id)
                if (level != null) putExtra(EXTRA_LEVEL, level.name)
            }

        private fun notificationId(id: Long) = 1000 + id.toInt()

        private suspend fun show(
            context: Context, r: RoutineEntity, pendingCount: Int, level: Level, confirming: Boolean, aviso: Int, silent: Boolean,
        ) {
            val open = Intent(context, RoutineActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_ROUTINE_ID, r.id)
            val openPi = PendingIntent.getActivity(
                context, notificationId(r.id), open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val dismissPi = context.app.scheduler.broadcast(
                RoutineReceiver::class.java, ACTION_DISMISSED, "routine-dismiss/${r.id}",
            ) { putExtra(EXTRA_ROUTINE_ID, r.id) }
            val loud = level != Level.NOTIFY
            val fullscreen = level == Level.FULLSCREEN || level == Level.REPEAT
            val b = NotificationCompat.Builder(context, if (loud) AlertNotifier.loudChannel(context) else AlertNotifier.CH_NOTIFY)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(r.name)
                .setContentText(
                    when {
                        confirming && pendingCount == 1 -> "¿Ya la tomaste?"
                        confirming -> "¿Ya las tomaste?"
                        pendingCount == 1 -> "${avisoLabel(aviso)}. Falta 1 por marcar."
                        else -> "${avisoLabel(aviso)}. Faltan $pendingCount por marcar."
                    },
                )
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(!confirming)
                .setContentIntent(openPi)
                .setDeleteIntent(dismissPi)
            if (fullscreen && !silent) b.setFullScreenIntent(openPi, true)
            if (silent) b.setSilent(true)
            if (confirming) {
                val yes = context.app.scheduler.broadcast(RoutineReceiver::class.java, ACTION_CONFIRM_TAKEN, "routine-yes/${r.id}") {
                    putExtra(EXTRA_ROUTINE_ID, r.id)
                }
                val later = context.app.scheduler.broadcast(RoutineReceiver::class.java, ACTION_CONFIRM_LATER, "routine-later/${r.id}") {
                    putExtra(EXTRA_ROUTINE_ID, r.id)
                }
                b.setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setOnlyAlertOnce(false)
                // Con varias, se eligen en la pantalla: así lo que falte sigue insistiendo.
                if (pendingCount == 1) b.addAction(0, "Sí, ya la tomé", yes)
                else b.addAction(0, "Elegir cuáles tomé", openPi)
                b.addAction(0, "Todavía no", later)
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                val nmc = NotificationManagerCompat.from(context)
                nmc.cancel(notificationId(r.id))
                nmc.notify(notificationId(r.id), b.build())
            }
            if (fullscreen && !silent) runCatching { context.startActivity(open) }
        }
    }
}
