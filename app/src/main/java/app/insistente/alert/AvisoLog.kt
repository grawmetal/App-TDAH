package app.insistente.alert

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Modo de revisión (temporal): guarda cada aviso que da la app, para ver si se repiten de más.
 * Se ve en Ajustes. Quitar antes de la versión para amigos.
 */
object AvisoLog {
    private const val MAX_LINES = 300
    private val fmt = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss")

    private fun file(context: Context) =
        File(context.applicationContext.createDeviceProtectedStorageContext().filesDir, "historial-avisos.txt")

    /** Una línea por aviso: hora, qué fue, nombre, nivel, si sonó y el número de aviso. */
    @Synchronized
    fun add(context: Context, kind: String, name: String, level: String, sound: Boolean, aviso: Int) {
        val line = "${LocalDateTime.now().format(fmt)}  $kind \"$name\"  ${levelName(level)}  " +
            (if (sound) "sonó" else "en silencio") + (if (aviso > 0) "  aviso $aviso" else "")
        runCatching {
            val f = file(context)
            val lines = (if (f.exists()) f.readLines() else emptyList()) + line
            f.writeText(lines.takeLast(MAX_LINES).joinToString("\n") + "\n")
        }
    }

    /** Lo más nuevo primero. */
    fun read(context: Context): List<String> =
        runCatching { file(context).readLines().filter { it.isNotBlank() }.reversed() }.getOrDefault(emptyList())

    fun clear(context: Context) { runCatching { file(context).delete() } }

    private fun levelName(level: String) = when (level) {
        "NOTIFY" -> "aviso normal"
        "LOUD" -> "alarma"
        "FULLSCREEN" -> "pantalla completa"
        "REPEAT" -> "repetición"
        "CONFIRM" -> "pregunta suave"
        "SOFT" -> "aviso suave"
        else -> level
    }
}
