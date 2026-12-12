package app.insistente.waiting

import app.insistente.ui.Letra
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.safeDrawingPadding
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.alarm.Level
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.ui.InsistenteTheme
import app.insistente.ui.pickDateTime
import kotlinx.coroutines.launch

/** "¿Ya te respondió…?" Sí: vuelve a pendientes. No: mensaje listo para WhatsApp y nueva fecha. */
class FollowUpActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { InsistenteTheme { FollowUpScreen(onNothingLeft = { finish() }) } }
    }
}

object FollowUpActions {
    suspend fun answer(context: Context, task: TaskEntity, replied: Boolean, newFollowUpAt: Long?) {
        val updated = onFollowUpAnswer(task, replied, newFollowUpAt)
        context.app.scheduler.cancel(task.id)
        context.app.db.taskDao().update(updated)
        if (!replied && updated.followUpAt != null) context.app.scheduler.scheduleFollowUp(task.id, updated.followUpAt)
        if (replied) alarmAfterReply(updated)?.let { context.app.scheduler.schedule(updated, Level.NOTIFY, it) }
        FollowUpReceiver.show(context, alert = false)
    }
}

@Composable
private fun FollowUpScreen(onNothingLeft: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember { context.app.db.taskDao().observeAll() }
    val all by flow.collectAsState(initial = null)
    var saidNo by remember { mutableStateOf(emptySet<Long>()) }
    val loaded = all ?: return
    val due = dueFollowUps(loaded, System.currentTimeMillis())
    LaunchedEffect(due.isEmpty()) { if (due.isEmpty()) onNothingLeft() }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("Seguimientos", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(16.dp))
            // Las tarjetas se acomodan abajo, donde llega el pulgar.
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom)) {
                items(due, key = { it.id }) { task ->
                    val who = task.waitingFor ?: "la otra persona"
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("¿Ya te respondió $who?", fontSize = Letra.titular, fontWeight = FontWeight.SemiBold)
                            Text(task.title, fontSize = Letra.grande)
                            if (task.id !in saidNo) {
                                Button(
                                    onClick = { scope.launch { FollowUpActions.answer(context, task, true, null) } },
                                    modifier = Modifier.fillMaxWidth().height(60.dp),
                                ) { Text("Sí, ya respondió", fontSize = Letra.titulo) }
                                OutlinedButton(
                                    onClick = { saidNo = saidNo + task.id },
                                    modifier = Modifier.fillMaxWidth().height(60.dp),
                                ) { Text("No, todavía no", fontSize = Letra.titulo) }
                            } else {
                                Button(
                                    onClick = { openWhatsApp(context, whatsAppMessage(who, task.title)) },
                                    modifier = Modifier.fillMaxWidth().height(60.dp),
                                ) { Text("Mandar mensaje", fontSize = Letra.titulo) }
                                OutlinedButton(
                                    onClick = {
                                        val tomorrow = System.currentTimeMillis() + 24 * 60 * 60_000L
                                        scope.launch { FollowUpActions.answer(context, task, false, tomorrow) }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(60.dp),
                                ) { Text("Preguntar otra vez mañana", fontSize = Letra.grande) }
                                TextButton(onClick = {
                                    pickDateTime(context, System.currentTimeMillis() + 24 * 60 * 60_000L) { at ->
                                        if (at > System.currentTimeMillis()) {
                                            scope.launch { FollowUpActions.answer(context, task, false, at) }
                                        } else {
                                            android.widget.Toast.makeText(context, "Esa hora ya pasó. Elige una más tarde.", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }) { Text("Elegir otro día", fontSize = Letra.grande) }
                            }
                        }
                    }
                }
            }
        }
    }
}
