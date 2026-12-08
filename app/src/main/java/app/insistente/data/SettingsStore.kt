package app.insistente.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Guarda los ajustes en el teléfono. */
class SettingsStore(private val context: Context) {
    private object Keys {
        val intensity = stringPreferencesKey("intensity")
        val morningHour = intPreferencesKey("morningHour")
        val morningMinute = intPreferencesKey("morningMinute")
        val verifyMinutes = intPreferencesKey("verifyMinutes")
        val nudgeEveryDays = intPreferencesKey("nudgeEveryDays")
        val nightSummary = booleanPreferencesKey("nightSummary")
        val homeSsid = stringPreferencesKey("homeSsid")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    suspend fun update(s: Settings) {
        context.dataStore.edit { p ->
            p[Keys.intensity] = s.intensity.name
            p[Keys.morningHour] = s.morningHour
            p[Keys.morningMinute] = s.morningMinute
            p[Keys.verifyMinutes] = s.verifyMinutes
            p[Keys.nudgeEveryDays] = s.nudgeEveryDays
            p[Keys.nightSummary] = s.nightSummary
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
        )
    }
}
