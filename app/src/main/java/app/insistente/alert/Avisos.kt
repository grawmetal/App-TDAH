package app.insistente.alert

import android.content.Context
import app.insistente.data.TaskEntity

/** Si ya sonó algo hace menos de esto, lo que llegue después se actualiza en silencio (no suena otra vez). */
const val GROUP_QUIET_MS = 50_000L

/** ¿Ya pasó suficiente desde el último sonido para volver a sonar? Evita avisos amontonados. */
fun groupAlertDue(nowMs: Long, lastAlertMs: Long): Boolean = nowMs - lastAlertMs >= GROUP_QUIET_MS

/** "Aviso 3" */
fun avisoLabel(n: Int): String = "Aviso $n"

/**
 * Cuenta cuántas veces te ha avisado cada tarea o toma de rutina, para mostrar "Aviso 3".
 * La cuenta va por tarea y por hora: si la pospones, la cuenta empieza de nuevo.
 * Se guarda donde se puede leer antes del primer desbloqueo.
 */
object Avisos {
    private fun prefs(context: Context) = context.applicationContext
        .createDeviceProtectedStorageContext()
        .getSharedPreferences("avisos", Context.MODE_PRIVATE)

    fun taskKey(t: TaskEntity) = "t/${t.id}/${t.dueAt}"
    fun routineKey(routineId: Long, slot: Long) = "r/$routineId/$slot"

    fun count(context: Context, key: String): Int = prefs(context).getInt(key, 0)

    fun add(context: Context, key: String): Int {
        val n = count(context, key) + 1
        prefs(context).edit().putInt(key, n).apply()
        return n
    }

    /** Si toca sonar (nada sonó hace poco), lo anota y devuelve true. Si no, false: se actualiza en silencio. */
    @Synchronized
    fun claimSound(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val p = prefs(context)
        if (!groupAlertDue(nowMs, p.getLong(LAST_SOUND, 0))) return false
        p.edit().putLong(LAST_SOUND, nowMs).apply()
        return true
    }

    private const val LAST_SOUND = "ultimo-sonido"
}
