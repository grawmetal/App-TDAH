package app.insistente.alert

import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Bundle
import android.view.WindowManager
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.ui.InsistenteTheme
import app.insistente.ui.pickDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * La pantalla completa de la alarma. Sale encima de todo, incluso con el teléfono bloqueado.
 * Muestra todas las tareas que deben sonar, cada una con solo tres botones.
 */
class AlertActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            InsistenteTheme {
                AlertScreen(
                    onUserResponded = { stopSound() },
                    onNothingLeft = { finish() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            val due = groupDue(app.db.taskDao().all(), System.currentTimeMillis())
            if (due.isEmpty()) finish() else startSound()
        }
    }

    /** Volvió a sonar mientras la pantalla estaba abierta: que vuelva el sonido. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        lifecycleScope.launch {
            if (groupDue(app.db.taskDao().all(), System.currentTimeMillis()).isNotEmpty()) startSound()
        }
    }

    override fun onStop() {
        super.onStop()
        stopSound()
    }

    private fun startSound() {
        if (ringtone?.isPlaying == true) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            isLooping = true
            play()
        }
    }

    private fun stopSound() {
        ringtone?.stop()
        ringtone = null
    }
}

@Composable
private fun AlertScreen(onUserResponded: () -> Unit, onNothingLeft: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasksFlow = remember { context.app.db.taskDao().observeAll() }
    val all by tasksFlow.collectAsState(initial = null)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val errors = remember { mutableStateMapOf<Long, String>() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }

    val loaded = all ?: return
    val due = groupDue(loaded, now)
    LaunchedEffect(due.isEmpty()) {
        if (due.isEmpty()) onNothingLeft()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(20.dp)) {
            Spacer(Modifier.height(24.dp))
            Text(
                if (due.size == 1) "¡Es hora!" else "¡Es hora! (${due.size} tareas)",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(due, key = { it.id }) { task ->
                    AlertCard(
                        task = task,
                        error = errors[task.id],
                        onStart = {
                            onUserResponded()
                            scope.launch { AlertActions.startNow(context, task) }
                        },
                        onDone = {
                            onUserResponded()
                            scope.launch { AlertActions.markDone(context, task) }
                        },
                        onPostpone = {
                            onUserResponded()
                            pickDateTime(context, System.currentTimeMillis()) { picked ->
                                scope.launch {
                                    val fresh = context.app.db.taskDao().byId(task.id) ?: return@launch
                                    val ok = AlertActions.postpone(context, fresh, picked)
                                    if (ok) errors.remove(task.id) else errors[task.id] = "Elige una hora futura"
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertCard(
    task: TaskEntity,
    error: String?,
    onStart: () -> Unit,
    onDone: () -> Unit,
    onPostpone: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(AlertNotifier.displayText(task), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            if (!task.nextStep.isNullOrBlank()) Text(task.title, fontSize = 18.sp)
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Empezar ahora", fontSize = 22.sp)
            }
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Ya lo hice", fontSize = 22.sp)
            }
            OutlinedButton(onClick = onPostpone, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Posponer…", fontSize = 22.sp)
            }
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
