package app.insistente.waiting

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Abre WhatsApp con el mensaje ya escrito. Tú eliges el contacto y tocas enviar. */
fun openWhatsApp(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent(send).setPackage("com.whatsapp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Sin WhatsApp: deja elegir otra app para mandarlo.
        context.startActivity(Intent.createChooser(send, "Mandar mensaje").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
