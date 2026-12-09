package app.insistente.data

import android.content.Context
import android.os.UserManager
import java.io.File

/**
 * Guardar los datos donde Android los deja leer ANTES del primer desbloqueo.
 * Así, si el teléfono se reinicia de noche, las alarmas suenan aunque no lo hayas desbloqueado.
 * La primera vez se mueven aquí los datos que ya tenías.
 */
object DirectBoot {
    private fun deviceContext(context: Context): Context =
        context.applicationContext.createDeviceProtectedStorageContext()

    private fun unlocked(context: Context): Boolean =
        context.getSystemService(UserManager::class.java)?.isUserUnlocked ?: true

    /** Contexto para la base de datos, moviendo la base vieja si hace falta. */
    fun databaseContext(context: Context, name: String): Context {
        val device = deviceContext(context)
        if (unlocked(context) && !device.getDatabasePath(name).exists() && context.getDatabasePath(name).exists()) {
            runCatching { device.moveDatabaseFrom(context.applicationContext, name) }
        }
        return device
    }

    /** Archivo de ajustes, copiando el viejo si hace falta. */
    fun settingsFile(context: Context): File {
        val relative = "datastore/settings.preferences_pb"
        val target = File(deviceContext(context).filesDir, relative)
        if (unlocked(context) && !target.exists()) {
            val old = File(context.applicationContext.filesDir, relative)
            if (old.exists()) runCatching {
                target.parentFile?.mkdirs()
                old.copyTo(target)
                old.delete()
            }
        }
        return target
    }
}
