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

/** ¿Debe sonar ahora? No, si el celular está en silencio/vibración y en Ajustes pides respetarlo. */
suspend fun alarmShouldSound(context: Context): Boolean {
    val respect = context.app.settingsStore.settings.first().respectSilent
    val ringer = context.getSystemService(AudioManager::class.java)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    return shouldPlaySound(respect, ringer == AudioManager.RINGER_MODE_NORMAL)
}

/** El sonido (o la vibración) de las pantallas de alarma mientras están abiertas. */
class AlarmSound(private val context: Context) {
    private var ringtone: Ringtone? = null
    private var vibrating = false

    suspend fun start() {
        if (ringtone?.isPlaying == true || vibrating) return
        GlyphLight.start(context)
        if (alarmShouldSound(context)) {
            // Con "sonidos que cambian": el sonido fuerte de esta semana. Si no, la alarma del teléfono.
            val uri = if (context.app.settingsStore.settings.first().rotateSounds) Sonidos.uri(context, Sonidos.para(3, rotate = true))
            else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                isLooping = true
                play()
            }
        } else {
            // En silencio: vibra fuerte y repetido, sin sonido.
            context.getSystemService(Vibrator::class.java)?.let {
                it.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 500), 0))
                vibrating = true
            }
        }
    }

    fun stop() {
        GlyphLight.stop()
        ringtone?.stop()
        ringtone = null
        if (vibrating) context.getSystemService(Vibrator::class.java)?.cancel()
        vibrating = false
    }
}
