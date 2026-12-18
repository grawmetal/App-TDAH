package app.insistente.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Guarda los ajustes en el teléfono.
 * Se guardan en la zona que se puede leer antes de desbloquear, para que las alarmas
 * suenen aunque el teléfono se haya reiniciado y no lo hayas desbloqueado.
 * Debe existir UNA sola instancia (la de InsistenteApp).
 */
class SettingsStore(context: Context) {
    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { DirectBoot.settingsFile(context) },
    )

    private object Keys {
        val intensity = stringPreferencesKey("intensity")
        val morningHour = intPreferencesKey("morningHour")
        val morningMinute = intPreferencesKey("morningMinute")
        val verifyMinutes = intPreferencesKey("verifyMinutes")
        val nudgeEveryDays = intPreferencesKey("nudgeEveryDays")
        val nightSummary = booleanPreferencesKey("nightSummary")
        val homeSsid = stringPreferencesKey("homeSsid")
        val holdToConfirm = booleanPreferencesKey("holdToConfirm")
        val respectSilent = booleanPreferencesKey("respectSilent")
        val celebrate = booleanPreferencesKey("celebrate")
        val preAlert = booleanPreferencesKey("preAlert")
        val rotateSounds = booleanPreferencesKey("rotateSounds")
        val alarmVolume = intPreferencesKey("alarmVolume")
    }

    val settings: Flow<Settings> = dataStore.data.map { it.toSettings() }

    suspend fun update(s: Settings) {
        dataStore.edit { p ->
            p[Keys.intensity] = s.intensity.name
            p[Keys.morningHour] = s.morningHour
            p[Keys.morningMinute] = s.morningMinute
            p[Keys.verifyMinutes] = s.verifyMinutes
            p[Keys.nudgeEveryDays] = s.nudgeEveryDays
            p[Keys.nightSummary] = s.nightSummary
            p[Keys.holdToConfirm] = s.holdToConfirm
            p[Keys.respectSilent] = s.respectSilent
            p[Keys.celebrate] = s.celebrate
            p[Keys.preAlert] = s.preAlert
            p[Keys.rotateSounds] = s.rotateSounds
            p[Keys.alarmVolume] = s.alarmVolume
            if (s.homeSsid == null) p.remove(Keys.homeSsid) else p[Keys.homeSsid] = s.homeSsid
        }
    }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            intensity = this[Keys.intensity]?.let { runCatching { Intensity.valueOf(it) }.getOrNull() } ?: d.intensity,
            morningHour = this[Keys.morningHour] ?: d.morningHour,
            morningMinute = this[Keys.morningMinute] ?: d.morningMinute,
            verifyMinutes = this[Keys.verifyMinutes] ?: d.verifyMinutes,
            nudgeEveryDays = this[Keys.nudgeEveryDays] ?: d.nudgeEveryDays,
            nightSummary = this[Keys.nightSummary] ?: d.nightSummary,
            homeSsid = this[Keys.homeSsid],
            holdToConfirm = this[Keys.holdToConfirm] ?: d.holdToConfirm,
            respectSilent = this[Keys.respectSilent] ?: d.respectSilent,
            celebrate = this[Keys.celebrate] ?: d.celebrate,
            preAlert = this[Keys.preAlert] ?: d.preAlert,
            rotateSounds = this[Keys.rotateSounds] ?: d.rotateSounds,
            alarmVolume = this[Keys.alarmVolume] ?: d.alarmVolume,
        )
    }
}
