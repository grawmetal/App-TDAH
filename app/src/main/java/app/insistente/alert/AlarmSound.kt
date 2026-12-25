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

/** Qué pantalla de alarma es: la de tareas o la de rutinas. */
enum class AlarmKind { TASK, ROUTINE }

/**
 * ¿Hay una pantalla de alarma abierta de este tipo? Así su notificación no suena encima (dos sonidos a la vez).
 * Es un contador por tipo: si una pantalla se abre encima de otra, cerrar la de abajo no borra la de arriba.
 * Una alarma de tareas sigue sonando normal aunque esté abierta la de rutinas (y al revés).
 */
object AlarmScreen {
    private val counts = IntArray(AlarmKind.entries.size)

    @Synchronized fun show(kind: AlarmKind) { counts[kind.ordinal]++ }
    @Synchronized fun hide(kind: AlarmKind) { counts[kind.ordinal] = (counts[kind.ordinal] - 1).coerceAtLeast(0) }
    @Synchronized fun visible(kind: AlarmKind): Boolean = counts[kind.ordinal] > 0
}

/**
 * El sonido (o la vibración) de las pantallas de alarma mientras están abiertas.
 * Reglas para que NUNCA se quede sonando:
 * - Solo suena entre [attach] (pantalla visible) y [detach] (pantalla se fue).
 * - Cada [stop] invalida cualquier "empezar" que estuviera a medio camino.
 * - Aunque nadie la calle, se apaga sola a los 2 minutos.
 */
class AlarmSound(private val context: Context, private val kind: AlarmKind) {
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
        if (!attached) AlarmScreen.show(kind)
        attached = true
    }

    /** La pantalla se fue (cerrada, tapada o destruida): se apaga todo y no puede volver a empezar. */
    fun detach() {
        if (attached) AlarmScreen.hide(kind)
        attached = false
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
        if (sound) ringtone = openRingtone(settings.rotateSounds, aviso)?.apply {
            isLooping = true
            volume = alarmVolume(aviso, 0, settings.alarmVolume)
            play()
        }
        // En silencio (o si no hay ningún sonido disponible): vibra repetido.
        if (ringtone == null) {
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

    /**
     * El sonido de la pantalla. Normalmente va con el volumen de notificaciones (lo bajas con los botones).
     * Si el teléfono está en silencio/vibración y en Ajustes apagaste "En silencio, solo vibrar",
     * va por el canal de alarma, porque el de notificaciones está callado y no se oiría nada.
     */
    private fun openRingtone(rotate: Boolean, aviso: Int): Ringtone? {
        val ringerNormal = context.getSystemService(AudioManager::class.java)?.ringerMode == AudioManager.RINGER_MODE_NORMAL
        val usage = if (ringerNormal) AudioAttributes.USAGE_NOTIFICATION_EVENT else AudioAttributes.USAGE_ALARM
        val candidates = buildList {
            if (rotate) add(Sonidos.uri(context, Sonidos.para(aviso, rotate = true)))
            add(Sonidos.uri(context, Sonidos.para(aviso, rotate = false)))
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
        }
        for (uri in candidates) {
            val r = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull() ?: continue
            r.audioAttributes = AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            return r
        }
        return null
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
