package app.insistente.verify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.insistente.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** A la hora de verificar, pregunta "¿Seguro que lo hiciste?". */
class VerifyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_VERIFY -> VerifyNotifier.show(context, alert = true)
                    ACTION_DISMISSED -> {
                        // Quitaste la pregunta sin responder: vuelve en 1 minuto.
                        val now = System.currentTimeMillis()
                        dueVerifications(context.app.db.taskDao().all(), now).forEach {
                            context.app.scheduler.scheduleVerify(it.id, now + 60_000)
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_VERIFY = "app.insistente.VERIFY"
        const val ACTION_DISMISSED = "app.insistente.VERIFY_DISMISSED"
    }
}
