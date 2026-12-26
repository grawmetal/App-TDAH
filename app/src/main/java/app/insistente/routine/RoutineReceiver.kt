package app.insistente.routine

import app.insistente.alert.PreAlertReceiver
import app.insistente.alert.buildNoticeable
import app.insistente.alert.AlarmScreen
import app.insistente.alert.AlarmKind
import app.insistente.widget.NextWidget

import app.insistente.alert.Avisos
import app.insistente.alert.AvisoLog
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
        NextWidget.refresh(context)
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
                AvisoLog.add(context, "Rutina", r.name, "CONFIRM", true, 0)
                scheduleRing(context, id, Level.NOTIFY, System.currentTimeMillis() + GENTLE_REPEAT_MINUTES * 60_000L)
                return
            }
            dao.update(r.copy(alertLevel = level.name))
            // Si algo más sonó hace poco, este aviso llega en silencio para no amontonar sonidos.
            val sound = Avisos.claimSound(context)
            val key = Avisos.routineKey(id, slot)
            val n = if (sound) Avisos.add(context, key) else Avisos.count(context, key).coerceAtLeast(1)
            // Todas las rutinas que están sonando van en UN solo aviso.
            val group = ringingGroup(context)
            showGroup(context, group, level, aviso = n, silent = !sound, trigger = r)
            AvisoLog.add(context, "Rutina", joinNames(group.map { it.first.name }), level.name, sound, n)
            val intensity = context.app.settingsStore.settings.first().intensity
            val next = EscalationPlanner.next(intensity, level) ?: return
            scheduleRing(context, id, next.level, System.currentTimeMillis() + EscalationPlanner.calmDelay(n, next.delayMs))
        }

        /** Calla la rutina: quita el aviso y la siguiente alarma. Si quedan otras sonando, el aviso junto se actualiza. */
        suspend fun stop(context: Context, r: RoutineEntity) {
            context.app.scheduler.cancelIntent(ringIntent(context, r.id, null))
            NotificationManagerCompat.from(context).cancel(notificationId(r.id))
            val fresh = context.app.db.routineDao().byId(r.id)
            if (fresh?.alertLevel != null) context.app.db.routineDao().update(fresh.copy(alertLevel = null))
            refreshGroup(context)
        }

        /** Las rutinas que están sonando ahora (con algo por marcar), con cuántos elementos les faltan. */
        suspend fun ringingGroup(context: Context): List<Pair<RoutineEntity, Int>> {
            val dao = context.app.db.routineDao()
            val now = System.currentTimeMillis()
            return dao.all().filter { it.alertLevel != null && it.enabled && !it.pausedUntilHome }.mapNotNull { r ->
                val slot = routineSlot(r, now, ZoneId.systemDefault())
                if (isConfirming(r, slot)) return@mapNotNull null
                val n = pendingItems(dao.items(r.id), dao.logs(slot), slot).size
                if (n > 0) r to n else null
            }
        }

        /** Vuelve a dibujar el aviso junto, en silencio (o lo quita si ya no suena ninguna). */
        suspend fun refreshGroup(context: Context) {
            val group = ringingGroup(context)
            if (group.isEmpty()) {
                NotificationManagerCompat.from(context).cancel(GROUP_NOTIFICATION_ID)
                return
            }
            val first = group.first().first
            val level = group.mapNotNull { g -> g.first.alertLevel?.let { runCatching { Level.valueOf(it) }.getOrNull() } }
                .maxOrNull() ?: Level.NOTIFY
            val slot = routineSlot(first, System.currentTimeMillis(), ZoneId.systemDefault())
            showGroup(context, group, level, Avisos.count(context, Avisos.routineKey(first.id, slot)).coerceAtLeast(1), silent = true, trigger = first)
        }

        fun scheduleDaily(context: Context, r: RoutineEntity) {
            val s = context.app.scheduler
            val pi = s.broadcast(RoutineReceiver::class.java, ACTION_DAILY, "routine-daily/${r.id}") {
                putExtra(EXTRA_ROUTINE_ID, r.id)
            }
            if (r.enabled) {
                val at = nextRoutineAt(System.currentTimeMillis(), r, ZoneId.systemDefault())
                s.setExact(at, pi)
                PreAlertReceiver.scheduleRoutine(context, r.id, at)
            } else {
                s.cancelIntent(pi)
                PreAlertReceiver.cancelRoutine(context, r.id)
            }
        }

        fun cancelAll(context: Context, id: Long) {
            val s = context.app.scheduler
            s.cancelIntent(s.broadcast(RoutineReceiver::class.java, ACTION_DAILY, "routine-daily/$id") {})
            s.cancelIntent(ringIntent(context, id, null))
            PreAlertReceiver.cancelRoutine(context, id)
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

        /** Un solo aviso para todas las rutinas que suenan a la vez. */
        private const val GROUP_NOTIFICATION_ID = 999

        private suspend fun showGroup(
            context: Context, group: List<Pair<RoutineEntity, Int>>, level: Level, aviso: Int, silent: Boolean, trigger: RoutineEntity,
        ) {
            if (group.isEmpty()) return
            val first = group.first().first
            val pendingCount = group.sumOf { it.second }
            val open = Intent(context, RoutineActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_ROUTINE_ID, first.id)
            val openPi = PendingIntent.getActivity(
                context, GROUP_NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val dismissPi = context.app.scheduler.broadcast(
                RoutineReceiver::class.java, ACTION_DISMISSED, "routine-dismiss/${trigger.id}",
            ) { putExtra(EXTRA_ROUTINE_ID, trigger.id) }
            // "Ya la tomé" en el aviso: abre la pantalla sin sonar, para marcar (deslizando) lo que ya tomaste.
            val takenPi = PendingIntent.getActivity(
                context, GROUP_NOTIFICATION_ID + 1,
                Intent(open).putExtra(RoutineActivity.EXTRA_QUIET, true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val loud = level != Level.NOTIFY
            val fullscreen = level == Level.FULLSCREEN || level == Level.REPEAT
            val text = "${avisoLabel(aviso)}. " + if (pendingCount == 1) "Falta 1 por marcar." else "Faltan $pendingCount por marcar."
            val b = NotificationCompat.Builder(context, AlertNotifier.channelFor(context, loud, aviso))
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(joinNames(group.map { it.first.name }))
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setContentIntent(openPi)
                .setDeleteIntent(dismissPi)
                .addAction(0, "Ya la tomé", takenPi)
            if (fullscreen && !silent) b.setFullScreenIntent(openPi, true)
            // Con la pantalla de alarma abierta, el aviso de arriba va callado: no dos sonidos a la vez.
            val quiet = silent || AlarmScreen.visible(AlarmKind.ROUTINE)
            if (quiet) b.setSilent(true)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                val nmc = NotificationManagerCompat.from(context)
                for (g in group) nmc.cancel(notificationId(g.first.id))
                if (!quiet) nmc.cancel(GROUP_NOTIFICATION_ID)
                nmc.notify(GROUP_NOTIFICATION_ID, if (quiet) b.build() else buildNoticeable(context, b, loud, openPi))
            }
            if (fullscreen && !silent) runCatching { context.startActivity(open) }
        }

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
            val channel = if (confirming) (if (loud) AlertNotifier.loudChannel(context) else AlertNotifier.CH_NOTIFY)
            else AlertNotifier.channelFor(context, loud, aviso)
            val b = NotificationCompat.Builder(context, channel)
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
                val later = context.app.scheduler.broadcast(RoutineReceiver::class.java, ACTION_CONFIRM_LATER, "routine-later/${r.id}") {
                    putExtra(EXTRA_ROUTINE_ID, r.id)
                }
                b.setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setOnlyAlertOnce(false)
                // "Ya la tomé" abre la pantalla: ahí se confirma deslizando, como en toda la app (y sale el festejo).
                val takenPi = PendingIntent.getActivity(
                    context, notificationId(r.id) + 500, Intent(open).putExtra(RoutineActivity.EXTRA_QUIET, true),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                b.addAction(0, if (pendingCount == 1) "Ya la tomé" else "Marcar cuáles tomé", takenPi)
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
