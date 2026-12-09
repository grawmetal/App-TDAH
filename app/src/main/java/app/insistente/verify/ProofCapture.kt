package app.insistente.verify

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Dónde se guarda la foto de prueba (dentro de la app, no en tu galería). */
object ProofCapture {
    const val CONFIRMED_WITHOUT_PHOTO = "confirmado-sin-foto"

    fun newPhotoUri(context: Context, taskId: Long): Uri {
        val dir = File(context.filesDir, "pruebas").apply { mkdirs() }
        val file = File(dir, "tarea-$taskId-${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
}
