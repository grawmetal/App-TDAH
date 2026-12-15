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

/** Qué tan fuerte puede llegar cada aviso: el primero bajito, del tercero en adelante a todo. */
fun alarmMaxVolume(aviso: Int): Float = when {
    aviso <= 1 -> 0.3f
    aviso == 2 -> 0.55f
    else -> 1f
}

/** Cuánto tarda en llegar a su volumen máximo. */
const val ALARM_RAMP_MS = 20_000L

/** El volumen a los [elapsedMs] de empezar: arranca muy bajito y sube poco a poco. */
fun alarmVolume(aviso: Int, elapsedMs: Long): Float {
    val start = 0.08f
    val max = alarmMaxVolume(aviso)
    val t = (elapsedMs.toFloat() / ALARM_RAMP_MS).coerceIn(0f, 1f)
    return start + (max - start) * t
}

/** El sonido (o la vibración) de las pantallas de alarma mientras están abiertas. */
class AlarmSound(private val context: Context) {
    private var ringtone: Ringtone? = null
    private var vibrating = false
    private var ramp: Job? = null

    /** Callada con los botones de volumen: no vuelve a sonar mientras sigas en esta pantalla. */
    var silenced = false
        private set

    val playing: Boolean get() = ringtone?.isPlaying == true || vibrating

    suspend fun start(aviso: Int = 3) {
        if (silenced || playing) return
        GlyphLight.start(context)
        if (alarmShouldSound(context)) {
            // Con "sonidos que cambian": el sonido de este aviso, esta semana. Si no, la alarma del teléfono.
            val uri = if (context.app.settingsStore.settings.first().rotateSounds) Sonidos.uri(context, Sonidos.para(aviso, rotate = true))
            else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                isLooping = true
                volume = alarmVolume(aviso, 0)
                play()
            }
            // Sube poco a poco, para que no te brinque el corazón.
            ramp?.cancel()
            ramp = CoroutineScope(Dispatchers.Main).launch {
                val t0 = System.currentTimeMillis()
                while (true) {
                    delay(500)
                    val r = ringtone ?: break
                    r.volume = alarmVolume(aviso, System.currentTimeMillis() - t0)
                    if (System.currentTimeMillis() - t0 > ALARM_RAMP_MS) break
                }
            }
        } else {
            // En silencio: vibra fuerte y repetido, sin sonido.
            context.getSystemService(Vibrator::class.java)?.let {
                it.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 500), 0))
                vibrating = true
            }
        }
    }

    /** Botón de volumen: calla todo al instante, sin marcar nada. Las luces siguen. */
    fun silence() {
        silenced = true
        ramp?.cancel()
        ringtone?.stop()
        ringtone = null
        if (vibrating) context.getSystemService(Vibrator::class.java)?.cancel()
        vibrating = false
    }

    /** Llegó otro aviso: el silencio de antes ya no cuenta. */
    fun resetSilence() { silenced = false }

    fun stop() {
        GlyphLight.stop()
        ramp?.cancel()
        ringtone?.stop()
        ringtone = null
        if (vibrating) context.getSystemService(Vibrator::class.java)?.cancel()
        vibrating = false
    }
}
