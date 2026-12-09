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
import app.insistente.ui.ConfirmDoneStep
import app.insistente.ui.rememberHoldToConfirm
import app.insistente.ui.rememberIsLocked
import androidx.compose.runtime.mutableStateOf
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
import app.insistente.ui.SenalTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.BorderStroke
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
            SenalTheme {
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

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
            Spacer(Modifier.height(32.dp))
            Text(
                if (due.size == 1) "Te toca" else "Te tocan ${due.size}",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                items(due, key = { it.id }) { task ->
                    if (task != due.first()) HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
                    AlertCard(
                        task = task,
                        error = errors[task.id],
                        onStart = {
                            onUserResponded()
                            scope.launch { AlertActions.startNow(context, task) }
                        },
                        onDone = {
                            scope.launch { AlertActions.markDone(context, task) }
                        },
                        onAskDone = onUserResponded,
                        onPostpone = {
                            onUserResponded()
                            pickDateTime(context, System.currentTimeMillis()) { picked ->
                                scope.launch {
                                    val fresh = context.app.db.taskDao().byId(task.id) ?: return@launch
                                    val ok = AlertActions.postpone(context, fresh, picked)
                                    if (ok) errors.remove(task.id) else errors[task.id] = "Esa hora ya pasó. Elige una más tarde."
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Una tarea que suena. El texto es lo más grande de la pantalla.
 * "Empezar ahora" es el botón fuerte; "Ya lo hice" es más discreto a propósito,
 * para que no se toque por reflejo solo para callar la alarma.
 */
@Composable
private fun AlertCard(
    task: TaskEntity,
    error: String?,
    onStart: () -> Unit,
    onDone: () -> Unit,
    onAskDone: () -> Unit,
    onPostpone: () -> Unit,
) {
    // "Ya lo hice" no cierra al tocarlo: abre un paso donde hay que mantener oprimido 15 segundos.
    var confirming by remember { mutableStateOf(false) }
    val holdToConfirm = rememberHoldToConfirm()
    val locked = rememberIsLocked()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(AlertNotifier.displayText(task), style = MaterialTheme.typography.displayMedium)
        if (!task.nextStep.isNullOrBlank()) Text("Es parte de: ${task.title}", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onStart,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().height(80.dp),
        ) { Text("Empezar ahora", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold) }
        if (confirming) {
            ConfirmDoneStep(
                title = task.title,
                onConfirmed = onDone,
                onCancel = { confirming = false },
            )
        } else {
            OutlinedButton(
                onClick = {
                    onAskDone()
                    // Bloqueado: siempre pide deslizar, aunque "mantener oprimido" esté apagado.
                    if (holdToConfirm || locked) confirming = true else onDone()
                },
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("Ya lo hice", fontSize = 21.sp, color = MaterialTheme.colorScheme.onSurface) }
        }
        TextButton(onClick = onPostpone, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Posponer a otra hora…", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface)
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
