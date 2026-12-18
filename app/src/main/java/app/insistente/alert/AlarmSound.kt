package app.insistente.alert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.VibrationEffect
import android.os.Vibrator
import app.insistente.app
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** ¿Debe sonar ahora? No, si el celular está en silencio/vibración y en Ajustes pides respetarlo. */
suspend fun alarmShouldSound(context: Context): Boolean {
    val respect = context.app.settingsStore.settings.first().respectSilent
    val ringer = context.getSystemService(AudioManager::class.java)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    return shouldPlaySound(respect, ringer == AudioManager.RINGER_MODE_NORMAL)
}

/** El tope de volumen según el ajuste: bajo, medio o alto. */
fun volumeCap(setting: Int): Float = when (setting) {
    0 -> 0.35f
    2 -> 1f
    else -> 0.6f
}

/** Qué tan fuerte puede llegar cada aviso: el primero a la mitad del tope, el segundo a 3/4, luego el tope. */
fun alarmMaxVolume(aviso: Int, setting: Int = 1): Float {
    val cap = volumeCap(setting)
    return when {
        aviso <= 1 -> cap * 0.5f
        aviso == 2 -> cap * 0.75f
        else -> cap
    }
}

/** Cuánto tarda en llegar a su volumen máximo. */
const val ALARM_RAMP_MS = 20_000L

/** Por seguridad, la pantalla nunca suena más de esto seguido: el siguiente aviso la vuelve a prender. */
const val ALARM_MAX_PLAY_MS = 120_000L

/** El volumen a los [elapsedMs] de empezar: arranca muy bajito y sube poco a poco. */
fun alarmVolume(aviso: Int, elapsedMs: Long, setting: Int = 1): Float {
    val start = 0.05f
    val max = alarmMaxVolume(aviso, setting)
    val t = (elapsedMs.toFloat() / ALARM_RAMP_MS).coerceIn(0f, 1f)
    return start + (max - start) * t
}

/** ¿Hay una pantalla de alarma abierta? Así las notificaciones no suenan encima (dos sonidos a la vez). */
object AlarmScreen {
    @Volatile var visible = false
}

/**
 * El sonido (o la vibración) de las pantallas de alarma mientras están abiertas.
 * Reglas para que NUNCA se quede sonando:
 * - Solo suena entre [attach] (pantalla visible) y [detach] (pantalla se fue).
 * - Cada [stop] invalida cualquier "empezar" que estuviera a medio camino.
 * - Aunque nadie la calle, se apaga sola a los 2 minutos.
 */
class AlarmSound(private val context: Context) {
    private var ringtone: Ringtone? = null
    private var vibrating = false
    private var ramp: Job? = null
    private var attached = false
    private var epoch = 0

    /** Callada con los botones de volumen: no vuelve a sonar hasta el siguiente aviso. */
    var silenced = false
        private set

    val playing: Boolean get() = ringtone?.isPlaying == true || vibrating

    /** La pantalla está a la vista: ya puede sonar. */
    fun attach() {
        attached = true
        AlarmScreen.visible = true
    }

    /** La pantalla se fue (cerrada, tapada o destruida): se apaga todo y no puede volver a empezar. */
    fun detach() {
        attached = false
        AlarmScreen.visible = false
        stop()
    }

    suspend fun start(aviso: Int = 3) {
        if (silenced || playing || !attached) return
        val my = epoch
        val settings = context.app.settingsStore.settings.first()
        val sound = alarmShouldSound(context)
        // Mientras se leían los ajustes pudiste responder o cerrar la pantalla: entonces no suena.
        if (my != epoch || !attached || silenced || playing) return
        GlyphLight.start(context)
        if (sound) {
            val uri = if (settings.rotateSounds) Sonidos.uri(context, Sonidos.para(aviso, rotate = true))
            else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                // Volumen de notificaciones: lo bajas con los botones del teléfono.
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                isLooping = true
                volume = alarmVolume(aviso, 0, settings.alarmVolume)
                play()
            }
        } else {
            // En silencio: vibra repetido, sin sonido.
            context.getSystemService(Vibrator::class.java)?.let {
                it.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 500), 0))
                vibrating = true
            }
        }
        // Sube poco a poco, y se apaga sola si nadie responde en 2 minutos.
        ramp?.cancel()
        ramp = CoroutineScope(Dispatchers.Main).launch {
            val t0 = System.currentTimeMillis()
            while (true) {
                delay(500)
                val elapsed = System.currentTimeMillis() - t0
                if (my != epoch) break
                if (elapsed > ALARM_MAX_PLAY_MS) { stop(); break }
                ringtone?.volume = alarmVolume(aviso, elapsed, settings.alarmVolume)
            }
        }
    }

    /** Botón de volumen: calla todo al instante, sin marcar nada. Las luces siguen. */
    fun silence() {
        silenced = true
        epoch++
        ramp?.cancel()
        ringtone?.stop()
        ringtone = null
        if (vibrating) context.getSystemService(Vibrator::class.java)?.cancel()
        vibrating = false
    }

    /** Llegó otro aviso: el silencio de antes ya no cuenta. */
    fun resetSilence() { silenced = false }

    fun stop() {
        epoch++
        GlyphLight.stop()
        ramp?.cancel()
        ramp = null
        runCatching { ringtone?.stop() }
        ringtone = null
        if (vibrating) context.getSystemService(Vibrator::class.java)?.cancel()
        vibrating = false
    }
}
