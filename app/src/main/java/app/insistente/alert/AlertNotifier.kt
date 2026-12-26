package app.insistente.alert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.insistente.R
import app.insistente.alarm.AlarmReceiver
import app.insistente.alarm.Level
import app.insistente.alarm.EscalationPlanner
import app.insistente.app
import kotlinx.coroutines.flow.first
import app.insistente.data.TaskEntity

/**
 * Muestra UNA sola notificación con todas las tareas que deben sonar.
 * El nivel decide qué tan fuerte: aviso normal, alarma con vibración o pantalla completa.
 */
object AlertNotifier {
    const val CH_NOTIFY = "avisos"
    const val CH_ALARM = "alarma"
    /** Igual de insistente, pero sin sonido: para cuando el celular está en silencio. */
    const val CH_VIBRATE = "alarma-vibrar"

    /** El canal fuerte que toca ahora: con sonido, o solo vibración si estás en silencio. */
    suspend fun loudChannel(context: Context): String =
        if (alarmShouldSound(context)) CH_ALARM else CH_VIBRATE

    /**
     * El canal para el aviso número [aviso]. Con "sonidos que cambian" encendido, cada aviso
     * suena distinto y cambia cada semana. En silencio: solo vibra (o el aviso normal, que respeta el silencio).
     */
    suspend fun channelFor(context: Context, loud: Boolean, aviso: Int): String {
        if (!alarmShouldSound(context)) return if (loud) CH_VIBRATE else CH_NOTIFY
        if (!context.app.settingsStore.settings.first().rotateSounds) return if (loud) CH_ALARM else CH_NOTIFY
        return Sonidos.channelId(Sonidos.para(aviso, rotate = true))
    }
    private const val NOTIFICATION_ID = 1

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val notify = NotificationChannel(CH_NOTIFY, "Avisos de tareas", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Primer aviso cuando llega la hora de una tarea"
        }
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarm = NotificationChannel(CH_ALARM, "Alarma insistente", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Cuando no respondes: suena fuerte, vibra y ocupa la pantalla"
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
            setBypassDnd(true)
        }
        val vibrate = NotificationChannel(CH_VIBRATE, "Alarma en silencio", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Cuando el celular está en silencio: vibra fuerte y ocupa la pantalla, sin sonido"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
        }
        nm.createNotificationChannels(listOf(notify, alarm, vibrate))
        Sonidos.createChannels(context)
    }

    /**
     * Publica (o actualiza) la notificación. Si no queda nada por sonar, la quita.
     * [alert] = false actualiza el texto sin volver a sonar.
     */
    suspend fun show(context: Context, level: Level?, alert: Boolean) {
        val due = groupDue(context.app.db.taskDao().all(), System.currentTimeMillis())
        val nmc = NotificationManagerCompat.from(context)
        if (due.isEmpty()) {
            nmc.cancel(NOTIFICATION_ID)
            return
        }
        val effective = effectiveLevel(level, due)
        val loud = effective != Level.NOTIFY
        val fullscreen = effective == Level.FULLSCREEN || effective == Level.REPEAT

        val openAlert = PendingIntent.getActivity(
            context, 0,
            Intent(context, AlertActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val onDismiss = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_DISMISSED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // "Ya lo hice" en el aviso: abre la pantalla directo en el paso de deslizar (y sin sonar).
        val confirmDone = PendingIntent.getActivity(
            context, 3,
            Intent(context, AlertActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(AlertActivity.EXTRA_CONFIRM, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Una a la vez: el aviso nombra la primera y dice cuántas más esperan.
        val n = Avisos.count(context, Avisos.taskKey(due[0])).coerceAtLeast(1)
        val aviso = avisoLabel(n)
        val title = displayText(due[0])
        val text = if (n >= EscalationPlanner.CALM_AFTER_AVISOS) "$aviso. ¿Es muy grande? Tócala y lo vemos."
        else if (due.size == 1) "$aviso. Tócala para responder."
        else "$aviso. Después vienen ${due.size - 1} más."

        // Con la pantalla de alarma abierta, la notificación se actualiza callada: no dos sonidos a la vez.
        val sounding = alert && !AlarmScreen.visible(AlarmKind.TASK)
        val b = NotificationCompat.Builder(context, channelFor(context, loud, n))
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openAlert)
            .setDeleteIntent(onDismiss)
            .setOnlyAlertOnce(!sounding)
            .addAction(0, "Ya lo hice", confirmDone)
        if (fullscreen) b.setFullScreenIntent(openAlert, true)

        if (hasPermission(context)) {
            // Cambiar de canal en la misma notificación: se quita y se vuelve a poner.
            if (sounding) nmc.cancel(NOTIFICATION_ID)
            nmc.notify(NOTIFICATION_ID, if (sounding) buildNoticeable(context, b, loud, openAlert) else b.build())
        }
        if (fullscreen && alert) {
            // Si tienes permiso de "mostrar sobre otras apps", la pantalla sale aunque estés usando el teléfono.
            runCatching { context.startActivity(Intent(context, AlertActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun displayText(t: TaskEntity): String =
        t.nextStep?.takeIf { it.isNotBlank() }?.let { "Siguiente paso: $it" } ?: t.title

    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
}
