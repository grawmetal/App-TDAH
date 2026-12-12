package app.insistente.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import app.insistente.MainActivity
import app.insistente.R
import app.insistente.app
import app.insistente.data.TaskStatus
import app.insistente.day.DayReceiver
import app.insistente.day.planningDay
import app.insistente.routine.nextRoutineAt
import app.insistente.ui.formatWhen
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Lo que va en el widget. */
data class NextUp(val title: String, val whenText: String)

/** "en 6 h", "en 25 min" o "ya es hora". */
fun inText(atMs: Long, nowMs: Long): String {
    val min = (atMs - nowMs) / 60_000
    return when {
        min <= 0 -> "ya es hora"
        min < 60 -> "en $min min"
        else -> "en ${min / 60} h"
    }
}

/**
 * Widget "Lo que sigue" para la pantalla de inicio: la próxima tarea o rutina,
 * y cuántas cosas faltan de Tu día. Tocarlo abre la app.
 */
class NextWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { update(context) } finally { pending.finish() }
        }
    }

    companion object {
        /** Vuelve a dibujar el widget (después de cambiar tareas, rutinas o Tu día). */
        fun refresh(context: Context) {
            val ctx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch { runCatching { update(ctx) } }
        }

        private suspend fun next(context: Context, now: Long, zone: ZoneId): NextUp? {
            val task = context.app.db.taskDao().all()
                .filter { it.status == TaskStatus.PENDING && it.dueAt != null }
                .minByOrNull { it.dueAt!! }
            val routine = context.app.db.routineDao().all()
                .filter { it.enabled }
                .map { it to nextRoutineAt(now, it, zone) }
                .minByOrNull { it.second }
            val taskAt = task?.dueAt
            return when {
                taskAt != null && (routine == null || taskAt <= routine.second) ->
                    NextUp(task.nextStep?.takeIf { it.isNotBlank() } ?: task.title, "${formatWhen(taskAt)} · ${inText(taskAt, now)}")
                routine != null ->
                    NextUp(routine.first.name, "${formatWhen(routine.second)} · ${inText(routine.second, now)}")
                else -> null
            }
        }

        private suspend fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NextWidget::class.java))
            if (ids.isEmpty()) return
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val up = next(context, now, zone)
            val day = planningDay(now, zone).toEpochDay()
            val missing = context.app.db.dayDao().forDay(day).count { it.doneAt == null }

            val views = RemoteViews(context.packageName, R.layout.widget_next)
            views.setTextViewText(R.id.widget_title, up?.title ?: "Nada pendiente")
            views.setTextViewText(R.id.widget_when, up?.whenText ?: "Disfruta el rato libre")
            views.setTextViewText(
                R.id.widget_day,
                when (missing) { 0 -> "Tu día: todo listo"; 1 -> "Tu día: falta 1"; else -> "Tu día: faltan $missing" },
            )
            views.setViewVisibility(R.id.widget_day_row, View.VISIBLE)
            val open = PendingIntent.getActivity(
                context, 4,
                Intent(context, MainActivity::class.java)
                    .putExtra(DayReceiver.EXTRA_OPEN_DAY, missing > 0)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(ids, views)
        }
    }
}
