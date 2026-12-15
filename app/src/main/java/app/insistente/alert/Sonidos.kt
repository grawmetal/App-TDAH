package app.insistente.alert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import app.insistente.R
import java.time.LocalDate
import java.time.temporal.IsoFields

/** Un sonido de aviso: su nombre y su archivo. */
data class Sonido(val name: String, val res: Int, val key: String)

/**
 * Cada aviso suena distinto (suave, medio, fuerte) y cada semana cambian los sonidos,
 * para que el cerebro no se acostumbre y deje de "oírlos".
 */
object Sonidos {
    /** Por escalón: dos opciones que se turnan cada semana. */
    val porEscalon: List<List<Sonido>> = listOf(
        listOf(Sonido("Campanita", R.raw.aviso_campanita, "campanita"), Sonido("Gotas", R.raw.aviso_gotas, "gotas")),
        listOf(Sonido("Marimba", R.raw.aviso_marimba, "marimba"), Sonido("Silbido", R.raw.aviso_silbido, "silbido")),
        listOf(Sonido("Alarma", R.raw.aviso_alarma, "alarma"), Sonido("Pulso", R.raw.aviso_pulso, "pulso")),
    )

    fun uri(context: Context, s: Sonido): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${s.res}")

    /** El sonido de este aviso, esta semana. */
    fun para(aviso: Int, rotate: Boolean, today: LocalDate = LocalDate.now()): Sonido =
        porEscalon[escalon(aviso)][semana(rotate, today)]

    fun channelId(s: Sonido) = "sonido2-${s.key}"

    /** Un canal por sonido: Android fija el sonido de cada canal. */
    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        // Canales viejos: el aviso 2 sonaba con volumen de alarma (muy fuerte). Se borran.
        porEscalon.flatten().forEach { nm.deleteNotificationChannel("sonido-${it.key}") }
        porEscalon.forEachIndexed { i, opciones ->
            opciones.forEach { s ->
                val ch = NotificationChannel(channelId(s), "Aviso ${i + 1}: ${s.name}", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = when (i) {
                        0 -> "Primer aviso, suave"
                        1 -> "Segundo aviso, con el volumen de notificaciones"
                        else -> "Del tercer aviso en adelante: fuerte, vibra y ocupa la pantalla"
                    }
                    setSound(
                        uri(context, s),
                        AudioAttributes.Builder()
                            .setUsage(if (i < 2) AudioAttributes.USAGE_NOTIFICATION_EVENT else AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    enableVibration(true)
                    vibrationPattern = if (i == 0) longArrayOf(0, 300) else longArrayOf(0, 800, 400, 800, 400, 800)
                    if (i == 2) setBypassDnd(true)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }
}

/** Aviso 1 = escalón 0 (suave), aviso 2 = escalón 1, del 3 en adelante = escalón 2 (fuerte). */
fun escalon(aviso: Int): Int = (aviso - 1).coerceIn(0, 2)

/** Qué opción toca esta semana (0 o 1). Sin rotar, siempre la primera. */
fun semana(rotate: Boolean, today: LocalDate): Int =
    if (rotate) today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 else 0
